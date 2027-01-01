package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.cooperation.constant.BuyReceiptState;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationAllocationDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationVO;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeService;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.OrderLineVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.*;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService.granted;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService.require;
import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.ACCESSORY_PURCHASE;
import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.FABRIC_PURCHASE;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;
import static java.math.BigDecimal.ZERO;

/**
 * 串联物料加工、库存和采购。加工单锁是占用额度的串行化边界，进度始终由有效单据还原。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
public class ProcessingService {
    private final CooperationService cooperation;
    private final CooperationDocumentDao documents;
    private final CooperationLineDao lines;
    private final CooperationReferences references;
    private final FieldAccess fields;
    private final TradeOrderDao orders;
    private final DataScopeOperations scopes;
    private final MaterialItemDao materials;
    private final DictDataDao dictionaries;
    private final NoticeService notices;
    private final CooperationAllocationDao allocations;
    private final ProductionBomDao productionBoms;

    /** 按已核实的单头键分批查明细，批量大小不限制累计的单据数。 */
    private static final int RECEIPT_BATCH = 300;

    /** 已领减退料 -> 加上有效采购占用 -> 负结余按零展示和拦截。统一使用采购单位。 */
    static BigDecimal available(BigDecimal plan, BigDecimal issued, BigDecimal reserved, BigDecimal returned, BigDecimal purchased) {
        // 异常的超退数量不能产生额外可采购额度。
        return plan.subtract(issued.subtract(returned).max(ZERO)).subtract(reserved).subtract(purchased).max(ZERO);
    }

    /** 一种出入库的授权结果，缺权时不得按零展示。 */
    private record Movements(boolean visible, List<CooperationLine> rows, Map<Long, BigDecimal> reserved) {
        /** 没有匹配单据 -> 区分零值和缺权 -> 两类数量同步裁剪。 */
        Movements(boolean visible) {
            this(visible, List.of(), visible ? Map.of() : null);
        }
        /** 遍历已过账行 -> 直接来源按加工行汇总，退料改按原领料对应的加工行汇总。 */
        Map<Long, BigDecimal> totals(Map<Long, Long> parents) {
            // 以加工单原料或产出行作为累计维度。
            var totals = new HashMap<Long, BigDecimal>();
            for (var line : rows) {
                // 退料单要向上追溯两级。
                Long key = parents == null ? line.sourceLineId : parents.get(line.sourceLineId);
                if (key != null) totals.merge(key, line.quantity, BigDecimal::add);
            }
            return totals;
        }
    }

    /** 检查操作和字段 -> 批量查直接下游 -> 逐批验证已过账单的仓库和部门范围。 */
    private Movements movements(CooperationKind kind, Set<Long> keys, boolean display) {
        // 即使暂未过账，缺权时也不输出零值。
        if (!granted(kind.permission + "query") || !List.of("sourceId", "sourceLineId", "quantity", "status", "warehouseId")
                .stream().allMatch(key -> cooperation.authorized(kind, key))) return new Movements(false);
        // 退料支持多种领料来源。必须逐类核验实际父单的单号与行类型，不可借用另一类领料权限。
        if ((kind.pick() || kind == processin)
                && !(cooperation.authorized(kind, "number") && cooperation.authorized(kind, "lineType"))) {
            return new Movements(false);
        }
        if (keys.isEmpty()) return new Movements(true);
        // 先取得候选单头和来源键，未完成授权之前不输出任何数量。
        var children = lines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .select(CooperationLine::getId, CooperationLine::getDocumentId, CooperationLine::getSourceLineId, CooperationLine::getQuantity)
                .in(CooperationLine::getSourceLineId, keys));
        if (children.isEmpty()) return new Movements(true);
        // 退料和核销均可引用领料行，必须按单头类别区分。
        var heads = documents.selectList(Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getStatus)
                .eq(CooperationDocument::getKind, kind.name()).ne(CooperationDocument::getStatus, "VOID")
                .eq(!kind.pick(), CooperationDocument::getStatus, "POSTED")
                .in(CooperationDocument::getId, children.stream().map(CooperationLine::getDocumentId).collect(Collectors.toSet())))
                .stream().collect(Collectors.toMap(CooperationDocument::getId, CooperationDocument::getStatus));
        if (heads.isEmpty()) return new Movements(true);
        // 校验仓库及单据范围的交集，范围不完整时隐藏整个指标。
        var query = cooperation.criteria(kind).in(CooperationDocument::getId, heads.keySet());
        // 避免通过进度、配库预览或可采购量反推出当前无权访问的触发入库单占用。
        query.select(CooperationDocument::getId, CooperationDocument::getSourceId, CooperationDocument::getAutoTriggerId);
        var visible = documents.selectList(cooperation.scoped(kind, query, display));
        if (visible.size() != heads.size() || cooperation.readableIssues(kind, visible).size() != heads.size()) {
            return new Movements(false);
        }
        // 领料草稿和已审未过账单独占用，尚未实际领出，不能提前冲退。
        var reserved = new HashMap<Long, BigDecimal>();
        // 过账行保留原键，用于反查退料。
        var posted = new ArrayList<CooperationLine>();
        for (var row : children) {
            // 过滤其他业务的下游单据。
            var status = heads.get(row.documentId);
            if ("POSTED".equals(status)) posted.add(row);
            else if (status != null) reserved.merge(row.sourceLineId, row.quantity, BigDecimal::add);
        }
        return new Movements(true, posted, reserved);
    }

    /** 验证查询和字段 -> 匹配采购类型及部门范围 -> 任一有效单据不可见时不显示局部合计。 */
    private boolean canPurchaseTotals(OrderKind kind, List<OrderLineEntity> rows, boolean display) {
        if (!granted("order:" + kind.resource.toLowerCase(Locale.ROOT) + ":query")
                || !fields.canView(kind.resource, "lines") || !fields.canView(kind.resource, "status")
                || !fields.canView(kind.resource + "Line", "processingLineId")
                || !fields.canView(kind.resource + "Line", "quantity")) return false;
        // 去重后的单头数必须与授权查询返回的单头数一致。
        var ids = rows.stream().map(OrderLineEntity::getOrderId).collect(Collectors.toSet());
        if (ids.isEmpty()) return true;
        // 只能引用实际采购品类，转单写入不放宽到人员关联查看范围。
        var q = Wrappers.lambdaQuery(TradeOrderEntity.class).eq(TradeOrderEntity::getKind, kind.name())
                .in(TradeOrderEntity::getId, ids);
        return orders.selectCount(display ? scopes.read(q, kind.scope, TradeOrderEntity::getDepartmentId)
                : scopes.query(q, kind.scope, TradeOrderEntity::getDepartmentId)) == ids.size();
    }

    /** 同一类原料的领、退、购三种占用。未获授权的维度以空值表示，杜绝从差额推算。 */
    private record Usage(Map<Long, BigDecimal> issued, Map<Long, BigDecimal> reserved,
                         Map<Long, BigDecimal> returned, Map<Long, BigDecimal> purchased, Map<Long, BigDecimal> overlap) {
        /** 检查权限完整性 -> 任一指标被隐藏时拒绝计算 -> 否则按加工原料行取数。 */
        BigDecimal remaining(Long key, BigDecimal plan) {
            if (issued == null || reserved == null || returned == null || purchased == null || overlap == null || plan == null) return null;
            return available(plan, issued.getOrDefault(key, ZERO), reserved.getOrDefault(key, ZERO),
                    returned.getOrDefault(key, ZERO), purchased.getOrDefault(key, ZERO).subtract(overlap.getOrDefault(key, ZERO)));
        }
    }

    /**
     * 加工审核配库前核对占用可见性。查全部领料 -> 沿已过账行查退料 -> 按原料行复核有效通知。
     * @param kind 加工领面料单或加工领辅料单
     * @param keys 已发生占用的加工原料行，不接收外部输入
     */
    void requireReservationAccess(CooperationKind kind, Set<Long> keys) {
        // 仅已核对归属的加工领料可以从审核入口使用。
        CooperationService.require(kind == fabricissue || kind == accessoryissue);
        var issue = movements(kind, keys, false);
        CooperationService.require(issue.visible);
        // 退料只可能发生在已实际领出的批次上。
        var posted = issue.rows.stream().map(CooperationLine::getId).collect(Collectors.toSet());
        if (!posted.isEmpty()) CooperationService.require(movements(refund, posted, false).visible);
        // 任意一笔关联通知超出当前原始范围即拒绝，不用局部合计替代真实占用。
        var noticeKind = kind == accessoryissue ? NoticeKind.accessory : NoticeKind.fabric;
        CooperationService.require(notices.processingReservations(noticeKind, keys, false) != null);
    }

    /** 按原料种类取领料 -> 沿领料行回溯退料 -> 分批采购按加工原料行合并。 */
    private Usage usage(OrderKind kind, Set<Long> keys, Long except, boolean display) {
        // 面辅料对应独立的领料单及范围。
        var issue = movements(kind.accessory() ? accessoryissue : fabricissue, keys, display);
        // 领料行对应的原始原料行，用于追踪退料。
        var parents = issue.rows.stream().collect(Collectors.toMap(CooperationLine::getId, CooperationLine::getSourceLineId));
        // 冲销后的退料不计入净领用。
        var returns = movements(refund, parents.keySet(), display);
        // 编辑时排除当前采购单，后续按新数量重算。
        var linked = documents.processingPurchases(keys, except);
        // 全部采购单和字段可见才能展示或使用已购数量。
        boolean purchasesVisible = canPurchaseTotals(kind, linked, display);
        // 领料通知转出前独立占用，转出后由领料行接管，隐藏任一来源则不提供差额。
        var active = notices.processingReservations(kind.accessory() ? NoticeKind.accessory : NoticeKind.fabric, keys, display);
        // 已购总量独立保留，仅对可采购量去重。批次及采购来源不可见时不通过差额泄露二者关系。
        var overlap = new HashMap<Long, BigDecimal>();
        if (purchasesVisible && issue.visible && returns.visible && !linked.isEmpty()) {
            // 只核对本次授权的采购行，按同一原料行计算重复的占用部分。
            for (var line : documents.processingOverlap(keys, except)) {
                if (line.quantity.signum() > 0) overlap.put(line.id, line.quantity);
            }
        }
        // 只有明确存在同批抵扣时，才要求能够查看领料的批次及采购来源。
        boolean canTrace = overlap.isEmpty() || fields.canView("supplyInbound", "purchaseId")
                && cooperation.authorized(kind.accessory() ? accessoryissue : fabricissue, "stockId");
        return new Usage(issue.visible ? issue.totals(null) : null, reservations(issue.reserved, active),
                issue.visible && returns.visible ? returns.totals(parents) : null,
                purchasesVisible ? totals(linked) : null, canTrace ? overlap : null);
    }

    /** 检查两端可见性 -> 按原料行合并未转出通知与待过账领料，绝不把隐藏数按零处理。 */
    static Map<Long, BigDecimal> reservations(Map<Long, BigDecimal> pending, Map<Long, BigDecimal> notices) {
        if (pending == null || notices == null) return null;
        // 分离原输入，避免合并过程污染领料明细汇总。
        var combined = new HashMap<>(pending);
        notices.forEach((key, value) -> combined.merge(key, value, BigDecimal::add));
        return combined;
    }

    /** 按加工原料行分组 -> 合并同一来源多次采购的数量。 */
    static Map<Long, BigDecimal> totals(List<OrderLineEntity> rows) {
        return rows.stream().collect(Collectors.toMap(OrderLineEntity::getProcessingLineId, OrderLineEntity::getQuantity, BigDecimal::add));
    }

    /** 已授权的用量集合 -> 再次核对指标权限 -> 用原单小数格式写回。 */
    private void metric(Map<String, Object> row, Long key, String name, Map<Long, BigDecimal> values) {
        if (values != null && cooperation.authorized(material, name)) {
            row.put(name, values.getOrDefault(key, ZERO).stripTrailingZeros().toPlainString());
        }
    }

    /**
     * 执行流程：复用已裁剪的加工单详情 -> 区分面辅料和加工产出 -> 汇总已过账领退收和有效采购。
     * @param id 加工单主键
     * @return 具备相应权限的单头、产出行、原料行和实时数量
     */
    @Transactional(readOnly = true)
    public CooperationVO progress(Long id) {
        // 专用查看权限与原单查询权同时生效。
        cooperation.require(material, "progress");
        // 原单详情已裁剪档案、价格、明细及动态字段。
        var detail = cooperation.detail(material, id);
        // 与已审列表入口一致，直接访问也不得在草稿、作废或缺失状态权限时反推用量。
        check("APPROVED".equals(detail.get("status")) && detail.containsKey("lines"), "请选择有权查看明细的已审核加工单");
        enrich(detail);
        return new CooperationVO(detail);
    }

    /** 已授权详情 -> 按物料分类分组 -> 将进度补回当前裁剪过的行。 */
    @SuppressWarnings("unchecked")
    private void enrich(Map<String, Object> detail) {
        // 未授权明细组时不另查子单。
        var rows = (List<Map<String, Object>>) detail.get("lines");
        if (rows == null) return;
        // 面辅料分别归入对应的采购、领料和入库入口。
        var groups = new EnumMap<OrderKind, Map<Long, Map<String, Object>>>(OrderKind.class);
        for (var row : rows) {
            if (row.get("materialId") == null) continue;
            // 仅使用已获准查看的档案键识别类别。
            boolean accessory = references.accessory(Long.valueOf(row.get("materialId").toString()));
            row.put("accessoryFlag", accessory);
            groups.computeIfAbsent(accessory ? ACCESSORY_PURCHASE : FABRIC_PURCHASE, k -> new HashMap<>())
                    .put(Long.valueOf(row.get("id").toString()), row);
        }
        // 同批逐类合并指标，统一复用外协详情输出模型。
        groups.forEach(this::fillProgress);
    }

    /** 区分行类型 -> 加工产出按入库行汇总 -> 原料按直接领料及对应退料还原可转数量。 */
    private void fillProgress(OrderKind kind, Map<Long, Map<String, Object>> rows) {
        // 只有原料参与采购。
        var raw = new HashSet<Long>();
        // 产出仅跟踪收货。
        var output = new HashSet<Long>();
        rows.forEach((id, row) -> ("BOM".equals(row.get("lineType")) ? raw : output).add(id));
        if (!output.isEmpty() && cooperation.authorized(material, "receivedQty")) {
            // 只汇总本品类已过账的入库单。
            var receipts = movements(kind.accessory() ? accessoryin : fabricin, output, true);
            if (receipts.visible) {
                // 一次累计全部产出行，行间独立。
                var totals = receipts.totals(null);
                output.forEach(key -> metric(rows.get(key), key, "receivedQty", totals));
            }
        }
        if (raw.isEmpty()) return;
        // 展示时不排除任一有效采购单。
        var values = usage(kind, raw, null, true);
        for (Long key : raw) {
            // 在已裁剪的原行上逐一补充授权指标。
            var row = rows.get(key);
            metric(row, key, "issuedQty", values.issued);
            metric(row, key, "reservedQty", values.reserved);
            metric(row, key, "returnedQty", values.returned);
            metric(row, key, "purchasedQty", values.purchased);
            if (row.keySet().containsAll(List.of("quantity", "issuedQty", "reservedQty", "returnedQty", "purchasedQty"))
                    && cooperation.authorized(material, "availablePurchaseQty")) {
                // 在组成差额的所有指标均可见时才允许反算余额。
                var available = values.remaining(key, new BigDecimal(row.get("quantity").toString()));
                row.put("availablePurchaseQty", available.stripTrailingZeros().toPlainString());
            }
        }
    }

    /** 复用已裁剪的进度 -> 汇总可见占用 -> 调整页另比对完整下限，二者不等时隐藏。 */
    @SuppressWarnings("unchecked")
    Map<Long, BigDecimal> visibleMinimum(Long id) {
        if (!granted(material.permission + "progress") || !granted(material.permission + "query")) return Map.of();
        // 调整单只允许展示当前用户能从进度页自行计算的数量。
        var detail = cooperation.detail(material, id);
        if (!"APPROVED".equals(detail.get("status"))) return Map.of();
        // 作废单仍可查看调整历史，失效的来源不显示实时可调整额度。
        enrich(detail);
        var rows = (List<Map<String, Object>>) detail.get("lines");
        if (rows == null) return Map.of();
        // 产出按已收，原料按净已领、待领及已购。缺一项时整行隐藏。
        var result = new HashMap<Long, BigDecimal>();
        for (var row : rows) {
            // 与系统下限按原行主键匹配。
            var key = Long.valueOf(row.get("id").toString());
            if (row.containsKey("receivedQty")) result.put(key, new BigDecimal(row.get("receivedQty").toString()));
            if (row.keySet().containsAll(List.of("issuedQty", "returnedQty", "reservedQty", "purchasedQty", "availablePurchaseQty"))) {
                // 允许已领和已购合计超过原始数量，不能通过已归零的可转量反推下限。
                var net = new BigDecimal(row.get("issuedQty").toString()).subtract(new BigDecimal(row.get("returnedQty").toString()));
                result.put(key, net.max(ZERO).add(new BigDecimal(row.get("reservedQty").toString()))
                        .add(new BigDecimal(row.get("purchasedQty").toString())));
            }
        }
        // 与调整页完整校验按原料行去重，已裁剪行不得借抵扣推算其他人的批次占用。
        if (!result.isEmpty()) for (var covered : documents.processingOverlap(result.keySet(), null)) {
            result.computeIfPresent(covered.id, (key, value) -> value.subtract(covered.quantity).max(ZERO));
        }
        return result;
    }

    /** 复核外协原行档案 -> 按面料、辅料和产出分别核对进出 -> 汇总可见下限。 */
    Map<Long, BigDecimal> visibleProcessMinimum(List<CooperationLine> rows) {
        // 原始档案标签不可见时不再查询关联单据。
        references.preload(process, List.of(), rows);
        // 按物料类别划分真实领料单，产出只关联外协入库。
        var groups = new EnumMap<CooperationKind, Set<Long>>(CooperationKind.class);
        for (var row : rows) {
            // 用料与款号各按其档案范围检查。
            var raw = "BOM".equals(row.lineType);
            var field = raw ? "materialId" : "styleId";
            if (!cooperation.authorized(process, field)
                    || references.label(process, field, raw ? row.materialId : row.styleId) == null) continue;
            // 合并同类键进行范围查询，防止面辅料互借权限。
            var kind = !raw ? processin : references.accessory(row.materialId) ? accessorypick : fabricpick;
            groups.computeIfAbsent(kind, k -> new HashSet<>()).add(row.id);
        }
        // 仅返回能够独立计算的下限，调整服务再与全量占用比对。
        var result = new HashMap<Long, BigDecimal>();
        groups.forEach((kind, keys) -> {
            // 已过账入库或领料行的主键用于追溯对应退货或退料。
            var issued = movements(kind, keys, true);
            if (!issued.visible) return;
            var parents = issued.rows.stream().collect(Collectors.toMap(CooperationLine::getId, CooperationLine::getSourceLineId));
            var returned = movements(kind == processin ? processreturn : refund, parents.keySet(), true);
            if (!returned.visible) return;
            // 最终下限由净入库或净领料决定，有不可见的通知和草稿时外层再次隐藏。
            var positives = issued.totals(null);
            var negatives = returned.totals(parents);
            keys.forEach(key -> result.put(key, positives.getOrDefault(key, ZERO)
                    .subtract(negatives.getOrDefault(key, ZERO)).add(issued.reserved.getOrDefault(key, ZERO)).max(ZERO)));
        });
        return result;
    }

    /** 原料行按主键建表 -> 逐一核对曾转出的行 -> 拒绝删除或改变物料归属。 */
    static void protectSources(List<CooperationLine> history, List<CooperationLine> rows) {
        if (history.isEmpty()) return;
        // 原单锁内读取历史，按主键与编辑后行对照，允许调量和修改备注。
        var next = rows.stream().collect(Collectors.toMap(CooperationLine::getId, Function.identity()));
        for (var prior : history) {
            // 同料不同规格必须区分，禁止作废采购在恢复时被挂到新规格。
            var current = next.get(prior.id);
            check(current != null && Objects.equals(current.lineType, prior.lineType)
                    && Objects.equals(current.materialId, prior.materialId) && Objects.equals(current.spec, prior.spec),
                    "存在历史采购，请保留加工原料行、物料和规格");
        }
    }

    /** 排除申购和生产来源 -> 核对原料行、规格和采购单位 -> 拒绝零量或负量。 */
    static void validateBinding(OrderLineEntity row, CooperationLine source, String unit) {
        check(row.getRequisitionLineId() == null && row.getSourceOrderId() == null
                && row.getSourceOrderVersion() == null && row.getSourceBomId() == null
                && (row.getSourceLineIds() == null || row.getSourceLineIds().isEmpty())
                && StringUtils.isBlank(row.getProductionNo()), "加工用料不得同时绑定申购或生产来源");
        check(source != null && "BOM".equals(source.lineType) && source.materialId != null
                && source.materialId.equals(row.getItemId())
                && Objects.equals(StringUtils.trimToNull(source.spec), StringUtils.trimToNull(row.getSpec())),
                "请选择加工原料行，物料及规格须与来源一致");
        check(StringUtils.isNotBlank(unit) && unit.equals(row.getUnitName()), "加工用料请使用物料档案的采购单位");
        check(row.getQuantity() != null && row.getQuantity().signum() > 0, "加工采购数量须大于零");
    }

    /** 按实际采购类别和权限选档案 -> 锁定有效物料 -> 取启用的采购单位名称。 */
    private Map<Long, String> units(OrderKind kind, Collection<CooperationLine> sources) {
        // 面辅料分别复核档案字段，不通过其中一种档案放行另一种。
        var archive = MaterialArchive.of(kind.accessory());
        check(granted(archive.permission + "query") && fields.canView(archive.resource, "purchaseUnitId")
                && fields.canView(archive.resource, "code") && fields.canView(archive.resource, "name"),
                "请核对物料和采购单位权限");
        // 同一档案多条加工原料仅查询一次。
        var ids = sources.stream().map(CooperationLine::getMaterialId).collect(Collectors.toSet());
        // 锁定物料，防止在采购创建期间停用或换单位。
        var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                .select(MaterialItemEntity::getId, MaterialItemEntity::getPurchaseUnitId)
                .eq(MaterialItemEntity::getAccessoryFlag, kind.accessory()).eq(MaterialItemEntity::getDisabledFlag, false)
                .in(MaterialItemEntity::getId, ids).orderByAsc(MaterialItemEntity::getId);
        // 范围组件只接受无原始 SQL 的查询。先合并部门和本人范围，再按服务端固定语句加共享锁。
        var items = materials.selectList(scopes.query(query, archive.scope, MaterialItemEntity::getDepartmentId)
                .last("FOR SHARE"));
        check(items.size() == ids.size(), "加工用料类型不符、已停用或不在可用范围");
        // 字典项按主键升序锁定，避免同批多行重复锁同一单位。
        var labels = new HashMap<Long, String>();
        items.stream().map(MaterialItemEntity::getPurchaseUnitId).filter(Objects::nonNull).distinct().sorted()
                .forEach(key -> labels.put(key, dictionaries.lockActiveLabel("product_unit", key)));
        // 回到物料主键维度，供订单逐行匹配。
        var result = new HashMap<Long, String>();
        items.forEach(item -> result.put(item.getId(), labels.get(item.getPurchaseUnitId())));
        return result;
    }

    /** 先确定归属 -> 加工单头按主键升序加锁 -> 重查全部原料，避免排队期间替换或删除。 */
    private Map<Long, CooperationLine> lockSources(Set<Long> keys) {
        // 只取加工单归属，待锁定单头再使用行内容。
        var owners = lines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .select(CooperationLine::getDocumentId).in(CooperationLine::getId, keys))
                .stream().map(CooperationLine::getDocumentId).collect(Collectors.toCollection(TreeSet::new));
        check(!owners.isEmpty(), "请核对加工单来源和权限");
        for (Long owner : owners) {
            check("APPROVED".equals(cooperation.read(material, owner, true, false).status), "仅可采购已审核加工单的原料");
        }
        // 锁后查询必须全部属于审核通过的原单且仍然为原料。
        var result = lines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .in(CooperationLine::getDocumentId, owners).in(CooperationLine::getId, keys).eq(CooperationLine::getLineType, "BOM"))
                .stream().collect(Collectors.toMap(CooperationLine::getId, Function.identity()));
        check(result.size() == keys.size(), "请重新选择有效加工单的原料行");
        return result;
    }

    /**
     * 执行流程：独立转单授权 -> 锁定来源 -> 复核物料、单位及全量有效占用。调用方持有采购事务。
     * @param kind 采购入口
     * @param owner 采购单主键，新单可为空
     * @param rows 合并后的完整采购行
     * @param existing 旧行，恢复作废单时传空列表以重新核对全部额度
     */
    public void reserve(OrderKind kind, Long owner, List<OrderLineEntity> rows, List<OrderLineEntity> existing) {
        check(kind == FABRIC_PURCHASE || kind == ACCESSORY_PURCHASE, "仅采购可选加工原料行");
        cooperation.require(material, "purchase");
        // 直接 API 及恢复作废单与从加工进度页发起转单使用同一授权交集。
        cooperation.require(material, "progress");
        check(List.of("number", "status", "lines", "lineType", "materialId", "spec", "quantity",
                        "issuedQty", "reservedQty", "returnedQty", "purchasedQty", "availablePurchaseQty")
                .stream().allMatch(key -> cooperation.authorized(material, key)), "请核对加工来源及进度字段权限");
        check(List.of("processingLineId", "itemId", "quantity", "spec", "unitName").stream()
                .allMatch(key -> fields.canView(kind.resource + "Line", key)), "请核对采购明细来源及用料查看权限");
        // 已有加工来源不能通过整单换行清除，也不能夹带其他来源。
        var prior = existing.stream().filter(v -> v.getProcessingLineId() != null).toList();
        // 非加工采购无需进入本方法，转单时校验整单来源一致。
        var incoming = rows.stream().filter(v -> v.getProcessingLineId() != null).toList();
        check(incoming.size() == rows.size() && !incoming.isEmpty(), "加工采购不可混入其他来源或移除全部加工行");
        // 包括本次被移除的旧行，核对授权和审批状态后方可释放。
        var keys = new HashSet<Long>();
        prior.forEach(v -> keys.add(v.getProcessingLineId()));
        incoming.forEach(v -> keys.add(v.getProcessingLineId()));
        if (keys.isEmpty()) return;
        // 锁后取得审核单的原料快照。
        var sources = lockSources(keys);
        // 批量校验物料和可用单位。
        var units = units(kind, sources.values());
        for (var row : incoming) {
            validateBinding(row, sources.get(row.getProcessingLineId()), units.get(row.getItemId()));
        }
        // 原量用于允许已领用后的维持和减量。
        var previous = totals(prior);
        // 跨采购单的全量占用，排除本次编辑的旧版本。
        var used = usage(kind, keys, owner, false);
        totals(incoming).forEach((key, requested) -> {
            // 合并重复行后再比较，避免一张采购单拆行超转。
            var remaining = used.remaining(key, sources.get(key).quantity);
            check(remaining != null, "请核对领退料、仓库、采购单权限和数据范围");
            // 已转采购后又发生领料，允许原草稿维持原量或减量，禁止利用编辑增加占用。
            check(requested.compareTo(remaining.max(previous.getOrDefault(key, ZERO))) <= 0,
                    "超出加工原料可采购量，请刷新进度");
        });
    }

    /**
     * 执行流程：采购行来源查看权 -> 批量核对加工单范围 -> 仅回显可见的关联键和单号。
     * @param grouped 采购明细投影，包含订单详情、工作簿和导出
     */
    public void decorate(Map<Long, List<OrderLineVO>> grouped) {
        // 仅查来自物料加工的采购，避免其他页面额外访问档案。
        var rows = grouped.values().stream().flatMap(List::stream).filter(v -> v.getProcessingLineId() != null).toList();
        if (rows.isEmpty()) return;
        // 没有授权时让结果集保持空，统一清除原始来源键。
        var labels = new HashMap<Long, String>();
        if (fields.canView("fabricPurchaseLine", "processingLineId") && granted(material.permission + "query")
                && List.of("number", "lines", "lineType", "materialId").stream().allMatch(key -> cooperation.authorized(material, key))) {
            // 仅查采购关联的有效加工原料行。
            var sources = lines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                    .select(CooperationLine::getId, CooperationLine::getDocumentId, CooperationLine::getMaterialId)
                    .in(CooperationLine::getId, rows.stream().map(OrderLineVO::getProcessingLineId).collect(Collectors.toSet()))
                    .eq(CooperationLine::getLineType, "BOM"));
            if (!sources.isEmpty()) {
                // 单头只取授权回显需要的单号。
                var query = cooperation.criteria(material).select(CooperationDocument::getId, CooperationDocument::getNumber,
                                CooperationDocument::getProductionId)
                        .in(CooperationDocument::getId, sources.stream().map(CooperationLine::getDocumentId).collect(Collectors.toSet()));
                // 档案关联按原始范围，不能将关联查看权扩大至采购来源。
                var candidates = documents.selectList(cooperation.scoped(material, query, false));
                var numbers = cooperation.readableIssues(material, candidates).stream()
                        .collect(Collectors.toMap(CooperationDocument::getId, CooperationDocument::getNumber));
                sources.forEach(row -> labels.put(row.id, numbers.get(row.documentId)));
            }
        }
        for (var line : rows) {
            // 物料不可见时同步隐藏加工单号。
            var number = line.getItemId() == null ? null : labels.get(line.getProcessingLineId());
            line.setProcessingNo(number);
            if (number == null) line.setProcessingLineId(null);
        }
    }

    /**
     * 由保存版本定位加工单，核实两类入库单及原生产用料后按产出行汇总。
     * @param kind 当前单据入口，不能以其他委外单据套取数量
     * @param id 当前单据主键
     * @param version 窗口打开时的版本
     * @return 完整可见的逐行入库情况，不包含价格、库存、财审或结算资料
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CooperationVO.MaterialReceipts queryMaterialReceipts(CooperationKind kind, Long id, Integer version) {
        // 入口只接受三种已登记单据，版本与主键均来自已保存的本单。
        require((kind == material || kind == fabricin || kind == accessoryin)
                && id != null && id > 0 && version != null && version >= 0);
        // 先核完整权限，缺任一端时连空集和零值也不返回。
        requireTraceAccess();
        // 入库单只能沿自身加工来源回查，不能由调用方另传加工单键。
        var entry = traceHead(kind, id);
        // 加工单必须处于已审状态，非普通授权范围的人员关联只读不用于跨单汇总。
        var order = kind == material ? entry : traceHead(material, entry.sourceId);
        // 校验厂方、加工原单和可能存在的生产订单上游，不取其他无关字段。
        require(order.sourceId == null && BuyReceiptState.APPROVED.name().equals(order.status)
                && order.factoryId != null && references.label(material, "factoryId", order.factoryId) != null
                && !cooperation.readableIssues(material, List.of(order)).isEmpty());
        // 在有权入口上复核版本，拒绝用过期入库单读取已换源的加工单。
        check(version.equals(entry.version), "当前单据已有变动，请重新打开后核对");
        // 只读取产出行，领料、退料与实耗核销均不属于加工入库。
        var output = traceLines(material, List.of(order.id));
        // 用原行主键定位各批入库，不能以物料、规格或行序代替关联键。
        var original = validateOutputs(order, output);
        // 两种入库共享加工单额度，在同一快照核完两侧后才计算余量。
        var byLine = new HashMap<Long, List<CooperationVO.Receipt>>();
        for (var child : List.of(fabricin, accessoryin)) {
            // 无论从加工单首次打开还是从一张入库单回看，整张加工单的有效入库范围不变。
            traceReceipts(child, order, entry, original, byLine);
        }
        // 从入库单进入时，至少有一条真实入库行与入口键完全一致。
        require(kind == material || byLine.values().stream().flatMap(List::stream).anyMatch(CooperationVO.Receipt::current));
        // 以原转单的有效占用独立核算，任何一笔不一致均不返回部分数据。
        return traceTotals(order, output, byLine);
    }

    /** 复用加工进度、三张原单查询及可用数量字段的授权交集。 */
    private void requireTraceAccess() {
        // 已收数量由独立加工进度授权控制，不可借入库查询越过。
        cooperation.require(material, "progress");
        for (var kind : List.of(material, fabricin, accessoryin)) {
            // 入口、来源与可用量都要有查看权，人员关联范围不扩大跨单能力。
            cooperation.require(kind, "query");
            for (var key : List.of("number", "status", "lines", "lineType", "quantity", "available", "materialId", "spec")) {
                // 物料、明细组及上游字段的依赖由既有字段策略统一判定。
                require(cooperation.authorized(kind, key));
            }
            if (kind != material) {
                for (var key : List.of("sourceId", "sourceLineId", "warehouseId", "date")) {
                    // WarehouseId 同时核对仓库查询权和仓库标签字段。
                    require(cooperation.authorized(kind, key));
                }
            }
        }
        // 工厂资料和已收量分别受原单来源与进度投影约束。
        require(cooperation.authorized(material, "factoryId") && cooperation.authorized(material, "receivedQty"));
    }

    /** 基础条件含单据类别及仓库范围，只读取当前核对所需的业务列。 */
    private LambdaQueryWrapper<CooperationDocument> traceColumns(CooperationKind kind) {
        // 不读取任何金额、价格、账户或附件。加工厂和生产来源只由加工单提供。
        var query = cooperation.criteria(kind);
        if (kind == material) {
            // 加工单核对只依赖授权来源，不带出业务日期、员工或跟单信息。
            return query.select(CooperationDocument::getId, CooperationDocument::getKind, CooperationDocument::getNumber,
                    CooperationDocument::getStatus, CooperationDocument::getSourceId, CooperationDocument::getFactoryId,
                    CooperationDocument::getProductionId, CooperationDocument::getVersion);
        }
        // 入库只读取本单日期和实际入库仓库，不重用加工单的厂方字段。
        return query.select(CooperationDocument::getId, CooperationDocument::getKind, CooperationDocument::getNumber,
                CooperationDocument::getStatus, CooperationDocument::getSourceId, CooperationDocument::getDate,
                CooperationDocument::getWarehouseId, CooperationDocument::getVersion);
    }

    /** 按单头普通范围读取当前入口和来源，作废、缺失和失权统一拒绝。 */
    private CooperationDocument traceHead(CooperationKind kind, Long id) {
        // 缺失来源时禁止将空键作为不带条件的查询。
        require(id != null && id > 0);
        // 业务条件在收敛部门与创建人范围之前附加。
        var query = traceColumns(kind).eq(CooperationDocument::getId, id);
        // 原有仓库范围与本单数据范围同时生效。
        var row = documents.selectOne(cooperation.scoped(kind, query, false));
        // 入口版本必须存在，空单号不作为合法来源。
        require(row != null && id.equals(row.id) && kind.name().equals(row.kind) && row.version != null
                && StringUtils.isNotBlank(row.number) && !BuyReceiptState.VOID.name().equals(row.status));
        // 入库单仍须命中当前仓库档案权限，不能只凭仓库名称判断。
        require(kind == material || references.canSeeWarehouse(row.warehouseId));
        return row;
    }

    /** 只在本批所有单头有权后按原序读取所需行，投入用料不参与产出入库。 */
    private List<CooperationLine> traceLines(CooperationKind kind, List<Long> ids) {
        // 加工单只取产出，入库单须完整复核每一行类型及对应的加工原行。
        var query = Wrappers.lambdaQuery(CooperationLine.class).select(CooperationLine::getId,
                        CooperationLine::getDocumentId, CooperationLine::getSeq, CooperationLine::getLineType,
                        CooperationLine::getSourceLineId, CooperationLine::getMaterialId, CooperationLine::getSpec,
                        CooperationLine::getSourceBomId, CooperationLine::getQuantity)
                .in(CooperationLine::getDocumentId, ids).eq(kind == material, CooperationLine::getLineType, "OUTPUT")
                .orderByAsc(CooperationLine::getDocumentId, CooperationLine::getSeq, CooperationLine::getId);
        // 保留原单行序，同物料同规格不能合并。
        var rows = lines.selectList(query);
        // 每张有效单据均应存在明细，且同张单据的行序不应重复。
        var sequences = new HashMap<Long, Set<Integer>>();
        // 同一批次出现重复主键或错误单头时，拒绝用行数相等代替真实对应。
        var keys = new HashSet<Long>();
        for (var row : rows) {
            // 加工产出和入库均以实际原行数量为准，负数和空值无有效计量意义。
            require(row.id != null && row.id > 0 && keys.add(row.id) && row.documentId != null
                    && row.seq != null && row.seq > 0 && row.materialId != null && row.materialId > 0
                    && "OUTPUT".equals(row.lineType) && row.quantity != null && row.quantity.signum() > 0
                    && sequences.computeIfAbsent(row.documentId, key -> new HashSet<>()).add(row.seq));
        }
        // 若有整张缺行或被替换的单据，连其余单的数量也不输出。
        require(sequences.keySet().equals(new HashSet<>(ids)));
        // 批量准备当前品类下的授权标签，避免逐行查档。
        references.preload(kind, List.of(), rows);
        return rows;
    }

    /** 核验原物料与生产单的冻结用料，允许同一用料分多行加工。 */
    private Map<Long, CooperationLine> validateOutputs(CooperationDocument order, List<CooperationLine> output) {
        // 所有产出都须有权读物料。原单上的生产订单关联不得由后续领料或入库提供。
        var original = new LinkedHashMap<Long, CooperationLine>();
        for (var row : output) {
            // 只有确由生产订单带入的加工单需要冻结用料，手工单保留原操作习惯。
            require(Objects.equals(order.id, row.documentId) && row.sourceLineId == null
                    && (row.sourceBomId != null) == (order.productionId != null)
                    && StringUtils.isNotBlank(references.label(material, "materialId", row.materialId))
                    && original.putIfAbsent(row.id, row) == null);
        }
        if (order.productionId == null) return original;
        // 在取生产用料主键前检查订单、物料计划及用料字段的可见性。
        require(cooperation.authorized(material, "productionId") && cooperation.authorized(material, "sourceBomId")
                && references.label(material, "productionId", order.productionId) != null);
        // 用料主键与所属生产订单同时比较，不能只验证“这两张订单都能看”。
        var ids = output.stream().map(CooperationLine::getSourceBomId).distinct().toList();
        // 同一用料可对应多条加工行，按真实来源键查一次后逐行比对。
        var source = new HashMap<Long, ProductionBomEntity>();
        for (int i = 0; i < ids.size(); i += RECEIPT_BATCH) {
            // 分段避免超长 IN 列表，保留全部有效来源。
            var batch = ids.subList(i, Math.min(i + RECEIPT_BATCH, ids.size()));
            // 仅回查冻结的物料和规格。历史行不按现行材料单位或单价重算。
            var boms = productionBoms.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                    .select(ProductionBomEntity::getId, ProductionBomEntity::getOrderId, ProductionBomEntity::getMaterialId,
                            ProductionBomEntity::getAccessoryFlag, ProductionBomEntity::getSpecName)
                    .eq(ProductionBomEntity::getOrderId, order.productionId).in(ProductionBomEntity::getId, batch));
            for (var bom : boms) {
                // 关联用料被替换或跨单时必须整体拒绝。
                require(order.productionId.equals(bom.getOrderId()) && source.putIfAbsent(bom.getId(), bom) == null);
            }
        }
        for (var row : output) {
            // 关联订单的有效用料须与本加工产出逐行一致。
            var bom = source.get(row.sourceBomId);
            // 先核冻结用料的可见标签，再使用有权的档案品类判断归属。
            require(bom != null && references.label(material, "sourceBomId", row.sourceBomId) != null
                    && row.materialId.equals(bom.getMaterialId()) && Objects.equals(row.spec, bom.getSpecName())
                    && Objects.equals(bom.getAccessoryFlag(), references.accessory(row.materialId)));
        }
        return original;
    }

    /** 只用关联单头键比较完整性，分段查回授权单头。任一仓或部门不可见时整份拒绝。 */
    private void traceReceipts(CooperationKind kind, CooperationDocument order, CooperationDocument entry,
                               Map<Long, CooperationLine> original, Map<Long, List<CooperationVO.Receipt>> byLine) {
        // 范围核对前只取键，不返回其他部门的仓名、单号或数值。作废单已释放占用。
        var ids = documents.selectList(Wrappers.lambdaQuery(CooperationDocument.class)
                        .select(CooperationDocument::getId).eq(CooperationDocument::getKind, kind.name())
                        .eq(CooperationDocument::getSourceId, order.id)
                        .ne(CooperationDocument::getStatus, BuyReceiptState.VOID.name())
                        .orderByAsc(CooperationDocument::getId))
                .stream().map(CooperationDocument::getId).toList();
        // 明细按单号及原行序展示，重复单号不能造成同一行被错指。
        var numbers = new HashSet<String>();
        for (int i = 0; i < ids.size(); i += RECEIPT_BATCH) {
            // 完整接续每一批，不能以首批结果当作完整入库。
            var batch = ids.subList(i, Math.min(i + RECEIPT_BATCH, ids.size()));
            // 单头直接来源、部门与仓库查询范围必须同时满足。
            var query = traceColumns(kind).eq(CooperationDocument::getSourceId, order.id)
                    .in(CooperationDocument::getId, batch);
            // 仅检查本批主键的实际归属，数量相等不代表主键集合相同。
            var allowed = documents.selectList(cooperation.scoped(kind, query, false));
            // 与成品收退共用精确的单头键比较，不用有权子集推算总数。
            require(BuyReceiptTraceService.complete(batch, allowed));
            // 批量获取原仓库标签，不能以有入库查询权替代仓库资料权。
            references.preload(kind, allowed, List.of());
            // 供本批每条入库行核对所属单头及原仓。
            var heads = new HashMap<Long, CooperationDocument>();
            for (var head : allowed) {
                // 原加工来源、当前类别、日期、仓库标签均须有效。
                require(order.id.equals(head.sourceId) && kind.name().equals(head.kind) && head.date != null
                        && StringUtils.isNotBlank(head.number) && numbers.add(head.number)
                        && references.canSeeWarehouse(head.warehouseId)
                        && StringUtils.isNotBlank(references.label(kind, "warehouseId", head.warehouseId)));
                // 同一原始主键只能出现一次。
                require(heads.putIfAbsent(head.id, head) == null);
            }
            // 完整通过单头范围检查后才加载该批明细。
            for (var row : traceLines(kind, batch)) {
                // 原加工行及所属入库单都必须来自已核验的索引。
                var source = original.get(row.sourceLineId);
                // 明细键由同一批次的入库头限定。
                var head = heads.get(row.documentId);
                // 逐行核对冻结物料、原始规格及品类，不能用相同名称或相近数量补配。
                require(source != null && head != null && row.materialId.equals(source.materialId)
                        && Objects.equals(row.spec, source.spec) && references.accessory(row.materialId) == (kind == accessoryin)
                        && StringUtils.isNotBlank(references.label(kind, "materialId", row.materialId)));
                // 从当前状态判断已过账或未过账，不通过历史动作猜测冲销数量。
                var state = receiptState(head.status);
                // 原始单头主键只在服务端判断当前位置，出参不含主键。
                var receipt = new CooperationVO.Receipt(head.number, head.date, row.seq,
                        references.label(kind, "warehouseId", head.warehouseId), state, exactQuantity(row.quantity),
                        kind.name().equals(entry.kind) && entry.id.equals(head.id));
                // 相同加工行的所有分批入库均保留独立单号和入库行序。
                byLine.computeIfAbsent(source.id, key -> new ArrayList<>()).add(receipt);
            }
        }
    }

    /** 入库与外购使用同一状态机。未知状态、作废单不能按零或待过账显示。 */
    private static BuyReceiptState receiptState(String value) {
        for (var state : BuyReceiptState.values()) {
            if (state != BuyReceiptState.VOID && state.name().equals(value)) return state;
        }
        // 保持原业务的统一拒绝消息，不向调用方透露异常单头信息。
        require(false);
        throw new IllegalStateException();
    }

    /** 原单数量以十进制文本输出，避免浮点误差和大数量的科学计数法。 */
    private static String exactQuantity(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    /** 按加工原行计量，以转单占用独立核对。原料领用及退料只涉及 BOM 行。 */
    private CooperationVO.MaterialReceipts traceTotals(CooperationDocument order, List<CooperationLine> output,
                                                       Map<Long, List<CooperationVO.Receipt>> byLine) {
        // 原转单已经统一处理草稿占用、审核、过账、冲销及作废释放，不从进度汇总重复加量。
        var used = new HashMap<Long, BigDecimal>();
        for (var item : allocations.reserved(order.id, null)) {
            // 转单占用按来源行聚合。合计不对外返回，领退料另按用料行控制。
            require(item.id != null && item.quantity != null && used.putIfAbsent(item.id, item.quantity) == null);
        }
        // 保持加工单的原始行序，每一行独立核算，不能跨物料和单位相加。
        var result = new ArrayList<CooperationVO.Output>();
        for (var line : output) {
            // 未生成入库时保留原产出行，不能由空集推断为免入库或财务已完结。
            var receipts = byLine.getOrDefault(line.id, List.of());
            // 只有实际过账增加已收数。
            var posted = ZERO;
            // 保存后的草稿和已审核未过账量仍占用原行额度。
            var pending = ZERO;
            for (var receipt : receipts) {
                // 入库冲销回已审核，只恢复实收量，不解除待过账占用。
                var quantity = new BigDecimal(receipt.quantity());
                if (receipt.status() == BuyReceiptState.POSTED) posted = posted.add(quantity);
                else pending = pending.add(quantity);
            }
            // 显示前检查占用的精确合计和原行上限，异常不作归零修饰。
            var assigned = posted.add(pending);
            // 数量比较不受数据库返回小数位数差异影响。
            require(assigned.compareTo(used.getOrDefault(line.id, ZERO)) == 0 && assigned.compareTo(line.quantity) <= 0);
            // 物料及品类均已按当前授权预载，保留加工原规格。
            result.add(new CooperationVO.Output(line.seq, references.label(material, "materialId", line.materialId),
                    line.spec, references.accessory(line.materialId), exactQuantity(line.quantity), exactQuantity(posted),
                    exactQuantity(pending), exactQuantity(line.quantity.subtract(assigned)), receipts));
        }
        return new CooperationVO.MaterialReceipts(order.number, result);
    }
}
