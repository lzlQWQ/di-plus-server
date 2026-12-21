package com.diluxue.diplus.boot.module.system.role.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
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

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String deleteRole(Long roleId) {
        log.info("#角色管理 - #删除角色开始, #roleId: {}", roleId);
        dataScopeResolver.requireAdmin();
        RoleEntity roleEntity = super.baseMapper.selectById(roleId);
        if (roleEntity == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST);
        }
        Integer exists = userRoleDao.existsByRoleId(roleId);
        if (exists != null) {
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "该角色下存在员工，无法删除");
        }
        super.baseMapper.deleteById(roleId);
        roleMenuDao.deleteByRoleId(roleId);
        userRoleDao.deleteByRoleId(roleId);
        roleDataScopeService.deleteByRoleId(roleId);
        log.info("#角色管理 - #删除角色完成, #roleId: {}", roleId);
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
