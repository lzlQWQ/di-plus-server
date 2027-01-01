package com.diluxue.diplus.boot.module.business.track.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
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
import java.util.HashSet;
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
import static com.diluxue.diplus.boot.module.business.track.service.OrderTrackService.require;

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

    /**
     * 单张订单核对期间的显示信息。每次请求重新创建，原范围验证过的名称不进入单据实体或共享缓存。
     * @author DiPlus
     * @since 2027/01/01
     */
    static final class Receipts {
        /** 生产订单配码行与款号的原始键，不能用同色同码或单号相同替代。 */
        private final Map<Long, Long> styles;
        /** 返回给当前详情的整件入库原行。 */
        private final List<OrderTrackVO.SelfReceipt> entries;
        /** 已通过制单本人、部门及款号范围校验的制单号。 */
        private final Map<Long, String> mpsNumbers = new HashMap<>();
        /** 当前生产行关联的有权报工单号。 */
        private final Map<Long, String> reportNumbers = new HashMap<>();
        /** 查询中每个入库原行只能出现一次，分批单据使用各自真实行键。 */
        private final Set<Long> seen = new HashSet<>();

        /**
         * 接收当前生产行款号 -> 绑定本次详情的独立输出容器。
         * @param styles 原生产订单行已授权的款号主键
         * @param entries 仅供本次快照收集已过账整件
         */
        Receipts(Map<Long, Long> styles, List<OrderTrackVO.SelfReceipt> entries) {
            // 两组数据均由服务器本次查询生成，未采用前端提交的行、款号或数量。
            this.styles = styles;
            this.entries = entries;
        }

        /**
         * 核实已过账入库的行与报工来源 -> 有制单时校验行和款号并排除套装子件 -> 追加整件实收。
         * @param row 仅来自已过账自制入库的真实原行
         * @param head 经单据范围和仓库过滤的入库单头
         * @param report 排产和报工双侧核对过的已审记录
         * @param line 已关联的制单原行，历史直接报工无此字段
         */
        void append(StockLine row, StockDocument head, SupplyRecord report, MpsLine line) {
            // 缺失、重复或错挂的行不能作为可核对的完整收货，统一拒绝而不显示部分数据。
            require(row.id != null && row.id > 0 && seen.add(row.id) && row.sequence != null && row.sequence > 0
                    && row.quantity != null && row.quantity.signum() > 0 && row.styleId != null && row.progressId != null
                    && head != null && head.id != null && head.id.equals(row.documentId)
                    && head.number != null && !head.number.isBlank() && report != null && row.progressId.equals(report.id)
                    && row.styleId.equals(report.styleId) && Objects.equals(row.mpsLineId, report.mpsLineId)
                    && report.productionId != null && styles.containsKey(report.productionId));
            // 报工必须在本人和部门范围内，与制单行均按真实键取得标题。
            var progressNumber = reportNumbers.get(report.id);
            require(progressNumber != null && !progressNumber.isBlank() && (row.mpsLineId == null) == (line == null));
            // 旧直接报工无制单，不凭款号补写其来源或伪造行序。
            String mpsNumber = null;
            if (line != null) {
                // 制单号属于另一个业务入口，开放应用需单独拥有其详情。
                RequestUtil.requireOpenRoute("GET /openapi/mps/order/{id}");
                require(row.mpsLineId.equals(line.id) && report.productionId.equals(line.productionLineId)
                        && row.styleId.equals(line.itemId) && line.seq != null && line.seq > 0);
                // 已验证生产行的制单头才会进入标题映射。
                mpsNumber = mpsNumbers.get(line.orderId);
                require(mpsNumber != null && !mpsNumber.isBlank());
                if (line.setItemId != null) {
                    // 套装子件仍按原进度折算，不能把实际子件数量列为整件或加入整件小计。
                    require(line.setItemId.equals(styles.get(report.productionId)));
                    return;
                }
            }
            // 整件的入库款号必须与原生产行一致。保留原始字符串主键及十进制件数。
            require(row.styleId.equals(styles.get(report.productionId)));
            entries.add(new OrderTrackVO.SelfReceipt(row.id.toString(), report.productionId.toString(),
                    head.date, head.number, row.sequence, progressNumber, mpsNumber, line == null ? null : line.seq, plain(row.quantity)));
        }
    }

    /** 检查入库查询与原行 -> 检查报工、生产来源和仓库字段 -> 只在额外有单号及业务日权限时允许逐笔核对。 */
    boolean canTraceReceipts() {
        // StockService 继续检查明细父组、关联报工、排产、款号和仓库权限，不能只判断本张报表。
        return allowed(selfin.permission + "query") && List.of("number", "date", "status", "lines", "warehouseId",
                "styleId", "progressId", "quantity").stream().allMatch(key -> stock.authorized(selfin, key));
    }

    /** 进度和派工来源都须能读取制单、原始生产行和数量。 */
    boolean canIssue() {
        return allowed("mps:order:query") && List.of("number", "status", "productionId",
                "lines", "productionLineId", "quantity").stream().allMatch(mps::authorized);
    }

    /** 取授权生产行 -> 分别归集下达、合格报工和两类入库 -> 仅当两个入库来源均完整时返回净入库。 */
    void fill(Map<Long, OrderTrackVO> rows, Map<Long, TradeOrderEntity> orders) {
        // 不附带入库原单凭据的列表与汇总保持原调用。
        fill(rows, orders, null);
    }

    /**
     * 取有权生产行 -> 核对报工和成品入库 -> 需要时同步收集整件原行 -> 汇总原有进度。
     * @param rows 按真实配码行定位的报表结果
     * @param orders 通过原始操作范围复核的生产订单
     * @param receipts 仅指定单张订单明细时传入，其余调用不取单号
     */
    void fill(Map<Long, OrderTrackVO> rows, Map<Long, TradeOrderEntity> orders, Receipts receipts) {
        // 无授权行时禁止放开来源查询。
        if (rows.isEmpty()) return;
        // 制单是否能作为数量来源需同时检查制单明细、生产订单和款号。
        boolean canIssue = canIssue();
        // 无制单权限时仍能读取未关联制单的历史报工和外协。
        var issued = totals(rows.keySet(), canIssue);
        // 当前批次可见的制单明细按行键取用，避免下游跨单复用。
        var sources = canIssue ? issued(rows, issued, receipts) : Map.<Long, MpsLine>of();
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
            var reports = reports(rows, sources, reported, schedules, receipts);
            // 仅在有入库权限且存在报工时查自制入库明细。
            received.totals.keySet().retainAll(reported.totals.keySet());
            if (!received.totals.isEmpty() && !reports.isEmpty()) receive(reports, received, warehouses, sources, receipts);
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
        // 派工交集只使用原制单行，不需要入库详情。
        return issued(rows, sum, null);
    }

    /** 核对完整已审制单母集 -> 按原范围取得可见单头 -> 仅为入库核对保留真实单号与行序。 */
    private Map<Long, MpsLine> issued(Map<Long, OrderTrackVO> rows, Map<Long, BigDecimal> sum, Receipts receipts) {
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
                .select(MpsLine::getId, MpsLine::getOrderId, MpsLine::getProductionLineId, MpsLine::getSeq,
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
            if (valid && item.quantity != null) {
                // 当前行和制单头同时可见才可被后续组装关联。
                result.put(item.id, item);
                if (receipts != null) receipts.mpsNumbers.put(item.orderId, head.number());
            } else {
                // 缺任一制单行就不能保留部分下达量。
                sum.remove(item.productionLineId);
            }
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
                                             TrackSets.Stage sum, Map<Long, SupplyRecord> schedules, Receipts receipts) {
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
        // 原汇总只读主键。明确核对入库时，另读本部门或本人可见的原报工单号。
        if (receipts != null) q.select(SupplyRecord::getId, SupplyRecord::getNumber);
        // 未纳入原排产、报工范围的记录不得提供任何明细标题。
        var visible = supply.selectList(scopes.query(q, Progress.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy))
                .stream().collect(Collectors.toMap(SupplyRecord::getId, Function.identity()));
        // 旧报工可以不挂制单，已经挂靠的报工须同时具备排产与报工的制单字段权。
        boolean canLink = fields.canView(Schedule.resource, "mpsLineId") && fields.canView(Progress.resource, "mpsLineId");
        for (var record : records) {
            // 核对来源后仅统计合格产量，不合格数不能进入入库限额。
            boolean valid = visible.containsKey(record.id) && linked(record, schedules.get(record.sourceId),
                    rows.get(record.productionId).getOrderId(), canLink ? sources : Map.of());
            // 通过真实来源校验后，才将复核过的单号用于展示。
            if (receipts != null && valid) receipts.reportNumbers.put(record.id, visible.get(record.id).number);
            // 汇总仍使用原业务合格数，逐行核对所用数量由原入库行提供。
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
    private void receive(Map<Long, SupplyRecord> reports, TrackSets.Stage sum, ResolvedDataScope warehouses,
                         Map<Long, MpsLine> sources, Receipts receipts) {
        // 同一报工允许按批入库，不能用报工数量代替入库。
        var items = stockLines.selectList(Wrappers.lambdaQuery(StockLine.class)
                .select(StockLine::getId, StockLine::getSequence, StockLine::getDocumentId, StockLine::getProgressId,
                        StockLine::getStyleId, StockLine::getQuantity, StockLine::getMpsLineId)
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
        if (receipts != null) {
            // 受限仓不得先加载全仓单号再向前端过滤。原单范围仍由 scopes.query 逐层叠加。
            if (warehouses.kind() == ResolvedDataScope.Kind.WAREHOUSES) {
                // 仓库空集合不能退化为无条件读取。
                require(warehouses.warehouseIds() != null && !warehouses.warehouseIds().isEmpty());
                q.in(StockDocument::getWarehouseId, warehouses.warehouseIds());
            }
            // 只为本次单张订单核对读取获权的日期和单号。
            q.select(StockDocument::getId, StockDocument::getWarehouseId, StockDocument::getDate, StockDocument::getNumber);
        } else {
            // 其他场景沿用原范围标识集合，不读取入库单号与日期。
            q.select(StockDocument::getId, StockDocument::getWarehouseId);
        }
        // 再按原部门、本人和仓库取交集。按单号相同、同款或同仓都不能证明来源相同。
        var visible = stockDocuments.selectList(scopes.query(q, selfin.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy))
                .stream().filter(doc -> warehouse(warehouses, doc.warehouseId))
                .collect(Collectors.toMap(StockDocument::getId, Function.identity()));
        // 未挂制单的历史入库不要求新增制单字段权限。
        boolean canLink = stock.authorized(selfin, "mpsLineId");
        for (var item : items) {
            // 仅处理真实入库，排除草稿及冲销。
            if (!posted.contains(item.documentId)) continue;
            // 核对原报工的款号与关联制单，不能借其他生产行的报工。
            var report = reports.get(item.progressId);
            sum.add(report.productionId, item.mpsLineId, item.styleId, item.quantity, visible.containsKey(item.documentId)
                    && Objects.equals(report.styleId, item.styleId) && Objects.equals(report.mpsLineId, item.mpsLineId)
                    && (item.mpsLineId == null || canLink));
            if (receipts != null) {
                // 不允许把某一笔不可见的入库折成零，也不能取其余行重建部分合计。
                require(sum.totals.containsKey(report.productionId));
                // 无制单的早期报工保留直接来源，有制单时必须精确匹配本次核验过的制单行。
                receipts.append(item, visible.get(item.documentId), report,
                        item.mpsLineId == null ? null : sources.get(item.mpsLineId));
            }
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
