package com.diluxue.diplus.boot.module.system.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.util.VerificationUtil;
import com.diluxue.diplus.base.module.support.audit.web.AccountOperationAudit;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityPasswordService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.position.domain.entity.PositionEntity;
import com.diluxue.diplus.boot.module.system.position.service.PositionService;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.domain.entity.UserRoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.UserRoleVO;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao;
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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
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

    /** 用户管理字段权限资源标识。 */
    private static final String SYSTEM_USER_RESOURCE = "systemUser";

    /** 受控业务字段标识：员工姓名。 */
    private static final String FIELD_REAL_NAME = "realName";

    /** 受控业务字段标识：所属部门。 */
    private static final String FIELD_DEPARTMENT_ID = "departmentId";

    /** 受控业务字段标识：启用/禁用状态。 */
    private static final String FIELD_DISABLED_FLAG = "disabledFlag";

    /** 受控业务字段与输入属性标识：角色主键列表。 */
    private static final String FIELD_ROLE_ID_LIST = "roleIdList";

    @Resource
    @Lazy
    private DataScopeResolver dataScopeResolver;

    @Resource
    @Lazy
    private DataScopeOperations dataScopeOperations;

    @Resource
    private FieldAccess fieldAccess;

    @Resource
    private UserRoleDao userRoleDao;

    @Resource
    private UserDirectPermissionDao userDirectPermissionDao;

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

    /**
     * 对管理范围内的指定账号（含已逻辑删除账号）重试执行全端会话注销与缓存清理。
     *
     * 执行流程：步骤一 -> 解析当前操作者的 USER 数据范围 ->
     * 步骤二 -> 按范围读取含已删除状态的账号快照，越界或不存在时抛 DATA_NOT_EXIST ->
     * 步骤三 -> 调用 sessionRevocationService.revokeAll 执行全端注销与换代清缓存。
     *
     * @param id 目标账号主键标识
     * @return 固定返回 {@code null}
     */
    @Override
    public String revokeSessions(Long id) {
        // 解析用户管理数据权限范围，即使账号已删除仍按其保留归属限定重试权限
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        UserEntity account = super.baseMapper.getAccountIncludingDeleted(id, dataScope);
        if (account == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "账号不存在");
            log.error("员工管理 - 重试注销会话目标不存在或越界, userId: {}", id, exception);
            throw exception;
        }
        // 同步重试全端注销与换代清缓存，仍存在失败时由会话服务抛出 30039 与失败清单
        sessionRevocationService.revokeAll(List.of(account));
        return null;
    }

    /**
     * 按用户管理数据范围查询单个未删除员工详情并补充角色与职务名称。
     *
     * 执行流程：步骤一 -> 解析当前操作者的 USER 数据范围 ->
     * 步骤二 -> 按主键与范围查询员工视图，不存在或越界时抛 DATA_NOT_EXIST ->
     * 步骤三 -> 仅针对命中员工补充角色与职务名称后返回。
     *
     * @param userId 目标员工主键标识
     * @return 员工详情视图（无查看权字段在输出序列化时省略）
     */
    @Override
    public UserVO queryDetail(Long userId) {
        // 解析用户管理数据权限范围，限制仅可查看范围内员工详情
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        UserVO vo = super.baseMapper.getUserById(userId, dataScope);
        if (vo == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "账号不存在");
            log.error("员工管理 - 查询员工详情不存在或越界, userId: {}", userId, exception);
            throw exception;
        }
        // 仅对命中的范围内员工补充角色和职务展示关联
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

    /**
     * 按用户管理数据范围分页查询员工列表，保留五项关键词检索、部门子树展开及原有排序，仅补命中员工关联。
     *
     * 执行流程：步骤一 -> 解析当前操作者的 USER 数据范围并固定未删除条件 ->
     * 步骤二 -> 传入部门筛选时展开本部门及下级子部门，无有效部门直接返回空分页 ->
     * 步骤三 -> 传范围参数执行分页查询（列表与总数共用条件） ->
     * 步骤四 -> 对命中结果补充角色与职务名称并封装统一分页返回。
     *
     * @param queryDTO 员工分页筛选条件
     * @return 范围内的员工分页结果
     */
    @Override
    public PageResult<UserVO> queryPage(UserQueryDTO queryDTO) {
        // 解析用户管理数据权限范围，使列表与分页总数共用同一范围约束
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        queryDTO.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        if (queryDTO.getDepartmentId() != null) {
            // 按筛选部门展开本部门及全部下级子部门，无有效部门时直接返回空页
            List<Long> descendantIds = departmentService.listDescendantDepartmentIds(queryDTO.getDepartmentId());
            if (descendantIds.isEmpty()) {
                return PageUtil.convert2PageResult(PageUtil.convert2PageQuery(queryDTO), List.of());
            }
            queryDTO.setDepartmentIdList(descendantIds);
        } else {
            queryDTO.setDepartmentIdList(null);
        }
        // 转换分页参数并执行带 USER 范围的分页查询（隐藏字段仍参与关键词匹配）
        Page<?> page = PageUtil.convert2PageQuery(queryDTO);
        List<UserVO> list = super.baseMapper.queryPage(page, queryDTO, dataScope);
        if (CollectionUtils.isNotEmpty(list)) {
            // 仅针对当前页命中员工补充角色与职务关联
            fillRolesAndPositions(list);
        }
        return PageUtil.convert2PageResult(page, list);
    }

    /**
     * 按用户管理数据范围查询员工下拉选项，仅拼接当前请求可见的姓名与所属部门，无可用文字时回退员工主键。
     *
     * 执行流程：步骤一 -> 解析当前操作者的 USER 数据范围并查询最小字段集 ->
     * 步骤二 -> 空结果返回空列表 ->
     * 步骤三 -> 检查当前请求对 realName 与 departmentId 的查看权限，逐条仅拼接可见文字组装 SelectOptionVO。
     *
     * @return 受范围与字段查看权约束的员工下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions() {
        // 解析用户管理数据权限范围，仅返回范围内的可选员工
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        List<UserVO> users = super.baseMapper.queryOptions(DeletedEnum.NOT_DELETED.getValue(), dataScope);
        if (CollectionUtils.isEmpty(users)) {
            return List.of();
        }
        // 在组装拼接标签前先按当前请求权限判定姓名与所属部门是否可见
        boolean canViewRealName = fieldAccess.canView(SYSTEM_USER_RESOURCE, FIELD_REAL_NAME);
        boolean canViewDepartment = fieldAccess.canView(SYSTEM_USER_RESOURCE, FIELD_DEPARTMENT_ID);
        return users.stream()
                .map(user -> new SelectOptionVO(user.getId(), buildVisibleOptionLabel(user, canViewRealName, canViewDepartment)))
                .toList();
    }

    /**
     * 使用经字段权限过滤的新增输入创建管理端员工及初始角色关系，返回初始随机密码（绝不写入日志）。
     *
     * 执行流程：步骤一 -> 在访问数据库依赖前前置校验非空手机号格式，确保内部直调同样遵守号段契约 ->
     * 步骤二 -> 校验所属部门存在及登录名、手机号、非空邮箱的全局唯一性 ->
     * 步骤三 -> 首次写入前复核当前请求会话 ->
     * 步骤四 -> 拷贝已过滤输入（性别缺省保持 null 由库默认取未知）、生成加盐密文并插入主表 ->
     * 步骤五 -> 存在初始角色时按升序校验并写入角色关系（无效角色触发整事务回滚） ->
     * 步骤六 -> 返回初始密码。
     *
     * @param userAddDTO 经绑定前权限过滤与入口校验的新增员工输入
     * @return 生成的初始登录密码明文
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String addUser(UserAddDTO userAddDTO) {
        // 内部直调绕过控制器 @Valid 时，须在访问外部依赖前先拦截非法手机号段
        if (StringUtils.isNotBlank(userAddDTO.getPhone()) && !userAddDTO.getPhone().matches(VerificationUtil.PHONE_REGEXP)) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "手机号格式不正确");
            log.error("员工管理 - 新增员工手机号格式不正确, departmentId: {}", userAddDTO.getDepartmentId(), exception);
            throw exception;
        }
        // 核实目标所属部门存在且未删除
        requireDepartmentExists(userAddDTO.getDepartmentId());
        // 按全局范围校验登录账号、手机号与非空邮箱唯一性（不受展示范围限制）
        UserEntity existingUsername = super.baseMapper.getByUsername(userAddDTO.getUsername(), DeletedEnum.NOT_DELETED.getValue());
        if (existingUsername != null) {
            BusinessException exception = new BusinessException(UserErrorCode.ALREADY_EXIST, "登录名重复");
            log.error("员工管理 - 新增员工登录名重复, departmentId: {}", userAddDTO.getDepartmentId(), exception);
            throw exception;
        }
        UserEntity existingPhone = super.baseMapper.getByPhone(userAddDTO.getPhone(), DeletedEnum.NOT_DELETED.getValue());
        if (existingPhone != null) {
            BusinessException exception = new BusinessException(UserErrorCode.ALREADY_EXIST, "手机号已存在");
            log.error("员工管理 - 新增员工手机号重复, departmentId: {}", userAddDTO.getDepartmentId(), exception);
            throw exception;
        }
        if (StringUtils.isNotBlank(userAddDTO.getEmail())) {
            UserEntity existingEmail = super.baseMapper.getByEmail(userAddDTO.getEmail(), DeletedEnum.NOT_DELETED.getValue());
            if (existingEmail != null) {
                BusinessException exception = new BusinessException(UserErrorCode.ALREADY_EXIST, "邮箱已存在");
                log.error("员工管理 - 新增员工邮箱重复, departmentId: {}", userAddDTO.getDepartmentId(), exception);
                throw exception;
            }
        }
        // 提取并规范化可选初始角色集合，拦截空元素或非法主键
        Set<Long> initialRoleIds = CollectionUtils.isEmpty(userAddDTO.getRoleIdList())
                ? Set.of()
                : normalizePositiveIds(userAddDTO.getRoleIdList(), "角色标识无效");
        // 全部前置校验通过后、首次写库前复核当前会话与代次
        RequestUtil.verifyCurrentSession();

        // 构造待落库员工实体；性别未填或无权填写时保持 null，由数据库默认取未知(0)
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
            // 写入员工主表并捕获并发唯一索引冲突
            super.baseMapper.insert(entity);
        } catch (DuplicateKeyException failure) {
            BusinessException translated = AccountIdentityConflict.translate(failure);
            log.error("员工管理 - 新增员工触发唯一索引冲突, departmentId: {}", userAddDTO.getDepartmentId(), translated);
            throw translated;
        }

        if (!initialRoleIds.isEmpty()) {
            // 与员工主表在同一事务内写入初始角色关系，角色无效时整体回滚
            List<UserRoleEntity> relations = initialRoleIds.stream()
                    .map(roleId -> new UserRoleEntity(roleId, entity.getId()))
                    .collect(Collectors.toList());
            userRoleService.batchInsert(relations);
        }
        log.info("员工管理 - 新增员工成功, userId: {}", entity.getId());
        return rawPassword;
    }

    /**
     * 按范围锁定最新员工记录，与合法提交输入合并校验后仅持久化实际发生变化的资料列和角色关系。
     *
     * 执行流程：步骤一 -> 解析 USER 范围并调用 lockTarget 锁定未删除员工，缺失或越界抛 DATA_NOT_EXIST ->
     * 步骤二 -> 仅当合法提交 roleIdList 且非 null 时加载员工最新有效角色；按数据库最新原值构造同类型编辑对象并调用 FieldAccess.merge ->
     * 步骤三 -> 逐列计算主表差异，仅在部门/账号/手机/非空邮箱变化时执行对应存在性或全局唯一性校验，并保护超级管理员不被禁用 ->
     * 步骤四 -> 若提交有效角色数组，委托 userRoleService.changeRoles 按锁顺序校验、复核会话并写入角色差异 ->
     * 步骤五 -> 若主表存在变化，确保首次变更前复核会话并执行带实体范围更新（清空可空字段显式 set null、状态变化带原状态、核对影响行数） ->
     * 步骤六 -> 新禁用提交后注销，角色增减仅刷新权限，启用或仅资料变化走提交后换代清缓存，全相同时不写不清理。
     *
     * @param userUpdateDTO 经绑定前过滤的员工编辑输入
     * @return 固定返回 {@code null}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String updateUser(UserUpdateDTO userUpdateDTO) {
        Long userId = userUpdateDTO.getId();
        // 解析用户管理数据权限范围并锁定范围内未删除员工，作为本次合并的唯一可信原值
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        UserEntity existing = super.baseMapper.lockTarget(userId, dataScope);
        if (existing == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "员工不存在");
            log.error("员工管理 - 编辑员工目标不存在或越界, userId: {}", userId, exception);
            throw exception;
        }

        // 仅在合法提交 roleIdList、显式传入数组（非 null）且具备角色修改权时读取最新有效角色关系
        boolean shouldHandleRoles = fieldAccess.submitted(userUpdateDTO, FIELD_ROLE_ID_LIST)
                && userUpdateDTO.getRoleIdList() != null
                && fieldAccess.canEdit(SYSTEM_USER_RESOURCE, FIELD_ROLE_ID_LIST);
        Set<Long> previousRoleIds = Set.of();
        if (shouldHandleRoles) {
            List<Long> dbRoleIds = userRoleDao.selectRoleIdByUserId(userId);
            previousRoleIds = dbRoleIds == null ? Set.of() : new TreeSet<>(dbRoleIds);
        }

        // 以数据库锁定原值构造同类型编辑对象并合并本次合法已提交属性（同时按更新组逐项校验）
        UserUpdateDTO original = toOriginalUpdateDTO(existing, shouldHandleRoles, previousRoleIds);
        UserUpdateDTO merged = fieldAccess.merge(original, userUpdateDTO);

        // 提取并规范化新旧可空单值与基础列，逐项判定主表真实差异
        boolean departmentChanged = !Objects.equals(existing.getDepartmentId(), merged.getDepartmentId());
        boolean realNameChanged = !Objects.equals(existing.getRealName(), merged.getRealName());
        boolean usernameChanged = !Objects.equals(existing.getUsername(), merged.getUsername());
        if ((usernameChanged || realNameChanged) && existing.getUserUid() != null && existing.getUserUid().startsWith("open:")) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "API 专用账号与名称由开放平台绑定");
        }
        String existingPhone = VerificationUtil.normalizePhone(existing.getPhone());
        boolean phoneChanged = !Objects.equals(existingPhone, merged.getPhone());
        String existingEmail = normalizeEmail(existing.getEmail());
        String targetEmail = normalizeEmail(merged.getEmail());
        boolean emailChanged = !Objects.equals(existingEmail, targetEmail);
        boolean genderChanged = !Objects.equals(existing.getGender(), merged.getGender());
        boolean oldDisabled = Boolean.TRUE.equals(existing.getDisabledFlag());
        boolean newDisabled = Boolean.TRUE.equals(merged.getDisabledFlag());
        boolean disabledChanged = oldDisabled != newDisabled;
        boolean positionChanged = !Objects.equals(existing.getPositionId(), merged.getPositionId());
        boolean remarkChanged = !Objects.equals(existing.getRemark(), merged.getRemark());

        // 表单入口同样按数据库真实标记禁止禁用超级管理员
        if (disabledChanged && newDisabled && Boolean.TRUE.equals(existing.getAdministratorFlag())) {
            BusinessException exception = new BusinessException(UserErrorCode.NO_PERMISSION, "超级管理员不可禁用");
            log.error("员工管理 - 表单编辑尝试禁用超级管理员, userId: {}", userId, exception);
            throw exception;
        }
        if (disabledChanged && newDisabled) requireNoOpenTasks(List.of(userId));
        // 仅所属部门变化时校验目标部门存在
        if (departmentChanged) {
            requireDepartmentExists(merged.getDepartmentId());
        }
        // 仅登录账号变化时按全局范围查重
        if (usernameChanged) {
            UserEntity byUsername = super.baseMapper.getByUsername(merged.getUsername(), DeletedEnum.NOT_DELETED.getValue());
            if (byUsername != null && !byUsername.getId().equals(userId)) {
                BusinessException exception = new BusinessException(UserErrorCode.ALREADY_EXIST, "登录名重复");
                log.error("员工管理 - 编辑员工登录名重复, userId: {}", userId, exception);
                throw exception;
            }
        }
        // 仅手机号变化时按全局范围查重
        if (phoneChanged) {
            UserEntity byPhone = super.baseMapper.getByPhone(merged.getPhone(), DeletedEnum.NOT_DELETED.getValue());
            if (byPhone != null && !byPhone.getId().equals(userId)) {
                BusinessException exception = new BusinessException(UserErrorCode.ALREADY_EXIST, "手机号已存在");
                log.error("员工管理 - 编辑员工手机号重复, userId: {}", userId, exception);
                throw exception;
            }
        }
        // 仅非空邮箱变化时按全局范围查重；清空邮箱不触发查重
        if (emailChanged && StringUtils.isNotBlank(targetEmail)) {
            UserEntity byEmail = super.baseMapper.getByEmail(targetEmail, DeletedEnum.NOT_DELETED.getValue());
            if (byEmail != null && !byEmail.getId().equals(userId)) {
                BusinessException exception = new BusinessException(UserErrorCode.ALREADY_EXIST, "邮箱已存在");
                log.error("员工管理 - 编辑员工邮箱重复, userId: {}", userId, exception);
                throw exception;
            }
        }

        // 先规范化目标角色集合并按员工 -> 角色 -> 成员关系顺序处理角色差异
        boolean rolesChanged = false;
        if (shouldHandleRoles) {
            Set<Long> requestedRoles = normalizePositiveIds(merged.getRoleIdList(), "角色标识无效");
            rolesChanged = userRoleService.changeRoles(userId, previousRoleIds, requestedRoles);
        }

        // 判断主表是否存在任意真实字段变化；仅改角色时不更新主表及 update_time
        boolean profileChanged = departmentChanged || realNameChanged || usernameChanged || phoneChanged
                || emailChanged || genderChanged || disabledChanged || positionChanged || remarkChanged;
        if (profileChanged) {
            // 若前面未在角色写入前复核过会话，则在首次主表写操作前复核会话与代次
            if (!rolesChanged) {
                RequestUtil.verifyCurrentSession();
            }
            // 仅给发生变化的非空列赋值，清空主键列避免误写主键
            UserEntity updateEntity = new UserEntity();
            if (departmentChanged) {
                updateEntity.setDepartmentId(merged.getDepartmentId());
            }
            if (realNameChanged) {
                updateEntity.setRealName(merged.getRealName());
            }
            if (usernameChanged) {
                updateEntity.setUsername(merged.getUsername());
                updateEntity.setActiveUsername(merged.getUsername());
            }
            if (phoneChanged) {
                updateEntity.setPhone(merged.getPhone());
                updateEntity.setActivePhone(merged.getPhone());
            }
            if (emailChanged && targetEmail != null) {
                updateEntity.setEmail(targetEmail);
            }
            if (genderChanged) {
                updateEntity.setGender(merged.getGender());
            }
            if (disabledChanged) {
                updateEntity.setDisabledFlag(newDisabled);
            }
            if (positionChanged && merged.getPositionId() != null) {
                updateEntity.setPositionId(merged.getPositionId());
            }
            if (remarkChanged && merged.getRemark() != null) {
                updateEntity.setRemark(merged.getRemark());
            }

            // 构造带数据范围与前置状态的条件更新，主动清空可空单值显式 set null
            LambdaUpdateWrapper<UserEntity> updateWrapper = Wrappers.lambdaUpdate(UserEntity.class)
                    .eq(UserEntity::getId, userId);
            if (disabledChanged) {
                updateWrapper.eq(UserEntity::getDisabledFlag, oldDisabled);
            }
            if (emailChanged && targetEmail == null) {
                updateWrapper.set(UserEntity::getEmail, null);
            }
            if (positionChanged && merged.getPositionId() == null) {
                updateWrapper.set(UserEntity::getPositionId, null);
            }
            if (remarkChanged && merged.getRemark() == null) {
                updateWrapper.set(UserEntity::getRemark, null);
            }
            dataScopeOperations.update(updateWrapper, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId);

            int updated;
            try {
                updated = super.baseMapper.update(updateEntity, updateWrapper);
            } catch (DuplicateKeyException failure) {
                BusinessException translated = AccountIdentityConflict.translate(failure);
                log.error("员工管理 - 编辑员工触发唯一索引冲突, userId: {}", userId, translated);
                throw translated;
            }
            if (updated != 1) {
                BusinessException exception = new BusinessException(
                        UserErrorCode.AUTHORIZATION_CONFLICT, "员工状态已变化或超出操作范围，请刷新后重试");
                log.error("员工管理 - 编辑员工条件更新未命中, userId: {}", userId, exception);
                throw exception;
            }
            if (disabledChanged) {
                // 记录状态切换的账号安全操作审计
                recordAccountOperation(List.of(new AccountOperationAudit.Target(userId, newDisabled, false)),
                        AccountOperationAudit.Result.COMMITTED);
            }
        }

        // 新禁用注销全部终端，单独角色增减只刷新权限；启用或仅资料变化走提交后换代清缓存；全相同不清理
        if (disabledChanged && newDisabled) {
            // 禁用优先于角色调整，确保旧令牌不再可用
            sessionRevocationService.revokeSessionsAfterCommit(List.of(existing));
        } else if (rolesChanged) {
            // 仅调整角色时保留登录，提交后刷新身份和权限
            sessionRevocationService.refreshPermissionsAfterCommit(List.of(existing));
        } else if (profileChanged) {
            clearCacheAfterCommit(List.of(existing));
        }
        log.info("员工管理 - 编辑员工处理完成, userId: {}", userId);
        return null;
    }

    /** 个人中心实际使用通用目录上传，也保留专用头像目录。只接受与文件表完全一致的规范对象键。 */
    @Override
    public boolean ownsAvatar(Long userId, String fileKey) {
        if (userId == null || userId <= 0 || StringUtils.isBlank(fileKey)
                || fileKey.contains("\\") || fileKey.contains(":") || fileKey.contains("%")
                || fileKey.contains(",") || fileKey.chars().anyMatch(Character::isISOControl)) return false;
        for (String segment : fileKey.split("/", -1)) {
            if (segment.isBlank() || !segment.equals(segment.strip()) || segment.endsWith(".")) return false;
        }
        // 目录和文件夹类型须一一对应，不能只检查字符串前缀。
        for (var folder : List.of(FileFolderTypeEnum.COMMON, FileFolderTypeEnum.USER_AVATAR)) {
            if (fileKey.startsWith(folder.getFolder())) {
                return super.baseMapper.ownsAvatar(userId, fileKey, folder.getValue(), UserTypeEnum.ADMIN_USER.getValue());
            }
        }
        return false;
    }

    /** 只接受本人提交的头像键。资料未包含头像时不要求重新验证或重新提交旧头像。 */
    private void checkAvatar(Long userId, String fileKey) {
        if (fileKey == null || !Objects.equals(userId, RequestUtil.getRequestUserId())
                || (!fileKey.isEmpty() && !ownsAvatar(userId, fileKey))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请使用本人上传的头像图片");
        }
        RequestUtil.verifyCurrentSession();
    }

    @Override
    public String updateCenter(UserUpdateCenterDTO updateCenterForm) {
        UserEntity existing = super.baseMapper.selectById(updateCenterForm.getId());
        if (existing == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "员工不存在");
        }
        if (updateCenterForm.getAvatar() != null) checkAvatar(existing.getId(), updateCenterForm.getAvatar());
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
        checkAvatar(existing.getId(), userUpdateAvatarDTO.getAvatar());
        UserEntity updateEntity = new UserEntity();
        updateEntity.setId(existing.getId());
        updateEntity.setAvatar(userUpdateAvatarDTO.getAvatar());
        super.baseMapper.updateById(updateEntity);
        sessionRevocationService.clearCaches(existing);
        return null;
    }

    /**
     * 人员锁内复查在办订单任务，命中时拒绝整次停用或删除。
     * @param ids 已按范围检验并锁定的非空人员主键集合
     */
    private void requireNoOpenTasks(List<Long> ids) {
        if (super.baseMapper.hasOpenOrderTasks(ids)) {
            log.error("员工管理 - 所选人员仍有在办订单任务");
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "所选人员仍有在办订单任务，请先改派、完成或撤销任务");
        }
    }

    /**
     * 快捷切换范围内单个员工的启用/禁用状态，要求具备状态字段修改权并带范围与前置状态条件更新。
     *
     * 执行流程：步骤一 -> 校验当前请求具备 systemUser.disabledFlag 修改权 ->
     * 步骤二 -> 解析 USER 范围并锁定未删除目标员工，不存在或越界抛 DATA_NOT_EXIST，超管抛 NO_PERMISSION ->
     * 步骤三 -> 按锁读最新状态计算目标状态，首次写前复核会话 ->
     * 步骤四 -> 执行带实体、前置状态与四参 USER 范围的条件更新并检查影响行数 ->
     * 步骤五 -> 记录账号操作审计，禁用走提交后注销、启用走提交后换代清缓存。
     *
     * @param userId 目标员工主键标识
     * @return 固定返回 {@code null}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String updateDisableFlag(Long userId) {
        // 快捷启停必须校验状态字段修改权限，无权时返回 30005
        fieldAccess.requireEdit(SYSTEM_USER_RESOURCE, FIELD_DISABLED_FLAG);
        // 解析用户管理数据权限范围并锁定目标员工读取最新状态与真实超管标记
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        UserEntity existing = super.baseMapper.lockTarget(userId, dataScope);
        if (existing == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "员工不存在");
            log.error("员工管理 - 切换状态目标不存在或越界, userId: {}", userId, exception);
            throw exception;
        }
        if (Boolean.TRUE.equals(existing.getAdministratorFlag())) {
            BusinessException exception = new BusinessException(UserErrorCode.NO_PERMISSION, "超级管理员不可禁用");
            log.error("员工管理 - 快捷操作尝试禁用超级管理员, userId: {}", userId, exception);
            throw exception;
        }
        // 以锁读当前状态取反计算目标状态
        boolean currentDisabled = Boolean.TRUE.equals(existing.getDisabledFlag());
        boolean nextDisabled = !currentDisabled;
        if (nextDisabled) requireNoOpenTasks(List.of(userId));
        // 锁后校验通过、首次写库前复核当前会话与代次
        RequestUtil.verifyCurrentSession();

        // 构造仅含状态列的更新实体，通过前置旧状态与四参 USER 范围执行条件更新
        UserEntity updateEntity = new UserEntity();
        updateEntity.setDisabledFlag(nextDisabled);
        LambdaUpdateWrapper<UserEntity> updateWrapper = Wrappers.lambdaUpdate(UserEntity.class)
                .eq(UserEntity::getId, userId)
                .eq(UserEntity::getDisabledFlag, currentDisabled);
        dataScopeOperations.update(updateWrapper, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId);
        int updated = super.baseMapper.update(updateEntity, updateWrapper);
        if (updated != 1) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.AUTHORIZATION_CONFLICT, "员工状态已变化，请刷新后重试");
            log.error("员工管理 - 切换状态条件更新未命中, userId: {}", userId, exception);
            throw exception;
        }
        // 记录账号安全操作审计并在提交后按启用/禁用分流处理会话与缓存
        recordAccountOperation(List.of(new AccountOperationAudit.Target(userId, nextDisabled, false)),
                AccountOperationAudit.Result.COMMITTED);
        if (nextDisabled) {
            sessionRevocationService.revokeSessionsAfterCommit(List.of(existing));
        } else {
            clearCacheAfterCommit(List.of(existing));
        }
        log.info("员工管理 - 切换禁用状态完成, userId: {}", userId);
        return null;
    }

    /**
     * 批量逻辑删除管理范围内的员工，释放有效唯一占用并同事务撤销个人直接授权，提交后注销全部目标。
     *
     * 执行流程：步骤一 -> 空集合直接返回；规范化去重并按主键升序排列目标员工集合 ->
     * 步骤二 -> 解析 USER 范围并按主键升序逐一加锁核实全部目标，任一不存在、越界或为超管即整批拒绝 ->
     * 步骤三 -> 首次写库前复核会话 ->
     * 步骤四 -> 调用带范围的 deleteAccounts 执行逻辑删除并核对影响行数，再同事务撤销全部目标个人直接授权 ->
     * 步骤五 -> 记录账号删除审计并登记提交后全端注销。
     *
     * @param userIdList 待删除员工主键列表
     * @return 固定返回 {@code null}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String batchUpdateDeleteFlag(List<Long> userIdList) {
        if (CollectionUtils.isEmpty(userIdList)) {
            return null;
        }
        List<Long> sortedIds = List.copyOf(normalizePositiveIds(userIdList, "存在无效的员工ID"));
        if (sortedIds.isEmpty()) {
            return null;
        }
        // 解析用户管理数据权限范围并按员工主键升序逐个锁定核实，混入越界目标整批拒绝
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        List<UserEntity> targets = lockTargetsInOrder(sortedIds, dataScope);
        for (UserEntity target : targets) {
            if (Boolean.TRUE.equals(target.getAdministratorFlag())) {
                BusinessException exception = new BusinessException(UserErrorCode.NO_PERMISSION, "超级管理员不可删除");
                log.error("员工管理 - 批量删除包含超级管理员, userId: {}", target.getId(), exception);
                throw exception;
            }
        }
        if (targets.stream().anyMatch(u -> u.getUserUid() != null && u.getUserUid().startsWith("open:"))) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "API 专用账号请在开放平台停用对应应用");
        }
        requireNoOpenTasks(sortedIds);
        if (super.baseMapper.usedByOrder(sortedIds)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "所选人员已有单据引用，不能删除，可改为停用");
        }
        // 全部锁定与校验通过后、首次写库前复核当前请求会话与代次
        RequestUtil.verifyCurrentSession();

        // 按范围执行原子逻辑删除并释放 active_username、active_phone
        Long operatorId = RequestUtil.getRequestUserId();
        int deletedCount = super.baseMapper.deleteAccounts(sortedIds, operatorId, DateUtil.now(), dataScope);
        if (deletedCount != sortedIds.size()) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.AUTHORIZATION_CONFLICT, "员工状态已变化或超出操作范围，请刷新后重试");
            log.error("员工管理 - 批量删除影响行数不符, expectedCount: {}", sortedIds.size(), exception);
            throw exception;
        }
        // 同事务撤销被删除员工的全部有效个人直接授权，防止逻辑删除后残留授权记录
        userDirectPermissionDao.revokeByUsers(sortedIds, operatorId);
        // 记录账号删除审计并登记提交后全端注销与缓存清理
        List<AccountOperationAudit.Target> auditTargets = targets.stream()
                .map(t -> new AccountOperationAudit.Target(t.getId(), Boolean.TRUE.equals(t.getDisabledFlag()), true))
                .toList();
        recordAccountOperation(auditTargets, AccountOperationAudit.Result.COMMITTED);
        sessionRevocationService.revokeSessionsAfterCommit(targets);
        log.info("员工管理 - 批量删除员工完成, count: {}", sortedIds.size());
        return null;
    }

    /**
     * 批量调整范围内员工的所属部门，要求具备所属部门修改权，混入越界目标整批拒绝且仅更新归属实际变化者。
     *
     * 执行流程：步骤一 -> 校验当前请求具备 systemUser.departmentId 修改权 ->
     * 步骤二 -> 核实目标部门存在，规范化并按主键升序排列目标员工集合 ->
     * 步骤三 -> 解析 USER 范围并按升序锁定全部目标员工，任一越界或不存在整批拒绝 ->
     * 步骤四 -> 筛选归属实际发生变化的员工；无变化时直接返回不写不清缓存 ->
     * 步骤五 -> 首次变更前复核会话 ->
     * 步骤六 -> 使用带实体与四参 USER 范围的条件更新落库并核对影响行数，提交后对变化账号执行换代清缓存。
     *
     * @param dto 目标部门主键与待调整员工集合
     * @return 固定返回 {@code null}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String batchUpdateDepartment(UserBatchUpdateDepartmentDTO dto) {
        // 批量调部门必须校验所属部门字段修改权，无权时直接返回 30005
        fieldAccess.requireEdit(SYSTEM_USER_RESOURCE, FIELD_DEPARTMENT_ID);
        // 校验目标部门存在且未删除
        requireDepartmentExists(dto.getDepartmentId());
        List<Long> sortedIds = List.copyOf(normalizePositiveIds(dto.getUserIdList(), "存在无效的员工ID"));
        if (sortedIds.isEmpty()) {
            return null;
        }
        // 解析用户管理数据权限范围并按主键升序逐一锁定核实整批目标
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        List<UserEntity> targets = lockTargetsInOrder(sortedIds, dataScope);
        // 仅保留所属部门相对当前最新值确实发生变化的员工
        List<UserEntity> changedTargets = targets.stream()
                .filter(target -> !Objects.equals(target.getDepartmentId(), dto.getDepartmentId()))
                .toList();
        if (changedTargets.isEmpty()) {
            return null;
        }
        // 全部锁定与校验通过后、首次变更前复核当前会话与代次
        RequestUtil.verifyCurrentSession();

        // 构造仅含目标部门的更新实体，使用四参 USER 范围条件更新并核对影响行数
        List<Long> changedIds = changedTargets.stream().map(UserEntity::getId).toList();
        UserEntity updateEntity = new UserEntity();
        updateEntity.setDepartmentId(dto.getDepartmentId());
        LambdaUpdateWrapper<UserEntity> updateWrapper = Wrappers.lambdaUpdate(UserEntity.class)
                .in(UserEntity::getId, changedIds);
        dataScopeOperations.update(updateWrapper, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId);
        int updated = super.baseMapper.update(updateEntity, updateWrapper);
        if (updated != changedIds.size()) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.AUTHORIZATION_CONFLICT, "员工归属状态已变化，请刷新后重试");
            log.error("员工管理 - 批量调整部门影响行数不符, expectedCount: {}", changedIds.size(), exception);
            throw exception;
        }
        // 提交后仅对归属实际变化的员工执行换代清缓存
        clearCacheAfterCommit(changedTargets);
        log.info("员工管理 - 批量调整所属部门完成, changedCount: {}", changedIds.size());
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
        // 统一复用会话服务的事务提交后注销与换代清理
        sessionRevocationService.revokeSessionsAfterCommit(List.of(existing));
        return null;
    }

    /**
     * 按用户管理数据范围重置指定员工密码并在提交后注销其全部终端，不向日志或失败响应泄露密码。
     *
     * 执行流程：步骤一 -> 解析 USER 范围并调用 lockTarget 锁定未删除目标员工，不存在或越界抛 DATA_NOT_EXIST ->
     * 步骤二 -> 首次写库前复核当前请求会话 ->
     * 步骤三 -> 生成随机密码及加盐密文，使用带实体与四参 USER 范围条件更新并核对影响行数 ->
     * 步骤四 -> 登记提交后全端注销（清理失败时抛出 30039 与失败清单，不返回明文密码）并返回新密码。
     *
     * @param userId 目标员工主键标识
     * @return 新生成的随机登录密码明文
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String resetPassword(Long userId) {
        // 解析用户管理数据权限范围并锁定目标员工读取最新盐值 userUid
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        UserEntity existing = super.baseMapper.lockTarget(userId, dataScope);
        if (existing == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "员工不存在");
            log.error("员工管理 - 重置密码目标不存在或越界, userId: {}", userId, exception);
            throw exception;
        }
        // 锁定目标后、首次写库前复核当前请求会话与代次
        RequestUtil.verifyCurrentSession();
        // 生成新随机密码及加盐密文，严禁写入日志
        String newRawPassword = securityPasswordService.randomPassword();
        String newEncrypt = SecurityPasswordService.getEncryptPwd(generateSaltPassword(newRawPassword, existing.getUserUid()));
        // 使用带实体与四参 USER 范围条件更新密码列并核对影响行数
        UserEntity updateEntity = new UserEntity();
        updateEntity.setPassword(newEncrypt);
        LambdaUpdateWrapper<UserEntity> updateWrapper = Wrappers.lambdaUpdate(UserEntity.class)
                .eq(UserEntity::getId, userId);
        dataScopeOperations.update(updateWrapper, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId);
        int updated = super.baseMapper.update(updateEntity, updateWrapper);
        if (updated != 1) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.AUTHORIZATION_CONFLICT, "员工状态已变化或超出操作范围，请刷新后重试");
            log.error("员工管理 - 重置密码条件更新未命中, userId: {}", userId, exception);
            throw exception;
        }
        // 提交后同步注销全部终端并清缓存；若清理失败抛出 30039 阻断明文密码返回
        sessionRevocationService.revokeSessionsAfterCommit(List.of(existing));
        log.info("员工管理 - 重置员工密码完成, userId: {}", userId);
        return newRawPassword;
    }

    /**
     * 按用户管理数据范围与可选禁用状态查询全部未删除员工列表。
     *
     * 执行流程：步骤一 -> 解析当前操作者的 USER 数据范围 ->
     * 步骤二 -> 调用持久层按禁用状态、未删除标记与范围查询员工列表 ->
     * 步骤三 -> 仅针对命中员工补充角色与职务名称后返回。
     *
     * @param disabledFlag 可选禁用状态筛选条件
     * @return 范围内的员工视图列表
     */
    @Override
    public List<UserVO> queryAllUser(Boolean disabledFlag) {
        // 解析用户管理数据权限范围，使 /list 与分页查询遵守同一可见边界
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        List<UserVO> list = super.baseMapper.selectUserByDisabledAndDeleted(
                disabledFlag, DeletedEnum.NOT_DELETED.getValue(), dataScope);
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
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "所属部门不存在");
            log.error("员工管理 - 目标所属部门不存在, departmentId: {}", departmentId, exception);
            throw exception;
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

    /**
     * 按当前请求对姓名和所属部门的查看权限组装员工下拉选项展示文本，无可用文字时返回占位符。
     *
     * 执行流程：步骤一 -> 分别在有权查看时提取非空姓名与非空部门名称 ->
     * 步骤二 -> 两项皆有拼为「姓名（部门）」，仅有一项直接返回该项，均无可用文字时返回占位符。
     *
     * @param user              最小字段员工视图
     * @param canViewRealName   当前请求是否可查看姓名
     * @param canViewDepartment 当前请求是否可查看所属部门
     * @return 过滤不可见信息后的选项展示文本
     */
    private String buildVisibleOptionLabel(UserVO user, boolean canViewRealName, boolean canViewDepartment) {
        String visibleName = canViewRealName && StringUtils.isNotBlank(user.getRealName()) ? user.getRealName() : null;
        String visibleDept = canViewDepartment && StringUtils.isNotBlank(user.getDepartmentName()) ? user.getDepartmentName() : null;
        if (visibleName != null && visibleDept != null) {
            return visibleName + "（" + visibleDept + "）";
        }
        if (visibleName != null) {
            return visibleName;
        }
        if (visibleDept != null) {
            return visibleDept;
        }
        return "—";
    }

    /**
     * 将锁定的数据库最新员工实体转换为同类型编辑输入原值，用于 {@link FieldAccess#merge(Object, Object)}。
     *
     * 执行流程：步骤一 -> 逐项填充定位主键与 9 项主表最新持久化原值（经 setter 规范化手机与邮箱） ->
     * 步骤二 -> 当本次需处理角色时写入锁内读取的最新有效角色列表并返回。
     *
     * @param existing          数据库锁读的最新员工实体
     * @param shouldHandleRoles 本次请求是否有效提交了角色数组
     * @param previousRoleIds   锁内读取的最新有效角色集合
     * @return 同类型编辑原值对象
     */
    private UserUpdateDTO toOriginalUpdateDTO(UserEntity existing, boolean shouldHandleRoles, Set<Long> previousRoleIds) {
        UserUpdateDTO original = new UserUpdateDTO();
        original.setId(existing.getId());
        original.setDepartmentId(existing.getDepartmentId());
        original.setRealName(existing.getRealName());
        original.setUsername(existing.getUsername());
        original.setGender(existing.getGender());
        original.setDisabledFlag(existing.getDisabledFlag());
        original.setPhone(existing.getPhone());
        original.setEmail(existing.getEmail());
        original.setPositionId(existing.getPositionId());
        original.setRemark(existing.getRemark());
        if (shouldHandleRoles) {
            original.setRoleIdList(new ArrayList<>(previousRoleIds));
        }
        return original;
    }

    /**
     * 按主键升序逐个调用范围锁定读取全部目标员工，任一目标不存在、已删除或越界即整批抛出异常。
     *
     * 执行流程：步骤一 -> 遍历升序主键列表并逐一调用 lockTarget ->
     * 步骤二 -> 任一返回 null 时记录错误日志并抛 DATA_NOT_EXIST，全部命中返回锁定实体列表。
     *
     * @param sortedIds 已去重且按主键升序排列的员工标识列表
     * @param dataScope 服务端解析的用户管理数据权限范围
     * @return 按升序保序的已锁定员工实体列表
     */
    private List<UserEntity> lockTargetsInOrder(List<Long> sortedIds, ResolvedDataScope dataScope) {
        List<UserEntity> targets = new ArrayList<>(sortedIds.size());
        for (Long userId : sortedIds) {
            UserEntity locked = super.baseMapper.lockTarget(userId, dataScope);
            if (locked == null) {
                BusinessException exception = new BusinessException(
                        UserErrorCode.DATA_NOT_EXIST, "存在无效或无权操作的员工");
                log.error("员工管理 - 批量操作锁定目标失败或越界, userId: {}", userId, exception);
                throw exception;
            }
            targets.add(locked);
        }
        return targets;
    }

    /**
     * 规范化主键集合：校验全部元素非空且为正数，返回按升序去重的有序集合。
     *
     * 执行流程：步骤一 -> 遍历检查每个元素非空且大于 0，非法时记录错误日志并抛 PARAM_ERROR ->
     * 步骤二 -> 返回升序去重集合。
     *
     * @param rawIds  原始主键集合
     * @param message 非法元素提示文案
     * @return 升序去重的正整数主键集合
     */
    private Set<Long> normalizePositiveIds(Collection<Long> rawIds, String message) {
        Set<Long> sorted = new TreeSet<>();
        for (Long id : rawIds) {
            if (id == null || id <= 0L) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, message);
                log.error("员工管理 - 主键集合存在非法标识, invalidId: {}", id, exception);
                throw exception;
            }
            sorted.add(id);
        }
        return sorted;
    }

    /**
     * 规范化邮箱字符串：纯空白归为 {@code null}，否则去除首尾空白。
     *
     * 执行流程：步骤一 -> 判断空白返回 null，否则返回 trim 后结果。
     *
     * @param email 原始邮箱字符串
     * @return 规范化后的邮箱或 {@code null}
     */
    private String normalizeEmail(String email) {
        return StringUtils.isBlank(email) ? null : email.trim();
    }

    /**
     * 对启用或仅资料变化的账号在事务提交后执行去重换代清缓存，清理失败时返回 30039 与失败清单。
     *
     * 执行流程：步骤一 -> 按主键去重过滤有效目标账号，空集合直接返回 ->
     * 步骤二 -> 处于活动事务时注册 afterCommit 回调（回滚不执行），无事务时立即执行 clearCachesForTargets。
     *
     * @param targets 仅需换代清缓存的账号集合
     */
    private void clearCacheAfterCommit(Collection<UserEntity> targets) {
        Map<Long, UserEntity> uniqueById = new LinkedHashMap<>();
        for (UserEntity target : targets) {
            if (target != null && target.getId() != null) {
                uniqueById.putIfAbsent(target.getId(), target);
            }
        }
        if (uniqueById.isEmpty()) {
            return;
        }
        List<UserEntity> uniqueTargets = new ArrayList<>(uniqueById.values());
        AuditRequestState auditState = currentAuditState();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    // 仅在事务成功提交后换代并驱逐旧代缓存，回滚不触发任何清理
                    clearCachesForTargets(uniqueTargets, auditState);
                }
            });
        } else {
            clearCachesForTargets(uniqueTargets, auditState);
        }
    }

    /**
     * 逐账号执行换代清缓存；单账号失败不中断其余账号，最后汇总失败 ID 并抛出 30039。
     *
     * 执行流程：步骤一 -> 逐个调用 sessionRevocationService.clearCaches，捕获异常并记录失败账号 ->
     * 步骤二 -> 若存在失败账号则标记审计已提交及失败清单，抛出带 CleanupFailureData 的 30039 业务异常。
     *
     * @param targets    已去重的目标账号列表
     * @param auditState 当前请求审计状态，可为空
     */
    private void clearCachesForTargets(List<UserEntity> targets, AuditRequestState auditState) {
        Set<Long> failedUserIds = new LinkedHashSet<>();
        Throwable firstCause = null;
        for (UserEntity target : targets) {
            try {
                // 先换代再分别驱逐旧代登录身份与权限两类缓存键
                sessionRevocationService.clearCaches(target);
            } catch (RuntimeException exception) {
                log.error("员工管理 - 提交后换代清缓存失败, userId: {}", target.getId(), exception);
                failedUserIds.add(target.getId());
                if (firstCause == null) {
                    firstCause = exception;
                }
            }
        }
        if (!failedUserIds.isEmpty()) {
            List<Long> failedList = List.copyOf(failedUserIds);
            if (auditState != null) {
                auditState.finishGrantChanges(true, failedList);
            }
            BusinessException exception = new BusinessException(
                    UserErrorCode.SESSION_CLEANUP_INCOMPLETE,
                    "员工资料已保存，但部分账号缓存清理未完成，请重试清理",
                    new SessionRevocationService.CleanupFailureData(failedList)
            );
            if (firstCause != null) {
                exception.initCause(firstCause);
            }
            log.error("员工管理 - 批量换代清缓存部分失败, failedCount: {}", failedList.size(), exception);
            throw exception;
        }
    }

    private AuditRequestState currentAuditState() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            Object state = attrs.getRequest().getAttribute(AuditRequestState.ATTRIBUTE);
            if (state instanceof AuditRequestState auditState) {
                return auditState;
            }
        }
        return null;
    }

    private void recordAccountOperation(List<AccountOperationAudit.Target> targets, AccountOperationAudit.Result result) {
        AuditRequestState audit = currentAuditState();
        if (audit != null) {
            audit.setAccountOperation(new AccountOperationAudit(targets, result));
        }
    }

    /**
     * 步骤一 -> 仅收集业务字段允许读取的人员 -> 步骤二 -> 批量查询姓名 ->
     * 步骤三 -> 填充独立 VO，清空非管理员详情中的审计标识。
     */
    @Override
    public void fillAuditNames(List<? extends AuditRow> rows, String resource, boolean detail) {
        if (rows.isEmpty()) return;
        // 面料与辅料的资源切换由 FieldAccess 统一处理。
        boolean creator = fieldAccess.canView(resource, "createBy");
        // 更新人可独立授权。
        boolean updater = fieldAccess.canView(resource, "updateBy");
        // 仅实际有审核字段的资源检查该授权。
        boolean approver = rows.get(0) instanceof ApprovedRow && fieldAccess.canView(resource, "approvedBy");
        // 同一页重复人员只查一次，系统任务或空主键不参与查找。
        Set<Long> ids = new LinkedHashSet<>();
        for (AuditRow row : rows) {
            if (creator) ids.add(row.getCreateBy());
            if (updater) ids.add(row.getUpdateBy());
            if (approver && row instanceof ApprovedRow approved) ids.add(approved.getApprovedBy());
        }
        ids.removeIf(id -> id == null || id <= 0);
        // 审计姓名归属主档案，不受独立员工列表范围限制。
        Map<Long, String> names = new LinkedHashMap<>();
        if (!ids.isEmpty()) {
            super.lambdaQuery().select(UserEntity::getId, UserEntity::getRealName).in(UserEntity::getId, ids)
                    .list().forEach(user -> names.put(user.getId(), user.getRealName()));
        }
        // 即使具备字段查看权，普通用户也不能获取审计人员主键。
        var actor = RequestUtil.getRequestUser();
        boolean showIds = detail && actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag());
        for (AuditRow row : rows) {
            row.setCreateByName(creator ? names.get(row.getCreateBy()) : null);
            row.setUpdateByName(updater ? names.get(row.getUpdateBy()) : null);
            if (!showIds || !creator) row.setCreateBy(null);
            if (!showIds || !updater) row.setUpdateBy(null);
            if (row instanceof ApprovedRow approved) {
                approved.setApprovedByName(approver ? names.get(approved.getApprovedBy()) : null);
                if (!showIds || !approver) approved.setApprovedBy(null);
            }
        }
    }

    /** 步骤一 -> 核对姓名授权 -> 步骤二 -> 仅按员工范围读取指定员工的姓名。 */
    @Override
    public Map<Long, String> visibleNames(Collection<Long> ids) {
        if (ids.isEmpty() || !fieldAccess.canView(SYSTEM_USER_RESOURCE, FIELD_REAL_NAME)) return Map.of();
        // 仅投影姓名和映射所需主键。
        var query = super.lambdaQuery().select(UserEntity::getId, UserEntity::getRealName).in(UserEntity::getId, ids);
        return dataScopeOperations.query(query, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId)
                .list().stream().filter(u -> StringUtils.isNotBlank(u.getRealName()))
                .collect(Collectors.toMap(UserEntity::getId, UserEntity::getRealName));
    }

    /** 步骤一 -> 核对姓名权 -> 步骤二 -> 取范围内启用人员 -> 步骤三 -> 剔除重名项。 */
    @Override
    public Map<String, Long> uniqueEmployeeIds(Collection<String> names) {
        if (names.isEmpty() || !fieldAccess.canView(SYSTEM_USER_RESOURCE, FIELD_REAL_NAME)) return Map.of();
        // 仅匹配本批文件填写过的姓名。
        var query = super.lambdaQuery().select(UserEntity::getId, UserEntity::getRealName)
                .in(UserEntity::getRealName, names).eq(UserEntity::getDisabledFlag, false);
        // 重名标记为零，防止误选第一条或最后一条。
        Map<String, Long> unique = dataScopeOperations.query(query, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId)
                .list().stream().collect(Collectors.toMap(UserEntity::getRealName, UserEntity::getId, (left, right) -> 0L));
        unique.values().removeIf(id -> id == 0L);
        return unique;
    }
}
