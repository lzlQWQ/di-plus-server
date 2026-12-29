package com.diluxue.diplus.boot.module.business.material.pricing.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.boot.module.business.material.pricing.dao.MaterialPricingDao;
import com.diluxue.diplus.boot.module.business.material.pricing.dao.MaterialPricingPartDao;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.MaterialPricingPartsDTO;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingPartEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingPartVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;

import static com.diluxue.diplus.boot.module.business.material.pricing.service.MaterialPricingService.*;

/** 报价分项继承主记录范围，写操作由持有主行锁的定价服务调用。 */
@Service
@RequiredArgsConstructor
public class PricingPartService {
    private static final String PART = "materialPricingPart";
    private static final Set<String> KEYS = Set.of("kind", "code", "name", "processId", "factoryId",
            "quantity", "price", "materialCost", "lossRate", "remark");
    private final MaterialPricingPartDao parts;
    private final MaterialPricingDao rules;
    private final FieldAccess fields;
    private final PageDesignService design;

    private List<MaterialPricingPartEntity> rows(Long id) {
        return parts.selectList(Wrappers.lambdaQuery(MaterialPricingPartEntity.class)
                .eq(MaterialPricingPartEntity::getPricingId, id).orderByAsc(MaterialPricingPartEntity::getPositionNo));
    }

    private boolean source(boolean process) {
        String module = process ? "processOutsource" : "partnerFactory";
        return fields.canView(PART, process ? "processId" : "factoryId")
                && allowed(process ? "process:outsource:query" : "partner:factory:query")
                && fields.canView(module, "name") && fields.canView(module, "code");
    }

    /** 一次批量获取同一类引用，档案停用时仍可回看，保存与审核要求有效。 */
    private Map<Long, String> references(List<MaterialPricingPartEntity> rows, boolean process, boolean lock) {
        var ids = rows.stream().map(r -> process ? r.getProcessId() : r.getFactoryId())
                .filter(Objects::nonNull).collect(Collectors.toSet());
        var result = new HashMap<Long, String>();
        if (ids.isEmpty()) return result;
        if (lock) require(source(process));
        else if (!source(process)) return result;
        for (var ref : rules.partReferences(process, ids, lock))
            result.put(ref.getId(), ref.getCode() + " · " + ref.getName());
        if (lock) check(ids.size() == result.size(), "分项引用的外发工序或加工厂已停用");
        return result;
    }

    /** 按报价单位计算金额，报价单价仍由调价人确认。 */
    static BigDecimal amount(MaterialPricingPartEntity row) {
        var unit = row.getPrice();
        if ("WORK".equals(row.getKind())) {
            var rate = Objects.requireNonNullElse(row.getLossRate(), BigDecimal.ZERO).movePointLeft(2);
            unit = unit.add(Objects.requireNonNullElse(row.getMaterialCost(), BigDecimal.ZERO).multiply(BigDecimal.ONE.add(rate)));
        } else if (row.getQuantity() != null) unit = unit.multiply(row.getQuantity());
        return unit.setScale(8, RoundingMode.HALF_UP);
    }

    /** 金额同时要求所有参与计算的字段可见。 */
    List<MaterialPricingPartVO> views(Long id) {
        require(fields.canView(RESOURCE, "parts") && fields.canView(RESOURCE, "price"));
        var list = rows(id);
        var operations = references(list, true, false);
        var factories = references(list, false, false);
        var result = BeanUtil.copyList(list, MaterialPricingPartVO.class);
        for (int i = 0; i < list.size(); i++) {
            var target = result.get(i);
            if (!source(true)) target.setProcessId(null);
            if (!source(false)) target.setFactoryId(null);
            target.setProcessName(operations.get(target.getProcessId()));
            target.setFactoryName(factories.get(target.getFactoryId()));
            if (List.of("kind", "price", "quantity", "materialCost", "lossRate", "amount").stream()
                    .allMatch(k -> fields.canView(PART, k))) target.setAmount(amount(list.get(i)));
        }
        design.fillRows(RESOURCE, id, "parts", result, MaterialPricingPartVO::getId);
        return result;
    }

    /** 规则变更、审核与同步均不能绕过工序及加工厂的实际状态。 */
    void verify(MaterialPricingEntity parent) {
        var existing = rows(parent.getId());
        if (existing.isEmpty()) return;
        check(parent.getPrice() != null, "请先移除报价分项再改成损耗规则");
        require(fields.canView(RESOURCE, "parts") && fields.canView(PART, "kind") && fields.canView(PART, "price"));
        references(existing, true, true);
        references(existing, false, true);
    }

    static void validate(MaterialPricingPartEntity row) {
        check(row.getKind() != null && row.getPrice() != null && row.getPrice().signum() >= 0,
                "请填写分项类别和非负单价");
        boolean yarn = "FACE".equals(row.getKind()) || "BACK".equals(row.getKind());
        boolean work = "WORK".equals(row.getKind());
        check(yarn || work || "OTHER".equals(row.getKind()), "分项类别无效");
        if (yarn) check(row.getQuantity() != null && row.getQuantity().signum() > 0, "用纱量必须大于零");
        else check(row.getQuantity() == null && row.getCode() == null, "仅纱线分项可填纱线编码和用纱量");
        if (work) check(row.getProcessId() != null && row.getName() == null, "请选择有效外发工序");
        else check(StringUtils.isNotBlank(row.getName()) && row.getFactoryId() == null && row.getProcessId() == null
                && row.getLossRate() == null && row.getMaterialCost() == null, "请填写纱线或项目名称，非加工分项不能填写工序或加工费用");
    }

    /** 以旧值为基准合并授权差异，不因隐藏字段缺省而清空。 */
    private void merge(MaterialPricingPartEntity row, MaterialPricingPartsDTO.Part input) {
        var target = new BeanWrapperImpl(row);
        var source = new BeanWrapperImpl(input);
        for (var key : input.getSubmitted()) {
            require(KEYS.contains(key) && fields.canView(PART, key)
                    && fields.canEdit(row.getId() == null ? PART + "Create" : PART, key));
            var value = source.getPropertyValue(key);
            if (value instanceof BigDecimal number && samePrice(number, (BigDecimal) target.getPropertyValue(key))) continue;
            target.setPropertyValue(key, value instanceof String text ? StringUtils.stripToNull(text) : value);
        }
        validate(row);
    }

    /** 先核归属，全部验证通过后增量持久化。父记录版本与分项动态字段同事务提交。 */
    boolean save(MaterialPricingPartsDTO input) {
        require(fields.canEdit(RESOURCE, "parts") && fields.canView(RESOURCE, "parts")
                && fields.canView(PART, "kind") && fields.canView(PART, "price"));
        var previous = rows(input.getId()).stream().collect(Collectors.toMap(MaterialPricingPartEntity::getId, r -> r));
        var retained = new HashSet<Long>();
        var changed = new ArrayList<MaterialPricingPartEntity>();
        for (var patch : input.getRows()) {
            var id = patch.getId();
            check(id == null || previous.containsKey(id) && retained.add(id), "分项重复或不属于当前报价");
            var row = id == null ? new MaterialPricingPartEntity() : BeanUtil.copy(previous.get(id), MaterialPricingPartEntity.class);
            row.setPricingId(input.getId());
            row.setPositionNo(changed.size() + 1);
            merge(row, patch);
            changed.add(row);
        }
        references(changed, true, true);
        references(changed, false, true);
        var removed = new HashSet<>(previous.keySet());
        removed.removeAll(retained);
        if (!removed.isEmpty()) {
            require(KEYS.stream().allMatch(key -> fields.canView(PART, key) && fields.canEdit(PART, key)));
            check(parts.deleteByIds(removed) == removed.size(), "分项已变更，请刷新");
        }
        boolean modified = !removed.isEmpty();
        for (var row : changed) {
            if (row.equals(previous.get(row.getId()))) continue;
            if (row.getId() == null) check(parts.insert(row) == 1, "分项新增失败");
            else {
                row.setUpdateBy(null);
                row.setUpdateTime(null);
                check(parts.updateById(row) == 1, "分项已变更，请刷新");
            }
            modified = true;
        }
        var oldKeys = input.getRows().stream().map(MaterialPricingPartsDTO.Part::getId).toList();
        var newKeys = changed.stream().map(MaterialPricingPartEntity::getId).toList();
        return design.saveRows(RESOURCE, input.getId(), "parts", input.getRows(), oldKeys, newKeys, false) || modified;
    }
}
