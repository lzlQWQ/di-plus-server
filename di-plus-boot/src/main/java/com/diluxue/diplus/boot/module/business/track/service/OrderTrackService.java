package com.diluxue.diplus.boot.module.business.track.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.track.domain.dto.query.OrderTrackQueryDTO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackExcelVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackMaterialVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackVO.Status;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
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
            Map.entry("itemCode", OrderTrackVO::getItemCode),
            Map.entry("itemName", OrderTrackVO::getItemName),
            Map.entry("po", OrderTrackVO::getPo),
            Map.entry("color", OrderTrackVO::getColor),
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
    private static void require(boolean granted) {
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
        extensions(page.getList());
        return page;
    }

    /** 使用生产订单主键 -> 同时加载单头、可见配码行和齐料明细 -> 缺权时按无记录处理。 */
    public OrderTrackVO queryDetail(Long id) {
        // 通过主单限定所有下钻明细来源。
        var query = new OrderTrackQueryDTO();
        query.setOrderId(id);
        // 与列表用相同的授权与数量算法。
        var rows = find(query, true);
        require(rows.size() == 1);
        // 同一单据只读取一次动态值。
        extensions(rows);
        return rows.getFirst();
    }

    /** 检查导出操作权 -> 按同一条件查全部行 -> 展开可见生产单动态列并翻译字典。 */
    public Sheet export(OrderTrackQueryDTO query) {
        // 直接调用服务同样检查授权。
        require(allowed("order:track:export") && allowed("order:productionorder:export"));
        // 完整结果集，不能使用当前分页代替。
        var rows = find(query, false);
        check(!rows.isEmpty(), "没有符合条件的生产订单进度");
        // 填好来源再按当前用户读取可见列。
        extensions(rows);
        var columns = new ArrayList<DynamicColumn>();
        for (var column : design.schema(PRODUCTION_ORDER.resource).fields()) {
            if (column.field().detail()) continue;
            // 只附加单头值，不能把没有逐行绑定的明细混入。
            String code = column.field().code();
            // 显示已授权的字典、人员等标签，保留数字精度。
            var values = rows.stream().map(row -> PageWorkbook.display(column,
                    row.getExtensions() == null ? null : row.getExtensions().get(code))).map(Object.class::cast).toList();
            columns.add(new DynamicColumn(column.field().name() + " [" + code + "]", values));
        }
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

    /** 交集报表及来源字段 -> 封闭计算依赖 -> 复核直接与表头过滤。 */
    Set<String> visible(OrderTrackQueryDTO query) {
        // 源单必需能打开，款号也要有查阅权限，明细行不能放宽来源范围。
        require(allowed("order:track:query") && allowed("order:productionorder:query")
                && fields.canView(LINE, "itemId") && fields.canView(PRODUCTION_ORDER.resource, "lines")
                && fields.canView(PRODUCTION_ORDER.resource, "orderNo") && fields.canView(PRODUCTION_ORDER.resource, "status"));
        // 验证表头列名、排序方向及可见性。
        PageUtil.validateHeaders(query);
        // 整个请求固定一次可用字段集合。
        var allowed = new HashSet<>(COLUMNS.keySet());
        allowed.addAll(List.of("lines", "materials", "completed", "overdue", "ready"));
        allowed.removeIf(key -> !fields.canView(TRACK, key));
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
        require(query.getCompleted() == null || allowed.contains("completed") && !allowed.contains("hideTotal"));
        require(query.getOverdue() == null || allowed.contains("overdue") && !allowed.contains("hideTotal"));
        require(query.getReady() == null || allowed.contains("ready"));
        require(query.getDateStart() == null && query.getDateEnd() == null || allowed.contains("dueDate"));
        if (query.getHeaderFilters() != null) {
            // 请求中的列名已由 PageUtil 验证，此处补来源复核。
            query.getHeaderFilters().forEach(filter -> require(allowed.contains(filter.getField())));
        }
        if (query.getHeaderSort() != null) require(allowed.contains(query.getHeaderSort().getField()));
        return allowed;
    }

    /** 按原单范围和动态条件分批读取 -> 核对真实款号 -> 汇总完整订单 -> 裁剪后再做跨表条件和排序。 */
    private List<OrderTrackVO> find(OrderTrackQueryDTO query, boolean detail) {
        // 只记录维度，不能记录用户筛选文本或动态值。
        log.info("生产订单进度 - 查询, split: {}", Boolean.TRUE.equals(query.getSplit()));
        // 先复核条件使用权，避免在后续 SQL 中引用不可见字段。
        var access = visible(query);
        check(query.getDateStart() == null || query.getDateEnd() == null
                || !query.getDateStart().isAfter(query.getDateEnd()), "请核对交货日期范围");
        // 全部页批次共用一个业务日期，避免跨午夜切换逾期结果。
        LocalDate today = DateUtil.today();
        // 按主键倒序推进，避免大偏移量。
        Long before = null;
        var result = new ArrayList<OrderTrackVO>();
        do {
            // 仅选报表所需列，排除单头费用、人员、联系方式和其他无关快照。
            var filter = Wrappers.lambdaQuery(TradeOrderEntity.class)
                    .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo, TradeOrderEntity::getExternalNo,
                            TradeOrderEntity::getOrderDate, TradeOrderEntity::getDeliveryDate, TradeOrderEntity::getStatus)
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
            var groups = rows(batch, access, query);
            for (var head : batch) {
                // 一个订单包含范围外款号时，不显示不完整的总量。
                var children = groups.get(head.getId());
                if (children == null || children.isEmpty()) continue;
                // 未授权数据不得用作派生量。
                for (var row : children) {
                    project(row, access, today);
                }
                if (Boolean.TRUE.equals(query.getSplit())) {
                    // 单行匹配，仅过滤可见值，列表不携带详情数组。
                    for (var row : children) {
                        row.setMaterials(null);
                        if (matches(query, row)) result.add(row);
                    }
                } else {
                    // 先按真实订单行归集再应用关键词，避免筛掉其他配码行导致数量失真。
                    var summary = summary(head, children, access);
                    project(summary, access, today);
                    if (detail && access.contains("lines")) {
                        // 齐料明细在单头只传一份，按 productionLineId 回指配码行。
                        children.forEach(row -> row.setMaterials(null));
                        summary.setLines(children);
                    }
                    if (!detail) summary.setMaterials(null);
                    if (matches(query, summary)) result.add(summary);
                }
            }
            // 整批返回时才有下一批。
            before = batch.size() == CHUNK ? batch.getLast().getId() : null;
        } while (before != null);
        // 表头排序基于已裁剪结果，空值始终在最后。
        sort(query, result);
        return result;
    }

    /** 加载订单行 -> 确认每单的款号完整可见 -> 按真实行键批量写入来源量。 */
    private Map<Long, List<OrderTrackVO>> rows(List<TradeOrderEntity> batch, Set<String> access, OrderTrackQueryDTO query) {
        // 父单由已带范围的查询提供。
        var headers = batch.stream().collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
        // 取最小快照，保留原明细顺序，不能按同名、同色、同码合并不同的 PO。
        var raw = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getItemId,
                        OrderLineEntity::getItemCode, OrderLineEntity::getItemName, OrderLineEntity::getPo,
                        OrderLineEntity::getColor, OrderLineEntity::getSizeName, OrderLineEntity::getQuantity)
                .in(OrderLineEntity::getOrderId, headers.keySet())
                .orderByDesc(OrderLineEntity::getOrderId).orderByAsc(OrderLineEntity::getPositionNo, OrderLineEntity::getId));
        // 使用款号档案的原范围、操作和编码名称授权，仅读取实际存在的 ID。
        var visibleStyles = references.sourceStyles(raw.stream().map(OrderLineEntity::getItemId)
                .filter(Objects::nonNull).collect(Collectors.toSet()), false);
        // 记录缺失来源的订单，不以剩余明细伪造整单结果。
        var incomplete = raw.stream().filter(line -> !visibleStyles.containsKey(line.getItemId()))
                .map(OrderLineEntity::getOrderId).collect(Collectors.toSet());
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
            if (access.contains("size")) row.setSize(line.getSizeName());
            if (access.contains("quantity")) row.setQuantity(plain(line.getQuantity()));
            // 同行对象同时送入两类计算，来源不明时保留未知。
            byId.put(line.getId(), row);
            grouped.computeIfAbsent(line.getOrderId(), ignored -> new ArrayList<>()).add(row);
        }
        if (StringUtils.isNotBlank(query.getKeyword())) {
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
            byId.values().removeIf(row -> !originals.containsKey(row.getOrderId()));
            if (byId.isEmpty()) return grouped;
            // 所有统计来源独立验权，不能拿制单代替入库量。
            if (access.contains("issuedQty") || access.contains("scheduledQty") || access.contains("reportedQty")
                    || access.contains("outsourcedQty") || access.contains("stockInQty")) execution.fill(byId, originals);
            // 无明细查看权不读取任何用量。
            if (access.contains("materials")) readiness.fill(byId);
        }
        return grouped;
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
        if (!fields.canView(MATERIAL, "spec")) row.setSpec(null);
        if (!fields.canView(MATERIAL, "color")) row.setColor(null);
        if (!fields.canView(MATERIAL, "unitName")) row.setUnitName(null);
        if (!fields.canView(MATERIAL, "plannedQty")) row.setPlannedQty(null);
        if (!fields.canView(MATERIAL, "suppliedQty")) row.setSuppliedQty(null);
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
        return Stream.of(row.getOrderNo(), row.getExternalNo(), access.contains("hideItems") ? null : row.getItemCode(),
                        access.contains("hideItems") ? null : row.getItemName(), access.contains("hidePo") ? null : row.getPo())
                .anyMatch(value -> Strings.CI.contains(value, query.getKeyword().strip()));
    }

    /** 校验状态条件 -> 匹配已授权文字 -> 对授权后的列执行表头过滤。 */
    static boolean matches(OrderTrackQueryDTO query, OrderTrackVO row) {
        // null 表示来源不完整，不能归入“否”。
        if (query.getReady() != null && !query.getReady().equals(row.getReady())) return false;
        if (query.getCompleted() != null && !query.getCompleted().equals(row.getCompleted())) return false;
        if (query.getOverdue() != null && !query.getOverdue().equals(row.getOverdue())) return false;
        // 关键字按字面匹配，空列不参与。
        if (!keyword(query, row, Set.of())) return false;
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
                || field.equals("completionRate");
        Comparator<Object> compare = numeric ? Comparator.comparing(value -> new BigDecimal(value.toString()))
                : Comparator.comparing(Object::toString, String.CASE_INSENSITIVE_ORDER);
        // 仅接受服务端公开的字段映射。
        rows.sort(Comparator.comparing(COLUMNS.get(field), Comparator.nullsLast(order.getAsc() ? compare : compare.reversed())));
    }
}
