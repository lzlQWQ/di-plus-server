package com.diluxue.diplus.boot.module.business.material.pricing.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.pricing.dao.MaterialPricingDao;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.*;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.material.pricing.service.MaterialPricingService.*;

/** 询报价批次仅编排行动作，单行沿用定价服务的来源锁、字段权限、版本和变更审计。 */
@Service
@RequiredArgsConstructor
public class PricingWorkflowService {
    private final MaterialPricingService pricing;
    private final MaterialPricingDao rules;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final Validator validator;

    /** 同一批次按主键顺序锁定，任意一行被撤权或已变化时整批回滚。 */
    @Transactional(rollbackFor = Exception.class)
    public void review(String action, MaterialPricingReviewDTO input) {
        require(REVIEW_ACTIONS.contains(action) && allowed(PREFIX + "query") && allowed(PREFIX + action));
        var rows = input.getRows();
        check(rows.stream().map(MaterialPricingActionDTO::getId).distinct().count() == rows.size(), "请勿重复选择同一规则");
        var policy = pricing.reviewPolicy();
        rows.stream().sorted(Comparator.comparing(MaterialPricingActionDTO::getId))
                .forEach(row -> pricing.review(row, action, policy));
    }

    /** 同批刷新只锁定已校验草稿，失效来源使整批撤销。 */
    @Transactional(rollbackFor = Exception.class)
    public void refreshColors(MaterialPricingReviewDTO input) {
        var rows = input.getRows();
        check(rows.stream().map(MaterialPricingActionDTO::getId).distinct().count() == rows.size(), "请勿重复选择同一规则");
        rows.stream().sorted(Comparator.comparing(MaterialPricingActionDTO::getId)).forEach(pricing::refreshColor);
    }

    /** 原单与目标列独立核对。供应商不能替换已有采购的往来方。 */
    private void requireSources(OrderKind kind) {
        boolean bom = kind == OrderKind.PRODUCTION_ORDER;
        String head = kind.resource;
        require(allowed(PREFIX + "query") && allowed(PREFIX + "add") && allowed(PREFIX + "importPrice")
                && allowed("order:" + head.toLowerCase(Locale.ROOT) + ":query")
                && Stream.of("orderNo", "status", "currencyId", bom ? "productionBom" : "lines")
                        .allMatch(k -> fields.canView(head, k)));
        if (!bom) require(fields.canView(head, "partyId") && (kind.requisition() || allowed(PREFIX + "history")));
        require(Stream.of("price", "unitName", bom ? "materialId" : "itemId", bom ? "specName" : "spec",
                        bom ? "colorNumber" : "colorCode").allMatch(k -> fields.canView(head + (bom ? "Bom" : "Line"), k)));
        pricing.requireMatchFields(true);
        require(Stream.of("materialId", "supplierId", "currencyId", "spec", "colorCode", "unitName",
                "price", "minQty", "validFrom").allMatch(k -> fields.canEdit(RESOURCE + "Create", k)));
    }

    /** 单据只提供已落库的价格，不接受客户端上传的成本、币种和物料。 */
    static MaterialPricingEntity draft(MaterialPricingImportDTO input, MaterialPricingVO source) {
        check(source.getPrice() != null, "原单存在未定价明细，请先核对来源");
        var row = new MaterialPricingEntity();
        row.setMaterialId(source.getMaterialId());
        row.setSupplierId(input.getSupplierId());
        row.setCurrencyId(source.getCurrencyId());
        row.setUnitName(source.getUnitName());
        row.setSpec(source.getSpec());
        row.setColorCode("PRODUCTION_ORDER".equals(input.getKind())
                ? PricingMatch.colorCode(source.getColorCode()) : source.getColorCode());
        row.setPrice(source.getPrice());
        row.setValidFrom(input.getValidFrom());
        row.setMinQty(BigDecimal.ZERO);
        normalize(row);
        row.setRemark(null);
        return row;
    }

    /** 同批供应商、日期及起点固定，其余维度按数据库精确文本匹配。 */
    private record Key(Long material, Long currency, String unit, String spec, String color) {
        static Key of(MaterialPricingEntity row) {
            return new Key(row.getMaterialId(), row.getCurrencyId(), row.getUnitName(), row.getSpec(), row.getColorCode());
        }
    }

    /** 相同条款同价合并，异价拒绝，避免最后一行覆盖前面已核准的值。 */
    static List<MaterialPricingEntity> additions(List<MaterialPricingEntity> existing, List<MaterialPricingEntity> imported) {
        var seen = new HashMap<Key, BigDecimal>();
        existing.forEach(row -> seen.put(Key.of(row), row.getPrice()));
        var added = new ArrayList<MaterialPricingEntity>();
        for (var row : imported) {
            var previous = seen.putIfAbsent(Key.of(row), row.getPrice());
            if (previous == null) added.add(row);
            else check(samePrice(row.getPrice(), previous), "同一档位存在不同报价，请拆分生效日期或核对原单");
        }
        return added;
    }

    /** 批次读取原单、逐一核验来源、只写入未重复的草稿。 */
    @Transactional(rollbackFor = Exception.class)
    public int importPrices(MaterialPricingImportDTO input) {
        var kind = OrderKind.valueOf(input.getKind());
        requireSources(kind);
        var numbers = new HashSet<>(input.getOrderNos());
        check(numbers.size() == input.getOrderNos().size(), "请勿重复填写原单号");
        var sources = rules.importSources(input, resolver.resolve(kind.scope));
        check(sources.size() <= 100, "引价明细超过一百行，请分批办理");
        check(numbers.equals(sources.stream().map(MaterialPricingVO::getOrderNo).collect(Collectors.toSet())),
                "请核对原单号、审核状态、供应商及来源权限");
        var rows = sources.stream().map(row -> draft(input, row)).toList();
        for (var row : rows) {
            pricing.validateSources(row);
            check(validator.validate(BeanUtil.copy(row, MaterialPricingAddDTO.class)).isEmpty(),
                    "原单存在超出报价长度或精度的明细，请核对规格、色号、单位和价格");
        }
        var ids = rows.stream().map(MaterialPricingEntity::getMaterialId).collect(Collectors.toSet());
        var added = additions(rules.importExisting(input, ids), rows);
        for (var row : added) pricing.create(BeanUtil.copy(row, MaterialPricingAddDTO.class));
        RequestUtil.verifyCurrentSession();
        return added.size();
    }
}
