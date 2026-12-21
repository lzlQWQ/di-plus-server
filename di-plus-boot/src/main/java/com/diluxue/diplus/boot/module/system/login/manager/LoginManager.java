package com.diluxue.diplus.boot.module.system.login.manager;

import com.diluxue.diplus.base.common.code.SystemErrorCode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.boot.constant.AdminCacheConst;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuVO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleMenuService;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 登录身份组装与权限缓存管理器。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Slf4j
@Service
public class LoginManager {

    private static final String PERMISSION_DELIMITER = ",";

    @Autowired(required = false)
    @Lazy
    private DepartmentService departmentService;

    @Autowired(required = false)
    private IFileStorageService fileStorageService;

    @Resource
    private UserService userService;

    @Resource
    private UserRoleService userRoleService;

    @Resource
    private RoleMenuService roleMenuService;

    @Cacheable(value = AdminCacheConst.Login.REQUEST_USER, key = "'admin:' + #requestUserId")
    public AdminRequestUser getRequestAdminUser(Long requestUserId) {
        if (requestUserId == null) {
            return null;
        }
        UserEntity userEntity = userService.getById(requestUserId);
        if (userEntity == null) {
            return null;
        }
        return this.loadLoginInfo(userEntity);
    }

    @CachePut(value = AdminCacheConst.Login.REQUEST_USER, key = "'admin:' + #userEntity.id")
    public AdminRequestUser loadLoginInfo(UserEntity userEntity) {
        AdminRequestUser requestAdminUser = BeanUtil.copy(userEntity, AdminRequestUser.class);
        requestAdminUser.setUserType(UserTypeEnum.ADMIN_USER);
        requestAdminUser.setAdministratorFlag(Boolean.TRUE.equals(userEntity.getAdministratorFlag()));
        if (userEntity.getDepartmentId() != null && departmentService != null) {
            DepartmentEntity department = departmentService.getById(userEntity.getDepartmentId());
            requestAdminUser.setDepartmentName(department == null ? null : department.getDepartmentName());
        } else {
            requestAdminUser.setDepartmentName(null);
        }
        String avatar = userEntity.getAvatar();
        if (StringUtils.isNotBlank(avatar)) {
            if (fileStorageService == null) {
                BusinessException exception = new BusinessException(SystemErrorCode.SYSTEM_ERROR, "文件存储尚未配置");
                log.error("#登录身份 - #解析头像文件存储未配置, #userId: {}", userEntity.getId(), exception);
                throw exception;
            }
            ResponseDTO<String> fileUrlResponse = fileStorageService.getFileUrl(avatar);
            if (BooleanUtils.isTrue(fileUrlResponse.getOk())) {
                requestAdminUser.setAvatar(fileUrlResponse.getData());
            }
        }
        return requestAdminUser;
    }

    @Cacheable(value = AdminCacheConst.Login.USER_PERMISSION, key = "'admin:' + #userId")
    public UserPermission getUserPermission(Long userId) {
        if (userId == null) {
            return null;
        }
        return this.loadUserPermission(userId);
    }

    @CachePut(value = AdminCacheConst.Login.USER_PERMISSION, key = "'admin:' + #userId")
    public UserPermission loadUserPermission(Long userId) {
        return this.resolveUserPermission(userId);
    }

    public UserPermission resolveUserPermission(Long userId) {
        UserPermission userPermission = new UserPermission();
        userPermission.setPermissionList(new ArrayList<>());
        userPermission.setRoleList(new ArrayList<>());
        List<RoleVO> roleList = userRoleService.getRoleIdList(userId);
        Set<String> roleCodeSet = roleList.stream().map(RoleVO::getRoleCode).collect(Collectors.toSet());
        userPermission.getRoleList().addAll(roleCodeSet);
        UserEntity userEntity = userService.lambdaQuery()
                .select(UserEntity::getAdministratorFlag)
                .eq(UserEntity::getId, userId)
                .one();
        if (userEntity == null) {
            return userPermission;
        }
        List<Long> roleIdList = roleList.stream().map(RoleVO::getId).collect(Collectors.toList());
        boolean validAdmin = Boolean.TRUE.equals(userEntity.getAdministratorFlag());
        List<MenuVO> menuAndPointsList = roleMenuService.getMenuList(roleIdList, validAdmin);
        Set<String> permissionSet = new HashSet<>();
        for (MenuVO menu : menuAndPointsList) {
            if (menu.getPermsType() == null) {
                continue;
            }
            String perms = menu.getApiPerms();
            if (StringUtils.isEmpty(perms)) {
                continue;
            }
            String[] split = perms.split(PERMISSION_DELIMITER);
            permissionSet.addAll(Arrays.asList(split));
        }
        userPermission.getPermissionList().addAll(permissionSet);
        return userPermission;
    }

    @CacheEvict(value = AdminCacheConst.Login.USER_PERMISSION, key = "'admin:' + #userId")
    public void clearUserPermission(Long userId) {
    }

    @CacheEvict(value = AdminCacheConst.Login.REQUEST_USER, key = "'admin:' + #userId")
    public void clearUserLoginInfo(Long userId) {
    }
}
