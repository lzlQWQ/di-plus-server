package com.diluxue.diplus.boot.module.business.track.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.cutting.constant.CuttingState;
import com.diluxue.diplus.boot.module.business.cutting.dao.CuttingDao;
import com.diluxue.diplus.boot.module.business.cutting.dao.CuttingTicketDao;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingTicketEntity;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionMilestoneDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionMilestoneEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.track.domain.dto.query.OrderTrackQueryDTO;
import com.diluxue.diplus.boot.module.business.track.domain.dto.OrderTrackNoteDTO;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackExcelVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackMaterialVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackVO.Status;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.Strings;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.PRODUCTION_ORDER;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/**
 * 生产单行是履约统计的最小单位。先查同一事务视图内所有来源，再按字段、可见行裁剪和分页。
 * @author DiPlus
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderTrackService {
    /** 每次读取完整单据，控制来源 IN 查询规模。 */
    private static final int CHUNK = 100;
    /** 汇总时保留百分比两位，未完成时截断，避免 99.999 显示为已完工。 */
    private static final int PERCENT_SCALE = 2;
    /** 报表只读字段目录。 */
    private static final String TRACK = "orderTrack";
    /** 每条齐料记录的独立字段权限。 */
    private static final String MATERIAL = "orderTrackMaterial";
    /** 生产订单明细权限，不与采购明细共用。 */
    private static final String LINE = "productionOrderLine";
    /** 节点跟单只读生产订单已保存快照，不能回查流程档案覆盖历史。 */
    private static final String NODE = "productionOrderMilestone";
    /** 仅待完成且已过节点计划日的记录命中节点逾期条件。 */
    private static final String NODE_LATE = "逾期未完";
    /** 加工厂汇总仅展示授权汇总量，单据状态、日期、动态值不作跨单推断。 */
    private static final Set<String> FACTORY_COLUMNS = Set.of("factoryName", "orderCount", "itemCount", "quantity",
            "issuedQty", "scheduledQty", "reportedQty", "outsourcedQty", "stockInQty", "pendingQty", "completionRate");
    /** 仅已生效订单允许进入统计，结案保留。 */
    private static final List<String> STATES = Arrays.stream(Status.values()).map(Status::getValue).toList();
    /** 审核后的生产订单头与汇总派生列的来源字段。 */
    private static final Map<String, String> HEAD_FIELDS = Map.of(
            "orderNo", "orderNo", "externalNo", "externalNo", "status", "status",
            "orderDate", "orderDate", "dueDate", "deliveryDate");
    /** 款色码以原单历史值显示，尺码对齐来源的 sizeName。 */
    private static final Map<String, String> LINE_FIELDS = Map.of(
            "itemCode", "itemCode", "itemName", "itemName", "po", "po", "color", "color",
            "size", "sizeName", "quantity", "quantity");
    /** 仅允许沿用列白名单中的授权字段取值，禁止从客户端拼装 SQL 或反射路径。 */
    private static final Map<String, Function<OrderTrackVO, ?>> COLUMNS = Map.ofEntries(
            Map.entry("orderNo", OrderTrackVO::getOrderNo),
            Map.entry("externalNo", OrderTrackVO::getExternalNo),
            Map.entry("status", OrderTrackVO::getStatus),
            Map.entry("orderDate", OrderTrackVO::getOrderDate),
            Map.entry("dueDate", OrderTrackVO::getDueDate),
            Map.entry("factoryName", OrderTrackVO::getFactoryName),
            Map.entry("orderCount", OrderTrackVO::getOrderCount),
            Map.entry("itemCount", OrderTrackVO::getItemCount),
            Map.entry("factoryDueDate", OrderTrackVO::getFactoryDueDate),
            Map.entry("nodeName", OrderTrackVO::getNodeName),
            Map.entry("plannedDate", OrderTrackVO::getPlannedDate),
            Map.entry("actualDate", OrderTrackVO::getActualDate),
            Map.entry("nodeState", OrderTrackVO::getNodeState),
            Map.entry("nodeRemark", OrderTrackVO::getNodeRemark),
            Map.entry("itemCode", OrderTrackVO::getItemCode),
            Map.entry("itemName", OrderTrackVO::getItemName),
            Map.entry("po", OrderTrackVO::getPo),
            Map.entry("color", OrderTrackVO::getColor),
            Map.entry("skuBarcode", OrderTrackVO::getSkuBarcode),
            Map.entry("salesSkuBarcode", OrderTrackVO::getSalesSkuBarcode),
            Map.entry("colorCode", OrderTrackVO::getColorCode),
            Map.entry("lineDueDate", OrderTrackVO::getLineDueDate),
            Map.entry("price", OrderTrackVO::getPrice),
            Map.entry("cycleDays", OrderTrackVO::getCycleDays),
            Map.entry("size", OrderTrackVO::getSize),
            Map.entry("quantity", OrderTrackVO::getQuantity),
            Map.entry("issuedQty", OrderTrackVO::getIssuedQty),
            Map.entry("scheduledQty", OrderTrackVO::getScheduledQty),
            Map.entry("lastScheduledDate", OrderTrackVO::getLastScheduledDate),
            Map.entry("reportedQty", OrderTrackVO::getReportedQty),
            Map.entry("outsourcedQty", OrderTrackVO::getOutsourcedQty),
            Map.entry("stockInQty", OrderTrackVO::getStockInQty),
            Map.entry("pendingQty", OrderTrackVO::getPendingQty),
            Map.entry("completionRate", OrderTrackVO::getCompletionRate),
            Map.entry("materialCount", OrderTrackVO::getMaterialCount),
            Map.entry("readyCount", OrderTrackVO::getReadyCount));

    private final TradeOrderDao orders;
    private final OrderLineDao lines;
    private final OrderReferences references;
    private final DataScopeOperations scopes;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final TrackExecution execution;
    private final TrackReadiness readiness;
    /** 原生产订单节点，按订单批量加载。 */
    private final ProductionMilestoneDao milestones;
    /** 备注值与生产单快照分别存放，按真实配码行主键关联。 */
    private final ReportNotes notes;
    /** 按已核验的制单行读取裁剪计划，工票不按票号或款号猜测。 */
    private final CuttingDao cuts;
    /** 只提供给派工域取交集的工票主键。 */
    private final CuttingTicketDao tickets;
    /** 公司发布的生产进度行备注资源。 */
    private static final String NOTE = "orderTrackNote";

    /** 导出器按同一索引组合普通列和可读的生产单动态列。 */
    public record Sheet(List<OrderTrackExcelVO> rows, List<DynamicColumn> columns) {}

    /** 读取当前执行人 -> 超管通过，其余仅应用当前请求的已授操作。 */
    static boolean allowed(String permission) {
        // 网页及开放平台使用同一执行身份，应用额外约束由网关注入。
        var actor = RequestUtil.getRequestUser();
        if (actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag())) return true;
        // 当前调用没有授权上下文时不得推断为有权。
        var grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission);
    }

    /** 复核来源 -> 缺权、范围不符和不存在统一拒绝。 */
    static void require(boolean granted) {
        if (!granted) {
            // 避免泄露被请求单据的存在性。
            log.error("生产订单进度 - 拒绝访问, granted: {}", false);
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对生产订单来源、记录范围和字段权限");
        }
    }

    /** 保持精确十进制 -> 移除无意义尾零，无权不补零。 */
    static String plain(BigDecimal n) {
        // 不让微量欠数显示成科学计数法或被吞掉。
        return n == null ? null : n.stripTrailingZeros().toPlainString();
    }

    /** 检查页码 -> 按当前维度检索授权结果 -> 分页并回填原单动态字段。 */
    public PageResult<OrderTrackVO> queryPage(OrderTrackQueryDTO query) {
        // PageUtil 内部页码以整型相乘，约束页码防止溢出。
        check(query.getPageNum() > 0 && query.getPageNum() <= 1_000_000 && query.getPageSize() > 0, "分页范围无效");
        // 计算字段与权限均先于总数、表头筛选和排序。
        var rows = find(query, false);
        // 与其他只读汇总报表保持相同的空页契约。
        var page = PageUtil.subListPage(query.getPageNum().intValue(), query.getPageSize().intValue(), rows);
        page.setPageSize(query.getPageSize());
        page.setEmptyFlag(page.getList().isEmpty());
        // 只读当前页涉及的生产单扩展值。
        if (query.getSourceSort() == null && !Boolean.TRUE.equals(query.getByFactory())) extensions(page.getList());
        return page;
    }

    /**
     * 使用生产订单主键与可选节点名 -> 同时加载单头、可见配码行和齐料明细 -> 复核唯一结果。
     * @param id 已指定的单头主键
     * @param milestoneName 可选的生产订单节点快照名称
     * @return 当前进度，缺权或无匹配记录时统一拒绝
     */
    public OrderTrackVO queryDetail(Long id, String milestoneName) {
        // 保留已有调用，不申请额外的成品入库凭据。
        return queryDetail(id, milestoneName, false);
    }

    /**
     * 校验生产订单与开放来源授权 -> 按同一快照计算进度 -> 仅显式申请时附上整件自制入库。
     * 请求逐笔资料时，任一生产行或计量来源不完整均拒绝整次请求，禁止将部分结果展示为合计。
     * @param id 生产订单主键
     * @param milestoneName 受权的节点快照，省略时沿用原详情默认值
     * @param selfReceipts 同一订单是否追加可见整件的已过账入库原行
     * @return 当前订单详情。未申请逐笔资料时不返回 selfReceipts
     * @throws BusinessException 无权、记录不存在、来源不完整或订单不可见
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public OrderTrackVO queryDetail(Long id, String milestoneName, boolean selfReceipts) {
        // 没有真实主键时不能退化为无订单条件的报表查询。
        require(id != null && id > 0);
        if (selfReceipts) {
            // 开放应用额外复核每种实际来源详情。存在制单时在投影原行前继续检查制单详情。
            RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
            RequestUtil.requireOpenRoute("GET /openapi/supply/Schedule/{id}");
            RequestUtil.requireOpenRoute("GET /openapi/supply/Progress/{id}");
            RequestUtil.requireOpenRoute("GET /openapi/stock/selfin/{id}");
        }
        // 通过主单限定所有下钻明细来源。
        var query = new OrderTrackQueryDTO();
        query.setOrderId(id);
        // 不使用列表中的旧日期与状态，仍然重读当前来源。
        query.setMilestoneName(milestoneName);
        // 原详情和各类列表不分配逐笔容器，空数组仅表示完整授权下没有符合条件的整件入库。
        List<OrderTrackVO.SelfReceipt> receipts = selfReceipts ? new ArrayList<>() : null;
        // 所有单头、行、报工、仓库及制单读取共用本次订单范围。
        var rows = find(query, true, receipts);
        require(rows.size() == 1);
        if (receipts != null) attachReceipts(id, rows.getFirst(), receipts);
        // 同一单据只读取一次动态值。
        extensions(rows);
        return rows.getFirst();
    }

    /**
     * 核验同一订单的全部配码行与来源量 -> 确认入库行归属 -> 按业务日及原行序返回单头一份。
     * @param id 当前查询的生产单原键
     * @param detail 按订单本人、部门和款号权限生成的详情
     * @param receipts 按原报工与入库权限核实的逐笔明细
     * @throws BusinessException 来源不完整或存在其他单据的数据
     */
    static void attachReceipts(Long id, OrderTrackVO detail, List<OrderTrackVO.SelfReceipt> receipts) {
        // 防止错误的整单结果、重复配码行或不可见的计量来源导致部分合计。
        require(id.equals(detail.getId()) && id.equals(detail.getOrderId())
                && detail.getLines() != null && !detail.getLines().isEmpty());
        // 比对字符串形式的原始主键，不能用款号、颜色、尺码或展示行号代替。
        var ids = new HashSet<String>();
        for (var row : detail.getLines()) {
            // 三项数量共同决定能否从净额反推其他来源。
            require(id.equals(row.getOrderId()) && row.getId() != null && ids.add(row.getId().toString())
                    && Boolean.TRUE.equals(row.getCanOperate()) && row.getReportedQty() != null
                    && row.getStockInQty() != null && row.getOutsourcedQty() != null);
        }
        // 全部行必须回指本次返回的生产配码行，不得越过订单范围。
        require(receipts.stream().allMatch(item -> ids.contains(item.productionLineId())));
        // 日期缺失的历史记录排末，同一天同一入库单的多行按原行序保留。
        receipts.sort(Comparator.comparing(OrderTrackVO.SelfReceipt::date, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(OrderTrackVO.SelfReceipt::number).thenComparing(OrderTrackVO.SelfReceipt::sequence)
                .thenComparing(OrderTrackVO.SelfReceipt::id));
        // 单头只保留一份，不复制到配码或其他列表。
        detail.setSelfReceipts(receipts);
    }

    /** 检查导出操作权 -> 按同一条件查全部行 -> 展开可见生产单动态列并翻译字典。 */
    public Sheet export(OrderTrackQueryDTO query) {
        // 直接调用服务同样检查授权。
        require(allowed("order:track:export") && allowed("order:productionorder:export"));
        // 完整结果集，不能使用当前分页代替。
        var rows = find(query, false);
        check(!rows.isEmpty(), "没有符合条件的生产订单进度");
        if (Boolean.TRUE.equals(query.getByFactory())) {
            // 仅跨单汇总视图追加计数，不能把某张生产单的扩展字段误带到整厂。
            var metrics = new ArrayList<DynamicColumn>();
            metrics.add(new DynamicColumn("订单数", rows.stream().map(OrderTrackVO::getOrderCount).map(Object.class::cast).toList()));
            if (rows.stream().anyMatch(row -> row.getItemCount() != null)) {
                metrics.add(new DynamicColumn("款数", rows.stream().map(OrderTrackVO::getItemCount).map(Object.class::cast).toList()));
            }
            return new Sheet(rows.stream().map(OrderTrackExcelVO::from).toList(), metrics);
        }
        // 填好来源再按当前用户读取可见列。
        if (query.getSourceSort() == null) extensions(rows);
        var columns = new ArrayList<DynamicColumn>();
        if (Boolean.TRUE.equals(query.getSkuDetail())) {
            // 仅导出已经按原单与来源权限裁剪的值。规格主键留作内部关联，不作为业务条码导出。
            columns.add(new DynamicColumn("订单规格条码", rows.stream().map(row -> Boolean.FALSE.equals(row.getSkuRecorded())
                    ? "未记录 SKU" : row.getSkuBarcode()).map(Object.class::cast).toList()));
            if (references.canReadSalesSku()) addSkuColumn(columns, rows, "来源销售规格", "salesSkuBarcode");
            if (fields.canView(LINE, "colorCode")) addSkuColumn(columns, rows, "色号", "colorCode");
            if (fields.canView(LINE, "dueDate")) addSkuColumn(columns, rows, "明细交期", "lineDueDate");
            if (fields.canView(LINE, "price")) addSkuColumn(columns, rows, "单价", "price");
            if (fields.canView(PRODUCTION_ORDER.resource, "cycleDays")) addSkuColumn(columns, rows, "生产周期（天）", "cycleDays");
        }
        for (var column : PageWorkbook.reportColumns(design.schema(PRODUCTION_ORDER.resource))) {
            // 只附加单头值，不能把没有逐行绑定的明细混入。
            String code = column.field().code();
            // 显示已授权的字典、人员等标签，保留数字精度。
            var values = rows.stream().map(row -> PageWorkbook.reportText(column,
                    row.getExtensions() == null ? null : row.getExtensions().get(code))).map(Object.class::cast).toList();
            columns.add(new DynamicColumn(column.field().name() + " [" + code + "]", values));
        }
        // 只在分色分码时追加本行备注，不把某一配码的值复制到汇总。
        if (Boolean.TRUE.equals(query.getSplit())) columns.addAll(notes.columns(NOTE, rows.stream().map(OrderTrackVO::getNote).toList()));
        // 既有 Excel 字段裁剪在组装文件前再次生效。
        return new Sheet(rows.stream().map(OrderTrackExcelVO::from).toList(), columns);
    }

    /** 按主键去重 -> 分批读取原单字段 -> 将已授权值投影到同单的每一行。 */
    private void extensions(List<OrderTrackVO> rows) {
        // 同一订单即使分多个 PO，仍只读一份生产单动态值。
        var heads = new LinkedHashMap<Long, TradeOrderVO>();
        for (var row : rows) {
            // 只使用已通过原单范围校验的编号。
            heads.computeIfAbsent(row.getOrderId(), id -> {
                // 构造原单字段接口所需的来源。
                var head = new TradeOrderVO();
                head.setId(id);
                return head;
            });
        }
        // 控制批量查询的主键数量。
        var unique = List.copyOf(heads.values());
        for (int i = 0; i < unique.size(); i += CHUNK) {
            // 按生产单读取当前请求可看的动态值。
            design.fill(PRODUCTION_ORDER.resource, unique.subList(i, Math.min(i + CHUNK, unique.size())));
        }
        // 将单头扩展带至匹配的汇总或明细行。
        rows.forEach(row -> row.setExtensions(heads.get(row.getOrderId()).getExtensions()));
    }

    /** 逐行导出当前规格视图才有的原单列，空值保持为空。 */
    private static void addSkuColumn(List<DynamicColumn> columns, List<OrderTrackVO> rows, String title, String key) {
        columns.add(new DynamicColumn(title, rows.stream().map(COLUMNS.get(key))
                .map(value -> value == null ? null : (Object) value.toString()).toList()));
    }

    /** 交集报表及来源字段 -> 封闭计算依赖 -> 复核直接与表头过滤。 */
    Set<String> visible(OrderTrackQueryDTO query) {
        // 源单必需能打开，款号也要有查阅权限，明细行不能放宽来源范围。
        require(allowed("order:track:query") && allowed("order:productionorder:query")
                && fields.canView(LINE, "itemId") && fields.canView(PRODUCTION_ORDER.resource, "lines")
                && fields.canView(PRODUCTION_ORDER.resource, "orderNo") && fields.canView(PRODUCTION_ORDER.resource, "status"));
        // 只有订单规格视图需要接收已扩长的整段条码。
        check(Boolean.TRUE.equals(query.getSkuDetail()) || StringUtils.length(query.getKeyword()) <= 120,
                "普通进度查询的关键词最多 120 个字符");
        // 验证表头列名、排序方向及可见性。
        PageUtil.validateHeaders(query);
        // 静态和动态列只能选一种排序，两种排序都不接收原始 SQL。
        if (query.getSourceSort() != null || query.getSourceAsc() != null) {
            check(query.getHeaderSort() == null && StringUtils.isNotBlank(query.getSourceSort())
                    && query.getSourceAsc() != null, "请仅指定一种排序并选择方向");
        }
        // 整个请求固定一次可用字段集合。
        var allowed = new HashSet<>(COLUMNS.keySet());
        allowed.addAll(List.of("lines", "materials", "completed", "overdue", "ready"));
        // 来源展示列无需新授权目录，不能把同名报表字段当成来源字段。
        allowed.removeAll(List.of("factoryName", "factoryDueDate", "nodeName", "plannedDate", "actualDate",
                "nodeState", "nodeRemark", "orderCount", "itemCount", "skuBarcode", "salesSkuBarcode", "colorCode", "lineDueDate", "price", "cycleDays"));
        allowed.removeIf(key -> !fields.canView(TRACK, key));
        // 工厂名称对应原单指定加工厂及档案引用授权，配码交期还需配码明细权。
        if (allowed.contains("orderNo") && fields.canView(PRODUCTION_ORDER.resource, "factoryId")
                && allowed("partner:factory:query") && fields.canView("partnerFactory", "name")
                && fields.canView("partnerFactory", "code")) allowed.add("factoryName");
        if (allowed.contains("lines") && fields.canView(LINE, "factoryDueDate")) allowed.add("factoryDueDate");
        if (Boolean.TRUE.equals(query.getSkuDetail())) {
            check(Boolean.TRUE.equals(query.getSplit()) && !Boolean.TRUE.equals(query.getByFactory()),
                    "订单明细-SKU 只能按原订单行查看");
            require(allowed.contains("lines") && references.canReadOrderSku());
            allowed.add("skuBarcode");
            if (references.canReadSalesSku()) allowed.add("salesSkuBarcode");
            if (fields.canView(LINE, "colorCode")) allowed.add("colorCode");
            if (fields.canView(LINE, "dueDate")) allowed.add("lineDueDate");
            if (fields.canView(LINE, "price")) allowed.add("price");
            if (fields.canView(PRODUCTION_ORDER.resource, "cycleDays")) allowed.add("cycleDays");
        }
        // 选取首个未完节点本身会反映完成状态，因此还必须能看实际日期。
        if (allowed.contains("orderNo") && fields.canView(PRODUCTION_ORDER.resource, "milestones")
                && fields.canView(NODE, "nodeName") && fields.canView(NODE, "actualDate")) {
            allowed.addAll(List.of("nodeName", "actualDate"));
            if (fields.canView(NODE, "plannedDate")) allowed.addAll(List.of("plannedDate", "nodeState"));
            if (fields.canView(NODE, "remark")) allowed.add("nodeRemark");
        }
        // 源单原值不能由报表额外授予。
        HEAD_FIELDS.forEach((key, source) -> {
            if (!fields.canView(PRODUCTION_ORDER.resource, source)) allowed.remove(key);
        });
        LINE_FIELDS.forEach((key, source) -> {
            if (!fields.canView(LINE, source)) allowed.remove(key);
        });
        if (!Boolean.TRUE.equals(query.getSplit())) {
            // 汇总本身还须取得生产订单上的汇总授权。
            if (!fields.canView(PRODUCTION_ORDER.resource, "totalQty")) allowed.add("hideTotal");
            if (!fields.canView(PRODUCTION_ORDER.resource, "itemSummary")) allowed.add("hideItems");
            if (!fields.canView(PRODUCTION_ORDER.resource, "poSummary")) allowed.add("hidePo");
        }
        // 需完整可见的来源和报表基础字段，避免通过差值、比例或状态反查隐藏值。
        if (!allowed.containsAll(List.of("quantity", "stockInQty"))) allowed.removeAll(List.of("pendingQty", "completionRate", "completed"));
        if (!allowed.containsAll(List.of("completed", "dueDate"))) allowed.remove("overdue");
        if (!allowed.contains("materials") || !fields.canView(MATERIAL, "plannedQty")
                || !fields.canView(MATERIAL, "suppliedQty") || !fields.canView(MATERIAL, "ready")) {
            allowed.removeAll(List.of("ready", "readyCount"));
        }
        if (!allowed.contains("scheduledQty")) allowed.remove("lastScheduledDate");
        if (!allowed.contains("materials")) allowed.remove("materialCount");
        if (!allowed.containsAll(List.of("readyCount", "materialCount"))) allowed.remove("ready");
        // 额外过滤项只允许对可见指标提问，未知值不参与真假两个分组。
        require(!Boolean.TRUE.equals(query.getSplit()) || allowed.contains("lines"));
        // 整单或按厂汇总不能通过筛选和排序反查各配码行的独立备注。
        if (query.getNoteFilter() != null || query.getNoteSort() != null || query.getNoteAsc() != null) {
            require(Boolean.TRUE.equals(query.getSplit()));
            check(query.getNoteSort() == null && query.getNoteAsc() == null
                    || StringUtils.isNotBlank(query.getNoteSort()) && query.getNoteAsc() != null
                    && query.getHeaderSort() == null && query.getSourceSort() == null, "请仅指定一种排序并选择方向");
        }
        require(query.getCompleted() == null || allowed.contains("completed") && !allowed.contains("hideTotal"));
        require(query.getOverdue() == null || allowed.contains("overdue") && !allowed.contains("hideTotal"));
        require(query.getReady() == null || allowed.contains("ready"));
        // 选定节点会暴露其存在与完成情况，逾期判断还依赖计划日。
        require(StringUtils.isBlank(query.getMilestoneName()) || allowed.contains("nodeName"));
        require(query.getMilestoneLate() == null || allowed.contains("nodeState"));
        require(query.getDateStart() == null && query.getDateEnd() == null || allowed.contains("dueDate"));
        // 只有可见加工厂才能进行分组或反查，防止通过 ID 探测受限档案。
        boolean factory = Boolean.TRUE.equals(query.getByFactory());
        if (factory || query.getFactoryId() != null) require(allowed.contains("factoryName"));
        if (factory) {
            check(!Boolean.TRUE.equals(query.getSplit()) && query.getSourceSort() == null, "加工厂汇总不支持分码和单据动态列排序");
            allowed.add("orderCount");
            if (allowed.contains("itemCode") && !allowed.contains("hideItems")) allowed.add("itemCount");
        }
        if (query.getHeaderFilters() != null) {
            // 请求中的列名已由 PageUtil 验证，此处补来源复核。
            query.getHeaderFilters().forEach(filter -> require(allowed.contains(filter.getField())
                    && (!factory || FACTORY_COLUMNS.contains(filter.getField()))));
        }
        if (query.getHeaderSort() != null) require(allowed.contains(query.getHeaderSort().getField())
                && (!factory || FACTORY_COLUMNS.contains(query.getHeaderSort().getField())));
        return allowed;
    }

    /** 按原单范围和动态条件分批读取 -> 核对真实款号 -> 汇总完整订单 -> 裁剪后再做跨表条件和排序。 */
    private List<OrderTrackVO> find(OrderTrackQueryDTO query, boolean detail) {
        // 列表与导出不能读取自制入库逐笔资料。
        return find(query, detail, null);
    }

    /**
     * 复核查询及逐笔权限 -> 分批读取原生产订单和来源 -> 仅在授权完整时返回详情或汇总。
     * @param query 订单筛选条件
     * @param detail 仅单张订单详情可附配码、用料和自制入库
     * @param receipts 本次详情使用的独立容器，其他请求传空引用
     * @return 经原单范围及报表字段权限裁剪的结果
     * @throws BusinessException 条件非法，或所需的字段和来源权限不完整
     */
    private List<OrderTrackVO> find(OrderTrackQueryDTO query, boolean detail, List<OrderTrackVO.SelfReceipt> receipts) {
        // 只记录维度，不能记录用户筛选文本或动态值。
        log.info("生产订单进度 - 查询, split: {}", Boolean.TRUE.equals(query.getSplit()));
        // 先复核条件使用权，避免在后续 SQL 中引用不可见字段。
        var access = visible(query);
        if (receipts != null) {
            // 自制净量与外协净量可以互推，明细只有在报工、净入库、外协和原行都可读时才可申请。
            require(detail && query.getOrderId() != null && access.containsAll(List.of("orderNo", "lines",
                    "reportedQty", "outsourcedQty", "stockInQty")) && execution.canTraceReceipts());
        }
        // 起止日期有误时不允许将空结果理解为从未入库。
        check(query.getDateStart() == null || query.getDateEnd() == null
                || !query.getDateStart().isAfter(query.getDateEnd()), "请核对交货日期范围");
        // 全部页批次共用一个业务日期，避免跨午夜切换逾期结果。
        LocalDate today = DateUtil.today();
        // 按主键倒序推进，避免大偏移量。
        Long before = null;
        var result = new ArrayList<OrderTrackVO>();
        // 分组跨越数据库游标批次，使用真实加工厂主键，不能通过同名合并。
        var factories = new LinkedHashMap<Long, List<OrderTrackVO>>();
        var styles = new HashMap<Long, Set<String>>();
        do {
            // 仅选报表所需列，排除单头费用、人员、联系方式和其他无关快照。
            var projection = new ArrayList<SFunction<TradeOrderEntity, ?>>();
            projection.addAll(List.<SFunction<TradeOrderEntity, ?>>of(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo, TradeOrderEntity::getExternalNo,
                    TradeOrderEntity::getFactoryId, TradeOrderEntity::getFactoryName,
                    TradeOrderEntity::getOrderDate, TradeOrderEntity::getDeliveryDate, TradeOrderEntity::getStatus));
            if (access.contains("cycleDays")) projection.add(TradeOrderEntity::getCycleDays);
            var filter = Wrappers.lambdaQuery(TradeOrderEntity.class).select(projection)
                    .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name())
                    .in(TradeOrderEntity::getStatus, STATES)
                    .eq(query.getOrderId() != null, TradeOrderEntity::getId, query.getOrderId())
                    .ge(query.getDateStart() != null, TradeOrderEntity::getDeliveryDate, query.getDateStart())
                    .le(query.getDateEnd() != null, TradeOrderEntity::getDeliveryDate, query.getDateEnd())
                    .lt(before != null, TradeOrderEntity::getId, before)
                    .orderByDesc(TradeOrderEntity::getId);
            if (StringUtils.isNotBlank(query.getExtensionFilter())) {
                // 动态值过滤由原单的服务端授权和已发布列白名单控制。
                design.restrict(filter, PRODUCTION_ORDER.resource, query.getExtensionFilter());
            }
            // 生产单本人关联只读可查，不把权限扩展到其他来源。
            var batch = orders.selectPage(new Page<>(1, CHUNK, false),
                    scopes.read(filter, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId)).getRecords();
            if (batch.isEmpty()) break;
            // 每一批保留完整单头及其全部细行，防止跨页截断汇总。
            var groups = rows(batch, access, query, receipts);
            // 只查完整授权生产单，整单与配码共用同一批节点和加工厂资料。
            follow(batch, groups, access, today, StringUtils.stripToNull(query.getMilestoneName()));
            for (var head : batch) {
                // 一个订单包含范围外款号时，不显示不完整的总量。
                var children = groups.get(head.getId());
                if (children == null || children.isEmpty()) continue;
                // 缺少可核验加工厂的旧订单仍可按单查看，不能借其标识推断加工厂。
                if ((Boolean.TRUE.equals(query.getByFactory()) || query.getFactoryId() != null)
                        && (StringUtils.isBlank(children.getFirst().getFactoryName())
                        || query.getFactoryId() != null && !query.getFactoryId().equals(head.getFactoryId()))) continue;
                // 未授权数据不得用作派生量。
                for (var row : children) {
                    project(row, access, today);
                }
                if (Boolean.TRUE.equals(query.getSplit())) {
                    // 单行匹配，仅过滤可见值，列表不携带详情数组。
                    for (var row : children) {
                        row.setMaterials(null);
                        if (matches(query, row, access)) result.add(row);
                    }
                } else {
                    // 先按真实订单行归集再应用关键词，避免筛掉其他配码行导致数量失真。
                    var summary = summary(head, children, access);
                    project(summary, access, today);
                    if (detail && access.contains("lines")) {
                        // 齐料明细在单头只传一份，按 productionLineId 回指配码行。
                        children.forEach(row -> row.setMaterials(null));
                        fillNotes(children);
                        summary.setLines(children);
                    }
                    if (!detail) summary.setMaterials(null);
                    if (Boolean.TRUE.equals(query.getByFactory())) {
                        // 普通条件先选订单，表头条件在按厂归并完毕后应用。
                        if (!conditions(query, summary, access)) continue;
                        factories.computeIfAbsent(head.getFactoryId(), key -> new ArrayList<>()).add(summary);
                        if (access.contains("itemCount")) {
                            // 使用原配码行授权后的完整款号，不能拆分展示文本。
                            var codes = styles.computeIfAbsent(head.getFactoryId(), key -> new HashSet<>());
                            children.stream().map(OrderTrackVO::getItemCode).filter(StringUtils::isNotBlank).forEach(codes::add);
                        }
                    } else if (matches(query, summary, access)) result.add(summary);
                }
            }
            // 整批返回时才有下一批。
            before = batch.size() == CHUNK ? batch.getLast().getId() : null;
        } while (before != null);
        // 归并后才进行表头过滤、排序和分页。
        factories.forEach((id, orders) -> {
            var group = factory(id, orders, styles.get(id));
            if (headers(query, group)) result.add(group);
        });
        if (Boolean.TRUE.equals(query.getSplit())) {
            // 先按原单范围和配码行身份裁剪，再用独立备注筛选整份可见结果。
            fillNotes(result);
            notes.restrict(NOTE, result, OrderTrackVO::getNote, query.getNoteFilter(), query.getNoteSort(), query.getNoteAsc());
        }
        // 表头排序基于已裁剪结果，空值始终在最后。
        if (query.getSourceSort() == null) {
            sort(query, result);
        } else {
            // 先装载批量来源值，再对全部匹配项排序，分页与导出使用同一顺序。
            extensions(result);
            PageWorkbook.sortRows(result, design.schema(PRODUCTION_ORDER.resource), query.getSourceSort(),
                    query.getSourceAsc(), OrderTrackVO::getExtensions);
        }
        return result;
    }

    /**
     * 派工页按生产订单定位工序时，沿真实配码、制单、裁剪计划读取已扫码工票候选。
     * 调用方必须和派工、工票、排产、员工及工序原生可见范围取交集，不能直接向客户端暴露候选键。
     */
    public List<Long> ticketIds(Long productionId) {
        require(productionId != null && productionId > 0 && allowed("dispatch:job:query")
                && fields.canView("dispatchJob", "ticketId") && allowed("cutting:plan:query")
                && List.of("mpsLineId", "tickets", "ticketNo", "ticketQty", "ticketStatus", "status")
                .stream().allMatch(key -> fields.canView("cuttingPlan", key)));
        // 开放应用除派工路由外还需具有生产进度查询授权。
        RequestUtil.requireOpenRoute("GET /openapi/order/track/page");
        var query = new OrderTrackQueryDTO();
        query.setSplit(true);
        require(visible(query).contains("orderNo") && execution.canIssue());
        // 原始操作范围，不借仅关联本人可见的订单展开其他业务。
        var original = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                .eq(TradeOrderEntity::getId, productionId).eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name())
                .in(TradeOrderEntity::getStatus, STATES);
        require(orders.selectOne(scopes.query(original, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId)) != null);
        var children = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getItemId).eq(OrderLineEntity::getOrderId, productionId));
        if (children.isEmpty()) return List.of();
        // 完整复核款号，不从不可见配码关联派工单。
        var styles = references.sourceStyles(children.stream().map(OrderLineEntity::getItemId).filter(Objects::nonNull)
                .collect(Collectors.toSet()), false);
        var byId = new HashMap<Long, OrderTrackVO>();
        for (var line : children) {
            require(line.getItemId() != null && styles.containsKey(line.getItemId()));
            var row = new OrderTrackVO();
            row.setOrderId(productionId);
            row.setId(line.getId());
            byId.put(line.getId(), row);
        }
        // 复用与制单下达量相同的来源关系和历史范围，只消费行键。
        var issued = execution.issued(byId, new HashMap<>());
        if (issued.isEmpty()) return List.of();
        var plans = Wrappers.lambdaQuery(CuttingEntity.class)
                .select(CuttingEntity::getId, CuttingEntity::getMpsId, CuttingEntity::getMpsLineId)
                .eq(CuttingEntity::getStatus, CuttingState.APPROVED.name()).in(CuttingEntity::getMpsLineId, issued.keySet());
        // 计划的明细必须属于该计划所挂制单，调换单头不能得到工序权限。
        var ids = cuts.selectList(scopes.query(plans, DataScopeTypeEnum.CUTTING_PLAN, CuttingEntity::getDepartmentId,
                CuttingEntity::getCreateBy)).stream().filter(plan -> issued.containsKey(plan.getMpsLineId())
                && Objects.equals(plan.getMpsId(), issued.get(plan.getMpsLineId()).orderId)).map(CuttingEntity::getId).toList();
        if (ids.isEmpty()) return List.of();
        return tickets.selectList(Wrappers.lambdaQuery(CuttingTicketEntity.class).select(CuttingTicketEntity::getId)
                .in(CuttingTicketEntity::getPlanId, ids).eq(CuttingTicketEntity::getTicketStatus, CuttingState.SCANNED.name()))
                .stream().map(CuttingTicketEntity::getId).toList();
    }

    /** 使用稳定单据与配码行主键批量加载，重排或同色同码不会串行。 */
    private void fillNotes(List<OrderTrackVO> rows) {
        // 由公共模块统一去重分批，避免反复解析同一份公司字段目录。
        var values = notes.read(NOTE, rows.stream().map(row -> row.getOrderId() + ":" + row.getId()).toList());
        rows.forEach(row -> row.setNote(values.get(row.getOrderId() + ":" + row.getId())));
    }

    /** 先核操作及原始单据范围，锁定原单，复核全部款号和真实行关系，再按备注版本保存。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void saveNote(OrderTrackNoteDTO body) {
        require(allowed("order:track:" + (body.getVersion() == 0 ? "noteAdd" : "noteUpdate")));
        var query = new OrderTrackQueryDTO();
        query.setSplit(true);
        visible(query);
        // 只读关联不可写，且历史失效及撤审订单均拒绝。
        var original = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                .eq(TradeOrderEntity::getId, body.getOrderId()).eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name())
                .in(TradeOrderEntity::getStatus, STATES);
        // 先按生产订单写入范围收敛，锁定原单后才允许保存跟踪备注。
        require(orders.selectOne(scopes.query(original, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId)
                .last("FOR UPDATE")) != null);
        // 防止跨单行、行已替换、不可见款号或汇总主键被错误用作明细。
        var rows = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getItemId).eq(OrderLineEntity::getOrderId, body.getOrderId()));
        require(rows.stream().anyMatch(row -> row.getId().equals(body.getId())));
        var styles = references.sourceStyles(rows.stream().map(OrderLineEntity::getItemId).filter(Objects::nonNull)
                .collect(Collectors.toSet()), false);
        require(rows.stream().allMatch(row -> row.getItemId() != null && styles.containsKey(row.getItemId())));
        RequestUtil.verifyCurrentSession();
        notes.save(NOTE, body.getOrderId() + ":" + body.getId(), body.getVersion(), body.getExtensions());
    }

    /** 按厂累计已裁剪的整单结果，超产不可抵扣其他单据的欠数。 */
    static OrderTrackVO factory(Long id, List<OrderTrackVO> orders, Set<String> styles) {
        // 采用最近一张匹配订单存储的工厂名称，改名不会改变主键分组。
        var row = new OrderTrackVO();
        row.setId(id);
        row.setFactoryName(orders.getFirst().getFactoryName());
        row.setOrderCount(orders.size());
        if (styles != null) row.setItemCount(styles.size());
        row.setQuantity(sum(orders, OrderTrackVO::getQuantity));
        row.setIssuedQty(sum(orders, OrderTrackVO::getIssuedQty));
        row.setScheduledQty(sum(orders, OrderTrackVO::getScheduledQty));
        row.setReportedQty(sum(orders, OrderTrackVO::getReportedQty));
        row.setOutsourcedQty(sum(orders, OrderTrackVO::getOutsourcedQty));
        row.setStockInQty(sum(orders, OrderTrackVO::getStockInQty));
        row.setPendingQty(sum(orders, OrderTrackVO::getPendingQty));
        // 完工率按各单最多完成其订单量计算，缺少任一来源则保持未知。
        if (row.getQuantity() != null && row.getPendingQty() != null
                && orders.stream().allMatch(order -> order.getCompletionRate() != null)) {
            var total = new BigDecimal(row.getQuantity());
            if (total.signum() > 0) row.setCompletionRate(plain(total.subtract(new BigDecimal(row.getPendingQty()))
                    .max(BigDecimal.ZERO).movePointRight(2).divide(total, PERCENT_SCALE, RoundingMode.DOWN)));
        }
        return row;
    }

    /** 加载订单行 -> 确认每单的款号完整可见 -> 按真实行键批量写入来源量。 */
    private Map<Long, List<OrderTrackVO>> rows(List<TradeOrderEntity> batch, Set<String> access, OrderTrackQueryDTO query,
                                               List<OrderTrackVO.SelfReceipt> receipts) {
        // 父单由已带范围的查询提供。
        var headers = batch.stream().collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
        // 取最小快照，保留原明细顺序，不能按同名、同色、同码合并不同的 PO。
        var projection = new ArrayList<SFunction<OrderLineEntity, ?>>();
        projection.addAll(List.<SFunction<OrderLineEntity, ?>>of(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getItemId,
                OrderLineEntity::getFactoryDueDate, OrderLineEntity::getItemCode, OrderLineEntity::getItemName,
                OrderLineEntity::getPo, OrderLineEntity::getColor, OrderLineEntity::getSizeName, OrderLineEntity::getQuantity));
        if (access.contains("skuBarcode")) {
            projection.addAll(List.<SFunction<OrderLineEntity, ?>>of(OrderLineEntity::getSkuId, OrderLineEntity::getSkuVersion, OrderLineEntity::getSkuBarcode));
        }
        if (access.contains("colorCode")) projection.add(OrderLineEntity::getColorCode);
        if (access.contains("lineDueDate")) projection.add(OrderLineEntity::getDueDate);
        if (access.contains("price")) projection.add(OrderLineEntity::getPrice);
        var raw = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class).select(projection)
                .in(OrderLineEntity::getOrderId, headers.keySet())
                .orderByDesc(OrderLineEntity::getOrderId).orderByAsc(OrderLineEntity::getPositionNo, OrderLineEntity::getId));
        // 使用款号档案的原范围、操作和编码名称授权，仅读取实际存在的 ID。
        var visibleStyles = references.sourceStyles(raw.stream().map(OrderLineEntity::getItemId)
                .filter(Objects::nonNull).collect(Collectors.toSet()), false);
        // 记录缺失来源的订单，不以剩余明细伪造整单结果。
        var incomplete = raw.stream().filter(line -> !visibleStyles.containsKey(line.getItemId()))
                .map(OrderLineEntity::getOrderId).collect(Collectors.toSet());
        // 仅按本批已记录的真实规格查来源。无主键的旧行不再扫描同色同码的档案。
        var skus = access.contains("skuBarcode") ? references.visibleOrderSkus(raw) : Map.<Long, Long>of();
        var salesSkus = access.contains("salesSkuBarcode") ? references.salesSkuBarcodes(raw) : Map.<Long, String>of();
        // 平铺映射供跨域执行记录一次性加载。
        var byId = new LinkedHashMap<Long, OrderTrackVO>();
        // 保持明细排序供详情和整单汇总使用。
        var grouped = new HashMap<Long, List<OrderTrackVO>>();
        for (var line : raw) {
            if (incomplete.contains(line.getOrderId())) continue;
            // 使用已授权单头与原单快照，档案改名不会改写历史。
            var row = header(headers.get(line.getOrderId()), access);
            row.setId(line.getId());
            if (access.contains("itemCode")) row.setItemCode(line.getItemCode());
            if (access.contains("itemName")) row.setItemName(line.getItemName());
            if (access.contains("po")) row.setPo(line.getPo());
            if (access.contains("color")) row.setColor(line.getColor());
            if (access.contains("skuBarcode")) {
                row.setSkuRecorded(OrderReferences.skuRecorded(line, skus));
                row.setSalesSkuBarcode(salesSkus.get(line.getId()));
                if (Boolean.TRUE.equals(row.getSkuRecorded())) {
                    row.setSkuId(line.getSkuId());
                    row.setSkuBarcode(line.getSkuBarcode());
                }
                if (access.contains("colorCode")) row.setColorCode(line.getColorCode());
                if (access.contains("lineDueDate")) row.setLineDueDate(line.getDueDate());
                if (access.contains("price")) row.setPrice(plain(line.getPrice()));
                if (access.contains("cycleDays")) row.setCycleDays(headers.get(line.getOrderId()).getCycleDays());
            }
            if (access.contains("size")) row.setSize(line.getSizeName());
            if (access.contains("factoryDueDate")) row.setFactoryDueDate(line.getFactoryDueDate());
            if (access.contains("quantity")) row.setQuantity(plain(line.getQuantity()));
            // 同行对象同时送入两类计算，来源不明时保留未知。
            byId.put(line.getId(), row);
            grouped.computeIfAbsent(line.getOrderId(), ignored -> new ArrayList<>()).add(row);
        }
        if (StringUtils.isNotBlank(query.getKeyword()) && !access.contains("factoryName") && !access.contains("nodeName")) {
            // 执行和齐料都要展开来源，提前跳过无关整单。命中的订单保留全部配码，防止汇总缺行。
            grouped.values().removeIf(group -> group.stream().noneMatch(row -> keyword(query, row, access)));
            byId.values().removeIf(row -> !grouped.containsKey(row.getOrderId()));
        }
        if (!byId.isEmpty()) {
            // 本人关联可读原生产订单，不能仅凭关联穿透到报工、外协、仓库和计划的原始记录范围。
            var original = Wrappers.lambdaQuery(TradeOrderEntity.class)
                    .select(TradeOrderEntity::getId, TradeOrderEntity::getSuitData)
                    .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name()).in(TradeOrderEntity::getId, grouped.keySet());
            var originals = orders.selectList(scopes.query(original, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId))
                    .stream().collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
            // 只移除跨模块计算的候选，保留已授权的原单字段。
            byId.values().forEach(row -> row.setCanOperate(originals.containsKey(row.getOrderId())));
            byId.values().removeIf(row -> !originals.containsKey(row.getOrderId()));
            if (byId.isEmpty()) return grouped;
            // 所有统计来源独立验权。仅在原范围内的单张生产详情请求中关联真实款号和入库行。
            if (receipts != null) {
                // 从服务端重新读取的配码行匹配款号，不按相同 PO、颜色或尺码推断。
                var styles = raw.stream().filter(line -> byId.containsKey(line.getId()))
                        .collect(Collectors.toMap(OrderLineEntity::getId, OrderLineEntity::getItemId));
                // 集中计算净量与自制明细，二者使用同一轮授权查询。
                execution.fill(byId, originals, new TrackExecution.Receipts(styles, receipts));
            } else if (access.contains("issuedQty") || access.contains("scheduledQty") || access.contains("reportedQty")
                    || access.contains("outsourcedQty") || access.contains("stockInQty")) {
                // 普通详情与原报表始终只读汇总来源。
                execution.fill(byId, originals);
            }
            // 无明细查看权不读取任何用量。
            if (access.contains("materials")) readiness.fill(byId);
        }
        return grouped;
    }

    /**
     * 批量复核加工厂引用 -> 按需精确匹配快照名称 -> 按真实顺序取首个未完节点，全部完成时取最后一项。
     * @param batch 当前批次的授权生产单
     * @param groups 已验证全部款号的订单及待回填的配码行
     * @param access 已裁剪的来源权限
     * @param today 统一的业务日期
     * @param milestoneName 去除首尾空白后的完整快照名称，空值按全流程查找
     */
    private void follow(List<TradeOrderEntity> batch, Map<Long, List<OrderTrackVO>> groups,
                        Set<String> access, LocalDate today, String milestoneName) {
        if (groups.isEmpty()) return;
        if (access.contains("factoryName")) {
            // 只送入有工厂主键的可见订单，避免无主键的历史残值被当成有效档案快照。
            var ordersWithFactory = batch.stream().filter(head -> head.getFactoryId() != null && groups.containsKey(head.getId()))
                    .map(head -> {
                        // 不向来源联查加载金额、往来单位和人员等无关字段。
                        var source = new TradeOrderVO();
                        source.setId(head.getId());
                        source.setFactoryId(head.getFactoryId());
                        source.setFactoryName(head.getFactoryName());
                        return source;
                    }).toList();
            if (!ordersWithFactory.isEmpty()) {
                // 复用订单上下文及往来档案已有的类型、可见性和加工厂身份复核。
                PRODUCTION_ORDER.withTarget(() -> {
                    var visible = references.accessFor(ordersWithFactory);
                    for (var source : ordersWithFactory) {
                        references.protect(source, visible);
                        if (source.getFactoryId() != null) groups.get(source.getId()).forEach(row -> row.setFactoryName(source.getFactoryName()));
                    }
                    return null;
                });
            }
        }
        if (!access.contains("nodeName")) return;
        // 同一批订单只查一次快照，节点不能按日期排序打乱流程的先后关系。
        var selected = new HashMap<Long, ProductionMilestoneEntity>();
        for (var node : milestones.selectList(Wrappers.lambdaQuery(ProductionMilestoneEntity.class)
                .select(ProductionMilestoneEntity::getOrderId, ProductionMilestoneEntity::getNodeName,
                        ProductionMilestoneEntity::getPlannedDate, ProductionMilestoneEntity::getActualDate,
                        ProductionMilestoneEntity::getRemark)
                .in(ProductionMilestoneEntity::getOrderId, groups.keySet())
                .eq(milestoneName != null, ProductionMilestoneEntity::getNodeName, milestoneName)
                .orderByAsc(ProductionMilestoneEntity::getOrderId, ProductionMilestoneEntity::getPositionNo, ProductionMilestoneEntity::getId))) {
            selected.merge(node.getOrderId(), node, (previous, next) -> previous.getActualDate() == null ? previous : next);
        }
        // 同一订单的配码行共享当前节点，不能把节点进度计作配码实绩。
        selected.forEach((id, node) -> groups.get(id).forEach(row -> milestone(row, node, access, today)));
    }

    /** 仅由可见的计划、完成日期推导节点状态。计划当天仍可按期完成。 */
    static void milestone(OrderTrackVO row, ProductionMilestoneEntity node, Set<String> access, LocalDate today) {
        if (!access.containsAll(List.of("nodeName", "actualDate"))) return;
        row.setNodeName(node.getNodeName());
        row.setActualDate(node.getActualDate());
        if (access.contains("nodeRemark")) row.setNodeRemark(node.getRemark());
        if (!access.contains("plannedDate")) return;
        row.setPlannedDate(node.getPlannedDate());
        if (!access.contains("nodeState")) return;
        // 已完成看实际完成日，尚未完成才比较本次请求的业务日期。
        boolean done = row.getActualDate() != null;
        boolean late = row.getPlannedDate() != null && row.getPlannedDate().isBefore(done ? row.getActualDate() : today);
        row.setNodeState(done ? (late ? "逾期完成" : "已完成") : (late ? NODE_LATE : "待完成"));
    }

    /** 复制技术键 -> 逐字段投影单头业务值。 */
    private static OrderTrackVO header(TradeOrderEntity head, Set<String> access) {
        // 仅使用已通过范围检查的生产单。
        var row = new OrderTrackVO();
        row.setId(head.getId());
        row.setOrderId(head.getId());
        // 整单与分码行共用同一单头授权。
        if (access.contains("orderNo")) row.setOrderNo(head.getOrderNo());
        if (access.contains("externalNo")) row.setExternalNo(head.getExternalNo());
        if (access.contains("status")) row.setStatus(head.getStatus());
        if (access.contains("orderDate")) row.setOrderDate(head.getOrderDate());
        if (access.contains("dueDate")) row.setDueDate(head.getDeliveryDate());
        return row;
    }

    /** 取有权款式及 PO -> 去重显示 -> 按每一来源的完整性分别合计。 */
    static OrderTrackVO summary(TradeOrderEntity head, List<OrderTrackVO> rows, Set<String> access) {
        // 汇总行使用原订单主键，明细使用真实配码行主键。
        var total = header(head, access);
        if (!rows.isEmpty()) {
            // 工厂和节点来自已复核的同一单头，工厂交期则取所有配码行中最早的已填日期。
            var first = rows.getFirst();
            total.setFactoryName(first.getFactoryName());
            total.setNodeName(first.getNodeName());
            total.setPlannedDate(first.getPlannedDate());
            total.setActualDate(first.getActualDate());
            total.setNodeState(first.getNodeState());
            total.setNodeRemark(first.getNodeRemark());
            total.setFactoryDueDate(rows.stream().map(OrderTrackVO::getFactoryDueDate)
                    .filter(Objects::nonNull).min(LocalDate::compareTo).orElse(null));
        }
        if (!access.contains("hideItems")) {
            // 原单款号汇总与本表对应字段都需可见。
            total.setItemCode(distinct(rows, OrderTrackVO::getItemCode));
            total.setItemName(distinct(rows, OrderTrackVO::getItemName));
        }
        // PO 沿用原单的汇总查看权限。
        if (!access.contains("hidePo")) total.setPo(distinct(rows, OrderTrackVO::getPo));
        // 各指标相互独立，某一笔入库缺失时不能影响报工的可见累计。
        if (!access.contains("hideTotal")) total.setQuantity(sum(rows, OrderTrackVO::getQuantity));
        total.setIssuedQty(sum(rows, OrderTrackVO::getIssuedQty));
        total.setScheduledQty(sum(rows, OrderTrackVO::getScheduledQty));
        // 缺少一笔排产的日期权限就不输出可能偏早的日期。
        if (total.getScheduledQty() != null && rows.stream().allMatch(row -> "0".equals(row.getScheduledQty())
                || row.getLastScheduledDate() != null)) {
            total.setLastScheduledDate(rows.stream().map(OrderTrackVO::getLastScheduledDate)
                    .filter(Objects::nonNull).max(LocalDate::compareTo).orElse(null));
        }
        total.setReportedQty(sum(rows, OrderTrackVO::getReportedQty));
        total.setOutsourcedQty(sum(rows, OrderTrackVO::getOutsourcedQty));
        total.setStockInQty(sum(rows, OrderTrackVO::getStockInQty));
        if (rows.stream().allMatch(row -> row.getMaterials() != null)) {
            // 按配码行逐条保留 BOM，不合并单位不同或 PO 不同的同名物料。
            total.setMaterials(rows.stream().flatMap(row -> row.getMaterials().stream()).toList());
        }
        return total;
    }

    /** 排除不可读和空白值 -> 按出现顺序去重显示，整列缺权保持空值。 */
    private static String distinct(List<OrderTrackVO> rows, Function<OrderTrackVO, String> getter) {
        // 仅拼接裁剪后的可读值。
        return StringUtils.trimToNull(rows.stream().map(getter).filter(StringUtils::isNotBlank)
                .distinct().collect(Collectors.joining("、")));
    }

    /** 检查整组可见性 -> 全部可见时用十进制累加，任何一行未知都不显示片面结果。 */
    static String sum(List<OrderTrackVO> rows, Function<OrderTrackVO, String> getter) {
        // 所有计算保留原始精度。
        BigDecimal total = BigDecimal.ZERO;
        for (var row : rows) {
            // 一个受限量即使出现在中间，也不允许其余值形成小计。
            String value = getter.apply(row);
            if (value == null) return null;
            total = total.add(new BigDecimal(value));
        }
        return plain(total);
    }

    /** 裁剪来源量 -> 根据真实净入计算完工 -> 按生产行对应的用料逐项核对齐料。 */
    void project(OrderTrackVO row, Set<String> access, LocalDate today) {
        // 原业务有权不能绕开进度报表的独立列授权。
        if (!access.contains("issuedQty")) row.setIssuedQty(null);
        if (!access.contains("scheduledQty")) row.setScheduledQty(null);
        if (!access.contains("lastScheduledDate")) row.setLastScheduledDate(null);
        if (!access.contains("reportedQty")) row.setReportedQty(null);
        if (!access.contains("outsourcedQty")) row.setOutsourcedQty(null);
        if (!access.contains("stockInQty")) row.setStockInQty(null);
        // 缺库存来源或订单量时不生成差额、完工率和逾期状态。
        if (row.getQuantity() != null && row.getStockInQty() != null) {
            // 计划数量应为正，历史零数量不可作为百分比分母。
            BigDecimal planned = new BigDecimal(row.getQuantity());
            BigDecimal inbound = new BigDecimal(row.getStockInQty());
            if (planned.signum() > 0) {
                // 防止超量导致负欠交；百分比以实际数量计算，在未完成时不会四舍五入为 100%。
                BigDecimal pending = planned.subtract(inbound).max(BigDecimal.ZERO);
                if (access.contains("pendingQty")) row.setPendingQty(plain(pending));
                if (access.contains("completionRate")) {
                    row.setCompletionRate(plain(inbound.max(BigDecimal.ZERO).min(planned).movePointRight(2)
                            .divide(planned, PERCENT_SCALE, RoundingMode.DOWN)));
                }
                if (access.contains("completed")) row.setCompleted(pending.signum() == 0);
                if (access.contains("overdue") && row.getDueDate() != null) {
                    row.setOverdue(pending.signum() > 0 && row.getDueDate().isBefore(today));
                }
            }
        }
        // 无完整来源时不展示部分用料，防止将未授权数量误算为齐料。
        if (row.getMaterials() == null) return;
        if (access.contains("materialCount")) row.setMaterialCount(row.getMaterials().size());
        // 保留每个明细行与其用料的关系，受限的行不能用关联键还原。
        // 没有配码行权时不能通过 BOM 组合主键反推出明细关联。
        int position = 0;
        for (var material : row.getMaterials()) {
            if (access.contains("lines") && !Objects.equals(row.getId(), row.getOrderId())) {
                material.setProductionLineId(row.getId());
            } else if (!access.contains("lines")) {
                // 仅限本次只读详情列表展示，不是可用于转单或选择的来源键。
                material.setId(Integer.toString(++position));
                material.setProductionLineId(null);
            }
            // 防止通过需求量、已满足量或缺口反推隐藏字段。
            protect(material);
        }
        if (access.contains("readyCount") && row.getMaterials().stream().allMatch(item -> item.getReady() != null)) {
            // 区分无用料和真实已齐，空明细不能直接报齐料。
            int count = (int) row.getMaterials().stream().filter(OrderTrackMaterialVO::getReady).count();
            row.setReadyCount(count);
            if (access.contains("ready") && !row.getMaterials().isEmpty()) row.setReady(count == row.getMaterials().size());
        }
    }

    /** 按用料明细字段复核 -> 已计划量和已满足量缺任意查看权则不提供缺料推断。 */
    private void protect(OrderTrackMaterialVO row) {
        // 来源字段权限已在计划与库存读取时核对。
        if (!fields.canView(MATERIAL, "itemCode")) row.setItemCode(null);
        if (!fields.canView(MATERIAL, "itemName")) row.setItemName(null);
        if (!fields.canView(MATERIAL, "usageName")) row.setUsageName(null);
        if (!fields.canView(MATERIAL, "spec")) row.setSpec(null);
        if (!fields.canView(MATERIAL, "color")) row.setColor(null);
        if (!fields.canView(MATERIAL, "unitName")) row.setUnitName(null);
        if (!fields.canView(MATERIAL, "plannedQty")) row.setPlannedQty(null);
        if (!fields.canView(MATERIAL, "suppliedQty")) row.setSuppliedQty(null);
        if (!fields.canView(MATERIAL, "singleQty")) row.setSingleQty(null);
        if (row.getSingleQty() == null || row.getSuppliedQty() == null || !fields.canView(MATERIAL, "availableSets")) {
            row.setAvailableSets(null);
        }
        // 当数量未知，不能通过布尔标识重建差额符号。
        if (row.getPlannedQty() == null || row.getSuppliedQty() == null || !fields.canView(MATERIAL, "shortageQty")) {
            row.setShortageQty(null);
        }
        if (row.getPlannedQty() == null || row.getSuppliedQty() == null || !fields.canView(MATERIAL, "ready")) {
            row.setReady(null);
        }
    }

    /** 仅匹配授权后的文字，汇总时不可用单行内容探测受限的款号与 PO。 */
    static boolean keyword(OrderTrackQueryDTO query, OrderTrackVO row, Set<String> access) {
        if (StringUtils.isBlank(query.getKeyword())) return true;
        // 订单头和明细值已按各自来源权限投影。
        return Stream.of(row.getOrderNo(), row.getExternalNo(), row.getFactoryName(), row.getNodeName(), row.getNodeRemark(),
                        access.contains("skuBarcode") ? row.getSkuBarcode() : null,
                access.contains("salesSkuBarcode") ? row.getSalesSkuBarcode() : null,
                        access.contains("colorCode") ? row.getColorCode() : null,
                        access.contains("hideItems") ? null : row.getItemCode(),
                        access.contains("hideItems") ? null : row.getItemName(), access.contains("hidePo") ? null : row.getPo())
                .anyMatch(value -> Strings.CI.contains(value, query.getKeyword().strip()));
    }

    /** 校验状态条件 -> 匹配已授权文字 -> 对授权后的列执行表头过滤。 */
    static boolean matches(OrderTrackQueryDTO query, OrderTrackVO row) {
        return matches(query, row, Set.of());
    }

    /** 预筛和最终分行筛选使用同一组授权列，不把仅条码命中的行再次滤掉。 */
    static boolean matches(OrderTrackQueryDTO query, OrderTrackVO row, Set<String> access) {
        return conditions(query, row, access) && headers(query, row);
    }

    /** 单据范围条件与关键词在按厂汇总前生效。 */
    private static boolean conditions(OrderTrackQueryDTO query, OrderTrackVO row, Set<String> access) {
        // null 表示来源不完整，不能归入“否”。
        if (query.getReady() != null && !query.getReady().equals(row.getReady())) return false;
        if (query.getCompleted() != null && !query.getCompleted().equals(row.getCompleted())) return false;
        if (query.getOverdue() != null && !query.getOverdue().equals(row.getOverdue())) return false;
        // 剔除没有相应快照的订单，禁止回退其他节点或计入按厂汇总。
        if (StringUtils.isNotBlank(query.getMilestoneName()) && !query.getMilestoneName().strip().equals(row.getNodeName())) return false;
        // 未保存节点或未填计划的在办节点无法判断是否逾期，不应归入“否”。
        if (query.getMilestoneLate() != null && (row.getNodeState() == null
                || row.getPlannedDate() == null && row.getActualDate() == null
                || query.getMilestoneLate() != NODE_LATE.equals(row.getNodeState()))) return false;
        // 关键字按字面匹配，空列不参与。
        return keyword(query, row, access);
    }

    /** 表头条件使用最终展示行的值。 */
    private static boolean headers(OrderTrackQueryDTO query, OrderTrackVO row) {
        if (query.getHeaderFilters() == null) return true;
        for (var filter : query.getHeaderFilters()) {
            // 只读取静态白名单内已通过授权的列。
            Object value = COLUMNS.get(filter.getField()).apply(row);
            if (value == null) return false;
            if ("status".equals(filter.getField())) {
                // 支持输入中文业务状态或接口状态码。
                value = Status.valueOf(value.toString()).getDesc() + " " + value;
            }
            if (!Strings.CI.contains(value.toString(), filter.getTerm())) return false;
        }
        return true;
    }

    /** 白名单取值 -> 精确十进制或文本比较 -> 空值置后且同值保留稳定来源顺序。 */
    static void sort(OrderTrackQueryDTO query, List<OrderTrackVO> rows) {
        // 未指定表头排序时，沿用生产单倒序、单内配码顺序。
        var order = query.getHeaderSort();
        if (order == null) return;
        // 数量不使用浮点或字符串大小比较。
        String field = order.getField();
        boolean numeric = field.endsWith("Qty") || field.endsWith("Count") || field.equals("quantity")
                || field.equals("completionRate") || field.equals("cycleDays") || field.equals("price");
        Comparator<Object> compare = numeric ? Comparator.comparing(value -> new BigDecimal(value.toString()))
                : Comparator.comparing(Object::toString, String.CASE_INSENSITIVE_ORDER);
        // 仅接受服务端公开的字段映射。
        rows.sort(Comparator.comparing(COLUMNS.get(field), Comparator.nullsLast(order.getAsc() ? compare : compare.reversed())));
    }
}
