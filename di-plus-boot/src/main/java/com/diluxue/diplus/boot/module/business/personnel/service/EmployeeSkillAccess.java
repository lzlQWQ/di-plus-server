package com.diluxue.diplus.boot.module.business.personnel.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeDao;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeOperationDao;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeOperationEntity;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/**
 * 将技能评定锁定在当前公司的业务员工和工序来源内。
 * 先验菜单和字段，再按员工部门或本人范围定位，最后按主键核对工序。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmployeeSkillAccess {

    /** 复用业务员工的公司页面和字段资源。 */
    static final String RESOURCE = "personnelEmployee";
    /** 现有员工的可编辑明细分组。 */
    static final String GROUP = "operationSkills";
    /** 主档和明细共用的并发错误，不返回越权对象的状态。 */
    static final String CONFLICT = "员工或工序技能已变更，请刷新后重试";
    /** 来源工序字段资源。 */
    private static final String OPERATION = "processOperation";
    /** 只读和修改动作各自独立授权。 */
    private static final String PREFIX = "personnel:employee:";

    private final FieldAccess fields;
    private final EmployeeDao employees;
    private final EmployeeOperationDao skills;
    private final ProcessOperationDao operations;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;

    /** 非权限类业务冲突，不记录姓名、评定、工序或动态值。 */
    static void check(boolean ok, String reason) {
        if (!ok) {
            log.error("员工工序技能 - 业务校验失败，原因 {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 对不可用来源与无权记录使用相同提示。 */
    static void permit(boolean ok) {
        if (!ok) {
            log.error("员工工序技能 - 无法核准员工、工序或操作授权");
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对业务员工、工序档案和技能权限");
        }
    }

    /** 同一请求身份同时具备当前动作与来源授权。 */
    private static boolean granted(String key) {
        // 当前登录人或开放应用的执行身份。
        var user = RequestUtil.getRequestUser();
        // 只读取本次请求的权限快照。
        var grants = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || grants != null
                && grants.getPermissionList() != null && grants.getPermissionList().contains(key));
    }

    /**
     * 明细页面、明细搜索和扩展列共用同一可见性条件。
     * 单独开放员工查询时，禁止通过动态列、引用筛选推断技能评定。
     */
    public static boolean visible(FieldAccess access) {
        if (!granted(PREFIX + "query") || !granted(PREFIX + "skillQuery")
                || !granted(ProcessEnums.PERM_OPERATION_QUERY) || !access.canView(OPERATION, "name")
                || !access.canView(RESOURCE, "name") || !access.canView(RESOURCE, GROUP)
                || !access.canView(RESOURCE, "skillOperationId") || !access.canView(RESOURCE, "operationLevel")) {
            return false;
        }
        try {
            // 网页会话不适用应用路由白名单，开放接口需要单独授予每个来源。
            RequestUtil.requireOpenRoute("GET /openapi/business/personnel/employees/{id}");
            RequestUtil.requireOpenRoute("GET /openapi/business/personnel/employees/{id}/operation-skills");
            RequestUtil.requireOpenRoute("GET /openapi/process/operation/options");
            return true;
        } catch (BusinessException denied) {
            // 仍可查询其余获授权的员工资料，当前明细及其筛选全部不可用。
            return false;
        }
    }

    /** 查询、导出、预览和写入分别校验，任何一项授权都不自动包含其他动作。 */
    void require(String action) {
        permit(visible(fields) && granted(PREFIX + action));
    }

    /** 新增或移除改变工序关系，修改等级不能换绑工序。 */
    void write(String action) {
        require(action);
        permit(granted(PREFIX + "update"));
        fields.requireEdit(RESOURCE, GROUP);
        if (!"skillUpdate".equals(action)) {
            fields.requireEdit(RESOURCE, "operationLevel");
            fields.requireEdit(RESOURCE, "skillOperationId");
        }
        if (!"skillDelete".equals(action)) {
            permit(fields.canView(OPERATION, "status") && fields.canView(OPERATION, "checkState"));
        }
    }

    /** 修改原评定另验等级写权，单独更新动态列不会改变等级。 */
    void grade() {
        fields.requireEdit(RESOURCE, "operationLevel");
    }

    /** 公司设计返回的行写权必须和保存入口一致。 */
    public static boolean rowWritable(FieldAccess access, boolean create) {
        return visible(access) && granted(PREFIX + "update") && granted(PREFIX + (create ? "skillAdd" : "skillUpdate"))
                && access.canEdit(RESOURCE, GROUP) && access.canView(OPERATION, "status") && access.canView(OPERATION, "checkState")
                && (!create || access.canEdit(RESOURCE, "skillOperationId") && access.canEdit(RESOURCE, "operationLevel"));
    }

    /** 所有调用先按原员工的建档部门或本人范围读取，写操作锁住主档。 */
    EmployeeEntity employee(Long id, boolean lock, boolean active) {
        require("skillQuery");
        // 查询只取身份、有效期和版本。锁沿用原业务员工的有范围查询。
        EmployeeEntity owner;
        if (lock) {
            // 人员主档与技能行始终先锁同一员工。
            var rows = employees.lock(List.of(id), resolver.resolve(DataScopeTypeEnum.PERSONNEL_EMPLOYEE));
            permit(rows.size() == 1);
            owner = rows.getFirst();
        } else {
            // 数据库按公司隔离，部门和本人限制在查询条件中执行。
            var query = Wrappers.lambdaQuery(EmployeeEntity.class)
                    .select(EmployeeEntity::getId, EmployeeEntity::getName, EmployeeEntity::getVersion,
                            EmployeeEntity::getHireDate, EmployeeEntity::getLeaveDate)
                    .eq(EmployeeEntity::getId, id);
            owner = employees.selectOne(scopes.query(query, DataScopeTypeEnum.PERSONNEL_EMPLOYEE, EmployeeEntity::getDepartmentId));
            permit(owner != null);
        }
        if (active) {
            // 沿用员工下拉的在职条件，历史评定可读可移除。
            var today = DateUtil.today();
            check(owner.getHireDate() != null && !today.isBefore(owner.getHireDate())
                    && (owner.getLeaveDate() == null || today.isBefore(owner.getLeaveDate())), "只能评定在职员工的工序技能");
        }
        return owner;
    }

    /** 仅查当前已核验员工的未删除行，按持久化主键稳定排序。 */
    List<EmployeeOperationEntity> rows(EmployeeEntity owner, boolean lock) {
        // 单员工写操作由主档锁串行化。
        var query = Wrappers.lambdaQuery(EmployeeOperationEntity.class)
                .eq(EmployeeOperationEntity::getEmployeeId, owner.getId()).orderByAsc(EmployeeOperationEntity::getId);
        if (lock) query.last("FOR UPDATE");
        return skills.selectList(query);
    }

    /** 只读保留停用工序名称，新增和修改再次锁定并要求启用且已审核。 */
    Map<Long, ProcessOperationEntity> sources(Collection<Long> ids, boolean lock, boolean active) {
        if (ids.isEmpty()) return Map.of();
        // 固定加锁顺序，避免与工序删除互相等待。工序档案只在本公司内共享。
        var keys = ids.stream().distinct().sorted().toList();
        // 工序无独立部门范围，不借用人员数据范围推定其权限。
        var query = Wrappers.lambdaQuery(ProcessOperationEntity.class)
                .select(ProcessOperationEntity::getId, ProcessOperationEntity::getName, ProcessOperationEntity::getCode,
                        ProcessOperationEntity::getStatus, ProcessOperationEntity::getCheckState)
                .in(ProcessOperationEntity::getId, keys).orderByAsc(ProcessOperationEntity::getId);
        if (lock) query.last("FOR UPDATE");
        // 缺失源一律拒绝，不能用同名工序补位。
        var found = operations.selectList(query);
        permit(found.size() == keys.size());
        if (active) {
            check(found.stream().allMatch(row -> Objects.equals(row.getStatus(), ProcessEnums.EnableStatus.ENABLED.getValue())
                    && Objects.equals(row.getCheckState(), ProcessEnums.CheckState.CHECKED.getValue())), "请选用已审核并启用的工序");
        }
        return found.stream().collect(Collectors.toMap(ProcessOperationEntity::getId, Function.identity()));
    }

    /** 工序编码不可见时连搜索与导出都不使用该值。 */
    String label(ProcessOperationEntity row) {
        return fields.canView(OPERATION, "code") && StringUtils.isNotBlank(row.getCode())
                ? row.getCode() + " · " + row.getName() : row.getName();
    }

    /** 按员工范围返回可选的已审工序，不返回本员工已登记的工序。 */
    List<SelectOptionVO> options(Long employeeId, String keyword) {
        write("skillAdd");
        // 确认父记录可用后才查已登记工序。
        var owner = employee(employeeId, false, true);
        // 当前员工已有工序不能再次新增。
        var used = rows(owner, false).stream().map(EmployeeOperationEntity::getOperationId).toList();
        // 未授权的编码不能作为关键字匹配来源。
        boolean code = fields.canView(OPERATION, "code");
        // 最多返回首批候选，支持按已授权文字继续精确搜索。
        var query = Wrappers.lambdaQuery(ProcessOperationEntity.class)
                .select(ProcessOperationEntity::getId, ProcessOperationEntity::getName, ProcessOperationEntity::getCode)
                .eq(ProcessOperationEntity::getStatus, ProcessEnums.EnableStatus.ENABLED.getValue())
                .eq(ProcessOperationEntity::getCheckState, ProcessEnums.CheckState.CHECKED.getValue())
                .notIn(!used.isEmpty(), ProcessOperationEntity::getId, used)
                .orderByAsc(ProcessOperationEntity::getSortOrder, ProcessOperationEntity::getId).last("LIMIT 100");
        if (StringUtils.isNotBlank(keyword)) {
            query.and(group -> group.like(ProcessOperationEntity::getName, keyword.strip())
                    .or(code).like(code, ProcessOperationEntity::getCode, keyword.strip()));
        }
        return operations.selectList(query).stream().map(row -> new SelectOptionVO(row.getId(), label(row))).toList();
    }
}
