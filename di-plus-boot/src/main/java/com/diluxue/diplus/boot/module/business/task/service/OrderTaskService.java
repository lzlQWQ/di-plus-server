package com.diluxue.diplus.boot.module.business.task.service;

import com.diluxue.diplus.boot.module.business.order.dao.ProductionMilestoneDao;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionMilestoneEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageChannelEnum;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import com.diluxue.diplus.base.module.support.message.service.BusinessMessageService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.diluxue.diplus.boot.module.business.task.dao.OrderTaskDao;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderTaskActionDTO;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderTaskAddDTO;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderTaskUpdateDTO;
import com.diluxue.diplus.boot.module.business.task.domain.dto.query.OrderTaskQueryDTO;
import com.diluxue.diplus.boot.module.business.task.domain.entity.OrderTaskEntity;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderTaskExcelVO;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderTaskVO;

import static com.diluxue.diplus.boot.module.business.task.service.OrderTaskAccess.RESOURCE;
import static com.diluxue.diplus.boot.module.business.task.service.OrderTaskAccess.check;
import static com.diluxue.diplus.boot.module.business.task.service.OrderTaskAccess.permit;

/**
 * 任务指派、履约、催办和查询。新指派先锁人员，再按生产订单、任务的固定顺序上锁。
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
public class OrderTaskService {
    private static final String EXPIRED = "任务已变化或不在可办理范围内，请刷新";
    private static final Set<String> OPEN = Set.of("PENDING", "ACCEPTED");
    private static final int EXPORT_LIMIT = 1000;
    private static final Map<String, String> STATES = Map.of("PENDING", "待接收", "ACCEPTED", "已接收",
            "COMPLETED", "已完成", "CANCELLED", "已撤销");

    private final OrderTaskDao tasks;
    private final OrderTaskAccess access;
    private final OrderTaskAudit audit;
    private final TradeOrderDao orders;
    private final ProductionMilestoneDao milestones;
    private final UserService users;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final BusinessMessageService messages;
    private final BizNoUtil numbers;
    @Resource
    private StockReferences stock;

    /** 校验目标单填写权限 -> 复核在办任务、生产单及仓库 -> 返回领料通知草稿所需的来源。 */
    public OrderTaskVO.Transfer issue(Long id, Integer version, NoticeKind target) {
        // 面料与辅料独立授权，不能互相借权。
        permit(access.granted(target.permission + "query") && access.granted(target.permission + "add")
                && access.granted("order:materialplan:query") && access.granted("order:materialplan:transfer")
                && fields.canView("materialPlan", "orderNo") && fields.canView(target.resource, "status"));
        // 只允许目标单可录入的来源及仓库。
        for (var key : target.required) {
            permit(fields.canView(target.resource, key));
            fields.requireEdit(target.resource + "Create", key);
        }
        // 开放应用必须有原单查看与领料通知新增入口。
        RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
        RequestUtil.requireOpenRoute("POST /openapi/notice/" + target.name());
        // 版本与在办状态在原单和任务锁内复核。
        var task = lock(id, version, "issue");
        // 区分面辅料仓库用途。
        var name = access.warehouse(task.getWarehouseId(), target == NoticeKind.fabric ? "fabricissue" : "accessoryissue");
        // 本动作只加载草稿来源，配库、发料和过账沿用目标单的独立动作。
        return new OrderTaskVO.Transfer(task.getProductionId(), task.getWarehouseId(), name, List.of());
    }

    /** 核对自制入库权限 -> 复核报工与生产单归属 -> 仅返回实有剩余量的候选。 */
    public OrderTaskVO.Transfer receipt(Long id, Integer version, String keyword) {
        // 目标入口只允许自制成品，不能直接用生产数量代替报工。
        var target = StockKind.selfin;
        permit(access.granted(target.permission + "query") && access.granted(target.permission + "transfer")
                && access.granted(target.permission + "add") && fields.canView(target.resource, "status"));
        // 录入权限与目标表单保持一致。
        for (var key : target.required) {
            permit(fields.canView(target.resource, key));
            fields.requireEdit(target.resource + "Create", key);
        }
        for (var key : List.of("lines", "skuId")) {
            permit(fields.canView(target.resource, key));
            fields.requireEdit(target.resource + "Create", key);
        }
        // 不得借预览绕过应用的原单、报工和新建目标权限。
        permit(stock.visible(target, "skuId"));
        RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
        RequestUtil.requireOpenRoute("POST /openapi/stock/selfin");
        RequestUtil.requireOpenRoute("GET /openapi/stock/selfin/options/{field}");
        // 锁定任务期间重新校验启用、用途及可操作范围。
        var task = lock(id, version, "receipt");
        var name = access.warehouse(task.getWarehouseId(), "selfin");
        // 通过库存模块现有来源与余量校验，字段按原单权限裁剪。
        var reports = stock.taskProgress(task.getProductionId(), keyword).stream().map(row ->
                new OrderTaskVO.Progress((String) row.get("value"), (String) row.get("label"),
                        (String) row.get("styleId"), (String) row.get("styleName"), (String) row.get("skuId"),
                        (String) row.get("skuName"), (String) row.get("mpsLineId"), (String) row.get("mpsLineName"),
                        (String) row.get("po"), (String) row.get("color"), (String) row.get("size"),
                        (String) row.get("unit"), (String) row.get("available"))).toList();
        // 仅返回可预填内容，不改变任务状态或占用报工余量。
        return new OrderTaskVO.Transfer(task.getProductionId(), task.getWarehouseId(), name, reports);
    }

    /** 同一次查询内统一业务日期，待接收、已接收且过了截止日才计入逾期。 */
    static boolean overdue(String status, LocalDate due, LocalDate today) {
        return OPEN.contains(status) && due.isBefore(today);
    }

    /** 选单只提供允许指派的生产单。 */
    @Transactional(readOnly = true)
    public List<OrderTaskVO.Option> options(String keyword, Long id) {
        access.require("add");
        access.require("assign");
        access.writable("productionId", true);
        permit(access.sourceAllowed());
        var q = access.production(true).select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo)
                .eq(id != null, TradeOrderEntity::getId, id);
        if (keyword != null && !keyword.isBlank()) q.like(TradeOrderEntity::getOrderNo, keyword.strip());
        return orders.selectList(q.orderByDesc(TradeOrderEntity::getId).last("LIMIT 100")).stream()
                .map(source -> new OrderTaskVO.Option(source.getId(), source.getOrderNo())).toList();
    }

    /** 查询与导出共用筛选。本人办理例外不授予跨部门导出权限。 */
    private PageResult<OrderTaskVO> search(OrderTaskQueryDTO input, boolean export) {
        var q = access.scoped(!export);
        var today = DateUtil.today();
        if (input.getNumber() != null && !input.getNumber().isBlank()) {
            permit(fields.canView(RESOURCE, "number"));
            q.like(OrderTaskEntity::getNumber, input.getNumber().strip());
        }
        if (input.getProductionId() != null) {
            permit(access.sources(List.of(input.getProductionId())).contains(input.getProductionId()));
            q.eq(OrderTaskEntity::getProductionId, input.getProductionId());
        }
        if (input.getStatus() != null && !input.getStatus().isBlank()) {
            permit(fields.canView(RESOURCE, "status"));
            q.eq(OrderTaskEntity::getStatus, input.getStatus());
        }
        if (input.getDueStart() != null || input.getDueEnd() != null) {
            permit(fields.canView(RESOURCE, "dueDate"));
            check(input.getDueStart() == null || input.getDueEnd() == null || !input.getDueStart().isAfter(input.getDueEnd()),
                    "截止日期区间顺序不正确");
            q.ge(input.getDueStart() != null, OrderTaskEntity::getDueDate, input.getDueStart())
                    .le(input.getDueEnd() != null, OrderTaskEntity::getDueDate, input.getDueEnd());
        }
        if (Boolean.TRUE.equals(input.getMine())) q.eq(OrderTaskEntity::getAssigneeId, RequestUtil.getRequestUserId());
        if (Boolean.TRUE.equals(input.getOverdue())) {
            permit(canShowOverdue());
            q.in(OrderTaskEntity::getStatus, OPEN).lt(OrderTaskEntity::getDueDate, today);
        }
        design.restrict(q, RESOURCE, input.getExtensionFilter());
        PageUtil.applyHeaders(input, q, Map.ofEntries(
                Map.entry("number", OrderTaskEntity::getNumber),
                Map.entry("title", OrderTaskEntity::getTitle),
                Map.entry("status", OrderTaskEntity::getStatus),
                Map.entry("dueDate", OrderTaskEntity::getDueDate),
                Map.entry("remark", OrderTaskEntity::getRemark),
                Map.entry("receivedAt", OrderTaskEntity::getReceivedAt),
                Map.entry("completedAt", OrderTaskEntity::getCompletedAt),
                Map.entry("result", OrderTaskEntity::getResult),
                Map.entry("cancelReason", OrderTaskEntity::getCancelReason),
                Map.entry("cancelledAt", OrderTaskEntity::getCancelledAt),
                Map.entry("remindCount", OrderTaskEntity::getRemindCount),
                Map.entry("lastRemindAt", OrderTaskEntity::getLastRemindAt),
                Map.entry("createTime", OrderTaskEntity::getCreateTime),
                Map.entry("updateTime", OrderTaskEntity::getUpdateTime)),
                Map.of("status", "CASE status WHEN 'PENDING' THEN '待接收' WHEN 'ACCEPTED' THEN '已接收'"
                        + " WHEN 'COMPLETED' THEN '已完成' WHEN 'CANCELLED' THEN '已撤销' END"))
                .orderByDesc(OrderTaskEntity::getCreateTime, OrderTaskEntity::getId);
        var page = tasks.selectPage(new Page<>(export ? 1 : input.getPageNum(), export ? EXPORT_LIMIT + 1 : input.getPageSize()), q);
        if (export) check(page.getTotal() <= EXPORT_LIMIT && page.getRecords().size() == page.getTotal(),
                "单次最多导出 1000 条任务，请缩小范围");
        return PageUtil.convert2PageResult(page, project(page.getRecords(), today, false));
    }

    /** 派生逾期标志必须同时有权查看截止日期和状态。 */
    private boolean canShowOverdue() {
        return fields.canView(RESOURCE, "overdue") && fields.canView(RESOURCE, "dueDate") && fields.canView(RESOURCE, "status");
    }

    /** 按批复核生产单与人员可见范围 -> 清除无权查看的来源 -> 填充人员和动态字段。 */
    private List<OrderTaskVO> project(List<OrderTaskEntity> rows, LocalDate today, boolean detail) {
        if (rows.isEmpty()) return List.of();
        var names = access.names(rows.stream().map(OrderTaskEntity::getAssigneeId).distinct().toList());
        var visible = access.sources(rows.stream().map(OrderTaskEntity::getProductionId).distinct().toList());
        var managed = access.managed(tasks, rows.stream().filter(r -> visible.contains(r.getProductionId()))
                .map(OrderTaskEntity::getId).toList());
        boolean node = access.nodeAllowed();
        boolean showOverdue = canShowOverdue();
        // 仓库名称只在管理范围和来源单均可见时回显。
        var warehouses = access.warehouseNames(rows.stream().filter(row -> managed.contains(row.getId()))
                .map(OrderTaskEntity::getWarehouseId).filter(Objects::nonNull).distinct().toList());
        var result = rows.stream().map(row -> {
            var vo = new OrderTaskVO();
            BeanUtils.copyProperties(row, vo);
            vo.setMine(Objects.equals(row.getAssigneeId(), RequestUtil.getRequestUserId()));
            vo.setManageable(managed.contains(row.getId()));
            if (vo.getWarehouseId() != null && managed.contains(row.getId())) {
                // 不能由人员关联查看取得其他部门的仓库键。
                vo.setWarehouseName(warehouses.get(vo.getWarehouseId()));
            }
            if (vo.getWarehouseName() == null) vo.setWarehouseId(null);
            vo.setAssigneeName(names.get(row.getAssigneeId()));
            if (vo.getAssigneeName() == null) vo.setAssigneeId(null);
            if (!visible.contains(row.getProductionId())) {
                vo.setProductionId(null);
                vo.setProductionNo(null);
            }
            if (!node || vo.getProductionId() == null) {
                vo.setMilestoneId(null);
                vo.setNodeName(null);
            }
            if (showOverdue) vo.setOverdue(overdue(row.getStatus(), row.getDueDate(), today));
            return vo;
        }).toList();
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 校验筛选权限并分页查询。 */
    @Transactional(readOnly = true)
    public PageResult<OrderTaskVO> page(OrderTaskQueryDTO input) {
        check(input.getPageNum() > 0 && input.getPageNum() <= 1000000 && input.getPageSize() > 0 && input.getPageSize() <= 500,
                "分页范围无效");
        return search(input, false);
    }

    /** 由消息跳回时再次检查当前责任人，改派后旧收件人不能凭原消息读取详情。 */
    @Transactional(readOnly = true)
    public OrderTaskVO detail(Long id) {
        var row = tasks.selectOne(access.scoped(true).eq(OrderTaskEntity::getId, id));
        check(row != null, EXPIRED);
        return project(List.of(row), DateUtil.today(), true).get(0);
    }

    /** 检查历史权限、任务可见性和状态权 -> 提取最近动作。 */
    @Transactional(readOnly = true)
    public List<OrderTaskVO.History> history(Long id) {
        access.require("history");
        check(tasks.exists(access.scoped(true).eq(OrderTaskEntity::getId, id)), EXPIRED);
        return audit.history(id);
    }

    /** 文件固定列及扩展列按行对齐。 */
    public record ExportData(List<OrderTaskExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /**
     * 取授权数据 -> 翻译状态 -> 按只读报表口径加载扩展列。
     * @param input 当前任务列表的筛选条件
     * @return 与检索结果逐行对应的任务及动态列
     */
    @Transactional(readOnly = true)
    public ExportData exportRows(OrderTaskQueryDTO input) {
        access.require("export");
        var rows = search(input, true).getList();
        check(!rows.isEmpty(), "当前筛选没有可导出任务");
        var fixed = rows.stream().map(row -> {
            var value = new OrderTaskExcelVO();
            BeanUtils.copyProperties(row, value);
            value.setStatus(STATES.get(row.getStatus()));
            if (row.getOverdue() != null) value.setOverdue(row.getOverdue() ? "是" : "否");
            return value;
        }).toList();
        // 任务工作簿另行处理回填指令，列表导出只保留展示文字。
        var columns = design.schema(RESOURCE).fields().stream().filter(f -> !f.field().detail())
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.reportText(f, row.getExtensions() == null
                                ? null : row.getExtensions().get(f.field().code()))).toList())).toList();
        return new ExportData(fixed, columns);
    }

    /** 将站内信与任务写入同一事务，业务类型和数据主键只来自服务端。 */
    private void notifyUser(OrderTaskEntity row, Long userId, String title) {
        var message = new BusinessMessageSendDTO();
        message.setBusinessType(BusinessMessageBusinessTypeEnum.ORDER_TASK.getValue());
        message.setMessageChannel(BusinessMessageChannelEnum.MAIL.getValue());
        message.setReceiverUserType(UserTypeEnum.ADMIN_USER.getValue());
        message.setReceiverUserId(userId);
        message.setDataId(row.getId());
        message.setTitle(title);
        message.setContent("请前往订单任务查看，实际内容及操作以当前权限为准。");
        messages.sendMessage(message);
    }

    /** 仅绑定订单中已有的周期节点，不创建或修改节点、流程、周期。 */
    private void bindNode(OrderTaskEntity row) {
        if (row.getMilestoneId() == null) return;
        access.writable("milestoneId", true);
        permit(access.nodeAllowed());
        var node = milestones.selectOne(Wrappers.lambdaQuery(ProductionMilestoneEntity.class)
                .eq(ProductionMilestoneEntity::getId, row.getMilestoneId())
                .eq(ProductionMilestoneEntity::getOrderId, row.getProductionId()).last("FOR UPDATE"));
        check(node != null, "所选节点已变化，请重新选择生产订单");
        row.setNodeName(node.getNodeName());
    }

    /** 在来源锁内复核。已完成节点不能再次指派，撤销后允许重派；无节点按同名在办任务去重。 */
    private void unique(OrderTaskEntity row) {
        var q = Wrappers.lambdaQuery(OrderTaskEntity.class).eq(OrderTaskEntity::getProductionId, row.getProductionId())
                .ne(row.getId() != null, OrderTaskEntity::getId, row.getId());
        if (row.getMilestoneId() != null) {
            q.eq(OrderTaskEntity::getMilestoneId, row.getMilestoneId()).ne(OrderTaskEntity::getStatus, "CANCELLED");
        } else {
            q.isNull(OrderTaskEntity::getMilestoneId).eq(OrderTaskEntity::getTitle, row.getTitle())
                    .in(OrderTaskEntity::getStatus, OPEN);
        }
        check(!tasks.exists(q), "生产单已有相同任务，请查看原任务");
    }

    /** 核验来源、人员和字段 -> 新建待接收任务 -> 保存扩展并发送站内信。 */
    public Long create(OrderTaskAddDTO input) {
        access.require("add");
        access.require("assign");
        for (String key : List.of("productionId", "title", "assigneeId", "dueDate")) access.writable(key, true);
        if (input.getRemark() != null) access.writable("remark", true);
        var row = new OrderTaskEntity();
        BeanUtils.copyProperties(input, row);
        row.setDepartmentId(access.department());
        access.lockAssignee(row.getAssigneeId());
        var source = access.lockSource(input.getProductionId(), false, true);
        row.setProductionNo(source.getOrderNo());
        row.setTitle(input.getTitle().strip());
        row.setStatus("PENDING");
        row.setRemindCount(0);
        row.setVersion(0);
        row.setDeleted(false);
        bindNode(row);
        unique(row);
        design.validateRequired(RESOURCE, row, null);
        RequestUtil.verifyCurrentSession();
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.ORDER_TASK));
        check(tasks.insert(row) == 1, "任务新建失败");
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        notifyUser(row, row.getAssigneeId(), "您有新的订单任务");
        audit.record(row.getId(), 0, null, row.getStatus(), "新建并指派订单任务");
        return row.getId();
    }

    /** 先用范围查来源，再按生产单、任务的固定顺序加锁并核对版本，防止并发改派后误办。 */
    private OrderTaskEntity lock(Long id, Integer version, String action) {
        access.require(action);
        boolean personal = "receive".equals(action) || "complete".equals(action);
        var key = tasks.selectOne(access.target(id, personal).select(OrderTaskEntity::getProductionId));
        check(key != null, EXPIRED);
        access.lockSource(key.getProductionId(), personal, !"cancel".equals(action));
        var row = tasks.selectOne(access.target(id, personal).eq(OrderTaskEntity::getProductionId, key.getProductionId())
                .last("FOR UPDATE"));
        check(row != null && (version == null || version.equals(row.getVersion())), EXPIRED);
        check(OPEN.contains(row.getStatus()), "已完成或已撤销的任务不能再次办理");
        return row;
    }

    /**
     * 先依办理人范围确定来源，再按主键升序锁住来源和任务，防止反序多选相互等待。
     * 锁后重新核验版本、归属和状态，整批通过才按请求顺序写入、审计和投递站内信。
     */
    private List<OrderTaskEntity> lockBatch(List<OrderTaskActionDTO.Command> commands, String action) {
        access.require(action);
        check(commands != null && !commands.isEmpty() && commands.size() <= 50, "每批请选择 1 至 50 条任务");
        var ids = commands.stream().map(OrderTaskActionDTO.Command::id).distinct().toList();
        check(ids.size() == commands.size(), "请勿重复选择任务");
        boolean personal = "receive".equals(action) || "complete".equals(action);
        var keys = tasks.selectList(access.targets(personal).in(OrderTaskEntity::getId, ids)
                .select(OrderTaskEntity::getId, OrderTaskEntity::getProductionId));
        check(keys.size() == ids.size(), EXPIRED);
        var sources = new HashMap<Long, Long>();
        keys.forEach(row -> sources.put(row.getId(), row.getProductionId()));
        sources.values().stream().distinct().sorted().forEach(id -> access.lockSource(id, personal, true));
        var locked = tasks.selectList(access.targets(personal).in(OrderTaskEntity::getId, ids)
                .orderByAsc(OrderTaskEntity::getId).last("FOR UPDATE"));
        var byId = new HashMap<Long, OrderTaskEntity>();
        locked.forEach(row -> byId.put(row.getId(), row));
        return commands.stream().map(command -> {
            var row = byId.get(command.id());
            check(row != null && command.version() != null && command.version().equals(row.getVersion())
                    && Objects.equals(sources.get(command.id()), row.getProductionId()), EXPIRED);
            check(OPEN.contains(row.getStatus()), "已完成或已撤销的任务不能再次办理");
            return row;
        }).toList();
    }

    /** 按动作构造原始授权条件 -> 版本及状态条件更新 -> 保存审计摘要。 */
    private Long persist(OrderTaskEntity row, String previous, boolean personal, String operation) {
        RequestUtil.verifyCurrentSession();
        var q = access.target(row.getId(), personal).eq(OrderTaskEntity::getStatus, previous);
        // 锁后实体仍带旧审计信息，清空后交给公共填充器写入本次操作人员与时间。
        row.setUpdateBy(null);
        row.setUpdateTime(null);
        check(tasks.update(row, q) == 1, EXPIRED);
        audit.record(row.getId(), row.getVersion(), previous, row.getStatus(), operation);
        log.info("订单任务 - 操作完成，动作 {}，版本 {}", operation, row.getVersion());
        return row.getId();
    }

    /** 复核仓库修改权 -> 锁定生产单与全部在办任务 -> 只更新实际变更并逐条审计。 */
    public List<String> warehouses(OrderTaskActionDTO.Warehouses input) {
        // 写仓库不属于一般编辑动作。
        access.writable("warehouseId", false);
        RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
        // 按固定顺序锁定每个来源及任务。
        var rows = lockBatch(input.tasks(), "warehouse");
        // 同批共享一个经过授权的仓库。
        access.warehouse(input.warehouseId(), null);
        for (var row : rows) {
            if (input.warehouseId().equals(row.getWarehouseId())) continue;
            if (row.getWarehouseId() != null) {
                // 禁止越权覆盖已经撤销操作范围的旧仓。
                access.warehouse(row.getWarehouseId(), null);
            }
            // 沿用状态、版本及原始管理范围条件更新。
            row.setWarehouseId(input.warehouseId());
            persist(row, row.getStatus(), false, "设置任务办理仓库");
        }
        // 仅返回调用方提交的定位主键。
        return rows.stream().map(row -> row.getId().toString()).toList();
    }

    /** 合并本次显式提交字段，禁止普通编辑改派或变更状态。 */
    public Long update(OrderTaskUpdateDTO input) {
        var row = lock(input.getId(), input.getVersion(), "update");
        var old = new OrderTaskUpdateDTO();
        BeanUtils.copyProperties(row, old);
        var merged = fields.merge(old, input);
        var next = new OrderTaskEntity();
        BeanUtils.copyProperties(row, next);
        next.setTitle(merged.getTitle().strip());
        next.setDueDate(merged.getDueDate());
        next.setRemark(merged.getRemark());
        boolean renamed = !Objects.equals(row.getTitle(), next.getTitle());
        boolean changed = renamed || !Objects.equals(row.getDueDate(), next.getDueDate())
                || !Objects.equals(row.getRemark(), next.getRemark());
        if (renamed) unique(next);
        design.validateRequired(RESOURCE, next, row);
        RequestUtil.verifyCurrentSession();
        boolean extensions = design.save(RESOURCE, row.getId(), input.getExtensions(), false);
        if (!changed && !extensions) return null;
        return persist(next, row.getStatus(), false, "修改订单任务");
    }

    /** 锁定后重新校验新人员，复位本轮接收并分别通知新旧责任人。 */
    public Long assign(OrderTaskActionDTO.Assign input) {
        access.require("assign");
        access.writable("assigneeId", false);
        access.lockAssignee(input.assigneeId());
        var row = lock(input.id(), input.version(), "assign");
        var previous = row.getStatus();
        var before = row.getAssigneeId();
        reassign(row, input.assigneeId());
        persist(row, previous, false, "改派订单任务");
        notifyUser(row, before, "您负责的订单任务已改派");
        notifyUser(row, row.getAssigneeId(), "订单任务已改派给您");
        return row.getId();
    }

    /** 更换责任人后须由新人接收；旧责任人的接收时间不能沿用。 */
    static void reassign(OrderTaskEntity row, Long next) {
        check(!Objects.equals(row.getAssigneeId(), next), "请选择其他责任人");
        row.setAssigneeId(next);
        row.setReceivedAt(null);
        row.setStatus("PENDING");
    }

    /** 仅当前责任人本人可接收。 */
    public Long receive(OrderTaskActionDTO.Command input) {
        return receive(lock(input.id(), input.version(), "receive"));
    }

    /** 本人批量接收，沿用每项接收状态转换与变更审计。 */
    public List<String> batchReceive(OrderTaskActionDTO.Batch input) {
        return lockBatch(input.tasks(), "receive").stream().map(row -> receive(row).toString()).toList();
    }

    /** 对已锁定且属于当前责任人的任务记录接收时间。 */
    private Long receive(OrderTaskEntity row) {
        check("PENDING".equals(row.getStatus()), "仅待接收任务可以接收");
        row.setStatus("ACCEPTED");
        row.setReceivedAt(DateUtil.now());
        return persist(row, "PENDING", true, "接收订单任务");
    }

    /** 当前责任人提交结果，任务本身不重复执行原单审批、入库或结算。 */
    public Long complete(OrderTaskActionDTO.Complete input) {
        return complete(lock(input.id(), input.version(), "complete"), input.result());
    }

    /** 节点明细主键归属各自生产单，跨单批量完成按冻结的节点名称核对。 */
    public List<String> batchComplete(OrderTaskActionDTO.BatchComplete input) {
        var rows = lockBatch(input.tasks(), "complete");
        check(rows.stream().map(OrderTaskEntity::getNodeName).distinct().count() == 1, "批量完成请选择相同周期节点的任务");
        return rows.stream().map(row -> complete(row, input.result()).toString()).toList();
    }

    /** 校验已接收状态及结果写权 -> 保存完成记录 -> 站内提醒发起人。 */
    private Long complete(OrderTaskEntity row, String result) {
        check("ACCEPTED".equals(row.getStatus()), "请先接收任务");
        if (result != null) access.writable("result", false);
        row.setResult(result);
        row.setStatus("COMPLETED");
        row.setCompletedAt(DateUtil.now());
        persist(row, "ACCEPTED", true, "完成订单任务");
        notifyUser(row, row.getCreateBy(), "您发起的订单任务已完成");
        return row.getId();
    }

    /** 撤销保留原因和历史，同时解除在办占用。 */
    public Long cancel(OrderTaskActionDTO.Cancel input) {
        var row = lock(input.id(), input.version(), "cancel");
        access.writable("cancelReason", false);
        var previous = row.getStatus();
        row.setStatus("CANCELLED");
        row.setCancelReason(input.cancelReason().strip());
        row.setCancelledAt(DateUtil.now());
        persist(row, previous, false, "撤销订单任务");
        notifyUser(row, row.getAssigneeId(), "您负责的订单任务已撤销");
        return row.getId();
    }

    /** 每次人工催办仅向当前启用的责任人投递一次。 */
    public Long remind(OrderTaskActionDTO.Command input) {
        return remind(lock(input.id(), input.version(), "remind"));
    }

    /** 按原管理范围批量催办，每项重新核对责任人。 */
    public List<String> batchRemind(OrderTaskActionDTO.Batch input) {
        return lockBatch(input.tasks(), "remind").stream().map(row -> remind(row).toString()).toList();
    }

    /** 记录催办次数与时间 -> 站内提醒当前责任人。 */
    private Long remind(OrderTaskEntity row) {
        access.assignee(row.getAssigneeId());
        row.setLastRemindAt(DateUtil.now());
        row.setRemindCount(row.getRemindCount() + 1);
        persist(row, row.getStatus(), false, "催办订单任务");
        notifyUser(row, row.getAssigneeId(), "请及时办理订单任务");
        return row.getId();
    }

    /** 工作簿仅可访问原始授权记录，不能借本人任务扩展部门权限。 */
    @Transactional(readOnly = true)
    public List<Long> extensionIds(List<Long> subset) {
        if (subset != null && subset.isEmpty()) return List.of();
        var q = access.scoped(false).select(OrderTaskEntity::getId).in(subset != null, OrderTaskEntity::getId, subset);
        return tasks.selectList(q).stream().map(OrderTaskEntity::getId).toList();
    }

    /** 工作簿维护已有的外层事务和版本控制，锁内再次校验来源与任务状态。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void verifyExtensionUpdate(Long id) {
        lock(id, null, "update");
    }

    /** 工作簿实际修改后只记录版本，不向审计写入扩展内容。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordExtensionChange(Long id, int version) {
        audit.record(id, version, null, null, "修改订单任务动态字段");
    }
}
