package com.diluxue.diplus.boot.module.business.track.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsOrderDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.process;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.processin;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.processreturn;
import static com.diluxue.diplus.boot.module.business.mps.service.MpsService.APPROVED;
import static com.diluxue.diplus.boot.module.business.mps.service.MpsService.CLOSED;
import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.selfin;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.Progress;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.Schedule;
import static com.diluxue.diplus.boot.module.business.track.service.OrderTrackService.allowed;
import static com.diluxue.diplus.boot.module.business.track.service.OrderTrackService.plain;

/**
 * 按实际生产行批量归集制单、报工、外协和自制入库。与领料及库存可用量不同，草稿不能计入业绩。
 * 同一款色码可能来自多个生产行，任何一笔来源失权都不能把部分数量当成完整进度。
 *
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
class TrackExecution {
    /** 仅过账的出入库单产生实际库存变化。 */
    private static final String POSTED = "POSTED";
    /** 过滤加工用料，防止把原料数量算作成品。 */
    private static final String OUTPUT = "OUTPUT";
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final MpsService mps;
    private final MpsLineDao mpsLines;
    private final MpsOrderDao mpsOrders;
    private final SupplyDao supply;
    private final StockService stock;
    private final StockLineDao stockLines;
    private final StockDocumentDao stockDocuments;
    private final CooperationService cooperation;
    private final CooperationLineDao cooperationLines;
    private final CooperationDocumentDao cooperationDocuments;

    /** 进度和派工来源都须能读取制单、原始生产行和数量。 */
    boolean canIssue() {
        return allowed("mps:order:query") && List.of("number", "status", "productionId",
                "lines", "productionLineId", "quantity").stream().allMatch(mps::authorized);
    }

    /** 取授权生产行 -> 分别归集下达、合格报工和两类入库 -> 仅当两个入库来源均完整时返回净入库。 */
    void fill(Map<Long, OrderTrackVO> rows, Map<Long, TradeOrderEntity> orders) {
        if (rows.isEmpty()) return;
        // 制单是否能作为数量来源需同时检查制单明细、生产订单和款号。
        boolean canIssue = canIssue();
        // 无制单权限时仍能读取未关联制单的历史报工和外协。
        var issued = totals(rows.keySet(), canIssue);
        // 当前批次可见的制单明细按行键取用，避免下游跨单复用。
        var sources = canIssue ? issued(rows, issued) : Map.<Long, MpsLine>of();
        // 套装只使用订单冻结的全部组成，不能从已下达的子款反推整套。
        var sets = new TrackSets(sources, rows, orders);
        // 单独查询排产，不要求当前订单已有报工。
        boolean canSchedule = allowed(Schedule.permission + "query")
                && List.of("number", "status", "productionId").stream().allMatch(key -> fields.canView(Schedule.resource, key));
        var schedules = canSchedule ? schedules(rows, sources, sets) : Map.<Long, SupplyRecord>of();
        // 生产报工必须能追溯到本行的排产。
        boolean canReport = canSchedule && allowed(Progress.permission + "query")
                && List.of("number", "status", "quantity", "rejected", "sourceId").stream()
                .allMatch(key -> fields.canView(Progress.resource, key))
                && fields.canView("productionOrderLine", "quantity");
        // 自制入库和报工合格数须分别归集，入库绝不再加上报工合格数。
        var reported = sets.stage(rows.keySet(), canReport);
        // 无仓库查询范围时即使尚无库存记录，也不能给出零库存信号。
        var warehouses = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        boolean canInspect = warehouses.kind() == ResolvedDataScope.Kind.ALL
                || warehouses.kind() == ResolvedDataScope.Kind.WAREHOUSES;
        // 通过仓库和来源选项的原生授权检查，再查过账行。
        var received = sets.stage(rows.keySet(), canInspect && canReport && allowed(selfin.permission + "query")
                && List.of("status", "warehouseId", "progressId", "quantity").stream().allMatch(key -> stock.authorized(selfin, key)));
        // 外协每层的关联标识、原始数量和状态都要有权读取。
        var outside = sets.stage(rows.keySet(), canInspect && canCooperate(process) && canCooperate(processin)
                && canCooperate(processreturn));
        if (canReport) {
            // 报工及排产权不完整的生产行连同其派生自制入库量一起清除。
            var reports = reports(rows, sources, reported, schedules);
            // 仅在有入库权限且存在报工时查自制入库明细。
            received.totals.keySet().retainAll(reported.totals.keySet());
            if (!received.totals.isEmpty() && !reports.isEmpty()) receive(reports, received, warehouses);
        }
        // 外协入库与退货同源，一笔退货只冲回原入库行。
        if (!outside.totals.isEmpty()) outsource(rows, sources, outside, warehouses);
        // 缺失键表示不可见；合法空集保留为数值零。
        rows.forEach((id, row) -> {
            // 转为接口十进制字符串，去除存储精度尾零。
            row.setIssuedQty(plain(issued.get(id)));
            row.setReportedQty(plain(reported.value(id)));
            row.setOutsourcedQty(plain(outside.value(id)));
            row.setStockInQty(plain(received.combined(id, outside)));
        });
    }

    /** 以零初始化有权行 -> 任一来源不可见时永久移除该行，后续分批不得重新加入。 */
    static Map<Long, BigDecimal> totals(Collection<Long> keys, boolean granted) {
        // 初始化每个指标独立的授权集合。
        var result = new HashMap<Long, BigDecimal>();
        if (granted) keys.forEach(id -> result.put(id, BigDecimal.ZERO));
        return result;
    }

    /** 核对来源与范围 -> 失权或缺数量时隐藏整个指标，否则按实际符号累加。 */
    static void add(Map<Long, BigDecimal> sum, Long id, BigDecimal quantity, boolean visible) {
        // computeIfPresent 在结果为空时移除此键；相同订单行后续分录不能恢复局部合计。
        sum.computeIfPresent(id, (key, value) -> visible && quantity != null ? value.add(quantity) : null);
    }

    /** 批量读取已审核及已结案制单 -> 核对原生产单及款号可见性 -> 按原行单位统计下达量。 */
    Map<Long, MpsLine> issued(Map<Long, OrderTrackVO> rows, Map<Long, BigDecimal> sum) {
        // 先确定已审核的头键，不按可见性截断，避免漏算不可见的制单。
        var ids = mpsOrders.selectList(Wrappers.lambdaQuery(MpsOrder.class).select(MpsOrder::getId)
                .in(MpsOrder::getStatus, APPROVED, CLOSED).in(MpsOrder::getProductionId,
                        rows.values().stream().map(OrderTrackVO::getOrderId).distinct().toList()))
                .stream().map(MpsOrder::getId).collect(Collectors.toSet());
        if (ids.isEmpty()) return Map.of();
        // 复用制单本身的原始范围和生产订单、款号联查规则。
        var visible = mps.historySources(ids);
        // 仅取批次内生产行，不回传制单明细原值。
        var items = mpsLines.selectList(Wrappers.lambdaQuery(MpsLine.class)
                .select(MpsLine::getId, MpsLine::getOrderId, MpsLine::getProductionLineId,
                        MpsLine::getQuantity, MpsLine::getPiecesPerSet, MpsLine::getItemId,
                        MpsLine::getSetItemId, MpsLine::getSetSkuId, MpsLine::getChildSkuId)
                .in(MpsLine::getOrderId, ids).in(MpsLine::getProductionLineId, rows.keySet()));
        // 分行记录可追溯的制单明细。
        var result = new HashMap<Long, MpsLine>();
        for (var item : items) {
            // 生产单主键需与制单挂靠的来源一致。
            var head = visible.get(item.orderId);
            // 只有可见且归属正确时才可供后续报工或外协引用。
            boolean valid = head != null && head.productionId().equals(rows.get(item.productionLineId).getOrderId());
            if (valid && item.quantity != null) result.put(item.id, item);
            else sum.remove(item.productionLineId);
        }
        // 同套的不同子款不能重复下达，按配码行折回原套数；失权的生产行不能恢复为部分数量。
        MpsService.occupiedSets(List.copyOf(result.values())).forEach((line, quantity) -> add(sum, line, quantity, true));
        return result;
    }

    /** 定位全部已审排产 -> 按原部门及本人范围核验排产和制单来源 -> 返回与报工匹配的有效行。 */
    private Map<Long, SupplyRecord> schedules(Map<Long, OrderTrackVO> rows, Map<Long, MpsLine> sources, TrackSets sets) {
        // 只取用于检测不完整合计的业务关联键。
        var keys = supply.selectList(Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getProductionId)
                .eq(SupplyRecord::getKind, Schedule.name()).eq(SupplyRecord::getStatus, APPROVED)
                .in(SupplyRecord::getProductionId, rows.keySet()));
        // 不以报工授权替代排产的数量与日期权限。
        boolean quantity = fields.canView(Schedule.resource, "quantity");
        boolean date = fields.canView(Schedule.resource, "bizDate");
        boolean mpsLink = fields.canView(Schedule.resource, "mpsLineId");
        // 真实参与汇总的记录按当前人的排产范围重查。
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getOrderId, SupplyRecord::getProductionId,
                        SupplyRecord::getQuantity, SupplyRecord::getBizDate, SupplyRecord::getStyleId, SupplyRecord::getMpsLineId)
                .eq(SupplyRecord::getKind, Schedule.name()).eq(SupplyRecord::getStatus, APPROVED)
                .in(SupplyRecord::getProductionId, rows.keySet());
        var schedules = supply.selectList(scopes.query(query, Schedule.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy))
                .stream().collect(Collectors.toMap(SupplyRecord::getId, Function.identity()));
        // 按配码行独立累计，缺权的行不参与后续报工归属校验。
        var sums = sets.stage(rows.keySet(), quantity);
        for (var key : keys) {
            // 校验已审排产的生产订单和制单归属。
            var plan = schedules.get(key.id);
            var row = rows.get(key.productionId);
            if (plan == null || !row.getOrderId().equals(plan.orderId) || plan.mpsLineId != null
                    && (!mpsLink || !sources.containsKey(plan.mpsLineId)
                    || !plan.productionId.equals(sources.get(plan.mpsLineId).productionLineId))) {
                sums.totals.remove(key.productionId);
                schedules.remove(key.id);
                continue;
            }
            // 仅统计已审批的拆分结果，草稿不提前增加排产进度。
            sums.add(key.productionId, plan.mpsLineId, plan.styleId, plan.quantity, true);
            if (date && plan.bizDate != null && (row.getLastScheduledDate() == null
                    || plan.bizDate.isAfter(row.getLastScheduledDate()))) row.setLastScheduledDate(plan.bizDate);
        }
        // 整行有权才提供排期，不把已撤权的计划当作空档。
        rows.forEach((id, row) -> {
            row.setScheduledQty(plain(sums.value(id)));
            if (!sums.totals.containsKey(id)) row.setLastScheduledDate(null);
        });
        return schedules;
    }

    /** 读取已审报工 -> 复核排产、报工和制单归属 -> 按合格数量统计，保留全部报工键用于后续权限链核验。 */
    private Map<Long, SupplyRecord> reports(Map<Long, OrderTrackVO> rows, Map<Long, MpsLine> sources,
                                             TrackSets.Stage sum, Map<Long, SupplyRecord> schedules) {
        // 先识别全部报工，隐藏的记录不能在去重或求和时被漏掉。
        var records = supply.selectList(Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getSourceId, SupplyRecord::getProductionId, SupplyRecord::getOrderId,
                        SupplyRecord::getStyleId, SupplyRecord::getMpsLineId, SupplyRecord::getQuantity, SupplyRecord::getRejected)
                .eq(SupplyRecord::getKind, Progress.name()).eq(SupplyRecord::getStatus, APPROVED)
                .in(SupplyRecord::getProductionId, rows.keySet()));
        if (records.isEmpty()) return Map.of();
        // 批量核实报工部门及创建人。
        var q = Wrappers.lambdaQuery(SupplyRecord.class).select(SupplyRecord::getId)
                .eq(SupplyRecord::getKind, Progress.name()).in(SupplyRecord::getId, records.stream().map(SupplyRecord::getId).toList());
        // 只需要已授权的报工主键集合。
        var visible = supply.selectList(scopes.query(q, Progress.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy))
                .stream().map(SupplyRecord::getId).collect(Collectors.toSet());
        // 旧报工可以不挂制单，已经挂靠的报工须同时具备排产与报工的制单字段权。
        boolean canLink = fields.canView(Schedule.resource, "mpsLineId") && fields.canView(Progress.resource, "mpsLineId");
        for (var record : records) {
            // 核对来源后仅统计合格产量，不合格数不能进入入库限额。
            boolean valid = visible.contains(record.id) && linked(record, schedules.get(record.sourceId),
                    rows.get(record.productionId).getOrderId(), canLink ? sources : Map.of());
            var good = record.quantity == null ? null : record.quantity.subtract(Objects.requireNonNullElse(record.rejected, BigDecimal.ZERO));
            sum.add(record.productionId, record.mpsLineId, record.styleId, good, valid);
        }
        // 下游入库通过报工主键定位生产行。
        return records.stream().collect(Collectors.toMap(SupplyRecord::getId, Function.identity()));
    }

    /** 排产与报工来源匹配 -> 有制单时追加明细归属核验，旧报工仅按原生产行归属。 */
    static boolean linked(SupplyRecord report, SupplyRecord schedule, Long orderId, Map<Long, MpsLine> sources) {
        // 不接受跨生产单、款号、生产行或制单行的来源。
        return schedule != null && orderId.equals(report.orderId) && orderId.equals(schedule.orderId)
                && report.productionId.equals(schedule.productionId) && report.styleId != null && report.styleId.equals(schedule.styleId)
                && Objects.equals(report.mpsLineId, schedule.mpsLineId)
                && (report.mpsLineId == null || sources.containsKey(report.mpsLineId)
                && report.productionId.equals(sources.get(report.mpsLineId).productionLineId));
    }

    /** 检查仓库范围 -> 非全部场景仅允许明确列出的仓库，空仓库始终不可见。 */
    static boolean warehouse(ResolvedDataScope access, Long id) {
        // NONE 及非仓库维度不能被解释为无条件查询。
        return id != null && (access.kind() == ResolvedDataScope.Kind.ALL
                || access.kind() == ResolvedDataScope.Kind.WAREHOUSES && access.warehouseIds().contains(id));
    }

    /** 找到报工的入库行 -> 仅保留已过账自制入库 -> 原仓、单据、制单链全部可见才累加入库量。 */
    private void receive(Map<Long, SupplyRecord> reports, TrackSets.Stage sum, ResolvedDataScope warehouses) {
        // 同一报工允许按批入库，不能用报工数量代替入库。
        var items = stockLines.selectList(Wrappers.lambdaQuery(StockLine.class)
                .select(StockLine::getDocumentId, StockLine::getProgressId, StockLine::getStyleId,
                        StockLine::getQuantity, StockLine::getMpsLineId)
                .in(StockLine::getProgressId, reports.keySet()));
        if (items.isEmpty()) return;
        // 构造相同的过账状态边界以区分未过账和越权。
        var q = Wrappers.lambdaQuery(StockDocument.class).eq(StockDocument::getKind, selfin.name())
                .eq(StockDocument::getStatus, POSTED)
                .in(StockDocument::getId, items.stream().map(StockLine::getDocumentId).distinct().toList());
        // 已过账但不可见的记录仍要令该行的合计失效。
        var posted = stockDocuments.selectList(q.clone().select(StockDocument::getId)).stream()
                .map(StockDocument::getId).collect(Collectors.toSet());
        if (posted.isEmpty()) return;
        // 取得原始部门和创建人范围内且当前仓有权查看的自制入库。
        var visible = stockDocuments.selectList(scopes.query(q.select(StockDocument::getId, StockDocument::getWarehouseId),
                        selfin.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy)).stream()
                .filter(doc -> warehouse(warehouses, doc.warehouseId)).map(StockDocument::getId).collect(Collectors.toSet());
        // 未挂制单的历史入库不要求新增制单字段权限。
        boolean canLink = stock.authorized(selfin, "mpsLineId");
        for (var item : items) {
            // 仅处理真实入库，排除草稿及冲销。
            if (!posted.contains(item.documentId)) continue;
            // 核对原报工的款号与关联制单，不能借其他生产行的报工。
            var report = reports.get(item.progressId);
            sum.add(report.productionId, item.mpsLineId, item.styleId, item.quantity, visible.contains(item.documentId)
                    && Objects.equals(report.styleId, item.styleId) && Objects.equals(report.mpsLineId, item.mpsLineId)
                    && (item.mpsLineId == null || canLink));
        }
    }

    /** 校验外协来源链 -> 加工核对生产订单，入退库核对来源行与仓库。 */
    private boolean canCooperate(CooperationKind kind) {
        // 原业务服务同时检查单头、明细组及来源档案。
        return allowed(kind.permission + "query") && cooperation.authorized(kind, "status")
                && cooperation.authorized(kind, "quantity") && cooperation.authorized(kind, "lineType")
                && (kind == process ? cooperation.authorized(kind, "productionLineId")
                : cooperation.authorized(kind, "warehouseId") && cooperation.authorized(kind, "sourceLineId"));
    }

    /** 分层计算已审核加工、已过账入库与退货 -> 检查每个头键的部门、创建人与仓库。 */
    private Set<Long> permitted(CooperationKind kind, Collection<Long> ids, ResolvedDataScope warehouses) {
        // 上游加工没有仓库维度，入库、退货单必须单独核验。
        var q = Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getWarehouseId)
                .eq(CooperationDocument::getKind, kind.name()).in(CooperationDocument::getId, ids);
        // 先按原单范围过滤，再取可见仓库交集。
        return cooperationDocuments.selectList(scopes.query(q, kind.scope, CooperationDocument::getDepartmentId,
                        CooperationDocument::getCreateBy)).stream()
                .filter(doc -> kind == process || warehouse(warehouses, doc.warehouseId))
                .map(CooperationDocument::getId).collect(Collectors.toSet());
    }

    /** 查询当前层单据 -> 只取成品产出明细，跳过加工耗料和其他上下游业务。 */
    private List<CooperationLine> outputs(Collection<Long> ids) {
        // 空上游绝不发起无条件查询。
        if (ids.isEmpty()) return List.of();
        // 加工行和其后续入退库行共用 OUTPUT 标志。
        return cooperationLines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                .select(CooperationLine::getId, CooperationLine::getDocumentId, CooperationLine::getSourceLineId,
                        CooperationLine::getProductionLineId, CooperationLine::getMpsLineId,
                        CooperationLine::getStyleId, CooperationLine::getQuantity)
                .in(CooperationLine::getDocumentId, ids).eq(CooperationLine::getLineType, OUTPUT));
    }

    /** 从实际加工产出行出发 -> 依次遍历已过账的入库、退货 -> 同一生产行只保留可见的完整净量。 */
    private void outsource(Map<Long, OrderTrackVO> rows, Map<Long, MpsLine> sources,
                           TrackSets.Stage sum, ResolvedDataScope warehouses) {
        // 读取关联生产单的已审加工单，按实际生产明细归属，不能根据款号猜测。
        var heads = cooperationDocuments.selectList(Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getProductionId, CooperationDocument::getMpsId)
                .eq(CooperationDocument::getKind, process.name()).eq(CooperationDocument::getStatus, APPROVED)
                .in(CooperationDocument::getProductionId, rows.values().stream().map(OrderTrackVO::getOrderId).distinct().toList()))
                .stream().collect(Collectors.toMap(CooperationDocument::getId, Function.identity()));
        if (heads.isEmpty()) return;
        // 透传到下一层的仅是内部键，绝不把无权单号返回前端。
        var origins = new HashMap<Long, CooperationLine>();
        // 加工、收货、退货分别判断来源单据的可见范围。
        var visible = permitted(process, heads.keySet(), warehouses);
        // 按源单制单字段权限识别新旧关联。
        boolean canLink = cooperation.authorized(process, "mpsId");
        for (var line : outputs(heads.keySet())) {
            // 当前批次仅处理实际挂靠的生产行。
            if (line.productionLineId == null || !rows.containsKey(line.productionLineId)) continue;
            // 对应加工头和制单行必须属于同一生产单。
            var head = heads.get(line.documentId);
            // 失权行占位保留生产行身份，不允许对其入退库计算部分净额。
            boolean valid = visible.contains(head.id) && head.productionId.equals(rows.get(line.productionLineId).getOrderId())
                    && linked(head, line, canLink ? sources : Map.of());
            if (!valid) sum.totals.remove(line.productionLineId);
            origins.put(line.id, line);
        }
        // 使用上层行键遍历出入库，分批不能出现一对多联表导致的入库重复。
        var receipts = movements(processin, origins, sum, warehouses);
        movements(processreturn, receipts, sum, warehouses);
    }

    /** 加工无制单则保留旧数据 -> 有制单时校验制单主键和具体生产行归属。 */
    static boolean linked(CooperationDocument head, CooperationLine line, Map<Long, MpsLine> sources) {
        if (head.mpsId == null) return line.mpsLineId == null;
        if (line.mpsLineId == null) return false;
        // 制单及生产行都必须匹配，不使用行序或同色同码代替。
        var issued = sources.get(line.mpsLineId);
        return issued != null && head.mpsId.equals(issued.orderId) && line.productionLineId.equals(issued.productionLineId);
    }

    /** 按直接来源单据和行键归集 -> 核对单头归属和可见性 -> 入库加、退货减，生成下一层的生产行归属。 */
    private Map<Long, CooperationLine> movements(CooperationKind kind, Map<Long, CooperationLine> parents,
                                                TrackSets.Stage sum, ResolvedDataScope warehouses) {
        if (parents.isEmpty()) return Map.of();
        // 仅过账动作影响完工，作废和冲销不计。
        var heads = cooperationDocuments.selectList(Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getSourceId)
                .eq(CooperationDocument::getKind, kind.name()).eq(CooperationDocument::getStatus, POSTED)
                .in(CooperationDocument::getSourceId, parents.values().stream().map(CooperationLine::getDocumentId).distinct().toList()))
                .stream().collect(Collectors.toMap(CooperationDocument::getId, CooperationDocument::getSourceId));
        if (heads.isEmpty()) return Map.of();
        // 本层授权必须包括当前仓。
        var visible = permitted(kind, heads.keySet(), warehouses);
        // 仅供下一层退货按原入库明细定位。
        var result = new HashMap<Long, CooperationLine>();
        for (var line : outputs(heads.keySet())) {
            // 外协单可混合其他订单行，不能按单头合计。
            var parent = parents.get(line.sourceLineId);
            if (parent == null) continue;
            // 在本次查询投影上记录归属，不回写外协单或新增业务记录。
            line.productionLineId = parent.productionLineId;
            // 两层来源必须主从对应，且款号不能变化。
            boolean valid = visible.contains(line.documentId) && parent.documentId.equals(heads.get(line.documentId))
                    && Objects.equals(parent.styleId, line.styleId)
                    && (line.mpsLineId == null || Objects.equals(parent.mpsLineId, line.mpsLineId));
            // 退货沿原收货行追到加工输出的制单配码，不能按款号猜测行归属。
            line.mpsLineId = parent.mpsLineId;
            var net = kind == processreturn && line.quantity != null ? line.quantity.negate() : line.quantity;
            sum.add(parent.productionLineId, parent.mpsLineId, parent.styleId, net, valid);
            result.put(line.id, line);
        }
        return result;
    }
}
