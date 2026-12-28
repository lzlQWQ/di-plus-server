package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemMaterialDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.PRODUCTION_ORDER;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 采购取用生产明细的边界。独立手工采购、旧单号文本和已有无版本关联不自动绑定。 */
@Component
@RequiredArgsConstructor
public class ProductionSourceBinding {
    private final TradeOrderDao orders;
    private final OrderLineDao lines;
    private final ProductionBomDao bom;
    private final ProductItemMaterialDao styleBom;
    private final DataScopeOperations scopes;
    private final OrderReferences refs;
    private final ProductItemColorDao colors;
    private final ProductItemSizeDao sizes;

    /** 同一用料行可按不同需求分批取用，不能重复计入同一生产行。 */
    private record Demand(Long order, String line, Long bom, Long material, Long requestLine) {}

    /** 明确解除来源时不能让旧行键残留。 */
    static void clear(OrderLineEntity row) {
        row.setSourceOrderVersion(null);
        row.setSourceBomId(null);
        row.setSourceLineIds(null);
    }

    /** 手工采购不得附带悬空来源键。 */
    static void rejectLooseKeys(OrderLineEntity row) {
        check(row.getSourceOrderVersion() == null && row.getSourceBomId() == null
                && row.getSourceLineIds() == null, "请先选择来源生产订单");
    }

    /** 只返回当前仍能查阅的款号关联，旧无行键单按已有生产款号编码复核。 */
    Set<Long> visibleStyles(List<OrderLineEntity> children, Set<Long> allowed, Set<String> keys) {
        if (allowed.isEmpty() || !keys.contains("sourceStyle")) return Set.of();
        // 导出可覆盖多张采购单，分批查询生产范围，避免超出 SQL 参数上限。
        var ids = new ArrayList<>(allowed);
        var sources = new HashMap<String, OrderLineEntity>();
        for (int start = 0; start < ids.size(); start += 500)
            sources.putAll(productionLines(new HashSet<>(ids.subList(start, Math.min(start + 500, ids.size()))), false));
        var styles = refs.sourceStyles(sources.values().stream().map(OrderLineEntity::getItemId).collect(Collectors.toSet()), false);
        var result = new HashSet<Long>();
        var legacy = new HashMap<Long, Set<String>>();
        for (var source : sources.values()) {
            if (!styles.containsKey(source.getItemId())) continue;
            var values = legacy.computeIfAbsent(source.getOrderId(), ignored -> new HashSet<>());
            values.add(source.getItemCode());
            values.add(styles.get(source.getItemId()));
        }
        for (var row : children) {
            if (row.getSourceOrderId() == null || !allowed.contains(row.getSourceOrderId())) continue;
            if (row.getSourceLineIds() == null || row.getSourceLineIds().isEmpty()) {
                var available = legacy.get(row.getSourceOrderId());
                if (available != null && available.contains(row.getStyleCode())) result.add(row.getId());
            } else if (row.getSourceLineIds().stream().map(sources::get).allMatch(line -> line != null
                    && row.getSourceOrderId().equals(line.getOrderId()) && styles.containsKey(line.getItemId()))) {
                result.add(row.getId());
            }
        }
        return result;
    }

    /** 仅可在单头范围检查后读取对应明细，写入验证使用当前读，避免事务旧快照。 */
    Map<String, OrderLineEntity> productionLines(Set<Long> ids, boolean lock) {
        var query = Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getItemId,
                        OrderLineEntity::getItemCode, OrderLineEntity::getPo, OrderLineEntity::getQuantity,
                        OrderLineEntity::getColorCode, OrderLineEntity::getColor, OrderLineEntity::getSizeName)
                .in(OrderLineEntity::getOrderId, ids).last(lock, "FOR SHARE");
        return lines.selectList(query).stream().collect(Collectors.toMap(v -> v.getId().toString(), Function.identity()));
    }

    /** 修改采购自有单价、采购量或备注不触发重新套用生产数据。 */
    static boolean unchanged(OrderLineEntity old, OrderLineEntity row) {
        return old != null && Objects.equals(old.getSourceOrderId(), row.getSourceOrderId())
                && Objects.equals(old.getSourceOrderVersion(), row.getSourceOrderVersion())
                && Objects.equals(old.getSourceBomId(), row.getSourceBomId())
                && Objects.equals(old.getSourceLineIds(), row.getSourceLineIds())
                && Objects.equals(old.getItemId(), row.getItemId())
                && Objects.equals(old.getProductionNo(), row.getProductionNo())
                && Objects.equals(old.getStyleCode(), row.getStyleCode()) && Objects.equals(old.getPo(), row.getPo())
                && Objects.equals(old.getOrderColor(), row.getOrderColor()) && Objects.equals(old.getOrderColorCode(), row.getOrderColorCode())
                && Objects.equals(old.getOrderSize(), row.getOrderSize()) && sameNumber(old.getOrderQty(), row.getOrderQty())
                && Objects.equals(old.getLineSeason(), row.getLineSeason()) && Objects.equals(old.getLineWave(), row.getLineWave());
    }

    /** 兼容数据库补零与网页去零。 */
    private static boolean sameNumber(BigDecimal first, BigDecimal second) {
        return first == null ? second == null : second != null && first.compareTo(second) == 0;
    }

    /** 先锁定变动来源的生产单头版本，再按实际行键回查款号、用料和订单数。 */
    void validate(List<OrderLineEntity> rows, Map<Long, OrderLineEntity> originals, Set<String> keys) {
        var demands = new HashSet<Demand>();
        var modified = new ArrayList<OrderLineEntity>();
        var ids = new TreeSet<Long>();
        for (var row : rows) {
            if (row.getSourceOrderId() == null) {
                rejectLooseKeys(row);
                continue;
            }
            var old = originals.get(row.getId());
            if (unchanged(old, row)) {
                if (row.getSourceLineIds() != null) register(demands, row, false);
                continue;
            }
            check(row.getSourceOrderVersion() != null && row.getSourceLineIds() != null
                    && !row.getSourceLineIds().isEmpty(), "生产来源缺少版本或明细，请重新选单或使用历史单号文本");
            ids.add(row.getSourceOrderId());
            modified.add(row);
        }
        if (modified.isEmpty()) return;
        check(keys.containsAll(List.of("sourceStyle", "productionNo", "po", "orderQty", "productionBom")),
                "缺少生产单、款号、PO、用料或件数查看权");
        modified.forEach(row -> register(demands, row, true));
        var header = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo, TradeOrderEntity::getVersion,
                        TradeOrderEntity::getSeason, TradeOrderEntity::getWave)
                .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name()).ne(TradeOrderEntity::getStatus, "CANCELLED")
                .in(TradeOrderEntity::getId, ids).orderByAsc(TradeOrderEntity::getId);
        var sources = orders.selectList(scopes.query(header, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId).last("FOR UPDATE"))
                .stream().collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
        for (var row : modified) {
            var order = sources.get(row.getSourceOrderId());
            check(order != null && (order.getVersion().equals(row.getSourceOrderVersion()) || row.getRequisitionLineId() != null),
                    "生产订单已修改、停用或不在范围内，请重新选单试算");
            check(order.getOrderNo().equals(row.getProductionNo()), "生产单号与来源不匹配");
            check(matches(row.getLineSeason(), order.getSeason()) && matches(row.getLineWave(), order.getWave()),
                    "季节或波段与生产订单不符");
        }
        // 即使原采购行的物料不变，重新取用生产来源也必须再次核对该物料的启用状态和对应档案范围。
        refs.items(modified.stream().map(OrderLineEntity::getItemId).collect(Collectors.toSet()), true);
        var details = productionLines(ids, true);
        var styles = refs.sourceStyles(modified.stream().flatMap(r -> r.getSourceLineIds().stream())
                .map(details::get).filter(Objects::nonNull).map(OrderLineEntity::getItemId).collect(Collectors.toSet()), true);
        var frozen = bom.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                .select(ProductionBomEntity::getId, ProductionBomEntity::getOrderId, ProductionBomEntity::getItemId,
                        ProductionBomEntity::getMaterialId, ProductionBomEntity::getPo,
                        ProductionBomEntity::getStyleColor, ProductionBomEntity::getStyleSize)
                .in(ProductionBomEntity::getOrderId, ids).last("FOR SHARE"));
        var colorNames = new HashMap<Long, Map<String, Set<String>>>();
        var sizeNames = new HashMap<Long, Map<String, Set<String>>>();
        if (!styles.isEmpty() && keys.contains("styleColors") && keys.contains("orderColor"))
            for (var c : colors.selectList(Wrappers.lambdaQuery(ProductItemColorEntity.class)
                    .select(ProductItemColorEntity::getItemId, ProductItemColorEntity::getCode, ProductItemColorEntity::getName)
                    .in(ProductItemColorEntity::getItemId, styles.keySet())))
                indexVariant(colorNames, c.getItemId(), c.getCode(), c.getName());
        if (!styles.isEmpty() && keys.contains("styleSizes") && keys.contains("orderSize"))
            for (var s : sizes.selectList(Wrappers.lambdaQuery(ProductItemSizeEntity.class)
                    .select(ProductItemSizeEntity::getItemId, ProductItemSizeEntity::getCode, ProductItemSizeEntity::getName)
                    .in(ProductItemSizeEntity::getItemId, styles.keySet())))
                indexVariant(sizeNames, s.getItemId(), s.getCode(), s.getName());
        var byId = frozen.stream().collect(Collectors.toMap(ProductionBomEntity::getId, Function.identity()));
        var fallback = new HashMap<Long, List<OrderLineEntity>>();
        for (var row : modified) {
            var itemId = checkLines(row, details, styles);
            if (row.getSourceBomId() != null) {
                check(keys.containsAll(List.of("bom.itemId", "bom.materialId", "bom.po", "bom.quantity",
                        "bom.styleColor", "bom.styleSize", "bom.unitName", "bom.lossRate")), "缺少订单 BOM 来源权限");
                var source = byId.get(row.getSourceBomId());
                checkBom(row, source, itemId, details);
                check(applies(row, details, keys, source.getStyleColor(), source.getStyleSize(),
                        colorNames.get(itemId), sizeNames.get(itemId)), "所选生产明细不适用该用料的款色或尺码");
            } else {
                check(keys.contains("styleBom"), "缺少款号用料查询权");
                check(frozen.stream().noneMatch(v -> row.getSourceOrderId().equals(v.getOrderId()) && itemId.equals(v.getItemId())),
                        "此款已保存订单 BOM，请重新选择订单用料");
                fallback.computeIfAbsent(itemId, ignored -> new ArrayList<>()).add(row);
            }
        }
        if (!fallback.isEmpty()) {
            for (var value : styleBom.selectList(Wrappers.lambdaQuery(ProductItemMaterialEntity.class)
                    .select(ProductItemMaterialEntity::getItemId, ProductItemMaterialEntity::getMaterialId,
                            ProductItemMaterialEntity::getStyleColor, ProductItemMaterialEntity::getStyleSize)
                    .in(ProductItemMaterialEntity::getItemId, fallback.keySet()).last("FOR SHARE"))) {
                var item = value.getItemId();
                fallback.get(item).removeIf(row -> Objects.equals(row.getItemId(), value.getMaterialId())
                        && applies(row, details, keys, value.getStyleColor(), value.getStyleSize(), colorNames.get(item), sizeNames.get(item)));
            }
            check(fallback.values().stream().allMatch(List::isEmpty), "物料不在该款号 BOM 中，请重新选单");
        }
    }

    /** 供计划与生产制单使用同一款色、款码编码和名称索引。 */
    public static void indexVariant(Map<Long, Map<String, Set<String>>> result, Long id, String code, String name) {
        if (StringUtils.isBlank(code)) return;
        var map = result.computeIfAbsent(id, k -> new HashMap<>());
        map.computeIfAbsent(code, k -> new HashSet<>()).add(code);
        if (StringUtils.isNotBlank(name)) map.computeIfAbsent(name, k -> new HashSet<>()).add(code);
    }

    /** 与前端一致，优先当前色名而非残留色号。名称歧义时禁止试算。 */
    public static boolean variant(String expected, String actual, Map<String, Set<String>> options) {
        if (StringUtils.isBlank(expected)) return true;
        if (StringUtils.isBlank(actual)) return false;
        if (options == null) return expected.equals(actual);
        var a = options.getOrDefault(expected, Set.of());
        var b = options.getOrDefault(actual, Set.of());
        check(a.size() <= 1 && b.size() <= 1, "款色或款码重名，请核对");
        return a.isEmpty() || b.isEmpty() ? expected.equals(actual) : a.equals(b);
    }

    static boolean applies(OrderLineEntity row, Map<String, OrderLineEntity> details, Set<String> keys,
            String color, String size, Map<String, Set<String>> colors, Map<String, Set<String>> sizes) {
        if (StringUtils.isNotBlank(color) && !(keys.contains("styleColors") && keys.contains("orderColor"))) return false;
        if (StringUtils.isNotBlank(size) && !(keys.contains("styleSizes") && keys.contains("orderSize"))) return false;
        for (var id : row.getSourceLineIds()) {
            var line = details.get(id);
            String current = StringUtils.defaultIfEmpty(line.getColor(), keys.contains("orderColorCode") ? line.getColorCode() : null);
            if (!variant(color, current, colors) || !variant(size, line.getSizeName(), sizes)) return false;
        }
        return true;
    }

    /** 每单每行每个用料来源只允许取用一次。已存历史行之间的重复不阻止无关编辑。 */
    private static void register(Set<Demand> seen, OrderLineEntity row, boolean validate) {
        for (var id : row.getSourceLineIds()) {
            boolean first = seen.add(new Demand(row.getSourceOrderId(), id, row.getSourceBomId(), row.getItemId(), row.getRequisitionLineId()));
            check(!validate || first, "同一生产行及用料已被重复选入，请核对来源");
        }
    }

    /** 合计必须来自同单同款的实际生产行。未获准写入的可选字段允许省略。 */
    static Long checkLines(OrderLineEntity row, Map<String, OrderLineEntity> details, Map<Long, String> styles) {
        var selected = row.getSourceLineIds().stream().map(details::get).toList();
        check(!selected.isEmpty() && selected.stream().allMatch(v -> v != null && row.getSourceOrderId().equals(v.getOrderId())),
                "来源明细不属于选中的生产订单");
        var first = selected.getFirst();
        var itemId = first.getItemId();
        check(itemId != null && styles.containsKey(itemId) && selected.stream().allMatch(v -> itemId.equals(v.getItemId())),
                "请使用同一可见款号的生产明细");
        check(matches(row.getStyleCode(), first.getItemCode()) || matches(row.getStyleCode(), styles.get(itemId)),
                "款号与所选生产明细不符");
        var qty = selected.stream().map(OrderLineEntity::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        check(row.getOrderQty() == null || sameNumber(qty, row.getOrderQty()), "订单数与选中生产明细的合计不符");
        check(Objects.equals(StringUtils.defaultString(row.getPo()), joined(selected, OrderLineEntity::getPo)),
                "PO 与选中生产明细不符");
        check(matches(row.getOrderColor(), joined(selected, OrderLineEntity::getColor))
                && matches(row.getOrderColorCode(), joined(selected, OrderLineEntity::getColorCode))
                && matches(row.getOrderSize(), joined(selected, OrderLineEntity::getSizeName)), "款色或尺码与生产明细不符");
        return itemId;
    }

    /** 来源 BOM 归属和专用 PO 均由服务端验证。 */
    static void checkBom(OrderLineEntity row, ProductionBomEntity source, Long itemId, Map<String, OrderLineEntity> details) {
        check(source != null && row.getSourceOrderId().equals(source.getOrderId()) && itemId.equals(source.getItemId())
                && source.getMaterialId().equals(row.getItemId()), "物料与所选生产订单 BOM 不符");
        if (StringUtils.isNotBlank(source.getPo())) {
            check(row.getSourceLineIds().stream().allMatch(id -> source.getPo().equals(details.get(id).getPo())),
                    "所选生产明细不适用该 BOM 的 PO");
        }
    }

    /** 保留选取顺序，不对 PO 文字拆分或推断关联。 */
    private static String joined(List<OrderLineEntity> rows, Function<OrderLineEntity, String> key) {
        return rows.stream().map(key).filter(StringUtils::isNotEmpty).distinct().collect(Collectors.joining(","));
    }

    /** 未填值不写回，已填值必须匹配来源。 */
    private static boolean matches(String actual, String expected) {
        return StringUtils.isBlank(actual) || actual.equals(expected);
    }
}
