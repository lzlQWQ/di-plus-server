package com.diluxue.diplus.boot.module.business.progress.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageChannelEnum;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import com.diluxue.diplus.base.module.support.message.service.BusinessMessageService;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.progress.dao.PurchaseProgressDao;
import com.diluxue.diplus.boot.module.business.progress.domain.dto.PurchaseProgressUpdateDTO;
import com.diluxue.diplus.boot.module.business.progress.domain.dto.PurchaseProgressNoteDTO;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.boot.module.business.progress.domain.dto.query.PurchaseProgressQueryDTO;
import com.diluxue.diplus.boot.module.business.progress.domain.entity.PurchaseProgressEvent;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressExcelVO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressVO;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/**
 * 采购进度按采购行查询，权限裁剪在筛选与分页之前。复核只追加行事件，不参与库存记账。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
public class PurchaseProgressService {
    /** 业务权限与状态转换一一对应，不接受来自请求体的任意动作。 */
    public enum Action {
        NOTE("remark"), REVIEW("review"), UNREVIEW("unreview"),
        REPLY("reply"), CANCEL_REPLY("cancelReply"), REMIND("remind"),
        CLOSE_LINE("closeLine"), REOPEN_LINE("reopenLine");
        final String permission;
        Action(String permission) { this.permission = permission; }
    }

    /** 只导出可见列，动态列按选定采购类别读取。 */
    public record Sheet(List<PurchaseProgressExcelVO> rows, List<DynamicColumn> columns) {}

    private static final int CHUNK = 500;
    private static final String RESOURCE = "purchaseProgress";
    private static final String PERMISSION = "order:purchaseprogress:";
    private static final List<OrderKind> TYPES = List.of(FABRIC_PURCHASE, ACCESSORY_PURCHASE);
    private static final List<String> STATES = List.of("APPROVED", "FINANCED", "CLOSED");
    private final TradeOrderDao orders;
    private final OrderLineDao lines;
    private final SupplyDao supply;
    private final PurchaseProgressDao events;
    private final UserDao users;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final PageDesignService design;
    private final ProgressSources sources;
    private final ProgressExecution execution;
    /** 采购行独立备注，与原五项跟进及复核记录分开管理。 */
    private final ReportNotes notes;
    /** 站内信和采购仓库复核沿用现有服务。 */
    private final BusinessMessageService messages;
    private final StockReferences stock;
    /** 公司发布的采购进度行备注资源。 */
    private static final String NOTE = "purchaseProgressNote";

    /** 区分超级管理员与实际请求的业务权限，开放接口沿用当前请求权限交集。 */
    static boolean allowed(String code) {
        var actor = RequestUtil.getRequestUser();
        if (actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag())) return true;
        var grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(code);
    }

    /** 未授权和记录不存在使用相同提示。 */
    private static void require(boolean condition) {
        if (!condition) throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对采购来源、记录范围和字段授权");
    }

    /** 十进制不舍入并压缩尾零。 */
    static String plain(BigDecimal number) {
        return number == null ? null : number.stripTrailingZeros().toPlainString();
    }

    /** 筛选并排序后分页，按实际返回的采购单头加载动态字段。 */
    @Transactional(readOnly = true)
    public PageResult<PurchaseProgressVO> queryPage(PurchaseProgressQueryDTO query) {
        check(query.getPageNum() > 0 && query.getPageNum() <= 1000000 && query.getPageSize() > 0
                && query.getPageSize() <= 500, "分页范围无效");
        // 只读引用键仅进入普通管理端分页，不参与导出、查证和通知。
        var rows = find(query, null, null, null, localReferences());
        var page = PageUtil.subListPage(query.getPageNum().intValue(), query.getPageSize().intValue(), rows);
        page.setPageSize(query.getPageSize());
        page.setEmptyFlag(page.getList().isEmpty());
        // 动态排序已经在分页之前按来源批量取过全部可见值。
        if (query.getAccessoryFlag() != null && query.getSourceSort() == null) fillExtensions(kind(query), page.getList());
        return page;
    }

    /** 下载同一结果集，来源扩展字段按业务词典展示。 */
    @Transactional(readOnly = true)
    public Sheet export(PurchaseProgressQueryDTO query) {
        require(allowed(PERMISSION + "export"));
        // 导出每个实际参与的采购类别均须复核来源导出权，避免跨分类绕开权限。
        for (var source : TYPES) {
            if (query.getAccessoryFlag() != null && source != kind(query) || !sources.query(source)) continue;
            require(allowed("order:" + source.resource.toLowerCase(Locale.ROOT) + ":export"));
        }
        var rows = find(query, null, null, null, false);
        check(!rows.isEmpty(), "没有符合条件的采购明细");
        var columns = new ArrayList<DynamicColumn>();
        if (query.getAccessoryFlag() != null) {
            var kind = kind(query);
            // 动态排序时沿用实际参与排序的来源快照。
            if (query.getSourceSort() == null) fillExtensions(kind, rows);
            for (var column : PageWorkbook.reportColumns(design.schema(kind.resource))) {
                String code = column.field().code();
                var values = new ArrayList<Object>(rows.size());
                for (var row : rows) {
                    values.add(PageWorkbook.reportText(column, row.getExtensions() == null ? null : row.getExtensions().get(code)));
                }
                columns.add(new DynamicColumn(column.field().name() + " [" + code + "]", values));
            }
        }
        // 只输出当前有权查看的独立备注，与已排序结果按行严格对齐。
        columns.addAll(notes.columns(NOTE, rows.stream().map(PurchaseProgressVO::getNote).toList()));
        return new Sheet(rows.stream().map(PurchaseProgressExcelVO::from).toList(), columns);
    }

    /** 单行详情与分页使用同一来源校验。 */
    @Transactional(readOnly = true)
    public PurchaseProgressVO queryDetail(Long id) {
        var query = new PurchaseProgressQueryDTO();
        // 详情按原采购行复核真实上游，不能用手输名称推断。
        var rows = find(query, id, null, null, localReferences());
        require(rows.size() == 1);
        var row = rows.getFirst();
        if (row.getAccessoryFlag() != null) fillExtensions(row.getAccessoryFlag() ? ACCESSORY_PURCHASE : FABRIC_PURCHASE, rows);
        return row;
    }

    /** 先查来源权限，再按修订号倒序返回快照。 */
    @Transactional(readOnly = true)
    public List<PurchaseProgressVO> queryHistory(Long id) {
        require(allowed(PERMISSION + "history"));
        var head = queryDetail(id);
        var past = events.selectList(Wrappers.lambdaQuery(PurchaseProgressEvent.class)
                .eq(PurchaseProgressEvent::getPurchaseId, id).eq(PurchaseProgressEvent::getOrderId, head.getOrderId())
                .orderByDesc(PurchaseProgressEvent::getRevision));
        var names = auditNames(past);
        var visible = visible();
        var list = new ArrayList<PurchaseProgressVO>();
        for (var event : past) {
            var row = new PurchaseProgressVO();
            row.setId(id);
            annotate(row, event, names, true);
            protect(row, visible);
            list.add(row);
        }
        return list;
    }

    /** 明确选择一个采购类型才可使用其来源筛选。 */
    private static OrderKind kind(PurchaseProgressQueryDTO query) {
        return Boolean.TRUE.equals(query.getAccessoryFlag()) ? ACCESSORY_PURCHASE : FABRIC_PURCHASE;
    }

    /** 从已裁剪的单头读取来源动态值，同一单头的多行只查一次。 */
    private void fillExtensions(OrderKind kind, List<PurchaseProgressVO> rows) {
        for (int start = 0; start < rows.size(); start += CHUNK) {
            var chunk = rows.subList(start, Math.min(start + CHUNK, rows.size()));
            var heads = new HashMap<Long, TradeOrderVO>();
            for (var row : chunk) {
                var source = new TradeOrderVO();
                source.setId(row.getOrderId());
                heads.put(source.getId(), source);
            }
            design.fill(kind.resource, List.copyOf(heads.values()));
            chunk.forEach(row -> row.setExtensions(heads.get(row.getOrderId()).getExtensions()));
        }
    }

    /** 限定管理端 -> 排除开放代理和非请求上下文，防止增加外部契约字段。 */
    private static boolean localReferences() {
        // 实际入口由认证拦截器写入，不接受浏览器自报身份。
        return RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null;
    }

    /**
     * 校验进度和采购授权 -> 约束已授权的供方与本分类物料 -> 按原进度范围批量查证。
     * @param query 服务端构造的采购类别和应交期
     * @param supplierId 组合对应的供应商
     * @param materialIds 分类映射和物料数据范围的交集
     * @return 已裁剪的进度行，权限不足时拒绝，不替代追溯各列的查看授权
     */
    @Transactional(readOnly = true)
    public List<PurchaseProgressVO> evidence(PurchaseProgressQueryDTO query, Long supplierId, Set<Long> materialIds) {
        // 不接受无边界的内部调用，也不沿用客户名称等可变文本做匹配。
        require(supplierId != null && query.getAccessoryFlag() != null && query.getDateStart() != null
                && query.getDateEnd() != null && sources.query(kind(query))
                && sources.see(kind(query).resource, "partyId", "deliveryDate")
                && sources.see(kind(query).resource + "Line", "dueDate") && sources.see(RESOURCE, "supplierName")
                && allowed("partner:supplier:query") && sources.see("partnerSupplier", "name"));
        // 无可见物料时不访问采购单表。
        return materialIds.isEmpty() ? List.of() : find(query, null, supplierId, materialIds, false);
    }

    /** 校验进度查询 -> 仅查证时按供方和物料收窄 -> 批量核对来源及仓库 -> 复用可见列过滤。 */
    private List<PurchaseProgressVO> find(PurchaseProgressQueryDTO query, Long lineId, Long supplierId,
                                          Set<Long> materialIds, boolean local) {
        require(allowed(PERMISSION + "query"));
        PageUtil.validateHeaders(query);
        // 备注、来源动态列、普通列的排序协议互斥。
        check(query.getNoteSort() == null && query.getNoteAsc() == null
                || StringUtils.isNotBlank(query.getNoteSort()) && query.getNoteAsc() != null
                && query.getHeaderSort() == null && query.getSourceSort() == null, "请仅指定一种排序并选择方向");
        var visible = visible();
        if (query.getAccessoryFlag() != null) require(visible.contains("accessoryFlag"));
        if (query.getReviewed() != null) require(visible.contains("reviewed"));
        // “已催复”和“未催复”均会透露当前进度快照，列表与导出在筛选前统一核验。
        if (query.getReminded() != null) require(visible.contains("replyRemindedAt"));
        if (query.getPending() != null || query.getOverdue() != null) require(visible.contains("pendingQty"));
        if (query.getOverdue() != null) require(visible.contains("delayDays"));
        if (query.getDateStart() != null || query.getDateEnd() != null) require(visible.contains("dueDate"));
        check(query.getDateStart() == null || query.getDateEnd() == null || !query.getDateStart().isAfter(query.getDateEnd()),
                "请检查交期范围");
        check(StringUtils.isBlank(query.getExtensionFilter()) || query.getAccessoryFlag() != null, "使用动态筛选前请选择面料或辅料");
        // 不把不同单据的同名字段混排，也不允许使用未获授权的采购类型。
        if (query.getSourceSort() != null || query.getSourceAsc() != null) {
            check(query.getAccessoryFlag() != null && query.getHeaderSort() == null
                    && StringUtils.isNotBlank(query.getSourceSort()) && query.getSourceAsc() != null,
                    "请选定面料或辅料，并仅指定一种排序");
            require(sources.query(kind(query)));
        }
        // 派生列除自身授权外，还需要可见的基础列。
        if (query.getHeaderFilters() != null) query.getHeaderFilters().forEach(filter -> require(visible.contains(filter.getField())));
        if (query.getHeaderSort() != null) require(visible.contains(query.getHeaderSort().getField()));
        if (lineId != null) {
            var line = lines.selectOne(Wrappers.lambdaQuery(OrderLineEntity.class)
                    .select(OrderLineEntity::getOrderId).eq(OrderLineEntity::getId, lineId));
            require(line != null);
            query.setOrderId(line.getOrderId());
        }
        var result = new ArrayList<PurchaseProgressVO>();
        LocalDate today = DateUtil.today();
        for (var kind : TYPES) {
            if (query.getAccessoryFlag() != null && kind != kind(query) || !sources.query(kind)) continue;
            // 按主键游标分批，不用第二页开始的 offset 反复扫描。两类来源各自应用真实记录范围。
            Long before = null;
            do {
                var q = Wrappers.lambdaQuery(TradeOrderEntity.class)
                        .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo, TradeOrderEntity::getPartyId,
                                TradeOrderEntity::getPartyName, TradeOrderEntity::getStatus, TradeOrderEntity::getOrderDate,
                                TradeOrderEntity::getDeliveryDate, TradeOrderEntity::getVersion)
                        .eq(TradeOrderEntity::getKind, kind.name()).in(TradeOrderEntity::getStatus, STATES)
                        .eq(supplierId != null, TradeOrderEntity::getPartyId, supplierId)
                        .eq(query.getOrderId() != null, TradeOrderEntity::getId, query.getOrderId())
                        .lt(before != null, TradeOrderEntity::getId, before).orderByDesc(TradeOrderEntity::getId);
                if (StringUtils.isNotBlank(query.getExtensionFilter())) design.restrict(q, kind.resource, query.getExtensionFilter());
                var batch = orders.selectPage(new Page<>(1, CHUNK, false),
                        scopes.read(q, kind.scope, TradeOrderEntity::getDepartmentId)).getRecords();
                if (batch.isEmpty()) break;
                var heads = batch.stream().collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
                var writable = writable(kind, heads.keySet()).keySet();
                var children = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                        .in(OrderLineEntity::getOrderId, heads.keySet()).eq(lineId != null, OrderLineEntity::getId, lineId)
                        .orderByDesc(OrderLineEntity::getOrderId).orderByAsc(OrderLineEntity::getPositionNo, OrderLineEntity::getId));
                // 在批量溯源之前剔除其他分类与非本期明细，避免大分类逐行回查或生成超长 IN 列表。
                if (materialIds != null) {
                    children = children.stream().filter(line -> materialIds.contains(line.getItemId())).filter(line -> {
                        // 证据调用已要求两级交期均可见，复用原单明细优先口径。
                        var due = line.getDueDate() == null ? heads.get(line.getOrderId()).getDeliveryDate() : line.getDueDate();
                        return due != null && !due.isBefore(query.getDateStart()) && !due.isAfter(query.getDateEnd());
                    }).toList();
                }
                for (int i = 0; i < children.size(); i += CHUNK) {
                    var materials = sources.materials(kind, children.subList(i, Math.min(i + CHUNK, children.size())));
                    if (materials.isEmpty()) continue;
                    // 只有真实采购明细通过原物料范围，且目标面辅类别字段可见时才附加只读来源。
                    var rows = sources.rows(kind, heads, materials, writable, local && visible.contains("accessoryFlag"));
                    // 禁止档案失效、身份不一致或关联名称不可见的原单通过组合反向归集。
                    if (supplierId != null) rows.values().removeIf(row -> StringUtils.isBlank(row.getSupplierName()));
                    if (rows.isEmpty()) continue;
                    // 查证调用和单行详情才加载可见追溯，权限与原采购进度详情一致。
                    execution.fill(kind, rows, (lineId != null || supplierId != null) && visible.contains("traces"), today);
                    var latest = events.latest(rows.keySet());
                    var names = auditNames(latest);
                    for (var event : latest) annotate(rows.get(event.getPurchaseId()), event, names, false);
                    for (var row : rows.values()) {
                        protect(row, visible);
                        if (ProgressFilters.matches(query, row)) result.add(row);
                    }
                }
                before = batch.size() < CHUNK ? null : batch.getLast().getId();
            } while (before != null);
        }
        result.sort(Comparator.comparing(PurchaseProgressVO::getOrderId).reversed());
        // 内部证据只引用受控的原始列，不加载个人备注、动态列和自定义排序。
        if (supplierId != null) return result;
        // 按单头和采购行的真实主键组合关联，查询结果先脱敏再筛选。
        var values = notes.read(NOTE, result.stream().map(row -> row.getOrderId() + ":" + row.getId()).toList());
        result.forEach(row -> row.setNote(values.get(row.getOrderId() + ":" + row.getId())));
        notes.restrict(NOTE, result, PurchaseProgressVO::getNote, query.getNoteFilter(), query.getNoteSort(), query.getNoteAsc());
        if (query.getSourceSort() == null) {
            ProgressFilters.sort(query, result);
        } else {
            // 对已授权的完整结果排序，覆盖分页外的记录，空值置后。
            var source = kind(query);
            fillExtensions(source, result);
            PageWorkbook.sortRows(result, design.schema(source.resource), query.getSourceSort(),
                    query.getSourceAsc(), PurchaseProgressVO::getExtensions);
        }
        return result;
    }

    /** 单独求取原始范围；本人关联扩展仅给予查阅。 */
    private Map<Long, TradeOrderEntity> writable(OrderKind kind, Set<Long> ids) {
        if (ids.isEmpty() || !sources.query(kind)) return Map.of();
        var filter = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getVersion, TradeOrderEntity::getKind,
                        TradeOrderEntity::getStatus, TradeOrderEntity::getWarehouse, TradeOrderEntity::getOwnerId)
                .eq(TradeOrderEntity::getKind, kind.name()).in(TradeOrderEntity::getStatus, STATES)
                .in(TradeOrderEntity::getId, ids);
        return orders.selectList(scopes.query(filter, kind.scope, TradeOrderEntity::getDepartmentId)).stream()
                .collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
    }

    /** 审计姓名仅依据业务审计字段，不输出员工主键，也不要求另开员工名册。 */
    private Map<Long, String> auditNames(List<PurchaseProgressEvent> rows) {
        var ids = new HashSet<Long>();
        for (var row : rows) {
            if (row.getReviewerId() != null) ids.add(row.getReviewerId());
            if (row.getCreateBy() != null) ids.add(row.getCreateBy());
        }
        var out = new HashMap<Long, String>();
        if (!ids.isEmpty()) users.selectList(Wrappers.lambdaQuery(UserEntity.class)
                        .select(UserEntity::getId, UserEntity::getRealName).in(UserEntity::getId, ids))
                .forEach(user -> out.put(user.getId(), user.getRealName()));
        return out;
    }

    /** 列表仅显示当前复核信息，历史动作与操作人另受历史查询权控制。 */
    private static void annotate(PurchaseProgressVO row, PurchaseProgressEvent event, Map<Long, String> names, boolean history) {
        row.setReviewed(event.getReviewed());
        row.setRevision(event.getRevision());
        row.setReviewerName(names.get(event.getReviewerId()));
        row.setReviewTime(event.getReviewTime());
        row.setRemark1(event.getRemark1());
        row.setRemark2(event.getRemark2());
        row.setRemark3(event.getRemark3());
        row.setRemark4(event.getRemark4());
        row.setRemark5(event.getRemark5());
        row.setReplyOverDays(event.getReplyOverDays());
        row.setReplyPoints(event.getReplyPoints() == null ? null : event.getReplyPoints().stripTrailingZeros().toPlainString());
        row.setReplyReason(event.getReplyReason());
        row.setReplyRegisteredAt(event.getReplyRegisteredAt());
        row.setReplyRemindedAt(event.getReplyRemindedAt());
        row.setLineClosedAt(event.getLineClosedAt());
        row.setLineClosedBy(event.getLineClosedBy());
        row.setLineCloseReason(event.getLineCloseReason());
        // 结案后不再计入待交与未收，历史实收、入库、退货和占用均保持原值。
        if (!history && event.getLineClosedAt() != null) {
            if (row.getPendingQty() != null) row.setPendingQty("0");
            if (row.getTransitQty() != null) row.setTransitQty("0");
        }
        if (history) {
            row.setOperationTime(event.getCreateTime());
            row.setOperatorName(names.get(event.getCreateBy()));
            row.setAction(event.getAction());
        }
    }

    /** 每次请求只解析一次进度本身的可见列。派生量还须通过基础列权限。 */
    private Set<String> visible() {
        var visible = new HashSet<>(List.of(
                "accessoryFlag", "orderNo", "status", "orderDate", "supplierName", "itemCode",
                "itemName", "spec", "color", "unitName", "po", "productionNo",
                "requisitionNo", "shares", "plannedQty", "quantity", "deliveredQty", "receivedQty",
                "inspectedQty", "qualifiedQty", "rejectedQty", "rejectedReturnQty", "stockInQty", "returnedQty",
                "netQty", "transitQty", "reservedQty", "pendingQty", "dueDate", "lastReceiptDate",
                "delayDays", "reviewed", "reviewerName", "reviewTime", "remark1", "remark2",
                "remark3", "remark4", "remark5", "replyOverDays", "replyPoints", "replyReason",
                "replyRegisteredAt", "replyRemindedAt", "lineClosedAt", "lineClosedBy", "lineCloseReason", "action", "operatorName", "operationTime",
                "traces"));
        visible.removeIf(key -> !fields.canView(RESOURCE, key));
        if (!visible.containsAll(List.of("stockInQty", "returnedQty"))) visible.remove("netQty");
        if (!visible.containsAll(List.of("quantity", "netQty"))) visible.remove("pendingQty");
        if (!visible.containsAll(List.of("quantity", "receivedQty"))) visible.remove("transitQty");
        if (!visible.containsAll(List.of("dueDate", "lastReceiptDate", "pendingQty"))) visible.remove("delayDays");
        if (!visible.containsAll(List.of("inspectedQty", "rejectedQty"))) visible.remove("qualifiedQty");
        return visible;
    }

    /** 搜索、排序和导出前统一裁剪，禁止只依赖末端 JSON 序列化。 */
    private static void protect(PurchaseProgressVO row, Set<String> visible) {
        if (!visible.contains("accessoryFlag")) row.setAccessoryFlag(null);
        if (!visible.contains("orderNo")) row.setOrderNo(null);
        if (!visible.contains("status")) row.setStatus(null);
        if (!visible.contains("orderDate")) row.setOrderDate(null);
        if (!visible.contains("supplierName")) row.setSupplierName(null);
        if (!visible.contains("itemCode")) row.setItemCode(null);
        if (!visible.contains("itemName")) row.setItemName(null);
        if (!visible.contains("spec")) row.setSpec(null);
        if (!visible.contains("color")) row.setColor(null);
        if (!visible.contains("unitName")) row.setUnitName(null);
        if (!visible.contains("po")) row.setPo(null);
        if (!visible.contains("productionNo")) row.setProductionNo(null);
        if (!visible.contains("requisitionNo")) row.setRequisitionNo(null);
        // 不以未授权的隐藏列保留引用键。无面辅类型时不向其他页面暴露可错配的来源。
        if (row.getAccessoryFlag() == null || StringUtils.isBlank(row.getSupplierName())) row.setSupplierId(null);
        if (row.getAccessoryFlag() == null || StringUtils.isBlank(row.getItemCode()) && StringUtils.isBlank(row.getItemName())) {
            row.setMaterialId(null);
        }
        if (row.getAccessoryFlag() == null || StringUtils.isBlank(row.getProductionNo())) row.setProductionId(null);
        if (row.getAccessoryFlag() == null || StringUtils.isBlank(row.getRequisitionNo())) row.setRequisitionId(null);
        if (!visible.contains("shares")) row.setShares(null);
        if (!visible.contains("plannedQty")) row.setPlannedQty(null);
        if (!visible.contains("quantity")) row.setQuantity(null);
        if (!visible.contains("deliveredQty")) row.setDeliveredQty(null);
        if (!visible.contains("receivedQty")) row.setReceivedQty(null);
        if (!visible.contains("inspectedQty")) row.setInspectedQty(null);
        if (!visible.contains("qualifiedQty")) row.setQualifiedQty(null);
        if (!visible.contains("rejectedQty")) row.setRejectedQty(null);
        if (!visible.contains("rejectedReturnQty")) row.setRejectedReturnQty(null);
        if (!visible.contains("stockInQty")) row.setStockInQty(null);
        if (!visible.contains("returnedQty")) row.setReturnedQty(null);
        if (!visible.contains("netQty")) row.setNetQty(null);
        if (!visible.contains("transitQty")) row.setTransitQty(null);
        if (!visible.contains("reservedQty")) row.setReservedQty(null);
        if (!visible.contains("pendingQty")) row.setPendingQty(null);
        if (!visible.contains("dueDate")) row.setDueDate(null);
        if (!visible.contains("lastReceiptDate")) row.setLastReceiptDate(null);
        if (!visible.contains("delayDays")) row.setDelayDays(null);
        if (!visible.contains("reviewed")) row.setReviewed(null);
        if (!visible.contains("reviewerName")) row.setReviewerName(null);
        if (!visible.contains("reviewTime")) row.setReviewTime(null);
        if (!visible.contains("remark1")) row.setRemark1(null);
        if (!visible.contains("remark2")) row.setRemark2(null);
        if (!visible.contains("remark3")) row.setRemark3(null);
        if (!visible.contains("remark4")) row.setRemark4(null);
        if (!visible.contains("remark5")) row.setRemark5(null);
        if (!visible.contains("replyOverDays")) row.setReplyOverDays(null);
        if (!visible.contains("replyPoints")) row.setReplyPoints(null);
        if (!visible.contains("replyReason")) row.setReplyReason(null);
        if (!visible.contains("replyRegisteredAt")) row.setReplyRegisteredAt(null);
        if (!visible.contains("replyRemindedAt")) row.setReplyRemindedAt(null);
        if (!visible.contains("lineClosedAt")) row.setLineClosedAt(null);
        if (!visible.contains("lineClosedBy")) row.setLineClosedBy(null);
        if (!visible.contains("lineCloseReason")) row.setLineCloseReason(null);
        if (!visible.contains("action")) row.setAction(null);
        if (!visible.contains("operatorName")) row.setOperatorName(null);
        if (!visible.contains("operationTime")) row.setOperationTime(null);
        if (!visible.contains("traces")) row.setTraces(null);
    }

    /** 校验原始范围 -> 按单头主键升序锁定 -> 重读状态和版本 -> 追加审计快照，任何一行失败则全部回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void append(PurchaseProgressUpdateDTO body, Action action) {
        require(allowed(PERMISSION + "query") && allowed(PERMISSION + action.permission)
                && fields.canView(RESOURCE, "reviewed"));
        var inputs = new LinkedHashMap<Long, PurchaseProgressUpdateDTO.Row>();
        for (var row : body.getRows()) {
            check(inputs.put(row.getId(), row) == null, "请勿重复选择采购行");
            validateFields(action, row, fields);
        }
        var selected = selected(inputs.keySet());
        var orderIds = selected.stream().map(OrderLineEntity::getOrderId).collect(Collectors.toCollection(TreeSet::new));
        checkScope(selected, orderIds);
        for (var id : orderIds) require(supply.lockOrder(id) != null);
        // 锁定期间必须重新读取，防止待锁时主表撤审或明细替换。原单写入也使用单头锁。
        selected = selected(inputs.keySet());
        var heads = checkScope(selected, orderIds);
        if (Set.of(Action.REPLY, Action.CANCEL_REPLY, Action.REMIND, Action.CLOSE_LINE, Action.REOPEN_LINE).contains(action)) {
            for (var header : heads.values()) {
                var resource = OrderKind.valueOf(header.getKind()).resource;
                require(fields.canView(resource, "warehouse"));
                stock.requirePurchaseWarehouse(header.getWarehouse(), action != Action.CANCEL_REPLY);
                if (action == Action.REMIND) require(fields.canView(resource, "ownerId"));
                check(action == Action.CANCEL_REPLY || !"CLOSED".equals(header.getStatus()), "请先反结案采购单");
            }
        }
        // 全部采购单已加锁并复核操作仓。关行只阻止勾选行的在办物测，任何一行未完成时整批均不追加进度。
        if (action == Action.CLOSE_LINE) {
            check(!orders.hasUnfinishedPhysicalLines(inputs.keySet()), "选中行仍有待办理的物测，请先完成审核或作废送检");
        }
        var latest = events.latest(inputs.keySet()).stream()
                .collect(Collectors.toMap(PurchaseProgressEvent::getPurchaseId, Function.identity()));
        var now = LocalDateTime.now().withNano(0);
        var operator = RequestUtil.getRequestUserId();
        RequestUtil.verifyCurrentSession();
        for (var line : selected) {
            var input = inputs.get(line.getId());
            var previous = latest.get(line.getId());
            check(Objects.equals(heads.get(line.getOrderId()).getVersion(), input.getVersion()), "原采购单已变化，请刷新");
            var event = next(action, input, previous, line.getOrderId(), operator, now);
            if (action == Action.CLOSE_LINE) event.setLineClosedBy(RequestUtil.getRequestUser().getUserName());
            check(events.insert(event) == 1, "采购进度保存失败");
        }
        if (action == Action.REMIND) notifyOwners(heads.values());
    }

    /** 每名经办人一封站内信。复核人员有效性，不在消息中暴露采购或扣分内容。 */
    private void notifyOwners(Collection<TradeOrderEntity> orders) {
        var owners = orders.stream().map(TradeOrderEntity::getOwnerId).collect(Collectors.toSet());
        check(!owners.contains(null) && users.selectCount(Wrappers.lambdaQuery(UserEntity.class)
                        .in(UserEntity::getId, owners).eq(UserEntity::getDisabledFlag, false)) == owners.size(),
                "请确认采购经办人已设置且账号可用");
        var batch = new ArrayList<BusinessMessageSendDTO>();
        for (var owner : owners) {
            var message = new BusinessMessageSendDTO();
            // 经办人每批仍只收一封，进入报表后按当前来源和字段权限复查已催复行。
            message.setBusinessType(BusinessMessageBusinessTypeEnum.PURCHASE_REMINDER.getValue());
            message.setMessageChannel(BusinessMessageChannelEnum.MAIL.getValue());
            message.setReceiverUserType(UserTypeEnum.ADMIN_USER.getValue());
            message.setReceiverUserId(owner);
            message.setTitle("采购回复超时，请跟进");
            message.setContent("请进入采购明细进度报表，按站内催复时间查看待跟进明细。实际内容以当前权限为准。");
            batch.add(message);
        }
        messages.sendMessage(batch);
    }

    /** 按原采购范围锁单并复核明细和物料，独立备注不触发复核或库存变更。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void saveNote(PurchaseProgressNoteDTO body) {
        require(allowed(PERMISSION + "query") && allowed(PERMISSION + (body.getVersion() == 0 ? "noteAdd" : "noteUpdate")));
        // 锁前和锁后都校验真实归属、有效状态及物料可见性。
        var ids = Set.of(body.getId());
        var orders = Set.of(body.getOrderId());
        checkScope(selected(ids), orders);
        require(supply.lockOrder(body.getOrderId()) != null);
        checkScope(selected(ids), orders);
        RequestUtil.verifyCurrentSession();
        notes.save(NOTE, body.getOrderId() + ":" + body.getId(), body.getVersion(), body.getExtensions());
    }

    /** 只读取目标采购明细及物料身份，行被替换或删除时整批失败。 */
    private List<OrderLineEntity> selected(Set<Long> ids) {
        var selected = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getItemId)
                .in(OrderLineEntity::getId, ids));
        require(selected.size() == ids.size());
        return selected;
    }

    /** 原采购单数据范围与物料范围同时生效。 */
    private Map<Long, TradeOrderEntity> checkScope(List<OrderLineEntity> selected, Set<Long> orderIds) {
        var heads = new HashMap<Long, TradeOrderEntity>();
        for (var kind : TYPES) {
            var allowed = writable(kind, orderIds);
            if (allowed.isEmpty()) continue;
            var rows = selected.stream().filter(row -> allowed.containsKey(row.getOrderId())).toList();
            require(sources.materials(kind, rows).size() == rows.size());
            heads.putAll(allowed);
        }
        require(heads.size() == orderIds.size() && selected.stream().allMatch(row -> heads.containsKey(row.getOrderId())));
        return heads;
    }

    /** 仅接受有权编辑的备注列，状态端点禁止混入备注。 */
    static void validateFields(Action action, PurchaseProgressUpdateDTO.Row input, FieldAccess fields) {
        var values = Arrays.asList(input.getRemark1(), input.getRemark2(), input.getRemark3(), input.getRemark4(), input.getRemark5());
        if (Set.of(Action.REPLY, Action.CANCEL_REPLY, Action.REMIND).contains(action)) {
            require(fields.canView(RESOURCE, "replyRegisteredAt"));
        }
        if (action == Action.CLOSE_LINE || action == Action.REOPEN_LINE) {
            require(fields.canView(RESOURCE, "lineClosedAt") && fields.canView(RESOURCE, "lineCloseReason")
                    && fields.canEdit(RESOURCE, "lineCloseReason"));
        }
        check(action == Action.CLOSE_LINE || input.getLineCloseReason() == null, "当前操作不能填写行结案说明");
        if (action == Action.REPLY || action == Action.CANCEL_REPLY) {
            // 撤销也会清空当前快照。不能靠撤销或重登覆盖无权修改的扣分或原因。
            for (var key : List.of("replyOverDays", "replyPoints", "replyReason")) {
                require(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE, key));
            }
        } else if (action == Action.REMIND) {
            require(fields.canView(RESOURCE, "replyRemindedAt"));
        }
        if (action != Action.REPLY) {
            check(input.getReplyOverDays() == null && input.getReplyPoints() == null && input.getReplyReason() == null,
                    "当前操作不能修改超时登记");
        }
        boolean supplied = false;
        for (int i = 0; i < values.size(); i++) {
            if (values.get(i) == null) continue;
            check(action == Action.NOTE, "复核操作不能修改跟进备注");
            supplied = true;
            String key = "remark" + (i + 1);
            require(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE, key));
        }
        check(action != Action.NOTE || supplied, "请先填写要修改的跟进备注");
    }

    /** 校验行事件版本和动作合法性 -> 复制未提交列 -> 创建独立快照。 */
    static PurchaseProgressEvent next(Action action, PurchaseProgressUpdateDTO.Row input, PurchaseProgressEvent old,
                                      Long orderId, Long userId, LocalDateTime now) {
        int revision = old == null ? 0 : old.getRevision();
        check(input.getRevision() == revision, "采购进度已变化，请刷新后重试");
        if (old != null) require(orderId.equals(old.getOrderId()) && input.getId().equals(old.getPurchaseId()));
        boolean reviewed = old != null && Boolean.TRUE.equals(old.getReviewed());
        check(action == Action.UNREVIEW ? reviewed : !reviewed, reviewed ? "已复核，请先撤销复核" : "该行尚未复核");
        var event = new PurchaseProgressEvent();
        event.setPurchaseId(input.getId());
        event.setOrderId(orderId);
        event.setAction(action.name());
        event.setRevision(revision + 1);
        event.setReviewed(action == Action.REVIEW);
        if (action == Action.REVIEW) {
            event.setReviewerId(userId);
            event.setReviewTime(now);
        }
        event.setRemark1(note(input.getRemark1(), old == null ? null : old.getRemark1()));
        event.setRemark2(note(input.getRemark2(), old == null ? null : old.getRemark2()));
        event.setRemark3(note(input.getRemark3(), old == null ? null : old.getRemark3()));
        event.setRemark4(note(input.getRemark4(), old == null ? null : old.getRemark4()));
        event.setRemark5(note(input.getRemark5(), old == null ? null : old.getRemark5()));
        boolean closed = old != null && old.getLineClosedAt() != null;
        if (action == Action.CLOSE_LINE) {
            check(!closed, "该采购行已结案");
            event.setLineClosedAt(now);
            event.setLineCloseReason(StringUtils.stripToNull(input.getLineCloseReason()));
        } else if (action == Action.REOPEN_LINE) {
            check(closed, "该采购行尚未结案");
        } else if (closed) {
            check(action != Action.REMIND && action != Action.REPLY, "该采购行已结案，不能登记或催复");
            event.setLineClosedAt(old.getLineClosedAt());
            event.setLineClosedBy(old.getLineClosedBy());
            event.setLineCloseReason(old.getLineCloseReason());
        }
        boolean registered = old != null && old.getReplyRegisteredAt() != null;
        if (action == Action.REPLY) {
            check(!registered, "该行已登记回复超时，请先撤销登记");
            event.setReplyOverDays(input.getReplyOverDays() == null ? 2 : input.getReplyOverDays());
            event.setReplyPoints(input.getReplyPoints());
            event.setReplyReason(StringUtils.stripToNull(input.getReplyReason()));
            event.setReplyRegisteredAt(now);
        } else if (action == Action.CANCEL_REPLY) {
            check(registered, "该行尚未登记回复超时");
        } else {
            check(action != Action.REMIND || registered, "请先登记回复超时再催复");
            if (registered) {
                event.setReplyOverDays(old.getReplyOverDays());
                event.setReplyPoints(old.getReplyPoints());
                event.setReplyReason(old.getReplyReason());
                event.setReplyRegisteredAt(old.getReplyRegisteredAt());
                event.setReplyRemindedAt(action == Action.REMIND ? now : old.getReplyRemindedAt());
            }
        }
        return event;
    }

    /** null 为未提交，空白文本显式清空。 */
    private static String note(String input, String original) {
        return input == null ? original : StringUtils.stripToNull(input);
    }
}
