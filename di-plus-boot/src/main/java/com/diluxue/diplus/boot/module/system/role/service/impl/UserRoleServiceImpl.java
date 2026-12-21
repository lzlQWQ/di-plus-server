package com.diluxue.diplus.boot.module.system.role.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.domain.dto.UserRoleUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.query.UserRoleQueryDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.UserRoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleSelectedVO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleVO;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.google.common.collect.Lists;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 角色与员工成员关联领域服务实现。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
@Service
public class UserRoleServiceImpl extends ServiceImpl<UserRoleDao, UserRoleEntity> implements UserRoleService {

    @Resource
    @Lazy
    private DataScopeResolver dataScopeResolver;

    @Resource
    private SessionRevocationService sessionRevocationService;

    @Resource
    @Lazy
    private UserService userService;

    @Resource
    private RoleDao roleDao;

    @Resource
    private SnowflakeIdGenerator snowflakeIdGenerator;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchInsert(List<UserRoleEntity> userRoleList) {
        dataScopeResolver.requireAdmin();
        if (CollectionUtils.isEmpty(userRoleList)) {
            return;
        }
        log.info("#角色成员 - #批量建立角色关系开始, #size: {}", userRoleList.size());
        List<Long> distinctRoleIds = userRoleList.stream()
                .map(UserRoleEntity::getRoleId)
                .distinct()
                .toList();
        for (Long roleId : distinctRoleIds) {
            RoleEntity role = roleId == null || roleDao == null ? null : roleDao.selectById(roleId);
            if (roleId == null || (roleDao != null && role == null)) {
                throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "角色不存在");
            }
        }
        for (UserRoleEntity relation : userRoleList) {
            UserEntity account = userService.getById(relation.getUserId());
            if (account == null) {
                throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "用户不存在");
            }
        }
        userRoleList.stream()
                .filter(item -> item.getId() == null)
                .forEach(item -> item.setId(snowflakeIdGenerator.nextLongId()));
        super.baseMapper.insertOrRestoreBatch(userRoleList);
        List<Long> affectedUserIds = userRoleList.stream()
                .map(UserRoleEntity::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        affectedUserIds.forEach(this::clearPermission);
    }

    @Override
    public PageResult<UserVO> queryPage(UserRoleQueryDTO userRoleQueryDTO) {
        dataScopeResolver.requireAdmin();
        log.info("#角色成员 - #分页查询角色员工, #roleId: {}", userRoleQueryDTO.getRoleId());
        Page<UserVO> page = PageUtil.convert2PageQuery(userRoleQueryDTO);
        List<UserVO> rawUserList = super.baseMapper.selectUserRoleByName(page, userRoleQueryDTO);
        List<UserVO> userList = rawUserList == null
                ? List.of()
                : rawUserList.stream().filter(Objects::nonNull).collect(Collectors.toList());
        return PageUtil.convert2PageResult(page, userList, UserVO.class);
    }

    @Override
    public List<UserVO> getAllUserByRoleId(Long roleId) {
        dataScopeResolver.requireAdmin();
        log.info("#角色成员 - #查询角色全量员工, #roleId: {}", roleId);
        return super.baseMapper.selectUserByRoleId(roleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String removeUserRole(Long userId, Long roleId) {
        dataScopeResolver.requireAdmin();
        if (userId == null || roleId == null) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR);
        }
        log.info("#角色成员 - #移除单个角色成员, #userId: {}", userId);
        super.baseMapper.deleteByUserIdRoleId(userId, roleId);
        clearPermission(userId);
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String batchRemoveUserRole(UserRoleUpdateDTO userRoleUpdateDTO) {
        dataScopeResolver.requireAdmin();
        Long roleId = userRoleUpdateDTO.getRoleId();
        log.info("#角色成员 - #批量移除角色成员, #roleId: {}", roleId);
        if (CollectionUtils.isEmpty(userRoleUpdateDTO.getUserIdList())) {
            return null;
        }
        super.baseMapper.batchDeleteUserRole(roleId, userRoleUpdateDTO.getUserIdList());
        userRoleUpdateDTO.getUserIdList().forEach(this::clearPermission);
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String batchAddUserRole(UserRoleUpdateDTO userRoleUpdateDTO) {
        dataScopeResolver.requireAdmin();
        Long roleId = userRoleUpdateDTO.getRoleId();
        if (roleId == null || (roleDao != null && roleDao.selectById(roleId) == null)) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "角色不存在");
        }
        log.info("#角色成员 - #批量添加角色成员, #roleId: {}", roleId);
        Set<Long> selectedUserIdList = userRoleUpdateDTO.getUserIdList();
        if (CollectionUtils.isEmpty(selectedUserIdList)) {
            return null;
        }
        Set<Long> dbUserIdList = super.baseMapper.selectUserIdByRoleIdList(Lists.newArrayList(roleId));
        Set<Long> addUserIdList = selectedUserIdList.stream()
                .filter(id -> dbUserIdList == null || !dbUserIdList.contains(id))
                .collect(Collectors.toSet());
        if (CollectionUtils.isNotEmpty(addUserIdList)) {
            List<UserRoleEntity> userRoleList = addUserIdList.stream()
                    .map(userId -> new UserRoleEntity(roleId, userId))
                    .collect(Collectors.toList());
            this.batchInsert(userRoleList);
        }
        return null;
    }

    @Override
    public List<RoleSelectedVO> getRoleInfoListByUserId(Long userId) {
        dataScopeResolver.requireAdmin();
        log.info("#角色成员 - #查询员工已选角色列表, #userId: {}", userId);
        List<Long> roleIds = super.baseMapper.selectRoleIdByUserId(userId);
        List<RoleEntity> roleList = roleDao.selectList(Wrappers.lambdaQuery(RoleEntity.class));
        List<RoleSelectedVO> result = BeanUtil.copyList(roleList, RoleSelectedVO.class);
        result.forEach(item -> item.setSelected(roleIds != null && roleIds.contains(item.getId())));
        return result;
    }

    @Override
    public List<RoleVO> getRoleIdList(Long userId) {
        return super.baseMapper.selectRoleByUserId(userId);
    }

    private void clearPermission(Long id) {
        if (id == null) {
            return;
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    revokeUserIfPresent(id);
                }
            });
        } else {
            revokeUserIfPresent(id);
        }
    }

    private void revokeUserIfPresent(Long userId) {
        UserEntity user = userService.getById(userId);
        if (user != null) {
            sessionRevocationService.revokeAuthorization(List.of(user));
        }
    }
}
