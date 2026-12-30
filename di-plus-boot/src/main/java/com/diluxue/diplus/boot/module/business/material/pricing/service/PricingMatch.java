package com.diluxue.diplus.boot.module.business.material.pricing.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.pricing.dao.MaterialPricingDao;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.MaterialPricingMatchDTO;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.impl.ProductionSourceBinding;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import static com.diluxue.diplus.boot.module.business.material.pricing.service.MaterialPricingService.*;

/**
 * 按单据批量加载阶梯，保存前复核权限，已保存的价格和损耗不随规则变更重算。
 * @author Codex
 * @since 2026/12/28
 */
@Component
@RequiredArgsConstructor
public class PricingMatch {
    private final MaterialPricingDao rules;
    private final FieldAccess fields;
    private final MaterialPricingService pricing;
    private final ProductItemColorDao colors;
    private final ProductItemSizeDao sizes;

    /** 精确规格优先，其次精确色号，随后使用含下限的最高门槛及最新生效日。 */
    static MaterialPricingEntity choose(List<MaterialPricingEntity> rows, MaterialPricingMatchDTO input) {
        return choose(rows, input, false, null);
    }

    /** 旧损耗区间左开右闭，采购和普通损耗仍含下限。传入分类只能取该分类自身的规则。 */
    static MaterialPricingEntity choose(List<MaterialPricingEntity> rows, MaterialPricingMatchDTO input,
            boolean range, Long categoryId) {
        if (rows == null || input.getQuantity() == null || input.getDate() == null) return null;
        var order = Comparator.comparing((MaterialPricingEntity row) -> StringUtils.isNotBlank(row.getSpec()))
                .thenComparing(row -> StringUtils.isNotBlank(row.getColorCode()))
                .thenComparing(MaterialPricingEntity::getMinQty).thenComparing(MaterialPricingEntity::getValidFrom);
        return rows.stream().filter(row -> active(row.getStatus()))
                .filter(row -> Objects.equals(row.getCategoryId(), categoryId)
                        && (categoryId != null || Objects.equals(row.getMaterialId(), input.getMaterialId()))
                        && Objects.equals(row.getSupplierId(), input.getSupplierId())
                        && Objects.equals(row.getCurrencyId(), input.getCurrencyId())
                        && row.getUnitName().equals(StringUtils.strip(input.getUnitName())))
                .filter(row -> row.getSpec().isEmpty() || row.getSpec().equals(StringUtils.strip(input.getSpec())))
                .filter(row -> row.getColorCode().isEmpty() || row.getColorCode().equals(StringUtils.strip(input.getColorCode())))
                .filter(row -> range
                        ? row.getMinQty().compareTo(input.getQuantity()) < 0
                                && (row.getMaxQty() == null || row.getMaxQty().compareTo(input.getQuantity()) >= 0)
                        : row.getMaxQty() == null && row.getFixedLoss() == null && row.getMinQty().compareTo(input.getQuantity()) <= 0)
                .filter(row -> !row.getValidFrom().isAfter(input.getDate())
                        && (row.getValidTo() == null || !row.getValidTo().isBefore(input.getDate())))
                .max(order).orElse(null);
    }

    /** 固定量按该用料实际件数合计一次，转成现有用料计划的八位百分比快照。 */
    static BigDecimal rate(MaterialPricingEntity row, MaterialPricingMatchDTO input) {
        if (row.getFixedLoss() == null) return row.getLossRate();
        check(input.getSingleQty() != null && input.getSingleQty().signum() > 0 && input.getQuantity().signum() > 0,
                "固定损耗需要正数件数和单耗");
        var base = input.getQuantity().multiply(input.getSingleQty());
        var rate = row.getFixedLoss().movePointRight(2).divide(base, 8, RoundingMode.HALF_UP);
        check(rate.precision() - rate.scale() <= 12 && (rate.signum() > 0 || row.getFixedLoss().signum() == 0),
                "固定损耗折算超出损耗率可保存精度");
        return rate;
    }

    /** 只查询同供应商、币种和开单日的采购价。 */
    private Map<Long, List<MaterialPricingEntity>> tiers(Set<Long> ids, TradeOrderEntity header) {
        if (ids.isEmpty()) return Map.of();
        var wrapper = Wrappers.lambdaQuery(MaterialPricingEntity.class).in(MaterialPricingEntity::getStatus, "APPROVED", "FINANCED")
                .in(MaterialPricingEntity::getMaterialId, ids).le(MaterialPricingEntity::getValidFrom, header.getOrderDate())
                .and(q -> q.isNull(MaterialPricingEntity::getValidTo).or()
                        .ge(MaterialPricingEntity::getValidTo, header.getOrderDate()));
        wrapper.eq(MaterialPricingEntity::getSupplierId, header.getPartyId());
        if (header.getCurrencyId() != null) wrapper.eq(MaterialPricingEntity::getCurrencyId, header.getCurrencyId());
        else wrapper.isNull(MaterialPricingEntity::getCurrencyId);
        return rules.selectList(wrapper).stream().collect(Collectors.groupingBy(MaterialPricingEntity::getMaterialId));
    }

    /** 旧行单价变更和新行偏离规则都需要独立调价权限，原价不得被客端绕过。 */
    static boolean manual(OrderLineEntity old, OrderLineEntity line, MaterialPricingEntity chosen) {
        return old != null ? !samePrice(old.getPrice(), line.getPrice())
                : chosen != null && line.getPrice() != null && !samePrice(line.getPrice(), chosen.getPrice());
    }

    /** 仅空价转入行需要公司开关。直接录入、已带价行仍执行原有匹配与调价校验。 */
    private static boolean blankConversion(OrderLineEntity line) {
        return line.getId() == null && line.getPrice() == null
                && (line.getRequisitionLineId() != null || line.getSourceBomId() != null);
    }

    /**
     * 排除历史行及没有明确物料色号的行，只为缺少供方颜色或色号的新行读取策略。
     * @param line 本次采购明细
     * @return 是否需要核对供方颜色
     */
    private static boolean missingColor(OrderLineEntity line) {
        // 空白值按未填写处理，已保存单价调整也不得重取颜色。
        return line.getId() == null && StringUtils.isNotBlank(line.getColorCode())
                && (StringUtils.isBlank(line.getSupplierColor()) || StringUtils.isBlank(line.getSupplierColorCode()));
    }

    /**
     * 按相同规格和物料色号的有效报价补空。先核对来源与目标授权，再防止手填色号与报价颜色混配。
     * @param line 尚未保存的采购行
     * @param rule 本次采购匹配到的有效阶梯
     * @return 是否带入供方资料，带入时必须随采购单复核规则版本
     */
    private boolean fillSupplierColor(OrderLineEntity line, MaterialPricingEntity rule) {
        // 通配报价仍能取价，不能用其颜色建立具体色号对应关系。
        if (!rule.getColorCode().equals(StringUtils.strip(line.getColorCode()))
                || !rule.getSpec().equals(StringUtils.stripToEmpty(line.getSpec()))) return false;
        // 开放调用须同时获准读取定价来源，不能仅凭采购新增权限带入报价字段。
        RequestUtil.requireOpenRoute("GET /openapi/material/pricing/matches");
        // 颜色与色号成对比对，不能只授权其中一侧后推断另一侧内容。
        require(Stream.of("supplierColor", "supplierColorCode").allMatch(key -> fields.canView(RESOURCE, key)
                && fields.canView("fabricPurchaseLine", key) && fields.canEdit("fabricPurchaseLineCreate", key)));
        // 采购转入可只读取颜色而不赋价，仍要检查所有参与匹配的原单字段。
        require(Stream.of("partyId", "currencyId", "orderDate").allMatch(key -> fields.canView("fabricPurchase", key))
                && Stream.of("itemId", "unitName", "spec", "colorCode", "quantity").allMatch(key -> fields.canView("fabricPurchaseLine", key)));
        // 有手工值时只接受双方一致的另一半，避免把一个色号与另一报价的颜色拼在一起。
        if (StringUtils.isNotBlank(line.getSupplierColor()) && !line.getSupplierColor().strip().equals(rule.getSupplierColor())
                || StringUtils.isNotBlank(line.getSupplierColorCode()) && !line.getSupplierColorCode().strip().equals(rule.getSupplierColorCode())) {
            return false;
        }
        // 每个空白列分别判断，报价未维护的内容继续留空。
        boolean name = StringUtils.isBlank(line.getSupplierColor()) && StringUtils.isNotBlank(rule.getSupplierColor());
        // 两个值均来自同一条报价，不额外跨档回退。
        boolean code = StringUtils.isBlank(line.getSupplierColorCode()) && StringUtils.isNotBlank(rule.getSupplierColorCode());
        // 仅在当前保存事务内补齐，报价版本变化时由统一校验回滚整单。
        if (name) line.setSupplierColor(rule.getSupplierColor());
        if (code) line.setSupplierColorCode(rule.getSupplierColorCode());
        return name || code;
    }

    /** 所有采购入口经过同一校验。分别控制补色、空价赋值及手动调价，锁定本次引用的每条有效规则。 */
    public int purchase(TradeOrderEntity header, List<OrderLineEntity> lines, List<OrderLineEntity> existing) {
        var originals = new HashMap<Long, OrderLineEntity>();
        existing.forEach(v -> originals.put(v.getId(), v));
        boolean defaults = lines.stream().anyMatch(PricingMatch::blankConversion) && pricing.useDefaultPrice();
        // 转入行可以只补色。两项自动化共用同一批有效报价，不重复读库。
        boolean colorsEnabled = lines.stream().anyMatch(PricingMatch::missingColor) && pricing.useSupplierColor();
        // 已保存的采购行不会触发自动化，空价转入行按两个开关分别核准。
        var ids = lines.stream().filter(line -> line.getId() == null && (defaults || !blankConversion(line)
                        || colorsEnabled && missingColor(line)))
                .map(OrderLineEntity::getItemId).collect(Collectors.toSet());
        var candidates = tiers(ids, header);
        var matched = new TreeMap<Long, Integer>();
        int adjusted = 0;
        for (var line : lines) {
            var old = originals.get(line.getId());
            MaterialPricingEntity chosen = null;
            // 核对每一行，禁止同物料混合批次中其他行的取价权限影响此行。
            boolean priceEnabled = defaults || !blankConversion(line);
            // 确认采购行仍有未填供方颜色。
            boolean colorEnabled = colorsEnabled && missingColor(line);
            if (line.getId() == null && (priceEnabled || colorEnabled) && candidates.containsKey(line.getItemId())) {
                var input = new MaterialPricingMatchDTO();
                input.setMaterialId(line.getItemId());
                input.setCurrencyId(header.getCurrencyId());
                input.setSupplierId(header.getPartyId());
                input.setDate(header.getOrderDate());
                input.setQuantity(line.getQuantity());
                input.setUnitName(line.getUnitName());
                input.setSpec(line.getSpec());
                input.setColorCode(line.getColorCode());
                chosen = choose(candidates.get(line.getItemId()), input);
            }
            // 单独补色时也复核报价范围、来源和版本，不因转入行保持空价而略过。
            if (chosen != null && colorEnabled && fillSupplierColor(line, chosen)) {
                matched.put(chosen.getId(), chosen.getVersion());
            }
            // 单价开关独立于补色，申购或生产转入不应被补色动作顺带赋价。
            if (chosen != null && priceEnabled) {
                require(fields.canEdit("fabricPurchaseLineCreate", "price")
                        && Stream.of("itemId", "unitName", "spec", "colorCode", "price", "quantity")
                                .allMatch(key -> fields.canView("fabricPurchaseLine", key))
                        && Stream.of("partyId", "currencyId", "orderDate").allMatch(key -> fields.canView("fabricPurchase", key)));
                matched.put(chosen.getId(), chosen.getVersion());
                if (line.getPrice() == null) line.setPrice(chosen.getPrice());
            }
            if (manual(old, line, chosen)) {
                require(allowed("material:pricing:adjust") && fields.canView("fabricPurchaseLine", "price")
                        && fields.canEdit(old == null ? "fabricPurchaseLineCreate" : "fabricPurchaseLine", "price"));
                adjusted++;
            }
        }
        verifyMatched(matched, true);
        return adjusted;
    }

    /** 保存事务内复核实际命中的规则与关联来源权限。 */
    private void verifyMatched(Map<Long, Integer> matched, boolean purchase) {
        if (matched.isEmpty()) return;
        pricing.requireMatchFields(purchase);
        require(pricing.extensionIds(List.copyOf(matched.keySet())).size() == matched.size());
        check(rules.lockApproved(matched).size() == matched.size(), "请核对阶梯规则、关联档案状态及物料色号是否唯一后重新匹配");
    }

    /** 旧版订单用料的色号可带中文名称，只有末尾括号成对出现才去掉名称。 */
    static String colorCode(String text) {
        String value = StringUtils.stripToEmpty(text);
        int start = value.endsWith(")") ? value.lastIndexOf('(') : value.endsWith("）") ? value.lastIndexOf('（') : -1;
        return start >= 0 && start < value.length() - 2 ? value.substring(start + 1, value.length() - 1).strip() : value;
    }

    /** 与用料计划一致，按同一款号、PO、款色和款码筛选实际件数。 */
    static BigDecimal pieces(ProductionBomEntity bom, List<OrderLineEntity> details, Map<String, Set<String>> colors,
            Map<String, Set<String>> sizes) {
        return details.stream().filter(line -> Objects.equals(bom.getItemId(), line.getItemId()))
                .filter(line -> StringUtils.isBlank(bom.getPo()) || bom.getPo().equals(line.getPo()))
                .filter(line -> ProductionSourceBinding.variant(bom.getStyleColor(),
                        StringUtils.defaultIfEmpty(line.getColor(), line.getColorCode()), colors))
                .filter(line -> ProductionSourceBinding.variant(bom.getStyleSize(), line.getSizeName(), sizes))
                .map(OrderLineEntity::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** 只处理新增用料。原计划、已分配的来源和旧行继续沿用原损耗。 */
    public void production(TradeOrderEntity header, List<OrderLineEntity> details) {
        if (header.getProductionBom() == null) return;
        var rows = header.getProductionBom().stream().filter(row -> row.getId() == null).toList();
        if (rows.isEmpty()) return;
        var candidates = pricing.lossTiers(rows.stream().map(ProductionBomEntity::getMaterialId).collect(Collectors.toSet()),
                header.getOrderDate(), true);
        var target = rows.stream().filter(row -> candidates.contains(row.getMaterialId())).toList();
        if (target.isEmpty()) return;
        var styles = target.stream().map(ProductionBomEntity::getItemId).collect(Collectors.toSet());
        var variants = new HashMap<Long, Map<String, Set<String>>>();
        var dimensions = new HashMap<Long, Map<String, Set<String>>>();
        if (target.stream().anyMatch(row -> StringUtils.isNotBlank(row.getStyleColor()))) {
            require(allowed("product:item:query") && fields.canView("productItem", "colors")
                    && fields.canView("productionOrderLine", "color") && fields.canView("productionOrderLine", "colorCode"));
            for (var row : colors.selectList(Wrappers.lambdaQuery(ProductItemColorEntity.class)
                    .in(ProductItemColorEntity::getItemId, styles)))
                ProductionSourceBinding.indexVariant(variants, row.getItemId(), row.getCode(), row.getName());
        }
        if (target.stream().anyMatch(row -> StringUtils.isNotBlank(row.getStyleSize()))) {
            require(allowed("product:item:query") && fields.canView("productItem", "sizes")
                    && fields.canView("productionOrderLine", "sizeName"));
            for (var row : sizes.selectList(Wrappers.lambdaQuery(ProductItemSizeEntity.class)
                    .in(ProductItemSizeEntity::getItemId, styles)))
                ProductionSourceBinding.indexVariant(dimensions, row.getItemId(), row.getCode(), row.getName());
        }
        var matched = new TreeMap<Long, Integer>();
        for (var bom : target) {
            var input = new MaterialPricingMatchDTO();
            input.setMaterialId(bom.getMaterialId());
            input.setUnitName(bom.getUnitName());
            input.setDate(header.getOrderDate());
            input.setSpec(bom.getSpecName());
            input.setColorCode(colorCode(bom.getColorNumber()));
            input.setQuantity(pieces(bom, details, variants.get(bom.getItemId()), dimensions.get(bom.getItemId())));
            if (input.getQuantity().signum() == 0) continue;
            var chosen = candidates.choose(input);
            if (chosen == null) continue;
            require(fields.canEdit("productionOrderBomCreate", "lossRate") && fields.canView("productionOrder", "orderDate")
                    && Stream.of("materialId", "itemId", "unitName", "specName", "colorNumber", "styleColor", "styleSize", "po", "lossRate")
                            .allMatch(key -> fields.canView("productionOrderBom", key))
                    && Stream.of("itemId", "quantity", "po").allMatch(key -> fields.canView("productionOrderLine", key)));
            matched.put(chosen.getId(), chosen.getVersion());
            pricing.requireLossAccess(candidates, input.getMaterialId(), chosen);
            if (chosen.getFixedLoss() != null) {
                require(fields.canView("productionOrderBom", "quantity"));
                input.setSingleQty(bom.getQuantity());
            }
            bom.setLossRate(rate(chosen, input));
        }
        verifyMatched(matched, false);
    }

    /** 成功落库后登记手工调价，日志不保留行号、原价或调整后价格。 */
    public void recordAdjustment(Long orderId, int count) {
        pricing.recordAdjusted(orderId, count);
    }
}
