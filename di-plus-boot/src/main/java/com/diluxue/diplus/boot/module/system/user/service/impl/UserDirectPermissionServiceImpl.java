package com.diluxue.diplus.boot.module.system.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.domain.DataScopeAndViewTypeVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeService;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.menu.constant.MenuTypeEnum;
import com.diluxue.diplus.boot.module.system.menu.dao.MenuDao;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuSimpleTreeVO;
import com.diluxue.diplus.boot.module.system.permission.constant.FieldActionEnum;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleDataScopeVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleMenuService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserDirectPermissionUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserDirectPermissionEntity;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserDirectPermissionVO;
import com.diluxue.diplus.boot.module.system.user.service.UserDirectPermissionService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * 用户个人直接授权领域服务实现，负责管理范围内员工个人授权查询、实时有效权限预览及按项并发安全保存。
 *
 * @author lzl
 * @since 2026/12/21
 */
@Slf4j
@Service
public class UserDirectPermissionServiceImpl extends ServiceImpl<UserDirectPermissionDao, UserDirectPermissionEntity>
        implements UserDirectPermissionService {

    /**
     * 有效业务主键的最小正整数边界。
     */
    private static final long MIN_VALID_ID = 1L;

    /**
     * 审计差异明细中标识个人直接授权来源的固定编码。
     */
    private static final String AUDIT_SOURCE_USER_DIRECT = "USER_DIRECT";

    /**
     * 审计差异状态映射中的查看权限键名。
     */
    private static final String AUDIT_KEY_CAN_VIEW = "canView";

    /**
     * 审计差异状态映射中的修改权限键名。
     */
    private static final String AUDIT_KEY_CAN_EDIT = "canEdit";

    /**
     * 审计差异状态映射中的可见范围键名。
     */
    private static final String AUDIT_KEY_VIEW_TYPE = "viewType";

    /**
     * 审计差异状态映射中的指定部门集合键名。
     */
    private static final String AUDIT_KEY_DEPARTMENT_IDS = "departmentIds";

    @Resource
    private UserDao userDao;

    @Resource
    private MenuDao menuDao;

    @Resource
    private FieldAccess fieldAccess;

    @Resource
    private DataScopeService dataScopeService;

    @Resource
    @Lazy
    private RoleMenuService roleMenuService;

    @Resource
    @Lazy
    private UserService userService;

    @Resource
    @Lazy
    private DataScopeOperations dataScopeOperations;

    @Resource
    @Lazy
    private DataScopeResolver dataScopeResolver;

    @Resource
    @Lazy
    private LoginManager loginManager;

    @Resource
    private SessionRevocationService sessionRevocationService;

    /**
     * 按员工管理范围查询目标账号的个人授权明细、三类目录与实时合并后的只读有效权限集合。
     *
     * <p>执行流程：步骤一 -> 校验目标员工主键有效 ->
     * 步骤二 -> 通过 DataScopeOperations.query 四参入口按 USER 范围读取目标员工实体，越界或不存在拒绝 ->
     * 步骤三 -> 直接组装菜单树、数据范围和字段定义三类目录（不依赖角色或部门管理查询接口） ->
     * 步骤四 -> 读取个人有效授权行并调用 LoginManager.resolveUserPermission 与 DataScopeResolver.resolveFor 实时重算有效权限集合后返回。</p>
     *
     * @param userId 目标员工主键标识
     * @return 含三类配置目录、个人授权集合与有效权限集合的视图对象
     */
    @Override
    public UserDirectPermissionVO query(Long userId) {
        // 校验目标员工主键为有效正整数
        validateUserId(userId);
        // 记录个人授权查询开始日志，便于审计排查访问范围
        log.info("个人授权 - 查询配置与有效权限, userId: {}", userId);
        // 使用 DataScopeOperations 四参入口按 USER 范围核实目标员工在管理范围内（本人列显式为 UserEntity::getId）
        LambdaQueryWrapper<UserEntity> targetWrapper = Wrappers.lambdaQuery(UserEntity.class)
                .select(UserEntity::getId, UserEntity::getDepartmentId,
                        UserEntity::getAdministratorFlag, UserEntity::getDisabledFlag)
                .eq(UserEntity::getId, userId);
        UserEntity target = userService.getOne(dataScopeOperations.query(
                targetWrapper, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId));
        if (target == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "目标员工不存在或不在管理范围内");
            log.error("个人授权 - 查询目标员工不存在或越界, userId: {}", userId, exception);
            throw exception;
        }
        // 直接组装三类配置目录，绝不依赖角色管理或部门管理查询接口
        List<MenuSimpleTreeVO> menuTreeList = roleMenuService.getMenuTree();
        List<DataScopeAndViewTypeVO> dataScopeList = dataScopeService.dataScopeList();
        List<UserDirectPermissionVO.FieldGroup> fieldGroups = buildFieldCatalogGroups();
        // 读取目标员工当前有效的个人直接授权并按三维度整理
        List<UserDirectPermissionEntity> activeRows = super.baseMapper.listByUser(userId, false);
        UserDirectPermissionVO.PermissionGrantSet directPermissions = buildDirectGrantSet(activeRows);
        // 按目标账号当下身份实时计算有效权限集合，绝不读写目标账号的登录缓存
        UserDirectPermissionVO.PermissionGrantSet effectivePermissions = buildEffectiveGrantSet(target);
        return new UserDirectPermissionVO(
                userId,
                menuTreeList,
                dataScopeList,
                fieldGroups,
                directPermissions,
                effectivePermissions
        );
    }

    /**
     * 在同一数据库事务内按全局锁序锁定菜单与范围内的目标员工，逐项核对个人原值后保存差异并安排本人权限刷新。
     *
     * <p>执行流程：步骤一 -> 校验请求体、定位唯一性、字段及范围目标值合法性 ->
     * 步骤二 -> 解析操作者 USER 范围并核实操作者真实身份 ->
     * 步骤三 -> 按 ID 升序先锁拟授予菜单，再用 UserDao.lockTarget 锁定范围内目标员工，再锁读含已撤销行的全部个人授权 ->
     * 步骤四 -> 逐项比对个人原值与拟新授菜单有效性，原值过期即抛 30038 整批拒绝 ->
     * 步骤五 -> 全无实际差异时直接重算返回；有差异时复核会话后逐项执行新增、恢复、条件更新或撤销并校验影响行数 ->
     * 步骤六 -> 登记审计差异与目标员工提交后刷新权限，从数据库重算个人与有效两组集合返回（不回传目录）。</p>
     *
     * @param body 目标员工主键与个人授权按项变更列表
     * @return 保存后从数据库重算的个人与有效权限集合视图（不含三类目录）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserDirectPermissionVO update(UserDirectPermissionUpdateDTO body) {
        // 先校验请求结构、定位唯一性与各维度目标值合法性，并缓存规范化后的范围目标值
        Map<Integer, RoleDataScopeVO> normalizedAfterScopes = validateAndPrepareRequest(body);
        // 目标员工主键标识，用于加锁、持久化与权限刷新登记
        Long userId = body.getUserId();
        // 记录个人授权保存开始日志，便于追踪单次事务变更
        log.info("个人授权 - 保存变更开始, userId: {}", userId);
        // 解析操作者真实身份与 USER 数据范围，操作者被禁用或无范围时立即拒绝
        ResolvedDataScope operatorScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        // 收集本次变更中拟授予的菜单主键并按升序先锁菜单，与菜单删除/停用保持全局一致锁序防死锁
        Set<Long> grantMenuIds = collectGrantMenuIds(body.getChanges());
        Map<Long, MenuEntity> lockedMenus = lockMenusByAscendingIds(grantMenuIds);
        // 在员工表上按 USER 范围加 FOR UPDATE 锁，同时核实未删除且未越界，即使首次个人授权也有可锁行
        UserEntity lockedTarget = userDao.lockTarget(userId, operatorScope);
        if (lockedTarget == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "目标员工不存在或不在管理范围内");
            log.error("个人授权 - 锁定目标员工不存在或越界, userId: {}", userId, exception);
            throw exception;
        }
        // 在员工锁内以 FOR UPDATE 锁读该员工全部个人授权记录（含已撤销行以支持按原主键恢复）
        List<UserDirectPermissionEntity> lockedRows = super.baseMapper.listByUser(userId, true);
        // 按三类唯一键建立当前数据库行索引，供原值核对与精准落库使用
        Map<Long, UserDirectPermissionEntity> menuRows = new HashMap<>();
        Map<Integer, UserDirectPermissionEntity> scopeRows = new HashMap<>();
        Map<String, UserDirectPermissionEntity> fieldActionRows = new HashMap<>();
        indexDirectRows(lockedRows, menuRows, scopeRows, fieldActionRows);

        // 逐项核对个人原值与拟新授菜单有效性，收集真正存在前后差异的变更项
        List<UserDirectPermissionUpdateDTO.ChangeItem> effectiveChanges = new ArrayList<>();
        for (UserDirectPermissionUpdateDTO.ChangeItem change : body.getChanges()) {
            boolean changed;
            if (change.getKind() == UserDirectPermissionUpdateDTO.ChangeKind.MENU) {
                changed = verifyMenuChange(userId, change, menuRows.get(change.getMenuId()), lockedMenus);
            } else if (change.getKind() == UserDirectPermissionUpdateDTO.ChangeKind.DATA_SCOPE) {
                changed = verifyScopeChange(userId, change, normalizedAfterScopes.get(change.getDataScopeType()),
                        scopeRows.get(change.getDataScopeType()));
            } else {
                changed = verifyFieldChange(userId, change, fieldActionRows);
            }
            if (changed) {
                effectiveChanges.add(change);
            }
        }

        // 全部项均与数据库当前个人授权一致时，跳过写库、不改更新时间、不登记权限刷新
        if (effectiveChanges.isEmpty()) {
            log.info("个人授权 - 无实际变化跳过写入, userId: {}", userId);
            return buildSaveResult(lockedTarget, filterActiveRows(lockedRows));
        }

        // 锁后首次写入前复核当前操作者会话令牌与代次，拦截失权或跨代写入
        RequestUtil.verifyCurrentSession();
        // 提取当前操作者主键与统一业务时间，写入审计列
        Long operatorId = operatorScope.userId() == null ? 0L : operatorScope.userId();
        LocalDateTime now = DateUtil.now();
        // 获取当前请求审计状态以记录锁后实际变更差异
        AuditRequestState auditState = currentAuditState();

        // 按实际差异逐项执行新增、同主键恢复、带原状态更新或逻辑撤销，每步校验影响行数
        for (UserDirectPermissionUpdateDTO.ChangeItem change : effectiveChanges) {
            if (change.getKind() == UserDirectPermissionUpdateDTO.ChangeKind.MENU) {
                applyMenuChange(userId, change, menuRows.get(change.getMenuId()), operatorId, now);
                if (auditState != null) {
                    auditState.recordGrantChange(AUDIT_SOURCE_USER_DIRECT, userId, "menu:" + change.getMenuId(),
                            change.getBeforeMenu(), change.getAfterMenu());
                }
            } else if (change.getKind() == UserDirectPermissionUpdateDTO.ChangeKind.DATA_SCOPE) {
                UserDirectPermissionEntity existingScope = scopeRows.get(change.getDataScopeType());
                RoleDataScopeVO beforeScope = (existingScope != null
                        && DeletedEnum.NOT_DELETED.getValue().equals(existingScope.getDeleted()))
                        ? normalizeEntityScope(existingScope) : null;
                RoleDataScopeVO afterScope = normalizedAfterScopes.get(change.getDataScopeType());
                UserDirectPermissionEntity scopeTemplate = UserDirectPermissionEntity.builder()
                        .userId(userId)
                        .dataScopeType(change.getDataScopeType())
                        .createBy(operatorId)
                        .createTime(now)
                        .updateBy(operatorId)
                        .updateTime(now)
                        .build();
                applyScopeChange(existingScope, scopeTemplate, afterScope);
                if (auditState != null) {
                    auditState.recordGrantChange(AUDIT_SOURCE_USER_DIRECT, userId,
                            "dataScope:" + change.getDataScopeType(),
                            toAuditScopeMap(beforeScope), toAuditScopeMap(afterScope));
                }
            } else if (change.getKind() == UserDirectPermissionUpdateDTO.ChangeKind.FIELD) {
                applyFieldChange(userId, change, fieldActionRows, operatorId, now);
                if (auditState != null) {
                    auditState.recordGrantChange(
                            AUDIT_SOURCE_USER_DIRECT,
                            userId,
                            change.getResourceCode() + "." + change.getFieldCode(),
                            buildAuditFieldMap(Boolean.TRUE.equals(change.getBeforeField().getCanView()),
                                    Boolean.TRUE.equals(change.getBeforeField().getCanEdit())),
                            buildAuditFieldMap(Boolean.TRUE.equals(change.getAfterField().getCanView()),
                                    Boolean.TRUE.equals(change.getAfterField().getCanEdit()))
                    );
                }
            }
        }

        // 个人授权变更仅影响目标员工本人，在事务提交后统一执行换代清缓存
        sessionRevocationService.refreshPermissionsAfterCommit(List.of(lockedTarget));
        // 从数据库重读最新有效个人授权并重算有效权限集合，不回传目录且不读写目标登录缓存
        List<UserDirectPermissionEntity> latestRows = super.baseMapper.listByUser(userId, false);
        log.info("个人授权 - 保存变更完成, userId: {}", userId);
        return buildSaveResult(lockedTarget, latestRows);
    }

    /**
     * 校验目标员工主键为有效正整数。
     *
     * <p>执行流程：步骤一 -> 员工主键为空或非正数时记录错误并抛出参数错误异常。</p>
     *
     * @param userId 目标员工主键
     */
    private void validateUserId(Long userId) {
        if (userId == null || userId < MIN_VALID_ID) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "用户ID无效");
            log.error("个人授权 - 目标用户主键无效, userId: {}", userId, exception);
            throw exception;
        }
    }

    /**
     * 校验个人授权保存请求的完整性、定位唯一性及三类前后值合法性，并预先规范化所有非空目标范围项。
     *
     * <p>执行流程：步骤一 -> 校验请求体、目标用户主键与非空变更列表 ->
     * 步骤二 -> 逐项检查解析错误、before/after 键存在性、定位唯一性 ->
     * 步骤三 -> 按菜单、数据范围、字段维度校验值合法性（范围目标值调用 DataScopeService.normalizeScope 校验部门存在性） ->
     * 步骤四 -> 返回按业务类型索引的规范化目标范围映射。</p>
     *
     * @param body 保存请求对象
     * @return 按业务类型编码索引的规范化目标范围映射（目标为撤销 {@code null} 时不收录）
     */
    private Map<Integer, RoleDataScopeVO> validateAndPrepareRequest(UserDirectPermissionUpdateDTO body) {
        if (body == null) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "请求参数不能为空");
            log.error("个人授权 - 请求体为空, userId: {}", (Object) null, exception);
            throw exception;
        }
        validateUserId(body.getUserId());
        if (body.getChanges() == null || body.getChanges().isEmpty()) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "个人授权变更项不能为空");
            log.error("个人授权 - 变更项为空, userId: {}", body.getUserId(), exception);
            throw exception;
        }
        // 分别追踪三类维度的定位键，防止同批次内对同一授权项重复提交
        Set<Long> seenMenus = new HashSet<>();
        Set<Integer> seenScopeTypes = new HashSet<>();
        Set<String> seenFields = new HashSet<>();
        // 保存目标非空范围经 DataScopeService 校验并规范化后的结果，避免重复查库校验部门
        Map<Integer, RoleDataScopeVO> normalizedAfterScopes = new HashMap<>();

        for (UserDirectPermissionUpdateDTO.ChangeItem change : body.getChanges()) {
            if (change == null) {
                throw paramError("个人授权变更项不能为空", body.getUserId());
            }
            if (StringUtils.isNotBlank(change.getInvalidReason())) {
                throw paramError(change.getInvalidReason(), body.getUserId());
            }
            if (!change.isBeforePresent() || !change.isAfterPresent()) {
                throw paramError("变更项必须同时提供before和after", body.getUserId());
            }
            if (change.getKind() == null) {
                throw paramError("变更项必须且仅能指定一组定位属性", body.getUserId());
            }
            if (change.getKind() == UserDirectPermissionUpdateDTO.ChangeKind.MENU) {
                validateMenuChangeItem(change, seenMenus, body.getUserId());
            } else if (change.getKind() == UserDirectPermissionUpdateDTO.ChangeKind.DATA_SCOPE) {
                RoleDataScopeVO normalizedAfter = validateScopeChangeItem(change, seenScopeTypes, body.getUserId());
                if (normalizedAfter != null) {
                    normalizedAfterScopes.put(change.getDataScopeType(), normalizedAfter);
                }
            } else if (change.getKind() == UserDirectPermissionUpdateDTO.ChangeKind.FIELD) {
                validateFieldChangeItem(change, seenFields, body.getUserId());
            }
        }
        return normalizedAfterScopes;
    }

    /**
     * 校验单条菜单类变更项的主键、唯一性与前后布尔值。
     *
     * <p>执行流程：步骤一 -> 校验 menuId 为正整数且未重复 -> 步骤二 -> 校验前后布尔值均非空。</p>
     *
     * @param change    菜单变更项
     * @param seenMenus 本批次已出现菜单主键集合
     * @param userId    目标员工主键
     */
    private void validateMenuChangeItem(UserDirectPermissionUpdateDTO.ChangeItem change,
                                        Set<Long> seenMenus,
                                        Long userId) {
        if (change.getMenuId() == null || change.getMenuId() < MIN_VALID_ID) {
            throw paramError("菜单ID无效", userId);
        }
        if (!seenMenus.add(change.getMenuId())) {
            throw paramError("存在重复的菜单变更项", userId);
        }
        if (change.getBeforeMenu() == null || change.getAfterMenu() == null) {
            throw paramError("菜单变更项的before和after必须为布尔值", userId);
        }
    }

    /**
     * 校验单条数据范围变更项的业务类型、唯一性及前后范围结构，并返回规范化后的目标范围。
     *
     * <p>执行流程：步骤一 -> 校验业务类型在枚举内且未重复 ->
     * 步骤二 -> 若 before 非空则校验其可见范围与部门 ID 格式合法 ->
     * 步骤三 -> 若 after 非空则委托 DataScopeService.normalizeScope 核实部门存在性并规范化返回。</p>
     *
     * @param change         数据范围变更项
     * @param seenScopeTypes 本批次已出现业务类型集合
     * @param userId         目标员工主键
     * @return 规范化后的目标范围对象；目标为撤销时返回 {@code null}
     */
    private RoleDataScopeVO validateScopeChangeItem(UserDirectPermissionUpdateDTO.ChangeItem change,
                                                    Set<Integer> seenScopeTypes,
                                                    Long userId) {
        Integer scopeType = change.getDataScopeType();
        if (!isSupportedDataScopeType(scopeType)) {
            throw paramError("数据范围类型无效", userId);
        }
        if (!seenScopeTypes.add(scopeType)) {
            throw paramError("存在重复的数据范围变更项", userId);
        }
        // 原值非空时校验枚举与指定部门正整数格式（不强制已存历史部门仍存在，保证可撤销历史范围）
        if (change.getBeforeScope() != null) {
            normalizeScopeWithoutDbCheck(scopeType, change.getBeforeScope().getViewType(),
                    change.getBeforeScope().getDepartmentIds(), userId);
        }
        // 目标值非空时完整核实业务类型、可见范围、指定部门非空及部门存在性
        if (change.getAfterScope() != null) {
            return dataScopeService.normalizeScope(scopeType, change.getAfterScope().getViewType(),
                    change.getAfterScope().getDepartmentIds());
        }
        return null;
    }

    /**
     * 校验单条字段类变更项的定位唯一性、字段登记存在性、只改不看与只读字段修改限制。
     *
     * <p>执行流程：步骤一 -> 校验资源与字段标识非空、未重复且已登记在 FieldAccess 目录中 ->
     * 步骤二 -> 校验前后动作状态非空、不含仅修改不查看 ->
     * 步骤三 -> 禁止为只读业务字段授予修改权限。</p>
     *
     * @param change     字段变更项
     * @param seenFields 本批次已出现字段复合键集合
     * @param userId     目标员工主键
     */
    private void validateFieldChangeItem(UserDirectPermissionUpdateDTO.ChangeItem change,
                                         Set<String> seenFields,
                                         Long userId) {
        if (StringUtils.isBlank(change.getResourceCode()) || StringUtils.isBlank(change.getFieldCode())) {
            throw paramError("字段变更项缺少资源或字段标识", userId);
        }
        String locator = change.getResourceCode() + "\0" + change.getFieldCode();
        if (!seenFields.add(locator)) {
            throw paramError("存在重复的字段权限变更项", userId);
        }
        // 核实字段已登记于全局字段声明注册表
        FieldAccess.Definition definition = fieldAccess.definition(change.getResourceCode(), change.getFieldCode());
        if (definition == null) {
            throw paramError("未知的业务字段标识", userId);
        }
        UserDirectPermissionUpdateDTO.FieldState before = change.getBeforeField();
        UserDirectPermissionUpdateDTO.FieldState after = change.getAfterField();
        if (before == null || after == null
                || before.getCanView() == null || before.getCanEdit() == null
                || after.getCanView() == null || after.getCanEdit() == null) {
            throw paramError("字段变更项的before和after状态不完整", userId);
        }
        if ((Boolean.TRUE.equals(before.getCanEdit()) && !Boolean.TRUE.equals(before.getCanView()))
                || (Boolean.TRUE.equals(after.getCanEdit()) && !Boolean.TRUE.equals(after.getCanView()))) {
            throw paramError("字段修改权限不能脱离查看权限单独授予", userId);
        }
        if (!definition.editable() && Boolean.TRUE.equals(after.getCanEdit())) {
            throw paramError("只读业务字段不允许授予修改权限", userId);
        }
    }

    /**
     * 收集本次个人授权保存中目标为授予的菜单主键（去重并升序排列），用于进入员工锁前统一先锁菜单。
     *
     * <p>执行流程：步骤一 -> 遍历变更项提取目标为 true 的菜单主键 -> 步骤二 -> 按自然升序返回集合。</p>
     *
     * @param changes 本次个人授权变更列表
     * @return 按主键升序排列的待授予菜单主键集合
     */
    private Set<Long> collectGrantMenuIds(List<UserDirectPermissionUpdateDTO.ChangeItem> changes) {
        Set<Long> menuIds = new TreeSet<>();
        for (UserDirectPermissionUpdateDTO.ChangeItem change : changes) {
            if (change.getKind() == UserDirectPermissionUpdateDTO.ChangeKind.MENU
                    && Boolean.TRUE.equals(change.getAfterMenu())) {
                menuIds.add(change.getMenuId());
            }
        }
        return menuIds;
    }

    /**
     * 按主键升序锁定相关未删除菜单记录并建立按主键索引。
     *
     * <p>执行流程：步骤一 -> 集合为空时直接返回空映射 ->
     * 步骤二 -> 调用 menuDao.lockByIds 加行锁读取并转换为按主键索引的映射。</p>
     *
     * @param sortedMenuIds 已按升序去重的菜单主键集合
     * @return 锁定的有效菜单实体映射
     */
    private Map<Long, MenuEntity> lockMenusByAscendingIds(Set<Long> sortedMenuIds) {
        Map<Long, MenuEntity> result = new HashMap<>();
        if (sortedMenuIds.isEmpty()) {
            return result;
        }
        // 按升序一次性锁定相关菜单，与菜单删除、停用事务形成严格互斥
        List<MenuEntity> menus = menuDao.lockByIds(sortedMenuIds);
        if (menus != null) {
            for (MenuEntity menu : menus) {
                if (menu != null && menu.getId() != null) {
                    result.put(menu.getId(), menu);
                }
            }
        }
        return result;
    }

    /**
     * 将锁读得到的个人授权全量行（含已撤销行）分别按菜单、数据范围和字段动作建立索引。
     *
     * <p>执行流程：步骤一 -> 遍历每条记录，按非空授权组写入对应哈希索引。</p>
     *
     * @param rows            锁读得到的个人授权明细列表
     * @param menuRows        菜单主键到记录的映射
     * @param scopeRows       业务类型到记录的映射
     * @param fieldActionRows 字段动作复合键到记录的映射
     */
    private void indexDirectRows(List<UserDirectPermissionEntity> rows,
                                 Map<Long, UserDirectPermissionEntity> menuRows,
                                 Map<Integer, UserDirectPermissionEntity> scopeRows,
                                 Map<String, UserDirectPermissionEntity> fieldActionRows) {
        if (rows == null) {
            return;
        }
        for (UserDirectPermissionEntity row : rows) {
            if (row == null) {
                continue;
            }
            if (row.getMenuId() != null) {
                menuRows.put(row.getMenuId(), row);
            } else if (row.getDataScopeType() != null) {
                scopeRows.put(row.getDataScopeType(), row);
            } else if (row.getResourceCode() != null && row.getFieldCode() != null && row.getActionType() != null) {
                fieldActionRows.put(buildFieldActionKey(row.getResourceCode(), row.getFieldCode(), row.getActionType()), row);
            }
        }
    }

    /**
     * 在锁内校验单条菜单类个人授权原值与拟新授菜单有效性，返回是否存在实际前后差异。
     *
     * <p>执行流程：步骤一 -> 核对当前有效状态与 beforeMenu 一致，不符抛 30038 ->
     * 步骤二 -> 前后相同时返回 false；拟新授时复核锁后菜单有效且为页面或操作后返回 true。</p>
     *
     * @param userId      目标员工主键
     * @param change      菜单变更项
     * @param existing    锁读的菜单行（可为空或已撤销）
     * @param lockedMenus 锁定的菜单实体映射
     * @return 存在实际差异返回 {@code true}
     */
    private boolean verifyMenuChange(Long userId,
                                     UserDirectPermissionUpdateDTO.ChangeItem change,
                                     UserDirectPermissionEntity existing,
                                     Map<Long, MenuEntity> lockedMenus) {
        boolean currentGranted = existing != null && DeletedEnum.NOT_DELETED.getValue().equals(existing.getDeleted());
        // 只核对个人直接授权原值，原值过期一律返回 30038
        if (!Boolean.valueOf(currentGranted).equals(change.getBeforeMenu())) {
            throw conflictError(userId);
        }
        if (Boolean.valueOf(currentGranted).equals(change.getAfterMenu())) {
            return false;
        }
        if (Boolean.TRUE.equals(change.getAfterMenu())) {
            verifyGrantableMenu(lockedMenus.get(change.getMenuId()), change.getMenuId(), userId);
        }
        return true;
    }

    /**
     * 在锁内校验单条数据范围类个人授权原值，返回是否存在实际前后差异。
     *
     * <p>执行流程：步骤一 -> 规范化数据库当前有效范围与 beforeScope 并比对，不符抛 30038 ->
     * 步骤二 -> 比对当前有效范围与 afterScope 是否不同。</p>
     *
     * @param userId     目标员工主键
     * @param change     范围变更项
     * @param afterScope 规范化目标范围（撤销为 {@code null}）
     * @param existing   锁读的范围行（可为空或已撤销）
     * @return 存在实际差异返回 {@code true}
     */
    private boolean verifyScopeChange(Long userId,
                                      UserDirectPermissionUpdateDTO.ChangeItem change,
                                      RoleDataScopeVO afterScope,
                                      UserDirectPermissionEntity existing) {
        RoleDataScopeVO currentScope = (existing != null && DeletedEnum.NOT_DELETED.getValue().equals(existing.getDeleted()))
                ? normalizeEntityScope(existing) : null;
        RoleDataScopeVO beforeScope = change.getBeforeScope() == null ? null
                : normalizeScopeWithoutDbCheck(change.getDataScopeType(),
                change.getBeforeScope().getViewType(), change.getBeforeScope().getDepartmentIds(), userId);
        // 按规范化结构核对个人范围原值，明确区分 null 未设与 viewType=0 仅本人
        if (!scopesEqual(currentScope, beforeScope)) {
            throw conflictError(userId);
        }
        return !scopesEqual(currentScope, afterScope);
    }

    /**
     * 在锁内校验单条字段类个人授权原值，返回是否存在实际前后差异。
     *
     * <p>执行流程：步骤一 -> 读取当前有效查看与修改状态并与 beforeField 比对，不符抛 30038 ->
     * 步骤二 -> 返回与 afterField 是否存在差异。</p>
     *
     * @param userId          目标员工主键
     * @param change          字段变更项
     * @param fieldActionRows 个人字段动作行索引
     * @return 存在实际差异返回 {@code true}
     */
    private boolean verifyFieldChange(Long userId,
                                      UserDirectPermissionUpdateDTO.ChangeItem change,
                                      Map<String, UserDirectPermissionEntity> fieldActionRows) {
        boolean currentCanView = isFieldActionActive(fieldActionRows, change.getResourceCode(),
                change.getFieldCode(), FieldActionEnum.VIEW);
        boolean currentCanEdit = isFieldActionActive(fieldActionRows, change.getResourceCode(),
                change.getFieldCode(), FieldActionEnum.EDIT);
        if (!Boolean.valueOf(currentCanView).equals(change.getBeforeField().getCanView())
                || !Boolean.valueOf(currentCanEdit).equals(change.getBeforeField().getCanEdit())) {
            throw conflictError(userId);
        }
        return !Boolean.valueOf(currentCanView).equals(change.getAfterField().getCanView())
                || !Boolean.valueOf(currentCanEdit).equals(change.getAfterField().getCanEdit());
    }

    /**
     * 核实锁后拟授予的菜单实体存在、未删除、未停用且属于页面或操作类型。
     *
     * <p>执行流程：步骤一 -> 菜单不存在、已停用或非页面/操作类型时抛出 30001 参数异常阻止授权。</p>
     *
     * @param menu   已锁定的菜单实体
     * @param menuId 菜单主键
     * @param userId 目标员工主键
     */
    private void verifyGrantableMenu(MenuEntity menu, Long menuId, Long userId) {
        if (menu == null || DeletedEnum.DELETED.getValue().equals(menu.getDeleted())
                || Boolean.TRUE.equals(menu.getDisabledFlag())) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "所选菜单不存在或已停用，无法授予");
            log.error("个人授权 - 锁后核实菜单不可授予, menuId: {}", menuId, exception);
            throw exception;
        }
        if (!MenuTypeEnum.MENU.equalsValue(menu.getMenuType()) && !MenuTypeEnum.POINTS.equalsValue(menu.getMenuType())) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "个人授权仅允许授予页面或操作节点");
            log.error("个人授权 - 拒绝授予非页面操作类型的菜单, menuId: {}", menuId, exception);
            throw exception;
        }
    }

    /**
     * 持久化单条菜单类个人授权差异并核对影响行数。
     *
     * <p>执行流程：步骤一 -> 授予分支：存在已撤销历史行则按原主键恢复，否则插入新行 ->
     * 步骤二 -> 撤销分支：按主键与所属用户条件更新为已撤销并核对影响行数等于 1。</p>
     *
     * @param userId     目标员工主键
     * @param change     菜单变更项
     * @param existing   锁读得到的菜单记录（可为空或已撤销）
     * @param operatorId 当前操作人主键
     * @param now        当前业务时间
     */
    private void applyMenuChange(Long userId,
                                 UserDirectPermissionUpdateDTO.ChangeItem change,
                                 UserDirectPermissionEntity existing,
                                 Long operatorId,
                                 LocalDateTime now) {
        Long menuId = change.getMenuId();
        boolean afterGranted = Boolean.TRUE.equals(change.getAfterMenu());
        if (afterGranted) {
            if (existing != null) {
                // 复用已撤销历史行的原主键恢复菜单授权
                UserDirectPermissionEntity restoreRow = UserDirectPermissionEntity.builder()
                        .id(existing.getId())
                        .userId(userId)
                        .updateBy(operatorId)
                        .updateTime(now)
                        .build();
                requireSingleRowAffected(super.baseMapper.restore(restoreRow), userId, "恢复个人菜单授权失败");
            } else {
                // 首次授予该菜单时插入新行
                UserDirectPermissionEntity insertedRow = UserDirectPermissionEntity.builder()
                        .userId(userId)
                        .menuId(menuId)
                        .deleted(DeletedEnum.NOT_DELETED.getValue())
                        .createBy(operatorId)
                        .createTime(now)
                        .updateBy(operatorId)
                        .updateTime(now)
                        .build();
                requireSingleRowAffected(super.baseMapper.insert(insertedRow), userId, "新增个人菜单授权失败");
            }
            return;
        }
        if (existing == null || !DeletedEnum.NOT_DELETED.getValue().equals(existing.getDeleted())) {
            throw conflictError(userId);
        }
        revokeDirectRow(existing.getId(), userId, operatorId, now);
    }

    /**
     * 持久化单条数据范围类个人授权差异并核对影响行数。
     *
     * <p>执行流程：步骤一 -> 撤销分支（afterScope 为 null）：条件撤销当前有效行 ->
     * 步骤二 -> 有效修改分支（当前存在有效行）：使用带实体条件更新并显式置空非指定部门的 department_ids ->
     * 步骤三 -> 恢复或新增分支：存在已撤销行则按原主键恢复并写入新范围值，否则插入新行 ->
     * 步骤四 -> 任一步校验影响行数等于 1。</p>
     *
     * @param existing   锁读得到的范围记录（可为空或已撤销）
     * @param template   承载 userId、dataScopeType 及审计列的实体模板
     * @param afterScope 规范化后的目标范围对象，撤销时为 {@code null}
     */
    private void applyScopeChange(UserDirectPermissionEntity existing,
                                  UserDirectPermissionEntity template,
                                  RoleDataScopeVO afterScope) {
        Long userId = template.getUserId();
        if (afterScope == null) {
            // 明确撤销该业务的个人直接数据范围
            if (existing == null || !DeletedEnum.NOT_DELETED.getValue().equals(existing.getDeleted())) {
                throw conflictError(userId);
            }
            revokeDirectRow(existing.getId(), userId, template.getUpdateBy(), template.getUpdateTime());
            return;
        }
        // 仅当可见范围为指定部门时持久化非空部门数组，其他范围统一落库为 NULL
        List<Long> storedDepartmentIds = DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.equalsValue(afterScope.getViewType())
                ? new ArrayList<>(afterScope.getDepartmentIds()) : null;
        if (existing != null && DeletedEnum.NOT_DELETED.getValue().equals(existing.getDeleted())) {
            // 带实体与前置 viewType 条件更新，配合显式置空避免框架忽略 null 导致旧部门列表残留
            UserDirectPermissionEntity updateEntity = UserDirectPermissionEntity.builder()
                    .viewType(afterScope.getViewType())
                    .departmentIds(storedDepartmentIds)
                    .updateBy(template.getUpdateBy())
                    .updateTime(template.getUpdateTime())
                    .build();
            LambdaUpdateWrapper<UserDirectPermissionEntity> updateWrapper = Wrappers.lambdaUpdate(UserDirectPermissionEntity.class)
                    .eq(UserDirectPermissionEntity::getId, existing.getId())
                    .eq(UserDirectPermissionEntity::getUserId, userId)
                    .eq(UserDirectPermissionEntity::getViewType, existing.getViewType())
                    .set(storedDepartmentIds == null, UserDirectPermissionEntity::getDepartmentIds, null);
            requireSingleRowAffected(super.baseMapper.update(updateEntity, updateWrapper), userId, "更新个人数据范围授权失败");
        } else if (existing != null) {
            // 复用已撤销历史行的原主键恢复并写入最新数据范围配置
            UserDirectPermissionEntity restoreRow = UserDirectPermissionEntity.builder()
                    .id(existing.getId())
                    .userId(userId)
                    .viewType(afterScope.getViewType())
                    .departmentIds(storedDepartmentIds)
                    .updateBy(template.getUpdateBy())
                    .updateTime(template.getUpdateTime())
                    .build();
            requireSingleRowAffected(super.baseMapper.restore(restoreRow), userId, "恢复个人数据范围授权失败");
        } else {
            // 首次为该业务配置个人数据范围时插入新行
            UserDirectPermissionEntity insertedRow = UserDirectPermissionEntity.builder()
                    .userId(userId)
                    .dataScopeType(template.getDataScopeType())
                    .viewType(afterScope.getViewType())
                    .departmentIds(storedDepartmentIds)
                    .deleted(DeletedEnum.NOT_DELETED.getValue())
                    .createBy(template.getCreateBy())
                    .createTime(template.getCreateTime())
                    .updateBy(template.getUpdateBy())
                    .updateTime(template.getUpdateTime())
                    .build();
            requireSingleRowAffected(super.baseMapper.insert(insertedRow), userId, "新增个人数据范围授权失败");
        }
    }

    /**
     * 持久化单条字段类个人授权差异（分别处理查看与修改两个动作）。
     *
     * <p>执行流程：步骤一 -> 对有差异的 VIEW 与 EDIT 动作分别构造实体模板并委托 applySingleFieldAction 持久化。</p>
     *
     * @param userId          目标员工主键
     * @param change          字段变更项
     * @param fieldActionRows 个人字段动作行索引
     * @param operatorId      当前操作人主键
     * @param now             当前业务时间
     */
    private void applyFieldChange(Long userId,
                                  UserDirectPermissionUpdateDTO.ChangeItem change,
                                  Map<String, UserDirectPermissionEntity> fieldActionRows,
                                  Long operatorId,
                                  LocalDateTime now) {
        boolean beforeView = Boolean.TRUE.equals(change.getBeforeField().getCanView());
        boolean afterView = Boolean.TRUE.equals(change.getAfterField().getCanView());
        if (beforeView != afterView) {
            UserDirectPermissionEntity viewExisting = fieldActionRows.get(
                    buildFieldActionKey(change.getResourceCode(), change.getFieldCode(), FieldActionEnum.VIEW.getValue()));
            UserDirectPermissionEntity viewTemplate = buildFieldTemplate(
                    userId, change.getResourceCode(), change.getFieldCode(), FieldActionEnum.VIEW, operatorId);
            viewTemplate.setCreateTime(now);
            viewTemplate.setUpdateTime(now);
            applySingleFieldAction(viewExisting, viewTemplate, afterView);
        }
        boolean beforeEdit = Boolean.TRUE.equals(change.getBeforeField().getCanEdit());
        boolean afterEdit = Boolean.TRUE.equals(change.getAfterField().getCanEdit());
        if (beforeEdit != afterEdit) {
            UserDirectPermissionEntity editExisting = fieldActionRows.get(
                    buildFieldActionKey(change.getResourceCode(), change.getFieldCode(), FieldActionEnum.EDIT.getValue()));
            UserDirectPermissionEntity editTemplate = buildFieldTemplate(
                    userId, change.getResourceCode(), change.getFieldCode(), FieldActionEnum.EDIT, operatorId);
            editTemplate.setCreateTime(now);
            editTemplate.setUpdateTime(now);
            applySingleFieldAction(editExisting, editTemplate, afterEdit);
        }
    }

    /**
     * 构造个人字段动作持久化实体模板。
     *
     * <p>执行流程：步骤一 -> 填充用户、资源、字段、动作及审计操作人后返回实体。</p>
     *
     * @param userId       目标员工主键
     * @param resourceCode 资源标识
     * @param fieldCode    字段标识
     * @param action       字段动作枚举
     * @param operatorId   当前操作人主键
     * @return 个人字段动作实体模板
     */
    private UserDirectPermissionEntity buildFieldTemplate(Long userId,
                                                          String resourceCode,
                                                          String fieldCode,
                                                          FieldActionEnum action,
                                                          Long operatorId) {
        return UserDirectPermissionEntity.builder()
                .userId(userId)
                .resourceCode(resourceCode)
                .fieldCode(fieldCode)
                .actionType(action.getValue())
                .deleted(DeletedEnum.NOT_DELETED.getValue())
                .createBy(operatorId)
                .updateBy(operatorId)
                .build();
    }

    /**
     * 执行单个个人字段动作（查看或修改）的新增、同主键恢复或条件撤销并核对影响行数。
     *
     * <p>执行流程：步骤一 -> 授予分支：存在已撤销历史行则按原主键 restore，否则插入新行 ->
     * 步骤二 -> 撤销分支：带主键与用户条件撤销有效行并核对行数。</p>
     *
     * @param existing 锁读得到的既有记录（可为空或已撤销）
     * @param template 承载目标定位与审计字段的实体模板
     * @param grant    true 表示授予，false 表示撤销
     */
    private void applySingleFieldAction(UserDirectPermissionEntity existing,
                                        UserDirectPermissionEntity template,
                                        boolean grant) {
        Long userId = template.getUserId();
        if (grant) {
            if (existing != null) {
                UserDirectPermissionEntity restoreRow = UserDirectPermissionEntity.builder()
                        .id(existing.getId())
                        .userId(userId)
                        .updateBy(template.getUpdateBy())
                        .updateTime(template.getUpdateTime())
                        .build();
                requireSingleRowAffected(super.baseMapper.restore(restoreRow), userId, "恢复个人字段授权失败");
                return;
            }
            requireSingleRowAffected(super.baseMapper.insert(template), userId, "新增个人字段授权失败");
            return;
        }
        if (existing == null || !DeletedEnum.NOT_DELETED.getValue().equals(existing.getDeleted())) {
            throw conflictError(userId);
        }
        revokeDirectRow(existing.getId(), userId, template.getUpdateBy(), template.getUpdateTime());
    }

    /**
     * 按原主键、目标用户与逻辑未删除前提条件撤销单条个人直接授权行并核对受影响行数。
     *
     * <p>执行流程：步骤一 -> 构造带主键和所属用户条件的更新包装器 ->
     * 步骤二 -> 执行更新并校验受影响行数为 1。</p>
     *
     * @param rowId      待撤销授权行主键
     * @param userId     所属员工主键
     * @param operatorId 当前操作人主键
     * @param now        当前业务时间
     */
    private void revokeDirectRow(Long rowId, Long userId, Long operatorId, LocalDateTime now) {
        LambdaUpdateWrapper<UserDirectPermissionEntity> revokeWrapper = Wrappers.lambdaUpdate(UserDirectPermissionEntity.class)
                .set(UserDirectPermissionEntity::getDeleted, DeletedEnum.DELETED.getValue())
                .set(UserDirectPermissionEntity::getUpdateBy, operatorId)
                .set(UserDirectPermissionEntity::getUpdateTime, now)
                .eq(UserDirectPermissionEntity::getId, rowId)
                .eq(UserDirectPermissionEntity::getUserId, userId);
        requireSingleRowAffected(super.baseMapper.update(null, revokeWrapper), userId, "撤销个人授权行失败");
    }

    /**
     * 校验单步写入精确命中 1 行，否则记录错误并抛出冲突异常触发事务整体回滚。
     *
     * <p>执行流程：步骤一 -> 影响行数不为 1 时记录错误日志并抛出 AUTHORIZATION_CONFLICT 异常。</p>
     *
     * @param affected 实际受影响行数
     * @param userId   目标员工主键
     * @param reason   失败说明
     */
    private void requireSingleRowAffected(int affected, Long userId, String reason) {
        if (affected != 1) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.AUTHORIZATION_CONFLICT, "个人授权状态已变化，请刷新后重试");
            log.error("个人授权 - {}, userId: {}", reason, userId, exception);
            throw exception;
        }
    }

    /**
     * 组装保存接口返回视图（仅含 {@code userId} 及最新重算的个人与有效两组权限，目录保持 {@code null} 不回传）。
     *
     * <p>执行流程：步骤一 -> 从数据库最新有效个人授权组装 directPermissions ->
     * 步骤二 -> 调用 buildEffectiveGrantSet 按目标身份重算 effectivePermissions ->
     * 步骤三 -> 返回目录字段为空的视图对象。</p>
     *
     * @param target     目标员工实体
     * @param activeRows 目标员工最新有效个人授权行
     * @return 保存接口响应视图
     */
    private UserDirectPermissionVO buildSaveResult(UserEntity target, List<UserDirectPermissionEntity> activeRows) {
        UserDirectPermissionVO.PermissionGrantSet directPermissions = buildDirectGrantSet(activeRows);
        UserDirectPermissionVO.PermissionGrantSet effectivePermissions = buildEffectiveGrantSet(target);
        return new UserDirectPermissionVO(
                target.getId(),
                null,
                null,
                null,
                directPermissions,
                effectivePermissions
        );
    }

    /**
     * 从全局字段注册目录构建仅含元数据的字段分组列表（不含任何个人勾选值）。
     *
     * <p>执行流程：步骤一 -> 遍历 FieldAccess.catalog() 按资源标识归组并保持目录顺序 -> 步骤二 -> 返回分组列表。</p>
     *
     * @return 字段目录分组列表
     */
    private List<UserDirectPermissionVO.FieldGroup> buildFieldCatalogGroups() {
        Map<String, UserDirectPermissionVO.FieldGroup> groupMap = new LinkedHashMap<>();
        for (FieldAccess.Definition definition : fieldAccess.catalog()) {
            UserDirectPermissionVO.FieldGroup group = groupMap.computeIfAbsent(
                    definition.resourceCode(),
                    code -> new UserDirectPermissionVO.FieldGroup(code, definition.resourceName(), new ArrayList<>())
            );
            group.getFields().add(new UserDirectPermissionVO.FieldItem(
                    definition.fieldCode(),
                    definition.fieldName(),
                    definition.editable()
            ));
        }
        return new ArrayList<>(groupMap.values());
    }

    /**
     * 将目标员工当前有效的个人直接授权行整理为强类型三维度授权集合。
     *
     * <p>执行流程：步骤一 -> 分离菜单、数据范围和字段动作有效行 ->
     * 步骤二 -> 菜单按主键去重升序，范围按业务类型升序并规范化部门集合，字段按目录顺序合并查看与修改标记 ->
     * 步骤三 -> 返回三数组均非空的 PermissionGrantSet。</p>
     *
     * @param activeRows 个人直接授权有效行列表
     * @return 规范化后的个人直接授权集合
     */
    private UserDirectPermissionVO.PermissionGrantSet buildDirectGrantSet(List<UserDirectPermissionEntity> activeRows) {
        Set<Long> menuIds = new TreeSet<>();
        Map<Integer, RoleDataScopeVO> scopesByType = new TreeMap<>();
        Set<String> viewFieldKeys = new HashSet<>();
        Set<String> editFieldKeys = new HashSet<>();

        if (activeRows != null) {
            for (UserDirectPermissionEntity row : activeRows) {
                if (row == null || !DeletedEnum.NOT_DELETED.getValue().equals(row.getDeleted())) {
                    continue;
                }
                if (row.getMenuId() != null && row.getMenuId() >= MIN_VALID_ID) {
                    menuIds.add(row.getMenuId());
                } else if (row.getDataScopeType() != null && row.getViewType() != null) {
                    scopesByType.put(row.getDataScopeType(), normalizeEntityScope(row));
                } else if (row.getResourceCode() != null && row.getFieldCode() != null && row.getActionType() != null) {
                    String key = row.getResourceCode() + "\0" + row.getFieldCode();
                    if (FieldActionEnum.VIEW.equalsValue(row.getActionType())) {
                        viewFieldKeys.add(key);
                    } else if (FieldActionEnum.EDIT.equalsValue(row.getActionType())) {
                        editFieldKeys.add(key);
                    }
                }
            }
        }
        // 按字段注册目录顺序组装已授个人字段权限，未授字段省略
        List<UserPermission.FieldGrant> fieldGrants = new ArrayList<>();
        for (FieldAccess.Definition definition : fieldAccess.catalog()) {
            String key = definition.resourceCode() + "\0" + definition.fieldCode();
            boolean canEdit = definition.editable() && editFieldKeys.contains(key);
            boolean canView = viewFieldKeys.contains(key) || canEdit;
            if (canView) {
                fieldGrants.add(new UserPermission.FieldGrant(
                        definition.resourceCode(), definition.fieldCode(), true, canEdit));
            }
        }
        return new UserDirectPermissionVO.PermissionGrantSet(
                new ArrayList<>(menuIds),
                new ArrayList<>(scopesByType.values()),
                fieldGrants
        );
    }

    /**
     * 按目标员工当下身份从数据库实时计算其只读有效权限集合，不读写登录缓存。
     *
     * <p>执行流程：步骤一 -> 调用 LoginManager.resolveUserPermission(target.id) 实时合并四维权限 ->
     * 步骤二 -> 遍历全部业务类型调用 DataScopeResolver.resolveFor 与 toEffectiveScopeRules 按目标归属展开范围 ->
     * 步骤三 -> 整理菜单、展开范围和字段授权列表并返回三数组均非空的集合。</p>
     *
     * @param target 目标员工实体
     * @return 实时重算的有效权限集合
     */
    private UserDirectPermissionVO.PermissionGrantSet buildEffectiveGrantSet(UserEntity target) {
        // 实时从数据库合并目标账号的全部有效角色与个人授权，不触碰 Redis 缓存
        UserPermission effective = loginManager.resolveUserPermission(target.getId());
        List<Long> menuIdList = effective == null || effective.getMenuIdList() == null
                ? new ArrayList<>() : new ArrayList<>(effective.getMenuIdList());

        // 按目录排序逐业务使用目标账号归属展开有效范围（ALL 单列 10，其余分别拆为 0 本人与 3 非空部门）
        List<RoleDataScopeVO> effectiveScopes = new ArrayList<>();
        List<DataScopeTypeEnum> sortedScopeTypes = Arrays.stream(DataScopeTypeEnum.values())
                .sorted(Comparator.comparing(DataScopeTypeEnum::getSort))
                .toList();
        for (DataScopeTypeEnum scopeType : sortedScopeTypes) {
            ResolvedDataScope resolved = dataScopeResolver.resolveFor(target, scopeType, effective);
            List<UserPermission.ScopeRule> rules = dataScopeResolver.toEffectiveScopeRules(scopeType, resolved);
            for (UserPermission.ScopeRule rule : rules) {
                RoleDataScopeVO vo = new RoleDataScopeVO();
                vo.setDataScopeType(rule.getDataScopeType());
                vo.setViewType(rule.getViewType());
                vo.setDepartmentIds(rule.getDepartmentIds() == null ? new ArrayList<>() : new ArrayList<>(rule.getDepartmentIds()));
                effectiveScopes.add(vo);
            }
        }
        List<UserPermission.FieldGrant> fieldPermissions = effective == null || effective.getFieldPermissions() == null
                ? new ArrayList<>() : new ArrayList<>(effective.getFieldPermissions());
        return new UserDirectPermissionVO.PermissionGrantSet(menuIdList, effectiveScopes, fieldPermissions);
    }

    /**
     * 将数据库持久化的数据范围实体规范化为展示和比较使用的 {@link RoleDataScopeVO}。
     *
     * <p>执行流程：步骤一 -> 复制业务类型与可见范围 ->
     * 步骤二 -> 指定部门去重升序排列，其他范围统一返回空列表。</p>
     *
     * @param row 个人授权范围实体
     * @return 规范化后的范围视图对象
     */
    private RoleDataScopeVO normalizeEntityScope(UserDirectPermissionEntity row) {
        RoleDataScopeVO vo = new RoleDataScopeVO();
        vo.setDataScopeType(row.getDataScopeType());
        vo.setViewType(row.getViewType());
        if (DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.equalsValue(row.getViewType()) && row.getDepartmentIds() != null) {
            List<Long> sortedIds = row.getDepartmentIds().stream()
                    .filter(id -> id != null && id >= MIN_VALID_ID)
                    .distinct()
                    .sorted()
                    .toList();
            vo.setDepartmentIds(new ArrayList<>(sortedIds));
        } else {
            vo.setDepartmentIds(new ArrayList<>());
        }
        return vo;
    }

    /**
     * 在不查询部门表的情况下校验并规范化单条范围原值，防止已删除历史部门阻断撤权。
     *
     * <p>执行流程：步骤一 -> 校验可见范围编码有效 ->
     * 步骤二 -> 指定部门校验非空正整数并去重排序，其他范围统一为空列表。</p>
     *
     * @param dataScopeType 业务类型编码
     * @param viewType      可见范围编码
     * @param departmentIds 原始部门主键列表
     * @param userId        目标员工主键
     * @return 规范化后的范围视图对象
     */
    private RoleDataScopeVO normalizeScopeWithoutDbCheck(Integer dataScopeType,
                                                         Integer viewType,
                                                         List<Long> departmentIds,
                                                         Long userId) {
        if (!isSupportedViewType(viewType)) {
            throw paramError("可见范围配置无效", userId);
        }
        RoleDataScopeVO vo = new RoleDataScopeVO();
        vo.setDataScopeType(dataScopeType);
        vo.setViewType(viewType);
        if (DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.equalsValue(viewType)) {
            if (departmentIds == null || departmentIds.isEmpty()
                    || departmentIds.stream().anyMatch(id -> id == null || id < MIN_VALID_ID)) {
                throw paramError("指定部门范围必须包含有效部门", userId);
            }
            vo.setDepartmentIds(new ArrayList<>(departmentIds.stream().distinct().sorted().toList()));
        } else {
            vo.setDepartmentIds(new ArrayList<>());
        }
        return vo;
    }

    /**
     * 比较两份规范化后的单业务范围对象是否语义完全一致（支持双方或单方为 {@code null}）。
     *
     * <p>执行流程：步骤一 -> 均为空返回 true，仅一方为空返回 false ->
     * 步骤二 -> 比对业务类型、可见范围及规范化部门列表是否相等。</p>
     *
     * @param left  左侧范围对象
     * @param right 右侧范围对象
     * @return 完全相等返回 {@code true}
     */
    private boolean scopesEqual(RoleDataScopeVO left, RoleDataScopeVO right) {
        if (left == null && right == null) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        return Objects.equals(left.getDataScopeType(), right.getDataScopeType())
                && Objects.equals(left.getViewType(), right.getViewType())
                && Objects.equals(left.getDepartmentIds(), right.getDepartmentIds());
    }

    /**
     * 判断指定个人字段动作当前在数据库中是否处于有效授予状态。
     *
     * <p>执行流程：步骤一 -> 按三段复合键查找实体 -> 步骤二 -> 存在且未删除返回 true。</p>
     *
     * @param fieldActionRows 锁读字段动作索引
     * @param resourceCode    资源标识
     * @param fieldCode       字段标识
     * @param action          字段动作枚举
     * @return 处于有效状态返回 {@code true}
     */
    private boolean isFieldActionActive(Map<String, UserDirectPermissionEntity> fieldActionRows,
                                        String resourceCode,
                                        String fieldCode,
                                        FieldActionEnum action) {
        UserDirectPermissionEntity row = fieldActionRows.get(
                buildFieldActionKey(resourceCode, fieldCode, action.getValue()));
        return row != null && DeletedEnum.NOT_DELETED.getValue().equals(row.getDeleted());
    }

    /**
     * 从包含历史撤销行的列表中筛选当前仍有效的记录。
     *
     * <p>执行流程：步骤一 -> 过滤 deleted=0 的记录并返回新列表。</p>
     *
     * @param rows 全量锁读记录列表
     * @return 有效记录列表
     */
    private List<UserDirectPermissionEntity> filterActiveRows(List<UserDirectPermissionEntity> rows) {
        List<UserDirectPermissionEntity> active = new ArrayList<>();
        if (rows == null) {
            return active;
        }
        for (UserDirectPermissionEntity row : rows) {
            if (row != null && DeletedEnum.NOT_DELETED.getValue().equals(row.getDeleted())) {
                active.add(row);
            }
        }
        return active;
    }

    /**
     * 校验业务类型编码是否在 {@link DataScopeTypeEnum} 已定义范围内。
     *
     * <p>执行流程：步骤一 -> 匹配枚举值并返回结果。</p>
     *
     * @param dataScopeType 业务类型编码
     * @return 合法返回 {@code true}
     */
    private boolean isSupportedDataScopeType(Integer dataScopeType) {
        if (dataScopeType == null) {
            return false;
        }
        return Arrays.stream(DataScopeTypeEnum.values()).anyMatch(type -> type.getValue().equals(dataScopeType));
    }

    /**
     * 校验数据可见范围编码是否在 {@link DataScopeViewTypeEnum} 已定义范围内。
     *
     * <p>执行流程：步骤一 -> 匹配枚举值并返回结果。</p>
     *
     * @param viewType 可见范围编码
     * @return 合法返回 {@code true}
     */
    private boolean isSupportedViewType(Integer viewType) {
        if (viewType == null) {
            return false;
        }
        return Arrays.stream(DataScopeViewTypeEnum.values()).anyMatch(type -> type.getValue().equals(viewType));
    }

    /**
     * 拼接字段动作内部索引复合键。
     *
     * <p>执行流程：步骤一 -> 以空字符拼接资源、字段与动作编码。</p>
     *
     * @param resourceCode 资源标识
     * @param fieldCode    字段标识
     * @param actionType   动作编码
     * @return 复合索引键
     */
    private String buildFieldActionKey(String resourceCode, String fieldCode, Integer actionType) {
        return resourceCode + "\0" + fieldCode + "\0" + actionType;
    }

    /**
     * 构造字段动作审计快照映射。
     *
     * <p>执行流程：步骤一 -> 写入 canView 与 canEdit 布尔值返回有序映射。</p>
     *
     * @param canView 是否可查看
     * @param canEdit 是否可修改
     * @return 审计映射
     */
    private Map<String, Boolean> buildAuditFieldMap(boolean canView, boolean canEdit) {
        Map<String, Boolean> map = new LinkedHashMap<>(2);
        map.put(AUDIT_KEY_CAN_VIEW, canView);
        map.put(AUDIT_KEY_CAN_EDIT, canEdit);
        return map;
    }

    /**
     * 构造数据范围审计快照映射，未设或撤销返回 {@code null}。
     *
     * <p>执行流程：步骤一 -> 范围为空返回 null，否则返回含 viewType 与 departmentIds 的映射。</p>
     *
     * @param scope 规范化范围对象
     * @return 审计快照或 {@code null}
     */
    private Map<String, Object> toAuditScopeMap(RoleDataScopeVO scope) {
        if (scope == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>(2);
        map.put(AUDIT_KEY_VIEW_TYPE, scope.getViewType());
        map.put(AUDIT_KEY_DEPARTMENT_IDS, scope.getDepartmentIds() == null ? List.of() : List.copyOf(scope.getDepartmentIds()));
        return map;
    }

    /**
     * 构造并记录参数错误异常（30001）。
     *
     * <p>执行流程：步骤一 -> 创建 PARAM_ERROR 业务异常并打印错误日志后返回。</p>
     *
     * @param message 错误说明
     * @param userId  目标员工主键
     * @return 业务参数异常
     */
    private BusinessException paramError(String message, Long userId) {
        BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, message);
        log.error("个人授权 - 参数校验失败, userId: {}", userId, exception);
        return exception;
    }

    /**
     * 构造并记录授权原值冲突异常（30038）。
     *
     * <p>执行流程：步骤一 -> 创建 AUTHORIZATION_CONFLICT 业务异常并打印错误日志后返回。</p>
     *
     * @param userId 目标员工主键
     * @return 授权冲突业务异常
     */
    private BusinessException conflictError(Long userId) {
        BusinessException exception = new BusinessException(
                UserErrorCode.AUTHORIZATION_CONFLICT, "个人授权配置已变化，请刷新后重新核对");
        log.error("个人授权 - 原值冲突拒绝保存, userId: {}", userId, exception);
        return exception;
    }

    /**
     * 获取当前 HTTP 请求绑定的审计状态对象，非 HTTP 场景返回 {@code null}。
     *
     * <p>执行流程：步骤一 -> 读取 RequestContextHolder -> 步骤二 -> 提取并返回 AuditRequestState。</p>
     *
     * @return 当前请求审计状态或 {@code null}
     */
    private AuditRequestState currentAuditState() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            Object state = attrs.getRequest().getAttribute(AuditRequestState.ATTRIBUTE);
            if (state instanceof AuditRequestState auditState) {
                return auditState;
            }
        }
        return null;
    }
}
