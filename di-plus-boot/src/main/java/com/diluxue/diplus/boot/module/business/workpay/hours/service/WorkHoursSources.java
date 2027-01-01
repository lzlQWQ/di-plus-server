package com.diluxue.diplus.boot.module.business.workpay.hours.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import com.diluxue.diplus.boot.module.business.dispatch.domain.vo.DispatchVO;
import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsStepDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsStep;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.workpay.hours.dao.WorkHoursDao;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.entity.WorkHoursEntity;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import static com.diluxue.diplus.boot.module.business.workpay.hours.service.WorkHoursRules.check;

/**
 * 计时工单上游授权和占用。引用真实业务员工与工序，不用账号、员工姓名或票号猜测身份。
 * @author Codex
 * @since 2027/01/01
 */
@Component
@RequiredArgsConstructor
@Slf4j
class WorkHoursSources {

    /** 来源权限失效和查无资料使用同一提示。 */
    private static final String CHANGED = "计时来源已变化，请重新选择员工及有效生产资料";
    private final WorkHoursDao dao;
    private final FieldAccess fields;
    private final CuttingService cutting;
    private final DispatchService dispatch;
    private final PersonnelService employees;
    private final MpsService mps;
    private final MpsStepDao steps;
    private final ProcessOperationDao operations;

    /** 以当前身份校验权限，开放调用和代办不能借内部服务扩大权限。 */
    static boolean granted(String key) {
        var actor = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return actor != null && (Boolean.TRUE.equals(actor.getAdministratorFlag()) || permissions != null
                && permissions.getPermissionList() != null && permissions.getPermissionList().contains(key));
    }

    /** 只记录操作人，不记录人员、工资或受限来源。 */
    static void require(boolean allowed) {
        if (!allowed) {
            log.error("计时工单权限不足，操作人 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对计时工单、员工与来源的字段和记录范围");
        }
    }

    /** 检查单据及上游当前查看权。 */
    boolean sees(String resource, String... keys) {
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 裁剪、工序和制单均须可见，派工来源再交由派工服务复核。 */
    private boolean planAccess() {
        return granted("cutting:plan:query") && granted("mps:order:query") && granted(ProcessEnums.PERM_OPERATION_QUERY)
                && sees("cuttingPlan", "number", "status", "quantity", "actualQty", "mpsLineId")
                && sees("processOperation", "name") && mps.authorized("steps") && mps.authorized("operationId")
                && List.of("number", "status", "productionId", "productionLineId", "quantity").stream().allMatch(mps::authorized)
                && sees("workHours", "planId", "operationId", "taskName");
    }

    /** 在执行任何可见性查询前核应用的来源路由，收窄后还须重新核验字段。 */
    private void planRoutes() {
        RequestUtil.requireOpenRoute("GET /openapi/cutting/plan/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/mps/order/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/process/operation/options");
        require(planAccess());
    }

    /** 关联计划和派工分别收窄，授权不足的员工、工序和派工均不参与列表计数或文件输出。 */
    LambdaQueryWrapper<WorkHoursEntity> limit(LambdaQueryWrapper<WorkHoursEntity> q) {
        RequestUtil.requireOpenRoute("GET /openapi/business/personnel/employees/options");
        var people = employees.visibleEmployeeIds();
        if (people.isEmpty() || !sees("workHours", "employeeId")) return q.eq(WorkHoursEntity::getId, 0L);
        q.in(WorkHoursEntity::getEmployeeId, people);
        if (!planAccess()) return q.isNull(WorkHoursEntity::getPlanId);
        planRoutes();
        var plans = cutting.visibleIds(null);
        if (plans.isEmpty()) return q.isNull(WorkHoursEntity::getPlanId);
        q.and(group -> group.isNull(WorkHoursEntity::getPlanId).or().in(WorkHoursEntity::getPlanId, plans));
        // 无派工权限仍可查看独立事项或本人范围内直接关联的裁剪工序。
        if (!granted("dispatch:job:query") || !sees("workHours", "dispatchId")
                || !sees("cuttingPlan", "ticketNo", "ticketQty")
                || !sees("dispatchJob", "number", "quantity", "employeeId", "processId", "ticketId", "status")) {
            return q.isNull(WorkHoursEntity::getDispatchId);
        }
        var jobs = dispatch.visibleQualityIds();
        require(planAccess() && sees("workHours", "employeeId", "dispatchId"));
        return jobs.isEmpty() ? q.isNull(WorkHoursEntity::getDispatchId)
                : q.and(group -> group.isNull(WorkHoursEntity::getDispatchId).or().in(WorkHoursEntity::getDispatchId, jobs));
    }

    /** 先锁同一员工再验证历史日期和月结边界。反向动作不能因员工离职失去释放路径。 */
    void lockEmployee(WorkHoursEntity row, boolean reverse) {
        RequestUtil.requireOpenRoute("GET /openapi/business/personnel/employees/options");
        require(sees("workHours", "employeeId", "workDate"));
        var ids = List.of(row.getEmployeeId());
        var locked = reverse ? employees.lockHistoricalEmployeeNames(ids) : employees.lockEmployeeNamesOn(ids, row.getWorkDate());
        check(locked.containsKey(row.getEmployeeId()), CHANGED);
        String month = YearMonth.from(row.getWorkDate()).toString();
        check(!dao.posted(row.getEmployeeId(), month), "该员工当月已月结，请先冲销工资月结");
        if (!reverse) check(!dao.manual(row.getEmployeeId(), month), "当月工资已有手填工时，请先核对工资来源");
    }

    /** 在员工锁保护下读取当天跨部门的有效时长。只给本域返回冲突与否。 */
    void attendance(WorkHoursEntity row) {
        var others = dao.selectList(Wrappers.lambdaQuery(WorkHoursEntity.class)
                .select(WorkHoursEntity::getStartTime, WorkHoursEntity::getEndTime, WorkHoursEntity::getHours,
                        WorkHoursEntity::getPlanId, WorkHoursEntity::getOperationId, WorkHoursEntity::getDispatchId,
                        WorkHoursEntity::getTaskName)
                .eq(WorkHoursEntity::getEmployeeId, row.getEmployeeId()).eq(WorkHoursEntity::getWorkDate, row.getWorkDate())
                .ne(WorkHoursEntity::getStatus, "VOID").ne(row.getId() != null, WorkHoursEntity::getId, row.getId()));
        WorkHoursRules.attendance(row, others);
    }

    /** 复核制单步骤与工序档案，遇到同一工序的多个名称时拒绝猜测。 */
    private String operation(Long orderId, Long operationId) {
        var all = steps.selectList(Wrappers.lambdaQuery(MpsStep.class)
                .select(MpsStep::getOperationName)
                .eq(MpsStep::getOrderId, orderId).eq(MpsStep::getOperationId, operationId)
                .orderByAsc(MpsStep::getId).last("FOR UPDATE"));
        check(!all.isEmpty() && all.stream().allMatch(row -> StringUtils.isNotBlank(row.operationName)
                && row.operationName.equals(all.getFirst().operationName)), CHANGED);
        var active = operations.selectOne(Wrappers.lambdaQuery(ProcessOperationEntity.class)
                .select(ProcessOperationEntity::getId).eq(ProcessOperationEntity::getId, operationId)
                .eq(ProcessOperationEntity::getStatus, ProcessEnums.EnableStatus.ENABLED.getValue())
                .eq(ProcessOperationEntity::getCheckState, ProcessEnums.CheckState.CHECKED.getValue()).last("FOR UPDATE"));
        check(active != null, CHANGED);
        return all.getFirst().operationName;
    }

    /** 锁定派工、裁剪计划和工序资料，首次建档才写入真实来源快照。 */
    void production(WorkHoursEntity row, boolean create) {
        if (row.getPlanId() == null && row.getDispatchId() == null) {
            // 独立事项不允许用手填件数模拟生产来源。
            check(row.getOperationId() == null && row.getQuantity() == null && StringUtils.isNotBlank(row.getTaskName()),
                    "独立计时请填写事项，不填写工序主键和完成件数");
            row.setTaskName(row.getTaskName().strip());
            return;
        }
        planRoutes();
        require(sees("workHours", "quantity"));
        DispatchVO job = null;
        if (row.getDispatchId() != null) {
            // 原派工锁内比对实际员工，接收人不能冒充生产员工。
            require(sees("workHours", "dispatchId"));
            job = dispatch.paySource(row.getDispatchId(), true);
            check(row.getEmployeeId().equals(job.getEmployeeId()) && job.getProcessId() != null
                    && (create || Objects.equals(row.getDispatchNumber(), job.getNumber())
                    && Objects.equals(row.getOperationId(), job.getProcessId())), CHANGED);
            if (create) {
                check(row.getPlanId() == null && row.getOperationId() == null, "请选择一种来源，派工自动带入工序和计划");
                row.setDispatchNumber(job.getNumber());
                row.setOperationId(job.getProcessId());
            }
        }
        var plan = cutting.lockTimingPlan(row.getPlanId(), job == null ? null : job.getTicketId());
        require(planAccess() && sees("workHours", "quantity", "employeeId"));
        check(row.getOperationId() != null, "请在原计划制单内选择生产工序");
        String name = operation(plan.getMpsId(), row.getOperationId());
        if (create) {
            // 工序名称取自制单，业务端不准替换。
            check(row.getTaskName() == null, "关联计时时请勿手填工序名称");
            row.setPlanId(plan.getId());
            row.setPlanNumber(plan.getNumber());
            row.setTaskName(name);
        } else {
            check(Objects.equals(row.getPlanNumber(), plan.getNumber()) && name.equals(row.getTaskName()), CHANGED);
        }
        check(!dao.piecePaid(row.getEmployeeId(), row.getPlanId(), row.getOperationId()), "同一计划工序已有计件工资，请核对生产来源");
        // 计划已持有排他锁。不同员工并行时，后到事务按最新已提交数据再次核对工序件数。
        var others = dao.selectList(Wrappers.lambdaQuery(WorkHoursEntity.class)
                .select(WorkHoursEntity::getDispatchId, WorkHoursEntity::getQuantity)
                .eq(WorkHoursEntity::getPlanId, row.getPlanId()).eq(WorkHoursEntity::getOperationId, row.getOperationId())
                .ne(WorkHoursEntity::getStatus, "VOID").ne(row.getId() != null, WorkHoursEntity::getId, row.getId()));
        WorkHoursRules.capacity(row, others, plan.getQuantity(), plan.getActualQty(), job == null ? null : job.getQuantity());
    }
}
