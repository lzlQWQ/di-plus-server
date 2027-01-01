package com.diluxue.diplus.boot.module.business.workstation.plan.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsOrderDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsStepDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsStep;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeDao;
import com.diluxue.diplus.boot.module.business.personnel.dao.TeamDao;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.TeamEntity;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.workstation.equipment.constant.WorkstationEquipmentStatus;
import com.diluxue.diplus.boot.module.business.workstation.equipment.dao.WorkstationEquipmentDao;
import com.diluxue.diplus.boot.module.business.workstation.equipment.domain.entity.WorkstationEquipmentEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.constant.WorkstationMode;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationLineEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationPlanEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo.WorkstationPlanVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/**
 * 工位方案关联约束。人员、班组、设备和制单分别使用来源自身的范围，维护权限不扩大可见范围。
 * @author DiPlus
 * @since 2026/12/31
 */
@Component
@RequiredArgsConstructor
@Slf4j
class WorkstationSources {
    /** 工位资源。 */
    static final String RESOURCE = "workstationPlan";
    /** 失效或越权的来源不回显主键和昵称。 */
    static final String INVALID = "请核对制单工序、班组、员工或机台的归属、状态和权限";
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final MpsService mps;
    private final MpsOrderDao orders;
    private final MpsStepDao steps;
    private final TeamDao teams;
    private final EmployeeDao employees;
    private final WorkstationEquipmentDao equipment;
    private final ProcessOperationDao processes;

    /** 只记录固定的业务原因，不能记可识别具体员工或受限来源的内容。 */
    static void check(boolean ok, String reason) {
        if (!ok) {
            log.error("工位方案校验失败，原因 {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 权限不足采用统一拒绝，不能被用来探测真实记录。 */
    static void permit(boolean ok) {
        if (!ok) {
            log.error("工位方案权限不足，操作人 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对工位方案及来源的操作、字段和数据范围");
        }
    }

    /** 实际管理员或当前代办身份的精确操作授权。 */
    static boolean granted(String key) {
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || permissions != null
                && permissions.getPermissionList() != null && permissions.getPermissionList().contains(key));
    }

    /** 查询和专用操作均需授权。 */
    static void action(String name) {
        permit(granted("workstation:plan:query") && granted("workstation:plan:" + name));
    }

    /** 须同时查看所有输入来源字段。 */
    void view(String... names) {
        for (String key : names) permit(fields.canView(RESOURCE, key));
    }

    /** 不以新增权限替代修改权限，反之亦然。 */
    void write(boolean creating, String... names) {
        view(names);
        for (String key : names) permit(fields.canEdit(creating ? RESOURCE + "Create" : RESOURCE, key));
    }

    /** 主单与来源查询权限共同限定制单。 */
    private void mpsAccess() {
        action("query");
        view("mpsId");
        permit(granted("mps:order:query") && mps.authorized("number") && mps.authorized("status")
                && mps.authorized("productionId") && mps.authorized("lines")
                && (granted("product:item:queryFormalItem") || granted("product:item:queryDesignItem")));
        RequestUtil.requireOpenRoute("GET /openapi/mps/order/{id}");
    }

    /** 以制单原有授权规则限制查询、导出与动态引用，空范围绝不放开。 */
    List<Long> visibleOrders() {
        mpsAccess();
        return mps.visibleOrderIds(false);
    }

    /** 先锁制单生产来源和制单本身，旧方案退出时允许已结案的来源。 */
    MpsOrder order(Long id, boolean lock, boolean active) {
        mpsAccess();
        check(id != null && id > 0, INVALID);
        var doc = mps.get(id, lock);
        check(doc != null && (!active || MpsService.APPROVED.equals(doc.status)), "请使用已审核且未结案的制单");
        return doc;
    }

    /** 工序组权限及工序档案授权须同时具备。 */
    private void operationAccess() {
        view("lines", "stepId");
        permit(mps.authorized("steps") && mps.authorized("operationId") && granted(ProcessEnums.PERM_OPERATION_QUERY)
                && fields.canView("processOperation", "name"));
        RequestUtil.requireOpenRoute("GET /openapi/process/operation/options");
    }

    /** 按制单取工序并批量复核档案，写操作依次加锁，禁止外单或停用工序。 */
    Map<Long, MpsStep> operations(Long orderId, boolean lock, boolean active) {
        operationAccess();
        var q = Wrappers.lambdaQuery(MpsStep.class).select(MpsStep::getId, MpsStep::getOrderId,
                MpsStep::getOperationId, MpsStep::getOperationName, MpsStep::getSeq)
                .eq(MpsStep::getOrderId, orderId).orderByAsc(MpsStep::getSeq, MpsStep::getId);
        if (lock) q.last("FOR UPDATE");
        var all = steps.selectList(q);
        var opIds = all.stream().map(MpsStep::getOperationId).filter(Objects::nonNull).distinct().sorted().toList();
        if (opIds.isEmpty()) return Map.of();
        var query = Wrappers.lambdaQuery(ProcessOperationEntity.class)
                .select(ProcessOperationEntity::getId).in(ProcessOperationEntity::getId, opIds)
                .eq(active, ProcessOperationEntity::getStatus, ProcessEnums.EnableStatus.ENABLED.getValue())
                .eq(active, ProcessOperationEntity::getCheckState, ProcessEnums.CheckState.CHECKED.getValue())
                .orderByAsc(ProcessOperationEntity::getId);
        if (lock) query.last("FOR UPDATE");
        var valid = processes.selectList(query).stream().map(ProcessOperationEntity::getId).collect(Collectors.toSet());
        var result = new LinkedHashMap<Long, MpsStep>();
        for (var row : all) if (valid.contains(row.operationId) && StringUtils.isNotBlank(row.operationName)) result.put(row.id, row);
        return result;
    }

    /** 工序同名或重复时仍以制单行主键为准。 */
    WorkstationPlanVO.Operations steps(Long id) {
        var doc = order(id, false, true);
        return new WorkstationPlanVO.Operations(doc.version, operations(id, false, true).values().stream()
                .map(x -> new WorkstationPlanVO.Step(x.id, x.operationId, x.seq + " · " + x.operationName)).toList());
    }

    /** 只核验来源菜单及字段，记录范围仍由班组原查询控制。 */
    private boolean teamVisible() {
        return fields.canView(RESOURCE, "teamId") && granted("personnel:team:query")
                && fields.canView("personnelTeam", "name");
    }

    /** 设备组主档归属和机台分配权限相互独立。 */
    private boolean groupVisible() {
        return fields.canView(RESOURCE, "groupId") && granted("workstation:equipment:query")
                && fields.canView("workstationEquipment", "name") && fields.canView("workstationEquipment", "status")
                && fields.canView("workstationEquipment", "parentId");
    }

    /** 空键也校验制单来源及至少一种方案归属。不读取任何制单、班组或设备记录。 */
    void requireReferenceAccess() {
        view("mode");
        mpsAccess();
        boolean team = teamVisible();
        boolean group = groupVisible();
        permit(team || group);
        if (team) teamAccess();
        if (group) equipmentAccess(false);
    }

    /** 按班组来源控制候选和所属员工。 */
    private void teamAccess() {
        permit(teamVisible());
        RequestUtil.requireOpenRoute("GET /openapi/business/personnel/teams/options");
    }

    /** 既要能读员工，也要能看其班组归属。 */
    private void employeeAccess() {
        view("lines", "employeeId", "borrowed");
        teamAccess();
        permit(granted("personnel:employee:query") && fields.canView("personnelEmployee", "name")
                && fields.canView("personnelEmployee", "teamId"));
        RequestUtil.requireOpenRoute("GET /openapi/business/personnel/employees/options");
    }

    /** 设备组与机台可分别被记录范围拒绝。 */
    private void equipmentAccess(boolean line) {
        permit(groupVisible());
        if (line) view("lines", "equipmentId");
        RequestUtil.requireOpenRoute("GET /openapi/workstation/equipment/{id}");
    }

    /** 批量核实生产班组。已停用班组仅用于历史显示或反向退出。 */
    private Map<Long, TeamEntity> teams(Collection<Long> ids, boolean lock, boolean active) {
        if (ids.isEmpty()) return Map.of();
        teamAccess();
        var rows = lock ? teams.lock(new TreeSet<>(ids), resolver.resolve(DataScopeTypeEnum.PERSONNEL_TEAM))
                : teams.selectList(scopes.query(Wrappers.lambdaQuery(TeamEntity.class).in(TeamEntity::getId, ids),
                    DataScopeTypeEnum.PERSONNEL_TEAM, TeamEntity::getDepartmentId));
        var result = rows.stream().filter(t -> !active || Boolean.TRUE.equals(t.getProduction()) && !Boolean.TRUE.equals(t.getDisabled()))
                .collect(Collectors.toMap(TeamEntity::getId, Function.identity()));
        permit(result.keySet().containsAll(ids));
        return result;
    }

    /** 设备档案自身范围，不允许从工位管理角色得到额外机台。 */
    private LambdaQueryWrapper<WorkstationEquipmentEntity> equipmentScope(LambdaQueryWrapper<WorkstationEquipmentEntity> q) {
        return scopes.query(q, DataScopeTypeEnum.WORKSTATION_EQUIPMENT, WorkstationEquipmentEntity::getDepartmentId,
                WorkstationEquipmentEntity::getCreateBy);
    }

    /** 校验同组真实机台，按组先于机台加锁，设备停用不影响历史退出。 */
    private Map<Long, WorkstationEquipmentEntity> machines(Collection<Long> ids, Long groupId, boolean lock, boolean active) {
        if (ids.isEmpty()) return Map.of();
        equipmentAccess(groupId != null);
        var q = equipmentScope(Wrappers.lambdaQuery(WorkstationEquipmentEntity.class)
                .in(WorkstationEquipmentEntity::getId, ids)
                .eq(groupId != null, WorkstationEquipmentEntity::getParentId, groupId)
                .isNull(groupId == null, WorkstationEquipmentEntity::getParentId)
                .eq(active, WorkstationEquipmentEntity::getStatus, WorkstationEquipmentStatus.ENABLED.name())
                .orderByAsc(WorkstationEquipmentEntity::getId));
        if (lock) q.last("FOR UPDATE");
        var result = equipment.selectList(q).stream().collect(Collectors.toMap(WorkstationEquipmentEntity::getId, Function.identity()));
        permit(result.keySet().containsAll(ids));
        return result;
    }

    /** 来源读取与回显共用的映射。缺失项整组拒绝，不以名称、序号或同名人员兜底。 */
    record Resources(Map<Long, MpsStep> steps, Map<Long, EmployeeEntity> employees,
                     Map<Long, WorkstationEquipmentEntity> machines) {}

    /** 复核每一行的来源，同时校验借调是否由其他已有班组流入。 */
    Resources resources(WorkstationPlanEntity plan, List<WorkstationLineEntity> rows, boolean lock, boolean active) {
        var operations = operations(plan.getMpsId(), lock, active);
        permit(rows.stream().allMatch(r -> operations.containsKey(r.getStepId())));
        if (WorkstationMode.MACHINE.equalsValue(plan.getMode())) {
            machines(Set.of(plan.getGroupId()), null, lock, active);
            var ids = rows.stream().map(WorkstationLineEntity::getEquipmentId).collect(Collectors.toSet());
            check(!ids.contains(null) && rows.stream().allMatch(r -> r.getEmployeeId() == null && !Boolean.TRUE.equals(r.getBorrowed())), INVALID);
            return new Resources(operations, Map.of(), machines(ids, plan.getGroupId(), lock, active));
        }
        employeeAccess();
        var ids = rows.stream().map(WorkstationLineEntity::getEmployeeId).collect(Collectors.toSet());
        check(!ids.isEmpty() && !ids.contains(null) && rows.stream().allMatch(r -> r.getEquipmentId() == null), INVALID);
        var people = lock ? employees.lock(new TreeSet<>(ids), resolver.resolve(DataScopeTypeEnum.PERSONNEL_EMPLOYEE))
                : employees.selectList(scopes.query(Wrappers.lambdaQuery(EmployeeEntity.class)
                    .in(EmployeeEntity::getId, ids), DataScopeTypeEnum.PERSONNEL_EMPLOYEE, EmployeeEntity::getDepartmentId));
        var byId = people.stream().collect(Collectors.toMap(EmployeeEntity::getId, Function.identity()));
        permit(byId.keySet().containsAll(ids));
        var owners = new TreeSet<Long>();
        owners.add(plan.getTeamId());
        var today = DateUtil.today();
        for (var row : rows) {
            var employee = byId.get(row.getEmployeeId());
            Long home = employee.getTeamId();
            if (active) {
                check(home != null && employee.getHireDate() != null && !today.isBefore(employee.getHireDate())
                        && (employee.getLeaveDate() == null || today.isBefore(employee.getLeaveDate())), INVALID);
                check(row.getHomeTeamId() == null || Objects.equals(row.getHomeTeamId(), home), "员工班组已改变，请重新分配");
                check(Objects.equals(row.getBorrowed(), !Objects.equals(home, plan.getTeamId())), "请按实际所属班组选取本组或借调员工");
                row.setHomeTeamId(home);
            }
            if (home != null) owners.add(home);
            if (row.getHomeTeamId() != null) owners.add(row.getHomeTeamId());
        }
        // 原班组和归入班组都必须在范围内，财务或派工的额外权限不能代替。
        teams(owners, lock, active);
        return new Resources(operations, byId, Map.of());
    }

    /** 限制方案主档所在的制单、生产班组或设备组。只开放有权核实来源的分支。 */
    void restrict(LambdaQueryWrapper<WorkstationPlanEntity> query, String mode) {
        var documents = visibleOrders();
        if (documents.isEmpty()) {
            query.isNull(WorkstationPlanEntity::getId);
            return;
        }
        query.in(WorkstationPlanEntity::getMpsId, documents);
        List<Long> teamsVisible = List.of();
        List<Long> groupsVisible = List.of();
        if (!WorkstationMode.MACHINE.equalsValue(mode) && teamVisible()) {
            teamAccess();
            teamsVisible = teamIds(false);
        }
        if (!WorkstationMode.PERSON.equalsValue(mode) && groupVisible()) {
            equipmentAccess(false);
            groupsVisible = equipment.selectList(equipmentScope(Wrappers.lambdaQuery(WorkstationEquipmentEntity.class)
                    .select(WorkstationEquipmentEntity::getId).isNull(WorkstationEquipmentEntity::getParentId)))
                    .stream().map(WorkstationEquipmentEntity::getId).toList();
        }
        // 空集合不生成 IN ()，也不能变成无条件查询。
        if (teamsVisible.isEmpty() && groupsVisible.isEmpty()) query.isNull(WorkstationPlanEntity::getId);
        else if (teamsVisible.isEmpty()) query.in(WorkstationPlanEntity::getGroupId, groupsVisible);
        else if (groupsVisible.isEmpty()) query.in(WorkstationPlanEntity::getTeamId, teamsVisible);
        else {
            var people = teamsVisible;
            var machines = groupsVisible;
            query.and(q -> q.in(WorkstationPlanEntity::getTeamId, people).or().in(WorkstationPlanEntity::getGroupId, machines));
        }
    }

    /** 班组选择及借调校验均使用来源实际部门范围。 */
    private List<Long> teamIds(boolean active) {
        var q = Wrappers.lambdaQuery(TeamEntity.class).select(TeamEntity::getId)
                .eq(active, TeamEntity::getDisabled, false).eq(active, TeamEntity::getProduction, true);
        return teams.selectList(scopes.query(q, DataScopeTypeEnum.PERSONNEL_TEAM, TeamEntity::getDepartmentId))
                .stream().map(TeamEntity::getId).toList();
    }

    /** 批量回填已按关联范围裁剪的单号和所属名称，不读取未授权的原单内容。 */
    record Names(Map<Long, String> documents, Map<Long, TeamEntity> teams, Map<Long, WorkstationEquipmentEntity> groups) {}

    /** 统一通过当前授权查询，详情和导出不使用快照文字回退。 */
    Names names(List<WorkstationPlanEntity> plans) {
        if (plans.isEmpty()) return new Names(Map.of(), Map.of(), Map.of());
        var ids = plans.stream().map(WorkstationPlanEntity::getMpsId).distinct().toList();
        var documents = orders.selectList(Wrappers.lambdaQuery(MpsOrder.class).select(MpsOrder::getId, MpsOrder::getNumber)
                        .in(MpsOrder::getId, ids)).stream().collect(Collectors.toMap(MpsOrder::getId, MpsOrder::getNumber));
        permit(documents.keySet().containsAll(ids));
        var staff = plans.stream().map(WorkstationPlanEntity::getTeamId).filter(Objects::nonNull).distinct().toList();
        var groups = plans.stream().map(WorkstationPlanEntity::getGroupId).filter(Objects::nonNull).distinct().toList();
        return new Names(documents, teams(staff, false, false), machines(groups, null, false, false));
    }

    /** 根据选项来源限定可用记录。参数只用于进一步收窄，不用于扩大记录范围。 */
    List<SelectOptionVO> options(String source, Long ownerId, boolean borrowed, String keyword) {
        action("query");
        var term = StringUtils.stripToNull(keyword);
        switch (source) {
            case "ORDER" -> {
                var ids = visibleOrders();
                if (ids.isEmpty()) return List.of();
                var q = Wrappers.lambdaQuery(MpsOrder.class).select(MpsOrder::getId, MpsOrder::getNumber)
                        .in(MpsOrder::getId, ids).eq(MpsOrder::getStatus, MpsService.APPROVED)
                        .like(term != null, MpsOrder::getNumber, term).orderByDesc(MpsOrder::getId);
                return orders.selectList(new Page<>(1, 100, false), q).stream()
                        .map(d -> new SelectOptionVO(d.id, d.number)).toList();
            }
            case "TEAM" -> {
                teamAccess();
                var q = Wrappers.lambdaQuery(TeamEntity.class).select(TeamEntity::getId, TeamEntity::getName)
                        .eq(TeamEntity::getDisabled, false).eq(TeamEntity::getProduction, true)
                        .like(term != null, TeamEntity::getName, term).orderByAsc(TeamEntity::getName, TeamEntity::getId);
                return teams.selectList(new Page<>(1, 100, false), scopes.query(q, DataScopeTypeEnum.PERSONNEL_TEAM,
                        TeamEntity::getDepartmentId)).stream().map(t -> new SelectOptionVO(t.getId(), t.getName())).toList();
            }
            case "EMPLOYEE" -> {
                employeeAccess();
                check(ownerId != null, INVALID);
                teams(Set.of(ownerId), false, true);
                if (borrowed) action("borrow");
                var owners = borrowed ? teamIds(true) : List.of(ownerId);
                if (owners.isEmpty()) return List.of();
                var today = DateUtil.today();
                var q = Wrappers.lambdaQuery(EmployeeEntity.class).select(EmployeeEntity::getId, EmployeeEntity::getName)
                        .in(EmployeeEntity::getTeamId, owners).ne(borrowed, EmployeeEntity::getTeamId, ownerId)
                        .le(EmployeeEntity::getHireDate, today)
                        .and(x -> x.isNull(EmployeeEntity::getLeaveDate).or().gt(EmployeeEntity::getLeaveDate, today))
                        .like(term != null, EmployeeEntity::getName, term).orderByAsc(EmployeeEntity::getName, EmployeeEntity::getId);
                return employees.selectList(new Page<>(1, 100, false), scopes.query(q, DataScopeTypeEnum.PERSONNEL_EMPLOYEE,
                        EmployeeEntity::getDepartmentId)).stream().map(e -> new SelectOptionVO(e.getId(), e.getName())).toList();
            }
            case "GROUP", "MACHINE" -> {
                boolean line = "MACHINE".equals(source);
                check(line == (ownerId != null), INVALID);
                equipmentAccess(line);
                if (line) machines(Set.of(ownerId), null, false, true);
                var q = equipmentScope(Wrappers.lambdaQuery(WorkstationEquipmentEntity.class)
                        .select(WorkstationEquipmentEntity::getId, WorkstationEquipmentEntity::getName)
                        .eq(WorkstationEquipmentEntity::getStatus, WorkstationEquipmentStatus.ENABLED.name())
                        .isNull(!line, WorkstationEquipmentEntity::getParentId).eq(line, WorkstationEquipmentEntity::getParentId, ownerId)
                        .like(term != null, WorkstationEquipmentEntity::getName, term)
                        .orderByAsc(WorkstationEquipmentEntity::getName, WorkstationEquipmentEntity::getId));
                return equipment.selectList(new Page<>(1, 100, false), q).stream()
                        .map(e -> new SelectOptionVO(e.getId(), e.getName())).toList();
            }
            default -> throw new BusinessException(UserErrorCode.PARAM_ERROR, "请核对选项来源");
        }
    }
}
