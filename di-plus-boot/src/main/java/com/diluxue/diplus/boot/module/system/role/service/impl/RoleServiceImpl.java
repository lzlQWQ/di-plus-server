package com.diluxue.diplus.boot.module.system.role.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.role.dao.RoleMenuDao;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleAddDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleDataScopeService;
import com.diluxue.diplus.boot.module.system.role.service.RoleFieldPermissionService;
import com.diluxue.diplus.boot.module.system.role.service.RoleService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 系统角色领域服务实现。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
@Service
public class RoleServiceImpl extends ServiceImpl<RoleDao, RoleEntity> implements RoleService {

    @Resource
    private RoleMenuDao roleMenuDao;

    @Resource
    private UserRoleDao userRoleDao;

    @Resource
    private SnowflakeIdGenerator snowflakeIdGenerator;

    @Resource
    @Lazy
    private DataScopeResolver dataScopeResolver;

    @Resource
    @Lazy
    private RoleDataScopeService roleDataScopeService;

    @Resource
    @Lazy
    private RoleFieldPermissionService roleFieldPermissionService;

    @Override
    public String addRole(RoleAddDTO roleAddDTO) {
        log.info("#角色管理 - #新增角色开始, #roleCode: {}", roleAddDTO.getRoleCode());
        dataScopeResolver.requireAdmin();
        RoleEntity existRoleEntity = super.baseMapper.getByRoleName(roleAddDTO.getRoleName());
        if (existRoleEntity != null) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "角色名称重复");
        }
        existRoleEntity = super.baseMapper.getByRoleCode(roleAddDTO.getRoleCode());
        if (existRoleEntity != null) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "角色编码重复，重复的角色为：" + existRoleEntity.getRoleName());
        }
        RoleEntity roleEntity = BeanUtil.copy(roleAddDTO, RoleEntity.class);
        roleEntity.setId(snowflakeIdGenerator.nextLongId());
        super.baseMapper.insertOrRestore(roleEntity);
        RoleEntity savedRole = super.baseMapper.getByRoleCode(roleAddDTO.getRoleCode());
        log.info("#角色管理 - #新增角色完成, #roleId: {}", savedRole.getId());
        return String.valueOf(savedRole.getId());
    }

    /**
     * 在同一事务内锁定目标角色、复核无有效成员并级联撤销菜单、范围、成员与字段授权关系。
     *
     * <p>执行流程：步骤一 -> 校验平台管理员身份并按主键行锁锁定未删除角色 ->
     * 步骤二 -> 锁后重查该角色有效成员，仍有成员时拒绝删除 ->
     * 步骤三 -> 锁后首次写入前复核当前会话 ->
     * 步骤四 -> 带未删除前置条件逻辑删除角色并核对影响行数，随后清理菜单、成员、数据范围及字段授权关系。</p>
     *
     * @param roleId 目标角色主键标识
     * @return 固定返回 {@code null}，沿用既有接口契约
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String deleteRole(Long roleId) {
        log.info("角色管理 - 删除角色开始, roleId: {}", roleId);
        // 核实当前操作者真实账号存在且启用
        UserEntity operator = dataScopeResolver.requireAdmin();
        // 按主键加行锁锁定未删除角色，与并发成员分配和授权保存互斥串行
        RoleEntity roleEntity = super.baseMapper.lockById(roleId);
        if (roleEntity == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "角色不存在");
            log.error("角色管理 - 待删除角色不存在, roleId: {}", roleId, exception);
            throw exception;
        }
        // 在角色锁内重新核实全部有效成员，仍有成员时拒绝删除
        Integer exists = userRoleDao.existsByRoleId(roleId);
        if (exists != null) {
            BusinessException exception = new BusinessException(UserErrorCode.ALREADY_EXIST, "该角色下存在员工，无法删除");
            log.error("角色管理 - 角色仍存在有效成员拒绝删除, roleId: {}", roleId, exception);
            throw exception;
        }
        // 锁后首次写入前复核当前会话令牌与代次
        RequestUtil.verifyCurrentSession();
        // 提取当前操作人主键用于审计列更新
        Long operatorId = operator == null || operator.getId() == null ? 0L : operator.getId();
        // 逻辑删除角色并核对受影响行数，未删除前提由 MyBatis-Plus 全局逻辑删除配置自动附加
        int deleted = super.baseMapper.update(null, Wrappers.lambdaUpdate(RoleEntity.class)
                .set(RoleEntity::getDeleted, DeletedEnum.DELETED.getValue())
                .set(RoleEntity::getUpdateBy, operatorId)
                .set(RoleEntity::getUpdateTime, DateUtil.now())
                .eq(RoleEntity::getId, roleId));
        if (deleted != 1) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "角色不存在或已被删除");
            log.error("角色管理 - 删除角色受影响行数异常, roleId: {}", roleId, exception);
            throw exception;
        }
        // 同事务清理角色的菜单、成员、数据范围及字段权限关系；同编码重建时不会带回原字段授权
        roleMenuDao.deleteByRoleId(roleId);
        userRoleDao.deleteByRoleId(roleId);
        roleDataScopeService.deleteByRoleId(roleId);
        roleFieldPermissionService.revokeByRole(roleId);
        log.info("角色管理 - 删除角色完成, roleId: {}", roleId);
        return null;
    }

    @Override
    public String updateRole(RoleUpdateDTO roleUpdateDTO) {
        Long roleId = roleUpdateDTO.getId();
        log.info("#角色管理 - #更新角色开始, #roleId: {}", roleId);
        dataScopeResolver.requireAdmin();
        RoleEntity original = super.baseMapper.selectById(roleId);
        if (original == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST);
        }
        RoleEntity existRoleEntity = super.baseMapper.getByRoleName(roleUpdateDTO.getRoleName());
        if (existRoleEntity != null && !existRoleEntity.getId().equals(roleId)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "角色名称重复");
        }
        existRoleEntity = super.baseMapper.getByRoleCode(roleUpdateDTO.getRoleCode());
        if (existRoleEntity != null && !existRoleEntity.getId().equals(roleId)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "角色编码重复，重复的角色为：" + existRoleEntity.getRoleName());
        }
        RoleEntity roleEntity = BeanUtil.copy(roleUpdateDTO, RoleEntity.class);
        super.baseMapper.updateById(roleEntity);
        log.info("#角色管理 - #更新角色完成, #roleId: {}", roleId);
        return null;
    }

    @Override
    public RoleVO getRoleById(Long roleId) {
        log.info("#角色管理 - #查询角色详情, #roleId: {}", roleId);
        dataScopeResolver.requireAdmin();
        RoleEntity roleEntity = super.baseMapper.selectById(roleId);
        if (roleEntity == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST);
        }
        return BeanUtil.copy(roleEntity, RoleVO.class);
    }

    @Override
    public List<RoleVO> getAllRole() {
        UserEntity operator = dataScopeResolver.requireAdmin();
        Long operatorId = operator == null ? null : operator.getId();
        log.info("#角色管理 - #查询全部角色列表, #operatorId: {}", operatorId);
        List<RoleEntity> roleEntityList = super.baseMapper.selectList(Wrappers.lambdaQuery(RoleEntity.class));
        return BeanUtil.copyList(roleEntityList, RoleVO.class);
    }
}
