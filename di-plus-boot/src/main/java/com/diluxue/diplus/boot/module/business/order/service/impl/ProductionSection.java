package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionSnapshotPatch;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionSnapshotEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.BeanWrapperImpl;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 生产订单私有明细的统一增删改，单头范围与乐观锁由订单服务统一把关。 */
final class ProductionSection<E extends ProductionSnapshotEntity, P extends ProductionSnapshotPatch> {
    private final BaseMapper<E> mapper;
    private final FieldAccess fields;
    /** 单头组权限。 */
    private final String group;
    /** 子表字段资源。 */
    private final String resource;
    /** 删除行必须具备的核心字段修改权。 */
    private final String removal;
    /** 仅允许接收这些业务字段。 */
    private final List<String> keys;
    /** 写入实体类型。 */
    private final Class<E> type;
    /** 局部更新类型。 */
    private final Class<P> patchType;

    /** 使用每组显式白名单，避免跨表写入审计字段或来源快照。 */
    ProductionSection(BaseMapper<E> mapper, FieldAccess fields, String group, String resource,
                      String removal, Class<E> type, Class<P> patchType, List<String> keys) {
        this.mapper = mapper;
        this.fields = fields;
        this.group = group;
        this.resource = resource;
        this.removal = removal;
        this.type = type;
        this.patchType = patchType;
        this.keys = keys;
    }

    /** 只按已授权的单头主键装载。 */
    List<E> load(Long orderId) {
        return mapper.selectList(Wrappers.lambdaQuery(type).eq(E::getOrderId, orderId).orderByAsc(E::getPositionNo));
    }

    /** 新增订单和编辑追加均校验新增授权，无权的非必填值不落库。 */
    private E newRow(Object source) {
        var value = BeanUtil.copy(source, type);
        value.setId(null);
        var properties = new BeanWrapperImpl(value);
        for (String key : keys) {
            if (!fields.canEdit(resource + "Create", key)) properties.setPropertyValue(key, null);
        }
        return value;
    }

    /** 采购单不接收生产特有数据。 */
    List<E> create(List<?> submitted, boolean production) {
        if (submitted == null || submitted.isEmpty()) return null;
        check(production, "采购单不支持生产快照");
        fields.requireEdit("fabricPurchaseCreate", group);
        return submitted.stream().map(this::newRow).toList();
    }

    /** 校验单头组，省略组或无编辑权时保留原始记录。 */
    boolean editing(Object input, List<P> submitted, boolean production) {
        if (!fields.submitted(input, group) || !fields.canEdit("fabricPurchase", group)) return false;
        check(submitted != null, "生产快照应提交列表");
        check(production || submitted.isEmpty(), "采购单不支持生产快照");
        return production;
    }

    /** 只允许修改本单原有主键一次，删行还需核心字段修改权。 */
    List<E> merge(List<P> submitted, List<E> existing) {
        var prior = existing.stream().collect(Collectors.toMap(E::getId, Function.identity()));
        var rows = new ArrayList<E>();
        for (var patch : submitted) {
            if (patch.getId() == null) {
                rows.add(newRow(patch));
                continue;
            }
            var original = prior.remove(patch.getId());
            check(original != null, "生产快照重复或不属于此单据");
            var value = BeanUtil.copy(original, type);
            BeanUtil.copyProperties(fields.merge(BeanUtil.copy(original, patchType), patch), value);
            // 换款或换料不能把不可见的单价、配比或尺寸静默挪到另一来源。
            if (keys.contains("itemId")) {
                var before = new BeanWrapperImpl(original);
                var after = new BeanWrapperImpl(value);
                if (!Objects.equals(before.getPropertyValue("itemId"), after.getPropertyValue("itemId"))
                        || keys.contains("materialId") && !Objects.equals(before.getPropertyValue("materialId"), after.getPropertyValue("materialId"))) {
                    for (String key : keys)
                        if (before.getPropertyValue(key) != null) fields.requireEdit(resource, key);
                }
            }
            rows.add(value);
        }
        if (!prior.isEmpty()) fields.requireEdit(resource, removal);
        return rows;
    }

    /** 实体版本及单头主键双重约束，未发生差异的行不改审计信息。 */
    void save(Long orderId, List<E> rows, List<E> existing) {
        if (rows == null) return;
        if (existing == null) existing = List.of();
        var prior = existing.stream().collect(Collectors.toMap(E::getId, Function.identity()));
        int index = 0;
        for (var row : rows) {
            row.setOrderId(orderId);
            row.setPositionNo(++index);
            if (row.getId() == null) {
                check(mapper.insert(row) == 1, "新增生产快照失败");
            } else if (!row.equals(prior.remove(row.getId()))) {
                row.setUpdateBy(null);
                row.setUpdateTime(null);
                check(mapper.update(row, Wrappers.lambdaUpdate(type).eq(E::getOrderId, orderId)
                        .eq(E::getId, row.getId())) == 1, "生产快照已更新，请刷新");
            }
        }
        if (!prior.isEmpty()) {
            check(mapper.delete(Wrappers.lambdaQuery(type).eq(E::getOrderId, orderId)
                    .in(E::getId, prior.keySet())) == prior.size(), "生产快照已更新，请刷新");
        }
    }

    /** 随单头逻辑删除。 */
    void delete(Long orderId) {
        mapper.delete(Wrappers.lambdaQuery(type).eq(E::getOrderId, orderId));
    }
}
