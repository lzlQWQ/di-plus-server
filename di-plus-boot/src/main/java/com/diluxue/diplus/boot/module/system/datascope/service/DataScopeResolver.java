package com.diluxue.diplus.boot.module.system.datascope.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleDataScopeEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.UserRoleEntity;
import com.diluxue.diplus.boot.module.system.role.service.RoleDataScopeService;
import com.diluxue.diplus.boot.module.system.role.service.RoleService;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 当前登录用户的数据权限范围解析服务（基于部门模型）。
 *
 * @author lzl
 * @since 2026/12/18
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataScopeResolver {

    private static final long MIN_VALID_ID = 1L;

    private final UserService userService;
    private final UserRoleService userRoleService;
    private final RoleDataScopeService roleDataScopeService;
    private final RoleService roleService;
    private final DepartmentService departmentService;

    /**
     * 解析当前登录用户在指定业务类型下的数据权限范围。
     */
    public ResolvedDataScope resolve(DataScopeTypeEnum dataScopeTypeEnum) {
        Long currentUserId = RequestUtil.getRequestUserId();
        log.info("#数据权限 - #开始解析, #dataScopeType: {}", dataScopeTypeEnum);
        try {
            if (dataScopeTypeEnum == null) {
                throw buildDeniedException(currentUserId, "数据权限业务类型不能为空", null);
            }
            if (currentUserId == null || currentUserId < MIN_VALID_ID) {
                throw buildDeniedException(currentUserId, "当前登录身份无效", null);
            }

            UserEntity currentUser = userService.getOne(Wrappers.lambdaQuery(UserEntity.class)
                    .select(UserEntity::getId, UserEntity::getAdministratorFlag,
                            UserEntity::getDisabledFlag, UserEntity::getDepartmentId)
                    .eq(UserEntity::getId, currentUserId)
                    .eq(UserEntity::getDisabledFlag, Boolean.FALSE));
            if (currentUser == null || !currentUserId.equals(currentUser.getId())
                    || !Boolean.FALSE.equals(currentUser.getDisabledFlag())) {
                throw buildDeniedException(currentUserId, "当前账户不存在或已禁用", null);
            }

            if (Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
                return logResolved(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, currentUserId, List.of()));
            }

            List<Long> activeRoleIds = loadActiveRoleIds(currentUserId);
            if (activeRoleIds.isEmpty()) {
                return logResolved(new ResolvedDataScope(
                        ResolvedDataScope.Kind.SELF, currentUserId, List.of(), validDepartmentId(currentUser.getDepartmentId())));
            }

            List<RoleDataScopeEntity> roleDataScopeList = roleDataScopeService.list(
                    Wrappers.lambdaQuery(RoleDataScopeEntity.class)
                            .select(RoleDataScopeEntity::getViewType, RoleDataScopeEntity::getDepartmentIds)
                            .eq(RoleDataScopeEntity::getDataScopeType, dataScopeTypeEnum.getValue())
                            .in(RoleDataScopeEntity::getRoleId, activeRoleIds));
            if (roleDataScopeList == null) {
                throw buildDeniedException(currentUserId, "角色数据范围读取结果为空", null);
            }
            if (roleDataScopeList.isEmpty()) {
                return logResolved(new ResolvedDataScope(
                        ResolvedDataScope.Kind.SELF, currentUserId, List.of(), validDepartmentId(currentUser.getDepartmentId())));
            }

            Set<Long> departmentIds = new LinkedHashSet<>();
            boolean self = false;
            Long userDepartmentId = validDepartmentId(currentUser.getDepartmentId());

            for (RoleDataScopeEntity scope : roleDataScopeList) {
                if (scope == null) {
                    throw buildDeniedException(currentUserId, "角色数据范围配置非法", null);
                }
                DataScopeViewTypeEnum view = resolveViewType(currentUserId, scope.getViewType());
                if (view == DataScopeViewTypeEnum.ALL) {
                    return logResolved(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, currentUserId, List.of()));
                } else if (view == DataScopeViewTypeEnum.DEPARTMENT) {
                    if (userDepartmentId != null) {
                        departmentIds.add(userDepartmentId);
                    }
                } else if (view == DataScopeViewTypeEnum.DEPARTMENT_AND_SUB) {
                    if (userDepartmentId != null) {
                        departmentIds.addAll(departmentService.listDescendantDepartmentIds(userDepartmentId));
                    }
                } else if (view == DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS) {
                    if (scope.getDepartmentIds() == null || scope.getDepartmentIds().isEmpty()
                            || scope.getDepartmentIds().stream().anyMatch(id -> id == null || id < MIN_VALID_ID)) {
                        throw buildDeniedException(currentUserId, "指定部门范围不能为空", null);
                    }
                    departmentIds.addAll(scope.getDepartmentIds());
                } else if (view == DataScopeViewTypeEnum.ME) {
                    self = true;
                }
            }

            if (!departmentIds.isEmpty()) {
                return logResolved(new ResolvedDataScope(
                        ResolvedDataScope.Kind.DEPARTMENTS, currentUserId, List.copyOf(departmentIds)));
            }
            if (self) {
                return logResolved(new ResolvedDataScope(
                        ResolvedDataScope.Kind.SELF, currentUserId, List.of(), userDepartmentId));
            }
            return logResolved(new ResolvedDataScope(ResolvedDataScope.Kind.NONE, currentUserId, List.of()));
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw buildDeniedException(currentUserId, "数据权限读取失败", exception);
        }
    }

    /**
     * 读取当前请求对应的数据库可信管理端账号。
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

    private Long validDepartmentId(Long departmentId) {
        return departmentId != null && departmentId >= MIN_VALID_ID ? departmentId : null;
    }

    private List<Long> loadActiveRoleIds(Long userId) {
        List<UserRoleEntity> userRoleList = userRoleService.list(Wrappers.lambdaQuery(UserRoleEntity.class)
                .select(UserRoleEntity::getRoleId)
                .eq(UserRoleEntity::getUserId, userId));
        if (userRoleList == null) {
            throw buildDeniedException(userId, "用户角色关系读取结果为空", null);
        }
        if (userRoleList.isEmpty()) {
            return List.of();
        }
        List<Long> candidateRoleIds = userRoleList.stream()
                .filter(Objects::nonNull)
                .map(UserRoleEntity::getRoleId)
                .filter(roleId -> roleId != null && roleId >= MIN_VALID_ID)
                .distinct()
                .toList();
        if (candidateRoleIds.isEmpty()) {
            return List.of();
        }
        List<RoleEntity> activeRoles = roleService.list(Wrappers.lambdaQuery(RoleEntity.class)
                .select(RoleEntity::getId)
                .in(RoleEntity::getId, candidateRoleIds));
        if (activeRoles == null) {
            throw buildDeniedException(userId, "有效角色读取结果为空", null);
        }
        return activeRoles.stream()
                .filter(Objects::nonNull)
                .map(RoleEntity::getId)
                .filter(roleId -> roleId != null && roleId >= MIN_VALID_ID)
                .distinct()
                .toList();
    }

    private DataScopeViewTypeEnum resolveViewType(Long currentUserId, Integer viewTypeValue) {
        for (DataScopeViewTypeEnum candidateViewType : DataScopeViewTypeEnum.values()) {
            if (candidateViewType.getValue().equals(viewTypeValue)) {
                return candidateViewType;
            }
        }
        throw buildDeniedException(currentUserId, "角色数据范围配置非法", null);
    }

    private ResolvedDataScope logResolved(ResolvedDataScope resolvedDataScope) {
        log.info("#数据权限 - #解析完成, #kind: {}", resolvedDataScope.kind());
        return resolvedDataScope;
    }

    private BusinessException buildDeniedException(Long currentUserId, String message, Throwable cause) {
        BusinessException deniedException = new BusinessException(UserErrorCode.NO_PERMISSION, message);
        if (cause != null) {
            deniedException.initCause(cause);
        }
        log.error("#数据权限 - #拒绝访问, #userId: {}", currentUserId, deniedException);
        return deniedException;
    }
}
