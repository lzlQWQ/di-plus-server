package com.diluxue.diplus.boot.module.business.workstation.plan.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsStep;
import com.diluxue.diplus.boot.module.business.workstation.plan.constant.WorkstationMode;
import com.diluxue.diplus.boot.module.business.workstation.plan.constant.WorkstationStatus;
import com.diluxue.diplus.boot.module.business.workstation.plan.dao.WorkstationLineDao;
import com.diluxue.diplus.boot.module.business.workstation.plan.dao.WorkstationPlanDao;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.dto.WorkstationPlanUpdateDTO;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationLineEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationPlanEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo.WorkstationPlanVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.workstation.plan.service.WorkstationPlanReader.CONFLICT;
import static com.diluxue.diplus.boot.module.business.workstation.plan.service.WorkstationSources.*;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.WORKSTATION_PLAN;

/**
 * 工位方案原子保存、复制、审批及退出。在制单锁内维护方案和稳定分配行，动态值随同一事务提交。
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
public class WorkstationPlanService {
    private final WorkstationPlanDao plans;
    private final WorkstationLineDao lines;
    private final WorkstationPlanReader reader;
    private final WorkstationSources sources;
    private final BizNoUtil numbers;
    private final PageDesignService design;
    private final DataScopeResolver resolver;
    private final DataScopeOperations scopes;

    /** 校验当前操作人自己的建档部门范围，不能通过选择其他班组改变建档归属。 */
    private Long department() {
        var dept = RequestUtil.getRequestUser().getDepartmentId();
        var scope = resolver.resolve(WORKSTATION_PLAN);
        permit(dept != null && dept > 0 && (scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.SELF || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS
                || scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS && scope.departmentIds().contains(dept)));
        return dept;
    }

    /** 复核旧版本和旧状态，来源制单先于方案主档加锁。 */
    private WorkstationPlanEntity existing(Long id, Integer version, WorkstationStatus expected,
                                           boolean active, Integer expectedMps) {
        sources.view("status");
        var first = reader.get(id, false);
        var order = sources.order(first.getMpsId(), true, active);
        check(expectedMps == null || expectedMps.equals(order.version), "制单已变化，请重新核对工序");
        var doc = reader.get(id, true);
        check(doc.getMpsId().equals(order.id) && doc.getVersion().equals(version) && expected.equalsValue(doc.getStatus()), CONFLICT);
        return doc;
    }

    /** 构建新主档，人员与机台必须分别绑定班组或设备组。 */
    private WorkstationPlanEntity createHeader(WorkstationPlanUpdateDTO input) {
        sources.write(true, "mode", "mpsId", "lines");
        check(input.getId() == null && input.getVersion() == null && input.getMpsId() != null && input.getMpsVersion() != null,
                "新方案请先选择制单");
        boolean person = WorkstationMode.PERSON.equalsValue(input.getMode());
        check((person && input.getTeamId() != null && input.getGroupId() == null) ||
                (WorkstationMode.MACHINE.equalsValue(input.getMode()) && input.getTeamId() == null && input.getGroupId() != null),
                "人员方案请选择生产班组，机台方案请选择设备组");
        sources.write(true, person ? "teamId" : "groupId");
        var doc = new WorkstationPlanEntity();
        doc.setDepartmentId(department());
        doc.setMpsId(input.getMpsId());
        doc.setMode(input.getMode());
        doc.setTeamId(input.getTeamId());
        doc.setGroupId(input.getGroupId());
        doc.setVersion(0);
        doc.setStatus(WorkstationStatus.DRAFT.name());
        return doc;
    }

    /** 预览和写入都复核两个制单的权限及真实工序。追加还须持有已有目标的修改权。 */
    private WorkstationPlanVO.Preview preview(Long id, Integer version, Long mpsId, boolean skipBorrowed, boolean append, boolean lock) {
        action(append ? "update" : "add");
        action("copy");
        sources.view("status");
        if (!append) sources.write(true, "mpsId", "mode");
        sources.write(!append, "lines", "stepId");
        RequestUtil.requireOpenRoute("GET /openapi/workstation/plan/{id}");
        var first = reader.get(id, false);
        check(mpsId != null && mpsId > 0 && !Objects.equals(first.getMpsId(), mpsId), "复制请选择另一张制单");
        // 同步复制不同方向时仍按制单主键递增加锁。
        for (Long key : new TreeSet<>(List.of(first.getMpsId(), mpsId))) {
            sources.order(key, lock, key.equals(mpsId));
        }
        var old = reader.get(id, lock);
        check(old.getMpsId().equals(first.getMpsId()) && old.getVersion().equals(version)
                && WorkstationStatus.APPROVED.equalsValue(old.getStatus()), "复制来源须为当前版本的已审方案");
        boolean people = WorkstationMode.PERSON.equalsValue(old.getMode());
        if (!append) sources.write(true, people ? "teamId" : "groupId");
        sources.write(!append, people ? "employeeId" : "equipmentId");
        var rows = reader.lines(id, lock);
        var known = sources.resources(old, rows, lock, false);
        var target = append ? reader.copyTarget(old, mpsId, lock) : null;
        List<WorkstationLineEntity> existing = target == null ? List.of() : reader.lines(target.getId(), lock);
        if (target != null) sources.resources(target, existing, lock, false);
        var candidates = skipBorrowed ? rows.stream().filter(r -> !Boolean.TRUE.equals(r.getBorrowed())).toList() : rows;
        var matches = additions(mapped(candidates, known.steps(), sources.operations(mpsId, lock, true)), existing);
        if (matches.stream().anyMatch(WorkstationPlanVO.Assignment::borrowed)) {
            action("borrow");
            sources.write(!append, "borrowed");
        }
        return new WorkstationPlanVO.Preview(target == null ? null : target.getId(), target == null ? null : target.getVersion(), matches);
    }

    /** 追加只补缺少的关系，不覆盖原说明及原行动态值。 */
    static List<WorkstationPlanVO.Assignment> additions(List<WorkstationPlanVO.Assignment> matches,
                                                       List<WorkstationLineEntity> existing) {
        var known = existing.stream().map(r -> new Key(r.getStepId(), r.getEmployeeId(), r.getEquipmentId())).collect(Collectors.toSet());
        var result = matches.stream().filter(v -> !known.contains(new Key(v.stepId(), v.employeeId(), v.equipmentId()))).toList();
        check(!result.isEmpty(), "可复制的工序分配已在目标草稿中");
        check(result.size() + existing.size() <= 500, "目标草稿分配超过 500 行");
        return result;
    }

    /** 同一工序档案在目标制单重复时拒绝猜行。未匹配项不转入，预览明确返回匹配结果。 */
    static List<WorkstationPlanVO.Assignment> mapped(List<WorkstationLineEntity> rows, Map<Long, MpsStep> from,
                                                     Map<Long, MpsStep> to) {
        var byOperation = to.values().stream().collect(Collectors.groupingBy(MpsStep::getOperationId));
        var sourceCounts = from.values().stream().collect(Collectors.groupingBy(MpsStep::getOperationId, Collectors.counting()));
        var result = new ArrayList<WorkstationPlanVO.Assignment>();
        for (var row : rows) {
            var step = from.get(row.getStepId());
            check(step != null && step.operationId != null, INVALID);
            var targets = byOperation.get(step.operationId);
            if (targets == null) continue;
            check(targets.size() == 1 && sourceCounts.get(step.operationId) == 1L, "源或目标制单同一工序有多行，请按实际工序行另建方案");
            result.add(new WorkstationPlanVO.Assignment(targets.getFirst().id, row.getEmployeeId(), row.getEquipmentId(),
                    Boolean.TRUE.equals(row.getBorrowed())));
        }
        check(!result.isEmpty(), "没有与目标制单匹配且可用的工序");
        return result;
    }

    /** 仅供跨制单复制预览。所有写入时重新锁定来源核对。 */
    @Transactional(readOnly = true)
    public WorkstationPlanVO.Preview copyPreview(Long id, Integer version, Long mpsId, boolean skipBorrowed, boolean append) {
        return preview(id, version, mpsId, skipBorrowed, append, false);
    }

    /** 实际借调由目标班组及有效员工决定，不能凭预览中的旧借调状态自动授予。 */
    private record Key(Long stepId, Long employeeId, Long equipmentId) {}

    /** 校验完整的复制集合。已存在目标只能保留全部原行，不能通过复制接口移除或替换旧行。 */
    private void validateCopy(WorkstationPlanUpdateDTO.Copy task, boolean append) {
        var target = task.target();
        check(target.getLines() != null && target.getRemovedIds() == null && (append == (target.getId() != null)), INVALID);
        var mpsId = append ? reader.get(target.getId(), false).getMpsId() : target.getMpsId();
        var proposed = preview(task.sourceId(), task.sourceVersion(), mpsId, Boolean.TRUE.equals(task.skipBorrowed()), append, true);
        check(Objects.equals(target.getId(), proposed.targetId()) && Objects.equals(target.getVersion(), proposed.targetVersion()), CONFLICT);
        if (!append) {
            var src = reader.get(task.sourceId(), false);
            check(Objects.equals(src.getTeamId(), target.getTeamId()) && Objects.equals(src.getGroupId(), target.getGroupId())
                    && Objects.equals(src.getMode(), target.getMode()), "复制时须保持来源的方案类型及归属");
        }
        var expected = proposed.assignments().stream().map(v -> new Key(v.stepId(), v.employeeId(), v.equipmentId())).collect(Collectors.toSet());
        var got = target.getLines().stream().filter(l -> l.getId() == null)
                .map(l -> new Key(l.getStepId(), l.getEmployeeId(), l.getEquipmentId())).toList();
        check(expected.size() == got.size() && expected.equals(new HashSet<>(got)), "复制内容已变化，请重新预览");
    }

    /** 独立动作权限，只有已审核方案可作为复制来源，原审批人、编号及动态字段全部不带入。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORKSTATION_PLAN_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "复制工位方案")
    public String copy(WorkstationPlanUpdateDTO.Copy task) {
        validateCopy(task, false);
        return save(task.target(), true);
    }

    /** 按版本向同一归属的目标草稿补充新关系。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORKSTATION_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#task.target.id", operation = "追加工位分配")
    public String append(WorkstationPlanUpdateDTO.Copy task) {
        validateCopy(task, true);
        return save(task.target(), false);
    }

    /** 新建方案按已审核生产制单和有效班组或设备组落草稿。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORKSTATION_PLAN_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增工位方案")
    public String create(WorkstationPlanUpdateDTO input) {
        return save(input, true);
    }

    /** 原归属不可修改，用户只提交本次明确修改的列。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORKSTATION_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改工位方案")
    public String update(WorkstationPlanUpdateDTO input) {
        return save(input, false);
    }

    /** 校验旧行及本次显式移除集合，缺行、重行、外单行均整单拒绝。 */
    static Set<Long> removals(WorkstationPlanUpdateDTO input, Set<Long> stored) {
        var retained = new HashSet<Long>();
        for (var item : input.getLines()) {
            if (item.getId() != null) check(retained.add(item.getId()) && stored.contains(item.getId()), CONFLICT);
        }
        var removed = new TreeSet<Long>();
        if (input.getRemovedIds() != null) {
            for (var id : input.getRemovedIds()) check(removed.add(id) && stored.contains(id) && !retained.contains(id), CONFLICT);
        }
        check(removed.size() + retained.size() == stored.size(), "请完整核对原分配行后保存");
        return removed;
    }

    /** 新增分配时行键不得来自其他方案。已存在的分配关系不能直接换人。 */
    private WorkstationLineEntity merge(WorkstationPlanUpdateDTO.Line input, WorkstationLineEntity original,
                                        boolean person, boolean create, int seq) {
        WorkstationLineEntity row;
        if (original == null) {
            sources.write(create, "stepId", person ? "employeeId" : "equipmentId");
            check(input.getStepId() != null && (person ? input.getEmployeeId() != null && input.getEquipmentId() == null
                    : input.getEquipmentId() != null && input.getEmployeeId() == null), INVALID);
            if (input.getBorrowed() != null) {
                check(person, INVALID);
                sources.write(create, "borrowed");
            }
            row = new WorkstationLineEntity();
            if (Boolean.TRUE.equals(input.getBorrowed())) action("borrow");
            row.setStepId(input.getStepId());
            row.setEmployeeId(input.getEmployeeId());
            row.setEquipmentId(input.getEquipmentId());
            row.setBorrowed(Boolean.TRUE.equals(input.getBorrowed()));
            row.setVersion(0);
        } else {
            check(input.getStepId() == null && input.getEmployeeId() == null && input.getEquipmentId() == null
                    && input.getBorrowed() == null, "修改工序或分配对象请显式移除旧行并新增分配");
            row = BeanUtil.copy(original, WorkstationLineEntity.class);
        }
        row.setSeq(seq);
        if (input.getStationNo() != null) {
            sources.write(create, "stationNo");
            row.setStationNo(StringUtils.stripToNull(input.getStationNo()));
        }
        if (input.getLineRemark() != null) {
            sources.write(create, "lineRemark");
            row.setLineRemark(StringUtils.stripToNull(input.getLineRemark()));
        }
        row.setRowExtensions(input.getRowExtensions());
        return row;
    }

    /** 预览与保存使用同一主键约束，一道工序允许多人，一人可承担多道工序。 */
    static void unique(List<WorkstationLineEntity> rows) {
        var keys = new HashSet<Key>();
        for (var row : rows) {
            check(keys.add(new Key(row.getStepId(), row.getEmployeeId(), row.getEquipmentId())),
                    "同一工序不能重复分配同一员工或机台");
        }
    }

    /** 主档、明细、扩展和数据变更日志共享事务。 */
    private String save(WorkstationPlanUpdateDTO input, boolean create) {
        action(create ? "add" : "update");
        var doc = create ? createHeader(input) : existing(input.getId(), input.getVersion(),
                WorkstationStatus.DRAFT, true, input.getMpsVersion());
        if (create) {
            var order = sources.order(doc.getMpsId(), true, true);
            check(order.version.equals(input.getMpsVersion()), "制单已变化，请重新核对工序");
        } else {
            check(input.getMode() == null && input.getMpsId() == null && input.getTeamId() == null && input.getGroupId() == null,
                    "编辑时请勿更换制单或方案归属");
            check(input.getMpsVersion() != null, "缺少制单版本，请重新读取");
        }
        var original = create ? null : BeanUtil.copy(doc, WorkstationPlanEntity.class);
        if (input.getRemark() != null) {
            sources.write(create, "remark");
            doc.setRemark(StringUtils.stripToNull(input.getRemark()));
        }
        List<WorkstationLineEntity> old = create ? List.of() : reader.lines(doc.getId(), true);
        if (!create) {
            original.setLines(old);
            // 权限刚被收回时不能通过全量覆盖把已经不可见的分配行删除。
            sources.resources(doc, old, true, false);
        }
        boolean person = WorkstationMode.PERSON.equalsValue(doc.getMode());
        Set<Long> removed = Set.of();
        if (input.getLines() != null) {
            sources.write(create, "lines");
            var known = old.stream().collect(Collectors.toMap(WorkstationLineEntity::getId, x -> x));
            removed = removals(input, known.keySet());
            if (!removed.isEmpty()) {
                sources.write(false, "stepId", person ? "employeeId" : "equipmentId");
                // 明细剔除不等于清空其他列，含借调或受限文字时另核其修改权。
                for (var key : removed) {
                    var prior = known.get(key);
                    if (Boolean.TRUE.equals(prior.getBorrowed())) {
                        action("borrow");
                        sources.write(false, "borrowed");
                    }
                    if (prior.getStationNo() != null) sources.write(false, "stationNo");
                    if (prior.getLineRemark() != null) sources.write(false, "lineRemark");
                }
            }
            var rows = new ArrayList<WorkstationLineEntity>();
            for (var item : input.getLines()) rows.add(merge(item, known.get(item.getId()), person, create, rows.size() + 1));
            unique(rows);
            doc.setLines(rows);
        } else {
            check(!create && input.getRemovedIds() == null, "请添加完整工位分配行");
            doc.setLines(old);
        }
        check(!doc.getLines().isEmpty(), "至少分配一道制单工序");
        sources.resources(doc, doc.getLines(), true, true);
        design.validateRequired(RESOURCE, doc, original);
        RequestUtil.verifyCurrentSession();
        try {
            if (create) {
                doc.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.WORKSTATION_PLAN));
                check(plans.insert(doc) == 1, CONFLICT);
            } else {
                persist(doc, WorkstationStatus.DRAFT);
            }
            if (input.getLines() != null) saveLines(doc, removed, create);
            design.save(RESOURCE, doc.getId(), input.getExtensions(), create);
        } catch (DuplicateKeyException duplicate) {
            // 另一部门也可能占用了同一归属，不能回显已存在的单据。
            log.error("工位方案关联冲突");
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "该制单和归属下已有有效方案，或分配关系重复");
        }
        log.info("工位方案保存成功，主键 {}", doc.getId());
        return doc.getId().toString();
    }

    /** 明细行与扩展主键按顺序一一对应。只有已锁原单、原行及版本均匹配时才允许修改。 */
    private void saveLines(WorkstationPlanEntity doc, Set<Long> removed, boolean create) {
        var rows = doc.getLines();
        var oldKeys = rows.stream().map(WorkstationLineEntity::getId).toList();
        if (!removed.isEmpty()) {
            check(lines.delete(Wrappers.lambdaQuery(WorkstationLineEntity.class)
                    .eq(WorkstationLineEntity::getPlanId, doc.getId()).in(WorkstationLineEntity::getId, removed)) == removed.size(), CONFLICT);
        }
        for (var row : rows) {
            row.setPlanId(doc.getId());
            if (row.getId() == null) check(lines.insert(row) == 1, CONFLICT);
            else check(lines.updateById(row) == 1, CONFLICT);
        }
        design.saveRows(RESOURCE, doc.getId(), "lines", rows, oldKeys, rows.stream().map(WorkstationLineEntity::getId).toList(), create);
    }

    /** 记录范围、来源、旧状态及原始版本同时成立才允许推进。 */
    private void persist(WorkstationPlanEntity doc, WorkstationStatus previous) {
        var where = Wrappers.lambdaUpdate(WorkstationPlanEntity.class)
                .eq(WorkstationPlanEntity::getId, doc.getId())
                .eq(WorkstationPlanEntity::getMpsId, doc.getMpsId())
                .eq(WorkstationPlanEntity::getVersion, doc.getVersion())
                .eq(WorkstationPlanEntity::getStatus, previous.name())
                .set(WorkstationPlanEntity::getStatus, doc.getStatus())
                .set(WorkstationPlanEntity::getApprovedTime, doc.getApprovedTime())
                .set(WorkstationPlanEntity::getRemark, doc.getRemark())
                .set(WorkstationPlanEntity::getVersion, doc.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(plans.update(new WorkstationPlanEntity(), scopes.update(where, WORKSTATION_PLAN,
                WorkstationPlanEntity::getDepartmentId, WorkstationPlanEntity::getCreateBy)) == 1, CONFLICT);
    }

    /** 审核按当前制单及员工设备状态重新核对，撤审或作废按全部派工而非个人可见部分核对。 */
    private void transition(WorkstationPlanUpdateDTO.Action input, WorkstationStatus old, WorkstationStatus next) {
        boolean approving = next == WorkstationStatus.APPROVED;
        var doc = existing(input.id(), input.version(), old, approving, null);
        var rows = reader.lines(doc.getId(), true);
        check(!rows.isEmpty(), "缺少工位分配明细");
        unique(rows);
        if (approving && rows.stream().anyMatch(r -> Boolean.TRUE.equals(r.getBorrowed()))) action("borrow");
        sources.resources(doc, rows, true, approving);
        if (!approving) check(plans.activeDispatch(doc.getId()) == null, "工位方案已用于派工，请先核对并取消相关派工");
        doc.setApprovedTime(approving ? DateUtil.now() : null);
        doc.setStatus(next.name());
        persist(doc, old);
        log.info("工位方案状态变更，主键 {}，目标状态 {}", doc.getId(), next.name());
    }

    /** 仅草稿可审核，审批权不能替代业务人员及工序查看权。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORKSTATION_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "审核工位方案")
    public void approve(WorkstationPlanUpdateDTO.Action input) {
        action("approve");
        transition(input, WorkstationStatus.DRAFT, WorkstationStatus.APPROVED);
    }

    /** 撤审恢复草稿，保留原分配和版本轨迹。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORKSTATION_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "撤审工位方案")
    public void unapprove(WorkstationPlanUpdateDTO.Action input) {
        action("unapprove");
        transition(input, WorkstationStatus.APPROVED, WorkstationStatus.DRAFT);
    }

    /** 仅草稿可作废。释放方案唯一键，仍保留历史派工与原制单关系。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORKSTATION_PLAN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "作废工位方案")
    public void cancel(WorkstationPlanUpdateDTO.Action input) {
        action("void");
        transition(input, WorkstationStatus.DRAFT, WorkstationStatus.VOID);
    }
}
