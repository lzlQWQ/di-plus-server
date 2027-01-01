package com.diluxue.diplus.boot.module.business.dispatch.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import com.diluxue.diplus.boot.module.business.dispatch.constant.DispatchAction;
import com.diluxue.diplus.boot.module.business.dispatch.constant.DispatchStatus;
import com.diluxue.diplus.boot.module.business.dispatch.dao.DispatchDao;
import com.diluxue.diplus.boot.module.business.dispatch.domain.dto.*;
import com.diluxue.diplus.boot.module.business.dispatch.domain.entity.DispatchEntity;
import com.diluxue.diplus.boot.module.business.dispatch.domain.vo.DispatchVO;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsStepDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsStep;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.quality.workshop.service.WorkshopService;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.track.service.OrderTrackService;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static com.diluxue.diplus.boot.module.business.dispatch.constant.DispatchStatus.*;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.DISPATCH_JOB;

/**
 * 工票日派工和交接，分派按工票锁串行，执行和反向操作与质检、入库、计件共用派工行锁。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DispatchService extends ServiceImpl<DispatchDao, DispatchEntity> implements PageRecords.ReferenceSource {
    /** 单据字段与动态设计共用资源。 */
    private static final String RESOURCE = "dispatchJob";
    /** 业务操作权限前缀。 */
    private static final String PREFIX = "dispatch:job:";
    /** 并发失败时要求重新打开原单。 */
    private static final String CONFLICT = "派工记录已变更，请刷新核对";
    /** 远程搜索的单次返回上限。 */
    private static final int OPTION_LIMIT = 100;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PageDesignService design;
    private final BizNoUtil numbers;
    private final CuttingService cutting;
    private final ProcessOperationDao processes;
    private final PersonnelService employees;
    private final ObjectProvider<WorkshopService> quality;
    private final ObjectProvider<WorkpayService> wages;
    private final ObjectProvider<StockService> stock;
    private final ObjectProvider<OrderTrackService> progress;
    private final AuditEventPublisher publisher;
    private final MpsService mps;
    private final MpsLineDao mpsLines;
    private final MpsStepDao mpsSteps;
    private final DispatchHandoverService handovers;

    /** 校验业务条件 -> 拒绝时仅记录不含输入原文的原因。 */
    static void check(boolean accepted, String reason) {
        if (!accepted) {
            // 不在日志中输出单号、人员或实际数量。
            log.error("工序派工 - 业务校验失败, 原因: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 检查授权边界 -> 范围外、不可见或不存在使用相同提示。 */
    static void permit(boolean allowed) {
        if (!allowed) {
            // 不暴露来源存在性。
            log.error("工序派工 - 拒绝访问, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对派工、工票、工序、员工和交接来源的操作、字段权限及范围");
        }
    }

    /** 加载当前有效身份及合并权限 -> 复核内部调用和开放平台代办权限。 */
    static boolean allowed(String permission) {
        // 不在不同调用人之间复用授权。
        var user = RequestUtil.getRequestUser();
        var grant = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grant != null && grant.getPermissionList() != null && grant.getPermissionList().contains(permission));
    }

    /** 复核所有来源模块及标签 -> 不得从库存投影反查未获授权的派工信息。 */
    private boolean mayReadSources() {
        // 姓名和工票号取建档业务值，审批和查询均须核对当前来源。
        return allowed(PREFIX + "query") && allowed("cutting:plan:query")
                && allowed("personnel:employee:query") && allowed(ProcessEnums.PERM_OPERATION_QUERY)
                && fields.canView("personnelEmployee", "name") && fields.canView("cuttingPlan", "ticketNo")
                && fields.canView(ProcessEnums.RESOURCE_PROCESS_OPERATION, "name");
    }

    /**
     * 汇总派工来源的授权。
     * 执行流程：依次收窄工票、工序、员工接口权限 -> 按最终交集核验来源操作及投影字段。
     * @throws BusinessException 任一来源操作或必要字段不可见
     */
    private void sources() {
        // 每条应用路径都可能收窄任一资源，不得使用最后一条路径生效前的字段判断。
        RequestUtil.requireOpenRoute("GET /openapi/cutting/plan/tickets");
        RequestUtil.requireOpenRoute("GET /openapi/process/operation/options");
        RequestUtil.requireOpenRoute("GET /openapi/business/personnel/employees/options");
        // 网页不切换权限来源，继续按当前操作者核验。
        permit(mayReadSources());
    }

    /** 逐一校验可见字段 -> 任一不可见时拒绝派生、过滤和下游引用。 */
    private void view(String... keys) {
        for (String key : keys) {
            // 服务间取数不经过 MVC 输出过滤，必须显式校验。
            permit(fields.canView(RESOURCE, key));
        }
    }

    /** 校验动作所需的实际填写列 -> 任一缺权时整单拒绝。 */
    private void edit(String... keys) {
        // 同时要求可见，包含外部代办。
        view(keys);
        for (String key : keys) {
            fields.requireEdit(RESOURCE, key);
        }
    }

    /** 先复核来源字段 -> 从各属域取可见范围 -> 在分页前限定原工票、工序和人员。 */
    private LambdaQueryWrapper<DispatchEntity> visible() {
        // 查询本域单据不得通过姓名排序或工票搜索绕开上游授权。
        sources();
        List<Long> tickets = cutting.ticketIds(null);
        List<Long> people = employees.visibleEmployeeIds();
        List<Long> operations = processes.selectList(Wrappers.lambdaQuery(ProcessOperationEntity.class)
                .select(ProcessOperationEntity::getId)).stream().map(ProcessOperationEntity::getId).toList();
        // 任一来源范围为空，禁止 MP 忽略空集合后意外扩大结果。
        var query = Wrappers.lambdaQuery(DispatchEntity.class);
        if (tickets.isEmpty() || people.isEmpty() || operations.isEmpty()) {
            return query.eq(DispatchEntity::getId, 0L);
        }
        return query.in(DispatchEntity::getTicketId, tickets).in(DispatchEntity::getEmployeeId, people)
                .in(DispatchEntity::getProcessId, operations)
                .and(w -> w.isNull(DispatchEntity::getReceiverId).or().in(DispatchEntity::getReceiverId, people));
    }

    /** 扫码或输入关键词 -> 对可见派工单号、工票号取并集。 */
    private void keyword(LambdaQueryWrapper<DispatchEntity> query, String text) {
        if (text == null || text.isBlank()) return;
        // 只允许搜索已授权的派工字段，保留前导零。
        view("number", "ticketId");
        String value = text.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        query.and(w -> w.like(DispatchEntity::getNumber, value).or().like(DispatchEntity::getTicketNumber, value));
    }

    /** 应用来源、状态、日期和动态条件 -> 校验表头 -> 按授权范围分页并批量加载扩展。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<DispatchVO> queryPage(DispatchQueryDTO input) {
        // 开放应用主动要求附加资料时，先取得全部来源的最终字段交集。
        boolean includeHandover = handovers.projection(Boolean.TRUE.equals(input.getHandoverDetails()));
        // 单据范围及权限在总数计算之前生效。
        var query = visible();
        keyword(query, input.getKeyword());
        if (input.getProductionId() != null) {
            // 从生产订单进度进入时只能缩小范围，空关联不能放宽到所有工票。
            view("ticketId");
            var ids = progress.getObject().ticketIds(input.getProductionId());
            if (ids.isEmpty()) query.eq(DispatchEntity::getId, 0L);
            else query.in(DispatchEntity::getTicketId, ids);
        }
        if (input.getStatus() != null) {
            view("status");
            query.eq(DispatchEntity::getStatus, input.getStatus().name());
        }
        if (input.getPlanDate() != null) {
            view("planDate");
            query.eq(DispatchEntity::getPlanDate, input.getPlanDate());
        }
        if (input.getExtensionFilter() != null && !input.getExtensionFilter().isBlank()) {
            design.restrict(query, RESOURCE, input.getExtensionFilter());
        }
        // 表头组件输入只映射预先登记的列。
        input.applyHeaders(query);
        input.setSortItemList(null);
        var page = super.page(PageUtil.convert2PageQuery(input), scopes.query(query, DISPATCH_JOB, DispatchEntity::getDepartmentId));
        var rows = page.getRecords().stream().map(this::project).toList();
        // 当前页工票统一取数，避免逐张派工单查询对应裁剪计划。
        attachTicketOwners(rows);
        // 只按本页已授权主键读取本轮交接信息。
        if (includeHandover) handovers.attach(rows);
        design.fill(RESOURCE, rows);
        return PageUtil.convert2PageResult(page, rows);
    }

    /** 复制单据白名单字段 -> 字段输出由 MVC 注册的 VO 裁剪。 */
    private DispatchVO project(DispatchEntity row) {
        // 不复制原始质检任务及审计人员主键。
        var vo = new DispatchVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }

    /** 按主键限定派工和来源范围 -> 读取公司字段。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DispatchVO queryDetail(Long id) {
        // 保留内部调用契约，不增加外部应用的隐式路径。
        return queryDetail(id, false);
    }

    /** 用户端展示本轮交接。开放应用显式请求附加信息后先收窄来源路径。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DispatchVO queryDetail(Long id, boolean requested) {
        // 附加路径在原查询之前生效，使所有读取字段共用最终授权。
        boolean includeHandover = handovers.projection(requested);
        // 历史记录仍按原工票及人员授权判断。
        var row = project(read(id, false));
        // 已复核派工和工票后，按可见工票键反查计划及制单键。
        attachTicketOwners(List.of(row));
        // 对缺权的一侧独立隐藏，休止状态不改写历史归属。
        if (includeHandover) handovers.attach(List.of(row));
        design.fill(RESOURCE, List.of(row));
        return row;
    }

    /**
     * 补充可见工票的真实归属。执行流程：非管理端、无工票查看权或空记录时不填 ->
     * 对可见派工单上的工票去重 -> 批量核对历史计划及制单 -> 缺失项不回显。
     * @param rows 当前有权读取的派工列表或详情
     */
    private void attachTicketOwners(List<DispatchVO> rows) {
        // 限管理端展示。委派应用即使有计划查询权也不改变原响应。
        if (rows.isEmpty() || RequestUtil.getInterfaceEntry() != ApiEntryEnum.ADMIN
                || RequestUtil.getOpenAccount() != null || !fields.canView(RESOURCE, "ticketId")) return;
        // 列表及详情都取真实工票键，不按工票号匹配历史单。
        var ids = rows.stream().map(DispatchVO::getTicketId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return;
        // 裁剪领域一次复核真实归属及计划、制单、排程的读取权限。
        var owners = cutting.ticketOwners(ids);
        for (var row : rows) {
            // 只能读取该行引用的历史工票，无归属时保留现有工票展示。
            var owner = owners.get(row.getTicketId());
            if (owner == null) continue;
            // 不追加配码、排程、金额或其他记录信息。
            row.setPlanId(owner.getId());
            row.setMpsId(owner.getMpsId());
        }
    }

    /** 按目标业务选择状态 -> 在有效来源范围内执行扫码搜索。 */
    public List<SelectOptionVO> options(String term, boolean inspection) {
        // 工序及员工标签用于同工票的多个派工记录消歧。
        view("number", "status", "processId", "employeeId");
        var query = visible().select(DispatchEntity::getId, DispatchEntity::getNumber,
                        DispatchEntity::getProcessName, DispatchEntity::getEmployeeName)
                .eq(DispatchEntity::getStatus, (inspection ? OFFLINE : RECEIVED).name());
        keyword(query, term);
        query.orderByDesc(DispatchEntity::getCreateTime, DispatchEntity::getId);
        return super.page(new Page<>(1, OPTION_LIMIT, false), scopes.query(query, DISPATCH_JOB, DispatchEntity::getDepartmentId))
                .getRecords().stream().map(r -> new SelectOptionVO(r.getId(),
                        r.getNumber() + " · " + r.getProcessName() + " · " + r.getEmployeeName())).toList();
    }

    /**
     * 按工票反查已授权的制单与配码，按制单工序顺序投影可派工的工序快照。
     * 仅提供选单建议，独立派工仍按原有工序、工票锁与累计件数规则校验。
     * @param id 已扫码的裁剪工票主键
     * @return 当前启用且已审核的工序，未授权的金额与工时不返回
     * @throws BusinessException 来源失效、配码不属于该制单或超出操作、字段、记录范围
     */
    @Transactional(readOnly = true)
    public List<DispatchVO.TicketProcess> ticketProcesses(Long id) {
        // 同时约束派工、工票、工序、员工和制单接口，外部应用不能借派工路径越权获取制单信息。
        sources();
        view("ticketId", "processId");
        RequestUtil.requireOpenRoute("GET /openapi/mps/order/{id}");
        // 制单工序组和工序引用列都是必要条件，不能把失权伪装成空工序。
        permit(mps.authorized("steps") && mps.authorized("operationId"));
        // 通过有效工票的已审计划定位制单，复核制单、生产订单、所有款号的可见范围。
        var ticket = cutting.ticket(id, false);
        var order = mps.get(ticket.mpsId(), false);
        // 制单有多条配码时也必须验证当前工票确实引用该制单的有效行。
        permit(ticket.mpsLineId() != null && mpsLines.exists(Wrappers.lambdaQuery(MpsLine.class)
                .eq(MpsLine::getOrderId, order.id).eq(MpsLine::getId, ticket.mpsLineId())));
        // 同档案可以在制单中出现多次，按制单顺序保留各行的独立快照。
        var steps = mpsSteps.selectList(Wrappers.lambdaQuery(MpsStep.class)
                .select(MpsStep::getId, MpsStep::getOperationId, MpsStep::getOperationName,
                        MpsStep::getOperationCode, MpsStep::getWorkHours, MpsStep::getPrice)
                .eq(MpsStep::getOrderId, order.id).orderByAsc(MpsStep::getSeq, MpsStep::getId));
        // 空集合不执行 IN，避免误取无关工序。
        var ids = steps.stream().map(MpsStep::getOperationId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return List.of();
        // 只批量检查本制单涉及的档案，与保存时的工序状态门槛一致。
        var enabled = new HashSet<Long>();
        processes.selectList(Wrappers.lambdaQuery(ProcessOperationEntity.class)
                .select(ProcessOperationEntity::getId).in(ProcessOperationEntity::getId, ids)
                .eq(ProcessOperationEntity::getStatus, ProcessEnums.EnableStatus.ENABLED.getValue())
                .eq(ProcessOperationEntity::getCheckState, ProcessEnums.CheckState.CHECKED.getValue()))
                .forEach(operation -> enabled.add(operation.getId()));
        // 制单自身及工序档案同时授权后才可投影相应列，未授权时既不返回快照也不回退到现价。
        boolean code = mps.authorized("operationCode");
        boolean hours = mps.authorized("workHours");
        boolean price = mps.authorized("price");
        // 仅从制单快照生成行，禁用和未审核档案不参与选择。
        return steps.stream().filter(step -> enabled.contains(step.operationId))
                .map(step -> new DispatchVO.TicketProcess(step.id, step.operationId, step.operationName,
                        code ? step.operationCode : null, hours ? step.workHours : null, price ? step.price : null)).toList();
    }

    /** 按当前可见单据筛选 -> 供动态列与开放平台复核，空子集不扩大到全部。 */
    public List<Long> visibleIds(List<Long> subset) {
        if (subset != null && subset.isEmpty()) return List.of();
        // 仅返回标识给调用服务继续限制范围。
        var query = visible().select(DispatchEntity::getId).in(subset != null, DispatchEntity::getId, subset);
        return super.list(scopes.query(query, DISPATCH_JOB, DispatchEntity::getDepartmentId))
                .stream().map(DispatchEntity::getId).toList();
    }

    /** 校验派工引用字段 -> 在质检分页计数前限制可见派工范围。 */
    public List<Long> visibleQualityIds() {
        // 外部调用按源单详情授权。
        RequestUtil.requireOpenRoute("GET /openapi/dispatch/jobs/{id}");
        referenceFields();
        // 查询过程会继续收窄应用可用字段，返回前按最终交集复核派工来源。
        var ids = visibleIds(null);
        referenceFields();
        return ids;
    }

    /** 校验查看权及主单范围 -> 必要时锁定最新状态 -> 再复核来源。 */
    private DispatchEntity read(Long id, boolean lock) {
        // 锁行前不读取或泄露受限明细。
        permit(allowed(PREFIX + "query") && id != null);
        sources();
        // 直接使用锁定读返回的最新派工，避免下游事务已持有旧的一致性读视图。
        DispatchEntity row;
        if (lock) {
            permit(TransactionSynchronizationManager.isActualTransactionActive());
            row = super.baseMapper.lockJob(id, resolver.resolve(DISPATCH_JOB));
        } else {
            var query = Wrappers.lambdaQuery(DispatchEntity.class).eq(DispatchEntity::getId, id);
            row = super.getOne(scopes.query(query, DISPATCH_JOB, DispatchEntity::getDepartmentId));
        }
        permit(row != null && visibleSource(row));
        return row;
    }

    /** 根据当前记录真实存储的工票、员工与接收人 -> 在来源业务内复核历史可见性。 */
    private boolean visibleSource(DispatchEntity row) {
        // 历史员工可追溯，正向操作另锁定在职状态。
        var ids = new LinkedHashSet<Long>();
        ids.add(row.getEmployeeId());
        if (row.getReceiverId() != null) ids.add(row.getReceiverId());
        return cutting.ticketNumbers(List.of(row.getTicketId())).containsKey(row.getTicketId())
                && employees.employeeNames(ids, false).keySet().containsAll(ids)
                && processes.exists(Wrappers.lambdaQuery(ProcessOperationEntity.class)
                        .eq(ProcessOperationEntity::getId, row.getProcessId()));
    }

    /** 校验关联字段 -> 仅向下游提供复核过的业务列。 */
    private void referenceFields() {
        // 单据操作缺少必要字段时直接拒绝，可选批查则省略该来源。
        permit(canReference());
    }

    /** 校验追溯字段。执行流程：验证派工业务列 -> 核对裁剪工票数量及制单配码权。 */
    private boolean canReference() {
        // 单笔追溯与工资批量复核共用同一组权限。
        return List.of("number", "quantity", "employeeId", "processId", "ticketId", "status").stream()
                .allMatch(key -> fields.canView(RESOURCE, key))
                && fields.canView("cuttingPlan", "ticketQty") && fields.canView("cuttingPlan", "mpsLineId");
    }

    /** 读取任意状态的有效派工 -> 复核工票与制单配码行 -> 按下游契约投影。 */
    public DispatchVO trace(Long id, boolean lock) {
        // 暴露给其他领域的 VO 不包含原因、接收人或动态列。
        RequestUtil.requireOpenRoute("GET /openapi/dispatch/jobs/{id}");
        referenceFields();
        var row = read(id, lock);
        var ticket = cutting.ticket(row.getTicketId(), lock);
        // 工票、工序及人员路由都可能收窄派工字段，按最后的交集核权后才拼接投影。
        referenceFields();
        check(ticket.mpsId() != null && ticket.mpsLineId() != null, "工票缺少明确的制单配码行");
        // 来源部门及人员权限由 read 与工票服务双重校验。
        var result = new DispatchVO();
        BeanUtils.copyProperties(row, result, "reason", "receiverId", "receiverName", "remark", "sentAt", "receivedAt",
                "onlineAt", "offlineAt", "reworkQuantity", "planDate", "planQuantity", "createTime", "updateTime",
                "receivedQuantity", "repairedQuantity");
        result.setMpsId(ticket.mpsId());
        result.setMpsLineId(ticket.mpsLineId());
        return result;
    }

    /** 从派工定位制单行 -> 只允许已下线派工进入新质检。 */
    public DispatchVO qualitySource(Long id, boolean lock) {
        var source = trace(id, lock);
        check(OFFLINE.name().equals(source.getStatus()), "派工尚未下线或已进入后续交接");
        return source;
    }

    /**
     * 管理端工资复核。执行流程：按正式范围读取已签收派工 -> 批量核实工票、工序、员工和接收人 ->
     * 对失权或来源失效的派工跳过，其余提供快照核对所需字段。
     * @param ids 工资或车间质检持有的派工键
     * @return 当前可见且满足 paySource 规则的最小计件来源
     */
    public Map<Long, DispatchVO> paySources(Collection<Long> ids) {
        // 与 trace 共用原权限，不使用附加查看范围。
        if (ids.isEmpty() || RequestUtil.getInterfaceEntry() != ApiEntryEnum.ADMIN || RequestUtil.getOpenAccount() != null
                || !mayReadSources() || !canReference()) return Map.of();
        // 已签收的派工方可计件，员工及工序必须有真实关联。
        var query = Wrappers.lambdaQuery(DispatchEntity.class)
                .select(DispatchEntity::getId, DispatchEntity::getNumber, DispatchEntity::getTicketId, DispatchEntity::getEmployeeId,
                        DispatchEntity::getReceiverId, DispatchEntity::getProcessId, DispatchEntity::getProcessName, DispatchEntity::getQuantity)
                .in(DispatchEntity::getId, ids).eq(DispatchEntity::getStatus, RECEIVED.name())
                .isNotNull(DispatchEntity::getTicketId).isNotNull(DispatchEntity::getProcessId)
                .isNotNull(DispatchEntity::getEmployeeId);
        // 只取原正式范围，禁止使用仅限本人查看的额外派工记录。
        var jobs = super.list(scopes.query(query, DISPATCH_JOB, DispatchEntity::getDepartmentId));
        if (jobs.isEmpty()) return Map.of();
        // 现行有效票同时覆盖历史工票原范围。不能只凭派工上的编号快照。
        var tickets = cutting.payTickets(jobs.stream().map(DispatchEntity::getTicketId).distinct().toList());
        if (tickets.isEmpty()) return Map.of();
        // 员工及接收人分别受员工范围限制，任一人失权都不可沿用历史派工。
        var people = new HashSet<Long>();
        for (var job : jobs) {
            people.add(job.getEmployeeId());
            if (job.getReceiverId() != null) people.add(job.getReceiverId());
        }
        // 同一批员工仅核验一次，保留已离职人员的历史可读性。
        var names = employees.employeeNames(people, false);
        if (names.isEmpty()) return Map.of();
        // 复用历史派工的工序存在性规则，不能仅凭工序名称快照认定来源有效。
        var operations = new HashSet<Long>();
        processes.selectList(Wrappers.lambdaQuery(ProcessOperationEntity.class).select(ProcessOperationEntity::getId)
                .in(ProcessOperationEntity::getId, jobs.stream().map(DispatchEntity::getProcessId).distinct().toList()))
                .forEach(row -> operations.add(row.getId()));
        // 仅返回比较快照需要的字段，不返回接收人、价格、备注等资料。
        var result = new HashMap<Long, DispatchVO>();
        for (var job : jobs) {
            // 同一张派工的来源和接收人一并复核，不从其他派工借用工票。
            if (!names.containsKey(job.getEmployeeId()) || job.getReceiverId() != null && !names.containsKey(job.getReceiverId())
                    || !operations.contains(job.getProcessId())) continue;
            // 必须能通过已扫码工票准确反查制单及配码。
            var ticket = tickets.get(job.getTicketId());
            if (ticket == null || ticket.mpsId() == null || ticket.mpsLineId() == null) continue;
            // 只复制工资快照校验使用的字段，接收人、备注和其他资料不离开本域。
            var source = new DispatchVO();
            source.setNumber(job.getNumber());
            source.setEmployeeId(job.getEmployeeId());
            source.setProcessName(job.getProcessName());
            source.setQuantity(job.getQuantity());
            source.setMpsId(ticket.mpsId());
            result.put(job.getId(), source);
        }
        return result;
    }

    /** 复核实际完工数量 -> 已签收记录方可计件和入库。 */
    public DispatchVO paySource(Long id, boolean lock) {
        var source = trace(id, lock);
        check(RECEIVED.name().equals(source.getStatus()), "只有签收完成的派工可以计件或入库");
        return source;
    }

    /** 工票服务已持有票锁 -> 检查所有未撤销派工，禁止越过其他部门的占量。 */
    public void requireTicketFree(Long ticketId) {
        // 内部完整性校验不返回其他部门的派工信息。
        check(super.lambdaQuery().eq(DispatchEntity::getTicketId, ticketId)
                .ne(DispatchEntity::getStatus, CANCELLED.name()).count() == 0, "工票存在有效派工，请先撤销派工");
    }

    /** 动态值单独保存 -> 原单仍须可编辑并通过来源复核。 */
    public void verifyExtensionUpdate(Long id) {
        var row = read(id, true);
        permit(allowed(PREFIX + "update"));
        check(DRAFT.name().equals(row.getStatus()), "只允许维护计划中的派工");
        validatePlan(row);
    }

    /** 查在职且授权的员工 -> 锁定至本次事务结束并保存业务姓名。 */
    private String employee(Long id) {
        permit(id != null);
        var names = employees.employeeNames(List.of(id), true);
        permit(names.containsKey(id));
        return names.get(id);
    }

    /** 锁工票、工序和员工 -> 按同票同工序合并各部门派工 -> 严禁超量及重复扫码建单。 */
    private void validatePlan(DispatchEntity row) {
        // 票锁保证并发不同员工建单不能同时使用同一剩余量。
        sources();
        permit(fields.canView("cuttingPlan", "ticketQty") && fields.canView("cuttingPlan", "ticketStatus"));
        var ticket = cutting.ticket(row.getTicketId(), true);
        var operation = processes.selectForUpdate(row.getProcessId());
        check(operation != null && Objects.equals(operation.getStatus(), ProcessEnums.EnableStatus.ENABLED.getValue())
                && Objects.equals(operation.getCheckState(), ProcessEnums.CheckState.CHECKED.getValue()), "请选择已启用、已审核的工序");
        // 关联名称仅在建单或更换员工时确定。
        String name = employee(row.getEmployeeId());
        if (row.getId() == null) {
            row.setTicketNumber(ticket.number());
            row.setProcessName(operation.getName());
        }
        if (row.getEmployeeName() == null) row.setEmployeeName(name);
        // 全部其他分派均占用，不能依赖操作者可见范围。
        var assigned = super.lambdaQuery().select(DispatchEntity::getEmployeeId, DispatchEntity::getPlanQuantity)
                .eq(DispatchEntity::getTicketId, row.getTicketId()).eq(DispatchEntity::getProcessId, row.getProcessId())
                .ne(DispatchEntity::getStatus, CANCELLED.name())
                .ne(row.getId() != null, DispatchEntity::getId, row.getId()).list();
        verifyAllocation(row, ticket.quantity(), assigned);
    }

    /** 遍历同票同工序的其他有效派工 -> 禁重复员工及超量。 */
    static void verifyAllocation(DispatchEntity row, BigDecimal available, List<DispatchEntity> assigned) {
        // 计划允许多名员工分配，数量按整件核对。
        check(row.getPlanQuantity().stripTrailingZeros().scale() <= 0, "计划必须按整件派工");
        BigDecimal total = row.getPlanQuantity();
        for (DispatchEntity other : assigned) {
            check(!Objects.equals(row.getEmployeeId(), other.getEmployeeId()), "同一工票工序已派给该员工，请勿重复派工");
            total = total.add(other.getPlanQuantity());
        }
        check(total.compareTo(available) <= 0, "同工序累计派工超出工票件数");
    }

    /** 核对新增权限与部门 -> 锁工票并分配 -> 保存业务、动态值及审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Long create(DispatchAddDTO input) {
        permit(allowed(PREFIX + "add"));
        // 初次填写使用独立资源，不能用修改权限代替。
        for (String key : List.of("ticketId", "employeeId", "processId", "planDate", "planQuantity", "remark")) {
            if (!key.equals("remark") || input.getRemark() != null) {
                view(key);
                fields.requireEdit(RESOURCE + "Create", key);
            }
        }
        // 主键、所属部门及业务状态不能由客户端指定。
        var row = new DispatchEntity();
        BeanUtils.copyProperties(input, row);
        row.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        var scope = resolver.resolve(DISPATCH_JOB);
        permit(row.getDepartmentId() != null && (scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.SELF || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS
                || scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS && scope.departmentIds().contains(row.getDepartmentId())));
        row.setStatus(DRAFT.name());
        row.setVersion(0);
        // 先占用工票并确认必填，再发号。
        validatePlan(row);
        design.validateRequired(RESOURCE, row, null);
        RequestUtil.verifyCurrentSession();
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.DISPATCH_JOB));
        check(super.save(row), "派工未保存");
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        audit(row, null, "新建派工日计划", List.of());
        return row.getId();
    }

    /** 锁定原计划并验证版本 -> 合并已授权字段 -> 与动态值同事务保存。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void update(DispatchUpdateDTO input) {
        permit(allowed(PREFIX + "update"));
        var row = read(input.getId(), true);
        check(DRAFT.name().equals(row.getStatus()) && row.getVersion().equals(input.getVersion()), CONFLICT);
        // 使用锁后值合并，不因无权字段或省略字段覆盖原值。
        var original = new DispatchUpdateDTO();
        BeanUtils.copyProperties(row, original);
        var merged = fields.merge(original, input);
        var previous = copy(row);
        if (!Objects.equals(merged.getEmployeeId(), row.getEmployeeId())) {
            // 工位派工已绑定实际分配行，换人时先按原流程取消并重新派工。
            check(super.baseMapper.workstationLink(row.getId()) == null, "工位派工不能直接换人，请先取消后重新派工");
            row.setEmployeeName(null);
        }
        BeanUtils.copyProperties(merged, row, "id", "version");
        validatePlan(row);
        design.validateRequired(RESOURCE, row, previous);
        // 动态字段单独发生变化也推进版本。
        RequestUtil.verifyCurrentSession();
        boolean extra = design.save(RESOURCE, row.getId(), input.getExtensions(), false);
        if (!extra && row.equals(previous)) return;
        persist(row, previous, "修改派工日计划");
    }

    /** 保留锁后业务原值 -> 用作乐观条件、关联差异和审计依据。 */
    private DispatchEntity copy(DispatchEntity row) {
        var before = new DispatchEntity();
        BeanUtils.copyProperties(row, before);
        return before;
    }

    /** 核对真实填写权限 -> 校验动作所需数据及现场状态 -> 同事务更新交接与下游。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void transition(DispatchActionDTO input, DispatchAction action) {
        permit(allowed(PREFIX + action.getValue()));
        view("status");
        var row = read(input.getId(), true);
        check(row.getVersion().equals(input.getVersion()), CONFLICT);
        // 派工已锁定，所有附加来源须在最终字段检查前核验。仓位和班组不影响无关联的普通交接。
        var link = handovers.prepare(row, input, action);
        // 开放应用的下游路径可能进一步收窄派工和员工字段。
        permit(mayReadSources() && allowed(PREFIX + action.getValue()));
        view("status");
        // 分批参数必须对应专用动作，不能让误用接口的调用方以为已办理。
        check((input.getReceiptQuantity() == null || action == DispatchAction.RECEIVE)
                && (input.getRepairQuantity() == null || action == DispatchAction.REPAIR), "请在对应的签收或返工操作中填写本批件数");
        var previous = copy(row);
        // 退回及取消允许清理已停用来源的占用，正向动作必须仍能执行。
        switch (action) {
            case REVERSE, CANCEL, REVOKE, UNCONFIRM -> { }
            default -> validatePlan(row);
        }
        // 依动作独立复核写入字段。系统回填时间和状态不提供任意编辑入口。
        switch (action) {
            case ONLINE -> view("ticketId", "number");
            case OFFLINE -> {
                view("ticketId", "number", "planQuantity");
                edit("quantity");
            }
            case SUPPLEMENT -> {
                view("planQuantity");
                edit("onlineAt", "offlineAt", "quantity", "reason");
            }
            case ADJUST -> {
                view("planQuantity");
                edit("quantity", "reason");
                quality.getObject().requireFree(row.getId());
            }
            case HANDOVER -> {
                view("quantity");
                edit("receiverId");
                check(input.getReceiverId() != null, "请选择接收员工");
                row.setReceiverName(employee(input.getReceiverId()));
                quality.getObject().requireTransferable(row.getId());
            }
            case RECEIVE -> {
                view("receiverId", "quantity");
                // 手工指定签收件数需额外具备数量修改权，原整单签收仍按原操作授权。
                if (input.getReceiptQuantity() != null) edit("quantity");
                check(row.getReceiverId() != null, "当前派工尚未交接");
                employee(row.getReceiverId());
                quality.getObject().requireTransferable(row.getId());
            }
            case REWORK -> {
                view("quantity");
                edit("reworkQuantity", "reason");
                quality.getObject().requireFree(row.getId());
            }
            case REPAIR -> {
                view("reworkQuantity");
                // 只有明确填写分批完成数的请求需要返工数量修改权。
                if (input.getRepairQuantity() != null) edit("reworkQuantity");
            }
            case REVERSE -> {
                edit("reason");
                // 签收进度决定退回层级，撤销前必须能核对本人将清除的数量。
                if (PENDING.name().equals(row.getStatus()) || RECEIVED.name().equals(row.getStatus())) view("quantity");
                verifyReversal(row);
            }
            default -> { }
        }
        // 统一状态表拒绝任意跳级、重复扫码及质检返工的人工撤销。
        apply(row, input, action);
        // 先核定本次合法进度，再按锁定前的质检关联回写。末批已清除派工上的质检编号。
        if (action == DispatchAction.REPAIR && previous.getQualityId() != null) {
            // 原任务的总不良与累计修复都须和本单一致，冲突时整笔回滚。
            quality.getObject().repaired(row.getId(), previous.getQualityId(), previous.getReworkQuantity(),
                    previous.getRepairedQuantity(), row.getRepairedQuantity());
        }
        // 分批签收和返修过程只登记进度，不在日志中提前标记本单完成。
        String operation = action == DispatchAction.REPAIR && REWORK.name().equals(row.getStatus()) ? "分批修复"
                : action == DispatchAction.RECEIVE && PENDING.name().equals(row.getStatus()) ? "分批签收" : action.getDesc();
        // 派工锁内核对登记时的员工与仓位并保存。任何来源失败或派工版本冲突都会整体回滚。
        var linkedChanges = handovers.save(previous, row, input, action, link);
        // 在同一次版本更新中保存动作、进度和脱敏关联审计。
        persist(row, previous, operation, linkedChanges);
    }

    /** 根据冲销层级 -> 复核工资、成品入库和质检的所有部门占用。 */
    void verifyReversal(DispatchEntity row) {
        switch (DispatchStatus.valueOf(row.getStatus())) {
            case RECEIVED -> {
                // 先锁定有效质检并检查其计件工资，再核对按派工直接计件及自制入库。
                // 任一来源已占用时保持已签收，不能因单据来自其他部门而漏检。
                quality.getObject().requirePayFree(row.getId());
                wages.getObject().requireFree("DISPATCH", row.getId());
                // 计时工单从登记起占用签收结果，即使工资尚未起草也须先释放。
                wages.getObject().requireTimingDispatchFree(row.getId());
                stock.getObject().requireDispatchFree(row.getId());
            }
            case OFFLINE, REWORK -> quality.getObject().requireFree(row.getId());
            default -> { }
        }
    }

    /** 锁原派工 -> 按质检任务与不良数正反向处理 -> 质检保存失败时一并回滚。 */
    @Transactional(rollbackFor = Exception.class)
    public void qualityRework(Long id, Long qualityId, BigDecimal quantity, boolean reverse) {
        var action = reverse ? DispatchAction.REVERSE : DispatchAction.REWORK;
        permit(qualityId != null && allowed(PREFIX + action.getValue()));
        RequestUtil.requireOpenRoute("PUT /openapi/dispatch/jobs/" + action.getPath());
        view("quantity", "status");
        edit("reworkQuantity");
        var row = read(id, true);
        var previous = copy(row);
        if (reverse) {
            // 只接受原质检单原数量退回，不允许替换或冲销已完成返工。
            check(REWORK.name().equals(row.getStatus()) && Objects.equals(row.getQualityId(), qualityId)
                    && row.getRepairedQuantity() == null && row.getReworkQuantity().compareTo(quantity) == 0,
                    "原质检返工已变化，请先核对返修结果");
            clearRework(row);
        } else {
            validatePlan(row);
            check(OFFLINE.name().equals(row.getStatus()), CONFLICT);
            rework(row, quantity);
            row.setQualityId(qualityId);
        }
        persist(row, previous, reverse ? "质检撤销返工" : "质检发起返工");
    }

    /** 按实际完工数校验 -> 仅登记待修量，不重复增加实际产量。 */
    private static void rework(DispatchEntity row, BigDecimal amount) {
        check(amount != null && amount.signum() > 0 && amount.stripTrailingZeros().scale() <= 0
                && amount.compareTo(row.getQuantity()) <= 0, "返工件数须为正整数，且不得超过下线件数");
        row.setReworkQuantity(amount);
        // 新一轮不得带入上次修复进度。
        row.setRepairedQuantity(null);
        row.setStatus(REWORK.name());
    }

    /** 根据上次进度取剩余量 -> 缺省办理全部余量，否则校验本批整件及上限 -> 返回新的累计量。 */
    private static BigDecimal progress(BigDecimal limit, BigDecimal done, BigDecimal batch) {
        // 首批及历史在途单尚无累计数量。
        BigDecimal previous = done == null ? BigDecimal.ZERO : done;
        // 全部完成或源单异常时不允许再签收或再计返工。
        check(limit != null && previous.compareTo(limit) < 0, "没有待办理的剩余件数");
        if (batch == null) return limit;
        // 允许 1.000000 一类整件传值，拒绝零、负数、小数和超额。
        check(batch.signum() > 0 && batch.stripTrailingZeros().scale() <= 0
                && batch.compareTo(limit.subtract(previous)) <= 0, "本批件数须为正整数，且不得超过剩余件数");
        // 按数据库精度保留十进制数，不改写原完工量。
        return previous.add(batch);
    }

    /** 完成或冲销返工 -> 清零在修量并恢复原下线量。 */
    private static void clearRework(DispatchEntity row) {
        row.setReworkQuantity(null);
        row.setQualityId(null);
        row.setStatus(OFFLINE.name());
    }

    /** 校验计划限额 -> 写入有效实际产量，保持原计划。 */
    private static void completed(DispatchEntity row, BigDecimal quantity) {
        check(quantity != null && quantity.signum() > 0 && quantity.stripTrailingZeros().scale() <= 0
                && quantity.compareTo(row.getPlanQuantity()) <= 0, "下线件数须为正整数，且不得超过计划件数");
        row.setQuantity(quantity);
    }

    /** 逐步回退交接或报工 -> 清除该步产生的值并保留之前的有效数据。 */
    private static void reverse(DispatchEntity row, DispatchStatus state) {
        switch (state) {
            case RECEIVED -> {
                // 整体撤销本轮全部签收，保留送出记录，原下游占用检查不可跳过。
                row.setReceivedQuantity(null);
                row.setReceivedAt(null);
                row.setStatus(PENDING.name());
            }
            case PENDING -> {
                // 只要已有部分签收，本次仅冲销签收，需再次冲销才能撤回送出。
                if (row.getReceivedQuantity() != null) {
                    row.setReceivedQuantity(null);
                    return;
                }
                row.setReceiverId(null);
                row.setReceiverName(null);
                row.setSentAt(null);
                row.setStatus(OFFLINE.name());
            }
            case REWORK -> {
                check(row.getQualityId() == null, "质检返工请从原质检任务撤销");
                // 手工返工撤销时同步撤销本轮累计修复数。
                row.setRepairedQuantity(null);
                clearRework(row);
            }
            case OFFLINE -> {
                // 撤销下线时不保留失去来源的已修复数量。
                row.setRepairedQuantity(null);
                row.setQuantity(null);
                row.setOfflineAt(null);
                row.setStatus(ONLINE.name());
            }
            case ONLINE -> {
                row.setOnlineAt(null);
                row.setStatus(READY.name());
            }
            default -> check(false, "当前状态无需冲销");
        }
    }

    /** 核对前置状态和扫码值 -> 写入本步骤产生的时间、数量和接收人。 */
    static void apply(DispatchEntity row, DispatchActionDTO input, DispatchAction action) {
        var state = DispatchStatus.valueOf(row.getStatus());
        var now = DateUtil.now();
        switch (action) {
            case SUPPLEMENT, REWORK, ADJUST, REVERSE -> {
                check(input.getReason() != null && !input.getReason().isBlank(), "请填写本次操作原因");
                row.setReason(input.getReason().strip());
            }
            case ONLINE, OFFLINE -> {
                // 扫描需与选中记录完全一致，工票同工序多人分配时仍按派工主键区分。
                check(input.getScanCode() != null && (input.getScanCode().equals(row.getTicketNumber())
                        || input.getScanCode().equals(row.getNumber())), "扫描结果与当前派工不符");
            }
            default -> { }
        }
        switch (action) {
            case APPROVE -> {
                check(state == DRAFT, CONFLICT);
                row.setStatus(APPROVED.name());
            }
            case REVOKE -> {
                check(state == APPROVED, CONFLICT);
                row.setStatus(DRAFT.name());
            }
            case CONFIRM -> {
                check(state == APPROVED, CONFLICT);
                row.setStatus(READY.name());
            }
            case UNCONFIRM -> {
                check(state == READY, CONFLICT);
                row.setStatus(APPROVED.name());
            }
            case ONLINE -> {
                check(state == READY, CONFLICT);
                row.setOnlineAt(now);
                row.setStatus(ONLINE.name());
            }
            case OFFLINE -> {
                check(state == ONLINE, CONFLICT);
                completed(row, input.getQuantity());
                row.setOfflineAt(now);
                row.setStatus(OFFLINE.name());
            }
            case SUPPLEMENT -> {
                check(state == READY, CONFLICT);
                check(input.getOnlineAt() != null && input.getOfflineAt() != null
                        && !input.getOfflineAt().isBefore(input.getOnlineAt()) && !input.getOfflineAt().isAfter(now),
                        "请填写有效的上下线时间，不得倒置或晚于当前时间");
                completed(row, input.getQuantity());
                row.setOnlineAt(input.getOnlineAt());
                row.setOfflineAt(input.getOfflineAt());
                row.setStatus(OFFLINE.name());
            }
            case ADJUST -> {
                check(state == OFFLINE, CONFLICT);
                // 已完成返修的数量不能超过调整后的产量。
                check(row.getRepairedQuantity() == null || input.getQuantity() != null
                        && input.getQuantity().compareTo(row.getRepairedQuantity()) >= 0, "调整后件数不能少于本轮已修复件数");
                check(input.getQuantity() != null && input.getQuantity().compareTo(row.getQuantity()) != 0, "调整件数没有变化");
                completed(row, input.getQuantity());
            }
            case HANDOVER -> {
                check(state == OFFLINE && input.getReceiverId() != null, CONFLICT);
                row.setReceiverId(input.getReceiverId());
                row.setSentAt(now);
                row.setStatus(PENDING.name());
            }
            case RECEIVE -> {
                check(state == PENDING, CONFLICT);
                // 未足量时保持待收，禁止提前关联工资或入库。
                row.setReceivedQuantity(progress(row.getQuantity(), row.getReceivedQuantity(), input.getReceiptQuantity()));
                if (row.getReceivedQuantity().compareTo(row.getQuantity()) < 0) return;
                row.setReceivedAt(now);
                row.setStatus(RECEIVED.name());
            }
            case REWORK -> {
                check(state == OFFLINE, CONFLICT);
                rework(row, input.getReworkQuantity());
            }
            case REPAIR -> {
                check(state == REWORK, CONFLICT);
                // 在修期间保留质检关联，修完才允许交接。
                row.setRepairedQuantity(progress(row.getReworkQuantity(), row.getRepairedQuantity(), input.getRepairQuantity()));
                if (row.getRepairedQuantity().compareTo(row.getReworkQuantity()) < 0) return;
                clearRework(row);
            }
            case REVERSE -> reverse(row, state);
            case CANCEL -> {
                check(state == DRAFT, CONFLICT);
                row.setStatus(CANCELLED.name());
            }
        }
    }

    /** 限定授权和签收状态 -> 向成品入库返回可见原单号。 */
    public String receiptLabel(Long id) {
        if (id == null || !mayReadSources() || !fields.canView(RESOURCE, "number")
                || !fields.canView(RESOURCE, "status")) return null;
        RequestUtil.requireOpenRoute("GET /openapi/dispatch/jobs/{id}");
        sources();
        var query = Wrappers.lambdaQuery(DispatchEntity.class).select(DispatchEntity::getNumber, DispatchEntity::getTicketId,
                        DispatchEntity::getProcessId, DispatchEntity::getEmployeeId, DispatchEntity::getReceiverId)
                .eq(DispatchEntity::getId, id)
                .eq(DispatchEntity::getStatus, RECEIVED.name());
        var row = super.getOne(scopes.query(query, DISPATCH_JOB, DispatchEntity::getDepartmentId));
        return row == null || !visibleSource(row) ? null : row.getNumber();
    }

    /** 复核会话 -> 按原状态、范围和版本更新派工 -> 登记提交后审计。 */
    private void persist(DispatchEntity row, DispatchEntity old, String operation) {
        // 非交接状态没有本轮关联变化。
        persist(row, old, operation, List.of());
    }

    /** 在原派工版本和状态约束下连同交接关联一起提交。 */
    private void persist(DispatchEntity row, DispatchEntity old, String operation, List<AuditFieldChange> linkedChanges) {
        // 等待来源锁后再次确认操作者身份。
        RequestUtil.verifyCurrentSession();
        // 乐观锁插件从实体取旧版本，不能手工自增。
        var query = Wrappers.lambdaUpdate(DispatchEntity.class).eq(DispatchEntity::getId, old.getId())
                .eq(DispatchEntity::getStatus, old.getStatus());
        row.setId(null);
        check(super.update(row, scopes.update(query, DISPATCH_JOB, DispatchEntity::getDepartmentId)), CONFLICT);
        row.setId(old.getId());
        audit(row, old, operation, linkedChanges);
    }

    /** 生成非敏感字段差异 -> 区分应用与人员 -> 事务提交后发布，失败不留成功记录。 */
    private void audit(DispatchEntity row, DispatchEntity old, String operation, List<AuditFieldChange> linkedChanges) {
        // 保留状态、版本与发生变化的字段名，姓名、数量及原因原文不进入审计。
        var changes = new ArrayList<>(linkedChanges);
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(old == null ? null : old.getVersion().toString()).after(row.getVersion().toString()).build());
        if (old == null || !row.getStatus().equals(old.getStatus())) {
            changes.add(AuditFieldChange.builder().field("status").label("状态")
                    .before(old == null ? null : old.getStatus()).after(row.getStatus()).build());
        }
        if (old != null) {
            if (!Objects.equals(old.getEmployeeId(), row.getEmployeeId())) {
                changes.add(AuditFieldChange.builder().field("employeeId").label("派工员工").after("已变更").build());
            }
            if (!Objects.equals(old.getPlanDate(), row.getPlanDate())) {
                changes.add(AuditFieldChange.builder().field("planDate").label("计划日期").after("已变更").build());
            }
            if (!Objects.equals(old.getPlanQuantity(), row.getPlanQuantity())) {
                changes.add(AuditFieldChange.builder().field("planQuantity").label("日计划件数").after("已变更").build());
            }
            if (!Objects.equals(old.getQuantity(), row.getQuantity())) {
                changes.add(AuditFieldChange.builder().field("quantity").label("实际件数").after("已变更").build());
            }
            if (!Objects.equals(old.getOnlineAt(), row.getOnlineAt())) {
                changes.add(AuditFieldChange.builder().field("onlineAt").label("上线时间").after("已变更").build());
            }
            if (!Objects.equals(old.getOfflineAt(), row.getOfflineAt())) {
                changes.add(AuditFieldChange.builder().field("offlineAt").label("下线时间").after("已变更").build());
            }
            if (!Objects.equals(old.getReceiverId(), row.getReceiverId())) {
                changes.add(AuditFieldChange.builder().field("receiverId").label("接收员工").after("已变更").build());
            }
            if (!Objects.equals(old.getReworkQuantity(), row.getReworkQuantity())) {
                changes.add(AuditFieldChange.builder().field("reworkQuantity").label("本次返工件数").after("已变更").build());
            }
            // 分批状态不变时仍需保留数量变更事实，沿用原字段权且不记录明文。
            if (!Objects.equals(old.getReceivedQuantity(), row.getReceivedQuantity())) {
                changes.add(AuditFieldChange.builder().field("quantity").label("累计签收件数").after("已变更").build());
            }
            if (!Objects.equals(old.getRepairedQuantity(), row.getRepairedQuantity())) {
                changes.add(AuditFieldChange.builder().field("reworkQuantity").label("本轮已修复件数").after("已变更").build());
            }
            if (!Objects.equals(old.getReason(), row.getReason())) {
                changes.add(AuditFieldChange.builder().field("reason").label("最近操作原因").after("已变更").build());
            }
            if (!Objects.equals(old.getRemark(), row.getRemark())) {
                changes.add(AuditFieldChange.builder().field("remark").label("计划备注").after("已变更").build());
            }
        }
        // 采用请求中的可信操作人，内部联动沿用原事务。
        var context = AuditContextHolder.get();
        if (context == null) {
            var user = RequestUtil.getRequestUser();
            context = AuditContext.builder().requestId(UUID.randomUUID().toString()).occurTime(DateUtil.now())
                    .userId(user.getUserId()).userName(user.getUserName())
                    .userType(user.getUserType() == null ? null : user.getUserType().getValue()).build();
        }
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var action = old == null ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var event = new DataChangeAuditEventCommand(context, row.getId(), DataChangeLogBusinessTypeEnum.DISPATCH_JOB_VALUE,
                action.getValue(), source.getValue(), null, operation, null, null, null, null, operation, changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 业务提交成功 -> 发布脱敏动作与差异。 */
            @Override
            public void afterCommit() {
                publisher.publish(event);
                log.info("工序派工 - 已提交, 动作: {}", operation);
            }
        });
    }

    /**
     * 登记派工单的只读扩展来源。
     * 执行流程：选定本服务拥有的主档 -> 返回固定来源集合。
     * @return 可复用现有范围校验的来源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 仅声明业务归属，注册阶段不读取用户、设计或业务资料。
        return Set.of(PageModule.dispatchJob);
    }

    /**
     * 验证派工单主键所属的可见记录。
     * 执行流程：检查派工、工票、工序与人员来源 -> 空请求只校验授权 -> 有键时按既有派工批量可见范围取得单头键。
     * @param module 固定的本地业务资源
     * @param ids 公共入口已去重、限量的来源主键
     * @return 授权范围内仍存在的本地记录键
     * @throws BusinessException 入口不匹配或缺少原业务读取权限时拒绝
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 错误模块必须在读取工票和员工之前拒绝。
        permit(module == PageModule.dispatchJob);
        if (ids.isEmpty()) {
            // 无引用时也复核跨模块操作、字段及开放路由，不枚举候选记录。
            sources();
            return List.of();
        }
        // 走正式派工范围，缺工票、员工、接收人或工序授权的单据不可见。
        return visibleIds(ids);
    }
}
