package com.diluxue.diplus.boot.module.system.datascope.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.ProductStage;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 基于统一有效权限与部门组织树的数据权限范围解析服务，同时供当前请求访问与个人授权预览共用。
 *
 * @author lzl
 * @since 2026/12/18
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataScopeResolver implements ResolvedDataScope.EmployeeNames {

    /** 步骤一 -> 判断姓名查看权 -> 步骤二 -> 仅在授权时解析员工范围。 */
    @Override
    public ResolvedDataScope employeeNameScope() {
        return FieldAccess.current().canView("systemUser", "realName") ? resolve(DataScopeTypeEnum.USER) : null;
    }

    /** 有效业务主键的最小正数边界。 */
    @jakarta.annotation.Resource
    @org.springframework.context.annotation.Lazy
    private com.diluxue.diplus.boot.module.system.design.PageDesignService designs;

    /** 仅页面查询、详情和导出调用。代办身份不把被代办人的关联记录额外开放给应用。 */
    public ResolvedDataScope read(DataScopeTypeEnum type) {
        var base=resolve(type);
        if (base.kind()==ResolvedDataScope.Kind.ALL || designs==null || RequestUtil.getOpenAccount()!=null
                && !RequestUtil.getOpenAccount().equals(base.userId())) return base;
        var links=designs.readLinks(type);
        return links==null ? base : new ResolvedDataScope(base.kind(),base.userId(),base.departmentIds(),base.departmentId(),base.warehouseIds(),links,base.productStage());
    }

    private static final long MIN_VALID_ID = 1L;

    private final UserService userService;
    private final DepartmentService departmentService;

    /**
     * 解析当前登录用户在指定业务类型下的数据权限范围。
     *
     * 执行流程：步骤一 -> 校验业务类型与当前请求用户标识有效 ->
     * 步骤二 -> 从数据库核实当前用户存在、未删除且启用 ->
     * 步骤三 -> 超级管理员直接返回 ALL；普通用户从当前请求上下文读取有效权限并委托 resolveFor 展开 ->
     * 步骤四 -> 权限读取异常或缺失时按失败关闭原则抛出业务异常。
     *
     * @param dataScopeTypeEnum 数据范围业务类型枚举
     * @return 解析后的不可变数据权限范围
     */
    public ResolvedDataScope resolve(DataScopeTypeEnum dataScopeTypeEnum) {
        Long currentUserId = RequestUtil.getRequestUserId();
        log.info("数据权限 - 开始解析, dataScopeType: {}", dataScopeTypeEnum);
        try {
            if (dataScopeTypeEnum == null) {
                throw buildDeniedException(currentUserId, "数据权限业务类型不能为空", null);
            }
            if (currentUserId == null || currentUserId < MIN_VALID_ID) {
                throw buildDeniedException(currentUserId, "当前登录身份无效", null);
            }
            // 读取数据库真实账号状态与当下所属部门，防止使用伪造身份或过期归属
            UserEntity currentUser = userService.getOne(Wrappers.lambdaQuery(UserEntity.class)
                    .select(UserEntity::getId, UserEntity::getAdministratorFlag,
                            UserEntity::getDisabledFlag, UserEntity::getDepartmentId)
                    .eq(UserEntity::getId, currentUserId)
                    .eq(UserEntity::getDisabledFlag, Boolean.FALSE));
            if (currentUser == null || !currentUserId.equals(currentUser.getId())
                    || !Boolean.FALSE.equals(currentUser.getDisabledFlag())) {
                throw buildDeniedException(currentUserId, "当前账户不存在或已禁用", null);
            }
            // 超级管理员直接拥有全部业务数据范围
            if (Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
                return resolveFor(currentUser, dataScopeTypeEnum, null);
            }
            // 从当前请求上下文复用已固定的有效权限规则，不再重复查询角色和范围表
            UserPermission permissions = RequestUtil.getUserPermission();
            if (permissions == null) {
                throw buildDeniedException(currentUserId, "当前请求缺少有效权限", null);
            }
            // 按当前用户当下归属与部门树展开规则
            return resolveFor(currentUser, dataScopeTypeEnum, permissions);
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw buildDeniedException(currentUserId, "数据权限读取失败", exception);
        }
    }

    /**
     * 按指定目标账号当下归属与部门树展开其有效权限规则，供当前用户访问与配置页预览共用。
     *
     * 执行流程：步骤一 -> 校验目标账号与业务类型有效 ->
     * 步骤二 -> 目标账号为超级管理员时直接返回 ALL ->
     * 步骤三 -> 校验权限规则集合非空；仓库直接按主键合并，否则按目标账号所属部门展开本部门与下级部门并与指定部门取并集 ->
     * 步骤四 -> 命中 ALL 返回 ALL；本人与非空部门并存返回 SELF_OR_DEPARTMENTS；仅部门返回 DEPARTMENTS；仅本人返回 SELF；皆无返回 NONE。
     *
     * @param target      目标员工账号实体（提供主键、超管标记与当前所属部门）
     * @param type        数据范围业务类型枚举
     * @param permissions 目标账号对应的有效权限快照（普通账号必填）
     * @return 按目标账号展开后的不可变数据权限范围
     */
    public ResolvedDataScope resolveFor(UserEntity target, DataScopeTypeEnum type, UserPermission permissions) {
        ResolvedDataScope scope = resolveOwnership(target, type, permissions);
        if (type != DataScopeTypeEnum.PRODUCT_ITEM) return scope;
        // ALL 只代表归属，普通账号须按有效功能权另取款类。开放代办此时已完成应用与经办人的求交。
        if (Boolean.TRUE.equals(target.getAdministratorFlag())) return scope.withProductStage(ProductStage.BOTH);
        List<String> codes = permissions.getPermissionList();
        boolean formal = codes != null && codes.contains("product:item:queryFormalItem");
        boolean design = codes != null && codes.contains("product:item:queryDesignItem");
        if (formal && design) return scope.withProductStage(ProductStage.BOTH);
        if (formal) return scope.withProductStage(ProductStage.FORMAL);
        return scope.withProductStage(design ? ProductStage.DESIGN : ProductStage.NONE);
    }

    /** 先解析原部门、本人和仓库范围，保留其拒绝和异常语义。 */
    private ResolvedDataScope resolveOwnership(UserEntity target, DataScopeTypeEnum type, UserPermission permissions) {
        Long targetUserId = target == null ? null : target.getId();
        try {
            if (type == null) {
                throw buildDeniedException(targetUserId, "数据权限业务类型不能为空", null);
            }
            if (target == null || targetUserId == null || targetUserId < MIN_VALID_ID) {
                throw buildDeniedException(targetUserId, "目标账号标识无效", null);
            }
            if (Boolean.TRUE.equals(target.getAdministratorFlag())) {
                return logResolved(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, targetUserId, List.of()));
            }
            if (permissions == null || permissions.getDataScopeItemList() == null) {
                throw buildDeniedException(targetUserId, "目标账号有效数据范围规则缺失", null);
            }

            // 仓库按主键独立解析；查询包含操作，不能沿用部门树和本人规则。
            if (DataScopeTypeEnum.isWarehouse(type.getValue())) {
                return logResolved(resolveWarehouses(targetUserId, type, permissions.getDataScopeItemList()));
            }
            // 按目标账号当下所属部门展开，绝不借用当前操作者的部门归属
            Long targetDepartmentId = validDepartmentId(target.getDepartmentId());
            // 使用有序去重集合汇总所有可访问部门标识
            Set<Long> departmentIds = new TreeSet<>();
            // 标记合并后的规则是否包含仅本人范围
            boolean self = false;

            for (UserPermission.ScopeRule rule : permissions.getDataScopeItemList()) {
                if (rule == null) {
                    throw buildDeniedException(targetUserId, "数据范围规则非法", null);
                }
                if (!type.getValue().equals(rule.getDataScopeType())) {
                    continue;
                }
                DataScopeViewTypeEnum view = resolveViewType(targetUserId, rule.getViewType());
                // 部门类业务不得夹带仓库规则；旧缓存未写仓库集合时仍可读取。
                if (view == DataScopeViewTypeEnum.CUSTOM_WAREHOUSES
                        || (rule.getWarehouseIds() != null && !rule.getWarehouseIds().isEmpty())) {
                    throw buildDeniedException(targetUserId, "非仓库业务不能配置指定仓库", null);
                }
                if (view == DataScopeViewTypeEnum.ALL) {
                    return logResolved(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, targetUserId, List.of()));
                } else if (view == DataScopeViewTypeEnum.ME) {
                    self = true;
                } else if (view == DataScopeViewTypeEnum.DEPARTMENT) {
                    if (targetDepartmentId != null) {
                        departmentIds.add(targetDepartmentId);
                    }
                } else if (view == DataScopeViewTypeEnum.DEPARTMENT_AND_SUB) {
                    if (targetDepartmentId != null) {
                        // 实时展开目标账号所属部门及全部下级子部门
                        List<Long> descendants = departmentService.listDescendantDepartmentIds(targetDepartmentId);
                        if (descendants == null) {
                            throw buildDeniedException(targetUserId, "部门树展开结果为空", null);
                        }
                        for (Long deptId : descendants) {
                            if (deptId != null && deptId >= MIN_VALID_ID) {
                                departmentIds.add(deptId);
                            }
                        }
                    }
                } else if (view == DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS) {
                    if (rule.getDepartmentIds() == null || rule.getDepartmentIds().isEmpty()
                            || rule.getDepartmentIds().stream().anyMatch(id -> id == null || id < MIN_VALID_ID)) {
                        throw buildDeniedException(targetUserId, "指定部门范围不能为空", null);
                    }
                    departmentIds.addAll(rule.getDepartmentIds());
                }
            }

            // 本人与部门并存时保留组合范围，防止部门权限吞掉本人权限
            if (self && !departmentIds.isEmpty()) {
                return logResolved(new ResolvedDataScope(
                        ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, targetUserId, List.copyOf(departmentIds)));
            }
            if (!departmentIds.isEmpty()) {
                return logResolved(new ResolvedDataScope(
                        ResolvedDataScope.Kind.DEPARTMENTS, targetUserId, List.copyOf(departmentIds)));
            }
            if (self) {
                return logResolved(new ResolvedDataScope(
                        ResolvedDataScope.Kind.SELF, targetUserId, List.of(), targetDepartmentId));
            }
            return logResolved(new ResolvedDataScope(ResolvedDataScope.Kind.NONE, targetUserId, List.of()));
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw buildDeniedException(targetUserId, "数据权限解析失败", exception);
        }
    }

    /**
     * 解析指定仓库。执行流程：筛选同业务规则，查询额外包含操作 -> 全部优先，否则合并指定主键 -> 缺项无权。
     * @param userId 目标员工
     * @param type 查询或操作
     * @param rules 合并后的授权
     * @return 仓库专属范围；错误类型拒绝解析
     */
    private ResolvedDataScope resolveWarehouses(Long userId, DataScopeTypeEnum type, List<UserPermission.ScopeRule> rules) {
        // 保持顺序稳定，避免角色和个人重复授权导致预览差异。
        Set<Long> ids = new TreeSet<>();
        for (UserPermission.ScopeRule rule : rules) {
            if (!type.equalsValue(rule.getDataScopeType())
                    && !(type == DataScopeTypeEnum.WAREHOUSE_QUERY
                    && DataScopeTypeEnum.WAREHOUSE_OPERATE.equalsValue(rule.getDataScopeType()))) {
                continue;
            }
            // 仓库不接受部门集合。
            if (rule.getDepartmentIds() != null && !rule.getDepartmentIds().isEmpty()) {
                throw buildDeniedException(userId, "仓库范围不能配置部门", null);
            }
            // 旧授权没有仓库集合，不能据此推导全量权限。
            List<Long> warehouses = rule.getWarehouseIds();
            if (DataScopeViewTypeEnum.ALL.equalsValue(rule.getViewType()) && (warehouses == null || warehouses.isEmpty())) {
                return new ResolvedDataScope(ResolvedDataScope.Kind.ALL, userId, List.of());
            }
            if (!DataScopeViewTypeEnum.CUSTOM_WAREHOUSES.equalsValue(rule.getViewType())
                    || warehouses == null || warehouses.isEmpty() || warehouses.stream().anyMatch(id -> id == null || id < MIN_VALID_ID)) {
                throw buildDeniedException(userId, "指定仓库配置无效", null);
            }
            // 不展开子仓，库位跟随所属仓库。
            ids.addAll(warehouses);
        }
        // 只有明确授权的主键才可进入仓库条件。
        return ids.isEmpty() ? new ResolvedDataScope(ResolvedDataScope.Kind.NONE, userId, List.of())
                : new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, userId, List.of(), null, List.copyOf(ids));
    }

    /**
     * 将已展开的数据权限范围转换为配置预览使用的有效权限集合条目。
     *
     * 执行流程：步骤一 -> 校验业务类型与范围对象非空 ->
     * 步骤二 -> ALL 单列 viewType=10；SELF_OR_DEPARTMENTS 拆为 viewType=0 与 viewType=3 两项；
     * SELF 单列 viewType=0；DEPARTMENTS 单列 viewType=3；WAREHOUSES 单列 viewType=4；NONE 返回空列表。
     *
     * @param type  数据范围业务类型枚举
     * @param scope 已按目标账号展开的数据权限范围
     * @return 有效权限集合展示用范围条目列表
     */
    public List<UserPermission.ScopeRule> toEffectiveScopeRules(DataScopeTypeEnum type, ResolvedDataScope scope) {
        if (type == null || scope == null) {
            return List.of();
        }
        // 全范围时仅单列 viewType=10，非指定部门项对外统一返回空部门列表
        if (ResolvedDataScope.Kind.ALL == scope.kind()) {
            return List.of(new UserPermission.ScopeRule(
                    type.getValue(), DataScopeViewTypeEnum.ALL.getValue(), new ArrayList<>()));
        }
        // 仓库预览使用解析后的并集，不能将其填入部门选择。
        if (scope.kind() == ResolvedDataScope.Kind.WAREHOUSES) {
            return List.of(new UserPermission.ScopeRule(type.getValue(),
                    DataScopeViewTypeEnum.CUSTOM_WAREHOUSES.getValue(), List.of(), scope.warehouseIds()));
        }
        List<UserPermission.ScopeRule> rules = new ArrayList<>(2);
        if (ResolvedDataScope.Kind.SELF == scope.kind()
                || ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS == scope.kind()) {
            rules.add(new UserPermission.ScopeRule(
                    type.getValue(), DataScopeViewTypeEnum.ME.getValue(), new ArrayList<>()));
        }
        if ((ResolvedDataScope.Kind.DEPARTMENTS == scope.kind()
                || ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS == scope.kind())
                && !scope.departmentIds().isEmpty()) {
            rules.add(new UserPermission.ScopeRule(
                    type.getValue(),
                    DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.getValue(),
                    new ArrayList<>(scope.departmentIds())
            ));
        }
        return rules;
    }

    /**
     * 读取当前请求对应的数据库可信管理端账号。
     *
     * 执行流程：步骤一 -> 校验当前请求用户标识有效 ->
     * 步骤二 -> 查询数据库账号并验证存在且启用后返回。
     *
     * @return 数据库中存在且启用的当前管理端账号实体
     */
    public UserEntity requireAdmin() {
        Long requestUserId = RequestUtil.getRequestUserId();
        if (requestUserId == null || requestUserId < MIN_VALID_ID) {
            throw buildDeniedException(requestUserId, "当前登录身份无效", null);
        }
        UserEntity user = userService.getOne(Wrappers.lambdaQuery(UserEntity.class)
                .eq(UserEntity::getId, requestUserId));
        if (user == null || !Boolean.FALSE.equals(user.getDisabledFlag())) {
            throw buildDeniedException(requestUserId, "当前账户不存在或已禁用", null);
        }
        return user;
    }

    /**
     * 规范化所属部门标识，非正数按无部门归属处理。
     *
     * 执行流程：步骤一 -> 部门主键大于等于最小有效值时返回原值，否则返回 null。
     *
     * @param departmentId 原始部门标识
     * @return 有效部门标识或 {@code null}
     */
    private Long validDepartmentId(Long departmentId) {
        return departmentId != null && departmentId >= MIN_VALID_ID ? departmentId : null;
    }

    /**
     * 按持久化编码查找对应的数据可见范围枚举。
     *
     * 执行流程：步骤一 -> 遍历枚举匹配编码 -> 未匹配时抛出无权限异常。
     *
     * @param targetUserId  目标账号主键
     * @param viewTypeValue 可见范围编码
     * @return 匹配的可见范围枚举
     */
    private DataScopeViewTypeEnum resolveViewType(Long targetUserId, Integer viewTypeValue) {
        for (DataScopeViewTypeEnum candidateViewType : DataScopeViewTypeEnum.values()) {
            if (candidateViewType.getValue().equals(viewTypeValue)) {
                return candidateViewType;
            }
        }
        throw buildDeniedException(targetUserId, "数据范围配置非法", null);
    }

    /**
     * 记录数据权限解析结果日志并返回范围对象。
     *
     * 执行流程：步骤一 -> 按统一格式打印解析结果类型日志 -> 步骤二 -> 返回原范围对象。
     *
     * @param resolvedDataScope 已解析范围对象
     * @return 原范围对象
     */
    private ResolvedDataScope logResolved(ResolvedDataScope resolvedDataScope) {
        log.info("数据权限 - 解析完成, kind: {}", resolvedDataScope.kind());
        return resolvedDataScope;
    }

    /**
     * 构造数据权限拒绝访问异常并记录错误日志。
     *
     * 执行流程：步骤一 -> 创建 NO_PERMISSION 异常并挂接可选根因 ->
     * 步骤二 -> 记录错误日志后返回异常实例。
     *
     * @param targetUserId 目标账号主键
     * @param message      拒绝原因说明
     * @param cause        底层异常，可为空
     * @return 业务无权限异常
     */
    private BusinessException buildDeniedException(Long targetUserId, String message, Throwable cause) {
        BusinessException deniedException = new BusinessException(UserErrorCode.NO_PERMISSION, message);
        if (cause != null) {
            deniedException.initCause(cause);
        }
        log.error("数据权限 - 拒绝访问, userId: {}", targetUserId, deniedException);
        return deniedException;
    }
}
