package com.diluxue.diplus.boot.module.system.role.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDataScopeDao;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleDataScopeUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleDataScopeEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.UserRoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleDataScopeVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleDataScopeService;
import com.diluxue.diplus.boot.module.system.role.service.RoleService;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.google.common.collect.Lists;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.CollectionUtils;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 角色与数据范围关联领域服务实现（基于部门模型）。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
@Slf4j
public class RoleDataScopeServiceImpl extends ServiceImpl<RoleDataScopeDao, RoleDataScopeEntity> implements RoleDataScopeService {

    private static final long MIN_VALID_ID = 1L;

    @Resource
    @Lazy
    private DataScopeResolver dataScopeResolver;

    @Resource
    @Lazy
    private DepartmentService departmentService;

    @Resource
    @Lazy
    private UserRoleService userRoleService;

    @Resource
    @Lazy
    private UserService userService;

    @Resource
    @Lazy
    private RoleService roleService;

    @Resource
    private SessionRevocationService sessionRevocationService;

    @Override
    public List<RoleDataScopeVO> getRoleDataScopeList(Long roleId) {
        log.info("#角色数据范围 - #查询配置列表, #roleId: {}", roleId);
        dataScopeResolver.requireAdmin();
        List<RoleDataScopeEntity> roleDataScopeEntityList = super.getBaseMapper().listByRoleId(roleId);
        if (CollectionUtils.isEmpty(roleDataScopeEntityList)) {
            return Lists.newArrayList();
        }
        return BeanUtil.copyList(roleDataScopeEntityList, RoleDataScopeVO.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String updateRoleDataScopeList(RoleDataScopeUpdateDTO roleDataScopeUpdateDTO) {
        Long roleId = roleDataScopeUpdateDTO.getRoleId();
        log.info("#角色数据范围 - #批量更新配置开始, #roleId: {}", roleId);
        dataScopeResolver.requireAdmin();
        RoleEntity targetRole = roleService.getById(roleId);
        if (targetRole == null) {
            throw new BusinessException("角色不存在");
        }
        if (roleDataScopeUpdateDTO.getDataScopeItemList() == null) {
            throw new BusinessException("缺少配置信息");
        }

        Set<Integer> configuredTypes = new HashSet<>();
        for (RoleDataScopeUpdateDTO.RoleUpdateDataScopeListFormItem item : roleDataScopeUpdateDTO.getDataScopeItemList()) {
            if (!isSupportedDataScopeType(item.getDataScopeType()) || !configuredTypes.add(item.getDataScopeType())) {
                throw new BusinessException("数据范围类型无效或重复");
            }
            if (DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.equalsValue(item.getViewType())) {
                if (item.getDepartmentIds() == null || item.getDepartmentIds().isEmpty()
                        || item.getDepartmentIds().stream().anyMatch(id -> id == null || id < MIN_VALID_ID)) {
                    throw new BusinessException("指定部门范围必须包含有效部门");
                }
                List<Long> normalizedIds = item.getDepartmentIds().stream().distinct().sorted().toList();
                for (Long deptId : normalizedIds) {
                    if (!departmentService.existsDepartment(deptId)) {
                        throw new BusinessException("指定部门不存在: " + deptId);
                    }
                }
                item.setDepartmentIds(normalizedIds);
            } else if (DataScopeViewTypeEnum.ME.equalsValue(item.getViewType())
                    || DataScopeViewTypeEnum.DEPARTMENT.equalsValue(item.getViewType())
                    || DataScopeViewTypeEnum.DEPARTMENT_AND_SUB.equalsValue(item.getViewType())
                    || DataScopeViewTypeEnum.ALL.equalsValue(item.getViewType())) {
                item.setDepartmentIds(List.of());
            } else {
                throw new BusinessException("可见范围配置无效");
            }
        }

        List<RoleDataScopeEntity> roleDataScopeEntityList = BeanUtil.copyList(
                roleDataScopeUpdateDTO.getDataScopeItemList(), RoleDataScopeEntity.class);
        roleDataScopeEntityList.forEach(entity -> entity.setRoleId(roleId));
        super.getBaseMapper().deleteByRoleId(roleId);
        if (!roleDataScopeEntityList.isEmpty()) {
            super.saveBatch(roleDataScopeEntityList);
        }
        revokeRoleSessions(roleId);
        log.info("#角色数据范围 - #批量更新配置完成, #roleId: {}", roleId);
        return null;
    }

    @Override
    public void deleteByRoleId(Long roleId) {
        if (roleId == null) {
            return;
        }
        log.info("#角色数据范围 - #按角色清理数据范围配置, #roleId: {}", roleId);
        super.getBaseMapper().deleteByRoleId(roleId);
    }

    private boolean isSupportedDataScopeType(Integer dataScopeType) {
        if (dataScopeType == null) {
            return false;
        }
        return Arrays.stream(DataScopeTypeEnum.values())
                .anyMatch(type -> type.getValue().equals(dataScopeType));
    }

    private void revokeRoleSessions(Long roleId) {
        List<Long> ids = userRoleService.list(
                        Wrappers.lambdaQuery(UserRoleEntity.class).eq(UserRoleEntity::getRoleId, roleId))
                .stream()
                .map(UserRoleEntity::getUserId)
                .distinct()
                .toList();
        List<UserEntity> users = ids.isEmpty() ? List.of() : userService.listByIds(ids);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            sessionRevocationService.revokeAll(users);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                sessionRevocationService.revokeAll(users);
            }
        });
    }
}
