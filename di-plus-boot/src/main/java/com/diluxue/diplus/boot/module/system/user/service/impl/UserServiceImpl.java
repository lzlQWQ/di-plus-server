package com.diluxue.diplus.boot.module.system.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.VerificationUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.audit.web.AccountOperationAudit;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityPasswordService;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.position.domain.entity.PositionEntity;
import com.diluxue.diplus.boot.module.system.position.service.PositionService;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.domain.entity.UserRoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.UserRoleVO;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserAddDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserBatchUpdateDepartmentDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateAvatarDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateCenterDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdatePasswordDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.query.UserQueryDTO;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.user.service.AccountIdentityConflict;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.google.common.collect.Lists;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 员工与用户账号领域服务实现。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserDao, UserEntity> implements UserService {

    @Resource
    private UserRoleDao userRoleDao;

    @Resource
    @Lazy
    private UserRoleService userRoleService;

    @Resource
    @Lazy
    private DepartmentService departmentService;

    @Resource
    @Lazy
    private PositionService positionService;

    @Resource
    private SecurityPasswordService securityPasswordService;

    @Resource
    private SessionRevocationService sessionRevocationService;

    @Resource
    private SnowflakeIdGenerator snowflakeIdGenerator;

    @Override
    public String revokeSessions(Long id) {
        UserEntity account = super.baseMapper.getAccountIncludingDeleted(id);
        if (account == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "账号不存在");
        }
        sessionRevocationService.revokeAll(List.of(account));
        return null;
    }

    @Override
    public UserVO queryDetail(Long userId) {
        UserVO vo = super.baseMapper.getUserById(userId);
        if (vo == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "账号不存在");
        }
        fillRolesAndPositions(List.of(vo));
        return vo;
    }

    @Override
    public UserEntity getById(Long userId) {
        if (userId == null) {
            return null;
        }
        return super.baseMapper.selectById(userId);
    }

    @Override
    public PageResult<UserVO> queryPage(UserQueryDTO queryDTO) {
        queryDTO.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        if (queryDTO.getDepartmentId() != null) {
            List<Long> descendantIds = departmentService.listDescendantDepartmentIds(queryDTO.getDepartmentId());
            if (descendantIds.isEmpty()) {
                return PageUtil.convert2PageResult(PageUtil.convert2PageQuery(queryDTO), List.of());
            }
            queryDTO.setDepartmentIdList(descendantIds);
        } else {
            queryDTO.setDepartmentIdList(null);
        }
        Page<?> page = PageUtil.convert2PageQuery(queryDTO);
        List<UserVO> list = super.baseMapper.queryPage(page, queryDTO);
        if (CollectionUtils.isNotEmpty(list)) {
            fillRolesAndPositions(list);
        }
        return PageUtil.convert2PageResult(page, list);
    }

    @Override
    public List<SelectOptionVO> queryOptions() {
        List<UserVO> users = super.baseMapper.queryOptions(DeletedEnum.NOT_DELETED.getValue());
        if (CollectionUtils.isEmpty(users)) {
            return List.of();
        }
        return users.stream()
                .map(u -> {
                    String dept = StringUtils.isBlank(u.getDepartmentName()) ? "" : "（" + u.getDepartmentName() + "）";
                    return new SelectOptionVO(u.getId(), u.getRealName() + dept);
                })
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String addUser(UserAddDTO userAddDTO) {
        if (StringUtils.isNotBlank(userAddDTO.getPhone()) && !userAddDTO.getPhone().matches(VerificationUtil.PHONE_REGEXP)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "手机号格式不正确");
        }
        requireDepartmentExists(userAddDTO.getDepartmentId());
        UserEntity existingUsername = super.baseMapper.getByUsername(userAddDTO.getUsername(), DeletedEnum.NOT_DELETED.getValue());
        if (existingUsername != null) {
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "登录名重复");
        }
        UserEntity existingPhone = super.baseMapper.getByPhone(userAddDTO.getPhone(), DeletedEnum.NOT_DELETED.getValue());
        if (existingPhone != null) {
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "手机号已存在");
        }
        if (StringUtils.isNotBlank(userAddDTO.getEmail())) {
            UserEntity existingEmail = super.baseMapper.getByEmail(userAddDTO.getEmail(), DeletedEnum.NOT_DELETED.getValue());
            if (existingEmail != null) {
                throw new BusinessException(UserErrorCode.ALREADY_EXIST, "邮箱已存在");
            }
        }

        UserEntity entity = BeanUtil.copy(userAddDTO, UserEntity.class);
        String rawPassword = securityPasswordService.randomPassword();
        String uid = UUID.randomUUID().toString().replace("-", "");
        entity.setUserUid(uid);
        entity.setPassword(SecurityPasswordService.getEncryptPwd(generateSaltPassword(rawPassword, uid)));
        entity.setActiveUsername(userAddDTO.getUsername());
        entity.setActivePhone(userAddDTO.getPhone());
        entity.setAdministratorFlag(Boolean.FALSE);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        try {
            super.baseMapper.insert(entity);
        } catch (DuplicateKeyException failure) {
            throw AccountIdentityConflict.translate(failure);
        }

        if (CollectionUtils.isNotEmpty(userAddDTO.getRoleIdList())) {
            List<UserRoleEntity> relations = userAddDTO.getRoleIdList().stream()
                    .filter(Objects::nonNull)
                    .distinct()
                    .map(roleId -> new UserRoleEntity(roleId, entity.getId()))
                    .collect(Collectors.toList());
            userRoleService.batchInsert(relations);
        }
        return rawPassword;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String updateUser(UserUpdateDTO userUpdateDTO) {
        Long userId = userUpdateDTO.getId();
        UserEntity existing = super.baseMapper.selectById(userId);
        if (existing == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "员工不存在");
        }
        requireDepartmentExists(userUpdateDTO.getDepartmentId());

        UserEntity byUsername = super.baseMapper.getByUsername(userUpdateDTO.getUsername(), DeletedEnum.NOT_DELETED.getValue());
        if (byUsername != null && !byUsername.getId().equals(userId)) {
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "登录名重复");
        }
        UserEntity byPhone = super.baseMapper.getByPhone(userUpdateDTO.getPhone(), DeletedEnum.NOT_DELETED.getValue());
        if (byPhone != null && !byPhone.getId().equals(userId)) {
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "手机号已存在");
        }
        if (StringUtils.isNotBlank(userUpdateDTO.getEmail())) {
            UserEntity byEmail = super.baseMapper.getByEmail(userUpdateDTO.getEmail(), DeletedEnum.NOT_DELETED.getValue());
            if (byEmail != null && !byEmail.getId().equals(userId)) {
                throw new BusinessException(UserErrorCode.ALREADY_EXIST, "邮箱已存在");
            }
        }

        UserEntity updateEntity = BeanUtil.copy(userUpdateDTO, UserEntity.class);
        updateEntity.setActiveUsername(userUpdateDTO.getUsername());
        updateEntity.setActivePhone(userUpdateDTO.getPhone());
        updateEntity.setAdministratorFlag(existing.getAdministratorFlag());

        try {
            super.baseMapper.updateById(updateEntity);
        } catch (DuplicateKeyException failure) {
            throw AccountIdentityConflict.translate(failure);
        }

        userRoleDao.deleteByUserId(userId);
        if (CollectionUtils.isNotEmpty(userUpdateDTO.getRoleIdList())) {
            List<UserRoleEntity> relations = userUpdateDTO.getRoleIdList().stream()
                    .filter(Objects::nonNull)
                    .distinct()
                    .map(roleId -> new UserRoleEntity(roleId, userId))
                    .collect(Collectors.toList());
            userRoleService.batchInsert(relations);
        }

        if (Boolean.TRUE.equals(userUpdateDTO.getDisabledFlag())) {
            revokeAfterCommit(List.of(existing));
        } else {
            clearCacheAfterCommit(existing);
        }
        return null;
    }

    @Override
    public String updateCenter(UserUpdateCenterDTO updateCenterForm) {
        UserEntity existing = super.baseMapper.selectById(updateCenterForm.getId());
        if (existing == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "员工不存在");
        }
        UserEntity updateEntity = BeanUtil.copy(updateCenterForm, UserEntity.class);
        if (StringUtils.isNotBlank(updateCenterForm.getPhone())) {
            UserEntity byPhone = super.baseMapper.getByPhone(updateCenterForm.getPhone(), DeletedEnum.NOT_DELETED.getValue());
            if (byPhone != null && !byPhone.getId().equals(existing.getId())) {
                throw new BusinessException(UserErrorCode.ALREADY_EXIST, "手机号已存在");
            }
            updateEntity.setActivePhone(updateCenterForm.getPhone());
        }
        try {
            super.baseMapper.updateById(updateEntity);
        } catch (DuplicateKeyException failure) {
            throw AccountIdentityConflict.translate(failure);
        }
        sessionRevocationService.clearCaches(existing);
        return null;
    }

    @Override
    public String updateAvatar(UserUpdateAvatarDTO userUpdateAvatarDTO) {
        UserEntity existing = super.baseMapper.selectById(userUpdateAvatarDTO.getId());
        if (existing == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "员工不存在");
        }
        UserEntity updateEntity = new UserEntity();
        updateEntity.setId(existing.getId());
        updateEntity.setAvatar(userUpdateAvatarDTO.getAvatar());
        super.baseMapper.updateById(updateEntity);
        sessionRevocationService.clearCaches(existing);
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String updateDisableFlag(Long userId) {
        UserEntity existing = super.baseMapper.selectById(userId);
        if (existing == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "员工不存在");
        }
        if (Boolean.TRUE.equals(existing.getAdministratorFlag())) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "超级管理员不可禁用");
        }
        boolean nextDisabled = !Boolean.TRUE.equals(existing.getDisabledFlag());
        super.baseMapper.updateDisableFlag(userId, nextDisabled);
        recordAccountOperation(List.of(new AccountOperationAudit.Target(userId, nextDisabled, false)), AccountOperationAudit.Result.COMMITTED);
        if (nextDisabled) {
            revokeAfterCommit(List.of(existing));
        } else {
            clearCacheAfterCommit(existing);
        }
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String batchUpdateDeleteFlag(List<Long> userIdList) {
        if (CollectionUtils.isEmpty(userIdList)) {
            return null;
        }
        List<Long> distinctIds = userIdList.stream().filter(Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            return null;
        }
        List<UserEntity> targets = super.baseMapper.selectBatchIds(distinctIds);
        if (targets.size() != distinctIds.size()) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "存在无效的员工ID");
        }
        for (UserEntity target : targets) {
            if (Boolean.TRUE.equals(target.getAdministratorFlag())) {
                throw new BusinessException(UserErrorCode.NO_PERMISSION, "超级管理员不可删除");
            }
        }
        Long operatorId = RequestUtil.getRequestUserId();
        super.baseMapper.deleteAccounts(distinctIds, operatorId, DateUtil.now());
        List<AccountOperationAudit.Target> auditTargets = targets.stream()
                .map(t -> new AccountOperationAudit.Target(t.getId(), Boolean.TRUE.equals(t.getDisabledFlag()), true))
                .toList();
        recordAccountOperation(auditTargets, AccountOperationAudit.Result.COMMITTED);
        revokeAfterCommit(targets);
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String batchUpdateDepartment(UserBatchUpdateDepartmentDTO dto) {
        requireDepartmentExists(dto.getDepartmentId());
        List<Long> distinctIds = dto.getUserIdList().stream().filter(Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            return null;
        }
        List<UserEntity> targets = super.baseMapper.selectBatchIds(distinctIds);
        if (targets.size() != distinctIds.size()) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "存在无效的员工ID");
        }
        LambdaUpdateWrapper<UserEntity> updateWrapper = Wrappers.lambdaUpdate(UserEntity.class)
                .set(UserEntity::getDepartmentId, dto.getDepartmentId())
                .in(UserEntity::getId, distinctIds);
        super.update(updateWrapper);
        targets.forEach(this::clearCacheAfterCommit);
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String updatePassword(RequestUser requestUser, UserUpdatePasswordDTO updatePasswordForm) {
        Long userId = updatePasswordForm.getId();
        UserEntity existing = super.baseMapper.selectById(userId);
        if (existing == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "员工不存在");
        }
        String oldSalted = generateSaltPassword(updatePasswordForm.getOldPassword(), existing.getUserUid());
        if (!SecurityPasswordService.matchesPwd(oldSalted, existing.getPassword())) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "原密码有误，请重新输入");
        }
        var complexityCheck = securityPasswordService.validatePasswordComplexity(updatePasswordForm.getNewPassword());
        if (!complexityCheck.getOk()) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, complexityCheck.getMsg());
        }
        String newEncrypt = SecurityPasswordService.getEncryptPwd(generateSaltPassword(updatePasswordForm.getNewPassword(), existing.getUserUid()));
        var repeatCheck = securityPasswordService.validatePasswordRepeatTimes(requestUser, updatePasswordForm.getNewPassword());
        if (!repeatCheck.getOk()) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, repeatCheck.getMsg());
        }
        super.baseMapper.updatePassword(userId, newEncrypt);
        securityPasswordService.saveUserChangePasswordLog(requestUser, newEncrypt, existing.getPassword());
        revokeAfterCommit(List.of(existing));
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String resetPassword(Long userId) {
        UserEntity existing = super.baseMapper.selectById(userId);
        if (existing == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "员工不存在");
        }
        String newRawPassword = securityPasswordService.randomPassword();
        String newEncrypt = SecurityPasswordService.getEncryptPwd(generateSaltPassword(newRawPassword, existing.getUserUid()));
        super.baseMapper.updatePassword(userId, newEncrypt);
        revokeAfterCommit(List.of(existing));
        return newRawPassword;
    }

    @Override
    public List<UserVO> queryAllUser(Boolean disabledFlag) {
        List<UserVO> list = super.baseMapper.selectUserByDisabledAndDeleted(disabledFlag, DeletedEnum.NOT_DELETED.getValue());
        if (CollectionUtils.isNotEmpty(list)) {
            fillRolesAndPositions(list);
        }
        return list;
    }

    @Override
    public UserEntity getByUsername(String username) {
        return super.baseMapper.getByUsername(username, DeletedEnum.NOT_DELETED.getValue());
    }

    @Override
    public UserEntity getByPhone(String phone) {
        return super.baseMapper.getByPhone(phone, DeletedEnum.NOT_DELETED.getValue());
    }

    @Override
    public String generateSaltPassword(String password, String userUid) {
        return password + "_" + userUid;
    }

    private void requireDepartmentExists(Long departmentId) {
        if (!departmentService.existsDepartment(departmentId)) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "所属部门不存在");
        }
    }

    private void fillRolesAndPositions(List<UserVO> list) {
        List<Long> userIds = list.stream().map(UserVO::getId).filter(Objects::nonNull).toList();
        if (!userIds.isEmpty()) {
            List<UserRoleVO> roleList = userRoleDao.selectRoleByUserIdList(userIds);
            Map<Long, List<UserRoleVO>> roleMap = roleList == null ? Map.of()
                    : roleList.stream().collect(Collectors.groupingBy(UserRoleVO::getUserId));
            for (UserVO vo : list) {
                List<UserRoleVO> userRoles = roleMap.getOrDefault(vo.getId(), Collections.emptyList());
                vo.setRoleIdList(userRoles.stream().map(UserRoleVO::getRoleId).toList());
                vo.setRoleNameList(userRoles.stream().map(UserRoleVO::getRoleName).toList());
            }
        }
        List<Long> positionIds = list.stream().map(UserVO::getPositionId).filter(Objects::nonNull).distinct().toList();
        if (!positionIds.isEmpty() && positionService != null) {
            List<PositionEntity> positions = positionService.listByIds(positionIds);
            Map<Long, String> positionMap = positions == null ? Map.of()
                    : positions.stream().collect(Collectors.toMap(PositionEntity::getId, PositionEntity::getPositionName, (a, b) -> a));
            list.forEach(vo -> vo.setPositionName(positionMap.get(vo.getPositionId())));
        }
    }

    private void revokeAfterCommit(List<UserEntity> targets) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sessionRevocationService.revokeAll(targets);
                }
            });
        } else {
            sessionRevocationService.revokeAll(targets);
        }
    }

    private void clearCacheAfterCommit(UserEntity target) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sessionRevocationService.clearCaches(target);
                }
            });
        } else {
            sessionRevocationService.clearCaches(target);
        }
    }

    private void recordAccountOperation(List<AccountOperationAudit.Target> targets, AccountOperationAudit.Result result) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            Object state = attrs.getRequest().getAttribute(AuditRequestState.ATTRIBUTE);
            if (state instanceof AuditRequestState audit) {
                audit.setAccountOperation(new AccountOperationAudit(targets, result));
            }
        }
    }
}
