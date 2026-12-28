package com.diluxue.diplus.boot.module.business.material.pricing.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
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
        if (rows == null || input.getQuantity() == null || input.getDate() == null) return null;
        var order = Comparator.comparing((MaterialPricingEntity row) -> StringUtils.isNotBlank(row.getSpec()))
                .thenComparing(row -> StringUtils.isNotBlank(row.getColorCode()))
                .thenComparing(MaterialPricingEntity::getMinQty).thenComparing(MaterialPricingEntity::getValidFrom);
        return rows.stream().filter(row -> "APPROVED".equals(row.getStatus()))
                .filter(row -> Objects.equals(row.getMaterialId(), input.getMaterialId())
                        && Objects.equals(row.getSupplierId(), input.getSupplierId())
                        && Objects.equals(row.getCurrencyId(), input.getCurrencyId())
                        && row.getUnitName().equals(StringUtils.strip(input.getUnitName())))
                .filter(row -> row.getSpec().isEmpty() || row.getSpec().equals(StringUtils.strip(input.getSpec())))
                .filter(row -> row.getColorCode().isEmpty() || row.getColorCode().equals(StringUtils.strip(input.getColorCode())))
                .filter(row -> row.getMinQty().compareTo(input.getQuantity()) <= 0
                        && !row.getValidFrom().isAfter(input.getDate())
                        && (row.getValidTo() == null || !row.getValidTo().isBefore(input.getDate())))
                .max(order).orElse(null);
    }

    /** 只查询同供应商、币种和开单日的规则。无供应商表示查用料损耗。 */
    private Map<Long, List<MaterialPricingEntity>> tiers(Set<Long> ids, TradeOrderEntity header, boolean purchase) {
        if (ids.isEmpty()) return Map.of();
        var wrapper = Wrappers.lambdaQuery(MaterialPricingEntity.class).eq(MaterialPricingEntity::getStatus, "APPROVED")
                .in(MaterialPricingEntity::getMaterialId, ids).le(MaterialPricingEntity::getValidFrom, header.getOrderDate())
                .and(q -> q.isNull(MaterialPricingEntity::getValidTo).or()
                        .ge(MaterialPricingEntity::getValidTo, header.getOrderDate()));
        if (purchase) wrapper.eq(MaterialPricingEntity::getSupplierId, header.getPartyId());
        else wrapper.isNull(MaterialPricingEntity::getSupplierId);
        if (purchase && header.getCurrencyId() != null) wrapper.eq(MaterialPricingEntity::getCurrencyId, header.getCurrencyId());
        else wrapper.isNull(MaterialPricingEntity::getCurrencyId);
        return rules.selectList(wrapper).stream().collect(Collectors.groupingBy(MaterialPricingEntity::getMaterialId));
    }

    /** 旧行单价变更和新行偏离规则都需要独立调价权限，原价不得被客端绕过。 */
    static boolean manual(OrderLineEntity old, OrderLineEntity line, MaterialPricingEntity chosen) {
        return old != null ? !samePrice(old.getPrice(), line.getPrice())
                : chosen != null && line.getPrice() != null && !samePrice(line.getPrice(), chosen.getPrice());
    }

    /** 所有采购入口经过同一校验。空价的新行才自动赋值；记录手动调价的行数。 */
    public int purchase(TradeOrderEntity header, List<OrderLineEntity> lines, List<OrderLineEntity> existing) {
        var originals = new HashMap<Long, OrderLineEntity>();
        existing.forEach(v -> originals.put(v.getId(), v));
        var ids = lines.stream().filter(v -> v.getId() == null).map(OrderLineEntity::getItemId).collect(Collectors.toSet());
        var candidates = tiers(ids, header, true);
        var matched = new HashSet<Long>();
        int adjusted = 0;
        for (var line : lines) {
            var old = originals.get(line.getId());
            MaterialPricingEntity chosen = null;
            if (old == null && candidates.containsKey(line.getItemId())) {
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
            if (chosen != null) {
                require(fields.canEdit("fabricPurchaseLineCreate", "price")
                        && Stream.of("itemId", "unitName", "spec", "colorCode", "price", "quantity")
                                .allMatch(key -> fields.canView("fabricPurchaseLine", key))
                        && Stream.of("partyId", "currencyId", "orderDate").allMatch(key -> fields.canView("fabricPurchase", key)));
                matched.add(chosen.getId());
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
    private void verifyMatched(Set<Long> matched, boolean purchase) {
        if (matched.isEmpty()) return;
        pricing.requireMatchFields(purchase);
        require(pricing.extensionIds(List.copyOf(matched)).size() == matched.size());
        check(rules.lockApproved(matched).size() == matched.size(), "阶梯规则或关联档案已停用，请重新匹配");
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
        var candidates = tiers(rows.stream().map(ProductionBomEntity::getMaterialId).collect(Collectors.toSet()), header, false);
        if (candidates.isEmpty()) return;
        var target = rows.stream().filter(row -> candidates.containsKey(row.getMaterialId())).toList();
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
        var matched = new HashSet<Long>();
        for (var bom : target) {
            var input = new MaterialPricingMatchDTO();
            input.setMaterialId(bom.getMaterialId());
            input.setUnitName(bom.getUnitName());
            input.setDate(header.getOrderDate());
            input.setSpec(bom.getSpecName());
            input.setColorCode(colorCode(bom.getColorNumber()));
            input.setQuantity(pieces(bom, details, variants.get(bom.getItemId()), dimensions.get(bom.getItemId())));
            if (input.getQuantity().signum() == 0) continue;
            var chosen = choose(candidates.get(bom.getMaterialId()), input);
            if (chosen == null) continue;
            require(fields.canEdit("productionOrderBomCreate", "lossRate") && fields.canView("productionOrder", "orderDate")
                    && Stream.of("materialId", "itemId", "unitName", "specName", "colorNumber", "styleColor", "styleSize", "po", "lossRate")
                            .allMatch(key -> fields.canView("productionOrderBom", key))
                    && Stream.of("itemId", "quantity", "po").allMatch(key -> fields.canView("productionOrderLine", key)));
            matched.add(chosen.getId());
            bom.setLossRate(chosen.getLossRate());
        }
        verifyMatched(matched, false);
    }

    /** 成功落库后登记手工调价，日志不保留行号、原价或调整后价格。 */
    public void recordAdjustment(Long orderId, int count) {
        pricing.recordAdjusted(orderId, count);
    }
}
