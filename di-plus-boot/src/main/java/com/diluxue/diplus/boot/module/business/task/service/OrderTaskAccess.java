package com.diluxue.diplus.boot.module.business.task.service;

import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseUsage;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.diluxue.diplus.boot.module.business.task.dao.OrderTaskDao;
import com.diluxue.diplus.boot.module.business.task.domain.entity.OrderTaskEntity;

/**
 * 任务与来源分别授权。本人可接收、完成，不会因此获得改派、原单或工作簿权限。
 * @author DiPlus
 * @since 2026/12/28
 */
@Component
@Slf4j
@RequiredArgsConstructor
class OrderTaskAccess {
    static final String RESOURCE = "orderTask";
    private static final DataScopeTypeEnum TASK = DataScopeTypeEnum.ORDER_TASK;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final TradeOrderDao orders;
    private final UserService users;
    @Resource
    private BasicWarehouseDao warehouses;

    /** 取查看范围，写入和转单再取操作范围 -> 预先排除根仓和无权记录。 */
    private LambdaQueryWrapper<BasicWarehouseEntity> warehouseScope(boolean operate) {
        // 只加载关联回显所需字段，仓库类型用于内部校验。
        var query = Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getId, BasicWarehouseEntity::getCode, BasicWarehouseEntity::getName, BasicWarehouseEntity::getType)
                .isNotNull(BasicWarehouseEntity::getParentId).eq(operate, BasicWarehouseEntity::getEnabled, true);
        // 两种范围取交集，不将查看范围视作操作范围。
        for (var type : operate ? List.of(DataScopeTypeEnum.WAREHOUSE_QUERY, DataScopeTypeEnum.WAREHOUSE_OPERATE)
                : List.of(DataScopeTypeEnum.WAREHOUSE_QUERY)) {
            // 未授权范围限制为空集。
            var scope = resolver.resolve(type);
            if (scope.kind() == ResolvedDataScope.Kind.ALL) continue;
            if (scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && !scope.warehouseIds().isEmpty()) {
                query.in(BasicWarehouseEntity::getId, scope.warehouseIds());
            } else {
                query.isNull(BasicWarehouseEntity::getId);
            }
        }
        return query;
    }

    /** 先校验业务字段和来源权限 -> 授权后才能使用仓库键与名称。 */
    private boolean canSeeWarehouse() {
        // 平台授权与普通账号共用来源字段检查。
        return granted("basic:warehouse:query") && fields.canView(RESOURCE, "warehouseId")
                && fields.canView("basicWarehouse", "code") && fields.canView("basicWarehouse", "name");
    }

    /** 按页批量读取原仓 -> 删除或撤权时不保留名称及主键。 */
    Map<Long, String> warehouseNames(List<Long> ids) {
        if (ids.isEmpty() || !canSeeWarehouse()) return Map.of();
        // 历史停用仓只读，不允许转单。
        return warehouses.selectList(warehouseScope(false).in(BasicWarehouseEntity::getId, ids)).stream()
                .collect(Collectors.toMap(BasicWarehouseEntity::getId, row -> row.getCode() + " " + row.getName()));
    }

    /** 复核当前人员的仓库操作范围 -> 锁定有效仓库 -> 按实际目标复核用途。 */
    String warehouse(Long id, String usage) {
        // 查询入口授权不能取代仓库查看范围和可操作范围。
        permit(canSeeWarehouse());
        check(id != null, "请先设置任务办理仓库");
        RequestUtil.requireOpenRoute("GET /openapi/basic/warehouse/tree");
        // 任务和生产单锁定后，再复核仓库启用及用途。
        var row = warehouses.selectOne(warehouseScope(true).eq(BasicWarehouseEntity::getId, id).last("FOR SHARE"));
        check(row != null, "请检查仓库启用状态和操作范围");
        if (usage != null) WarehouseUsage.check(row.getType(), usage, null);
        return row.getCode() + " " + row.getName();
    }

    /** 业务条件只报固定文案，不带人员、单号或输入正文。 */
    static void check(boolean valid, String message) {
        if (!valid) {
            log.error("订单任务 - 校验失败，原因 {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /** 统一拒绝，避免通过错误信息探测其他部门数据。 */
    static void permit(boolean allowed) {
        if (!allowed) {
            log.error("订单任务 - 任务、来源或字段授权不足");
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请检查任务、来源和字段权限");
        }
    }

    /** 使用当前会话或开放平台的实际授权。 */
    boolean granted(String key) {
        var user = RequestUtil.getRequestUser();
        var rights = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || rights != null && rights.getPermissionList() != null && rights.getPermissionList().contains(key);
    }

    /** 按当前动作复核按钮与状态字段，供工作簿和开放平台复用。 */
    void require(String action) {
        permit(RequestUtil.getRequestUserId() != null && granted("order:task:query") && granted("order:task:" + action));
        if (!"query".equals(action) && !"export".equals(action)) permit(fields.canView(RESOURCE, "status"));
    }

    /** 新增和变更分开授权，独立动作不能绕过字段权限。 */
    void writable(String field, boolean add) {
        permit(fields.canView(RESOURCE, field));
        fields.requireEdit(add ? "orderTaskCreate" : RESOURCE, field);
    }

    /** 生产订单来源字段权与业务权缺一不可。 */
    boolean sourceAllowed() {
        return granted("order:productionorder:query") && fields.canView(RESOURCE, "productionId")
                && fields.canView("productionOrder", "orderNo") && fields.canView("productionOrder", "status")
                && fields.canView("productionOrder", "adjustmentStatus");
    }

    /** 已保存节点名称还受来源明细和明细列权限约束。 */
    boolean nodeAllowed() {
        return fields.canView(RESOURCE, "milestoneId") && fields.canView("productionOrder", "milestones")
                && fields.canView("productionOrderMilestone", "nodeName");
    }

    /** 生产单读写均按原始范围，关联只读权限不能用于任务来源。 */
    LambdaQueryWrapper<TradeOrderEntity> production(boolean active) {
        var q = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name());
        if (active) q.in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED")
                .and(g -> g.isNull(TradeOrderEntity::getAdjustmentStatus).or().ne(TradeOrderEntity::getAdjustmentStatus, "PENDING"));
        return scopes.query(q, DataScopeTypeEnum.PRODUCTION_ORDER, TradeOrderEntity::getDepartmentId);
    }

    /** 已授权任务的来源只返回当前读者实际可见的订单主键。 */
    Set<Long> sources(Collection<Long> ids) {
        if (!sourceAllowed() || ids.isEmpty()) return Set.of();
        return orders.selectList(production(false).select(TradeOrderEntity::getId).in(TradeOrderEntity::getId, ids))
                .stream().map(TradeOrderEntity::getId).collect(Collectors.toSet());
    }

    /** 先校验任务范围，再锁生产单。本人仅校验来源有效性，不能查看未获授权的来源正文。 */
    TradeOrderEntity lockSource(Long id, boolean personal, boolean active) {
        personal = personal && !delegated();
        if (!personal) permit(sourceAllowed());
        var q = personal ? Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getStatus, TradeOrderEntity::getAdjustmentStatus)
                .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name()) : production(active);
        var row = orders.selectOne(q.eq(TradeOrderEntity::getId, id).last("FOR UPDATE"));
        check(row != null && (!personal || Set.of("APPROVED", "FINANCED").contains(row.getStatus())
                        && !"PENDING".equals(row.getAdjustmentStatus())),
                "生产订单不可用，请核对权限及审核、调整状态");
        return row;
    }

    /** 应用代办只使用应用和经办人的授权交集，不追加个人例外。 */
    private boolean delegated() {
        var account = RequestUtil.getOpenAccount();
        return account != null && !account.equals(RequestUtil.getRequestUserId());
    }

    /** 用生产单主键关联查询，避免按可见单据总数拼接 IN 列表。条件与原始部门和创建人授权相同。 */
    private void restrictSource(LambdaQueryWrapper<OrderTaskEntity> query, ResolvedDataScope scope) {
        String sql = "SELECT 1 FROM trade_order s WHERE s.id=trade_order_task.production_id"
                + " AND s.deleted=0 AND s.kind='PRODUCTION_ORDER'";
        var args = new ArrayList<Long>();
        var conditions = new ArrayList<String>();
        if (scope.kind() == ResolvedDataScope.Kind.SELF || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS) {
            conditions.add("s.create_by={0}");
            args.add(scope.userId());
        }
        if (scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS) {
            var slots = new ArrayList<String>();
            for (var id : scope.departmentIds()) {
                slots.add("{" + args.size() + "}");
                args.add(id);
            }
            if (!slots.isEmpty()) conditions.add("s.department_id IN (" + String.join(",", slots) + ")");
        }
        if (scope.kind() != ResolvedDataScope.Kind.ALL && conditions.isEmpty()) {
            query.isNull(OrderTaskEntity::getId);
            return;
        }
        if (!conditions.isEmpty()) sql += " AND (" + String.join(" OR ", conditions) + ")";
        query.exists(sql, args.toArray());
    }

    /** 部门及创建人范围与来源取交集，只有列表和详情允许追加本人负责的任务。 */
    LambdaQueryWrapper<OrderTaskEntity> scoped(boolean read) {
        require("query");
        var query = Wrappers.lambdaQuery(OrderTaskEntity.class);
        boolean own = read && !delegated();
        if (!sourceAllowed()) {
            permit(own);
            return query.eq(OrderTaskEntity::getAssigneeId, RequestUtil.getRequestUserId());
        }
        var productionScope = resolver.resolve(DataScopeTypeEnum.PRODUCTION_ORDER);
        return query.and(group -> {
            group.isNotNull(OrderTaskEntity::getId);
            if (own) scopes.read(group, TASK, OrderTaskEntity::getDepartmentId, OrderTaskEntity::getCreateBy);
            else scopes.query(group, TASK, OrderTaskEntity::getDepartmentId, OrderTaskEntity::getCreateBy);
            restrictSource(group, productionScope);
            if (own) group.or().eq(OrderTaskEntity::getAssigneeId, RequestUtil.getRequestUserId());
        });
    }

    /** 只在当前页中批量判断管理范围，来源可见性另外取交集。 */
    Set<Long> managed(OrderTaskDao tasks, List<Long> ids) {
        if (ids.isEmpty()) return Set.of();
        var q = Wrappers.lambdaQuery(OrderTaskEntity.class).select(OrderTaskEntity::getId)
                .in(OrderTaskEntity::getId, ids);
        return tasks.selectList(scopes.query(q, TASK, OrderTaskEntity::getDepartmentId, OrderTaskEntity::getCreateBy))
                .stream().map(OrderTaskEntity::getId).collect(Collectors.toSet());
    }

    /** 管理动作锁与条件更新共用原始授权，不使用关联只读权限。 */
    LambdaQueryWrapper<OrderTaskEntity> target(Long id, boolean personal) {
        return targets(personal).eq(OrderTaskEntity::getId, id);
    }

    /** 批量定位与单条办理共用责任人及原始写权限。 */
    LambdaQueryWrapper<OrderTaskEntity> targets(boolean personal) {
        var q = Wrappers.lambdaQuery(OrderTaskEntity.class);
        if (personal) q.eq(OrderTaskEntity::getAssigneeId, RequestUtil.getRequestUserId());
        if (personal && !delegated()) return q;
        return scopes.query(q, TASK, OrderTaskEntity::getDepartmentId, OrderTaskEntity::getCreateBy);
    }

    /** 与生产制单一致，以经办人建档部门作为任务归属。 */
    Long department() {
        var department = RequestUtil.getRequestUser().getDepartmentId();
        check(department != null, "请先设置建档部门");
        var scope = resolver.resolve(TASK);
        permit(switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || department.equals(scope.departmentId());
            case DEPARTMENTS -> scope.departmentIds().contains(department);
            default -> false;
        });
        return department;
    }

    /** 已指派姓名仅在可见人员范围内显示。 */
    Map<Long, String> names(Collection<Long> ids) {
        return granted("system:user:query") && fields.canView(RESOURCE, "assigneeId") ? users.visibleNames(ids) : Map.of();
    }

    /** 指派和改派先锁定启用人员，防止核验后到写任务之间被停用、删除或调出可见范围。 */
    void lockAssignee(Long id) {
        // 指派专用字段权限，抄送动作不借用此权限。
        permit(fields.canView(RESOURCE, "assigneeId"));
        lockVisibleUser(id);
    }

    /** 校验员工姓名和范围 -> 锁定启用人员，供任务指派及审批抄送复用。 */
    void lockVisibleUser(Long id) {
        // 姓名与查询动作均需授权。
        permit(id != null && granted("system:user:query") && fields.canView("systemUser", "realName"));
        var query = Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId, UserEntity::getRealName)
                .eq(UserEntity::getId, id).eq(UserEntity::getDisabledFlag, false);
        scopes.query(query, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId);
        var target = users.getOne(query.last("FOR SHARE"));
        check(target != null && target.getRealName() != null && !target.getRealName().isBlank(),
                "人员不可用，请选择启用人员");
    }

    /** 催办只校验原有人员，避免持有任务锁后反向锁定人员。 */
    void assignee(Long id) {
        permit(id != null && names(List.of(id)).containsKey(id));
        check(users.lambdaQuery().eq(UserEntity::getId, id).eq(UserEntity::getDisabledFlag, false).exists(),
                "责任人不可用，请选择启用人员");
    }
}
