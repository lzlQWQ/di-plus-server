package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionBomUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionReleaseDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionRatioPlanEntity;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;

import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 分区审核不替代原来的整单审核。每次只修改一个标记且占用整单版本。 */
public final class ProductionReview {
    private ProductionReview() {}

    /** 一对审撤共享一个标记，使用固定授权和审计文案。 */
    private record Step(String key, boolean on, String label) {}
    private static final Map<String, Step> STEPS = Map.ofEntries(
            Map.entry("submit", new Step("submitted", true, "提交生产订单")),
            Map.entry("withdraw", new Step("submitted", false, "撤回生产订单")),
            Map.entry("release", new Step("released", true, "下发生产订单")),
            Map.entry("recall", new Step("released", false, "撤回下发")),
            Map.entry("approveColors", new Step("colors", true, "审核款色")),
            Map.entry("unapproveColors", new Step("colors", false, "撤审款色")),
            Map.entry("approvePacking", new Step("packing", true, "审核箱规配比")),
            Map.entry("unapprovePacking", new Step("packing", false, "撤审箱规配比")),
            Map.entry("approveHours", new Step("hours", true, "审核工时")),
            Map.entry("unapproveHours", new Step("hours", false, "撤审工时")),
            Map.entry("approveInstructions", new Step("instructions", true, "审核生产说明")),
            Map.entry("unapproveInstructions", new Step("instructions", false, "撤审生产说明")),
            Map.entry("approveFabric", new Step("fabric", true, "审核面料用料")),
            Map.entry("unapproveFabric", new Step("fabric", false, "撤审面料用料")),
            Map.entry("approveAccessory", new Step("accessory", true, "审核辅料用料")),
            Map.entry("unapproveAccessory", new Step("accessory", false, "撤审辅料用料")));

    /** 变更日志不记录客户备注、价格和外部凭据。 */
    public static String operation(String action) {
        return STEPS.get(action).label();
    }

    static Set<String> marks(TradeOrderEntity row) {
        return row.getProductionReviews() == null ? Set.of() : row.getProductionReviews();
    }

    /** 任何入口都不能用整单更新、纯扩展更新或删除绕开提交和分区锁。 */
    static void editable(TradeOrderEntity row, TradeOrderUpdateDTO patch) {
        var values = marks(row);
        if (values.isEmpty()) return;
        check(!values.contains("submitted") && !values.contains("released"), "请先撤回提交或下发");
        check(patch != null, "请先撤审生产订单所有已审核分区");
        if (patch.getLines() != null) lineChange(row);
        if (patch.getRatioPlans() != null) check(!values.contains("packing"), "请先撤审箱规配比");
        if (patch.getMilestones() != null) check(!values.contains("hours"), "请先撤审工时");
        if (values.contains("instructions")) {
            var submitted = RequestUtil.getSubmittedProperties(patch);
            check(submitted == null || !submitted.contains("productionRemark") && !submitted.contains("packingRemark"),
                    "请先撤审生产说明");
        }
    }

    /** 涉及生产行的变更须先撤回相关审核。 */
    static void lineChange(TradeOrderEntity row) {
        var values = marks(row);
        check(!values.contains("released") && !values.contains("colors") && !values.contains("packing")
                && !values.contains("fabric") && !values.contains("accessory")
                && !("DRAFT".equals(row.getStatus()) && values.contains("submitted")), "请先撤回下发、提交及关联款色、箱规或用料审核");
    }

    /** 动态列独立存储，不参与用料实体比较。按旧行主键复核，不能由来参声明类别。 */
    static void bomExtensions(TradeOrderEntity previous, List<ProductionBomUpdateDTO> rows) {
        var flags = marks(previous);
        if (!flags.contains("fabric") && !flags.contains("accessory")) return;
        var frozen = new HashSet<Long>();
        for (var row : previous.getProductionBom()) {
            if (flags.contains(Boolean.TRUE.equals(row.getAccessoryFlag()) ? "accessory" : "fabric")) frozen.add(row.getId());
        }
        for (var patch : rows) {
            if (frozen.contains(patch.getId())) check(patch.getRowExtensions() == null || patch.getRowExtensions().isEmpty(),
                    "修改动态列前请先撤审对应面料或辅料用料");
        }
    }

    /** 混合用料不得因修改另一类别而丢掉已审核行。 */
    static void bomChange(TradeOrderEntity row, TradeOrderEntity previous) {
        if (previous == null || row.getProductionBom() == null) return;
        var values = marks(previous);
        for (boolean accessory : List.of(false, true)) {
            if (!values.contains(accessory ? "accessory" : "fabric")) continue;
            var old = previous.getProductionBom().stream().filter(r -> Boolean.TRUE.equals(r.getAccessoryFlag()) == accessory).toList();
            var next = row.getProductionBom().stream().filter(r -> Boolean.TRUE.equals(r.getAccessoryFlag()) == accessory).toList();
            check(old.equals(next), accessory ? "请先撤审辅料用料" : "请先撤审面料用料");
        }
    }

    /** 按需启用审核前置条件，旧单原有审核状态不回填。 */
    static void transition(TradeOrderEntity row, String action, AutomationService settings, ProductionSnapshots snapshots) {
        var flags = marks(row);
        if (Set.of("unapprove", "reject", "cancel").contains(action)) {
            check(!flags.contains("released"), "请先撤回生产下发");
            if ("cancel".equals(action)) check(!flags.contains("submitted"), "请先撤回提交");
            if (flags.contains("submitted")) {
                var next = new HashSet<>(flags);
                next.remove("submitted");
                row.setProductionReviews(next);
            }
        }
        if (!"approve".equals(action)) return;
        if (settings != null && Boolean.TRUE.equals(settings.get(ProductionReviewPolicies.SUBMIT)))
            check(flags.contains("submitted"), "请先提交生产订单");
        if (settings != null && Boolean.TRUE.equals(settings.get(ProductionReviewPolicies.REVIEW))) {
            check(flags.contains("colors"), "请先审核生产款色");
            snapshots.requireReviews(row, flags);
        }
    }

    static boolean hasInstructions(TradeOrderEntity row) {
        return StringUtils.isNotBlank(row.getProductionRemark()) || StringUtils.isNotBlank(row.getPackingRemark());
    }

    private record Group(Long style, String plan, String po, String color) {}

    private static int sameValue(List<ProductionRatioPlanEntity> rows, Function<ProductionRatioPlanEntity, Integer> get) {
        var values = rows.stream().map(get).filter(Objects::nonNull).filter(v -> v != 0).distinct().toList();
        check(values.size() <= 1, "同款同方案的 PO 和颜色内，箱数、包数与预下总数必须一致");
        return values.isEmpty() ? 0 : values.getFirst();
    }

    /** 与前端生成配码使用同一口径。多方案允许同款备选，但各方案的数量都须能对上实单。 */
    static void checkPacking(List<ProductionRatioPlanEntity> rows, List<OrderLineEntity> lines) {
        check(!rows.isEmpty(), "请先填写箱规配比");
        var groups = rows.stream().collect(Collectors.groupingBy(row -> new Group(row.getItemId(), row.getPlanName(),
                StringUtils.stripToEmpty(row.getPo()), StringUtils.stripToEmpty(row.getColor()))));
        for (var entry : groups.entrySet()) {
            var key = entry.getKey();
            var plan = entry.getValue();
            var packs = sameValue(plan, ProductionRatioPlanEntity::getPackCount);
            var boxes = Math.max(1, sameValue(plan, ProductionRatioPlanEntity::getBoxCount));
            var total = sameValue(plan, ProductionRatioPlanEntity::getPlannedQty);
            var ratios = plan.stream().map(ProductionRatioPlanEntity::getRatio).reduce(BigDecimal.ZERO, BigDecimal::add);
            var loose = plan.stream().map(ProductionRatioPlanEntity::getLooseQty).filter(Objects::nonNull).mapToLong(Integer::longValue).sum();
            var perBox = ratios.multiply(BigDecimal.valueOf(boxes));
            if (packs == 0 && total > loose && perBox.signum() > 0) {
                var inferred = BigDecimal.valueOf(total - loose).divideAndRemainder(perBox);
                check(inferred[1].signum() == 0 && inferred[0].compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) <= 0,
                        "预下总数不能按箱规分成整数包");
                packs = inferred[0].intValueExact();
            }
            long count = (long) packs * boxes;
            check(count > 0 && count <= Integer.MAX_VALUE && (total == 0 ||
                    ratios.multiply(BigDecimal.valueOf(count)).add(BigDecimal.valueOf(loose)).compareTo(BigDecimal.valueOf(total)) == 0),
                    "请核对预下总数、箱数、包数与散件数");
            for (var row : plan) {
                var quantity = row.getRatio().multiply(BigDecimal.valueOf(count))
                        .add(BigDecimal.valueOf(Objects.requireNonNullElse(row.getLooseQty(), 0)));
                var matched = lines.stream().filter(l -> Objects.equals(l.getItemId(), key.style())
                        && key.po().equals(StringUtils.stripToEmpty(l.getPo()))
                        && key.color().equals(StringUtils.stripToEmpty(l.getColor()))
                        && Objects.equals(row.getSizeName(), l.getSizeName())).toList();
                check(quantity.stripTrailingZeros().scale() <= 0 && matched.size() == 1
                        && quantity.compareTo(matched.getFirst().getQuantity()) == 0, "箱规件数与实际配码不一致，请先按方案生成配码并核对");
            }
        }
    }

    /** 先拒绝重复或不完整的版本，避免同一张订单重复下发。 */
    static List<OrderActionDTO> releaseList(ProductionReleaseDTO input) {
        var orders = new java.util.TreeMap<Long, OrderActionDTO>();
        var list = new java.util.ArrayList<OrderActionDTO>();
        list.add(input);
        if (input.getOthers() != null) list.addAll(input.getOthers());
        check(list.size() <= 50, "最多同时下发 50 张订单");
        for (var row : list) {
            check(row != null && row.getId() != null && row.getId() > 0 && row.getVersion() != null && row.getVersion() >= 0,
                    "请核对生产订单及版本");
            check(orders.put(row.getId(), row) == null, "不能重复下发同一生产订单");
        }
        return List.copyOf(orders.values());
    }

    /** 固定控制器路由传入动作，业务层再次验证操作及字段。 */
    static void apply(TradeOrderEntity row, List<OrderLineEntity> lines, String action, FieldAccess fields,
                      OrderReferences refs, ProductionSnapshots snapshots) {
        var step = STEPS.get(action);
        check(step != null && DemandLedger.allowed("order:productionorder:query")
                && DemandLedger.allowed("order:productionorder:" + action), "无权执行此生产订单操作");
        check(fields.canView("fabricPurchase", "status") && fields.canView("productionReview", step.key()),
                "缺少该审核状态的查看权限");
        check(!"PENDING".equals(row.getAdjustmentStatus()), "请先处理待审批调整");
        var flags = new HashSet<>(marks(row));
        boolean draft = "DRAFT".equals(row.getStatus());
        boolean approved = "APPROVED".equals(row.getStatus()) || "FINANCED".equals(row.getStatus());
        check(flags.contains(step.key()) != step.on(), "生产订单状态已变化，请刷新");
        check(!flags.contains("released") || "recall".equals(action), "请先撤回下发");
        if ("submitted".equals(step.key())) {
            check(draft, "仅待审核订单可提交和撤回提交");
        } else if ("released".equals(step.key())) {
            check(approved, "只有已审核且未结案的生产订单可以下发或撤回");
            check(fields.canView("fabricPurchase", "factoryId") && fields.canView("fabricPurchase", "partyId"),
                    "请核对加工厂与客户查看权限");
            if (step.on()) refs.checkReleaseTarget(row);
        } else {
            check(draft || approved, "当前订单状态不支持分区审核");
            if (!step.on()) check(!row.planLocked(), "请先撤审物料计划并取消备料确认");
            if (step.on()) snapshots.reviewSection(row, lines, step.key());
        }
        if (step.on()) flags.add(step.key());
        else flags.remove(step.key());
        row.setProductionReviews(flags);
    }
}
