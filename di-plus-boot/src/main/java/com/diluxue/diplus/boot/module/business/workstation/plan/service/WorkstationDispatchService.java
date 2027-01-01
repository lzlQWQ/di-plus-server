package com.diluxue.diplus.boot.module.business.workstation.plan.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.workstation.plan.constant.WorkstationMode;
import com.diluxue.diplus.boot.module.business.workstation.plan.constant.WorkstationStatus;
import com.diluxue.diplus.boot.module.business.workstation.plan.dao.WorkstationDispatchDao;
import com.diluxue.diplus.boot.module.business.workstation.plan.dao.WorkstationLineDao;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.dto.WorkstationPlanUpdateDTO;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationDispatchEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationLineEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationPlanEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo.WorkstationPlanVO;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.workstation.plan.service.WorkstationSources.*;

/**
 * 由工票实际归属选择已审核方案。派工和绑定必须同事务成功，取消后保留精确关联供追溯。
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
public class WorkstationDispatchService {
    private final WorkstationSources sources;
    private final WorkstationPlanReader reader;
    private final WorkstationLineDao lines;
    private final WorkstationDispatchDao links;
    private final DispatchService dispatch;
    private final CuttingService cutting;
    private final MpsLineDao mpsLines;
    private final FieldAccess fields;

    /** 工位派工不替代常规派工入口授权。 */
    private void access() {
        action("dispatch");
        sources.view("number", "status", "mpsId", "mode", "lines", "stepId");
        permit(granted("dispatch:job:query") && granted("dispatch:job:add"));
        for (var key : List.of("ticketId", "employeeId", "processId")) {
            permit(fields.canView("dispatchJob", key) && fields.canEdit("dispatchJobCreate", key));
        }
        permit(fields.canView("cuttingPlan", "mpsLineId"));
        RequestUtil.requireOpenRoute("POST /openapi/dispatch/jobs");
        RequestUtil.requireOpenRoute("GET /openapi/workstation/plan/{id}");
    }

    /** 再次校验扫码工票和配码真实归属，不接受由目标请求体指定制单。 */
    private Long ticket(Long id, boolean lock) {
        var ticket = cutting.ticket(id, lock);
        check(ticket.mpsId() != null && ticket.mpsLineId() != null && mpsLines.exists(Wrappers.lambdaQuery(MpsLine.class)
                .eq(MpsLine::getId, ticket.mpsLineId()).eq(MpsLine::getOrderId, ticket.mpsId())), INVALID);
        return ticket.mpsId();
    }

    /** 只显示当前工票真实制单、指定工序、人员或机台类型的已审核分配。 */
    @Transactional(readOnly = true)
    public List<WorkstationPlanVO.Choice> choices(Long ticketId, Long operationId, Long employeeId, Long stepId) {
        access();
        boolean person = employeeId != null;
        check(person != (stepId != null), "人员选择需提供员工，机台选择需提供已选工序行");
        var orderId = ticket(ticketId, false);
        sources.order(orderId, false, true);
        var operations = sources.operations(orderId, false, true);
        var matching = operations.values().stream().filter(step -> operationId.equals(step.operationId)
                && (person || step.id.equals(stepId))).map(x -> x.id).toList();
        if (matching.isEmpty()) return List.of();
        var mode = person ? WorkstationMode.PERSON : WorkstationMode.MACHINE;
        var plans = reader.approved(orderId, mode);
        if (plans.isEmpty()) return List.of();
        var found = lines.selectList(Wrappers.lambdaQuery(WorkstationLineEntity.class)
                .in(WorkstationLineEntity::getPlanId, plans.stream().map(WorkstationPlanEntity::getId).toList())
                .in(WorkstationLineEntity::getStepId, matching)
                .eq(person, WorkstationLineEntity::getEmployeeId, employeeId)
                .orderByAsc(WorkstationLineEntity::getSeq, WorkstationLineEntity::getId))
                .stream().collect(Collectors.groupingBy(WorkstationLineEntity::getPlanId));
        var result = new ArrayList<WorkstationPlanVO.Choice>();
        // 每个方案只核对本次匹配的已审行，服务层再次锁定当前选择，不把页面候选当作授权。
        for (var plan : plans) {
            var rows = found.get(plan.getId());
            if (rows == null) continue;
            var refs = sources.resources(plan, rows, false, true);
            for (var row : rows) {
                var step = refs.steps().get(row.getStepId());
                String label = person ? refs.employees().get(row.getEmployeeId()).getName()
                        : refs.machines().get(row.getEquipmentId()).getName();
                result.add(new WorkstationPlanVO.Choice(plan.getId(), plan.getVersion(), row.getId(), step.id,
                        plan.getNumber() + " · " + step.seq + " · " + step.operationName + " · " + label));
            }
        }
        return result;
    }

    /** 锁定方案、下属分配行和真实来源，读取后再次检查实际工序。 */
    private WorkstationLineEntity selected(WorkstationPlanUpdateDTO.Action ref, Long lineId, Long orderId,
                                            WorkstationMode mode, Long operationId) {
        var plan = reader.get(ref.id(), true);
        check(orderId.equals(plan.getMpsId()) && mode.equalsValue(plan.getMode())
                && WorkstationStatus.APPROVED.equalsValue(plan.getStatus()) && ref.version().equals(plan.getVersion()), INVALID);
        var row = lines.selectOne(Wrappers.lambdaQuery(WorkstationLineEntity.class)
                .eq(WorkstationLineEntity::getId, lineId).eq(WorkstationLineEntity::getPlanId, plan.getId()).last("FOR UPDATE"));
        check(row != null, INVALID);
        var refs = sources.resources(plan, List.of(row), true, true);
        check(operationId.equals(refs.steps().get(row.getStepId()).operationId), INVALID);
        return row;
    }

    /** 人员、机台、工序及派工来源严格一一对应，使用主键而非同名关系。 */
    static void match(WorkstationLineEntity person, WorkstationLineEntity machine, Long employeeId) {
        check(employeeId != null && employeeId.equals(person.getEmployeeId()) && person.getEquipmentId() == null, INVALID);
        if (machine != null) {
            check(machine.getEquipmentId() != null && machine.getEmployeeId() == null &&
                    person.getStepId() != null && person.getStepId().equals(machine.getStepId()), INVALID);
        }
    }

    /** 先核验派工、工票和来源，再按同一派工键复查实际取用的历史分配行。 */
    @Transactional(readOnly = true)
    public List<WorkstationPlanVO.Trace> trace(Long id) {
        action("query");
        permit(granted("dispatch:job:query"));
        sources.view("number", "status", "mode", "mpsId", "lines", "stepId");
        RequestUtil.requireOpenRoute("GET /openapi/workstation/plan/{id}");
        var job = dispatch.trace(id, false);
        var link = links.selectOne(Wrappers.lambdaQuery(WorkstationDispatchEntity.class)
                .eq(WorkstationDispatchEntity::getDispatchId, id));
        if (link == null) return List.of();
        sources.order(job.getMpsId(), false, false);
        var person = lines.history(id, link.getPlanId(), link.getLineId());
        var machine = link.getMachinePlanId() == null ? null : lines.history(id, link.getMachinePlanId(), link.getMachineLineId());
        check(person != null && (machine != null || link.getMachinePlanId() == null), INVALID);
        match(person, machine, job.getEmployeeId());
        var result = new ArrayList<WorkstationPlanVO.Trace>();
        result.add(origin(person, WorkstationMode.PERSON, job.getMpsId(), job.getProcessId()));
        if (machine != null) result.add(origin(machine, WorkstationMode.MACHINE, job.getMpsId(), job.getProcessId()));
        return result;
    }

    /** 历史不要求当前仍为已审状态。员工和机台名称只按当前可见来源展示。 */
    private WorkstationPlanVO.Trace origin(WorkstationLineEntity row, WorkstationMode mode, Long orderId, Long operationId) {
        var plan = reader.get(row.getPlanId(), false);
        check(orderId.equals(plan.getMpsId()) && mode.equalsValue(plan.getMode()), INVALID);
        var refs = sources.resources(plan, List.of(row), false, false);
        var step = refs.steps().get(row.getStepId());
        check(operationId.equals(step.operationId), INVALID);
        String name = mode == WorkstationMode.PERSON ? refs.employees().get(row.getEmployeeId()).getName()
                : refs.machines().get(row.getEquipmentId()).getName();
        return new WorkstationPlanVO.Trace(plan.getId(), plan.getNumber(), plan.getMode(),
                step.seq + " · " + step.operationName + " · " + name);
    }

    /** 在制单与工票锁内核对选择，调用既有派工服务校验员工、票额、动态字段和审计，随后绑定。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String dispatch(WorkstationPlanUpdateDTO.Dispatch input) {
        access();
        check((input.machinePlan() == null) == (input.machineLineId() == null), "机台方案与分配行需同时指定");
        var job = input.job();
        var orderId = ticket(job.getTicketId(), false);
        sources.order(orderId, true, true);
        check(orderId.equals(ticket(job.getTicketId(), true)), INVALID);
        var person = selected(input.plan(), input.lineId(), orderId, WorkstationMode.PERSON, job.getProcessId());
        var machine = input.machinePlan() == null ? null : selected(input.machinePlan(),
                input.machineLineId(), orderId, WorkstationMode.MACHINE, job.getProcessId());
        match(person, machine, job.getEmployeeId());
        RequestUtil.verifyCurrentSession();
        Long dispatchId = dispatch.create(job);
        var link = new WorkstationDispatchEntity();
        link.setDispatchId(dispatchId);
        link.setPlanId(person.getPlanId());
        link.setLineId(person.getId());
        if (machine != null) {
            link.setMachinePlanId(machine.getPlanId());
            link.setMachineLineId(machine.getId());
        }
        check(links.insert(link) == 1, "派工关联未保存，请刷新核对");
        return dispatchId.toString();
    }
}
