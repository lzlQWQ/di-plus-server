package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import java.util.TreeMap;

import com.diluxue.diplus.boot.module.business.finance.tradefee.dao.TradeFeeDao;

import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService;
import com.diluxue.diplus.boot.module.business.supply.service.DeliverySignatureGuard;
import com.diluxue.diplus.boot.module.business.supply.domain.bo.MaterialMovementBO;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;

import com.diluxue.diplus.boot.module.business.order.service.impl.ProductionCloseService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO.Dispatch;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO.ScanBatch;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO.Transition;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsSampleEntity;
import com.diluxue.diplus.boot.module.business.mps.service.MpsSampleService;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeAllocationDao;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeAllocation;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeService;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Lookup;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Query;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockCountController.Selection;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.packing.service.PackingService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockRatioDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesClosingTransferVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockRatioVO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.DateTimeException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.*;
import static java.math.BigDecimal.ZERO;

/**
 * 库存单据的分页、草稿和状态流转。部门及创建人范围与授权仓库取交集，行数据继承单头。
 * 修改先锁单头再复核版本，来源、库存、单据、明细和动态字段共用同一事务。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StockService {
    @Autowired
    private DeliverySignatureGuard deliverySignatures;
    @Autowired
    private StockRatios allocationRatios;
    @Autowired
    private SaleProofs saleProofs;
    @Autowired
    private ReceiptService receipts;
    @Autowired
    private ObjectProvider<DispatchService> dispatchJobs;

    /** 已锁交接单时检查下游占用 -> 有效自制入库尚未作废则禁止撤回交接。 */
    public void requireDispatchFree(Long id) {
        check(lines.receiptUsage(id, null).signum() == 0, "交接已用于成品入库，请先作废入库单");
    }

    /** 按交接键归并本单请求 -> 同序加锁 -> 在已核实的报工制单行上额外限制签收数量。 */
    private void verifyDispatch(StockDocument doc, List<StockLine> rows) {
        // 报工和交接是同一件成品的两道上限，不能相加成新额度。
        var grouped = rows.stream().filter(row -> row.dispatchId != null)
                .collect(Collectors.groupingBy(StockLine::getDispatchId, TreeMap::new, Collectors.toList()));
        for (var entry : grouped.entrySet()) {
            require(authorized(selfin, "dispatchId") && authorized(selfin, "progressId") && authorized(selfin, "quantity"));
            // 签收记录必须属于同一生产制单配码行。
            var source = dispatchJobs.getObject().paySource(entry.getKey(), true);
            check(source != null && source.getMpsLineId() != null && entry.getValue().stream()
                    .allMatch(row -> source.getMpsLineId().equals(row.mpsLineId)), "交接和报工必须属于相同制单配码行");
            // 计算全单总量，拆成多行也不能绕开交接额度。
            var demand = entry.getValue().stream().map(StockLine::getQuantity).reduce(ZERO, BigDecimal::add);
            check(lines.receiptUsage(entry.getKey(), doc.id).add(demand).compareTo(source.getQuantity()) <= 0,
                    "入库件数超过交接可用量");
        }
    }

    /** 锁定原销售与仓库 -> 校验原单归属和可操作范围，冲销不放宽单据权限。 */
    StockDocument receiptSale(Long origin, Long target) {
        require(sale, "query");
        require(authorized(sale, "status"));
        var doc = lockDocuments(sale, List.of(target), null).getFirst();
        check(origin.equals(doc.receiptOriginId), "联动出库来源已变化");
        return doc;
    }

    /** 整批按同一动作核验 -> 锁仓锁单 -> 复核来源、版本及过账状态 -> 逐单审计，失败整批回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> reviewReceipt(StockUpdateDTO.ReceiptBatch batch, boolean approve) {
        require(selfin, approve ? "financeApprove" : "financeReverse");
        require(List.of("status", "financeApproved", "warehouseId", "quantity", "progressId")
                .stream().allMatch(key -> authorized(selfin, key)));
        // 一次锁齐仓库和来源，任何记录缺权整批失败。
        var versions = ReceiptService.versions(batch);
        for (var doc : lockDocuments(selfin, versions.keySet(), null)) {
            warehouses(doc);
            verifyStored(selfin, doc, children(doc.id));
            ReceiptService.review(doc.version, versions.get(doc.id), doc.status, doc.financeApproved, approve);
            // 使用原单乐观锁和 POSTED 条件，仅改变财审标志。
            doc.financeApproved = approve;
            persist(selfin, doc, POSTED);
            audit.record(doc, approve ? "financeReview" : "undoFinanceReview", POSTED);
        }
        return batch.records().stream().map(row -> row.id().toString()).toList();
    }

    /** 按公司策略限制直接审核，既有已提交单不受开关切换影响。 */
    @Autowired
    private ObjectProvider<AutomationService> countAutomation;
    @Autowired
    private ObjectProvider<TransportService> transport;

    /** 查询已过账原单 -> 指定单据时按仓库与单据顺序锁定 -> 裁剪为可拼柜或排运的单号和合计。 */
    public List<StockDocument> transportSources(StockKind kind, String keyword, Long id, boolean lock) {
        return transportDocuments(kind, keyword, id, lock, true);
    }

    /** 已作废装运单回查原单号，不提供候选、可用量或库存实体。 */
    public String transportHistoryLabel(StockKind kind, Long id) {
        require(id != null && id > 0);
        return transportDocuments(kind, null, id, false, false).getFirst().number;
    }

    /** 历史精确回查只取消过账状态限制，单据、仓库、原始行及字段仍按同一操作范围核验。 */
    private List<StockDocument> transportDocuments(StockKind kind, String keyword, Long id, boolean lock, boolean active) {
        // 明细、数量和派生合计同时授权，仓库及上游引用由原单据服务核对。
        require((kind == sale || kind == allocate) && authorized(kind, "number") && authorized(kind, "status")
                && authorized(kind, "totalQuantity") && authorized(kind, "unit") && authorized(kind, "warehouseId"));
        if (id != null && lock) {
            // 和冲销保持同一锁顺序，后续读取以锁后状态为准。
            lockDocuments(kind, List.of(id), null);
        }
        // 模糊条件只作用于可见单号，不能借人员关联取得其他部门的单据。
        var query = scoped(kind, criteria(kind).eq(active, StockDocument::getStatus, POSTED)
                .gt(StockDocument::getTotalQuantity, ZERO)
                .eq(id != null, StockDocument::getId, id)
                .like(keyword != null && !keyword.isBlank(), StockDocument::getNumber, keyword)
                .orderByDesc(StockDocument::getCreateTime), false);
        // 只返回当前可追溯到全部授权行的候选。
        var rows = documents.selectPage(new Page<>(1, 50, false), query).getRecords();
        if (rows.isEmpty()) {
            require(id == null);
            return List.of();
        }
        // 统一预取来源。候选中有一张混单位或部分失权的历史单时，保留其余可用单据。
        var items = lines.selectList(Wrappers.lambdaQuery(StockLine.class)
                .in(StockLine::getDocumentId, rows.stream().map(StockDocument::getId).toList()));
        references.preload(kind, rows, items);
        var salesIds = items.stream().map(StockLine::getSalesLineId).filter(Objects::nonNull).collect(Collectors.toSet());
        var permitted = salesIds.isEmpty() ? Set.<Long>of() : sales.operationLabels(salesIds).keySet();
        var grouped = items.stream().collect(Collectors.groupingBy(StockLine::getDocumentId));
        var result = new ArrayList<StockDocument>();
        for (var doc : rows) {
            var details = grouped.getOrDefault(doc.id, List.of());
            if (doc.totalQuantity != null && doc.totalQuantity.signum() > 0 && singleUnit(details)
                    && details.stream().allMatch(row -> (row.salesLineId == null || permitted.contains(row.salesLineId))
                        && sourceVisible(kind, row) && references.canSeeDimension(kind, row, "unit"))) {
                result.add(doc);
            }
        }
        // 编辑和流转必须精确命中指定来源，不允许降级为空或替换来源。
        require(id == null || result.size() == 1 && id.equals(result.getFirst().id));
        return result;
    }
    /** 成品合并复用调整单发号和记账，流转时按需反查来源，避免构造循环。 */
    @Autowired
    private ObjectProvider<FinishedLotService> finishedLots;
    @Autowired
    private ObjectProvider<ProductionCloseService> productionClosing;
    /** 手动审核、过账时按需回查领料通知，避免两个业务服务在启动时互相构造。 */
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.beans.factory.ObjectProvider<NoticeService> notices;
    /** 仅核实其他出库是否受上游通知约束，不读取或回传通知单号。 */
    @Autowired
    private NoticeAllocationDao noticeAllocations;
    /** 同仓调拨由抵扣单发起，手动过账时再核验两端订单与抵扣单。 */
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.beans.factory.ObjectProvider<com.diluxue.diplus.boot.module.business.supply.service.SupplyService> reservations;
    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.business.finance.service.StatementSources statements;
    /** 销售出库冲销前检查出口发票，锁定期内不允许并发开票。 */
    @Autowired
    private TradeFeeDao tradeFeeDao;
    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.business.sales.service.SalesBridge sales;
    private final StockDocumentDao documents;
    private final StockLineDao lines;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final SnowflakeIdGenerator ids;
    private final StockReferences references;
    private final StockEngine engine;
    private final StockAudit audit;
    private final UserDao users;
    private final BizNoUtil numbers;
    /** 仅装箱来源写入时延迟取得装箱服务，保持原单据与装箱使用相同锁顺序。 */
    @Autowired
    private ObjectProvider<PackingService> packing;

    /**
     * 读取本人的装箱来源。核对仓库及原单范围 -> 批量校验全部规格来源 -> 仅返回整单可见的来源。
     * @param kind 入库或销售出库类别
     * @param keys 已按装箱范围筛出的来源键
     * @param lock 写入前仅锁定当前来源，并校验仓库操作权
     * @return 可整单分件的成品单据，缺少必要列时返回空集合
     */
    public List<StockDocument> packingSources(StockKind kind, Collection<Long> keys, boolean lock) {
        // 其他库存类别不支持以单件码过账。分页遇来源撤权不透露数量。
        if (keys.isEmpty() || !Set.of(selfin, otherin, sale).contains(kind) || !granted(kind.permission + "query")
                || !List.of("number", "status", "warehouseId", "lines", "quantity", "skuId", "unit").stream()
                    .allMatch(key -> authorized(kind, key))) return List.of();
        // 唯一的锁入口始终为仓库再单头，锁定后读取本次交易的实际明细。
        var docs = lock ? lockDocuments(kind, keys, null) : documents.selectList(scoped(kind,
                criteria(kind).in(StockDocument::getId, keys).orderByDesc(StockDocument::getCreateTime), false));
        if (docs.isEmpty()) return List.of();
        // 按真实库存行分组，避免按 SKU 合并不同报工、批次或配货来源。
        var items = lines.selectList(Wrappers.lambdaQuery(StockLine.class).in(StockLine::getDocumentId,
                docs.stream().map(StockDocument::getId).toList()).orderByAsc(StockLine::getDocumentId, StockLine::getSequence));
        // 复核原销售、报工、批次与规格，明细缺权不能回传部分数量。
        if (lock) requireSalesSources(items);
        references.preload(kind, docs, items);
        var grouped = items.stream().collect(Collectors.groupingBy(StockLine::getDocumentId));
        // 来源单据仅供装箱服务内核验，不得在控制器中直接返回库存实体。
        var result = new ArrayList<StockDocument>();
        // 非锁定只读批读在本次来源核验内复用交接核验标签（含空结果），锁定写入路径仍逐行独立核验。
        Map<Long, Optional<String>> dispatchLabels = kind == selfin && !lock ? new HashMap<>() : null;
        for (var doc : docs) {
            // 同一来源流程内锁定仓库并复核权限。
            if (lock) warehouses(doc);
            doc.lines = grouped.getOrDefault(doc.id, List.of());
            if (singleUnit(doc.lines) && doc.lines.stream().allMatch(row -> row.skuId != null
                    && sourceVisible(kind, row, dispatchLabels)
                    && references.canSeeDimension(kind, row, "unit")
                    && references.canSeeDimension(kind, row, "skuId"))) result.add(doc);
        }
        return result;
    }
    /** 仅从锁内已核验的销售出库明细领码，配货承接时回溯真实配货行。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public Map<Long, List<String>> packingCodes(StockDocument doc, List<StockLine> rows, boolean claim) {
        if (!sale.name().equals(doc.kind)) return Map.of();
        // 直销行直接引用订单，配货转销售只关联配货行，禁止按 SKU 反推。
        var keys = rows.stream().map(StockLine::getSourceLineId).filter(Objects::nonNull).distinct().toList();
        var origins = new HashMap<Long, Long>();
        if (!keys.isEmpty()) {
            for (var row : lines.selectByIds(keys)) {
                if (row.salesLineId != null) origins.put(row.id, row.salesLineId);
            }
        }
        var links = new HashMap<Long, Long>();
        for (var row : rows) {
            var orderLine = row.sourceLineId == null ? row.salesLineId : origins.get(row.sourceLineId);
            if (orderLine != null) links.put(row.id, orderLine);
        }
        return links.isEmpty() ? Map.of() : sales.claimCodes(doc, rows, links, claim);
    }

    /** 统一按业务时区已经转换好的审计时间输出到秒。 */
    private static final DateTimeFormatter AUDIT_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 单据生命周期，作废为终止状态。 */
    private static final String DRAFT = "DRAFT";
    /** 盘点已提交，撤回后才可继续编辑。 */
    private static final String SUBMITTED = "SUBMITTED";
    /** 审核完成，待过账或安全库存已生效。 */
    private static final String APPROVED = "APPROVED";
    /** 已登记实存流水，必须冲销后才能反审核。 */
    private static final String POSTED = "POSTED";
    /** 仅配货单可释放未发余量，原已发记录继续保留。 */
    private static final String CLOSED = "CLOSED";
    /** 不再计入预占的作废单据。 */
    private static final String VOID = "VOID";
    /** 仅出库单可查的操作结果，不接受库存普通编辑。 */
    static final List<String> SALE_RESULTS = List.of("priceApproved", "financeApproved", "received");
    /** 限制单次事务的箱数和锁定批次持续时间。 */
    private static final int MAX_DISPATCH = 100;
    /** 框内可包含多个批次，单次预览限定框数和最终明细数。 */
    private static final int MAX_SCAN_FRAMES = 50;
    /** 库存草稿、盘点和整框出库沿用同一张单的明细上限。 */
    private static final int MAX_SCAN_ROWS = 500;
    /** 不从写入参数接收的单头字段。 */
    private static final List<String> READ_ONLY = List.of("number", "status", "totalQuantity", "createTime", "updateTime");

    /** 检查业务前提 -> 失败时只记录固定提示并中止事务。 */
    static void check(boolean ok, String reason) {
        if (!ok) {
            log.error("库存管理 - 校验未通过, 原因: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 检查权限交集 -> 失败时不暴露具体来源或记录的存在性。 */
    static void require(boolean ok) {
        if (!ok) {
            log.error("库存管理 - 权限被拒绝, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对操作、来源、记录范围和字段权限");
        }
    }

    /** 取得执行身份 -> 管理员直接通过，普通用户校验当前会话的有效授权。 */
    static boolean granted(String permission) {
        // 当前实际执行账号，外部应用也走统一身份。
        var user = RequestUtil.getRequestUser();
        // 权限已由登录和代理授权层裁剪。
        var grants = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag()) ||
                grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission);
    }

    /** 检查查询权限 -> 叠加当前单据动作，供前台、Excel 和开放接口复用。 */
    public void require(StockKind k, String action) {
        require(granted(k.permission + "query") && granted(k.permission + action));
    }

    /** 检查单列及明细组 -> 复核来源 -> 对计算列再检查参与运算的字段。 */
    public boolean authorized(StockKind k, String key) {
        if (!fields.canView(k.resource, key)) return false;
        if ("barcodeState".equals(key)) return (k == roll || k == otherin) && authorized(k, "barcode");
        if (k == transfer && Set.of("targetColor", "targetSpec", "colorSeries", "releaseTrack", "scanCode").contains(key)) {
            // 物料调拨字段还需明细、批次和物料档案权限，色规按原维度叠加。
            if (!authorized(k, "materialId") || !authorized(k, "lotId")) return false;
            if ("targetColor".equals(key)) return authorized(k, "color");
            if ("targetSpec".equals(key)) return authorized(k, "spec");
        }
        if (k.columns.contains(key) || k.derived.contains(key)) {
            if (!fields.canView(k.resource, "lines")) return false;
            if (k.lot() && !"lotId".equals(key) && k.derived.contains(key) && !authorized(k, "lotId")) return false;
            // 退货单继承原销售价格，禁止通过金额或合计推算无权价格。
            if (k == salereturn && k.derived.contains(key) && !authorized(k, "sourceLineId")) return false;
            if (k == salereturn && "price".equals(key) && !fields.canView(sale.resource, "price")) return false;
            // 报工选择权限失效时，单独请求派生字段也不得返回来源信息。
            if (k == selfin && k.derived.contains(key) && !authorized(k, "progressId")) return false;
        }
        return switch (key) {
            case "po", "size" -> authorized(k, "styleId");
            case "spec" -> authorized(k, "materialId");
            case "materialBarcode" -> k == StockKind.safety && authorized(k, "color") && authorized(k, "spec");
            case "mpsLineId", "styleId", "skuId", "salesLineId", "materialId", "warehouseId", "targetWarehouseId", "customerId", "factoryId", "sourceLineId", "lotId", "progressId",
                    "binId", "targetBinId" -> references.visible(k, key);
            case "totalQuantity", "balance", "available", "bookQuantity" -> authorized(k, "quantity");
            case "difference" -> authorized(k, "quantity") && authorized(k, "bookQuantity");
            case "amount" -> k.priced() && authorized(k, "quantity") && authorized(k, "price");
            case "totalAmount" -> k.priced() && authorized(k, "amount");
            default -> true;
        };
    }

    /** 复核业务入口 -> 对动态工作区、明细和列表统一检查仓库来源字段。 */
    public void requirePageQuery(StockKind k) {
        require(k, "query");
        // 字段关闭仅隐藏本单列，仓库档案查询或来源标识失权则不得查看任何库存单据。
        require(granted("basic:warehouse:query") && fields.canView("basicWarehouse", "code")
                && fields.canView("basicWarehouse", "name"));
    }

    /** 限定单据类别 -> 解析仓库范围 -> 调拨取两个仓库的访问交集。 */
    private LambdaQueryWrapper<StockDocument> criteria(StockKind k) {
        requirePageQuery(k);
        // 禁止通过同表其他单据的主键切换业务入口。
        var q = Wrappers.lambdaQuery(StockDocument.class).eq(StockDocument::getKind, k.name());
        // 调拨与盘点各自按类别整单排除，避免由主表筛选、合计及分页数量泄露受限批次。
        if ((k == transfer || k == count) && (!granted(k.permission + "fabric") || !granted(k.permission + "accessory"))) {
            q.notExists("SELECT 1 FROM stock_line sl LEFT JOIN material_item mi ON mi.id=sl.material_id AND mi.deleted=0 "
                    + "WHERE sl.document_id=stock_document.id AND sl.deleted=0 AND sl.material_id IS NOT NULL "
                    + "AND (mi.accessory_flag IS NULL OR (mi.accessory_flag=0 AND {0}=0) OR (mi.accessory_flag=1 AND {1}=0))",
                    granted(k.permission + "fabric") ? 1 : 0, granted(k.permission + "accessory") ? 1 : 0);
        }
        if (k == count && !granted(k.permission + "finished")) {
            q.notExists("SELECT 1 FROM stock_line sl WHERE sl.document_id=stock_document.id AND sl.deleted=0 AND sl.style_id IS NOT NULL");
        }
        // 仓库为空时返回不可命中的条件，不能退化为不加限制。
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (scope.kind() == ResolvedDataScope.Kind.ALL) return q;
        if (scope.kind() != ResolvedDataScope.Kind.WAREHOUSES || scope.warehouseIds().isEmpty()) {
            return q.isNull(StockDocument::getId);
        }
        q.in(StockDocument::getWarehouseId, scope.warehouseIds());
        if (k.warehouseTransfer()) q.in(StockDocument::getTargetWarehouseId, scope.warehouseIds());
        return q;
    }

    /** 区分查看和操作 -> 只对查看追加本人关联，再与原仓库条件取交集。 */
    private LambdaQueryWrapper<StockDocument> scoped(StockKind k, LambdaQueryWrapper<StockDocument> q, boolean display) {
        return display ? scopes.read(q, k.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy)
                : scopes.query(q, k.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy);
    }

    /** 核对主键和仓库 -> 按查看或操作范围查询单据，失权与不存在的提示一致。 */
    private StockDocument read(StockKind k, Long id, boolean display) {
        require(id != null && id > 0);
        // 操作前后均使用原操作范围，不接受仅因人员关联获授的单据。
        var doc = documents.selectOne(scoped(k, criteria(k).eq(StockDocument::getId, id), display));
        require(doc != null);
        return doc;
    }

    /** 只提取请求里明确指定的仓库 -> 检查本操作的仓库字段写权 -> 收集待锁定的目标。 */
    private void requestedWarehouses(StockKind k, StockUpdateDTO input, boolean add, List<Long> keys) {
        for (var key : List.of("warehouseId", "targetWarehouseId")) {
            if (!input.getValues().containsKey(key)) continue;
            // 防止通过未授权的字段占用其他仓库的行锁。
            require(k.headers.contains(key) && authorized(k, key) && fields.canEdit(k.resource + (add ? "Create" : ""), key));
            keys.add((Long) parse(Long.class, input.getValues().get(key), key));
        }
    }

    /** 预读授权范围内的仓库 -> 锁全部新旧仓 -> 按主键锁单并核对等待期间是否发生变化。 */
    private List<StockDocument> lockDocuments(StockKind k, Collection<Long> keys, StockUpdateDTO changes) {
        require(!keys.isEmpty() && keys.stream().allMatch(key -> key != null && key > 0));
        // 预读只确定锁集合，后续业务不使用这个时间点的记录。
        var before = documents.selectList(scoped(k, criteria(k).in(StockDocument::getId, keys)
                .orderByAsc(StockDocument::getId), false));
        require(before.size() == keys.size());
        // 跨仓调拨要同时锁定调出、调入及修改后的目标仓。
        var warehouseKeys = new ArrayList<Long>();
        for (var doc : before) {
            warehouseKeys.add(doc.warehouseId);
            warehouseKeys.add(doc.targetWarehouseId);
        }
        if (changes != null) requestedWarehouses(k, changes, false, warehouseKeys);
        // 所有库存写入先按仓库主键升序加锁，避免与销售锁来源入库单形成反序互等。
        // 多单核量会持有前一单的来源与批次，在第一把单据锁之前锁齐整批成品仓库。
        lockWriteWarehouses(k, warehouseKeys, before.size());
        // SQL 按主键升序返回，先拿完仓库锁再取单头锁。
        var locked = new ArrayList<StockDocument>();
        for (var doc : before) {
            require(documents.lock(doc.id) != null);
            // 锁定查询刷新 MyBatis 缓存，等待期间仓库或版本已变化则整批退出。
            var current = read(k, doc.id, false);
            check(Objects.equals(doc.version, current.version) && Objects.equals(doc.warehouseId, current.warehouseId)
                    && Objects.equals(doc.targetWarehouseId, current.targetWarehouseId), "单据已变化，请刷新重试");
            locked.add(current);
        }
        return locked;
    }

    /** Excel 事务内收集所有单据的仓库 -> 一次性升序锁定，逐单保存仍复核范围。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockImportWarehouses(StockKind k, List<StockUpdateDTO> inputs) {
        require(k, "import");
        require(k, "add");
        // 整批锁定可避免两个工作簿以相反顺序依次建单。
        var keys = new ArrayList<Long>();
        for (var input : inputs) requestedWarehouses(k, input, true, keys);
        if (!inputs.isEmpty()) lockWriteWarehouses(k, keys, inputs.size());
    }

    /** 执行流程：识别多单成品写入 -> 批量按仓串行，单笔保留原有共享锁与独立批次并发。 */
    private void lockWriteWarehouses(StockKind k, List<Long> keys, int count) {
        // 多张销售或退货单可能反向引用同两张上游，必须在逐单核量之前建立统一顺序。
        if (k.finishedOnly() && count > 1) references.lockDistributionWarehouses(keys);
        else references.lockWarehouses(k, keys);
    }

    /** 自动创建的调拨只接受状态流转。主表、工作簿和动态字段入口都以锁后的真实来源判定。 */
    private void checkManualEdit(StockDocument doc) {
        check(doc.mpsSampleId == null, "请从制单样衣账办理反审核");
        if (otherout.name().equals(doc.kind)) requireIndependentEdit(doc.id);
        if (count.name().equals(doc.kind)) {
            check(reservations.getObject().inspectionCountIds(List.of(doc.id)).isEmpty(), "复检盘点单不能改写，请先作废再复检");
        }
        // 理化报告按原始条码和实盘量生成草稿，不能脱离原单改写或删除。
        if (count.name().equals(doc.kind)) {
            check(documents.physicalCounts(List.of(doc.id)).isEmpty(), "请先从理化单解除预缩盘点");
        }
        // 原批次及数量来自锁定快照，禁止通过表单、动态列或工作簿改写合并草稿。
        if (StockKind.adjust.name().equals(doc.kind)) finishedLots.getObject().requireManual(doc.id);
        check(doc.noticeAllotId == null, "智能调拨单不能改写，请作废后重新调拨");
        check(doc.reservationHoldId == null, "预留调拨单不能改写，请作废后重新转拨");
        check(doc.allocationOriginId == null, "配货调拨不能改写，请作废后恢复原配货");
    }

    /** 动态批改先校验编辑权限 -> 按仓、单、批次顺序锁定整批 -> 复核草稿及来源权限。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockExtensionUpdates(StockKind k, Collection<Long> keys) {
        require(k, "update");
        require(authorized(k, "status"));
        for (var doc : lockDocuments(k, keys, null)) {
            check(DRAFT.equals(doc.status), "只有草稿可以修改动态字段");
            checkManualEdit(doc);
            // 扩展值写入不触发真实过账，但不可跳过原单仓库与批次授权。
            var existing = children(doc.id);
            verifyStored(k, doc, existing);
            verify(k, doc, existing, "save");
        }
    }

    /** 动态批量保存成功后复核已更新的版本 -> 与普通草稿编辑共用脱敏审计。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordExtensionChange(StockKind k, Long id, Integer version) {
        require(k, "update");
        // 只在调用方已取得原单锁并更新完成后登记。
        var current = read(k, id, false);
        check(DRAFT.equals(current.status) && Objects.equals(current.version, version), "单据已变化，请刷新重试");
        checkManualEdit(current);
        audit.record(current, "update", DRAFT);
    }

    /** 按已授权单头取行 -> 按保存时的顺序返回。 */
    private List<StockLine> children(long id) {
        return lines.selectList(Wrappers.lambdaQuery(StockLine.class)
                .eq(StockLine::getDocumentId, id).orderByAsc(StockLine::getSequence));
    }

    /** 有权的其他出库列表按批核实上游关系，仅返回命中的本单主键。 */
    private Set<Long> independentTargets(Collection<Long> ids) {
        if (ids.isEmpty()) return Set.of();
        return noticeAllocations.selectList(Wrappers.lambdaQuery(NoticeAllocation.class)
                        .select(NoticeAllocation::getTargetId).eq(NoticeAllocation::getTargetKind, otherout.name())
                        .in(NoticeAllocation::getTargetId, ids)).stream()
                .map(NoticeAllocation::getTargetId).collect(Collectors.toSet());
    }

    /** 通知转出的其他出库按原单审核、过账、冲销、作废，禁止换批或删除追溯。 */
    private void requireIndependentEdit(Long id) {
        check(independentTargets(List.of(id)).isEmpty(), "通知转出的其他出库单不能改写或删除，请按原单作废");
    }

    /**
     * 独立通知按其他出库的选批规则核验整仓或指定批次，不借用生产领料或入库权限。
     * @param warehouseId 本次真实发料仓
     * @param selected 已选批次主键，空引用表示按整仓查可用物料
     * @return 已按原入口、物料、仓库和库存字段裁剪的批次，不含价格
     */
    public List<Map<String, Object>> noticeLots(Long warehouseId, Set<Long> selected) {
        require(otherout, "query");
        RequestUtil.requireOpenRoute("GET /openapi/stock/otherout/options/{field}");
        require(warehouseId != null && List.of("warehouseId", "lotId", "quantity", "available", "materialId",
                "spec", "color", "unit").stream().allMatch(field -> authorized(otherout, field)));
        if (selected != null && selected.isEmpty()) return List.of();
        return references.inboundOptions(otherout, warehouseId, selected).stream()
                .filter(row -> row.get("materialId") != null && row.get("available") != null).toList();
    }

    /** 核对字段和父级选项 -> 到来源模块查授权范围内的候选。 */
    public List<Map<String, Object>> options(StockKind k, String field, String keyword, Long parent, Long warehouseId) {
        // 导入只创建新草稿，不排除任何已存单据。
        return options(k, field, new Lookup(keyword, parent, warehouseId, null, null, null));
    }

    /** 执行流程：核对入口和目标字段 -> 来源转单另查授权草稿 -> 只排除本人可操作的当前单据。 */
    public List<Map<String, Object>> options(StockKind k, String field, Lookup lookup) {
        // 目标入口的查询权不能由外部来源查询权替代。
        require(k, "query");
        // 原有选项仍使用父记录、关键词和仓库三项条件。
        var parent = lookup.parent();
        var keyword = lookup.keyword();
        var warehouseId = lookup.warehouseId();
        // 仅来源行支持排除本单。
        require(lookup.documentId() == null || "sourceLineId".equals(field));
        // 禁止传错字段后退化为不受条件限制的普通选项。
        require(lookup.sourceDocumentIds() == null || "sourceLineId".equals(field));
        require(lookup.barcode() == null || "lotId".equals(field));
        require(lookup.materialCode() == null || k == transfer && "lotId".equals(field)
                && lookup.barcode() == null && parent == null && keyword == null);
        require(lookup.skuId() == null || "salesLineId".equals(field));
        if (lookup.transferSide() != null) {
            // 原单定位只供管理端手工调拨选批，不能混合扫码、销售来源或普通关键词检索。
            require(StockReferences.adminReferences() && k == transfer && "lotId".equals(field)
                    && parent == null && lookup.barcode() == null && lookup.materialCode() == null
                    && warehouseId != null && warehouseId > 0 && keyword != null && !keyword.isBlank()
                    && keyword.length() <= 100 && Set.of("OUT", "IN").contains(lookup.transferSide()));
            return transferLots(keyword.strip(), warehouseId, "IN".equals(lookup.transferSide()));
        }
        if ("warehouseFilter".equals(field)) {
            require(authorized(k, "warehouseId"));
            return references.options(k, field, keyword, null, null);
        }
        require((k.headers.contains(field) || k.columns.contains(field)) && authorized(k, field));
        if ("dispatchId".equals(field)) {
            require(k, "transfer");
            RequestUtil.requireOpenRoute("GET /openapi/dispatch/jobs/options");
            // 只取已签收且可见的交接单号，保存时重新锁定并核对制单。
            return dispatchJobs.getObject().options(keyword, false).stream()
                    .map(item -> Map.<String, Object>of("value", item.getValue().toString(), "label", item.getLabel())).toList();
        }
        switch (field) {
            case "salesLineId" -> {
                return references.salesOptions(k, parent, lookup.skuId(), keyword);
            }
            case "sourceLineId" -> {
                // 只有原操作范围内且可编辑的草稿能要求排除已有占用。
                require(k, "transfer");
                if (lookup.sourceDocumentIds() != null) {
                    // 列表批转只建立新单，必须先拥有整套目标必填项及来源列的新增填写权限。
                    require(k, "add");
                    require(fields.canEdit(k.resource + "Create", "lines") && fields.canEdit(k.resource + "Create", field)
                            && k.required.stream().allMatch(key -> authorized(k, key) && fields.canEdit(k.resource + "Create", key)));
                }
                if (lookup.documentId() != null) {
                    require(k, "update");
                    // 明细和原仓库均须可用，不能用已作废、他部门或单纯参与查看的单据扩大余量。
                    var draft = read(k, lookup.documentId(), false);
                    require(DRAFT.equals(draft.status) && authorized(k, "status") && authorized(k, "quantity"));
                    warehouses(draft);
                    verifyStored(k, draft, children(draft.id));
                }
                // 来源与配货、销售明细一一对应，原批次同时带出。
                return references.sourceOptions(k, lookup);
            }
            case "progressId" -> {
                // 查看报工可入库余量即为从报工转单，必须单独授权。
                require(k, "transfer");
                if (parent != null) {
                    // 仅同一张可编辑草稿可回加现有占用，不能通过其他草稿主键探测其数量。
                    require(k, "update");
                    // 不使用人员关联扩大操作范围，仅读取同一类型且有编辑范围的本单。
                    var draft = read(k, parent, false);
                    require(DRAFT.equals(draft.status) && authorized(k, "status") && authorized(k, "quantity"));
                    // 撤销原仓或原报工权限后不得通过排除本单推算隐含数量。
                    warehouses(draft);
                    verifyStored(k, draft, children(draft.id));
                }
            }
            case "lotId", "binId" -> {
                require(authorized(k, "warehouseId"));
                if (lookup.materialCode() != null && k == transfer) {
                    require(k, "scan");
                    require(authorized(k, "scanCode") && warehouseId != null && !lookup.materialCode().isBlank());
                    // 框标识只决定取数路径，框内逐批仍须走调拨自身的选批权限。
                    return transferCodes(warehouseId, lookup.materialCode().strip());
                }
                if (lookup.barcode() != null && k == count) require(k, "scan");
                if (lookup.barcode() != null) return references.barcodeLots(k, lookup);
            }
            case "targetBinId" -> require(authorized(k, "targetWarehouseId"));
            case "color", "size" -> require(authorized(k, "styleId"));
            case "spec" -> require(authorized(k, "materialId"));
            default -> { }
        }
        return references.options(k, field, keyword, parent, warehouseId);
    }

    /**
     * 管理端按原单号查当前仓的库存批次。核对可编辑权限和原单范围，再按真实调拨行定位当前批次。
     * @param number 完整调拨单号，不做模糊查询
     * @param warehouseId 新单选定的调出仓
     * @param inbound 取原调入新批，否则取原调出批
     * @return 当前有权操作的批次，原单无权或已撤销时不透露原单信息
     */
    private List<Map<String, Object>> transferLots(String number, Long warehouseId, boolean inbound) {
        require(List.of("number", "status", "warehouseId", "targetWarehouseId", "lines", "lotId", "quantity", "available")
                .stream().allMatch(key -> authorized(transfer, key)));
        // 页面只在有选批写权时显示入口，直接调用同样不能用只读权查询原单与批次的关系。
        require(List.of("add", "update").stream().anyMatch(action -> granted(transfer.permission + action)
                && List.of("lines", "lotId").stream().allMatch(key -> fields.canEdit(
                        transfer.resource + ("add".equals(action) ? "Create" : ""), key))));
        warehouse(warehouseId);
        var q = criteria(transfer).select(StockDocument::getId, StockDocument::getNumber, StockDocument::getVersion,
                        StockDocument::getWarehouseId, StockDocument::getTargetWarehouseId)
                .eq(StockDocument::getNumber, number).eq(StockDocument::getStatus, POSTED)
                .isNull(StockDocument::getReservationHoldId)
                .eq(inbound, StockDocument::getTargetWarehouseId, warehouseId)
                .eq(!inbound, StockDocument::getWarehouseId, warehouseId);
        // criteria 取双仓交集并整单核对面辅料类别，操作范围排除仅因人员关联而可读的原单。
        var heads = documents.selectList(scoped(transfer, q, false));
        if (heads.size() != 1) return List.of();
        var head = heads.getFirst();
        if (!number.equals(head.number) || head.version == null || !references.canSeeWarehouse(head.warehouseId)
                || !references.canSeeWarehouse(head.targetWarehouseId)
                || !warehouseId.equals(inbound ? head.targetWarehouseId : head.warehouseId)) return List.of();
        var rows = children(head.id);
        if (rows.isEmpty() || rows.size() > 500) return List.of();
        references.preload(transfer, List.of(head), rows);
        if (rows.stream().anyMatch(row -> !sourceVisible(transfer, row))) return List.of();
        // 原行仅作筛选依据，不继承既有调拨的数量、变色、跟单释放、扫码及自动联动字段。
        return references.transferOptions(head, rows, inbound);
    }

    /**
     * 精确查卷号或期初条码 -> 复核入账来源与启用状态 -> 投影到目标单据授权批次。
     * @param kind 调拨或盘点入口
     * @param warehouseId 已选来源仓
     * @param barcode 保留前导零的条码
     * @return 无匹配、来源已停用或不可见时返回空集
     */
    public List<Map<String, Object>> inboundBarcodeLots(StockKind kind, Long warehouseId, String barcode) {
        // 不以扫码权代替目标单据、来源字段或仓库查询权。
        require((kind == transfer || kind == count) && warehouseId != null && barcode != null && !barcode.isBlank());
        require(kind, "query");
        require(authorized(kind, "warehouseId") && authorized(kind, "lotId"));
        // 单码沿用原来的空候选语义，批量入口则要求全部匹配。
        var option = inboundByCode(kind, warehouseId, List.of(barcode)).get(barcode);
        return option == null ? List.of() : List.of(option);
    }

    /**
     * 批量定位条码登记行 -> 逐类核对原单范围、仓库与启用状态 -> 一次读取目标单有权批次。
     * @param kind 调拨或盘点
     * @param warehouseId 已核实的来源仓
     * @param codes 去重后的原始条码
     * @return 仅含当前授权且已过账的批次，无法访问与不存在均不返回
     */
    private Map<String, Map<String, Object>> inboundByCode(StockKind kind, Long warehouseId, List<String> codes) {
        // 仅据条码唯一键定位，不回传原单号、价格或备注。
        var matches = lines.selectList(Wrappers.lambdaQuery(StockLine.class)
                .select(StockLine::getId, StockLine::getDocumentId, StockLine::getBarcode).in(StockLine::getBarcode, codes));
        if (matches.isEmpty()) return Map.of();
        // 同单多码共用一次来源授权核验，禁用或错误仓库的单据不能进入后续取批。
        var owners = matches.stream().map(StockLine::getDocumentId).collect(Collectors.toSet());
        var permitted = new HashSet<Long>();
        for (var source : List.of(roll, otherin, frame)) {
            // 仍按卷匹、期初、辅料登记各自的查询权与字段权检查。
            if (!granted(source.permission + "query") || !authorized(source, "barcode") || !authorized(source, "status")
                    || (source != frame && !authorized(source, "barcodeState")) || !authorized(source, "warehouseId")) continue;
            // 只接受本仓、本人范围内或获准部门、已过账且启用的实际来源。
            var query = criteria(source).select(StockDocument::getId).eq(StockDocument::getWarehouseId, warehouseId)
                    .in(StockDocument::getId, owners).eq(StockDocument::getBarcodeState, true)
                    .eq(StockDocument::getStatus, POSTED);
            // 仅采用写入范围，人员关联可读不会扩大取批权限。
            documents.selectList(scoped(source, query, false)).forEach(doc -> permitted.add(doc.id));
            if (permitted.size() == owners.size()) break;
        }
        // 登记行主键对应已入账批次，不能按标签或返回顺序拼回条码。
        var codeByLot = matches.stream().filter(row -> permitted.contains(row.documentId))
                .collect(Collectors.toMap(StockLine::getId, StockLine::getBarcode));
        if (codeByLot.isEmpty()) return Map.of();
        // 经过商品类别、批次及来源字段裁剪后再建立原码索引。
        return references.inboundOptions(kind, warehouseId, codeByLot.keySet()).stream()
                .collect(Collectors.toMap(row -> codeByLot.get(Long.valueOf(row.get("value").toString())), row -> row));
    }

    /**
     * 校验目标单和仓库 -> 分别处理整框及普通入库码 -> 拒绝超量、重复或部分失权的清单。
     * @param kind 控制器固定的盘点、调拨或其他出库
     * @param input 本次扫描的仓库及条码
     * @param byFrame 为真时仅按物理框查找，禁止回落到原始条码
     * @return 每个输入码对应一组已授权的批次，按输入顺序排列，失败时不返回局部结果
     */
    @Transactional(readOnly = true)
    public List<List<StockVO>> previewScans(StockKind kind, ScanBatch input, boolean byFrame) {
        // 限定扫描入口并核验原仓和作业权限，不接受外部指定任意单据类型。
        require(kind == count || kind == transfer || kind == otherout && byFrame);
        requirePageQuery(kind);
        var warehouseId = input.warehouseId();
        if (kind == count) {
            // 盘点专用扫码权与按框权相互独立，继续检查建单或改量条件。
            require(count, byFrame ? "scanFrame" : "scan");
            countAccess(warehouseId);
        } else {
            // 出库与调拨须具备本仓操作权，调拨还要允许查看来源码。
            warehouse(warehouseId);
            require(authorized(kind, "warehouseId") && authorized(kind, "lotId") && authorized(kind, "materialId"));
            if (kind == transfer) {
                require(transfer, "scan");
                require(authorized(transfer, "scanCode") && authorized(transfer, "available"));
            }
        }
        // 扫码器可能附加空格，保留大小写和前导零。
        var codes = input.codes().stream().map(String::strip).toList();
        check(new HashSet<>(codes).size() == codes.size(), "清单中有重复条码，请核对后重新带入");
        if (!byFrame) {
            // 调拨单以“框#”标记框来源，普通码不能冒充整框。
            check(kind != transfer || codes.stream().noneMatch(code -> code.startsWith("框#")), "请在按框模式填写原始框码");
            var available = inboundByCode(kind, warehouseId, codes);
            // 无权限与不存在采用同样提示，不透露来源细节。
            var groups = new ArrayList<List<StockVO>>();
            for (var code : codes) {
                var option = available.get(code);
                check(option != null, "第 " + (groups.size() + 1) + " 个条码不可用，请核对仓库、条码及权限");
                groups.add(List.of(new StockVO(option)));
            }
            return groups;
        }
        // 每框需要各自重查原单和可用批次，防止部分预占或失权后只带入可见行。
        check(codes.size() <= MAX_SCAN_FRAMES, "每次最多扫描 50 个框，请分批带入");
        var frames = new ArrayList<List<StockVO>>();
        // 原批次不能在两组中重复带入，即使同一批在两次读取之间换框。
        var seen = new HashSet<Object>();
        for (var code : codes) {
            // 其他出库仅带入有实存的完整可用批次，盘点还需保留零余额批次。
            var group = kind == otherout ? frameOutbound(warehouseId, code)
                    : frameLots(kind, warehouseId, code).stream().map(StockVO::new).toList();
            check(!group.isEmpty() && group.stream().allMatch(row -> seen.add(row.fields().get("value"))),
                    "整框清单为空或存在重复批次，请重新核对");
            check(seen.size() <= MAX_SCAN_ROWS, "每单最多 500 行，请分单处理");
            frames.add(group);
        }
        return frames;
    }

    /**
     * 框码定位 -> 校验原单及仓库 -> 按框内行键批量读取目标单可见的全部辅料批次。
     * @param kind 通知配库使用原框权限，或调拨、盘点、其他出库
     * @param warehouseId 操作仓
     * @param frameCode 当前占用中的物理框码
     * @return 目标单授权后的批次，任一失权均拒绝整框
     */
    public List<Map<String, Object>> frameLots(StockKind kind, Long warehouseId, String frameCode) {
        require(kind == frame || kind == transfer || kind == count || kind == otherout);
        require(kind, "query");
        require(authorized(kind, "warehouseId") && authorized(kind, "lotId") && authorized(kind, "materialId"));
        requireFrameRead();
        check(warehouseId != null && frameCode != null && !frameCode.isBlank() && frameCode.length() <= 100, "请选择仓库并扫描框码");
        // 不按模糊匹配的批号组框。同码释放再占用后只会定位新单。
        var code = frameCode.strip();
        // 操作范围不包含仅因人员关联可读的单据。
        var owner = documents.frameOwner(code);
        require(owner != null);
        // 通知配库、调拨等持写事务时锁定框单，防止用已经释放或易主的旧框选批。
        var doc = TransactionSynchronizationManager.isActualTransactionActive()
                && !TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                ? lockDocuments(frame, List.of(owner), null).getFirst() : read(frame, owner, false);
        require(POSTED.equals(doc.status) && code.equals(doc.frameCode) && warehouseId.equals(doc.warehouseId));
        // 单头范围通过后再取明细，失去任一来源授权时阻止整框转出。
        var rows = children(doc.id);
        verifyStored(frame, doc, rows);
        // 来源批次与过账后衍生批次不同，当前实存必须按登记行主键取数。
        var options = references.frameOptions(kind, warehouseId, rows.stream().map(StockLine::getId).collect(Collectors.toSet()));
        require(doc.id.equals(documents.frameOwner(code)));
        return options;
    }

    /** 检查查询和父子字段 -> 核验来源批次与唯一码，防止借其他库存单读取框号。 */
    private void requireFrameRead() {
        requirePageQuery(frame);
        require(List.of("frameCode", "status", "warehouseId", "lines", "lotId", "barcode", "materialId")
                .stream().allMatch(key -> authorized(frame, key)));
    }

    /** 已过账单调整实际装框关系 -> 核对同仓同库位及下游占用 -> 同事务推进版本和审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String bindFrame(Transition input, String code) {
        requireFrameRead();
        // 入口依据传入的专用动作决定清框或装框，禁止提交其他库存字段。
        var action = code == null ? "unpack" : "pack";
        require(frame, action);
        require(fields.canEdit(frame.resource, "frameCode"));
        // 先按操作范围锁单，再读当前框码和已记账明细。
        var doc = lockDocuments(frame, List.of(input.id()), null).getFirst();
        check(POSTED.equals(doc.status) && input.version().equals(doc.version), "只允许操作最新已过账单，请刷新");
        check((code == null) != (doc.frameCode == null), "已绑定的框请先清框，空框不能再次清框");
        warehouses(doc);
        // 保存前值供页面规则与排他占用变更核对，禁止同次直接替换框码。
        var before = new StockDocument();
        BeanUtils.copyProperties(doc, before);
        // 绑定只认当前单的业务行及库存，不能以原采购批次替代已拆出的新批次。
        var rows = children(doc.id);
        verifyStored(frame, doc, rows);
        references.verify(frame, doc, rows, code == null ? "unapprove" : "save");
        engine.verifyFrameLots(doc, rows, code != null);
        doc.frameCode = code == null ? null : code.strip();
        design.validateRequired(frame.resource, doc, before);
        changeFrame(doc, before.frameCode, rows);
        persist(frame, doc, POSTED);
        audit.record(doc, action, POSTED);
        log.info("辅料框 - {}, id: {}", action, doc.id);
        return doc.id.toString();
    }

    /** 同一框只能有一个库位 -> 旧框先释放 -> 新框排他绑定，任一步失败均由父单事务回滚。 */
    private void changeFrame(StockDocument doc, String before, List<StockLine> rows) {
        if (doc.frameCode != null) {
            check(rows.stream().map(StockLine::getBinId).distinct().count() == 1, "同一框的辅料须位于同一库位");
        }
        if (Objects.equals(before, doc.frameCode)) return;
        requireFrameRead();
        if (before != null) {
            require(frame, "unpack");
            releaseFrame(doc.id, before);
        }
        if (doc.frameCode != null) {
            require(frame, "pack");
            check(documents.frameOwner(doc.frameCode) == null, "框码已占用，请先清框");
            check(documents.bindFrame(doc.id, doc.frameCode, RequestUtil.getRequestUserId()) == 1, "装框失败，请刷新");
        }
    }

    /** 核对占用所属单和原码 -> 同时命中才释放，旧版本不能误清新框。 */
    private void releaseFrame(Long id, String code) {
        check(documents.releaseFrame(id, code) == 1, "框码占用已变化，请刷新");
    }

    /** 根据已过账框码取当前实存 -> 排除空批次 -> 拒绝部分预占造成的整框缺量。 */
    public List<StockVO> frameOutbound(Long warehouseId, String code) {
        require(authorized(otherout, "quantity") && authorized(otherout, "balance") && authorized(otherout, "available"));
        // 无可见数量时禁止按框计算发料量。
        var result = new ArrayList<StockVO>();
        for (var row : frameLots(otherout, warehouseId, code)) {
            require(row.get("balance") != null && row.get("available") != null);
            // 采用台账现存量，已领用部分不会按原始装框量二次出库。
            var balance = new BigDecimal(row.get("balance").toString());
            if (balance.signum() == 0) continue;
            check(balance.signum() > 0 && balance.compareTo(new BigDecimal(row.get("available").toString())) == 0,
                    "框内批次已被预占，不能整框出库");
            result.add(new StockVO(row));
        }
        check(!result.isEmpty(), "框内无剩余库存");
        return result;
    }

    /** 区分框码与卷号 -> 用当前身份重读真实来源。 */
    private List<Map<String, Object>> transferCodes(Long warehouse, String code) {
        // 框内取批复用装框登记，原条码不做数字转换。
        return code.startsWith("框#") ? frameLots(transfer, warehouse, code.substring(2))
                : inboundBarcodeLots(transfer, warehouse, code);
    }

    /**
     * 原始批次键批量反查登记行 -> 按来源分类核对建档范围及字段 -> 写入时对原单升序加锁。
     * @param rows 真实调拨行
     * @param lock 写入及流转才锁来源，避免过账时与停用、清框交错
     * @return 来源仍有权显示的调拨批次，历史展示不以当前启停改变原扫码记录
     */
    private Set<Long> visibleScanLots(List<StockLine> rows, boolean lock) {
        // 调拨的来源批次主键就是原登记行主键，不能通过新批号或框号猜测。
        var lotIds = rows.stream().filter(row -> row.scanCode != null).map(StockLine::getLotId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (lotIds.isEmpty() || !authorized(transfer, "scanCode")) return Set.of();
        // 按原行定位原单，后续按单据类型分别复核范围。
        var receipts = lines.selectList(Wrappers.lambdaQuery(StockLine.class).select(StockLine::getId, StockLine::getDocumentId)
                .in(StockLine::getId, lotIds)).stream().collect(Collectors.toMap(StockLine::getId, StockLine::getDocumentId));
        if (receipts.isEmpty()) return Set.of();
        // 不预设任一来源都有权限。查不到的来源不会出现在明细、导出和通知中。
        var heads = new HashMap<Long, StockKind>();
        for (var source : List.of(roll, otherin, frame)) {
            if (!granted(source.permission + "query") || !authorized(source, "barcode") || !authorized(source, "status")
                    || !authorized(source, "warehouseId") || source != frame && !authorized(source, "barcodeState")) continue;
            // 来源与目标仓库各自复核，不能仅因参与单据就取得原条码。
            var query = criteria(source).select(StockDocument::getId).in(StockDocument::getId, receipts.values());
            documents.selectList(scoped(source, query, false)).forEach(doc -> heads.put(doc.id, source));
        }
        if (lock) {
            // 当前事务在锁内继续按有效条码或框码重查实际可用批次。
            for (var id : heads.keySet().stream().sorted().toList()) require(documents.lock(id) != null);
        }
        // 物理框码独立于辅料唯一码授权。
        return rows.stream().filter(row -> row.scanCode != null && heads.containsKey(receipts.get(row.lotId)))
                .filter(row -> !row.scanCode.startsWith("框#") || heads.get(receipts.get(row.lotId)) == frame && authorized(frame, "frameCode"))
                .map(StockLine::getLotId).collect(Collectors.toSet());
    }

    /** 按入口白名单读取 -> 裁剪来源和标签 -> 转换时间、长整型和十进制。 */
    private Map<String, Object> visible(StockKind k, Object value, List<String> keys, boolean strict,
                                        Map<Long, Optional<String>> dispatchLabels) {
        // 有序输出，未通过授权的属性不生成键。
        var out = new LinkedHashMap<String, Object>();
        // 仅读取后端白名单，客户端不可指定属性路径。
        var bean = new BeanWrapperImpl(value);
        out.put("id", bean.getPropertyValue("id").toString());
        for (var key : keys) {
            if (!authorized(k, key)) continue;
            if (value instanceof StockLine row && !references.canSeeDimension(k, row, key)) continue;
            // 空字段不作关联查询。
            var v = bean.getPropertyValue(key);
            if (v == null) continue;
            if (key.endsWith("Id")) {
                // 关联失权时标识和标签一起裁剪，严格外发时拒绝整批。
                var name = "dispatchId".equals(key) ? dispatchLabel((Long) v, dispatchLabels)
                        : references.label(k, key, (Long)v);
                if (strict) require(name != null);
                if (name == null) continue;
                out.put(key.substring(0, key.length()-2) + "Name", name);
            }
            if (v instanceof LocalDateTime time) {
                out.put(key, time.format(AUDIT_TIME));
            } else out.put(key, v instanceof BigDecimal n ? n.stripTrailingZeros().toPlainString() : v.toString());
        }
        return out;
    }

    /** 收集有权的创建和更新人员 -> 按主键批量读取姓名，不返回人员主键。 */
    private Map<Long, String> names(StockKind k, List<StockDocument> docs) {
        // 按授权收集并去重，未授权姓名不查库。
        var ids = new HashSet<Long>();
        for (var doc : docs) {
            if (authorized(k, "createByName")) ids.add(doc.getCreateBy());
            if (authorized(k, "updateByName")) ids.add(doc.getUpdateBy());
        }
        ids.removeIf(id -> id == null || id <= 0);
        if (ids.isEmpty()) return Map.of();
        // 只在本次投影内部按人员主键匹配姓名。
        var result = new HashMap<Long, String>();
        users.selectList(Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId, UserEntity::getRealName)
                .in(UserEntity::getId, ids)).forEach(user -> result.put(user.getId(), user.getRealName()));
        return result;
    }

    /** 批量预取行和来源 -> 按单头及明细逐层裁剪 -> 附上授权的动态字段。 */
    private List<StockVO> project(StockKind k, List<StockDocument> docs, boolean detail, boolean strict) {
        return project(k, docs, detail, strict, Set.of());
    }

    /** 预取来源 -> 按映射路径复核每个业务行 -> 仅构造可对外使用的快照。 */
    private List<StockVO> project(StockKind k, List<StockDocument> docs, boolean detail, boolean strict,
                                  Set<String> paths) {
        if (docs.isEmpty()) return List.of();
        // 普通分页不返回明细，详情和导出仅在有明细组查看权时返回。
        boolean showLines = detail && authorized(k, "lines");
        boolean checkBarcode = (k == roll || k == otherin) && authorized(k, "barcodeState");
        // 即使不展示明细，也要检查合计的每一条来源。
        boolean totals = authorized(k, "totalQuantity") || authorized(k, "totalAmount");
        // 一次加载所有已授权单头的行，按保存顺序分组。
        var lineQuery = Wrappers.lambdaQuery(StockLine.class)
                .in(StockLine::getDocumentId, docs.stream().map(StockDocument::getId).toList())
                .orderByAsc(StockLine::getDocumentId, StockLine::getSequence);
        // 列表只读取验证合计所需的来源键，避免通过减法推算无权批次的数量或价格。
        if (!showLines && checkBarcode) lineQuery.select(StockLine::getDocumentId, StockLine::getLotId, StockLine::getProgressId, StockLine::getDispatchId, StockLine::getMpsLineId, StockLine::getSourceLineId,
                StockLine::getMaterialId, StockLine::getStyleId, StockLine::getSalesLineId, StockLine::getSkuId, StockLine::getUnit, StockLine::getBarcode);
        else if (!showLines) lineQuery.select(StockLine::getDocumentId, StockLine::getLotId, StockLine::getProgressId, StockLine::getDispatchId, StockLine::getMpsLineId, StockLine::getSourceLineId,
                StockLine::getMaterialId, StockLine::getStyleId, StockLine::getSalesLineId, StockLine::getSkuId, StockLine::getUnit);
        // 不展示行和合计时避免读取额外来源信息。
        List<StockLine> rows = showLines || totals || checkBarcode ? lines.selectList(lineQuery) : List.of();
        // 按当前来源权限恢复历史扫码记录，列表不查询扫码原值。
        var scanLots = k == transfer && showLines ? visibleScanLots(rows, false) : Set.<Long>of();
        // 分组键只来自数据库，防止把相邻单据的动态列混入当前单据。
        var grouped = rows.stream().collect(Collectors.groupingBy(StockLine::getDocumentId));
        if (strict) requireSalesSources(rows);
        references.preload(k, docs, rows);
        if (showLines && k == StockKind.safety && authorized(k, "materialBarcode")) {
            // 从已核准的安全库存行批量反查，不以卷匹条码代替物料规格条码。
            var allowedRows = rows.stream().filter(row -> references.canSeeDimension(k, row, "materialBarcode"))
                    .collect(Collectors.toMap(StockLine::getId, row -> row));
            if (!allowedRows.isEmpty()) {
                for (var match : lines.safetyBarcodes(allowedRows.keySet())) {
                    allowedRows.get(match.id).materialBarcode = match.materialBarcode;
                }
            }
        }
        // 只查有查看权限的审计姓名。
        var names = names(k, docs);
        // 在单据自己的单头字段集合上补充通用只读列。
        var headers = new ArrayList<>(k.headers);
        headers.addAll(READ_ONLY);
        if (k == selfin) headers.add("financeApproved");
        if (k == roll || k == otherin) headers.add("barcodeState");
        // 明细字段与其他单据隔离，后续只加该业务的派生字段。
        var columns = new ArrayList<>(k.columns);
        if (k.priced()) headers.add("totalAmount");
        // 展示角色可见的独立操作结果。
        if (k == sale) headers.addAll(SALE_RESULTS);
        for (var key : k.derived) {
            // 实时可用量只在批次选择时呈现，历史单据不混入当前余额。
            if (!"balance".equals(key) && !"available".equals(key)) columns.add(key);
        }
        design.fill(k.resource, docs);
        // 仅普通自制入库投影复用交接核验。外发、写入及下一次投影始终独立核权。
        Map<Long, Optional<String>> dispatchLabels = k == selfin && !strict ? new HashMap<>() : null;
        // 维持分页顺序及一单一个投影。
        var result = new ArrayList<StockVO>();
        // 一次读取本页调整单的合并限制，只公开能否编辑，绝不附带批次主键。
        var lockedMerges = k == StockKind.adjust && !docs.isEmpty() && authorized(k, "status")
                ? finishedLots.getObject().lockedMerges(docs.stream().map(StockDocument::getId).toList()) : Set.<Long>of();
        // 只向已有状态查看权的操作者返回锁定布尔值，不泄露理化来源。
        var physicalCounts = k == count && !docs.isEmpty() && authorized(k, "status")
                ? Set.copyOf(documents.physicalCounts(docs.stream().map(StockDocument::getId).toList())) : Set.<Long>of();
        var noticeTargets = k == otherout && authorized(k, "status")
                ? independentTargets(docs.stream().map(StockDocument::getId).toList()) : Set.<Long>of();
        var inspectionCounts = k == count && !docs.isEmpty() && authorized(k, "status") && reservations != null
                ? reservations.getObject().inspectionCountIds(docs.stream().map(StockDocument::getId).toList()) : Set.<Long>of();
        boolean submitFirst = k == count && authorized(k, "status") && countAutomation != null
                && countAutomation.getObject().get(StockCountPolicies.SUBMIT);
        for (var doc : docs) {
            // 按当前身份裁剪单头和关联标签。
            var out = visible(k, doc, headers, strict, dispatchLabels);
            // 只为有凭图查看权的详情提供预览，列表、导出和推送不附临时地址。
            if (k == selfin && detail && !strict && doc.receiptImage != null) receipts.preview(out, doc.receiptImage);
            if (k == sale && doc.receiptOriginId != null && out.containsKey("status")) out.put("receiptLinked", true);
            out.put("version", doc.version);
            if (submitFirst && out.containsKey("status")) out.put("submitRequired", true);
            if (inspectionCounts.contains(doc.id)) out.put("manualEditLocked", true);
            if (lockedMerges.contains(doc.id)) out.put("manualEditLocked", true);
            if (physicalCounts.contains(doc.id) || noticeTargets.contains(doc.id)) out.put("manualEditLocked", true);
            if (doc.mpsSampleId != null && out.containsKey("status")) out.put("manualEditLocked", true);
            // 操作限制随状态权限返回，不暴露通知主键、来源单号或审批人。
            if (k == transfer && (doc.noticeAllotId != null || doc.reservationHoldId != null || doc.allocationOriginId != null)
                    && out.containsKey("status")) {
                out.put("manualEditLocked", true);
                // 仅告知当前账户不能删除，不返回关联种类、来源主键或名称。
                if (granted(transfer.permission + "delete") && (doc.reservationHoldId != null || doc.allocationOriginId != null)) {
                    out.put("manualDeleteLocked", true);
                }
            }
            out.put("extensions", doc.extensions == null ? Map.of() : doc.extensions);
            if (authorized(k, "createByName") && doc.getCreateBy() != null) out.put("createByName", names.get(doc.getCreateBy()));
            if (authorized(k, "updateByName") && doc.getUpdateBy() != null) out.put("updateByName", names.get(doc.getUpdateBy()));
            // 空单使用空集合，不构造占位行。
            var items = grouped.getOrDefault(doc.id, List.of());
            // 少一条来源权限就不能公开合计，严格模式拒绝操作。
            var allowed = items.stream().filter(row -> sourceVisible(k, row, dispatchLabels)).toList();
            // 无条码的普通入库和来源不完整的单据均不显示启停状态或操作。
            if (checkBarcode && (allowed.size() != items.size() || allowed.stream().noneMatch(row -> row.barcode != null))) {
                out.remove("barcodeState");
            }
            // 历史合计也按单位和来源权限复核，不显示“米 + 件”之类的混合数量。
            if (out.containsKey("totalQuantity") && (!authorized(k, "unit") || !singleUnit(items)
                    || allowed.stream().anyMatch(row -> !references.canSeeDimension(k, row, "unit")))) {
                out.remove("totalQuantity");
            }
            if (allowed.size() != items.size()) {
                if (strict) require(false);
                out.remove("totalQuantity");
                out.remove("totalAmount");
            }
            if (showLines) {
                design.fillRows(k.resource, doc.id, "lines", allowed, StockLine::getId);
                // 只包含本单实际可见的业务行。
                var data = new ArrayList<Map<String, Object>>();
                for (var row : allowed) {
                    // 明细映射逐行核验。任一来源撤权都必须拒绝整批外发，不能偷换成空值。
                    if (!paths.isEmpty()) verifyMappings(k, row, paths);
                    // 关联标识与标签必须成对出现。
                    var item = visible(k, row, columns, strict, dispatchLabels);
                    if (k == transfer && row.scanCode != null && !scanLots.contains(row.lotId)) {
                        // 对外通知明确绑定了该列时不可静默遗漏。
                        if (strict && paths.stream().anyMatch(path -> path.endsWith("scanCode"))) require(false);
                        item.remove("scanCode");
                    }
                    // 子款规格随报工固定。只有同屏可见制单与规格时才能提示，禁止作为输入属性提交。
                    if (k == selfin && item.containsKey("skuId") && item.containsKey("mpsLineId")
                            && references.pinnedSku(row.progressId)) item.put("skuPinned", true);
                    // 只为已授权的物料返回分类，前端据此区分面料、辅料的颜色和规格授权。
                    if (item.containsKey("materialId")) {
                        // 通过真实物料归属判定面料或辅料，不能信任表单声明。
                        var type = references.materialType(k, row.materialId);
                        if (type != null) item.put("materialType", type);
                    }
                    if (row.styleId != null && !item.containsKey("styleId") ||
                            row.materialId != null && !item.containsKey("materialId")) {
                        item.keySet().removeAll(List.of("po", "color", "size", "spec", "unit", "materialBarcode"));
                    }
                    item.put("rowExtensions", row.rowExtensions == null ? Map.of() : row.rowExtensions);
                    data.add(item);
                }
                out.put("lines", data);
            }
            result.add(new StockVO(out));
        }
        return result;
    }

    /** 根据单据类型选择批次或商品 -> 按已预载的来源范围判定行可见性。 */
    private boolean sourceVisible(StockKind k, StockLine row) {
        return sourceVisible(k, row, null);
    }

    /** 已核验的交接标签仅在本次投影内有效。空结果也要复用，避免同源明细重复查询。 */
    private String dispatchLabel(Long id, Map<Long, Optional<String>> labels) {
        if (labels == null) return dispatchJobs.getObject().receiptLabel(id);
        return labels.computeIfAbsent(id, key -> Optional.ofNullable(dispatchJobs.getObject().receiptLabel(key))).orElse(null);
    }

    /** 先核每行字段及来源，再复用本次投影的交接单号。 */
    private boolean sourceVisible(StockKind k, StockLine row, Map<Long, Optional<String>> dispatchLabels) {
        // 自制成品须同时拥有报工、排产、生产单及款号的来源权限。
        if (row.salesLineId != null && references.label(k, "salesLineId", row.salesLineId) == null) return false;
        if (row.skuId != null && references.label(k, "skuId", row.skuId) == null) return false;
        if (k == selfin && references.label(k, "progressId", row.progressId) == null) return false;
        if (k == selfin && row.dispatchId != null && (!authorized(k, "dispatchId")
                || dispatchLabel(row.dispatchId, dispatchLabels) == null)) return false;
        // 已关联制单的配码行按当前制单及上游范围重验，历史空值沿用原规则。
        if (row.mpsLineId != null && (!references.canSeeDimension(k, row, "mpsLineId")
                || references.label(k, "mpsLineId", row.mpsLineId) == null)) return false;
        // 退货及配货承接按原单范围逐行复查。工厂来源还需外协入库与加工单范围。
        if (row.sourceLineId != null && references.label(k, "sourceLineId", row.sourceLineId) == null) return false;
        if (k == factoryreject && references.label(k, "lotId", row.lotId) == null) return false;
        return k.lot() ? row.lotId != null && references.canSeeLot(k, row.lotId)
                : row.styleId != null ? references.label(k, "styleId", row.styleId) != null
                : row.materialId != null && references.label(k, "materialId", row.materialId) != null;
    }

    /** 严格外发、变更及解绑须按销售单实际操作范围复核整组来源。 */
    private void requireSalesSources(List<StockLine> rows) {
        var ids = rows.stream().map(StockLine::getSalesLineId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!ids.isEmpty()) require(sales.operationLabels(ids).keySet().containsAll(ids));
    }

    /** 预取历史行的全部来源 -> 任一失权则拒绝整单改写，禁止误删隐藏行。 */
    private void verifyStored(StockKind k, StockDocument doc, List<StockLine> rows) {
        requireSalesSources(rows);
        references.preload(k, List.of(doc), rows);
        require(rows.stream().allMatch(row -> sourceVisible(k, row)));
    }

    /** 检查动态筛选类型 -> 有行筛选才查询命中单据 -> 按来源授权复核，任一不可见则排除该单。 */
    public List<Long> filterDocuments(StockKind k, String raw) {
        requirePageQuery(k);
        if (raw == null || raw.isBlank()) return null;
        // 已授权的明细字段才会出现在动态设计返回的可查询字段中。
        var columns = design.schema(k.resource).fields().stream().filter(v -> v.field().detail())
                .map(v -> v.field().code()).collect(Collectors.toSet());
        if (design.filters(k.resource, raw).stream().noneMatch(f -> columns.contains(f.code()))) return null;
        require(authorized(k, "lines"));
        // 使用动态模块现有的同一行匹配逻辑，在检查行权限之前先用仓库和单据范围缩小候选。
        var q = design.restrict(criteria(k).select(StockDocument::getId), k.resource, raw);
        return visibleDocuments(k, q);
    }

    /** 明细筛选和款号反查共用上游来源授权，严禁将隐藏行计入总数。 */
    private List<Long> visibleDocuments(StockKind k, LambdaQueryWrapper<StockDocument> q) {
        return visibleDocuments(k, q, null);
    }

    /** 仅匹配已授权制单的编号；数据库预筛命中的隐藏关联不得进入总数。 */
    private List<Long> visibleDocuments(StockKind k, LambdaQueryWrapper<StockDocument> q, String mpsNo) {
        var matching = documents.selectList(scoped(k, q, true));
        // 分段预取来源，避免一次性查询超过批次参数容量。
        var accepted = new ArrayList<Long>();
        for (int i = 0; i < matching.size(); i += 100) {
            var group = matching.subList(i, Math.min(i + 100, matching.size()));
            var candidates = lines.selectList(Wrappers.lambdaQuery(StockLine.class)
                    .select(StockLine::getDocumentId, StockLine::getLotId, StockLine::getProgressId, StockLine::getMpsLineId, StockLine::getSourceLineId, StockLine::getStyleId, StockLine::getMaterialId,
                            // 成品入库可关联交接，统计前和详情一样复核交接权限及可见范围。
                            StockLine::getSalesLineId, StockLine::getSkuId, StockLine::getDispatchId)
                    .in(StockLine::getDocumentId, group.stream().map(StockDocument::getId).toList()));
            references.preload(k, group, candidates);
            // 混合授权单据不参与明细动态筛选，避免用筛选结果探测隐藏行的值。
            var grouped = candidates.stream().collect(Collectors.groupingBy(StockLine::getDocumentId));
            grouped.forEach((id, items) -> {
                if (items.stream().allMatch(row -> sourceVisible(k, row))
                        && (mpsNo == null || items.stream().anyMatch(row -> row.mpsLineId != null
                        && references.label(k, "mpsLineId", row.mpsLineId).contains(mpsNo)))) accepted.add(id);
            });
        }
        return accepted;
    }

    /** 核对成品入库、配货、销售或客户退货的款号查看权 -> 复用列表查询按来源授权过滤后分页。 */
    public StockVO.Listing styleUsage(StockKind k, Long styleId, PageParam input) {
        // 成品入库的款号由报工派生，校验款号时会同时复核生产、排产和报工字段。
        require(styleId != null && Set.of(StockKind.selfin, StockKind.allocate, StockKind.sale, StockKind.salereturn).contains(k)
                && authorized(k, "styleId"));
        // 按原单号去重，来源不可见的记录不进入总数。
        return list(k, new Query(input.getPageNum().intValue(), input.getPageSize().intValue(),
                null, null, null, null, null, null, input.getHeaderFilters(), input.getHeaderSort()), false, styleId, new ArrayList<>());
    }

    /** 款号查询先排除不可见的来源，再按单据分页，重复款色尺码不重复计单。 */
    private StockVO.Listing list(StockKind k, Query input, boolean export, Long styleId, List<Long> orderedIds) {
        require(k, export ? "export" : "query");
        // 仓库和类别条件先于用户筛选生效。
        var q = criteria(k);
        // 无数据也要拒绝未知列或撤权条件，不能由查询结果推断访问范围。
        var headers = StockHeaders.apply(k, input, q, key -> authorized(k, key));
        if (styleId != null) {
            var candidates = criteria(k).select(StockDocument::getId).exists(
                    "SELECT 1 FROM stock_line l WHERE l.document_id=stock_document.id AND l.deleted=0 AND l.style_id={0}", styleId);
            var ids = visibleDocuments(k, candidates);
            if (ids.isEmpty()) return new StockVO.Listing(0, List.of());
            q.in(StockDocument::getId, ids);
        }
        if (input.warehouseId() != null) {
            require(authorized(k, "warehouseId") && references.label(k, "warehouseId", input.warehouseId()) != null);
            q.eq(StockDocument::getWarehouseId, input.warehouseId());
        }
        if (input.dateStart() != null || input.dateEnd() != null) {
            require(authorized(k, "date"));
            check(input.dateStart() == null || input.dateEnd() == null || !input.dateStart().isAfter(input.dateEnd()), "开始日期不能晚于结束日期");
            q.ge(input.dateStart() != null, StockDocument::getDate, input.dateStart())
                    .le(input.dateEnd() != null, StockDocument::getDate, input.dateEnd());
        }
        if (input.keyword() != null && !input.keyword().isBlank()) {
            require(authorized(k, "number"));
            var keyword = input.keyword().strip();
            if (k.derived.contains("mpsLineId") && authorized(k, "mpsLineId")) {
                // 按单头范围先缩小候选，再逐行核对制单可见性，列表与导出走同一条件。
                var matches = visibleDocuments(k, criteria(k).select(StockDocument::getId).exists(
                        "SELECT 1 FROM stock_line l JOIN mps_line ml ON ml.id=l.mps_line_id AND ml.deleted=0 "
                                + "JOIN mps_order mo ON mo.id=ml.order_id AND mo.deleted=0 "
                                + "WHERE l.document_id=stock_document.id AND l.deleted=0 AND LOCATE({0},mo.number)>0", keyword), keyword);
                q.and(w -> w.like(StockDocument::getNumber, keyword)
                        .or(!matches.isEmpty()).in(!matches.isEmpty(), StockDocument::getId, matches));
            } else q.like(StockDocument::getNumber, keyword);
        }
        if (input.status() != null && !input.status().isBlank()) {
            require(authorized(k, "status"));
            q.eq(StockDocument::getStatus, input.status());
        }
        if (input.extensionFilter() != null && !input.extensionFilter().isBlank()) {
            // 仅筛单头时使用原始 SQL 条件，涉及明细则限制为来源已通过的单据。
            var permitted = filterDocuments(k, input.extensionFilter());
            if (permitted == null) design.restrict(q, k.resource, input.extensionFilter());
            else if (permitted.isEmpty()) return new StockVO.Listing(0, List.of());
            else q.in(StockDocument::getId, permitted);
        }
        q.orderByDesc(StockDocument::getCreateTime, StockDocument::getId);
        // 查询和计数复用相同范围，关联本人仅增加查看。
        var allowed = scoped(k, q, true);
        if (headers != null) return displayedPage(k, input, export, allowed, headers, orderedIds);
        var page = documents.selectPage(new Page<>(input.pageNum(), input.pageSize()), allowed);
        return new StockVO.Listing(page.getTotal(), project(k, page.getRecords(), export, false));
    }

    /**
     * 在同一只读事务内分批裁剪全量候选 -> 只保留授权命中的有序主键 -> 按页重查并输出。
     * 导出各页共用本次导出的顺序，避免反复扫描。任何一页仍须通过当前记录、仓库和字段权限。
     */
    private StockVO.Listing displayedPage(StockKind k, Query input, boolean export, LambdaQueryWrapper<StockDocument> allowed,
                                           StockHeaders headers, List<Long> orderedIds) {
        if (orderedIds.isEmpty()) {
            // 不截断超出单页容量的候选，按稳定次序分组取授权展示值。
            final int batchSize = 200;
            for (int n = 1; ; n++) {
                var candidates = documents.selectPage(new Page<>(n, batchSize, false), allowed).getRecords();
                headers.collect(project(k, candidates, false, false));
                if (candidates.size() < batchSize) break;
            }
            orderedIds.addAll(headers.orderedIds());
        }
        // 同一排序窗口内仅对实际页重新展开明细和动态列，保留裁剪前后的对应顺序。
        var ids = orderedIds.stream().skip((long) (input.pageNum() - 1) * input.pageSize()).limit(input.pageSize()).toList();
        if (ids.isEmpty()) return new StockVO.Listing(orderedIds.size(), List.of());
        var docs = documents.selectList(allowed.in(StockDocument::getId, ids)).stream()
                .collect(Collectors.toMap(StockDocument::getId, row -> row));
        check(docs.size() == ids.size(), "筛选结果已变化，请刷新后重新查询");
        return new StockVO.Listing(orderedIds.size(), project(k, ids.stream().map(docs::get).toList(), export, false));
    }

    /** 按查看权限查询 -> 返回裁剪后的单头。 */
    @Transactional(readOnly = true)
    public StockVO.Listing page(StockKind k, Query input) {
        return list(k, input, false, null, new ArrayList<>());
    }

    /** 叠加导出权限 -> 复用本次工作簿独有的表头排序 -> 分页返回可见单据和明细。 */
    StockVO.Listing exportPage(StockKind k, Query input, List<Long> orderedIds) {
        return list(k, input, true, null, orderedIds);
    }

    /**
     * 执行流程：校验库存业务和可见列 -> 复核原行、类别及双仓 -> 核验来源批次后返回单号。
     * @param kind 由原库存行定位的业务
     * @param lot 供货台账已核验仓库和物料的实存批次
     * @param recordIds 该类去重后的原行键，最多一批
     * @return 已授权原行的库存业务名及单号
     */
    public Map<Long, String> materialMovementNumbers(StockKind kind, SupplyRecord lot, List<Long> recordIds) {
        // 只有普通采购、加工或库存入库批次可走供货台账，专账镜像不参与。
        if (lot == null || lot.id == null || !lot.id.equals(lot.lotId)
                || !("Inbound".equals(lot.kind) || SupplyRecord.internalLot(lot.kind))
                || !Set.of(transfer, frame, roll, otherin, otherout, count, adjust).contains(kind)) return Map.of();
        // 入库原行建批，原行主键和镜像来源必须一致。
        var target = SupplyRecord.STOCK_LOT.equals(lot.kind) && lot.id.equals(lot.sourceId)
                && (kind == transfer || kind == frame || kind == roll || kind == otherin);
        return movementNumbers(kind, new MovementLot(lot.id, lot.materialId, lot.warehouseId, target, null), recordIds);
    }

    /**
     * 执行流程：复核台账类别及实际建批来源 -> 区分调入与原批 -> 沿用库存原单授权。
     * @param kind 来源单据类型
     * @param lot 已通过专账、仓库、物料分类及建批原单检查的批次
     * @param recordIds 本页同类的候选原行键
     * @return 仅当前专账内获准查看的业务及单号
     */
    Map<Long, String> dedicatedMovementNumbers(StockKind kind, StockLots.Lot lot, List<Long> recordIds) {
        // 专账的建批来源只能是同一类别的入库或调拨原单，不能把普通物料或另一类专账带入。
        if (lot == null || lot.id == null || lot.originId == null || lot.styleId != null || !"stock".equals(lot.origin)
                || kind.dedicatedLedger() == null || kind.dedicatedLedger() != lot.dedicatedLedger()) return Map.of();
        // 只有建批原单本身可以按原行主键匹配调入或入库流水。
        var target = kind.name().equals(lot.originKind);
        return movementNumbers(kind, new MovementLot(lot.id, lot.materialId, lot.warehouseId, target, lot.originId), recordIds);
    }

    /**
     * 受授权的库存批次投影，只参与本次流水反查。
     * @param id 批次键
     * @param materialId 物料键
     * @param warehouseId 实际仓库键
     * @param target 是否允许匹配建批原行
     * @param originId 专用台账建批单头，普通批次由镜像来源核对
     */
    private record MovementLot(Long id, Long materialId, Long warehouseId, boolean target, Long originId) {}

    /**
     * 执行流程：先校验原单字段 -> 复核明细及仓库范围 -> 按库存单据来源权限返回可见单号。
     * @param kind 已在入口校验的库存单据类别
     * @param lot 已校验台账归属的实际物料批次
     * @param recordIds 一段原始库存行键
     * @return 原行到可见单据标签的映射
     */
    private Map<Long, String> movementNumbers(StockKind kind, MovementLot lot, List<Long> recordIds) {
        // 台账明细不能替代原库存业务的查询、行组、状态、数量或编号权限。
        if (!StockReferences.adminReferences() || recordIds.isEmpty() || recordIds.size() > MaterialMovementBO.LOOKUP_SIZE
                || lot.materialId == null || lot.warehouseId == null
                || !granted(kind.permission + "query") || !references.canSeeWarehouse(lot.warehouseId)
                || !List.of("status", "number", "lines", "quantity", "warehouseId", "materialId")
                .stream().allMatch(key -> authorized(kind, key))) return Map.of();
        // 调拨必须同时可看两仓。不得由单号反推无权查看的盘差、卷标或唯一码。
        if (kind.lot() && !authorized(kind, "lotId") || kind.warehouseTransfer() && !authorized(kind, "targetWarehouseId")
                || kind.stocktake() && !authorized(kind, "difference")
                || (kind == roll || kind == frame) && !authorized(kind, "barcode")) return Map.of();
        // 目标批次以入库原行主键建账。源批次按明细上的实际 lot_id 定位，两者不靠批号文字匹配。
        var target = lot.target;
        var query = Wrappers.lambdaQuery(StockLine.class)
                .select(StockLine::getId, StockLine::getDocumentId, StockLine::getMaterialId, StockLine::getLotId,
                        StockLine::getStyleId, StockLine::getSalesLineId, StockLine::getSkuId,
                        StockLine::getMpsLineId, StockLine::getSourceLineId)
                .in(StockLine::getId, recordIds).eq(StockLine::getMaterialId, lot.materialId)
                .isNull(StockLine::getStyleId)
                .and(q -> q.eq(StockLine::getLotId, lot.id).or(target).eq(target, StockLine::getId, lot.id))
                .orderByAsc(StockLine::getSequence).orderByDesc(StockLine::getCreateTime, StockLine::getId);
        var rows = lines.selectList(query);
        if (rows.isEmpty()) return Map.of();
        // 原单范围与库存列表一致，双仓均须在范围内。预留转拨只有占用变化，不属于实存流水。
        var headers = criteria(kind).select(StockDocument::getId, StockDocument::getNumber,
                        StockDocument::getWarehouseId, StockDocument::getTargetWarehouseId)
                .in(StockDocument::getId, rows.stream().map(StockLine::getDocumentId).distinct().toList())
                .isNull(kind.warehouseTransfer(), StockDocument::getReservationHoldId)
                .orderByDesc(StockDocument::getCreateTime, StockDocument::getId);
        var heads = documents.selectList(scoped(kind, headers, false));
        if (heads.isEmpty()) return Map.of();
        // 已冲销的历史单据按原行检查物料和源批次，不要求当前批次仍有余额。
        var parents = heads.stream().collect(Collectors.toMap(StockDocument::getId, row -> row));
        var accepted = rows.stream().filter(row -> parents.containsKey(row.documentId)).toList();
        references.preload(kind, heads, accepted);
        var result = new HashMap<Long, String>();
        for (var row : accepted) {
            // 调拨目标在调入仓，卷匹、装框形成的目标批仍归原仓。
            var head = parents.get(row.documentId);
            var incoming = lot.id.equals(row.id);
            if (incoming && (!target || lot.originId != null && !lot.originId.equals(head.id)
                    || kind.columns.contains("batch") && !authorized(kind, "batch"))) continue;
            if (!incoming && (!kind.lot() || !lot.id.equals(row.lotId))) continue;
            if (!lot.warehouseId.equals(incoming && kind.warehouseTransfer() ? head.targetWarehouseId : head.warehouseId)
                    || !lot.materialId.equals(row.materialId) || row.styleId != null
                    || head.number == null || head.number.isBlank()) continue;
            if (kind.warehouseTransfer() && (Objects.equals(head.warehouseId, head.targetWarehouseId)
                    || !references.canSeeWarehouse(head.warehouseId) || !references.canSeeWarehouse(head.targetWarehouseId))) continue;
            if (references.label(kind, "materialId", row.materialId) == null || !sourceVisible(kind, row)) continue;
            result.put(row.id, kind.title + " · " + head.number);
        }
        return result;
    }

    /** 收发分析按原单业务日期和状态分批取数，继承列表的人员范围、仓库交集和详情逐行投影。 */
    StockVO.Listing movementPage(StockKind kind, Query input) {
        require(authorized(kind, "lines") && authorized(kind, "status"));
        if (input.dateStart() != null || input.dateEnd() != null) require(authorized(kind, "date"));
        var query = movementFilter(criteria(kind), kind, input);
        var page = documents.selectPage(new Page<>(input.pageNum(), input.pageSize()), scoped(kind, query, true));
        return new StockVO.Listing(page.getTotal(), project(kind, page.getRecords(), true, false));
    }

    /** 同仓预留重标只改变订单归属，未产生实物调拨。计数和明细共用该条件，保留同仓真实换批。 */
    static LambdaQueryWrapper<StockDocument> movementFilter(LambdaQueryWrapper<StockDocument> query, StockKind kind, Query input) {
        return query.isNull(kind == transfer, StockDocument::getReservationHoldId)
                .eq(input.status() != null, StockDocument::getStatus, input.status())
                .ge(input.dateStart() != null, StockDocument::getDate, input.dateStart())
                .le(input.dateEnd() != null, StockDocument::getDate, input.dateEnd())
                .orderByDesc(StockDocument::getCreateTime, StockDocument::getId);
    }

    /** 配货余量只计算已过账行，按真实来源行扣除有效销售占用，跨部门数量只用于完整性核验。 */
    Map<String, BigDecimal> allocatedUse(List<StockVO> documentsInScope) {
        requirePageQuery(sale);
        require(authorized(sale, "quantity") && authorized(sale, "sourceLineId") && authorized(sale, "available")
                && authorized(sale, "status") && granted(sale.permission + "transfer"));
        var ids = new ArrayList<Long>();
        for (var document : documentsInScope) {
            if (!POSTED.equals(document.fields().get("status")) || !(document.fields().get("lines") instanceof List<?> rows)) continue;
            for (var row : rows) ids.add(Long.valueOf(((Map<?, ?>) row).get("id").toString()));
        }
        var result = new HashMap<String, BigDecimal>();
        for (int i = 0; i < ids.size(); i += 500) {
            var batch = ids.subList(i, Math.min(i + 500, ids.size()));
            var totals = lines.sourceUsed(batch, null).stream().collect(Collectors.toMap(StockLine::getSourceLineId, StockLine::getQuantity));
            // 来源已按配货行限定，核对全部销售承接是否都能在本次授权的范围和字段中查到。
            var consumed = new HashMap<Long, BigDecimal>();
            if (!totals.isEmpty()) {
                var parents = lines.selectList(Wrappers.lambdaQuery(StockLine.class)
                        .select(StockLine::getDocumentId).in(StockLine::getSourceLineId, totals.keySet()));
                var parentIds = parents.stream().map(StockLine::getDocumentId).distinct().toList();
                for (int c = 0; c < parentIds.size(); c += 200) {
                    var subset = parentIds.subList(c, Math.min(c + 200, parentIds.size()));
                    var docs = documents.selectList(scoped(sale, criteria(sale).in(StockDocument::getId, subset)
                            .in(StockDocument::getStatus, DRAFT, APPROVED, POSTED), true));
                    for (var doc : project(sale, docs, true, false)) {
                        if (!(doc.fields().get("lines") instanceof List<?> rows)) continue;
                        for (var value : rows) {
                            var line = (Map<?, ?>) value;
                            if (line.get("sourceLineId") == null || line.get("quantity") == null) continue;
                            var source = Long.valueOf(line.get("sourceLineId").toString());
                            consumed.merge(source, new BigDecimal(line.get("quantity").toString()), BigDecimal::add);
                        }
                    }
                }
            }
            // 有隐蔽来源时只留未知，不能将“不可见”折算成“全部可用”。
            for (var id : batch) {
                var used = consumed.getOrDefault(id, ZERO);
                if (used.compareTo(totals.getOrDefault(id, ZERO)) == 0) result.put(id.toString(), used);
            }
        }
        return result;
    }

    /** 按查看范围取当前单据 -> 裁剪单据和行字段 -> 仅在管理端详情补充行来源对应的真实单头。 */
    @Transactional(readOnly = true)
    public Map<String, Object> detail(StockKind k, Long id) {
        // 普通列表无行，导出、推送和打印直接走原投影，不附加详情专用键。
        var doc = read(k, id, true);
        var out = project(k, List.of(doc), true, false).getFirst().fields();
        // 列表、导出、打印及通知不构造销售附图键或预览地址。详情须保有原出库凭图权限。
        if (k == sale && doc.receiptImage != null && out.containsKey("receiptImage")) {
            saleProofs.detail(doc, out, StockReferences.adminReferences());
        }
        if (StockReferences.adminReferences() && out.get("lines") instanceof List<?> rows) {
            // 此处只接受上方 project 自行组装的明细，未授权的行键或名称已被剔除。
            @SuppressWarnings("unchecked")
            var items = (List<Map<String, Object>>) rows;
            items.forEach(item -> StockReferences.displayHeads(k, item));
            if (k == sale) references.displaySalePrices(k, out.get("customerId"), items);
        }
        return out;
    }

    /**
     * 管理端预约按已保存的入库单批量回显单号。
     * 执行流程为核对成品入库及仓库字段 -> 限定业务类型、仓库及人员查看范围 -> 只返回命中的非空单号。
     * @param ids 已通过预约记录及关联字段权限的成品入库单键
     * @return 入库单主键与可见单号，缺权时不返回映射
     */
    public Map<Long, String> transportReceiptNumbers(Collection<Long> ids) {
        // 开放平台、缺少成品入库查看权或仓库来源权限的请求不能补主档资料。
        if (!StockReferences.adminReferences() || ids.isEmpty() || !granted(selfin.permission + "query")
                || !authorized(selfin, "number") || !authorized(selfin, "warehouseId")) return Map.of();
        // 复用成品入库列表的仓库范围，按主键批量定位，禁止跨单据类型取号。
        var query = criteria(selfin).select(StockDocument::getId, StockDocument::getNumber)
                .in(StockDocument::getId, ids).orderByDesc(StockDocument::getCreateTime, StockDocument::getId);
        // 关联本人仅用于原单查看，不扩大预约转入库操作范围。
        return documents.selectList(scoped(selfin, query, true)).stream()
                .filter(doc -> doc.number != null && !doc.number.isBlank())
                .collect(Collectors.toMap(StockDocument::getId, StockDocument::getNumber));
    }

    /** 复检列表只回显当前身份有权限的盘点单号，按批处理本页的盘点主键。 */
    public Map<Long, String> inspectionCountNumbers(Collection<Long> countIds) {
        if (countIds.isEmpty() || !granted(count.permission + "query") || !authorized(count, "number")
                || !authorized(count, "warehouseId")) return Map.of();
        var query = criteria(count).select(StockDocument::getId, StockDocument::getNumber)
                .in(StockDocument::getId, countIds).orderByDesc(StockDocument::getCreateTime, StockDocument::getId);
        return documents.selectList(scoped(count, query, true)).stream()
                .collect(Collectors.toMap(StockDocument::getId, StockDocument::getNumber));
    }

    /** 复检撤审时只接受不可再次记账的已作废盘点单。冲销后仍能过账，不能直接解除。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void guardInspectionReverse(Long countId) {
        require(count, "query");
        require(authorized(count, "status") && authorized(count, "warehouseId"));
        var doc = lockDocuments(count, List.of(countId), null).getFirst();
        warehouses(doc);
        verifyStored(count, doc, children(doc.id));
        check(VOID.equals(doc.status), "请先冲销并作废关联盘点单，再撤销复检");
    }

    /** 取得本仓所有可盘点的批次，按已裁剪的业务字段筛选，不使用下拉候选的前百条限制。 */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> countCollection(Selection selection) {
        require(count, "collect");
        countAccess(selection.warehouseId());
        if (selection.goods() != null) require(count, selection.goods());
        if (selection.bin() != null) require(authorized(count, "binId"));
        if (selection.color() != null) require(authorized(count, "color"));
        if (selection.po() != null) require(authorized(count, "po"));
        // 先收敛商品、仓库、来源及单列再匹配。无余额查看权也不以零余额为条件进行筛选。
        return references.visibleLots(count, selection.warehouseId(), null).stream()
                .filter(row -> countMatches(selection, row)).toList();
    }

    /** 标签只含有权的显示值，分类来自档案，不使用用户自报的明细类别。 */
    static boolean countMatches(Selection query, Map<String, Object> row) {
        var type = row.containsKey("styleId") ? "finished" : row.get("materialType");
        return (query.goods() == null || query.goods().equals(type))
                && (query.keyword() == null || row.get("label").toString().contains(query.keyword().strip()))
                && (query.bin() == null || query.bin().strip().equals(row.get("binName")))
                && (query.color() == null || query.color().strip().equals(row.get("color")))
                && (query.po() == null || query.po().strip().equals(row.get("po")));
    }

    /** 按真实条码或整框精确查找，禁止空结果退化为模糊检索。 */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> countScan(Long warehouseId, String code, boolean frame) {
        require(count, frame ? "scanFrame" : "scan");
        countAccess(warehouseId);
        return frame ? frameLots(count, warehouseId, code.strip()) : inboundBarcodeLots(count, warehouseId, code.strip());
    }

    /** 核对可执行仓及明细填报权限。新建和修改最终由 save 再按实际身份分开核准。 */
    private void countAccess(Long warehouseId) {
        warehouse(warehouseId);
        require(authorized(count, "warehouseId") && authorized(count, "lotId") && authorized(count, "quantity"));
        require(List.of("add", "update").stream().anyMatch(action -> {
            String resource = count.resource + ("add".equals(action) ? "Create" : "");
            return granted(count.permission + action) && fields.canEdit(resource, "lines")
                    && fields.canEdit(resource, "lotId") && fields.canEdit(resource, "quantity");
        }));
    }

    /** 专用打印与实盘模板按已保存版本出具，明细来源缺权时整单中止。 */
    @Transactional(readOnly = true)
    public StockVO countSheet(Long id, boolean workbook) {
        require(count, workbook ? "export" : "print");
        require(authorized(count, "lines") && authorized(count, "lotId") && authorized(count, "status")
                && authorized(count, "number") && authorized(count, "warehouseId") && authorized(count, "quantity"));
        var doc = read(count, id, true);
        if (workbook) check(DRAFT.equals(doc.status), "只有草稿可以下载实盘回写模板");
        return project(count, List.of(doc), true, true).getFirst();
    }

    /** 检查卷匹和导出权限 -> 限定已过账 -> 严格校验全部批次。 */
    @Transactional(readOnly = true)
    public Map<String, Object> labels(StockKind k, Long id) {
        require(k, "export");
        require(k == roll && authorized(k, "status") && authorized(k, "lines") && authorized(k, "barcode"));
        // 只对当前范围内的卷匹登记打印。
        var doc = read(k, id, true);
        check(POSTED.equals(doc.status), "仅已过账的卷匹登记可打印卷标");
        check(Boolean.TRUE.equals(doc.barcodeState), "条码已停用，请先启用");
        return project(k, List.of(doc), true, true).getFirst().fields();
    }

    /** 核验导入或导出身份 -> 写入锁定草稿并复核双仓 -> 按原始行键定位授权动态值。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public StockDocument workbook(StockKind k, Long id, boolean writing) {
        require(k, writing ? "import" : "export");
        // 明细动态列导入预览与最终保存一致，缺报工转入权时不读取草稿。
        if (k == selfin && writing) require(k, "transfer");
        require(authorized(k, "lines"));
        // 导入预览不得使用人员关联附带的只读范围。
        var doc = writing ? lockDocuments(k, List.of(id), null).getFirst() : read(k, id, true);
        if (writing) {
            require(k, "update");
            require(authorized(k, "status") && fields.canEdit(k.resource, "lines"));
            check(DRAFT.equals(doc.status), "只有草稿可以导入明细动态列");
            checkManualEdit(doc);
            warehouses(doc);
        }
        doc.lines = children(id);
        if (writing && requiresTransfer(k, doc.lines)) require(k, "transfer");
        verifyStored(k, doc, doc.lines);
        design.fillRows(k.resource, id, "lines", doc.lines, StockLine::getId);
        return doc;
    }

    /** 按原操作范围取单 -> 在外发前严格校验关联来源。 */
    @Transactional(readOnly = true)
    public Map<String, Object> webhook(StockKind k, Long id) {
        return webhook(k, id, Set.of());
    }

    /** 检查行组与合计映射 -> 复核原操作范围 -> 逐行校验已配置的静态来源。 */
    @Transactional(readOnly = true)
    public Map<String, Object> webhook(StockKind k, Long id, Set<String> paths) {
        if (paths.stream().anyMatch(path -> path.equals("lines") || path.startsWith("lines."))) {
            require(authorized(k, "lines"));
        }
        if (paths.contains("totalQuantity")) require(authorized(k, "totalQuantity") && authorized(k, "unit"));
        return project(k, List.of(read(k, id, false)), true, true, paths).getFirst().fields();
    }

    /** 从当前单据的已登记字段查找路径 -> 忽略不适用的商品维度 -> 逐行验证关联权限。 */
    void verifyMappings(StockKind k, StockLine row, Set<String> paths) {
        for (var path : paths) {
            // 动态字段由设计服务校验；明细主键仅依赖明细组和本行可见性。
            if ("totalQuantity".equals(path)) require(references.canSeeDimension(k, row, "unit"));
            if (!path.startsWith("lines.") || path.equals("lines.id") || path.startsWith("lines.rowExtensions.")) continue;
            // 关联名称和关联键共用授权，不从外部路径读实体属性。
            String key = path.substring("lines.".length());
            if (key.endsWith("Name")) key = key.substring(0, key.length() - 4) + "Id";
            require((k.columns.contains(key) || k.derived.contains(key)) && authorized(k, key));
            // 成品行的物料规格、物料行的成品尺码及 PO 天然为空，不能将其当作越权。
            if (row.materialId == null && "spec".equals(key) ||
                    row.styleId == null && ("size".equals(key) || "po".equals(key))) continue;
            require(references.canSeeDimension(k, row, key));
        }
    }

    /** 检查状态和单据范围 -> 按单头查询变更摘要。 */
    public List<StockVO.History> history(StockKind k, Long id) {
        require(authorized(k, "status"));
        return audit.history(read(k, id, true).id);
    }

    /** 原库存抵扣页仅显示已授权的同仓调拨编号，历史冲销仍可反查。 */
    public Map<Long, String> reservationNumbers(Collection<Long> holds) {
        if (holds.isEmpty() || !granted("stock:transfer:query") || !authorized(transfer, "number")
                || !authorized(transfer, "warehouseId") || !authorized(transfer, "targetWarehouseId")) return Map.of();
        var query = criteria(transfer).select(StockDocument::getNumber, StockDocument::getReservationHoldId)
                .in(StockDocument::getId, holds).isNotNull(StockDocument::getReservationHoldId);
        return documents.selectList(scoped(transfer, query, true)).stream()
                .collect(Collectors.toMap(StockDocument::getReservationHoldId, StockDocument::getNumber));
    }

    /** 成品占用追溯与写入前复核 -> 限定操作或显示范围 -> 批量读取已授权单头。 */
    List<StockDocument> finishedHeads(StockKind kind, Collection<Long> ids, boolean display) {
        // 调拨需同时复核两个仓库，保持与原单读取条件一致。
        return documents.selectList(scoped(kind, criteria(kind).in(StockDocument::getId, ids), display));
    }

    /** 领料通知详情只读追溯，按调入仓定位有效调拨，再叠加调出仓、部门、创建人及单号授权。 */
    public List<String> noticeTransfers(Long noticeId, Long targetWarehouseId) {
        if (!granted("stock:transfer:query") || !authorized(transfer, "number") || !authorized(transfer, "status")
                || !authorized(transfer, "warehouseId") || !authorized(transfer, "targetWarehouseId")) return List.of();
        var query = criteria(transfer).select(StockDocument::getNumber)
                .eq(StockDocument::getTargetWarehouseId, targetWarehouseId).eq(StockDocument::getNoticeAllotId, noticeId)
                .ne(StockDocument::getStatus, VOID).orderByAsc(StockDocument::getId);
        return documents.selectList(scoped(transfer, query, true)).stream().map(row -> row.number).toList();
    }

    /** 去除首尾空白 -> 按白名单字段的目标类型校验范围 -> 转换或拒绝。 */
    static Object parse(Class<?> type, String value, String key) {
        if (value == null || value.isBlank()) return null;
        // 空值与空白在入口统一解释为显式清空。
        String raw = value.strip();
        try {
            // 释放标志只支持勾选和清空，不接受任意文本吞为 false。
            if (type == Boolean.class && "releaseTrack".equals(key)) {
                check("true".equals(raw) || "释放".equals(raw), "释放跟单请填 true 或释放，留空不释放");
                return true;
            }
            if (type == Long.class) {
                // 关联主键不得使用零值占位。
                long id = Long.parseLong(raw);
                check(id > 0, "关联标识无效");
                return id;
            }
            if (type == LocalDate.class) {
                // 业务日期限制在数据库可表示的年份。
                var day = LocalDate.parse(raw);
                check(day.getYear() >= 1000 && day.getYear() <= 9999, "日期不在支持的年份内");
                return day;
            }
            if (type == BigDecimal.class) {
                check(raw.matches("-?[0-9]{1,26}(\\.[0-9]{1,10})?"), "数值最多 26 位整数和 10 位小数");
                // 直接解析十进制原文，拒绝浮点精度损失。
                var number = new BigDecimal(raw);
                check("quantity".equals(key) || number.signum() >= 0, "价格和库存上限不可为负数");
                return number;
            }
            // 长度与各列物理容量保持一致。
            int max = switch (key) {
                case "remark", "reason", "lineRemark" -> 500;
                case "frameCode" -> 100;
                case "batch", "barcode", "targetColor", "targetSpec" -> 200;
                case "scanCode" -> 160;
                case "colorSeries" -> 180;
                default -> 255;
            };
            check(raw.length() <= max, "文本过长，请缩短至 " + max + " 字符以内");
            return raw;
        } catch (NumberFormatException | DateTimeException e) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请核对日期及关联资料");
        }
    }

    /** 区分单头和明细 -> 逐键核对操作和字段权限 -> 按实际类型赋值。 */
    private void patch(StockKind k, Object target, Map<String, String> fieldsToSet, boolean add) {
        // 单头和明细不能互相借用列权限。
        var keys = target instanceof StockDocument ? k.headers : k.columns;
        // 目标类型由实体定义，提交内容不能指定。
        var bean = new BeanWrapperImpl(target);
        for (var entry : fieldsToSet.entrySet()) {
            // 先验证白名单再读取属性，避免接受嵌套路径或受控字段。
            var key = entry.getKey();
            require(keys.contains(key) && authorized(k, key) && fields.canEdit(k.resource + (add ? "Create" : ""), key));
            if (k == factoryreject && "price".equals(key)) require(k, "price");
            // 显式清空旧值也必须有对应动作权限，避免绕开表单操作限制。
            if (k == transfer) {
                switch (key) {
                    case "targetColor", "targetSpec" -> require(k, "reclassify");
                    case "colorSeries" -> require(k, "color");
                    case "releaseTrack" -> require(k, "release");
                    case "scanCode" -> require(k, "scan");
                    default -> { }
                }
            }
            if (k == otherin && "barcode".equals(key)) require(k, "opening");
            bean.setPropertyValue(key, parse(bean.getPropertyType(key), entry.getValue(), key));
        }
    }

    /** 按行主键匹配旧值 -> 核对变更和删除权限 -> 按当前顺序合并，缺省保留整组。 */
    private List<StockLine> merge(StockKind k, StockUpdateDTO input, List<StockLine> stored, boolean add) {
        if (input.getLines() == null) {
            check(!add, "请填写单据明细");
            return stored;
        }
        require(authorized(k, "lines") && fields.canEdit(k.resource + (add ? "Create" : ""), "lines"));
        // 逐行消耗旧键，剩余部分视为用户请求删除。
        var existing = stored.stream().collect(Collectors.toMap(StockLine::getId, v -> v));
        // 按本次请求中的行序存储，禁止客户端覆盖只读序号。
        List<StockLine> result = new ArrayList<>();
        for (var item : input.getLines()) {
            // 新行没有旧键，已有行必须在本单内唯一命中。
            var previous = item.getId() == null ? null : existing.remove(item.getId());
            check(item.getId() == null || previous != null, "明细行重复或不属于当前单据");
            // 合并到副本，来源与历史校验仍能读取修改前的实体。
            var row = new StockLine();
            if (previous != null) {
                BeanUtils.copyProperties(previous, row);
                checkReplacement(previous, item.getValues());
            }
            if (add && k == transfer && input.getAllocationOriginId() != null) {
                // 只有服务端建立的不可改写调拨才能保存配货行关系。
                row.allocationLineId = item.getAllocationLineId();
            }
            // 盘点标记独立消费，不进入可写业务字段集合。
            var changes = new LinkedHashMap<>(item.getValues());
            if (k.stocktake()) snapshot(row, changes);
            patch(k, row, changes, add);
            if (k.receipt() && (k == selfin || row.styleId != null) && row.skuId == null) {
                check(previous != null && previous.skuId == null && Objects.equals(previous.styleId, row.styleId)
                        && Objects.equals(previous.progressId, row.progressId) && Objects.equals(previous.color, row.color)
                        && Objects.equals(previous.size, row.size), "新成品入库请先选择货品规格");
            }
            // 不允许仅靠修改来源字段把旧行受限数量转给另一个来源。
            if (previous != null && k.finishedOnly() && (!Objects.equals(previous.sourceLineId, row.sourceLineId)
                    || !Objects.equals(previous.salesLineId, row.salesLineId)
                    || !Objects.equals(previous.lotId, row.lotId))) {
                require(authorized(k, "quantity") && fields.canEdit(k.resource, "quantity"));
                if (k == sale && previous.price != null) require(authorized(k, "price") && fields.canEdit(k.resource, "price"));
            }
            // 手填维度与选择器遵守同一来源授权，禁止通过置空隐藏值绕过原商品的字段权限。
            if (!k.lot() && k != selfin) {
                // 只对非空的目标维度验权，允许选填字段留空。
                var current = new BeanWrapperImpl(row);
                // 清空旧维度时仍须复核原商品字段来源。
                var old = previous == null ? null : new BeanWrapperImpl(previous);
                for (var key : changes.keySet()) {
                    if (old != null && old.getPropertyValue(key) != null) require(references.canSeeDimension(k, previous, key));
                    if (current.getPropertyValue(key) != null) require(references.canSeeDimension(k, row, key));
                }
            }
            row.sequence = result.size() + 1;
            row.rowExtensions = item.getRowExtensions();
            result.add(row);
        }
        // 删除整行须有原行已填列的修改权限，不能用删除行绕过字段权限。
        for (var deleted : existing.values()) {
            // 仅核对原记录中非空的可写列。
            var bean = new BeanWrapperImpl(deleted);
            require(k.columns.stream().filter(key -> bean.getPropertyValue(key) != null)
                    .allMatch(key -> authorized(k, key) && fields.canEdit(k.resource, key)
                            && references.canSeeDimension(k, deleted, key)));
        }
        return result;
    }

    /** 提取批次事件标记 -> 同一批次保留原值，新批次清除旧账面 -> 交库存引擎校验。 */
    static void snapshot(StockLine row, Map<String, String> changes) {
        // 盘点标记只作为并发条件，禁止按业务字段赋值。
        var mark = changes.remove("eventMark");
        // 禁止通过仅改事件版本绕过期间库存变动检查。
        boolean changed = row.id == null || changes.containsKey("lotId") &&
                !Objects.equals(row.lotId, parse(Long.class, changes.get("lotId"), "lotId"));
        if (!changed && mark == null) return;
        check(mark != null && mark.matches("[0-9]{1,19}"), "请重新选择盘点批次以核对账面数量");
        try {
            // 允许零表示尚无流水，超出长整型范围按无效标记处理。
            long value = Long.parseLong(mark);
            if (changed) {
                row.eventMark = value;
                row.bookQuantity = null;
                row.difference = null;
            } else check(Objects.equals(row.eventMark, value), "盘点期间库存已变动，请重新盘点");
        } catch (NumberFormatException e) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请重新选择盘点批次");
        }
    }

    /** 比较原商品 -> 换款或换料时要求已填维度显式重新提交。 */
    static void checkReplacement(StockLine old, Map<String, String> changes) {
        // 从旧款号切换为物料同样视为换款。
        boolean style = changes.containsKey("styleId") &&
                !Objects.equals(old.styleId, parse(Long.class, changes.get("styleId"), "styleId"));
        // 从旧物料切换为款号同样视为换料。
        boolean material = changes.containsKey("materialId") &&
                !Objects.equals(old.materialId, parse(Long.class, changes.get("materialId"), "materialId"));
        if (style || material) {
            check((old.color == null || changes.containsKey("color")) && (old.size == null || changes.containsKey("size"))
                    && (old.spec == null || changes.containsKey("spec")) && (old.po == null || changes.containsKey("po")),
                    "更换商品时须同时更新已填写的 PO、颜色、尺码和规格，请核对字段权限");
        }
    }

    /** 核对必填和商品归属 -> 逐行舍入金额 -> 全部定价时汇总并校验精度。 */
    static void calculate(StockKind k, StockDocument doc, List<StockLine> rows) {
        check(!rows.isEmpty() && rows.size() <= StockUpdateDTO.MAX_LINES, "请填写 1 至 500 条明细");
        // 必填项仅取当前单据枚举配置。
        var header = new BeanWrapperImpl(doc);
        for (var key : k.required) {
            if (k.headers.contains(key)) check(header.getPropertyValue(key) != null, "请补齐单头必填项");
        }
        // 实盘汇总用实点量，调整汇总按带符号的发生量。
        var quantity = ZERO;
        // 先按行舍入再相加，和导出行金额一致。
        var total = ZERO;
        // 没有价格列或任何一行价格未知时不输出合计金额。
        boolean priced = k.priced();
        for (var line : rows) {
            // 明细必填校验在原值和授权变更合并后进行。
            var item = new BeanWrapperImpl(line);
            for (var key : k.required) {
                if (k.columns.contains(key)) check(item.getPropertyValue(key) != null, "请补齐明细必填项");
            }
            if (!k.lot() && k != selfin) {
                check((line.materialId == null) != (line.styleId == null), "每行只能选择一种物料或一个成品款号");
                check(line.styleId == null || line.spec == null, "成品请填写尺码而非物料规格");
                if (line.materialId != null) {
                    check(line.size == null && line.po == null, "物料不能填写成品 PO 或尺码");
                    // 物料批次需同步到共用台账，按台账支持的长度前置校验。
                    check((line.spec == null || line.spec.length() <= 200) && (line.color == null || line.color.length() <= 200),
                            "物料颜色和规格不能超过 200 个字符");
                }
            }
            quantity = quantity.add(line.quantity);
            check(line.price == null || k.priced() && line.price.signum() >= 0, "单价无效");
            line.amount = line.price == null ? null : line.quantity.multiply(line.price).setScale(10, RoundingMode.HALF_UP);
            if (line.amount == null) {
                priced = false;
            } else {
                check(line.amount.precision() <= 36, "行金额超出范围");
                total = total.add(line.amount);
            }
        }
        check(quantity.setScale(10).precision() <= 36 && total.setScale(10).precision() <= 36, "合计超出范围");
        doc.totalQuantity = quantity;
        doc.totalAmount = priced ? total : null;
    }

    /** 跳过不存在的目标仓 -> 对实际仓库同时核对查询和操作范围。 */
    private void warehouse(Long id) {
        if (id == null) return;
        // 仅有仓库查看权时不能建单、释放或冲销。
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        require(references.canSeeWarehouse(id) && (scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(id)));
    }

    /** 核对原仓 -> 调拨时再核对目标仓。 */
    private void warehouses(StockDocument doc) {
        warehouse(doc.warehouseId);
        warehouse(doc.targetWarehouseId);
    }

    /** 先核对单位缺失 -> 仅相同单位的行允许合计。 */
    static boolean singleUnit(List<StockLine> rows) {
        if (rows.isEmpty()) return false;
        var unit = rows.getFirst().unit;
        return unit != null && !unit.isBlank() && rows.stream().allMatch(row -> unit.equals(row.unit));
    }

    /** 执行流程：按单据类别和行来源判定 -> 直接销售无配货来源时保留原权限入口。 */
    private boolean requiresTransfer(StockKind k, List<StockLine> rows) {
        // 草稿带任一配货行均按转单校验。
        return k == selfin || k == factoryreject || k == salereturn
                || k == sale && rows.stream().anyMatch(row -> row.sourceLineId != null)
                || rows.stream().anyMatch(row -> row.salesLineId != null);
    }

    /** 预览与实际处理共用配货原单的操作范围、客户及原行身份校验。 */
    private void requireAllocationOrigin(StockDocument doc) {
        // 仅校验原配货的操作范围，不把原授权传递给调入仓。
        require(allocate, "query");
        require(authorized(allocate, "status") && authorized(allocate, "warehouseId")
                && authorized(allocate, "quantity") && authorized(allocate, "lotId"));
        var origin = read(allocate, doc.allocationOriginId, false);
        require(CLOSED.equals(origin.status) && Objects.equals(origin.warehouseId, doc.warehouseId)
                && doc.id.equals(origin.allocationTransferId));
        // 仅有调拨权限不能代替原客户记录的查看权。
        require(references.label(allocate, "customerId", origin.customerId) != null);
        // 多次调拨均按真实来源键逐行复核，原批次相同也不能将两个配货行互换。
        var originRows = children(origin.id);
        verifyStored(allocate, origin, originRows);
        var transferred = children(doc.id);
        var used = lines.sourceUsed(originRows.stream().map(StockLine::getId).toList(), null).stream()
                .collect(Collectors.toMap(StockLine::getSourceLineId, StockLine::getQuantity));
        verifyAllocationLines(originRows, transferred, used);
    }

    /**
     * 按真实操作范围读取已过账调拨 -> 核对双仓和每行来源 -> 给出成功冲销后的状态及后续步骤。
     * 不查下游占用，不返回余额或可办理结论。冲销命令仍要锁定版本、来源、期间和全部批次。
     *
     * @param id 调拨单主键
     * @param version 当前选中版本
     * @return 本次调拨的只读操作摘要
     */
    @Transactional(readOnly = true)
    public StockVO.ReverseImpact queryTransferImpact(Long id, Integer version) {
        try {
            RequestUtil.requireOpenRoute("GET /openapi/stock/transfer/{id}");
            RequestUtil.requireOpenRoute("GET /openapi/basic/warehouse/tree");
            require(transfer, "reverse");
            require(id != null && id > 0 && version != null && version >= 0);
            for (var key : List.of("status", "warehouseId", "targetWarehouseId", "lines", "lotId", "quantity")) {
                require(authorized(transfer, key));
            }
            var doc = read(transfer, id, false);
            require(POSTED.equals(doc.status) && version.equals(doc.version) && doc.mpsSampleId == null);
            require(doc.warehouseId != null && doc.targetWarehouseId != null);
            warehouses(doc);
            var rows = children(doc.id);
            require(!rows.isEmpty() && rows.stream().allMatch(row -> row.lotId != null && row.quantity != null && row.quantity.signum() > 0));
            verifyStored(transfer, doc, rows);
            if (doc.reservationHoldId != null) {
                require(doc.noticeAllotId == null && doc.allocationOriginId == null && rows.size() == 1
                        && doc.warehouseId.equals(doc.targetWarehouseId));
                var line = rows.getFirst();
                reservations.getObject().requireReservationPreview(doc.reservationHoldId, doc.warehouseId, line.lotId, line.quantity);
            } else {
                transferRights(doc, rows, "reverse", false);
                if (doc.allocationOriginId != null) {
                    require(doc.noticeAllotId == null);
                    RequestUtil.requireOpenRoute("GET /openapi/stock/allocate/{id}");
                    RequestUtil.requireOpenRoute("GET /openapi/customer/{id}");
                    requireAllocationOrigin(doc);
                }
                if (doc.noticeAllotId != null) {
                    require(!doc.warehouseId.equals(doc.targetWarehouseId));
                    notices.getObject().requireAllotPreview(doc.noticeAllotId, doc.warehouseId, doc.targetWarehouseId);
                }
            }
            RequestUtil.verifyCurrentSession();
            return transferImpact(doc, rows.size());
        } catch (BusinessException denied) {
            // 版本失效、状态改变、关联缺失与失权统一处理，禁止转发源单的错误原文。
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无法核对本次调拨，请刷新并检查操作和来源权限");
        }
    }

    /** 结果仅由数据库中的实际关联决定，禁止按两仓名称或仓库主键猜测。 */
    static StockVO.ReverseImpact transferImpact(StockDocument doc, int lines) {
        var after = doc.reservationHoldId == null ? APPROVED : VOID;
        var step = doc.reservationHoldId != null ? "DEMAND_RESTORED"
                : doc.allocationOriginId != null ? "VOID_BEFORE_REOPEN"
                : doc.noticeAllotId != null ? "VOID_BEFORE_REALLOT" : "VOID_TO_RELEASE";
        return new StockVO.ReverseImpact(doc.id.toString(), doc.version, after, lines, step);
    }

    /** 按行判定调拨意图 -> 校验单独动作 -> 同一来源码只查询一次并核对实际批次。 */
    private void transferRights(StockDocument doc, List<StockLine> rows, String action) {
        transferRights(doc, rows, action, true);
    }

    /** 状态命令加锁，调拨冲销影响仅核当前可见的历史批次和操作授权。 */
    private void transferRights(StockDocument doc, List<StockLine> rows, String action, boolean lock) {
        // 反向释放时仍须有原字段和来源范围，但已停用条码不得阻止冲销。
        boolean forward = Set.of("save", "approve", "post").contains(action);
        // 限当前事务使用，不沿用上次扫码时的选项。
        var codes = new HashMap<String, Set<String>>();
        // 按原单升序锁定后再复核实际有效码；反向操作也要求来源范围，允许已停用。
        var scanned = visibleScanLots(rows, lock);
        if (forward && rows.stream().anyMatch(row -> row.scanCode != null)) {
            // 先校验全部声明与已锁批次，再查原始条码，避免逐个条码重复读取仓库和商品范围。
            require(transfer, "scan");
            require(authorized(transfer, "scanCode") && authorized(transfer, "warehouseId") && rows.stream().filter(row -> row.scanCode != null)
                    .allMatch(row -> row.lotId != null && scanned.contains(row.lotId)));
            // 清框和换框必须独立核实，普通码合并为一次授权查询。
            var ordinary = rows.stream().map(StockLine::getScanCode)
                    .filter(code -> code != null && !code.startsWith("框#")).distinct().toList();
            if (!ordinary.isEmpty()) {
                // 预览和单码操作与保存共用后端规则，切勿复用客户端传入的映射。
                inboundByCode(transfer, doc.warehouseId, ordinary).forEach((code, option) ->
                        codes.put(code, Set.of((String) option.get("value"))));
            }
        }
        for (var row : rows) {
            if (row.targetColor != null || row.targetSpec != null) {
                require(transfer, "reclassify");
                require((row.targetColor == null || authorized(transfer, "targetColor"))
                        && (row.targetSpec == null || authorized(transfer, "targetSpec")));
            }
            if (row.colorSeries != null) require(transfer, "color");
            if (Boolean.TRUE.equals(row.releaseTrack)) {
                require(transfer, "reverse".equals(action) ? "restore" : "release");
                require(authorized(transfer, "releaseTrack"));
            }
            if (row.scanCode != null && !forward) require(row.lotId != null && scanned.contains(row.lotId));
            if (row.scanCode != null && forward) {
                // 框内批次允许部分调出，禁用、移框或换批后不能沿用历史扫码结果。
                var ids = row.scanCode.startsWith("框#")
                        ? codes.computeIfAbsent(row.scanCode, key -> transferCodes(doc.warehouseId, key).stream()
                                .map(option -> (String) option.get("value")).collect(Collectors.toSet()))
                        : codes.get(row.scanCode);
                check(ids != null && ids.contains(row.lotId.toString()), "来源码与本仓有效批次不符，请重新扫码");
            }
        }
    }

    /** 验证仓库和必填 -> 锁定来源 -> 再锁批次并写流水，失败整笔回滚。 */
    private void verify(StockKind k, StockDocument doc, List<StockLine> rows, String action) {
        warehouses(doc);
        // 普通保存、导入及扩展列批改共用转单授权，审核与过账按独立操作授权。
        if ("save".equals(action) && requiresTransfer(k, rows)) require(k, "transfer");
        if (Set.of("save", "approve", "post").contains(action)) calculate(k, doc, rows);
        // 复核仓库、客户、商品和批次，先按固定顺序锁档案。
        references.verify(k, doc, rows, action);
        // 先用报工重建真实制单来源，再锁定交接额度。
        if (k == selfin && Set.of("save", "approve", "post").contains(action)) verifyDispatch(doc, rows);
        // 同仓特例和过账均复核实际来源，系统预留重标仍走原专用入口。
        if (k == transfer && doc.reservationHoldId == null) transferRights(doc, rows, action);
        if (k == otherin && rows.stream().anyMatch(row -> row.barcode != null) && "save".equals(action)) {
            require(k, "opening");
            require(authorized(k, "barcode") && authorized(k, "batch"));
        }
        if (k == transfer && doc.reservationHoldId != null) {
            require(doc.noticeAllotId == null && rows.size() == 1 && authorized(k, "lotId") && authorized(k, "quantity")
                    && authorized(k, "warehouseId") && authorized(k, "targetWarehouseId"));
            var line = rows.getFirst();
            // 上游已持有抵扣单和订单锁；人工操作也必须经过同一来源复核。
            reservations.getObject().reservationTransfer(doc.reservationHoldId, doc.warehouseId, line.lotId, line.quantity, action);
        }
        // 客户退货必须按当前已过账销售行的价格重算，客户端不能提交或覆盖派生值。
        if (k == salereturn && Set.of("save", "approve", "post").contains(action)) calculate(k, doc, rows);
        // 再由库存引擎锁定实际批次并核对预占和账面。
        engine.verify(k, doc, rows, action);
        // 此时源批次已锁定，变批权限按真实原批号核对；无权将回滚整笔。
        if (k == transfer && doc.reservationHoldId == null
                && Set.of("save", "approve", "post").contains(action)) {
            for (var row : rows) {
                if (row.rebatch) require(k, "rebatch");
                if (row.targetColor != null) require(references.canSeeDimension(k, row, "targetColor"));
                if (row.targetSpec != null) require(references.canSeeDimension(k, row, "targetSpec"));
            }
        }
        if (rows.stream().anyMatch(row -> row.salesLineId != null)) {
            require(authorized(k, "salesLineId"));
            sales.verify(k, doc, rows, action);
        }
        // 计量基准由库存引擎按来源回填，只有在核对完这些基准后才能决定是否使用合计。
        if (Set.of("save", "approve", "post").contains(action) && !singleUnit(rows)) doc.totalQuantity = null;
    }

    /** 复核会话 -> 新单插入，已有单按版本、原状态和范围更新。 */
    private void persist(StockKind k, StockDocument doc, String previous) {
        RequestUtil.verifyCurrentSession();
        if (previous == null) {
            check(documents.insert(doc) == 1, "创建失败，请刷新重试");
            return;
        }
        // 与实体版本的乐观锁条件共同限制并发写入。
        var q = Wrappers.lambdaUpdate(StockDocument.class).eq(StockDocument::getId, doc.id)
                .eq(StockDocument::getKind, k.name()).eq(StockDocument::getStatus, previous);
        check(documents.update(doc, scopes.update(q, k.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy)) == 1,
                "单据状态、版本或授权已变更，请刷新重试");
    }

    /** 附属结算事务持有原单锁，按相同部门、人员、版本和状态推进原单修订并记录审计。 */
    public void recordSettlement(StockDocument doc, String action) {
        check(StockKind.sale.name().equals(doc.kind) && POSTED.equals(doc.status), "仅已过账原单可办理结算");
        doc.setUpdateTime(null);
        persist(StockKind.sale, doc, doc.status);
        audit.record(doc, action, doc.status);
    }

    /** 计算删除键 -> 分别插入新行、更新原行 -> 以稳定主键同步动态列。 */
    private void persistLines(StockKind k, StockDocument doc, List<StockLine> stored,
                              List<StockLine> rows, List<Long> oldKeys, boolean add) {
        // 空旧键代表新增行，生成新主键后不应误判成已有行。
        var retained = new HashSet<>(oldKeys);
        // 差集只包含当前单头下已核验过权限的删除行。
        var removed = stored.stream().map(StockLine::getId).filter(id -> !retained.contains(id)).toList();
        if (!removed.isEmpty() && (k == sale || k == salereturn)) statements.guardRemoved(k, removed);
        if (!removed.isEmpty()) check(lines.deleteByIds(removed) == removed.size(), "删除明细时版本已变化");
        for (var row : rows) {
            row.documentId = doc.id;
            if (!retained.contains(row.id)) {
                row.version = 0;
                row.deleted = false;
                check(lines.insert(row) == 1, "新建明细失败");
            } else check(lines.updateById(row) == 1, "明细已变化，请刷新");
        }
        design.saveRows(k.resource, doc.id, "lines", rows, oldKeys, rows.stream().map(StockLine::getId).toList(), add);
    }

    /**
     * 销售交付追溯，限定三类来源单据 -> 复核仓库和记录范围 -> 批量投影有权的原单明细。
     * @param k 销售相关库存类别
     * @param ids 销售模块按真实明细关联取得的原单主键
     * @return 当前可见单据和明细，不可见的记录不回填
     */
    public List<StockVO> salesTrace(StockKind k, Collection<Long> ids) {
        // 空集合不允许退化成全量查询。
        require(Set.of(allocate, sale, salereturn).contains(k));
        requirePageQuery(k);
        if (ids == null || ids.isEmpty()) return List.of();
        // 使用原业务投影，避免另行拼装价格和人员字段。
        var docs = documents.selectList(scoped(k, criteria(k).in(StockDocument::getId, ids)
                .orderByDesc(StockDocument::getCreateTime, StockDocument::getId), true));
        return docs.isEmpty() ? List.of() : project(k, docs, true, false);
    }

    /** 已核销售订单中单行的规格与 PO。仅供服务端核对原配货，不构成可写请求。 */
    public record ClosingSource(Long skuId, String po) {}

    /**
     * 同时验证两类库存权限 -> 按当前销售明细的存档键分批回读调拨和配货 -> 仅返回来源完整的组。
     * @param customerId 原销售客户
     * @param version 原销售当前版本
     * @param links 调拨主键到销售明细主键及其原始规格的有序映射
     * @return 同仓库、同客户且双方均可查的结案关联，不含库存余量、价格或他单标识
     */
    public List<SalesClosingTransferVO> salesClosingTransfers(Long customerId, Integer version,
                                                               Map<Long, Map<Long, ClosingSource>> links) {
        // 即使没有存档键也统一校验，避免从授权差异推断结案占用。
        for (var kind : List.of(allocate, transfer)) {
            RequestUtil.requireOpenRoute("GET /openapi/stock/" + kind.name() + "/{id}");
            requirePageQuery(kind);
            require(List.of("number", "status", "lines", "warehouseId", "quantity", "lotId", "skuId", "po")
                    .stream().allMatch(key -> authorized(kind, key)));
        }
        require(authorized(transfer, "targetWarehouseId") && authorized(allocate, "customerId")
                && authorized(allocate, "salesLineId"));
        if (customerId == null || version == null || version < 0 || links.isEmpty()) return List.of();
        var ids = List.copyOf(links.keySet());
        var result = new ArrayList<SalesClosingTransferVO>();
        for (int from = 0; from < ids.size(); from += 20) {
            var page = ids.subList(from, Math.min(from + 20, ids.size()));
            var transfers = closingDocuments(transfer, page);
            var origins = closingDocuments(allocate, transfers.values().stream()
                    .map(value -> value.allocationOriginId).filter(Objects::nonNull).distinct().toList());
            // 先取授权交集，缺任一单据时不再读取下游行和已发数量。
            var matched = page.stream().map(transfers::get).filter(Objects::nonNull)
                    .filter(doc -> doc.allocationOriginId != null
                            && closingPair(customerId, origins.get(doc.allocationOriginId), doc)).toList();
            if (matched.isEmpty()) continue;
            var sources = matched.stream().map(doc -> origins.get(doc.allocationOriginId)).toList();
            var originals = closingDetails(allocate, sources);
            var moved = closingDetails(transfer, matched);
            var keys = originals.values().stream().flatMap(Collection::stream).map(StockLine::getId).toList();
            if (keys.isEmpty()) continue;
            // 与调拨流转一致，按原配货行核对净余量，不按同批次或相同规格归并。
            var shipped = lines.sourceUsed(keys, null).stream()
                    .collect(Collectors.toMap(StockLine::getSourceLineId, StockLine::getQuantity));
            for (var doc : matched) {
                var origin = origins.get(doc.allocationOriginId);
                var salesRows = links.get(doc.id);
                if (!closingRows(salesRows, originals.get(origin.id), moved.get(doc.id), shipped)) continue;
                result.add(new SalesClosingTransferVO(version, salesRows.keySet().stream().map(String::valueOf).toList(),
                        origin.id.toString(), origin.number, origin.version, doc.id.toString(), doc.number,
                        doc.status, doc.version));
            }
        }
        return List.copyOf(result);
    }

    /** 限定类别、人员和双仓范围，以当前可见的主键批量加载真实单头。 */
    private Map<Long, StockDocument> closingDocuments(StockKind kind, List<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        var docs = documents.selectList(scoped(kind, criteria(kind).in(StockDocument::getId, ids), true));
        references.preload(kind, docs, List.of());
        return docs.stream().filter(doc -> kind.name().equals(doc.kind) && ids.contains(doc.id)
                && doc.number != null && !doc.number.isBlank() && doc.version != null && doc.version >= 0
                && doc.warehouseId != null && references.label(kind, "warehouseId", doc.warehouseId) != null)
                .collect(Collectors.toMap(StockDocument::getId, doc -> doc));
    }

    /** 检查双向键、来源客户、仓库和状态。已作废调拨仍保留至销售明细真正恢复。 */
    private boolean closingPair(Long customerId, StockDocument origin, StockDocument doc) {
        return origin != null && CLOSED.equals(origin.status) && doc.id.equals(origin.allocationTransferId)
                && origin.id.equals(doc.allocationOriginId) && doc.noticeAllotId == null && doc.reservationHoldId == null
                && doc.status != null && Set.of(DRAFT, APPROVED, POSTED, VOID).contains(doc.status)
                && customerId.equals(origin.customerId) && references.label(allocate, "customerId", customerId) != null
                && origin.warehouseId.equals(doc.warehouseId) && doc.targetWarehouseId != null
                && !doc.warehouseId.equals(doc.targetWarehouseId)
                && references.label(transfer, "targetWarehouseId", doc.targetWarehouseId) != null;
    }

    /** 复用原库存来源的批量预取和行权限。缺一行就排除整张单据，不能缩小恢复组。 */
    private Map<Long, List<StockLine>> closingDetails(StockKind kind, List<StockDocument> docs) {
        var ids = docs.stream().map(StockDocument::getId).toList();
        var items = lines.selectList(Wrappers.lambdaQuery(StockLine.class).in(StockLine::getDocumentId, ids)
                .orderByAsc(StockLine::getDocumentId, StockLine::getSequence));
        references.preload(kind, docs, items);
        var grouped = items.stream().collect(Collectors.groupingBy(StockLine::getDocumentId));
        var dispatchLabels = new HashMap<Long, Optional<String>>();
        grouped.entrySet().removeIf(entry -> !ids.contains(entry.getKey()) || entry.getValue().stream()
                .anyMatch(row -> row.id == null || row.lotId == null || row.quantity == null
                        || row.quantity.signum() <= 0 || !sourceVisible(kind, row, dispatchLabels)));
        return grouped;
    }

    /** 校验整组销售行、未发完的逐笔原行、规格和批次。已发完行不随余量省略。 */
    static boolean closingRows(Map<Long, ClosingSource> salesRows, List<StockLine> originals,
                               List<StockLine> moved, Map<Long, BigDecimal> shipped) {
        if (salesRows == null || salesRows.isEmpty() || originals == null || moved == null || moved.isEmpty()) return false;
        var sources = new HashSet<Long>();
        var remaining = new HashMap<Long, StockLine>();
        var originalIds = new HashSet<Long>();
        for (var row : originals) {
            if (row.salesLineId == null || !originalIds.add(row.id) || row.sourceLineId != null) return false;
            var source = salesRows.get(row.salesLineId);
            if (source == null || source.skuId() == null || !source.skuId().equals(row.skuId)
                    || source.po() != null && !source.po().equals(row.po)) return false;
            sources.add(row.salesLineId);
            var used = shipped.getOrDefault(row.id, ZERO);
            if (used.signum() < 0 || used.compareTo(row.quantity) > 0) return false;
            if (used.compareTo(row.quantity) < 0) remaining.put(row.id, row);
        }
        if (!sources.equals(salesRows.keySet())) return false;
        // 每条原行至多被使用一次。原批次相同也不允许串换或覆盖未转行。
        for (var row : moved) {
            var original = remaining.remove(row.allocationLineId);
            if (original == null || row.salesLineId != null || row.sourceLineId != null
                    || !original.lotId.equals(row.lotId) || !original.skuId.equals(row.skuId)
                    || !Objects.equals(original.po, row.po)
                    || original.quantity.subtract(shipped.getOrDefault(original.id, ZERO)).compareTo(row.quantity) != 0) {
                return false;
            }
        }
        return remaining.isEmpty();
    }

    /**
     * 销售明细关闭时按原配货批次调拨未发量，整单关闭不调用。
     * 执行流程：锁定授权仓库 -> 排除待出库与混合来源 -> 剔除已发完配货 -> 逐单调拨并按销售行回传关联。
     * @param selected 本次锁定的销售订单行
     * @param direct 直接销售出库单主键，不含配货转出
     * @param allocations 由持久化销售来源反查到的配货单
     * @param warehouse 公司指定的结案接收仓库
     * @return 销售行与本次生成的调拨主键，仅供来源事务存档
     * @throws BusinessException 无权、来源变更或库存不足则整笔回滚
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public Map<Long, List<Long>> closeSalesAllocations(Set<Long> selected, List<Long> direct,
                                                      List<Long> allocations, Long warehouse) {
        // 先取得两类原单的授权仓库，并与调入仓一起按主键顺序锁定。
        var warehouses = new ArrayList<Long>();
        for (var kind : List.of(allocate, sale)) {
            // 销售行可能仅有直销、仅有配货，或尚无任何下游。
            var keys = kind == allocate ? allocations : direct;
            if (keys.isEmpty()) continue;
            // 不能将未授权的下游当成没有占用。
            require(kind, "query");
            require(authorized(kind, "status") && authorized(kind, "salesLineId") && authorized(kind, "warehouseId"));
            var docs = documents.selectList(scoped(kind, criteria(kind).select(StockDocument::getWarehouseId)
                    .in(StockDocument::getId, keys), false));
            require(docs.size() == keys.size());
            // 预读仓库只用于锁序，后续仍重新锁单核验。
            warehouses.addAll(docs.stream().map(StockDocument::getWarehouseId).toList());
        }
        if (warehouses.isEmpty()) return Map.of();
        // 直销无法随配货转调拨，未过账时要求先办理，包括已建立装箱计划的草稿。
        if (!allocations.isEmpty()) warehouses.add(warehouse);
        references.lockDistributionWarehouses(warehouses);
        if (!direct.isEmpty()) {
            for (var doc : lockDocuments(sale, direct, null)) {
                // 不可借明细结案绕过原出库单审批和装箱流程。
                verifyStored(sale, doc, children(doc.id));
                check(POSTED.equals(doc.status), "请先完成或作废关联的直接销售出库单");
            }
        }
        if (allocations.isEmpty()) return Map.of();
        // 每张配货单独立生成调拨，跨仓同规格也不合并来源。
        var versions = new ArrayList<Transition>();
        var sources = new LinkedHashMap<Long, Set<Long>>();
        require(authorized(allocate, "quantity") && authorized(allocate, "lotId"));
        for (var doc : lockDocuments(allocate, allocations, null)) {
            // 已由人工关闭的配货不归本次恢复操作所有。
            if (CLOSED.equals(doc.status)) continue;
            var rows = children(doc.id);
            verifyStored(allocate, doc, rows);
            check(POSTED.equals(doc.status), "请先完成或作废待处理的配货单");
            check(!lines.pendingSale(doc.id), "请先完成或作废配货关联的销售出库单");
            // 同一原行多次发货的累计值须逐行核对，不能按 SKU 或批次相互抵减。
            var shipped = lines.sourceUsed(rows.stream().map(StockLine::getId).toList(), null).stream()
                    .collect(Collectors.toMap(StockLine::getSourceLineId, StockLine::getQuantity));
            var linked = closingSources(rows, selected, shipped);
            if (linked.isEmpty()) continue;
            // 保存原版本。跨仓调拨沿用已授权的批量入口及其数量限制。
            versions.add(new Transition(doc.id, doc.version));
            sources.put(doc.id, linked);
        }
        if (versions.isEmpty()) return Map.of();
        // 开放应用需要配货跨仓调拨及其全部派生入口的授权。
        RequestUtil.requireOpenRoute("POST /openapi/stock/allocate/transfers");
        dispatch(DispatchMode.relocate, new Dispatch(versions, null, warehouse, null));
        // 反读持久化的原单关系，不以结果顺序、目标仓或数量推断归属。
        var result = new HashMap<Long, List<Long>>();
        for (var entry : sources.entrySet()) {
            var origin = read(allocate, entry.getKey(), false);
            check(CLOSED.equals(origin.status) && origin.allocationTransferId != null, "配货调拨关联创建失败");
            for (var line : entry.getValue()) {
                // 一个销售行可以跨多张配货单，恢复时必须全部处理。
                result.computeIfAbsent(line, key -> new ArrayList<>()).add(origin.allocationTransferId);
            }
        }
        return result;
    }

    /** 逐行扣除已发数 -> 已发完不再调拨 -> 有余量时要求整张配货均属于本次选择。 */
    static Set<Long> closingSources(List<StockLine> rows, Set<Long> selected, Map<Long, BigDecimal> shipped) {
        // 先核对全部行，不得因首行还有余量而漏掉其他超发。
        boolean remaining = false;
        for (var row : rows) {
            // 以原配货行核量，保留高精度件数。
            int comparison = row.quantity.compareTo(shipped.getOrDefault(row.id, ZERO));
            check(comparison >= 0, "配货已发数量异常，请核对原销售行");
            remaining |= comparison > 0;
        }
        if (!remaining) return Set.of();
        // 配货关闭和恢复均按整单执行，不能波及其他销售订单或未选择的明细。
        check(rows.stream().allMatch(row -> row.salesLineId != null && selected.contains(row.salesLineId)),
                "配货单包含未选明细，请一并选择或先单独处理配货");
        return rows.stream().map(StockLine::getSalesLineId).collect(Collectors.toSet());
    }

    /**
     * 仅恢复本次结案产生的配货调拨，不随公司开关变化丢失逆向路径。
     * 执行流程：锁定原调拨 -> 核对双向关联及全组销售行 -> 作废未处理草稿或确认已作废 -> 重新占用原配货。
     * @param links 调拨主键及本次恢复涉及的销售行键
     * @throws BusinessException 已人工处理、仅局部恢复、无权或批次不足时回滚
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void restoreSalesAllocations(Map<Long, Set<Long>> links) {
        // 不允许单独的销售恢复权替代库存操作范围或外部应用授权。
        RequestUtil.requireOpenRoute("POST /openapi/stock/allocate/transitions/reopen");
        require(allocate, "reopen");
        require(transfer, "query");
        require(authorized(transfer, "status") && authorized(transfer, "warehouseId")
                && authorized(transfer, "targetWarehouseId") && authorized(allocate, "salesLineId"));
        // 调拨同时包含调入和调出仓，先按原库存顺序锁齐两端仓库。
        for (var doc : lockDocuments(transfer, links.keySet(), null)) {
            // 不接受普通调拨，也不能通过单号相似或其他销售行进行恢复。
            check(doc.allocationOriginId != null, "结案调拨缺少原配货，请核对来源");
            var origin = lockDocuments(allocate, List.of(doc.allocationOriginId), null).getFirst();
            check(CLOSED.equals(origin.status) && doc.id.equals(origin.allocationTransferId), "结案调拨与原配货不一致");
            var rows = children(origin.id);
            verifyStored(allocate, origin, rows);
            // 要求全部原销售行同时恢复，防止同张配货的一部分仍处于关闭状态。
            check(links.get(doc.id).equals(rows.stream().map(StockLine::getSalesLineId).collect(Collectors.toSet())),
                    "请同时恢复同一张配货单关联的全部销售明细");
            if (!VOID.equals(doc.status)) {
                // 已审核或已过账的调拨须由库存人员先冲销、作废，禁止静默改写实存。
                check(DRAFT.equals(doc.status) && Integer.valueOf(0).equals(doc.version), "请先冲销并作废已处理的结案调拨");
                RequestUtil.requireOpenRoute("POST /openapi/stock/transfer/transitions/void");
                transition(transfer, "void", new Transition(doc.id, doc.version));
            }
            // 原配货恢复会再次核验额度、批次可用和仓库权限，失败则作废一并回滚。
            transition(allocate, "reopen", new Transition(origin.id, origin.version));
        }
    }

    /** 源字段、实际仓库和来源范围取交集；原件编辑与配比编辑分别授权。 */
    private void ratioAccess(boolean editing) {
        require(allocate, "query");
        require(List.of("ratios", "number", "status", "warehouseId", "customerId", "lines", "lotId", "quantity",
                "styleId", "color", "size", "unit").stream().allMatch(key -> authorized(allocate, key)));
        if (editing) {
            require(allocate, "ratio");
            require(allocate, "update");
            require(fields.canEdit(allocate.resource, "ratios"));
        }
    }

    /** 全行来源复核，任何一条缺少当前真实批次、单据、销售明细或规格的权限，整张拒绝。 */
    private void verifyRatioSource(StockDocument doc, List<StockLine> rows) {
        // 普通配货不受专用配比规则影响，进入配比功能才要求能看整张数量与色码。
        ratioAccess(false);
        verifyStored(allocate, doc, rows);
        require(references.label(allocate, "warehouseId", doc.warehouseId) != null
                && references.label(allocate, "customerId", doc.customerId) != null);
        for (var row : rows) {
            require(row.styleId != null && references.label(allocate, "styleId", row.styleId) != null
                    && references.label(allocate, "lotId", row.lotId) != null);
            require(List.of("color", "size", "unit").stream().allMatch(key -> references.canSeeDimension(allocate, row, key)));
            if (row.po != null) require(authorized(allocate, "po") && references.canSeeDimension(allocate, row, "po"));
            if (row.skuId != null) require(authorized(allocate, "skuId") && references.canSeeDimension(allocate, row, "skuId"));
            if (row.salesLineId != null) require(authorized(allocate, "salesLineId"));
        }
    }

    /**
     * 查询本人可操作的一张配货单及其配比。整单采用一致读，避免响应拼接不同修订的单头和行。
     * @param id 配货单主键
     * @return 原行身份、版本、显示标签、全部件数与方案
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StockRatioVO ratios(Long id) {
        RequestUtil.requireOpenRoute("GET /openapi/stock/allocate/{id}");
        ratioAccess(false);
        var doc = read(allocate, id, false);
        var rows = children(doc.id);
        verifyRatioSource(doc, rows);
        var groups = allocationRatios.current(doc);
        if (!groups.isEmpty()) StockRatios.batches(doc, rows, groups, false);
        // 单头和明细都只输出该操作需使用、且已复核过来源的字段。绝不返回原明细实体。
        var sources = rows.stream().map(row -> {
            // 销售订单的引用列只认原展示索引，未命中或开放入口绝不用库存行键代替销售主单键。
            var salesLine = visible(allocate, row, List.of("salesLineId"), true, null);
            StockReferences.displayHeads(allocate, salesLine);
            return new StockRatioVO.Source(row.id, row.version, row.styleId,
                    references.label(allocate, "styleId", row.styleId), references.label(allocate, "skuId", row.skuId),
                    references.label(allocate, "lotId", row.lotId), (String) salesLine.get("salesLineName"),
                    (String) salesLine.get("salesOrderId"), row.po, row.color, row.size, row.unit,
                    row.quantity.stripTrailingZeros().toPlainString());
        }).toList();
        RequestUtil.verifyCurrentSession();
        return new StockRatioVO(doc.id, doc.version, doc.number, doc.status,
                doc.warehouseId, references.label(allocate, "warehouseId", doc.warehouseId),
                doc.customerId, references.label(allocate, "customerId", doc.customerId), sources, groups);
    }

    /**
     * 在锁仓及原单后替换全部分组，允许草稿暂留未配件数。只有明确清空才移除最后一组。
     * @param input 原单版本、清空标志与有序分组
     * @return 已推进版本的原配货主键
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String replaceRatios(StockRatioDTO input) {
        RequestUtil.requireOpenRoute("GET /openapi/stock/allocate/{id}/ratios");
        RequestUtil.requireOpenRoute("GET /openapi/stock/allocate/{id}");
        RequestUtil.requireOpenRoute("PUT /openapi/stock/allocate");
        ratioAccess(true);
        check(input.clear() != null && input.groups() != null && input.clear() == input.groups().isEmpty(),
                "请提供配比明细或明确清空原方案");
        var doc = lockDocuments(allocate, List.of(input.id()), null).getFirst();
        RequestUtil.verifyCurrentSession();
        ratioAccess(true);
        check(DRAFT.equals(doc.status) && Objects.equals(input.version(), doc.version), "仅能编辑当前版本的配货草稿");
        warehouses(doc);
        var rows = children(doc.id);
        verifyRatioSource(doc, rows);
        var before = allocationRatios.current(doc);
        if (input.clear()) {
            check(!before.isEmpty(), "没有已保存的配比，请刷新");
        } else {
            // 业务原行不得通过名称或同色汇总匹配，且不修改原行数量与预占。
            StockRatios.batches(doc, rows, input.groups(), false);
        }
        doc.setUpdateTime(null);
        persist(allocate, doc, DRAFT);
        allocationRatios.replace(doc, before, input.groups());
        audit.record(doc, input.clear() ? "clearRatio" : "ratio", DRAFT);
        return doc.id.toString();
    }

    /** 保留历史方案的单据只在审核、恢复与重新过账时逐行核量。撤销、冲销和作废仍按原逆向规则处理。 */
    private void verifySavedRatios(StockDocument doc, List<StockLine> rows) {
        var groups = allocationRatios.current(doc);
        if (groups.isEmpty()) return;
        require(authorized(allocate, "ratios"));
        RequestUtil.requireOpenRoute("GET /openapi/stock/allocate/{id}/ratios");
        verifyRatioSource(doc, rows);
        StockRatios.batches(doc, rows, groups, true);
    }

    /**
     * 独立地按已保存的配货配比转出，不能临时改分组、合并原单或改变颜色与批次。
     * @param source 一张已过账的配货单及其当前版本
     * @return 每箱出库草稿的主键
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> dispatchRatios(StockRatioDTO.Source source) {
        RequestUtil.requireOpenRoute("GET /openapi/stock/allocate/{id}/ratios");
        RequestUtil.requireOpenRoute("GET /openapi/stock/allocate/{id}");
        RequestUtil.requireOpenRoute("POST /openapi/stock/allocate/packages");
        require(allocate, "ratioDispatch");
        ratioAccess(false);
        var origin = new Transition(source.id(), source.version());
        return dispatch(DispatchMode.pack, new Dispatch(List.of(origin), null, null, null), true);
    }

    /** 服务端入口绑定配货业务动作及操作权限后缀。 */
    public enum DispatchMode { ship, pack, relocate }

    /** 出库独立确认动作，操作名同时用于权限和审计。 */
    public enum Review { priceReview, undoPriceReview, financeReview, undoFinanceReview, receive, undoReceive }

    /**
     * 逐一检查版本清单 -> 预锁跨仓目标 -> 收敛原单操作范围并排序锁单。
     * @param kind 来源业务
     * @param input 仅接收选中版本，重复、范围不符或失效整批拒绝
     * @return 已锁定且版本一致的单据
     */
    private List<StockDocument> dispatchSources(StockKind kind, Dispatch input) {
        // 调拨和配货共用原单去重规则，锁定时由数据库按主键升序读取。
        var versions = dispatchVersions(input.documents());
        if (input.targetWarehouseId() != null) {
            // 两仓同时按主键升序锁定，避免相向调拨各持一仓。
            var sources = documents.selectList(scoped(kind, criteria(kind).select(StockDocument::getWarehouseId)
                    .in(StockDocument::getId, versions.keySet()), false));
            require(sources.size() == versions.size());
            var warehouses = new ArrayList<>(sources.stream().map(StockDocument::getWarehouseId).toList());
            // 拒绝源、目标同仓及非操作范围。
            check(!warehouses.contains(input.targetWarehouseId()), "调入仓与原配货仓必须不同");
            warehouses.add(input.targetWarehouseId());
            references.lockDistributionWarehouses(warehouses);
        }
        // 锁后重读，禁止沿用界面显示期间已变动的数据。
        var locked = lockDocuments(kind, versions.keySet(), null);
        for (var doc : locked) {
            check(Objects.equals(versions.get(doc.id), doc.version), "所选单据版本已变化，请刷新后重新勾选");
            warehouses(doc);
            // 批量收货等操作不经过普通编辑，必须单独复核客户数据范围。
            require(references.label(kind, "customerId", doc.customerId) != null);
        }
        return locked;
    }

    /**
     * 核对合箱动作 -> 未启用时各单自成一组，启用时按锁定后的仓库与客户核验全部原单 -> 返回转出分组。
     * @param sources 已按主键升序锁定并复核过操作范围及版本的配货单
     * @param combine 仅按箱允许显式请求多张配货单共用箱容
     * @return 一张出库单只能来自同组配货，缺少归属字段或跨组时拒绝
     */
    static List<List<StockDocument>> shipmentGroups(List<StockDocument> sources, Boolean combine) {
        // 历史请求保持逐单分箱，不能因勾选多张就自动合并客户收货。
        if (!Boolean.TRUE.equals(combine)) return sources.stream().map(List::of).toList();
        // 出库单的单头只有一个仓库和客户，合箱前逐个核对主键，不按显示名称匹配。
        check(sources.size() >= 2, "合箱请至少选择两张配货单");
        // 锁定顺序中的第一张仅提供已核对一致的仓库与客户。
        var first = sources.getFirst();
        // 批次、订单价及数量仍须逐个原行保留。
        check(first.warehouseId != null && first.customerId != null && sources.stream().allMatch(source ->
                first.warehouseId.equals(source.warehouseId) && first.customerId.equals(source.customerId)),
                "合箱请仅选择同一仓库、同一客户的配货单");
        return List.of(sources);
    }

    /**
     * 锁定配货 -> 重算剩余并校验来源 -> 按单或按箱转出，跨仓时改为关闭并建调拨。
     * @param mode 已固定的操作
     * @param input 批量版本、箱容或调入仓位
     * @return 新草稿主键，任一字段、占用或动态校验失败整批回滚
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> dispatch(DispatchMode mode, Dispatch input) {
        // 历史按箱转出仍只认统一箱容，不自动改用已保存的配比。
        return dispatch(mode, input, false);
    }

    /** 显式按配比沿用原配货转出事务，复核原单、销售价格、目标字段、动态必填和已有占用。 */
    private List<String> dispatch(DispatchMode mode, Dispatch input, boolean byRatio) {
        // 应用白名单逐项复核，必须在任何原单加锁、关闭或转单之前全部通过。
        if (mode == DispatchMode.relocate) {
            // 调拨会释放原配货并新建调拨，两项外部授权缺一不可。
            RequestUtil.requireOpenRoute("POST /openapi/stock/allocate/transitions/close");
            RequestUtil.requireOpenRoute("POST /openapi/stock/transfer");
        } else {
            // 按箱和批量发货都生成销售出库草稿。
            RequestUtil.requireOpenRoute("POST /openapi/stock/sale");
        }
        // 所有入口先审核操作与来源字段，不接受与目标不符的多余参数。
        require(allocate, mode.name());
        require(List.of("status", "warehouseId", "customerId", "lines", "quantity", "lotId")
                .stream().allMatch(key -> authorized(allocate, key)));
        check(!byRatio || mode == DispatchMode.pack && input.documents().size() == 1 && input.combineAllocations() == null,
                "按配比转出只支持单张配货，不可合箱");
        check((mode == DispatchMode.pack && !byRatio) == (input.capacity() != null)
                && (mode == DispatchMode.pack || input.combineAllocations() == null)
                && (mode == DispatchMode.relocate) == (input.targetWarehouseId() != null)
                && (mode == DispatchMode.relocate || input.targetBinId() == null), "请按操作核对箱容、合箱、调入仓和库位");
        if (mode == DispatchMode.relocate) {
            // 关闭和新建调拨分别授权，锁定之前检查传入目标仓和库位写权。
            require(allocate, "close");
            require(transfer, "add");
            require(authorized(transfer, "targetWarehouseId") && fields.canEdit(transfer.resource + "Create", "targetWarehouseId"));
            if (input.targetBinId() != null) require(authorized(transfer, "targetBinId")
                    && fields.canEdit(transfer.resource + "Create", "targetBinId"));
        } else {
            // 读取销售可转余量须有目标单据数量、来源和余量查看权。
            require(sale, "transfer");
            require(sale, "add");
            require(authorized(sale, "quantity") && authorized(sale, "sourceLineId") && authorized(sale, "available"));
        }
        // 先锁齐全部原单，显式合箱时同一批次的多条配货行仍分别计量。
        var results = new ArrayList<String>();
        for (var group : shipmentGroups(dispatchSources(allocate, input), input.combineAllocations())) {
            // 每组的仓库、客户已校验一致，跨仓调拨仅允许单张来源。
            var doc = group.getFirst();
            // 保持配货单主键及单内行序，分箱结果不能依赖前端勾选顺序。
            var rows = new ArrayList<StockLine>();
            // 所有有效下游占用按原行键记录，不能按同批次相抵。
            var used = new HashMap<Long, BigDecimal>();
            for (var source : group) {
                // 合箱也要求每张配货均已过账，且每行仍满足来源范围。
                check(POSTED.equals(source.status), "请选择已过账配货单");
                // 按已授权单头读取其锁定明细。
                var items = children(source.id);
                // 禁止跨单混入无权访问的销售订单、制单或成品批次。
                verifyStored(allocate, source, items);
                // 有效草稿、已审及已过账下游均计入占用，作废或删除后才释放。
                var occupied = lines.sourceUsed(items.stream().map(StockLine::getId).toList(), null).stream()
                        .collect(Collectors.toMap(StockLine::getSourceLineId, StockLine::getQuantity));
                if (mode == DispatchMode.pack) {
                    // 仅待装箱原行参与分组及单位合计，已转完的行不计入。
                    require(authorized(allocate, "styleId") && authorized(allocate, "color") && authorized(allocate, "unit")
                            && items.stream().filter(row -> row.quantity.compareTo(occupied.getOrDefault(row.id, ZERO)) > 0)
                            .allMatch(row -> references.canSeeDimension(allocate, row, "color")
                                    && references.canSeeDimension(allocate, row, "unit")));
                }
                // 合箱时不能让其他单的可转量掩盖一张已全部转出的配货单。
                if (group.size() > 1) dispatchBatches(items, occupied, null);
                // 跨单保留全部原行，供销售单复核来源、可用量及历史价。
                rows.addAll(items);
                used.putAll(occupied);
            }
            // 不改写来源实体，分箱结果仅保留原行键及高精度数量。
            List<Map<Long, BigDecimal>> batches;
            if (byRatio) {
                // 只接受整张未被任何有效出库占用的原单。作废或删除全部旧出库后才允许按当前版本重新办理。
                RequestUtil.verifyCurrentSession();
                require(allocate, "ratioDispatch");
                verifyRatioSource(doc, rows);
                check(used.isEmpty(), "配货已有有效出库占用，请核对下游或按原有余量方式转出");
                batches = StockRatios.batches(doc, rows, allocationRatios.current(doc), true);
            } else {
                batches = dispatchBatches(rows, used, input.capacity());
            }
            check(results.size() + batches.size() <= MAX_DISPATCH, "一次最多生成 100 张草稿，请分批操作");
            if (mode == DispatchMode.relocate) {
                // 原关闭会排除尚未过账的出库单。关闭、匹配及调拨任一步失败均回滚。
                transition(allocate, "close", new Transition(doc.id, doc.version));
                results.add(relocate(doc, rows, batches.getFirst(), input));
            } else {
                // 绑定销售订单时从原单读取历史价，不使用新客户价或客户端报价。
                var salesLines = rows.stream().map(StockLine::getSalesLineId).filter(Objects::nonNull).distinct().toList();
                if (!salesLines.isEmpty()) require(authorized(allocate, "salesLineId") && authorized(sale, "price")
                        && fields.canEdit(sale.resource + "Create", "price"));
                var prices = salesLines.isEmpty() ? Map.<Long, BigDecimal>of() : sales.prices(salesLines);
                // 按箱逐张保存，同一来源行的后续箱需重新核对先前草稿的占用。
                for (var batch : batches) results.add(createShipment(doc, rows, batch, prices));
                for (var source : group) {
                    // 每张原单独立递增版本，任一失败撤回全批出库草稿。
                    source.setUpdateTime(null);
                    persist(allocate, source, POSTED);
                    // 合箱后所有来源单都能查到此次转出。
                    var action = byRatio ? "ratioDispatch" : mode == DispatchMode.pack ? "shipByBox" : mode.name();
                    audit.record(source, action, POSTED);
                }
            }
        }
        return results;
    }

    /**
     * 使用原行顺序计算净余量 -> 单色优先分满箱 -> 各组余件按原序合并尾包。
     * @param rows 同一出库分组的配货原行
     * @param used 已被有效销售单使用的原行数量
     * @param capacity 空为整单转出，按箱时要求正整数
     * @return 各箱按原行主键定位的数量，禁止越量或空单
     */
    static List<Map<Long, BigDecimal>> dispatchBatches(List<StockLine> rows, Map<Long, BigDecimal> used, Integer capacity) {
        // 来源同一色码可能分多个批次，始终保留每个真实行键。
        var remaining = new LinkedHashMap<Long, BigDecimal>();
        for (var row : rows) {
            // 不能以总量相抵掩盖个别行超发。
            var quantity = row.quantity.subtract(used.getOrDefault(row.id, ZERO));
            check(quantity.signum() >= 0, "原配货行已超量，请核查有效出库单");
            if (quantity.signum() > 0) remaining.put(row.id, quantity);
        }
        check(!remaining.isEmpty(), "配货余量已全部转出");
        if (capacity == null) return List.of(remaining);
        // 箱容按同一单位计算，跨款尾包不能把一套和一件算作两件。
        var packingRows = rows.stream().filter(row -> remaining.containsKey(row.id)).toList();
        check(singleUnit(packingRows), "按箱转出的剩余配货行必须有相同的计量单位，请分批操作");
        // 先限制总件数，防止极小箱容触发无界循环。
        var limit = BigDecimal.valueOf(capacity);
        check(capacity > 0 && remaining.values().stream().reduce(ZERO, BigDecimal::add)
                .compareTo(limit.multiply(BigDecimal.valueOf(MAX_DISPATCH))) <= 0, "请核对每箱件数，最多拆成 100 箱");
        // 同款、同色跨尺码装箱，不能把无色资料推定为同色。
        var colors = new LinkedHashMap<List<Object>, List<StockLine>>();
        for (var row : packingRows) {
            check(row.styleId != null && row.color != null && !row.color.isBlank()
                    && remaining.get(row.id).stripTrailingZeros().scale() <= 0, "按箱转出需要明确的款号、颜色及整件余量");
            colors.computeIfAbsent(List.of(row.styleId, row.color), ignored -> new ArrayList<>()).add(row);
        }
        // 先分各色满箱，再合并各色不足整箱的余件。
        var result = new ArrayList<Map<Long, BigDecimal>>();
        var tail = new LinkedHashMap<Long, BigDecimal>();
        for (var group : colors.values()) {
            // 每组从空箱开始，未装满的行保留原键转入尾包。
            var partial = new LinkedHashMap<Long, BigDecimal>();
            for (var row : group) fillBox(result, partial, limit, row.id, remaining.get(row.id));
            tail.putAll(partial);
        }
        // 尾包仍遵守同一箱容，允许最后一箱不足。
        var last = new LinkedHashMap<Long, BigDecimal>();
        tail.forEach((id, quantity) -> fillBox(result, last, limit, id, quantity));
        if (!last.isEmpty()) result.add(last);
        return result;
    }

    /** 取当前箱可装数 -> 装入原行剩余件数 -> 满箱固定一份独立明细，继续装下一箱。 */
    private static void fillBox(List<Map<Long, BigDecimal>> result, Map<Long, BigDecimal> current,
                                BigDecimal capacity, Long id, BigDecimal quantity) {
        while (quantity.signum() > 0) {
            // 跨单合箱可能超过单张出库明细上限，继续汇总前拒绝超长箱。
            check(current.size() < StockUpdateDTO.MAX_LINES, "单箱超过 500 条配货明细，请减小箱容或分批转出");
            // 使用十进制计算余量，避免跨箱累计误差。
            var free = capacity.subtract(current.values().stream().reduce(ZERO, BigDecimal::add));
            var picked = free.min(quantity);
            current.put(id, picked);
            quantity = quantity.subtract(picked);
            if (free.compareTo(picked) == 0) {
                // 固定当前箱与原行的对应关系，再清空可复用缓冲。
                result.add(Map.copyOf(current));
                current.clear();
            }
        }
    }

    /** 读取原行净余量 -> 逐条核对调拨的来源、批次和数量 -> 拒绝重复行或遗漏。 */
    static void verifyAllocationLines(List<StockLine> source, List<StockLine> transferred, Map<Long, BigDecimal> used) {
        // 关闭时有未过账销售会被拒绝，原单不能再发货或冲销原销售。
        var remaining = dispatchBatches(source, used, null).getFirst();
        // 同一原批次可能存在两条配货行，逐一对照实际主键。
        var lots = source.stream().collect(Collectors.toMap(StockLine::getId, StockLine::getLotId));
        for (var item : transferred) {
            // 每次只消耗一个真实键，重复使用的键会缺失。
            var expected = remaining.remove(item.allocationLineId);
            check(expected != null && expected.compareTo(item.quantity) == 0
                    && Objects.equals(lots.get(item.allocationLineId), item.lotId), "调拨原行、批次或原配货余量已变化");
        }
        check(remaining.isEmpty(), "调拨行未覆盖全部原配货余量");
    }

    /** 指定目标库位或按原库位唯一匹配 -> 绑定已关闭配货单 -> 生成不可改写的调拨草稿。 */
    private String relocate(StockDocument doc, List<StockLine> rows, Map<Long, BigDecimal> batch, Dispatch input) {
        // 已发完的行不参与库位匹配。
        var remaining = rows.stream().filter(row -> batch.containsKey(row.id)).toList();
        var bins = input.targetBinId() == null ? references.matchAllocationBins(doc, remaining, input.targetWarehouseId())
                : Map.<Long, Long>of();
        // 调拨沿用原库、原批次和剩余量，重新核验调入仓和目标库位。
        var draft = new StockUpdateDTO();
        draft.setAllocationOriginId(doc.id);
        draft.put("date", DateUtil.today().toString());
        draft.put("warehouseId", doc.warehouseId.toString());
        draft.put("targetWarehouseId", input.targetWarehouseId().toString());
        draft.setLines(new ArrayList<>());
        for (var row : remaining) {
            // 未指定库位且原批次无库位时保留空值。
            var bin = input.targetBinId() != null || row.binId == null ? input.targetBinId() : bins.get(row.binId);
            var item = new StockUpdateDTO.Item();
            // 同一批次可能存在多条配货行，不使用行号或批次反推来源。
            item.setAllocationLineId(row.id);
            item.put("lotId", row.lotId.toString());
            item.put("quantity", batch.get(row.id).toPlainString());
            if (bin != null) item.put("targetBinId", bin.toString());
            draft.getLines().add(item);
        }
        // 与普通调拨共用仓库、锁期、来源和动态列校验。
        var target = save(transfer, draft, true);
        // 锁后重读关闭版本，在原单唯一位置绑定目标，反向核查只读两张单据主键。
        var closed = read(allocate, doc.id, false);
        check(CLOSED.equals(closed.status) && closed.allocationTransferId == null, "原配货已调拨，请刷新");
        closed.allocationTransferId = Long.valueOf(target);
        closed.setUpdateTime(null);
        persist(allocate, closed, CLOSED);
        audit.record(closed, DispatchMode.relocate.name(), CLOSED);
        return target;
    }

    /** 按箱内原行绑定配货 -> 带入销售价和实发数 -> 共用原销售出库建单和审计。 */
    private String createShipment(StockDocument doc, List<StockLine> rows, Map<Long, BigDecimal> batch,
                                  Map<Long, BigDecimal> prices) {
        // 未关联销售订单时不猜测价格，草稿允许业务人员核价。
        var draft = new StockUpdateDTO();
        draft.put("date", DateUtil.today().toString());
        draft.put("warehouseId", doc.warehouseId.toString());
        draft.put("customerId", doc.customerId.toString());
        draft.setLines(new ArrayList<>());
        for (var row : rows) {
            if (!batch.containsKey(row.id)) continue;
            // 通过配货行继承原销售订单关系，不能重复关联销售行占量。
            var item = new StockUpdateDTO.Item();
            item.put("sourceLineId", row.id.toString());
            item.put("lotId", row.lotId.toString());
            item.put("quantity", batch.get(row.id).toPlainString());
            if (row.salesLineId != null) {
                check(prices.get(row.salesLineId) != null, "原销售订单缺少单价，请先核价");
                item.put("price", prices.get(row.salesLineId).toPlainString());
            }
            draft.getLines().add(item);
        }
        // 普通来源校验会再次持锁核量及客户、仓库归属。
        return save(sale, draft, true);
    }

    /**
     * 确认销售动作 -> 核原单和财务引用 -> 独立更新并登记事务审计。
     * @param review 指定动作，撤销不会隐式撤回其他确认
     * @param input 所选单据与版本
     * @return 原单主键，任一单据不符整批回滚
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> review(Review review, Dispatch input) {
        // 收货不依赖价格权限，审核和反审核均需能看到对应原价和金额。
        require(sale, review.name());
        check(input.capacity() == null && input.targetWarehouseId() == null && input.targetBinId() == null
                        && input.combineAllocations() == null,
                "出库确认不接受配货参数");
        require(List.of("status", "warehouseId", "customerId", "lotId", "lines", "quantity")
                .stream().allMatch(key -> authorized(sale, key)));
        if (review == Review.receive || review == Review.undoReceive) {
            require(authorized(sale, "received"));
        } else {
            require(List.of("priceApproved", "financeApproved", "price", "amount", "totalAmount")
                    .stream().allMatch(key -> authorized(sale, key)));
        }
        // 逐笔重读，全批共享同一事务，所有成功事件只在提交后发布。
        var result = new ArrayList<String>();
        for (var doc : dispatchSources(sale, input)) {
            // 主单数据范围已锁定，另复核销售行以及配货、制单和成品来源。
            var rows = children(doc.id);
            verifyStored(sale, doc, rows);
            if (review == Review.undoFinanceReview || review == Review.undoPriceReview) {
                // 对账及结算持有价格时禁止撤销。
                statements.guardStock(doc, false);
            }
            // 校验确定的原状态和动作顺序，整单以版本作为更新条件。
            applyReview(doc, rows, review);
            doc.setUpdateTime(null);
            persist(sale, doc, doc.status);
            audit.record(doc, review.name(), doc.status);
            result.add(doc.id.toString());
        }
        return result;
    }

    /** 限制原状态 -> 按动作检查审价与财审顺序或过账收货 -> 只修改本动作对应的一个标记。 */
    static void applyReview(StockDocument doc, List<StockLine> rows, Review review) {
        // 不将草稿、作废记录或非销售单视为已审出库。
        check(sale.name().equals(doc.kind) && (APPROVED.equals(doc.status) || POSTED.equals(doc.status)),
                "请先审核销售出库单");
        // 历史单据未确认时按未勾选处理。
        boolean priced = Boolean.TRUE.equals(doc.priceApproved);
        boolean financed = Boolean.TRUE.equals(doc.financeApproved);
        boolean collected = Boolean.TRUE.equals(doc.received);
        switch (review) {
            case priceReview -> {
                check(!priced && !financed, "出库单已审价");
                // 单价为零是有效值，不允许将空价代为零。
                check(!rows.isEmpty() && doc.totalAmount != null && rows.stream()
                        .allMatch(row -> row.price != null && row.amount != null), "请先核对每行单价和金额");
                doc.priceApproved = true;
            }
            case undoPriceReview -> {
                check(priced && !financed, "仅已审价、未财审的出库单允许撤销审价");
                doc.priceApproved = false;
            }
            case financeReview -> {
                check(priced && !financed, "请核对审价与财审状态");
                doc.financeApproved = true;
            }
            case undoFinanceReview -> {
                check(financed, "仅已财审出库单允许撤销财审");
                doc.financeApproved = false;
            }
            case receive, undoReceive -> {
                // 仅对实际过账出库作确认，撤销不直接改动出库数量和流水。
                check(POSTED.equals(doc.status) && collected == (review == Review.undoReceive), "请核对过账及收货状态");
                doc.received = !collected;
            }
        }
    }

    /** 取得建档部门 -> 检查单据的组织范围 -> 初始化草稿和版本。 */
    private StockDocument init(StockKind k) {
        // 建档部门来自当前账号，不能从请求中传入。
        var doc = new StockDocument();
        doc.departmentId = RequestUtil.getRequestUser().getDepartmentId();
        check(doc.departmentId != null, "请先配置建档部门");
        // 拒绝无范围账号和不含本人部门的部门范围。
        var scope = resolver.resolve(k.scope);
        require(switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || Objects.equals(doc.departmentId, scope.departmentId());
            case DEPARTMENTS -> scope.departmentIds().contains(doc.departmentId);
            default -> false;
        });
        doc.kind = k.name();
        doc.status = DRAFT;
        doc.version = 0;
        doc.deleted = false;
        return doc;
    }

    /** 锁定已有草稿或分配新键 -> 合并授权字段并核量 -> 保存头行和扩展 -> 提交后审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String save(StockKind k, StockUpdateDTO input, boolean add) {
        return save(k, input, add, null, null);
    }

    /** 只允许由已锁定通知生成调拨，普通新增与修改请求均不能传入通知键。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String createNoticeTransfer(StockUpdateDTO input, Long noticeId) {
        check(noticeId != null && noticeId > 0, "领料通知无效");
        return save(transfer, input, true, doc -> doc.noticeAllotId = noticeId, null);
    }

    /** 只能在已建立目标库存抵扣草稿的事务内生成同仓归属调拨，不接收外部关联字段。 */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY, rollbackFor = Exception.class)
    public String createReservationTransfer(StockUpdateDTO input, Long holdId) {
        require(holdId != null && holdId > 0);
        return save(transfer, input, true, doc -> doc.reservationHoldId = holdId, null);
    }

    /** 原始样衣账只允许由业务服务在已锁定的审核事务内查询。 */
    @jakarta.annotation.Resource
    private org.springframework.beans.factory.ObjectProvider<MpsSampleService> sampleLedger;

    /** 按仓库主键顺序保护整批借还。涉及不同方向时也禁止交叉锁仓。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockSampleWarehouses(List<Long> warehouseIds) {
        references.lockDistributionWarehouses(warehouseIds);
    }

    /** 库存标识和最终版本由库存服务返回，不能由样衣表单指定。 */
    public record SampleMovement(Long id, Integer version) {}

    /** 核验双端独立操作，应用另获每一个实际执行的库存入口授权。 */
    void sampleAccess(StockKind kind, boolean reversing) {
        require(kind == otherin || kind == otherout);
        require(kind, "query");
        String path = "POST /openapi/stock/" + kind.name();
        if (!reversing) {
            require(kind, "add");
            RequestUtil.requireOpenRoute(path);
        }
        for (var action : reversing ? List.of("reverse", "void") : List.of("approve", "post")) {
            require(kind, action);
            RequestUtil.requireOpenRoute(path + "/transitions/" + action);
        }
        require(List.of("status", "warehouseId", "date", "quantity", "styleId", "skuId", "color", "size", "mpsLineId")
                .stream().allMatch(field -> authorized(kind, field)));
    }

    /**
     * 执行流程：复核原账版本 -> 原库存权限及新增流程 -> 审核过账，反向只冲销并作废原库存单。
     * @param id 已锁定的制单样衣账主键
     * @param version 借还单当前版本
     * @param reversing 反审核时冲销并保留历史
     * @return 真实过账或冲销的库存单和版本
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public SampleMovement sampleMovement(Long id, Integer version, boolean reversing) {
        var ledger = sampleLedger.getObject();
        var source = ledger.inventorySource(id, version, reversing);
        var kind = MpsSampleEntity.LOAN.equals(source.getKind()) ? otherout : otherin;
        sampleAccess(kind, reversing);
        // 下游开放路径可能进一步收窄字段，制单、人员及原始成品批次须保持可见。
        source = ledger.inventorySource(id, version, reversing);
        Long target = reversing ? source.getStockId() : Long.valueOf(save(kind, sampleInput(source), true, null, source));
        var doc = lockDocuments(kind, List.of(target), null).getFirst();
        check(Objects.equals(id, doc.mpsSampleId) && (!reversing || Objects.equals(source.getStockVersion(), doc.version)),
                "联动库存单已变化，请刷新核对");
        verifySampleMovement(source, doc, children(doc.id));
        for (var action : reversing ? List.of("reverse", "void") : List.of("approve", "post")) {
            transitionLocked(kind, action, doc, id);
        }
        check((reversing ? VOID : POSTED).equals(doc.status), "库存状态未完成，请重新核对");
        return new SampleMovement(doc.id, doc.version);
    }

    /** 只生成单行，借出取原批次，归还以原款色码建批。制单行不经过普通请求属性。 */
    static StockUpdateDTO sampleInput(MpsSampleEntity source) {
        var input = new StockUpdateDTO();
        input.put("date", source.getDate().toString());
        input.put("warehouseId", source.getWarehouseId().toString());
        var row = new StockUpdateDTO.Item();
        row.put("quantity", source.getQuantity().toPlainString());
        if (MpsSampleEntity.LOAN.equals(source.getKind())) {
            row.put("lotId", source.getLotId().toString());
        } else {
            check(MpsSampleEntity.RETURN.equals(source.getKind()) && source.getSourceId() != null, "归还须关联原借出单");
            row.put("styleId", source.getStyleId().toString());
            row.put("skuId", source.getSkuId().toString());
            row.put("color", source.getColor());
            row.put("size", source.getSize());
            if (source.getPo() != null) row.put("po", source.getPo());
            if (source.getBinId() != null) row.put("binId", source.getBinId().toString());
        }
        input.setLines(List.of(row));
        return input;
    }

    /** 库存锁内复核真实款号、制单行、批次、货位与数量，确认没有错挂或经其他入口改量。 */
    static void verifySampleMovement(MpsSampleEntity source, StockDocument doc, List<StockLine> rows) {
        boolean loan = MpsSampleEntity.LOAN.equals(source.getKind());
        check(rows.size() == 1 && source.getId().equals(doc.mpsSampleId) && source.getDate().equals(doc.date)
                && source.getWarehouseId().equals(doc.warehouseId) && (loan ? otherout : otherin).name().equals(doc.kind),
                "库存单与样衣单归属不一致");
        var row = rows.getFirst();
        check(source.getMpsLineId().equals(row.mpsLineId) && source.getStyleId().equals(row.styleId)
                && source.getSkuId().equals(row.skuId) && source.getColor().equals(row.color) && source.getSize().equals(row.size)
                && Objects.equals(source.getPo(), row.po) && Objects.equals(source.getBinId(), row.binId)
                && Objects.equals(loan ? source.getLotId() : null, row.lotId)
                && source.getQuantity().compareTo(row.quantity) == 0, "库存明细与样衣单不一致");
    }

    /** 联动库存单按原操作范围与授权批量取号，未获目标查询和编号权时不返回关联。 */
    public Map<Long, String> sampleNumbers(StockKind kind, Set<Long> ids) {
        if (ids.isEmpty() || kind != otherin && kind != otherout || !granted(kind.permission + "query")
                || !authorized(kind, "number")) return Map.of();
        if (RequestUtil.getOpenAccount() != null) {
            try {
                RequestUtil.requireOpenRoute("GET /openapi/stock/" + kind.name() + "/{id}");
            } catch (BusinessException ex) {
                if (ex.getErrorCode() != UserErrorCode.NO_PERMISSION) throw ex;
                RequestUtil.verifyCurrentSession();
                return Map.of();
            }
            if (!authorized(kind, "number")) return Map.of();
        }
        var query = criteria(kind).select(StockDocument::getId, StockDocument::getNumber)
                .in(StockDocument::getId, ids).isNotNull(StockDocument::getMpsSampleId);
        return documents.selectList(scoped(kind, query, false)).stream()
                .collect(Collectors.toMap(StockDocument::getId, StockDocument::getNumber));
    }

    /** 校验字段权限和版本、锁定批次并保存。联动归属只由原业务事务提供。 */
    private String save(StockKind k, StockUpdateDTO input, boolean add, java.util.function.Consumer<StockDocument> transferOrigin,
                        MpsSampleEntity sample) {
        require(k, add ? "add" : "update");
        require(authorized(k, "status"));
        check(add ? input.getId() == null && input.getVersion() == null : input.getId() != null && input.getVersion() != null,
                "请核对单据标识和版本");
        // 仅修改时读取原单，组织和仓库权限均按操作范围复核。
        var previous = add ? null : lockDocuments(k, List.of(input.getId()), input).getFirst();
        // 新单使用当前部门，原单复制到独立实体供设计校验比较前后值。
        var doc = add ? init(k) : new StockDocument();
        if (add) {
            if (transferOrigin != null) transferOrigin.accept(doc);
            if (sample != null) doc.mpsSampleId = sample.getId();
            // 配货关联不接受外部绑定，后续操作必须复核原单及仓库。
            doc.allocationOriginId = input.getAllocationOriginId();
            // 同仓转拨按目标抵扣单主键唯一建单，数据库约束禁止重复建单或跨仓。
            doc.id = doc.reservationHoldId == null ? ids.nextLongId() : doc.reservationHoldId;
            // 主键只接受本地入库事务预分配的值，JSON 入参无权设置。
            if (input.getReceiptSaleId() != null) {
                require(k == sale && input.getReceiptOriginId() != null);
                doc.id = input.getReceiptSaleId();
                doc.receiptOriginId = input.getReceiptOriginId();
            }
        } else {
            checkManualEdit(previous);
            // 不能改变计划已经分配了单件码的来源与数量。
            if (k == sale || k == selfin || k == otherin) packing.getObject().guardStock(previous.id, "edit");
            // 预约转入的草稿只能在源单撤转，避免目标单换货或改量后与预约脱节。
            if (k == selfin) transport.getObject().guardStock(previous.id, "edit");
            check(DRAFT.equals(previous.status) && Objects.equals(previous.version, input.getVersion()), "只允许修改当前版本的草稿");
            warehouses(previous);
            BeanUtils.copyProperties(previous, doc);
        }
        // 新接口沿用同一字段，不能通过完整图片键绕过旧单图权限或改写入库自动联动的销售单。
        if (input.getReceiptImages() != null) {
            check(k == sale && !input.getValues().containsKey("receiptImage"), "仅销售出库可提交整组凭图，请勿同时提交单图");
            // 开放应用替换整组前必须获授权读取该来源。收窄字段后再处理单头及明细。
            RequestUtil.requireOpenRoute("GET /openapi/stock/sale/{id}");
            require(authorized(k, "receiptImage") && fields.canEdit(k.resource + (add ? "Create" : ""), "receiptImage"));
        }
        patch(k, doc, input.getValues(), add);
        // 省略凭图时保留旧首图及附图，不能因已有失效文件而阻塞无关字段的授权维护。
        if (k == sale && (input.getReceiptImages() != null || input.getValues().containsKey("receiptImage"))) {
            saleProofs.replace(previous, doc, input.getReceiptImages());
        }
        if (k == selfin && doc.receiptImage != null) receipts.bind(add ? null : previous.receiptImage, doc.receiptImage);
        // 以锁定的单头为边界获取原始行，防止跨单写入。
        var stored = add ? List.<StockLine>of() : children(doc.id);
        if (!add && k == sale && previous.receiptOriginId != null) {
            // 自动来源只允许补录本次售价、备注和扩展字段，改变出库批次或件数须撤销原联动。
            check(input.getValues().keySet().stream().allMatch("remark"::equals), "入库联动销售不能改写单头归属");
            if (input.getLines() != null) {
                check(input.getLines().stream().map(StockUpdateDTO.Item::getId).toList().equals(
                        stored.stream().map(StockLine::getId).toList()), "入库联动销售不能增删或调整批次行");
                check(input.getLines().stream().flatMap(item -> item.getValues().keySet().stream())
                        .allMatch(Set.of("price", "lineRemark")::contains), "入库联动销售明细仅允许补录单价和备注");
            }
        }
        if (!add) {
            // 解除配货或删除全部承接行也需要转单权。
            if ((k == sale || k == allocate) && requiresTransfer(k, stored)) require(k, "transfer");
            verifyStored(k, previous, stored);
            // 普通编辑会推进已提交原行的版本。已保存配比不得因另一路表单或工作簿写入而悄然失效。
            if (k == allocate && (input.getLines() != null || !Objects.equals(previous.customerId, doc.customerId)
                    || !Objects.equals(previous.warehouseId, doc.warehouseId)) && !allocationRatios.current(previous).isEmpty()) {
                require(authorized(allocate, "ratios"));
                check(false, "请先在配货配比中明确清空方案，再修改原行、仓库或客户");
            }
        }
        // 按提交的行主键合并，无写权字段保持原值。
        var rows = merge(k, input, stored, add);
        if (sample != null && k == otherin) {
            require(add && rows.size() == 1 && MpsSampleEntity.RETURN.equals(sample.getKind()));
            rows.getFirst().mpsLineId = sample.getMpsLineId();
        }
        if (Boolean.TRUE.equals(input.getGenerateCodes())) {
            require(k == frame && authorized(frame, "barcode")
                    && fields.canEdit(frame.resource + (add ? "Create" : ""), "barcode"));
            require(frame, "generate");
            engine.issueAccessoryCodes(rows);
        }
        // 在生成行主键之前保留与动态列一一对应的旧行标识。
        var oldKeys = rows.stream().map(StockLine::getId).toList();
        for (var row : rows) {
            if (row.id == null) row.id = ids.nextLongId();
            row.documentId = doc.id;
        }
        // 新建没有原单可预读，需要在来源校验和分配单号之前锁定本单的仓库。
        if (add) {
            check(doc.warehouseId != null && (!k.warehouseTransfer() || doc.targetWarehouseId != null), "请先选择仓库");
            references.lockWarehouses(k, k.warehouseTransfer() ? List.of(doc.warehouseId, doc.targetWarehouseId) : List.of(doc.warehouseId));
        }
        // 设计必填和自定义校验不替代固有的业务约束。
        design.validateRequired(k.resource, doc, previous);
        // 业务编号仅由服务端首次创建时分配，修改不得变更。
        if (add) doc.number = numbers.generateOrderNo(k.number);
        // 新批号和盘点快照依赖真实单号与行主键，必须先核量再持久化。
        verify(k, doc, rows, "save");
        if (k == frame) {
            // 草稿开始占框，替换需同时能清框和装框。没有框码时只进行唯一码初始化。
            changeFrame(doc, previous == null ? null : previous.frameCode, rows);
        }
        // 头、行、扩展字段按父子关系落库，任一步失败均回滚。
        persist(k, doc, add ? null : DRAFT);
        if (input.getLines() != null) persistLines(k, doc, stored, rows, oldKeys, add);
        design.save(k.resource, doc.id, input.getExtensions(), add);
        // 提交后再发布摘要，不向通用日志交付表单原文。
        // 仅按原图和现图是否变化登记脱敏差异，禁止把文件地址写入审计。
        audit.record(doc, add ? "add" : "update", add ? null : DRAFT, add ? null : previous.receiptImage,
                add ? null : previous.receiptImageExtras);
        log.info("{} - 保存草稿, id: {}", k.title, doc.id);
        return doc.id.toString();
    }

    /** 按勾选顺序建立版本索引 -> 同一主键即使版本不同也拒绝，防止一次请求重复占用。 */
    static Map<Long, Integer> dispatchVersions(List<Transition> documents) {
        // 返回主键的次序与请求一致，实际锁顺序由 lockDocuments 决定。
        var versions = new LinkedHashMap<Long, Integer>();
        for (var row : documents) {
            // 版本不能为空，已有映射意味着同一张单据被重复提交。
            check(versions.put(row.id(), row.version()) == null, "请勿重复选择同一单据");
        }
        return versions;
    }

    /** 校验动作授权 -> 锁定整批仓库及调拨单 -> 复核所有状态和版本 -> 逐单联动，失败整批回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> transitionTransfers(String action, StockUpdateDTO.TransferBatch batch) {
        // 强审等例外动作保留专门入口，不能通过批量接口执行。
        check(Set.of("approve", "post", "reverse", "void").contains(action), "不支持该批量调拨操作");
        // 应用还须获授对应的单张调拨操作，网页请求沿用员工授权。
        RequestUtil.requireOpenRoute("POST /openapi/stock/transfer/transitions/" + action);
        // 先复核原操作及状态可见权，再按操作范围锁定单据。
        require(transfer, action);
        require(authorized(transfer, "status"));
        // 锁前去重，锁后一律使用库中的真实单据。
        var versions = dispatchVersions(batch.documents());
        var locked = lockDocuments(transfer, versions.keySet(), null);
        // 任何一张单据版本或状态不符，整批均不进入记账流程。
        for (var doc : locked) {
            check(Objects.equals(versions.get(doc.id), doc.version), "调拨单版本已变化，请刷新后重新勾选");
            next(transfer, doc.status, action);
        }
        // 保留原调拨的预留、领料、实存、来源和审计边界，不合并或抵消原始流水。
        for (var doc : locked) transitionLocked(transfer, action, doc);
        // 库内按主键办理，返回仍按用户勾选顺序。
        return versions.keySet().stream().map(Object::toString).toList();
    }

    /** 核对操作目录 -> 检查原状态 -> 返回唯一允许的目标状态。 */
    static String next(StockKind k, String status, String action) {
        check(k.transitions().contains(action), "当前单据不支持此操作");
        // 关闭、恢复仅在配货动作目录内，作废后只能删除。
        String next = switch (action) {
            case "submit" -> DRAFT.equals(status) ? SUBMITTED : null;
            case "withdraw" -> SUBMITTED.equals(status) ? DRAFT : null;
            case "approve", "forceapprove" -> DRAFT.equals(status) || k == count && SUBMITTED.equals(status) ? APPROVED : null;
            case "stopcode", "startcode" -> POSTED.equals(status) ? POSTED : null;
            case "unapprove" -> APPROVED.equals(status) ? DRAFT : null;
            case "post" -> APPROVED.equals(status) ? POSTED : null;
            case "reverse" -> POSTED.equals(status) ? APPROVED : null;
            case "close" -> POSTED.equals(status) ? CLOSED : null;
            case "reopen" -> CLOSED.equals(status) ? POSTED : null;
            case "void" -> DRAFT.equals(status) || APPROVED.equals(status) ? VOID : null;
            case "delete" -> DRAFT.equals(status) || VOID.equals(status) ? status : null;
            default -> null;
        };
        check(next != null, "单据当前状态不允许此操作");
        return next;
    }

    /**
     * 核对已保存的原因与明细 -> 销售排除入库联动，调拨排除上游关联和成品 -> 通过后仍执行普通审核校验。
     * @param kind 当前单据类型
     * @param doc 已锁定的草稿
     * @param rows 草稿持久化明细，空单或不符合强审条件时整单拒绝
     */
    static void verifyForceApproval(StockKind kind, StockDocument doc, List<StockLine> rows) {
        // 原因必须由有写权的经办人在原单保存，强审请求不能夹带新原因。
        check(doc.reason != null && !doc.reason.isBlank() && !rows.isEmpty(), "强制审核前请在草稿中填写原因和明细");
        if (kind == sale) {
            // 自动出库和原入库同事务联动，保留既有审核、过账和撤转路径。
            check(doc.receiptOriginId == null, "入库联动出库单不能强制审核");
        } else {
            // 手工物料调拨不接受自动通知、预留抵扣、配货关联或成品混入。
            check(kind == transfer && doc.noticeAllotId == null && doc.reservationHoldId == null
                    && doc.allocationOriginId == null && rows.stream().allMatch(row -> row.materialId != null),
                    "仅手工物料调拨单允许强审");
        }
    }

    /** 核对独立操作权限 -> 锁单验版本 -> 处理库存并保存状态或删除 -> 登记审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String transition(StockKind k, String action, StockUpdateDTO.Transition input) {
        check(k.transitions().contains(action), "当前单据不支持此操作");
        require(k, action);
        require(authorized(k, "status"));
        // 状态变更只走原操作范围，不使用人员关联。
        var doc = lockDocuments(k, List.of(input.id()), null).getFirst();
        check(Objects.equals(doc.version, input.version()), "单据版本已更新，请刷新");
        // 与整批调拨共用持锁后的原单状态、库存和审计处理。
        return transitionLocked(k, action, doc);
    }

    /** 已锁定原单 -> 复核来源和状态 -> 登记库存或恢复占用 -> 按版本持久化并审计。 */
    private String transitionLocked(StockKind k, String action, StockDocument doc) {
        return transitionLocked(k, action, doc, null);
    }

    /** 样衣联动库存单只允许原审核事务办理正反向记账，普通库存动作不能独立改变其状态。 */
    private String transitionLocked(StockKind k, String action, StockDocument doc, Long sampleId) {
        check(Objects.equals(doc.mpsSampleId, sampleId), "请从制单样衣账办理审核或反审核");
        // 反审仍保留草稿占用，作废才释放原批次。删除会丢失通知所必需的追溯。
        if (k == otherout && "delete".equals(action)) requireIndependentEdit(doc.id);
        // 持久化及审计均须使用加锁后核对的原状态。
        String previous = doc.status;
        // 已装箱的单据必须先由装箱服务完成扫码核量，同事务过账或回退。
        if (k == sale || k == selfin || k == otherin) {
            // 预发订单的未领用码不能绕过装箱直接过账，同事务联合过账已由计划复核。
            boolean packed = packing.getObject().guardStock(doc.id, action);
            if (k == sale && "post".equals(action) && !packed) packingCodes(doc, children(doc.id), false);
        }
        // 状态由服务端推导，禁止直接提交目标状态。
        String target = next(k, previous, action);
        if (k == count && "delete".equals(action)) checkManualEdit(doc);
        // 调拨单已锁，只有原送货撤签后才能删除联动草稿或已作废目标。
        if (k == transfer && "delete".equals(action)) deliverySignatures.beforeTransferDelete(doc.id);
        if (k == sale && doc.receiptOriginId != null) check(!"delete".equals(action), "联动出库必须保留历史，请作废");
        // 销售凭图自愿上传，已附图时强审和普通审核均须有凭图审核权，入库必传开关不干预销售。
        if (k == sale && (doc.receiptImage != null || doc.receiptImageExtras != null)
                && Set.of("approve", "forceapprove").contains(action)) {
            // 审核请求不能替换或移除图片。多图须有同单详情的读取权限。
            if (doc.receiptImageExtras != null) RequestUtil.requireOpenRoute("GET /openapi/stock/sale/{id}");
            saleProofs.approve(doc, authorized(k, "receiptImage"));
        }
        if (k == selfin) {
            // 财审保护优先于下游冲销。配置关闭后仍依据真实关联释放，禁止遗漏旧单。
            if ("approve".equals(action)) receipts.proof(doc.receiptImage, authorized(k, "receiptImage"), k.permission);
            if ("reverse".equals(action)) {
                check(!Boolean.TRUE.equals(doc.financeApproved), "请先撤销入库财审");
                receipts.release(doc.id, doc.receiptSaleId, doc.receiptSaleVersion, k.permission);
                doc.receiptSaleId = null;
                doc.receiptSaleVersion = null;
            }
        }
        if (k == count && "approve".equals(action) && DRAFT.equals(previous)) {
            check(!countAutomation.getObject().get(StockCountPolicies.SUBMIT), "请先提交盘点单，再执行审核");
        }
        // 库存来源撤回前排除仍有效的装运引用，撤转入口先解除关联再删草稿。
        if (k == sale || k == allocate || k == selfin) transport.getObject().guardStock(doc.id, action);
        // 审核、过账前重锁批次，作废可释放旧草稿，冲销沿用原库存引擎的反向可用量校验。
        if (k == StockKind.adjust) finishedLots.getObject().guard(doc.id, action);
        // 已确认的销售单须沿独立撤销路径逐层释放，防止修改审定价格或重复发货。
        if (k == sale && Set.of("reverse", "unapprove", "void", "delete").contains(action)) {
            check(!Boolean.TRUE.equals(doc.priceApproved) && !Boolean.TRUE.equals(doc.financeApproved)
                    && !Boolean.TRUE.equals(doc.received), "请先撤销收货、财审和审价");
        }
        // 释放中的库存只能由调拨占用，已冲销仍需作废调拨后再恢复原配货。
        if (k == allocate && "reopen".equals(action) && doc.allocationTransferId != null) {
            // 原单唯一关联指向的目标必须已作废，不能凭用户传入的其他调拨绕过。
            require(transfer, "query");
            require(authorized(transfer, "status"));
            var targetDoc = read(transfer, doc.allocationTransferId, false);
            warehouses(targetDoc);
            check(VOID.equals(targetDoc.status) && doc.id.equals(targetDoc.allocationOriginId), "请先冲销并作废关联调拨");
            doc.allocationTransferId = null;
        }
        if (k == transfer && doc.allocationOriginId != null) {
            requireAllocationOrigin(doc);
            check(!Set.of("delete", "unapprove", "forceapprove").contains(action),
                    "配货调拨请按正常流程审核或作废，保留来源历史");
        }
        if (k == transfer && doc.reservationHoldId != null) {
            check(!Set.of("delete", "unapprove").contains(action), "预留调拨单保留处理历史，请直接作废或冲销");
            // 反拨即恢复原订单占用，禁止再过账一次复活已冲销的抵扣单。
            if ("reverse".equals(action)) target = VOID;
        }
        // 所有智能调拨动作均复核通知。撤销只按历史来源检查授权，不以仓库开关阻断释放。
        if (k == transfer && doc.noticeAllotId != null) {
            boolean releasing = Set.of("unapprove", "reverse", "void", "delete").contains(action);
            notices.getObject().guardAllot(doc.noticeAllotId, doc.warehouseId, doc.targetWarehouseId, releasing);
            check(!"unapprove".equals(action), "智能调拨单不能反审核，已过账时请先冲销，再作废调拨单");
        }
        // 库存引擎按持久化明细过账，不能在审批请求中附带行值。
        var rows = children(doc.id);
        if (k == allocate && Set.of("approve", "post", "reopen").contains(action)) {
            verifySavedRatios(doc, rows);
        }
        // 冲销与过账共用同一锁顺序，删除还须排除已有流水的单据。
        if ((k == sale || k == salereturn) && Set.of("reverse", "unapprove", "delete", "void").contains(action)) {
            statements.guardStock(doc, "delete".equals(action));
            // 同一出库单可分多条货品开票，全部作废后才释放。
            if (k == sale) check(!tradeFeeDao.occupied("出口发票", doc.id), "请先作废关联的出口发票");
        }
        if ("stopcode".equals(action) || "startcode".equals(action)) {
            // 条码启停只改已过账原单，无库存记账；锁内核对旧状态、版本和每行来源。
            require(authorized(k, "barcodeState") && fields.canEdit(k.resource, "barcodeState") && authorized(k, "barcode"));
            warehouses(doc);
            verifyStored(k, doc, rows);
            // 独立于记账状态，只有真实状态切换才允许推进版本号。
            boolean enabled = "startcode".equals(action);
            check(rows.stream().anyMatch(row -> row.barcode != null) && !Objects.equals(doc.barcodeState, enabled),
                    "没有条码或条码已处于目标状态，请刷新");
            doc.barcodeState = enabled;
        } else {
            // 独立强审只替代普通审核动作，不绕开库存、原单、分类、期间及过账授权。
            if ("forceapprove".equals(action)) {
                // 独立强审权不能取代原因查看权。
                require(authorized(k, "reason"));
                // 排除未填写原因或应由其他来源流程受理的单据。
                verifyForceApproval(k, doc, rows);
            }
            // 撤回允许取回已失效的批次重新盘点，按反审核的释放规则复核权限，不登记库存流水。
            verify(k, doc, rows, switch (action) {
                case "forceapprove" -> "approve";
                case "withdraw" -> "unapprove";
                default -> action;
            });
        }
        if (k == frame && doc.frameCode != null && !VOID.equals(previous)
                && ("void".equals(action) || "delete".equals(action))) {
            // 作废和删除取消占用，作废单仍保留历史框码。冲销后仍是已审占用单。
            releaseFrame(doc.id, doc.frameCode);
        }
        if ("delete".equals(action)) {
            RequestUtil.verifyCurrentSession();
            // 删除时将原状态和版本与授权范围同时纳入条件。
            var q = Wrappers.lambdaQuery(StockDocument.class).eq(StockDocument::getId, doc.id)
                    .eq(StockDocument::getVersion, doc.version).eq(StockDocument::getKind, k.name())
                    .eq(StockDocument::getStatus, previous);
            check(documents.delete(scopes.query(q, k.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy)) == 1,
                    "当前版本无法删除，请刷新重试");
            if (k == allocate) {
                // 删除配货时一并逻辑删除所有仍有效的附属配比，任一失败整体回滚。
                var groups = allocationRatios.current(doc);
                if (!groups.isEmpty()) allocationRatios.replace(doc, groups, List.of());
            }
        } else {
            doc.status = target;
            // 入库实际过账后才允许下游锁定新批次。单据及其自动动作同一事务提交。
            if (k == selfin && "post".equals(action)) receipts.prepare(doc,
                    List.of("date", "warehouseId", "customerId", "progressId", "quantity").stream().allMatch(key -> authorized(k, key)));
            persist(k, doc, previous);
            if (k == selfin && "post".equals(action)) receipts.generate(doc, rows);
            // 订单达量只取已实际过账的净数量。登记单头后重读，任何订单联动失败整体回滚。
            if (("post".equals(action) || "reverse".equals(action))
                    && (k == selfin || k == sale || k == salereturn || k == factoryreject)) {
                productionClosing.getObject().afterStock(k, doc.id, "reverse".equals(action));
            }
        }
        // 事务提交时记录已锁定的前值和实际执行的操作。
        audit.record(doc, action, previous);
        log.info("{} - {}, id: {}", k.title, action, doc.id);
        return doc.id.toString();
    }
}
