package com.diluxue.diplus.boot.module.business.personnel.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.service.DataChangeLogService;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityAddDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityPlanDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityUpdateDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeAddDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeUpdateDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.TeamAddDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.TeamUpdateDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.CapacityEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.TeamEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.CapacityVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.CapacityPlanVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.TeamVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.query.CapacityQueryDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.query.EmployeeQueryDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.query.TeamQueryDTO;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeDao;
import com.diluxue.diplus.boot.module.business.personnel.dao.TeamDao;
import com.diluxue.diplus.boot.module.business.personnel.dao.CapacityDao;

/** 业务员工及班组人力。跨域引用只提供已授权投影，不向业务方暴露人员实体。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class PersonnelService {
    /** 单次日人力建档覆盖最多一个长月，控制事务内锁定时间。 */
    private static final int MAX_CAPACITY_DAYS = 31;
    /** 班组日人力刷新和产线已保存工时的来源读权一致。 */
    private static final List<String> CAPACITY_PLAN_FIELDS = List.of(
            "teamId", "workDate", "people", "hours", "extraPeople", "extraHours", "personHours");

    private final EmployeeDao employeeDao;
    private final TeamDao teamDao;
    private final CapacityDao capacityDao;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final UserService users;
    private final BizNoUtil numbers;
    private final AuditEventPublisher publisher;
    private final DataChangeLogService logs;

    /** 原单已通过范围复核 -> 复查变更记录权 -> 只取最近二十次操作和时间。 */
    private List<String> history(String resource, int business, Long id) {
        // 变更记录不向无日志权限的用户显示。
        if (!fields.canView(resource, "history") || !granted("support:dataChangeLog:query")) return null;
        // 仅投影操作摘要，不加载日志快照或内部主键。
        var filter = Wrappers.lambdaQuery(DataChangeLogEntity.class)
                .select(DataChangeLogEntity::getOccurTime, DataChangeLogEntity::getOperation)
                .eq(DataChangeLogEntity::getBusinessType, business).eq(DataChangeLogEntity::getTargetDataId, id)
                .eq(DataChangeLogEntity::getDeleted, 0)
                .orderByDesc(DataChangeLogEntity::getOccurTime, DataChangeLogEntity::getId);
        return logs.page(new Page<DataChangeLogEntity>(1, 20, false), filter).getRecords().stream()
                .map(row -> row.getOccurTime() + " · " + row.getOperation()).toList();
    }

    /** 校验新增输入的主档查看权 -> 仅接受已授权新增字段。 */
    private void checkCreation(String resource, Object input) {
        // 请求体绑定已过滤无新增权字段，另查原业务字段查看权。
        var submitted = RequestUtil.getSubmittedProperties(input);
        if (submitted == null) return;
        for (var key : submitted) {
            // 动态字段由页面设计服务逐键核验。起止日期共同使用工作日期的读写权。
            if ("extensions".equals(key)) continue;
            var field = input instanceof CapacityAddDTO && ("endDate".equals(key) || "weekdays".equals(key)) ? "workDate" : key;
            // 同时检查主档可见和新增可填，避免借由别名扩权。
            require(fields.canView(resource, field) && fields.canEdit(resource + "Create", field));
        }
    }

    /** 读取当前人和授权 -> 同时核验来源入口和名称。 */
    private boolean canReference(String permission, String resource) {
        return granted(permission) && fields.canView(resource, "name");
    }

    /** 复用当前认证身份 -> 核验功能权限。 */
    private boolean granted(String permission) {
        // 开放平台使用当前请求的有效身份。
        var user = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission));
    }

    /** 复核考勤及工资的员工来源。原档读取与使用员工姓名作为来源的权限分别判断。 */
    public void requireEmployeeReference() {
        require(canReference("personnel:employee:query", "personnelEmployee"));
    }

    /**
     * 只读取本次引用范围内的业务员工主键，保留档案可见的离职历史。
     * @param ids 业务员工主键，不接受账号、工号或姓名替代
     * @return 当前身份可见的员工主键
     */
    public List<Long> referenceEmployeeIds(List<Long> ids) {
        require(granted("personnel:employee:query"));
        if (ids.isEmpty()) return List.of();
        var query = Wrappers.lambdaQuery(EmployeeEntity.class).select(EmployeeEntity::getId).in(EmployeeEntity::getId, ids);
        return employeeDao.selectList(scopes.query(query, DataScopeTypeEnum.PERSONNEL_EMPLOYEE,
                EmployeeEntity::getDepartmentId)).stream().map(EmployeeEntity::getId).toList();
    }

    /** 按班组详情的本人及部门范围读取，不以当前是否排程或启用替代历史可见性。 */
    List<Long> referenceTeamIds(List<Long> ids) {
        require(granted("personnel:team:query"));
        if (ids.isEmpty()) return List.of();
        var query = Wrappers.lambdaQuery(TeamEntity.class).select(TeamEntity::getId).in(TeamEntity::getId, ids);
        return teamDao.selectList(scopes.query(query, DataScopeTypeEnum.PERSONNEL_TEAM,
                TeamEntity::getDepartmentId)).stream().map(TeamEntity::getId).toList();
    }

    /** 仅以真实班组外键求交，日人力和班组两个范围分别生效。 */
    List<Long> referenceCapacityIds(List<Long> ids) {
        require(granted("personnel:capacity:query") && fields.canView("personnelCapacity", "teamId")
                && canReference("personnel:team:query", "personnelTeam"));
        if (ids.isEmpty()) return List.of();
        var query = Wrappers.lambdaQuery(CapacityEntity.class).select(CapacityEntity::getId, CapacityEntity::getTeamId)
                .in(CapacityEntity::getId, ids);
        var rows = capacityDao.selectList(scopes.query(query, DataScopeTypeEnum.PERSONNEL_CAPACITY,
                CapacityEntity::getDepartmentId));
        // 仅查询命中行关联的班组，不枚举其他部门或未引用的班组。
        var teams = new HashSet<>(referenceTeamIds(rows.stream().map(CapacityEntity::getTeamId)
                .filter(Objects::nonNull).distinct().toList()));
        return rows.stream().filter(row -> teams.contains(row.getTeamId())).map(CapacityEntity::getId).toList();
    }

    /**
     * 执行流程：检查日人力和班组字段 -> 按两种来源的真实范围取交集 -> 只返回可展示快照的日人力键。
     * @param ids 已授权产线的候选日人力键
     * @return 获准读取正班和加班分项的原记录键，不返回当前工时
     */
    public List<Long> visibleScheduleCapacityIds(List<Long> ids) {
        // 历史配置只核当前可见范围。班组更名、停用或工时变动不得重算当年快照。
        if (ids.isEmpty() || !canReference("personnel:team:query", "personnelTeam")
                || !granted("personnel:capacity:query") || !fields.canView("personnelTeam", "disabled")
                || !fields.canView("personnelTeam", "scheduled")) return List.of();
        // 任一分项无权时均不展示，否则可从合计反推另一项。
        for (var key : CAPACITY_PLAN_FIELDS) {
            if (!fields.canView("personnelCapacity", key)) return List.of();
        }
        return referenceCapacityIds(ids);
    }

    /** 核验员工来源 -> 按本人及部门范围仅查主键，包含已离职历史。 */
    public List<Long> visibleEmployeeIds() {
        // 缺少查询或姓名权限时不允许按员工检索。
        if (!canReference("personnel:employee:query", "personnelEmployee")) return List.of();
        // 仅向受控的内部调用方提供主键。
        var filter = Wrappers.lambdaQuery(EmployeeEntity.class).select(EmployeeEntity::getId);
        return employeeDao.selectList(scopes.query(filter, DataScopeTypeEnum.PERSONNEL_EMPLOYEE,
                EmployeeEntity::getDepartmentId)).stream().map(EmployeeEntity::getId).toList();
    }

    /** 过滤可见在职员工或历史员工 -> 按主键提供姓名，调用方检查缺失键。 */
    public Map<Long, String> employeeNames(Collection<Long> ids, boolean lock) {
        // 名称由业务档案维护，不允许尝试系统账号同号回退。
        return employees(ids, lock).stream().collect(Collectors.toMap(EmployeeEntity::getId, EmployeeEntity::getName));
    }

    /** 上游已核实原单和原员工 -> 锁定历史身份，允许离职后的作废、冲销和撤审。 */
    public Map<Long, String> lockHistoricalEmployeeNames(Collection<Long> ids) {
        // 只供已有关联的反向操作，不作为新建时的员工选项。
        return lockedEmployees(ids).stream().collect(Collectors.toMap(EmployeeEntity::getId, EmployeeEntity::getName));
    }

    /** 先核实业务日期 -> 锁定人员 -> 按业务发生日而非补录日判断在职。 */
    public Map<Long, String> lockEmployeeNamesOn(Collection<Long> ids, LocalDate day) {
        // 缺失业务日期不能默认按历史人员放行。
        check(day != null, "请选择业务日期");
        return lockedEmployees(ids).stream().filter(row -> active(row, day))
                .collect(Collectors.toMap(EmployeeEntity::getId, EmployeeEntity::getName));
    }

    /** 校验查询权、姓名权及事务 -> 按主键顺序锁定授权员工。 */
    private List<EmployeeEntity> lockedEmployees(Collection<Long> ids) {
        // 空集不访问数据库，缺权不暴露身份。
        if (ids == null || ids.isEmpty() || !canReference("personnel:employee:query", "personnelEmployee")) return List.of();
        // 锁必须保留至调用方事务提交。
        check(TransactionSynchronizationManager.isActualTransactionActive(), "锁定员工须在业务写事务中执行");
        return employeeDao.lock(ids, resolver.resolve(DataScopeTypeEnum.PERSONNEL_EMPLOYEE));
    }

    /** 核验入职日期权 -> 按员工范围查询，供工龄奖计算使用。 */
    public Map<Long, LocalDate> employeeHireDates(Collection<Long> ids, boolean lock) {
        // 日期未授权时不返回任何行。
        if (!fields.canView("personnelEmployee", "hireDate")) return Map.of();
        return employees(ids, lock).stream().collect(Collectors.toMap(EmployeeEntity::getId, EmployeeEntity::getHireDate));
    }

    /** 核验岗位权 -> 排除未填岗位 -> 给绩效提供可见岗位名称。 */
    public Map<Long, String> employeePositions(Collection<Long> ids, boolean lock) {
        // 无岗位的员工不得默认匹配绩效标准。
        if (!fields.canView("personnelEmployee", "positionName")) return Map.of();
        return employees(ids, lock).stream().filter(row -> StringUtils.isNotBlank(row.getPositionName()))
                .collect(Collectors.toMap(EmployeeEntity::getId, EmployeeEntity::getPositionName));
    }

    /** 核验来源与主键 -> 查询历史或在上游写事务内按主键顺序锁定在职人员。 */
    private List<EmployeeEntity> employees(Collection<Long> ids, boolean lock) {
        // 空参数不得退化为全库查询。
        if (ids == null || ids.isEmpty() || !canReference("personnel:employee:query", "personnelEmployee")) return List.of();
        if (lock) {
            // 旧系统离职后仍保留历史，禁止新增业务引用。
            var today = DateUtil.today();
            return lockedEmployees(ids).stream()
                    .filter(row -> active(row, today)).toList();
        }
        // 历史回显不受当前在职状态限制。
        var query = Wrappers.lambdaQuery(EmployeeEntity.class).in(EmployeeEntity::getId, ids)
                .select(EmployeeEntity::getId, EmployeeEntity::getName, EmployeeEntity::getHireDate, EmployeeEntity::getPositionName);
        return employeeDao.selectList(scopes.query(query, DataScopeTypeEnum.PERSONNEL_EMPLOYEE, EmployeeEntity::getDepartmentId));
    }

    /** 检查入职日 -> 排除离职当日及之后。 */
    public static boolean active(EmployeeEntity row, LocalDate day) {
        // 在职条件与选择器保持一致。
        return !day.isBefore(row.getHireDate()) && (row.getLeaveDate() == null || day.isBefore(row.getLeaveDate()));
    }

    /** 复核来源权限 -> 锁定可用班组 -> 拒绝越权或停用引用。 */
    private TeamEntity activeTeam(Long id) {
        // 新增关联不依赖历史选项。
        require(canReference("personnel:team:query", "personnelTeam"));
        var rows = teamDao.lock(List.of(id), resolver.resolve(DataScopeTypeEnum.PERSONNEL_TEAM));
        require(rows.size() == 1 && Boolean.FALSE.equals(rows.getFirst().getDisabled()));
        return rows.getFirst();
    }

    /** 检查本档字段和班组权限 -> 批量读取可见班组名称。 */
    private Map<Long, String> teamNames(String resource, List<Long> ids) {
        // 历史回显保留已停用班组。
        if (ids.isEmpty() || !fields.canView(resource, "teamId") || !canReference("personnel:team:query", "personnelTeam")) return Map.of();
        var filter = Wrappers.lambdaQuery(TeamEntity.class).select(TeamEntity::getId, TeamEntity::getName).in(TeamEntity::getId, ids);
        return teamDao.selectList(scopes.query(filter, DataScopeTypeEnum.PERSONNEL_TEAM, TeamEntity::getDepartmentId))
                .stream().collect(Collectors.toMap(TeamEntity::getId, TeamEntity::getName));
    }

    /** 读取当前部门 -> 检查建档后仍有权访问。 */
    private Long department(DataScopeTypeEnum type) {
        // 新增不接受浏览器指定归属。
        var dept = RequestUtil.getRequestUser().getDepartmentId();
        var scope = resolver.resolve(type);
        require(dept != null && (scope.kind() == ResolvedDataScope.Kind.ALL || scope.kind() == ResolvedDataScope.Kind.SELF
                || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS || scope.departmentIds().contains(dept)));
        return dept;
    }

    /** 核验全部分项 -> 检查综合分权限。 */
    private boolean canRank() {
        // 避免按综合分推断被隐藏的单项。
        return List.of("qualityScore", "speedScore", "skillScore", "totalScore").stream()
                .allMatch(key -> fields.canView("personnelEmployee", key));
    }

    /** 分项完整时相加 -> 缺任一评分时不参加排名。 */
    static Integer score(EmployeeEntity row) {
        // 零分是有效评分。
        if (row.getQualityScore() == null || row.getSpeedScore() == null || row.getSkillScore() == null) return null;
        return row.getQualityScore() + row.getSpeedScore() + row.getSkillScore();
    }

    /** 叠加个人日工时 -> 验证自然日上限 -> 乘以调整后人数。 */
    static BigDecimal personHours(CapacityEntity row) {
        // 以小时计量，保留输入小数位。
        var duration = row.getHours().add(row.getExtraHours());
        check(duration.compareTo(BigDecimal.valueOf(24)) <= 0, "每人每天合计工时不能超过24小时");
        return duration.multiply(BigDecimal.valueOf(row.getPeople() + row.getExtraPeople()));
    }

    /** 采集版本变化 -> 提交后投递变更，不写姓名、评分、工时及扩展值。 */
    private void audit(Integer business, Long id, Integer version, String title) {
        // 仅使用已认证请求上下文。
        var context = AuditContextHolder.get();
        check(context != null, "人员业务缺少审计上下文");
        // 变更日志只含版本和操作。
        var change = AuditFieldChange.builder().field("version").label("版本")
                .before(version == null ? null : version.toString()).after(version == null ? "1" : Integer.toString(version + 1)).build();
        var action = version == null ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var operation = (version == null ? "新增" : "修改") + title;
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var event = new DataChangeAuditEventCommand(context, id, business, action.getValue(), source.getValue(),
                null, operation, null, null, null, null, operation, List.of(change));
        // 事务失败不发布。
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 主事务成功 -> 交异步审计队列。 */
            @Override
            public void afterCommit() {
                // 统一处理排队和重试。
                publisher.publish(event);
            }
        });
    }

    /** 约束失败 -> 记录固定业务提示 -> 中止事务。 */
    private static void check(boolean ok, String message) {
        if (!ok) {
            log.error("人员管理 - 业务校验失败，原因 {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /** 缺少来源或记录权限 -> 不区分不存在与越权。 */
    private static void require(boolean ok) {
        if (!ok) {
            log.error("人员管理 - 档案或来源不可用");
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "档案或来源不可用，请核对权限和状态");
        }
    }

    /** 唯一键冲突 -> 返回固定提示，禁止回显索引值。 */
    private static BusinessException duplicate() {
        log.error("人员管理 - 档案业务键重复");
        return new BusinessException(UserErrorCode.PARAM_ERROR, "编码或班组工作日重复，请核对后重试");
    }

    /** 校验查询范围 -> 叠加动态条件和记录范围 -> 批量生成业务员工视图。 */
    public PageResult<EmployeeVO> queryEmployeePage(EmployeeQueryDTO query) {
        // 不允许负页数关闭分页或自定义未授权排序。
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "请检查分页参数");
        query.setSortItemList(null);
        // 排名也须可见全部分项。
        if (query.isRanking()) require(canRank());
        // 同一条件进入计数和翻页。
        var filter = design.restrict(query.toWrapper(), "personnelEmployee", query.getExtensionFilter());
        // 反查班组成员前复核班组名称、记录及员工归属字段权限。
        if (query.getTeamId() != null) {
            require(teamNames("personnelEmployee", List.of(query.getTeamId())).containsKey(query.getTeamId()));
            filter.eq(EmployeeEntity::getTeamId, query.getTeamId());
        }
        var page = employeeDao.selectPage(PageUtil.convert2PageQuery(query),
                scopes.query(filter, DataScopeTypeEnum.PERSONNEL_EMPLOYEE, EmployeeEntity::getDepartmentId));
        // 脱敏回显与详情复用。
        return PageUtil.convert2PageResult(page, employeeViews(page.getRecords(), false));
    }

    /** 主键叠加部门与本人范围 -> 命中时投影，否则统一拒绝。 */
    public EmployeeVO queryEmployee(Long id) {
        // 详情不能通过主键绕过列表范围。
        var filter = Wrappers.lambdaQuery(EmployeeEntity.class).eq(EmployeeEntity::getId, id);
        var row = employeeDao.selectOne(scopes.query(filter, DataScopeTypeEnum.PERSONNEL_EMPLOYEE, EmployeeEntity::getDepartmentId));
        require(row != null);
        var result = employeeViews(List.of(row), true).getFirst();
        // 只有原档范围内的详情才附带变更记录。
        result.setHistory(history("personnelEmployee", DataChangeLogBusinessTypeEnum.PERSONNEL_EMPLOYEE_VALUE, id));
        return result;
    }

    /** 复制可输出列 -> 复核关联 -> 按主键加载扩展和审计姓名。 */
    private List<EmployeeVO> employeeViews(List<EmployeeEntity> records, boolean detail) {
        // 实体不直接对外序列化。
        var rows = BeanUtil.copyList(records, EmployeeVO.class);
        // 一次批量裁剪来源班组，禁止回显越权键。
        var labels = teamNames("personnelEmployee", rows.stream().map(EmployeeVO::getTeamId).filter(Objects::nonNull).distinct().toList());
        rows.forEach(row -> {
            if (row.getTeamId() != null) {
                row.setTeamName(labels.get(row.getTeamId()));
                if (row.getTeamName() == null) row.setTeamId(null);
            }
        });
        // 任何来源评分撤权均隐藏综合分。
        if (!canRank()) rows.forEach(row -> row.setTotalScore(null));
        // 按页读取扩展，不逐条解析操作人员。
        design.fill("personnelEmployee", rows);
        users.fillAuditNames(rows, "personnelEmployee", detail);
        return rows;
    }

    /** 检查来源名称 -> 仅选在用档案 -> 组合可见编码和名称。 */
    public List<SelectOptionVO> queryEmployeeOptions(String keyword) {
        // 不允许从编码推测隐藏的名称。
        if (!canReference("personnel:employee:query", "personnelEmployee")) return List.of();
        // 可见的编码既可作为搜索条件也可用于区分同名员工。
        boolean code = fields.canView("personnelEmployee", "code");
        // 限定选项需要的列。
        var query = Wrappers.lambdaQuery(EmployeeEntity.class)
                .select(EmployeeEntity::getId, EmployeeEntity::getCode, EmployeeEntity::getName)
                .orderByAsc(EmployeeEntity::getName, EmployeeEntity::getId);
        // 仅可查询有权查看的标签。
        if (StringUtils.isNotBlank(keyword)) query.and(group -> {
            group.like(EmployeeEntity::getName, keyword.strip());
            if (code) group.or().like(EmployeeEntity::getCode, keyword.strip());
        });
        // 在职或启用状态由服务端取值。
        var today = DateUtil.today();
        query.le(EmployeeEntity::getHireDate, today)
                .and(group -> group.isNull(EmployeeEntity::getLeaveDate).or().gt(EmployeeEntity::getLeaveDate, today));
        // 选项与引用校验共享范围。
        return employeeDao.selectList(scopes.query(query, DataScopeTypeEnum.PERSONNEL_EMPLOYEE, EmployeeEntity::getDepartmentId))
                .stream().map(row -> new SelectOptionVO(row.getId(),
                        code ? row.getCode() + " · " + row.getName() : row.getName())).toList();
    }

    /** 规范输入 -> 应用业务员工业务约束 -> 复核公司规则。 */
    private void normalize(EmployeeEntity row, EmployeeEntity old) {
        // 旧编码只清理首尾空白，空白新档发号。
        row.setCode(StringUtils.stripToNull(row.getCode()));
        if (row.getCode() == null && old == null) row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.PERSONNEL_EMPLOYEE));
        row.setName(StringUtils.strip(row.getName()));
        // 离职日期为首个非在职日。
        check(row.getLeaveDate() == null || !row.getLeaveDate().isBefore(row.getHireDate()), "离职日期不能早于入职日期");
        // 仅在换组时强制新组启用，已有停用班组仍保留历史。
        if (old != null && old.getTeamId() != null && !Objects.equals(old.getTeamId(), row.getTeamId())) {
            // 取消或更换原班组也须可见原来源。
            require(teamNames("personnelEmployee", List.of(old.getTeamId())).containsKey(old.getTeamId()));
        }
        if (row.getTeamId() != null && (old == null || !row.getTeamId().equals(old.getTeamId()))) activeTeam(row.getTeamId());
        // 评分不全时不参加排名。
        row.setTotalScore(score(row));
        // 仅对变化值执行公司必填规则。
        design.validateRequired("personnelEmployee", row, old);
    }

    /** 检查建档范围 -> 写入业务员工和扩展 -> 提交后发布不含员工资料的审计。 */
    @Transactional(rollbackFor = Exception.class)
    public String createEmployee(EmployeeAddDTO input) {
        // 服务端生成归属及版本。
        checkCreation("personnelEmployee", input);
        var row = BeanUtil.copy(input, EmployeeEntity.class);
        row.setDepartmentId(department(DataScopeTypeEnum.PERSONNEL_EMPLOYEE));
        row.setVersion(1);
        // 先复核班组和字段，再写入。
        normalize(row, null);
        RequestUtil.verifyCurrentSession();
        try {
            // 唯一冲突不向调用方透露其他部门资料。
            check(employeeDao.insert(row) == 1, "未能保存业务员工");
        } catch (DuplicateKeyException conflict) {
            throw duplicate();
        }
        // 未提交扩展时也校验必填，失败回滚。
        design.save("personnelEmployee", row.getId(), input.getExtensions(), true);
        audit(DataChangeLogBusinessTypeEnum.PERSONNEL_EMPLOYEE_VALUE, row.getId(), null, "业务员工");
        return row.getId().toString();
    }

    /**
     * 仅在技能分项或其动态值发生实际变动后推进员工版本。
     * 与技能写入共用事务和范围，不重复计算员工评分，不触碰工资、派工或擅长技能。
     * @param owner 已在本事务内按范围锁定的员工
     */
    void commitSkills(EmployeeEntity owner) {
        commitEmployeeDetail(owner, "业务员工工序技能", EmployeeSkillAccess.CONFLICT);
    }

    /** 职务等级关联或解除确认 -> 同事务推进员工版本并记脱敏变更，不覆盖原等级文字或工资。 */
    void commitGrade(EmployeeEntity owner) {
        commitEmployeeDetail(owner, "业务员工职务等级", "员工或职务等级已变化，请刷新后重试");
    }

    /** 按锁内员工主键、部门和原版本检查写入范围，实际变化才增加一次版本和审计。 */
    private void commitEmployeeDetail(EmployeeEntity owner, String title, String conflict) {
        // 同一版本只能被主档或技能保存其中之一推进。
        var update = Wrappers.lambdaUpdate(EmployeeEntity.class).eq(EmployeeEntity::getId, owner.getId())
                .eq(EmployeeEntity::getVersion, owner.getVersion())
                .set(EmployeeEntity::getVersion, owner.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(employeeDao.update(new EmployeeEntity(), scopes.update(update, DataScopeTypeEnum.PERSONNEL_EMPLOYEE,
                EmployeeEntity::getDepartmentId)) == 1, conflict);
        audit(DataChangeLogBusinessTypeEnum.PERSONNEL_EMPLOYEE_VALUE, owner.getId(), owner.getVersion(), title);
    }

    /** 在范围内加锁 -> 合并授权属性 -> 主档与扩展同事务按版本更新。 */
    @Transactional(rollbackFor = Exception.class)
    public void updateEmployee(EmployeeUpdateDTO input) {
        // 锁定最新资料，避免用历史值覆盖其他人的调整。
        var locked = employeeDao.lock(List.of(input.getId()), resolver.resolve(DataScopeTypeEnum.PERSONNEL_EMPLOYEE));
        require(locked.size() == 1);
        // 锁内校验旧版本并保留缺权字段。
        var old = locked.getFirst();
        check(old.getVersion().equals(input.getVersion()), "资料已变更，请刷新重试");
        var merged = fields.merge(BeanUtil.copy(old, EmployeeUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, EmployeeEntity.class);
        normalize(row, old);
        // 始终使用主键与范围双重限定，允许显式置空。
        var update = Wrappers.lambdaUpdate(EmployeeEntity.class).eq(EmployeeEntity::getId, old.getId());
        // 仅覆盖已改变的工号。
        update.set(!Objects.equals(old.getCode(), row.getCode()), EmployeeEntity::getCode, row.getCode());
        // 仅覆盖已改变的姓名。
        update.set(!Objects.equals(old.getName(), row.getName()), EmployeeEntity::getName, row.getName());
        // 仅覆盖已改变的班组。
        update.set(!Objects.equals(old.getTeamId(), row.getTeamId()), EmployeeEntity::getTeamId, row.getTeamId());
        // 仅覆盖已改变的岗位。
        update.set(!Objects.equals(old.getPositionName(), row.getPositionName()), EmployeeEntity::getPositionName, row.getPositionName());
        // 仅覆盖已改变的入职日期。
        update.set(!Objects.equals(old.getHireDate(), row.getHireDate()), EmployeeEntity::getHireDate, row.getHireDate());
        // 仅覆盖已改变的离职日期。
        update.set(!Objects.equals(old.getLeaveDate(), row.getLeaveDate()), EmployeeEntity::getLeaveDate, row.getLeaveDate());
        // 仅覆盖已改变的员工等级。
        update.set(!Objects.equals(old.getGrade(), row.getGrade()), EmployeeEntity::getGrade, row.getGrade());
        // 仅覆盖已改变的擅长技能。
        update.set(!Objects.equals(old.getSkills(), row.getSkills()), EmployeeEntity::getSkills, row.getSkills());
        // 仅覆盖已改变的质量评分。
        update.set(!Objects.equals(old.getQualityScore(), row.getQualityScore()), EmployeeEntity::getQualityScore, row.getQualityScore());
        // 仅覆盖已改变的效率评分。
        update.set(!Objects.equals(old.getSpeedScore(), row.getSpeedScore()), EmployeeEntity::getSpeedScore, row.getSpeedScore());
        // 仅覆盖已改变的技能评分。
        update.set(!Objects.equals(old.getSkillScore(), row.getSkillScore()), EmployeeEntity::getSkillScore, row.getSkillScore());
        // 仅覆盖已改变的综合分。
        update.set(!Objects.equals(old.getTotalScore(), row.getTotalScore()), EmployeeEntity::getTotalScore, row.getTotalScore());
        // 仅覆盖已改变的备注。
        update.set(!Objects.equals(old.getRemark(), row.getRemark()), EmployeeEntity::getRemark, row.getRemark());
        // 仅扩展变化同样推进版本。
        RequestUtil.verifyCurrentSession();
        boolean extra = design.save("personnelEmployee", old.getId(), input.getExtensions(), false);
        if (!extra && StringUtils.isBlank(update.getSqlSet())) return;
        // 由乐观锁插件推进版本。
        var patch = new EmployeeEntity();
        patch.setVersion(old.getVersion());
        try {
            // 写操作再次应用范围。
            check(employeeDao.update(patch, scopes.update(update, DataScopeTypeEnum.PERSONNEL_EMPLOYEE, EmployeeEntity::getDepartmentId)) == 1,
                    "资料已变更，请刷新重试");
        } catch (DuplicateKeyException conflict) {
            throw duplicate();
        }
        // 保留版本变化，不记录个人资料。
        audit(DataChangeLogBusinessTypeEnum.PERSONNEL_EMPLOYEE_VALUE, old.getId(), old.getVersion(), "业务员工");
    }

    /** 校验查询范围 -> 叠加动态条件和记录范围 -> 批量生成生产班组视图。 */
    public PageResult<TeamVO> queryTeamPage(TeamQueryDTO query) {
        // 不允许负页数关闭分页或自定义未授权排序。
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "请检查分页参数");
        query.setSortItemList(null);
        // 同一条件进入计数和翻页。
        var filter = design.restrict(query.toWrapper(), "personnelTeam", query.getExtensionFilter());
        var page = teamDao.selectPage(PageUtil.convert2PageQuery(query),
                scopes.query(filter, DataScopeTypeEnum.PERSONNEL_TEAM, TeamEntity::getDepartmentId));
        // 脱敏回显与详情复用。
        return PageUtil.convert2PageResult(page, teamViews(page.getRecords(), false));
    }

    /** 主键叠加部门与本人范围 -> 命中时投影，否则统一拒绝。 */
    public TeamVO queryTeam(Long id) {
        // 详情不能通过主键绕过列表范围。
        var filter = Wrappers.lambdaQuery(TeamEntity.class).eq(TeamEntity::getId, id);
        var row = teamDao.selectOne(scopes.query(filter, DataScopeTypeEnum.PERSONNEL_TEAM, TeamEntity::getDepartmentId));
        require(row != null);
        var result = teamViews(List.of(row), true).getFirst();
        // 只有原档范围内的详情才附带变更记录。
        result.setHistory(history("personnelTeam", DataChangeLogBusinessTypeEnum.PERSONNEL_TEAM_VALUE, id));
        return result;
    }

    /** 复制可输出列 -> 复核关联 -> 按主键加载扩展和审计姓名。 */
    private List<TeamVO> teamViews(List<TeamEntity> records, boolean detail) {
        // 实体不直接对外序列化。
        var rows = BeanUtil.copyList(records, TeamVO.class);
        // 按页读取扩展，不逐条解析操作人员。
        design.fill("personnelTeam", rows);
        users.fillAuditNames(rows, "personnelTeam", detail);
        return rows;
    }

    /** 检查来源名称 -> 仅选在用档案 -> 组合可见编码和名称。 */
    public List<SelectOptionVO> queryTeamOptions(String keyword) {
        // 不允许从编码推测隐藏的名称。
        if (!canReference("personnel:team:query", "personnelTeam")) return List.of();
        // 可见的编码既可作为搜索条件也可用于区分同名员工。
        boolean code = fields.canView("personnelTeam", "code");
        // 限定选项需要的列。
        var query = Wrappers.lambdaQuery(TeamEntity.class)
                .select(TeamEntity::getId, TeamEntity::getCode, TeamEntity::getName)
                .orderByAsc(TeamEntity::getName, TeamEntity::getId);
        // 仅可查询有权查看的标签。
        if (StringUtils.isNotBlank(keyword)) query.and(group -> {
            group.like(TeamEntity::getName, keyword.strip());
            if (code) group.or().like(TeamEntity::getCode, keyword.strip());
        });
        // 在职或启用状态由服务端取值。
        query.eq(TeamEntity::getDisabled, false);
        // 选项与引用校验共享范围。
        return teamDao.selectList(scopes.query(query, DataScopeTypeEnum.PERSONNEL_TEAM, TeamEntity::getDepartmentId))
                .stream().map(row -> new SelectOptionVO(row.getId(),
                        code ? row.getCode() + " · " + row.getName() : row.getName())).toList();
    }

    /** 规范输入 -> 应用生产班组业务约束 -> 复核公司规则。 */
    private void normalize(TeamEntity row, TeamEntity old) {
        // 旧编码只清理首尾空白，空白新档发号。
        row.setCode(StringUtils.stripToNull(row.getCode()));
        if (row.getCode() == null && old == null) row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.PERSONNEL_TEAM));
        row.setName(StringUtils.strip(row.getName()));
        // 未勾选时按否保存。
        row.setProduction(Boolean.TRUE.equals(row.getProduction()));
        // 未勾选时按否保存。
        row.setOutsourced(Boolean.TRUE.equals(row.getOutsourced()));
        // 未勾选时按否保存。
        row.setScheduled(Boolean.TRUE.equals(row.getScheduled()));
        // 未勾选时按否保存。
        row.setDisabled(Boolean.TRUE.equals(row.getDisabled()));
        // 仅对变化值执行公司必填规则。
        design.validateRequired("personnelTeam", row, old);
    }

    /** 检查建档范围 -> 写入生产班组和扩展 -> 提交后发布不含员工资料的审计。 */
    @Transactional(rollbackFor = Exception.class)
    public String createTeam(TeamAddDTO input) {
        // 服务端生成归属及版本。
        checkCreation("personnelTeam", input);
        var row = BeanUtil.copy(input, TeamEntity.class);
        row.setDepartmentId(department(DataScopeTypeEnum.PERSONNEL_TEAM));
        row.setVersion(1);
        // 先复核班组和字段，再写入。
        normalize(row, null);
        RequestUtil.verifyCurrentSession();
        try {
            // 唯一冲突不向调用方透露其他部门资料。
            check(teamDao.insert(row) == 1, "未能保存生产班组");
        } catch (DuplicateKeyException conflict) {
            throw duplicate();
        }
        // 未提交扩展时也校验必填，失败回滚。
        design.save("personnelTeam", row.getId(), input.getExtensions(), true);
        audit(DataChangeLogBusinessTypeEnum.PERSONNEL_TEAM_VALUE, row.getId(), null, "生产班组");
        return row.getId().toString();
    }

    /** 在范围内加锁 -> 合并授权属性 -> 主档与扩展同事务按版本更新。 */
    @Transactional(rollbackFor = Exception.class)
    public void updateTeam(TeamUpdateDTO input) {
        // 锁定最新资料，避免用历史值覆盖其他人的调整。
        var locked = teamDao.lock(List.of(input.getId()), resolver.resolve(DataScopeTypeEnum.PERSONNEL_TEAM));
        require(locked.size() == 1);
        // 锁内校验旧版本并保留缺权字段。
        var old = locked.getFirst();
        check(old.getVersion().equals(input.getVersion()), "资料已变更，请刷新重试");
        var merged = fields.merge(BeanUtil.copy(old, TeamUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, TeamEntity.class);
        normalize(row, old);
        // 始终使用主键与范围双重限定，允许显式置空。
        var update = Wrappers.lambdaUpdate(TeamEntity.class).eq(TeamEntity::getId, old.getId());
        // 仅覆盖已改变的班组编码。
        update.set(!Objects.equals(old.getCode(), row.getCode()), TeamEntity::getCode, row.getCode());
        // 仅覆盖已改变的班组名称。
        update.set(!Objects.equals(old.getName(), row.getName()), TeamEntity::getName, row.getName());
        // 仅覆盖已改变的标准人数。
        update.set(!Objects.equals(old.getPeople(), row.getPeople()), TeamEntity::getPeople, row.getPeople());
        // 仅覆盖已改变的标准日工时。
        update.set(old.getHours().compareTo(row.getHours()) != 0, TeamEntity::getHours, row.getHours());
        // 仅覆盖已改变的擅长部位。
        update.set(!Objects.equals(old.getSpecialty(), row.getSpecialty()), TeamEntity::getSpecialty, row.getSpecialty());
        // 仅覆盖已改变的生产班组。
        update.set(!Objects.equals(old.getProduction(), row.getProduction()), TeamEntity::getProduction, row.getProduction());
        // 仅覆盖已改变的委外班组。
        update.set(!Objects.equals(old.getOutsourced(), row.getOutsourced()), TeamEntity::getOutsourced, row.getOutsourced());
        // 仅覆盖已改变的参与排程。
        update.set(!Objects.equals(old.getScheduled(), row.getScheduled()), TeamEntity::getScheduled, row.getScheduled());
        // 仅覆盖已改变的停用。
        update.set(!Objects.equals(old.getDisabled(), row.getDisabled()), TeamEntity::getDisabled, row.getDisabled());
        // 仅覆盖已改变的备注。
        update.set(!Objects.equals(old.getRemark(), row.getRemark()), TeamEntity::getRemark, row.getRemark());
        // 仅扩展变化同样推进版本。
        RequestUtil.verifyCurrentSession();
        boolean extra = design.save("personnelTeam", old.getId(), input.getExtensions(), false);
        if (!extra && StringUtils.isBlank(update.getSqlSet())) return;
        // 由乐观锁插件推进版本。
        var patch = new TeamEntity();
        patch.setVersion(old.getVersion());
        try {
            // 写操作再次应用范围。
            check(teamDao.update(patch, scopes.update(update, DataScopeTypeEnum.PERSONNEL_TEAM, TeamEntity::getDepartmentId)) == 1,
                    "资料已变更，请刷新重试");
        } catch (DuplicateKeyException conflict) {
            throw duplicate();
        }
        // 保留版本变化，不记录个人资料。
        audit(DataChangeLogBusinessTypeEnum.PERSONNEL_TEAM_VALUE, old.getId(), old.getVersion(), "生产班组");
    }

    /** 校验查询范围 -> 叠加动态条件和记录范围 -> 批量生成班组日人力视图。 */
    public PageResult<CapacityVO> queryCapacityPage(CapacityQueryDTO query) {
        // 不允许负页数关闭分页或自定义未授权排序。
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "请检查分页参数");
        query.setSortItemList(null);
        // 同一条件进入计数和翻页。
        var filter = design.restrict(query.toWrapper(), "personnelCapacity", query.getExtensionFilter());
        // 在分页前排除无权班组，避免通过聚合数量探测来源部门。
        require(fields.canView("personnelCapacity", "teamId") && canReference("personnel:team:query", "personnelTeam"));
        var source = Wrappers.lambdaQuery(TeamEntity.class).select(TeamEntity::getId);
        if (query.getTeamId() != null) source.eq(TeamEntity::getId, query.getTeamId());
        var teams = teamDao.selectList(scopes.query(source,
                DataScopeTypeEnum.PERSONNEL_TEAM, TeamEntity::getDepartmentId));
        if (teams.isEmpty()) filter.isNull(CapacityEntity::getId);
        else filter.in(CapacityEntity::getTeamId, teams.stream().map(TeamEntity::getId).toList());
        var page = capacityDao.selectPage(PageUtil.convert2PageQuery(query),
                scopes.query(filter, DataScopeTypeEnum.PERSONNEL_CAPACITY, CapacityEntity::getDepartmentId));
        // 脱敏回显与详情复用。
        return PageUtil.convert2PageResult(page, capacityViews(page.getRecords(), false));
    }

    /** 主键叠加部门与本人范围 -> 命中时投影，否则统一拒绝。 */
    public CapacityVO queryCapacity(Long id) {
        // 详情不能通过主键绕过列表范围。
        var filter = Wrappers.lambdaQuery(CapacityEntity.class).eq(CapacityEntity::getId, id);
        var row = capacityDao.selectOne(scopes.query(filter, DataScopeTypeEnum.PERSONNEL_CAPACITY, CapacityEntity::getDepartmentId));
        require(row != null);
        var result = capacityViews(List.of(row), true).getFirst();
        // 班组是日人力的必需来源，范围撤回后不得继续通过主键访问。
        require(result.getTeamName() != null);
        // 只有原档范围内的详情才附带变更记录。
        result.setHistory(history("personnelCapacity", DataChangeLogBusinessTypeEnum.PERSONNEL_CAPACITY_VALUE, id));
        return result;
    }

    /** 复制可输出列 -> 复核关联 -> 按主键加载扩展和审计姓名。 */
    private List<CapacityVO> capacityViews(List<CapacityEntity> records, boolean detail) {
        // 实体不直接对外序列化。
        var rows = BeanUtil.copyList(records, CapacityVO.class);
        // 一次批量裁剪来源班组，禁止回显越权键。
        var labels = teamNames("personnelCapacity", rows.stream().map(CapacityVO::getTeamId).filter(Objects::nonNull).distinct().toList());
        rows.forEach(row -> {
            if (row.getTeamId() != null) {
                row.setTeamName(labels.get(row.getTeamId()));
                if (row.getTeamName() == null) row.setTeamId(null);
            }
        });
        // 计算汇总依赖的所有输入须可见。
        if (!List.of("people", "hours", "extraPeople", "extraHours").stream().allMatch(key -> fields.canView("personnelCapacity", key))) {
            rows.forEach(row -> row.setPersonHours(null));
        }
        // 按页读取扩展，不逐条解析操作人员。
        design.fill("personnelCapacity", rows);
        users.fillAuditNames(rows, "personnelCapacity", detail);
        return rows;
    }

    /** 仅工时字段的实际提交改变继承关系，历史记录不得靠数值相同推断。 */
    static boolean inheritedHours(CapacityEntity old, boolean submitted, BigDecimal hours) {
        // 新增时留空或用户主动清空时继承；未提交保持旧来源。
        return old == null || submitted ? hours == null : Boolean.TRUE.equals(old.getInheritHours());
    }

    /** 规范输入 -> 应用锁定的班组标准 -> 复核公司规则。 */
    private void normalize(CapacityEntity row, CapacityEntity old, TeamEntity source) {
        // 固定班组、日期作为日人力业务键，避免移动历史产能。
        check(old == null || old.getTeamId().equals(row.getTeamId()) && old.getWorkDate().equals(row.getWorkDate()), "已有日人力不可换组或改期");
        // 读取标准值时复核来源字段和本表查看权。
        if (row.getPeople() == null) {
            require(fields.canView("personnelTeam", "people") && fields.canView("personnelCapacity", "people"));
            row.setPeople(source.getPeople());
        }
        if (row.getHours() == null) {
            require(fields.canView("personnelTeam", "hours") && fields.canView("personnelCapacity", "hours"));
            row.setHours(source.getHours());
        }
        // 调整项为空代表未增员或未加时。
        if (row.getExtraPeople() == null) row.setExtraPeople(0);
        if (row.getExtraHours() == null) row.setExtraHours(BigDecimal.ZERO);
        // 所有人按同一工时计算，禁止超过自然日。
        row.setPersonHours(personHours(row));
        // 仅对变化值执行公司必填规则。
        design.validateRequired("personnelCapacity", row, old);
    }

    /** 省略截止日期按单日处理 -> 核对正序及跨度 -> 按自然日展开并筛选星期，无命中时拒绝。 */
    static List<LocalDate> capacityDates(LocalDate start, LocalDate end, List<Integer> weekdays) {
        // 限定在数据库 DATE 可存储的公历范围内，避免构造超界日期。
        var last = end == null ? start : end;
        // 先比较再展开，避免异常输入消耗过多内存。
        check(start.getYear() >= 1000 && last.getYear() <= 9999 && !last.isBefore(start)
                && ChronoUnit.DAYS.between(start, last) < MAX_CAPACITY_DAYS, "工作日期应先于或等于截止日期，最多连续登记31天");
        // datesUntil 不含终点。按日期过滤星期，重复选择的星期不会重复建档。
        var dates = start.datesUntil(last.plusDays(1))
                .filter(day -> weekdays == null || weekdays.contains(day.getDayOfWeek().getValue())).toList();
        // 未命中时不能返回空主键或伪成功。
        check(!dates.isEmpty(), "所选日期内没有符合条件的星期");
        return dates;
    }

    /** 检查日期与建档范围 -> 锁定班组 -> 逐日保存档案和扩展并安排提交后审计，任一天失败整批回滚。 */
    @Transactional(rollbackFor = Exception.class)
    public String createCapacity(CapacityAddDTO input) {
        // 校验起止日和班组的字段权后才访问班组标准。
        checkCreation("personnelCapacity", input);
        require(fields.canView("personnelCapacity", "teamId"));
        // 锁前限定跨度，按日期顺序写入。
        var dates = capacityDates(input.getWorkDate(), input.getEndDate(), input.getWeekdays());
        // 同一批次共用建档部门和锁定后的标准，禁止提交中途切换班组。
        var departmentId = department(DataScopeTypeEnum.PERSONNEL_CAPACITY);
        var source = activeTeam(input.getTeamId());
        // 保持原有单日接口的返回契约，连续日期返回首日主键。
        String firstId = null;
        for (var day : dates) {
            // 各日单独分配主键、版本和扩展值，不能复用已插入实体。
            var row = BeanUtil.copy(input, CapacityEntity.class);
            row.setDepartmentId(departmentId);
            row.setWorkDate(day);
            row.setVersion(1);
            // 在填充默认值前保存真实来源，明确填写相同数值也属于手工。
            row.setInheritHours(inheritedHours(null, false, row.getHours()));
            // 逐日复核公司规则和单日工时上限，实际写入前校验当前会话。
            normalize(row, null, source);
            RequestUtil.verifyCurrentSession();
            try {
                // 班组、日期组合唯一，已存在的记录不覆盖。
                check(capacityDao.insert(row) == 1, "未能保存班组日人力");
            } catch (DuplicateKeyException conflict) {
                // 不透露既有记录的人员或归属。
                throw duplicate();
            }
            // 即使未填写扩展也需验证必填，失败时回滚同批日期。
            design.save("personnelCapacity", row.getId(), input.getExtensions(), true);
            // 每一条新档在事务提交后独立记录版本事件。
            audit(DataChangeLogBusinessTypeEnum.PERSONNEL_CAPACITY_VALUE, row.getId(), null, "班组日人力");
            // 首日 ID 使用字符串对外返回。
            if (firstId == null) firstId = row.getId().toString();
        }
        // 日志只保留批次规模，不输出人力明细。
        log.info("班组日人力 - 新增档案, days: {}", dates.size());
        return firstId;
    }

    /** 在范围内加锁 -> 合并授权属性 -> 主档与扩展同事务按版本更新。 */
    @Transactional(rollbackFor = Exception.class)
    public void updateCapacity(CapacityUpdateDTO input) {
        // 锁定最新资料，避免用历史值覆盖其他人的调整。
        var locked = capacityDao.lock(List.of(input.getId()), resolver.resolve(DataScopeTypeEnum.PERSONNEL_CAPACITY));
        require(locked.size() == 1);
        // 锁内校验旧版本并保留缺权字段。
        var old = locked.getFirst();
        check(old.getVersion().equals(input.getVersion()), "资料已变更，请刷新重试");
        var merged = fields.merge(BeanUtil.copy(old, CapacityUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, CapacityEntity.class);
        // 忽略无权字段时同样保持原工时来源，避免只改备注就解除继承。
        boolean submitted = fields.submitted(input, "hours") && fields.canEdit("personnelCapacity", "hours");
        row.setInheritHours(inheritedHours(old, submitted, row.getHours()));
        // 始终按锁定记录复核班组，换组请求由规范化校验拒绝。
        require(fields.canView("personnelCapacity", "teamId"));
        normalize(row, old, activeTeam(old.getTeamId()));
        saveCapacity(old, row, input.getExtensions());
    }

    /** 锁内已校验的日人力 -> 只写差异 -> 统一按版本审计。 */
    private void saveCapacity(CapacityEntity old, CapacityEntity row, Map<String, List<String>> extensions) {
        // 始终使用主键与范围双重限定，允许显式置空。
        var update = Wrappers.lambdaUpdate(CapacityEntity.class).eq(CapacityEntity::getId, old.getId());
        // 仅覆盖已改变的班组。
        update.set(!Objects.equals(old.getTeamId(), row.getTeamId()), CapacityEntity::getTeamId, row.getTeamId());
        // 仅覆盖已改变的工作日期。
        update.set(!Objects.equals(old.getWorkDate(), row.getWorkDate()), CapacityEntity::getWorkDate, row.getWorkDate());
        // 仅覆盖已改变的基础人数。
        update.set(!Objects.equals(old.getPeople(), row.getPeople()), CapacityEntity::getPeople, row.getPeople());
        // 仅覆盖已改变的每人工时。
        update.set(old.getHours().compareTo(row.getHours()) != 0, CapacityEntity::getHours, row.getHours());
        // 即使时数相同，主动固定或重新继承都必须推进版本。
        update.set(!Objects.equals(old.getInheritHours(), row.getInheritHours()), CapacityEntity::getInheritHours, row.getInheritHours());
        // 仅覆盖已改变的增员人数。
        update.set(!Objects.equals(old.getExtraPeople(), row.getExtraPeople()), CapacityEntity::getExtraPeople, row.getExtraPeople());
        // 仅覆盖已改变的每人加时。
        update.set(old.getExtraHours().compareTo(row.getExtraHours()) != 0, CapacityEntity::getExtraHours, row.getExtraHours());
        // 仅覆盖已改变的目标产量。
        update.set(!Objects.equals(old.getTargetQty(), row.getTargetQty()), CapacityEntity::getTargetQty, row.getTargetQty());
        // 仅覆盖已改变的合计人时。
        update.set(old.getPersonHours().compareTo(row.getPersonHours()) != 0, CapacityEntity::getPersonHours, row.getPersonHours());
        // 仅覆盖已改变的备注。
        update.set(!Objects.equals(old.getRemark(), row.getRemark()), CapacityEntity::getRemark, row.getRemark());
        // 仅扩展变化同样推进版本。
        RequestUtil.verifyCurrentSession();
        boolean extra = design.save("personnelCapacity", old.getId(), extensions, false);
        if (!extra && StringUtils.isBlank(update.getSqlSet())) return;
        // 由乐观锁插件推进版本。
        var patch = new CapacityEntity();
        patch.setVersion(old.getVersion());
        try {
            // 写操作再次应用范围。
            check(capacityDao.update(patch, scopes.update(update, DataScopeTypeEnum.PERSONNEL_CAPACITY, CapacityEntity::getDepartmentId)) == 1,
                    "资料已变更，请刷新重试");
        } catch (DuplicateKeyException conflict) {
            throw duplicate();
        }
        // 保留版本变化，不记录个人资料。
        audit(DataChangeLogBusinessTypeEnum.PERSONNEL_CAPACITY_VALUE, old.getId(), old.getVersion(), "班组日人力");
    }

    /** 同时核验班组及日人力来源；按工时刷新排程只需要来源读权。 */
    private void authorizePlan(boolean schedule) {
        // 开放应用不得借用批量操作访问未授权的上游档案。
        RequestUtil.requireOpenRoute("GET /openapi/business/personnel/teams/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/business/personnel/capacities/page");
        require(canReference("personnel:team:query", "personnelTeam") && granted("personnel:capacity:query"));
        require(fields.canView("personnelTeam", "disabled"));
        for (var key : CAPACITY_PLAN_FIELDS) {
            require(fields.canView("personnelCapacity", key));
        }
        if (schedule) {
            // 只读取已保存的当日工时，不要求查看班组标准。
            require(granted("supply:schedule:refreshTeam") && fields.canView("personnelTeam", "scheduled"));
        } else {
            // 专用批量操作与原单日修改权同时满足。
            require(granted("personnel:capacity:applyStandards") && granted("personnel:capacity:update")
                    && fields.canView("personnelTeam", "hours"));
            fields.requireEdit("personnelCapacity", "hours");
        }
    }

    /** 在来源范围内读取指定班组及已建档日期，查询绝不补写空缺或刷新工时。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<CapacityPlanVO> previewPlan(CapacityPlanDTO input, boolean schedule) {
        // 统一限制单次跨度，再检查来源班组范围和状态。
        authorizePlan(schedule);
        capacityDates(input.startDate(), input.endDate(), null);
        var filter = Wrappers.lambdaQuery(TeamEntity.class).eq(TeamEntity::getId, input.teamId());
        var team = teamDao.selectOne(scopes.query(filter, DataScopeTypeEnum.PERSONNEL_TEAM, TeamEntity::getDepartmentId));
        require(team != null && Boolean.FALSE.equals(team.getDisabled()));
        check(!schedule || Boolean.TRUE.equals(team.getScheduled()), "该班组未参与排程");
        // 每个自然日只有一条记录，缺少档案的日期不虚构出勤。
        var days = Wrappers.lambdaQuery(CapacityEntity.class).eq(CapacityEntity::getTeamId, team.getId())
                .between(CapacityEntity::getWorkDate, input.startDate(), input.endDate())
                .orderByAsc(CapacityEntity::getWorkDate);
        var records = capacityDao.selectList(scopes.query(days, DataScopeTypeEnum.PERSONNEL_CAPACITY, CapacityEntity::getDepartmentId));
        return records.stream().map(row -> planDay(row, team, schedule)).toList();
    }

    /** 日人力只投影工时和并发控制字段，排产无需班组标准。 */
    private static CapacityPlanVO planDay(CapacityEntity row, TeamEntity team, boolean schedule) {
        // 产能一律使用当日保存值，避免套用其他日期的标准。
        return new CapacityPlanVO(row.getId(), row.getVersion(), team.getVersion(), row.getWorkDate(),
                row.getPeople(), row.getHours(), row.getInheritHours(), row.getExtraPeople(), row.getExtraHours(),
                row.getPersonHours(), schedule ? null : team.getHours());
    }

    /** 同一事务已锁定的班组和日人力，不对外返回实体。 */
    private record LockedPlan(TeamEntity team, List<CapacityEntity> rows) {}

    /** 排除重复和跨组输入 -> 按日人力、班组的顺序加锁 -> 逐条复核版本和日期。 */
    private LockedPlan lockPlan(CapacityPlanDTO.Apply input, boolean schedule) {
        // 上游权限必须在锁前再次验证，不能信任旧预览。
        authorizePlan(schedule);
        check(!input.days().isEmpty() && input.days().size() <= MAX_CAPACITY_DAYS, "每次请选择1至31天");
        var ids = input.days().stream().map(CapacityPlanDTO.Source::id).distinct().sorted().toList();
        check(ids.size() == input.days().size(), "同一天不能重复选择");
        var rows = capacityDao.lock(ids, resolver.resolve(DataScopeTypeEnum.PERSONNEL_CAPACITY));
        require(rows.size() == ids.size() && rows.stream().allMatch(r -> input.teamId().equals(r.getTeamId())));
        var team = activeTeam(input.teamId());
        check(team.getVersion().equals(input.teamVersion()), "班组资料已变化，请重新预览");
        check(!schedule || Boolean.TRUE.equals(team.getScheduled()), "该班组未参与排程");
        // 版本和跨度均按锁定的记录核对，不能拼接多次预览绕过限制。
        var versions = input.days().stream().collect(Collectors.toMap(CapacityPlanDTO.Source::id, CapacityPlanDTO.Source::version));
        check(rows.stream().allMatch(r -> r.getVersion().equals(versions.get(r.getId()))), "日人力已变化，请重新预览");
        var dates = rows.stream().map(CapacityEntity::getWorkDate).sorted().toList();
        capacityDates(dates.getFirst(), dates.getLast(), null);
        return new LockedPlan(team, rows);
    }

    /** 只允许继承行使用当前标准，保留当日增员、加班与其他字段。 */
    static CapacityEntity inherit(CapacityEntity old, TeamEntity team) {
        // 客户端无法通过提交日人力主键覆盖手工工时。
        check(Boolean.TRUE.equals(old.getInheritHours()), "所选日期含手工工时，请重新预览");
        var row = BeanUtil.copy(old, CapacityEntity.class);
        row.setHours(team.getHours());
        row.setPersonHours(personHours(row));
        return row;
    }

    /** 对勾选的继承行重算总人时，任一日期冲突均回滚。 */
    @Transactional(rollbackFor = Exception.class)
    public int applyStandards(CapacityPlanDTO.Apply input) {
        // 外部系统需要同时持有普通修改权。
        RequestUtil.requireOpenRoute("PUT /openapi/business/personnel/capacities");
        var locked = lockPlan(input, false);
        int count = 0;
        for (var old : locked.rows()) {
            // 沿用公司必填、动态字段和原主档保存流程，未变化的工时不推进版本。
            var row = inherit(old, locked.team());
            if (row.getHours().compareTo(old.getHours()) == 0) continue;
            normalize(row, old, locked.team());
            saveCapacity(old, row, null);
            count++;
        }
        log.info("班组日人力 - 应用标准工时, days: {}", count);
        return count;
    }

    /** 排程事务使用锁内的授权投影，不能只凭前端传值写入工时。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public List<CapacityPlanVO> lockScheduleDays(CapacityPlanDTO.Apply input) {
        // 同一事务内保持日人力和班组锁直至排程写入结束。
        var plan = lockPlan(input, true);
        return plan.rows().stream().map(row -> planDay(row, plan.team(), true)).toList();
    }
}
