package com.diluxue.diplus.boot.module.business.annual.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualAllocationDao;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualAssignmentDao;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualPlanDao;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualQuotaDao;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualAllocationEntity;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualAssignmentEntity;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualPlanEntity;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualQuotaEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.ANNUAL_ALLOCATION;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.ANNUAL_PLAN;

/**
 * 企划与分配的权限交集、主单锁和跨批额度核对。写操作严格按企划、分配、分配行顺序加锁。
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AnnualAccess {
    static final String PLAN = "annualPlan";
    static final String BATCH = "annualAllocation";
    static final String CONFLICT = "记录已变更或不可用，请刷新后核对";
    static final String STALE = "来源已变化或不在可用范围，请核对企划、系列、类别与人员归属";
    private final FieldAccess fields;
    private final DataScopeResolver resolver;
    private final DataScopeOperations scopes;
    private final DepartmentDao departments;
    private final AnnualPlanDao plans;
    private final AnnualQuotaDao quotas;
    private final AnnualAllocationDao allocations;
    private final AnnualAssignmentDao assignments;

    /** 仅使用固定错误文案，不附加受限名称、金额或标识。 */
    static void check(boolean ok, String message) {
        if (!ok) {
            log.error("企划校验未通过，原因 {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /** 对范围外与无权操作统一拒绝。 */
    static void permit(boolean ok) {
        if (!ok) {
            log.error("企划授权不足，操作人 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对企划、分配及来源字段和数据范围");
        }
    }

    /** 按当前身份的精确权限判断。 */
    static boolean granted(String key) {
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || permissions != null
                && permissions.getPermissionList() != null && permissions.getPermissionList().contains(key));
    }

    /** 分配引用企划时需同时拥有两项查看权。 */
    static void action(String resource, String name) {
        permit(granted("annual:plan:query"));
        if (PLAN.equals(resource)) permit(granted("annual:plan:" + name));
        else {
            permit(BATCH.equals(resource) && granted("annual:allocation:query") && granted("annual:allocation:" + name));
            RequestUtil.requireOpenRoute("GET /openapi/annual/plan/{id}");
        }
    }

    /** 可见性与当前调用方身份一致。 */
    boolean can(String resource, String key) {
        return fields.canView(resource, key);
    }

    /** 进入批量操作前校验所有必要来源。 */
    void view(String resource, String... keys) {
        for (String key : keys) permit(can(resource, key));
    }

    /** 新增填写和已有单据的修改不得混用权限。 */
    void write(String resource, boolean create, String... keys) {
        view(resource, keys);
        for (String key : keys) permit(fields.canEdit(create ? resource + "Create" : resource, key));
    }

    /** 只能以当前在用的本人部门建档，并与所选模块归属范围求交集。 */
    Long department(DataScopeTypeEnum type) {
        var dept = RequestUtil.getRequestUser().getDepartmentId();
        var scope = resolver.resolve(type);
        permit(dept != null && dept > 0 && (scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.SELF || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS
                || scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS && scope.departmentIds().contains(dept)));
        permit(departments.selectOne(Wrappers.lambdaQuery(DepartmentEntity.class).eq(DepartmentEntity::getId, dept)
                .eq(DepartmentEntity::getDeleted, 0).last("FOR SHARE")) != null);
        return dept;
    }

    /** 数据范围在分页和统计之前生效。 */
    LambdaQueryWrapper<AnnualPlanEntity> planScope() {
        action(PLAN, "query");
        return scopes.query(Wrappers.lambdaQuery(AnnualPlanEntity.class), ANNUAL_PLAN,
                AnnualPlanEntity::getDepartmentId, AnnualPlanEntity::getCreateBy);
    }

    /** 分配建档人、部门范围。调用处须先核对来源企划范围。 */
    private LambdaQueryWrapper<AnnualAllocationEntity> ownBatches() {
        action(BATCH, "query");
        return scopes.query(Wrappers.lambdaQuery(AnnualAllocationEntity.class), ANNUAL_ALLOCATION,
                AnnualAllocationEntity::getDepartmentId, AnnualAllocationEntity::getCreateBy);
    }

    /** 查询、表头及导出均先排除不可见企划。 */
    LambdaQueryWrapper<AnnualAllocationEntity> batchScope() {
        var q = ownBatches();
        view(PLAN, "number");
        view(BATCH, "planId");
        var ids = plans.selectList(planScope().select(AnnualPlanEntity::getId)).stream().map(AnnualPlanEntity::getId).toList();
        return ids.isEmpty() ? q.eq(AnnualAllocationEntity::getId, -1L) : q.in(AnnualAllocationEntity::getPlanId, ids);
    }

    /** 取得企划并在写操作中锁定全批次额度的共同父记录。 */
    AnnualPlanEntity plan(Long id, boolean lock) {
        check(id != null && id > 0, CONFLICT);
        var q = planScope().eq(AnnualPlanEntity::getId, id);
        if (lock) q.last("FOR UPDATE");
        var doc = plans.selectOne(q);
        permit(doc != null);
        return doc;
    }

    /** 必须先核实或锁定父企划。 */
    AnnualAllocationEntity batch(Long id, AnnualPlanEntity plan, boolean lock) {
        check(id != null && id > 0, CONFLICT);
        var q = ownBatches().eq(AnnualAllocationEntity::getId, id).eq(AnnualAllocationEntity::getPlanId, plan.getId());
        if (lock) q.last("FOR UPDATE");
        var doc = allocations.selectOne(q);
        permit(doc != null);
        return doc;
    }

    /** 路由只接受当前分配单主键，不信任调用方提交的父单。 */
    AnnualPlanEntity parent(Long id, boolean lock) {
        check(id != null && id > 0, CONFLICT);
        view(PLAN, "number");
        view(BATCH, "planId");
        var row = allocations.selectOne(ownBatches().select(AnnualAllocationEntity::getPlanId)
                .eq(AnnualAllocationEntity::getId, id));
        permit(row != null);
        return plan(row.getPlanId(), lock);
    }

    /** 读取已授权企划的可用额度行。 */
    List<AnnualQuotaEntity> quotas(Long id, boolean lock) {
        var q = Wrappers.lambdaQuery(AnnualQuotaEntity.class).eq(AnnualQuotaEntity::getPlanId, id)
                .orderByAsc(AnnualQuotaEntity::getSeq, AnnualQuotaEntity::getId);
        if (lock) q.last("FOR UPDATE");
        return quotas.selectList(q);
    }

    /** 读取已授权批次的名额明细。 */
    List<AnnualAssignmentEntity> lines(Long id, boolean lock) {
        var q = Wrappers.lambdaQuery(AnnualAssignmentEntity.class).eq(AnnualAssignmentEntity::getAllocationId, id)
                .orderByAsc(AnnualAssignmentEntity::getSeq, AnnualAssignmentEntity::getId);
        if (lock) q.last("FOR UPDATE");
        return assignments.selectList(q);
    }

    /** 撤回上游时必须检查全部实际使用，包括当前账号不可见的批次。 */
    boolean used(Long id) {
        return allocations.exists(Wrappers.lambdaQuery(AnnualAllocationEntity.class)
                .eq(AnnualAllocationEntity::getPlanId, id).ne(AnnualAllocationEntity::getStatus, "VOID"));
    }

    /** 每个名额一行。保存先锁定父单，再扣除当前草稿，最后将完整新版本计入。 */
    Map<Long, Long> consumed(Long planId, Long exclude, boolean display) {
        if (display && (!granted("annual:allocation:query") || !can(BATCH, "planId")
                || !can(BATCH, "lines") || !can(BATCH, "quotaId") || !can(BATCH, "status")
                || !can(PLAN, "quantity") || RequestUtil.getOpenAccount() != null
                || resolver.resolve(ANNUAL_ALLOCATION).kind() == ResolvedDataScope.Kind.NONE)) return null;
        var all = allocations.selectList(Wrappers.lambdaQuery(AnnualAllocationEntity.class)
                .select(AnnualAllocationEntity::getId).eq(AnnualAllocationEntity::getPlanId, planId)
                .ne(AnnualAllocationEntity::getStatus, "VOID").ne(exclude != null, AnnualAllocationEntity::getId, exclude))
                .stream().map(AnnualAllocationEntity::getId).toList();
        if (all.isEmpty()) return Map.of();
        if (display && allocations.selectCount(ownBatches().in(AnnualAllocationEntity::getId, all)) != all.size()) return null;
        return assignments.selectList(Wrappers.lambdaQuery(AnnualAssignmentEntity.class)
                        .select(AnnualAssignmentEntity::getQuotaId).in(AnnualAssignmentEntity::getAllocationId, all)).stream()
                .collect(Collectors.groupingBy(AnnualAssignmentEntity::getQuotaId, Collectors.counting()));
    }

    /** 已保存原行须逐个保留或明确移除。重复、跨单、漏传与移除后继续提交均拒绝。 */
    static Set<Long> removed(Set<Long> stored, List<Long> submitted, List<Long> removedIds) {
        var retained = new HashSet<Long>();
        for (var id : submitted) if (id != null) check(retained.add(id) && stored.contains(id), CONFLICT);
        var removed = new TreeSet<Long>();
        if (removedIds != null) for (var id : removedIds) {
            check(id != null && removed.add(id) && stored.contains(id) && !retained.contains(id), CONFLICT);
        }
        check(removed.size() + retained.size() == stored.size(), "请完整核对已有明细后保存");
        return removed;
    }
}
