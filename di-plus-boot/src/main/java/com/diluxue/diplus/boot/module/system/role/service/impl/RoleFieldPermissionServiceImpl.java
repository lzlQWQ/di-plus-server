package com.diluxue.diplus.boot.module.system.role.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.permission.constant.FieldActionEnum;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.role.dao.RoleFieldPermissionDao;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleFieldPermissionUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleFieldPermissionEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleFieldPermissionVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleFieldPermissionService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * 角色字段权限领域服务实现，负责角色字段配置查询、按项原值校验与行锁并发保存及角色删除联动撤销。
 *
 * @author lzl
 * @since 2026/12/21
 */
@Slf4j
@Service
public class RoleFieldPermissionServiceImpl extends ServiceImpl<RoleFieldPermissionDao, RoleFieldPermissionEntity>
        implements RoleFieldPermissionService {

    /**
     * 有效业务主键的最小正整数边界。
     */
    private static final long MIN_VALID_ID = 1L;

    /** 单条 SQL 最多写入的字段动作行数，限制参数规模。 */
    private static final int FIELD_BATCH_SIZE = 500;

    /**
     * 审计差异明细中标识角色字段授权来源的固定编码。
     */
    private static final String AUDIT_SOURCE_ROLE_FIELD = "ROLE_FIELD";

    /**
     * 审计差异状态映射中的查看权限键名。
     */
    private static final String AUDIT_KEY_CAN_VIEW = "canView";

    /**
     * 审计差异状态映射中的修改权限键名。
     */
    private static final String AUDIT_KEY_CAN_EDIT = "canEdit";

    @Resource
    private RoleDao roleDao;

    @Resource
    private UserRoleDao userRoleDao;

    @Resource
    private FieldAccess fieldAccess;

    @Resource
    @Lazy
    private DataScopeResolver dataScopeResolver;

    @Resource
    @Lazy
    private UserService userService;

    @Resource
    private SessionRevocationService sessionRevocationService;

    /**
     * 查询指定角色的字段权限目录与本角色当前有效勾选状态。
     *
     * <p>执行流程：步骤一 -> 校验当前操作者管理端身份与角色主键合法性 ->
     * 步骤二 -> 查询目标角色确认其存在且未删除 ->
     * 步骤三 -> 读取该角色有效字段动作明细并按全局字段目录组装分组视图返回。</p>
     *
     * @param roleId 目标角色主键标识
     * @return 角色字段权限配置视图
     */
    @Override
    public RoleFieldPermissionVO query(Long roleId) {
        // 核实当前请求操作者为启用且未删除的平台管理员
        dataScopeResolver.requireAdmin();
        // 校验角色主键为有效正整数，拦截非法查询参数
        validateRoleId(roleId);
        // 记录角色字段权限查询入口日志，便于追踪配置访问
        log.info("角色字段权限 - 查询配置, roleId: {}", roleId);
        // 核实目标角色存在且未逻辑删除，避免为失效角色构造伪配置
        RoleEntity role = roleDao.selectById(roleId);
        if (role == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "角色不存在");
            log.error("角色字段权限 - 查询目标角色不存在, roleId: {}", roleId, exception);
            throw exception;
        }
        // 仅读取本角色当前有效的字段动作关系，不含其他角色或个人授权
        List<RoleFieldPermissionEntity> activeRows = super.baseMapper.listByRoles(List.of(roleId), false);
        // 按字段注册目录组装带勾选状态的配置分组视图
        return buildRoleFieldView(roleId, activeRows);
    }

    /**
     * 在同一数据库事务内锁定角色、逐项核对原值、按差异写入并登记受影响成员提交后权限刷新。
     *
     * <p>执行流程：步骤一 -> 核实操作者身份并逐项校验输入结构、重复定位、未知字段、只改不看及只读字段写约束 ->
     * 步骤二 -> 锁定未删除角色并锁读全部历史与有效字段动作行 ->
     * 步骤三 -> 逐项比对变更前原值，任一项过期均抛出 30038 整批拒绝 ->
     * 步骤四 -> 筛选实际有差异的变更项；全无差异时直接重读视图返回；存在差异时先复核会话，再分类批量新增、恢复或撤销并逐批核对影响行数 ->
     * 步骤五 -> 登记审计差异与该角色全部有效成员提交后权限刷新，重读最新有效配置并返回。</p>
     *
     * @param body 目标角色与本次字段权限变更项请求体
     * @return 保存后从数据库重读的完整角色字段权限配置视图
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleFieldPermissionVO update(RoleFieldPermissionUpdateDTO body) {
        // 核实当前操作者真实账号存在且启用，取得可信操作人主键
        UserEntity operator = dataScopeResolver.requireAdmin();
        // 校验请求体非空、角色主键有效以及全部变更项的定位与动作合法性
        validateUpdateRequest(body);
        // 目标角色主键标识，用于后续加锁、写入与受影响成员收集
        Long roleId = body.getRoleId();
        // 记录角色字段权限保存开始日志，便于按角色追踪并发保存
        log.info("角色字段权限 - 保存变更开始, roleId: {}", roleId);
        // 按主键加行锁锁定未删除角色，保证首次授权也能与其他并发保存串行执行
        RoleEntity lockedRole = roleDao.lockById(roleId);
        if (lockedRole == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "角色不存在");
            log.error("角色字段权限 - 锁定目标角色不存在, roleId: {}", roleId, exception);
            throw exception;
        }
        // 在角色锁内以 FOR UPDATE 锁读全部字段授权行（含已撤销行用于同主键恢复）
        List<RoleFieldPermissionEntity> lockedRows = super.baseMapper.listByRoles(List.of(roleId), true);
        // 建立 (resourceCode, fieldCode, actionType) 到历史或有效行的唯一索引
        Map<String, RoleFieldPermissionEntity> rowByActionKey = indexRowsByActionKey(lockedRows);
        // 收集通过原值核对且确实存在状态变化的字段变更项，避免无差异空写
        List<RoleFieldPermissionUpdateDTO.FieldChange> effectiveChanges = new ArrayList<>();
        for (RoleFieldPermissionUpdateDTO.FieldChange change : body.getChanges()) {
            // 读取该字段当前在数据库中的有效查看与修改状态
            boolean currentCanView = isActionActive(rowByActionKey, change.getResourceCode(),
                    change.getFieldCode(), FieldActionEnum.VIEW);
            boolean currentCanEdit = isActionActive(rowByActionKey, change.getResourceCode(),
                    change.getFieldCode(), FieldActionEnum.EDIT);
            // 无论目标值是否恰好等于现值，只要原值已变均立即返回 30038 授权冲突
            if (!Boolean.valueOf(currentCanView).equals(change.getBefore().getCanView())
                    || !Boolean.valueOf(currentCanEdit).equals(change.getBefore().getCanEdit())) {
                BusinessException exception = new BusinessException(
                        UserErrorCode.AUTHORIZATION_CONFLICT, "角色字段权限已变化，请刷新后重新核对");
                log.error("角色字段权限 - 原值冲突拒绝保存, roleId: {}", roleId, exception);
                throw exception;
            }
            // 仅收集前后值确实不同的变更项进入后续写入与审计链路
            if (!Boolean.valueOf(currentCanView).equals(change.getAfter().getCanView())
                    || !Boolean.valueOf(currentCanEdit).equals(change.getAfter().getCanEdit())) {
                effectiveChanges.add(change);
            }
        }
        // 本次提交的全部字段与数据库现值完全一致时，不写库、不改更新时间、不触发权限刷新
        if (effectiveChanges.isEmpty()) {
            log.info("角色字段权限 - 无实际变化跳过写入, roleId: {}", roleId);
            return buildRoleFieldView(roleId, filterActiveRows(lockedRows));
        }
        // 锁后首次写入前复核当前会话令牌与代次，防止失权或跨代请求落盘
        RequestUtil.verifyCurrentSession();
        // 获取当前操作者主键与统一上海时区操作时间，写入审计列
        Long operatorId = operator == null || operator.getId() == null ? 0L : operator.getId();
        LocalDateTime now = DateUtil.now();
        // 获取当前 HTTP 请求审计状态用于登记锁后实际差异
        AuditRequestState auditState = currentAuditState();
        // 所有动作写入成功后，按字段登记真实差异，避免批次拆分导致审计重复。
        applyFieldChanges(roleId, effectiveChanges, rowByActionKey, operatorId, now);
        for (RoleFieldPermissionUpdateDTO.FieldChange change : effectiveChanges) {
            if (auditState != null) {
                // 记录锁后真实字段授权前后值，不采集原始请求体或业务资料
                auditState.recordGrantChange(
                        AUDIT_SOURCE_ROLE_FIELD,
                        roleId,
                        change.getResourceCode() + "." + change.getFieldCode(),
                        buildAuditActionMap(Boolean.TRUE.equals(change.getBefore().getCanView()),
                                Boolean.TRUE.equals(change.getBefore().getCanEdit())),
                        buildAuditActionMap(Boolean.TRUE.equals(change.getAfter().getCanView()),
                                Boolean.TRUE.equals(change.getAfter().getCanEdit()))
                );
            }
        }
        // 事务内读取该角色全部有效成员并登记提交后刷新权限；角色暂无成员时同步落定审计状态
        scheduleRoleMembersRevocation(roleId, auditState);
        // 写入完成后从数据库重读本角色最新有效勾选值并组装完整响应
        List<RoleFieldPermissionEntity> latestRows = super.baseMapper.listByRoles(List.of(roleId), false);
        log.info("角色字段权限 - 保存变更完成, roleId: {}", roleId);
        return buildRoleFieldView(roleId, latestRows);
    }

    /**
     * 撤销指定角色当前全部有效的字段权限关系，供角色删除同事务级联清理。
     *
     * <p>执行流程：步骤一 -> 角色主键无效时直接返回 ->
     * 步骤二 -> 读取当前操作人主键与统一时间 ->
     * 步骤三 -> 对该角色未删除的有效字段授权行执行条件更新逻辑撤销，不改写已撤销记录时间。</p>
     *
     * @param roleId 待清理的角色主键标识
     */
    @Override
    public void revokeByRole(Long roleId) {
        if (roleId == null || roleId < MIN_VALID_ID) {
            return;
        }
        // 提取当前操作者主键，非 HTTP 场景回退系统标识 0
        Long operatorId = RequestUtil.getRequestUserId();
        Long safeOperatorId = operatorId == null ? 0L : operatorId;
        // 通过 MyBatis-Plus 逻辑删除过滤仅命中当前仍有效（deleted=0）的行，重复撤销不改写历史时间
        LambdaUpdateWrapper<RoleFieldPermissionEntity> wrapper = Wrappers.lambdaUpdate(RoleFieldPermissionEntity.class)
                .set(RoleFieldPermissionEntity::getDeleted, DeletedEnum.DELETED.getValue())
                .set(RoleFieldPermissionEntity::getUpdateBy, safeOperatorId)
                .set(RoleFieldPermissionEntity::getUpdateTime, DateUtil.now())
                .eq(RoleFieldPermissionEntity::getRoleId, roleId);
        // 执行级联撤销并记录清理条数，便于审计与排查角色删除联动
        int revokedCount = super.baseMapper.update(null, wrapper);
        log.info("角色字段权限 - 角色删除级联撤销完成, revokedCount: {}", revokedCount);
    }

    /**
     * 校验角色主键为有效正整数。
     *
     * <p>执行流程：步骤一 -> 若角色主键为空或小于最小有效主键则记录错误并抛出参数错误异常。</p>
     *
     * @param roleId 待校验的角色主键
     */
    private void validateRoleId(Long roleId) {
        if (roleId == null || roleId < MIN_VALID_ID) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "角色ID无效");
            log.error("角色字段权限 - 角色主键无效, roleId: {}", roleId, exception);
            throw exception;
        }
    }

    /**
     * 校验角色字段权限保存请求的结构完整性、定位唯一性与字段动作业务合法性。
     *
     * <p>执行流程：步骤一 -> 校验请求体、角色主键与非空变更列表 ->
     * 步骤二 -> 遍历变更项校验定位非空且不重复、字段已登记于全局目录 ->
     * 步骤三 -> 校验变更前后状态非空且不含“仅修改不查看”，并禁止为业务只读字段授予修改权限。</p>
     *
     * @param body 保存请求对象
     */
    private void validateUpdateRequest(RoleFieldPermissionUpdateDTO body) {
        if (body == null) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "请求参数不能为空");
            log.error("角色字段权限 - 请求体为空, roleId: {}", (Object) null, exception);
            throw exception;
        }
        // 先核实角色主键为有效正整数
        validateRoleId(body.getRoleId());
        if (body.getChanges() == null || body.getChanges().isEmpty()) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "字段权限变更项不能为空");
            log.error("角色字段权限 - 变更项为空, roleId: {}", body.getRoleId(), exception);
            throw exception;
        }
        // 记录本次请求中已出现的字段定位，防止同一字段在同批次内重复提交
        Set<String> seenFields = new HashSet<>();
        for (RoleFieldPermissionUpdateDTO.FieldChange change : body.getChanges()) {
            if (change == null || StringUtils.isBlank(change.getResourceCode())
                    || StringUtils.isBlank(change.getFieldCode())
                    || change.getBefore() == null || change.getAfter() == null
                    || change.getBefore().getCanView() == null || change.getBefore().getCanEdit() == null
                    || change.getAfter().getCanView() == null || change.getAfter().getCanEdit() == null) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "字段权限变更项参数不完整");
                log.error("角色字段权限 - 变更项缺少必填属性, roleId: {}", body.getRoleId(), exception);
                throw exception;
            }
            // 校验定位组合在当前批次中唯一
            String fieldLocator = change.getResourceCode() + "\0" + change.getFieldCode();
            if (!seenFields.add(fieldLocator)) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "存在重复的字段权限变更项");
                log.error("角色字段权限 - 变更项存在重复字段定位, field: {}",
                        change.getResourceCode() + "." + change.getFieldCode(), exception);
                throw exception;
            }
            // 从全局字段注册表核实字段标识已登记，拒绝未知资源或未知字段
            FieldAccess.Definition definition = fieldAccess.definition(change.getResourceCode(), change.getFieldCode());
            if (definition == null) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "未知的业务字段标识");
                log.error("角色字段权限 - 字段未在注册目录中定义, field: {}",
                        change.getResourceCode() + "." + change.getFieldCode(), exception);
                throw exception;
            }
            // 修改权限必须以查看权限为前提，变更前后状态均不得出现“只改不看”
            if ((Boolean.TRUE.equals(change.getBefore().getCanEdit()) && !Boolean.TRUE.equals(change.getBefore().getCanView()))
                    || (Boolean.TRUE.equals(change.getAfter().getCanEdit()) && !Boolean.TRUE.equals(change.getAfter().getCanView()))) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "字段修改权限不能脱离查看权限单独授予");
                log.error("角色字段权限 - 禁止仅修改不查看, field: {}",
                        change.getResourceCode() + "." + change.getFieldCode(), exception);
                throw exception;
            }
            // 业务声明只读的字段严禁授予修改权限
            if (!definition.editable() && Boolean.TRUE.equals(change.getAfter().getCanEdit())) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "只读业务字段不允许授予修改权限");
                log.error("角色字段权限 - 尝试为只读字段授予修改权限, field: {}",
                        change.getResourceCode() + "." + change.getFieldCode(), exception);
                throw exception;
            }
        }
    }

    /**
     * 将已核对原值的字段差异拆为动作行，同一角色的全部批次由外层事务统一提交。
     *
     * <p>执行流程：步骤一 -> 跳过未变动作，按历史记录分为首次授予、恢复及撤销 ->
     * 步骤二 -> 分类分批写入，仅更新实际变化的动作。</p>
     *
     * @param roleId 目标角色主键
     * @param changes 实际发生变化的字段
     * @param rowByActionKey 锁定的历史及有效授权
     * @param operatorId 操作人主键
     * @param now 本次保存统一的操作时间
     */
    private void applyFieldChanges(Long roleId, List<RoleFieldPermissionUpdateDTO.FieldChange> changes,
                                   Map<String, RoleFieldPermissionEntity> rowByActionKey,
                                   Long operatorId, LocalDateTime now) {
        // 仅首次授予的动作需要分配新主键。
        List<RoleFieldPermissionEntity> inserts = new ArrayList<>();
        // 重新授权时复用已撤销行，保留原始创建信息。
        List<Long> restoreIds = new ArrayList<>();
        // 仅撤销锁后确认仍然有效的授权。
        List<Long> revokeIds = new ArrayList<>();
        for (RoleFieldPermissionUpdateDTO.FieldChange change : changes) {
            // 查看与修改各占一行，只收集发生变化的动作，以动作行数控制每批大小。
            for (FieldActionEnum action : FieldActionEnum.values()) {
                // 各动作分别比对，避免只修改编辑权时重写查看权。
                boolean before = action == FieldActionEnum.VIEW
                        ? change.getBefore().getCanView() : change.getBefore().getCanEdit();
                // 目标值决定历史行是恢复还是撤销。
                boolean after = action == FieldActionEnum.VIEW
                        ? change.getAfter().getCanView() : change.getAfter().getCanEdit();
                if (before == after) {
                    continue;
                }
                // 锁后已核对原值，撤销必有有效行，重新授予沿用历史行主键。
                RoleFieldPermissionEntity existing = rowByActionKey.get(
                        buildActionKey(change.getResourceCode(), change.getFieldCode(), action.getValue()));
                if (!after) {
                    // 仅更新已核对的原行，不能撤销同字段的其他动作。
                    revokeIds.add(existing.getId());
                } else if (existing != null) {
                    // 复用原主键，避免新增行与历史授权唯一键冲突。
                    restoreIds.add(existing.getId());
                } else {
                    // 首次授权由全局雪花策略分配主键，各批次共用本次操作的审计信息。
                    inserts.add(RoleFieldPermissionEntity.builder()
                            .roleId(roleId)
                            .resourceCode(change.getResourceCode())
                            .fieldCode(change.getFieldCode())
                            .actionType(action.getValue())
                            .deleted(DeletedEnum.NOT_DELETED.getValue())
                            .createBy(operatorId).createTime(now)
                            .updateBy(operatorId).updateTime(now)
                            .build());
                }
            }
        }
        // 新增使用多行 VALUES；恢复和撤销分别限定角色、主键及原状态。
        writeBatches(roleId, inserts, super.baseMapper::batchInsertFields);
        writeBatches(roleId, restoreIds, ids -> super.baseMapper.batchUpdateFieldStatus(
                roleId, ids, DeletedEnum.NOT_DELETED.getValue(), operatorId, now));
        writeBatches(roleId, revokeIds, ids -> super.baseMapper.batchUpdateFieldStatus(
                roleId, ids, DeletedEnum.DELETED.getValue(), operatorId, now));
    }

    /**
     * 分批执行同类授权变更，每批严格核对写入行数。
     *
     * <p>执行流程：步骤一 -> 截取本批动作行并写入 -> 步骤二 -> 影响行数不符时抛出冲突，回滚全部批次。</p>
     *
     * @param roleId 目标角色主键
     * @param rows 待写入的授权实体或主键
     * @param writer 执行单批写入并返回实际影响行数
     * @param <T> 授权实体或主键类型
     */
    private <T> void writeBatches(Long roleId, List<T> rows, ToIntFunction<List<T>> writer) {
        // 所有批次共用角色锁和外层事务。
        for (int start = 0; start < rows.size(); start += FIELD_BATCH_SIZE) {
            // 最后一批只取剩余行，空集合不执行 SQL。
            List<T> batch = rows.subList(start, Math.min(start + FIELD_BATCH_SIZE, rows.size()));
            // 使用实际影响行数检测写入不完整的批次。
            int affected = writer.applyAsInt(batch);
            if (affected != batch.size()) {
                // 抛出授权冲突使前面已经执行的批次一并回滚。
                BusinessException exception = new BusinessException(
                        UserErrorCode.AUTHORIZATION_CONFLICT, "角色字段权限状态已变化，请刷新后重试");
                // 只记录目标角色和行数，避免将授权明细写入错误日志。
                log.error("角色字段权限 - 批量写入行数异常, roleId: {}, expected: {}, affected: {}",
                        roleId, batch.size(), affected, exception);
                throw exception;
            }
        }
    }

    /**
     * 按事务内角色全部有效成员登记提交后权限刷新；角色暂无成员时同步确保审计结果在提交或回滚后正确落定。
     *
     * <p>执行流程：步骤一 -> 查询该角色全部有效管理端成员主键（不受操作者数据范围限制） ->
     * 步骤二 -> 存在成员时加载实体并登记 sessionRevocationService.refreshPermissionsAfterCommit ->
     * 步骤三 -> 无成员时若存在审计状态则绑定提交或回滚落定回调。</p>
     *
     * @param roleId     目标角色主键
     * @param auditState 当前请求审计状态，可为空
     */
    private void scheduleRoleMembersRevocation(Long roleId, AuditRequestState auditState) {
        // 查询该角色全部未删除管理端成员，不以操作者可见范围过滤
        Set<Long> memberIds = userRoleDao.selectAdminUserIdsByRoleId(roleId);
        if (memberIds != null && !memberIds.isEmpty()) {
            // 批量加载受影响员工实体并统一交由事务后置刷新权限服务去重处理
            List<UserEntity> affectedUsers = userService.listByIds(memberIds);
            if (affectedUsers != null && !affectedUsers.isEmpty()) {
                sessionRevocationService.refreshPermissionsAfterCommit(affectedUsers);
                return;
            }
        }
        // 角色当前无有效成员时无需刷新权限，但须在事务结果明确后落定授权审计提交或回滚状态
        finalizeAuditWithoutRevocation(auditState);
    }

    /**
     * 在无需刷新账号权限但已有授权差异写入时，按当前事务生命周期正确落定审计提交或回滚状态。
     *
     * <p>执行流程：步骤一 -> 审计状态为空时直接返回 ->
     * 步骤二 -> 存在活动事务时注册提交与完成回调分别标记已提交或已回滚；无事务时立即标记已提交。</p>
     *
     * @param auditState 当前请求审计状态，可为空
     */
    private void finalizeAuditWithoutRevocation(AuditRequestState auditState) {
        if (auditState == null) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            // 非事务调用此时写入已生效，直接标记提交完成
            auditState.finishGrantChanges(true, List.of());
            return;
        }
        // 注册事务生命周期回调，确保仅在真实提交后标记 COMMITTED，回滚则标记 ROLLED_BACK
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                auditState.finishGrantChanges(true, List.of());
            }

            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    auditState.finishGrantChanges(false, List.of());
                }
            }
        });
    }

    /**
     * 基于全局字段注册目录与本角色有效动作明细，组装按业务资源分组的角色字段配置视图。
     *
     * <p>执行流程：步骤一 -> 将有效动作行整理为查看与修改两个字段标识集合 ->
     * 步骤二 -> 遍历 FieldAccess 全局目录按资源分组 ->
     * 步骤三 -> 为每个字段写入目录元数据与本角色勾选状态并返回视图对象。</p>
     *
     * @param roleId     目标角色主键
     * @param activeRows 本角色当前有效字段动作明细列表
     * @return 完整角色字段权限配置视图
     */
    private RoleFieldPermissionVO buildRoleFieldView(Long roleId, List<RoleFieldPermissionEntity> activeRows) {
        // 分别记录本角色具备查看与修改权限的字段复合键
        Set<String> viewKeys = new HashSet<>();
        Set<String> editKeys = new HashSet<>();
        if (activeRows != null) {
            for (RoleFieldPermissionEntity row : activeRows) {
                if (row == null || !DeletedEnum.NOT_DELETED.getValue().equals(row.getDeleted())) {
                    continue;
                }
                String fieldKey = row.getResourceCode() + "\0" + row.getFieldCode();
                if (FieldActionEnum.VIEW.equalsValue(row.getActionType())) {
                    viewKeys.add(fieldKey);
                } else if (FieldActionEnum.EDIT.equalsValue(row.getActionType())) {
                    editKeys.add(fieldKey);
                }
            }
        }
        // 按目录注册顺序保持资源分组与字段顺序稳定
        Map<String, RoleFieldPermissionVO.FieldGroup> groupMap = new LinkedHashMap<>();
        for (FieldAccess.Definition definition : fieldAccess.catalog()) {
            RoleFieldPermissionVO.FieldGroup group = groupMap.computeIfAbsent(
                    definition.resourceCode(),
                    code -> new RoleFieldPermissionVO.FieldGroup(code, definition.resourceName(), new ArrayList<>())
            );
            String fieldKey = definition.resourceCode() + "\0" + definition.fieldCode();
            // 勾选只来源于本角色有效行，且只读字段修改权固定为 false
            boolean canEdit = definition.editable() && editKeys.contains(fieldKey);
            boolean canView = viewKeys.contains(fieldKey) || canEdit;
            group.getFields().add(new RoleFieldPermissionVO.FieldItem(
                    definition.fieldCode(),
                    definition.fieldName(),
                    definition.editable(),
                    canView,
                    canEdit
            ));
        }
        return new RoleFieldPermissionVO(roleId, new ArrayList<>(groupMap.values()));
    }

    /**
     * 将锁读结果按资源、字段与动作类型建立唯一索引，供原值比对与恢复判定复用。
     *
     * <p>执行流程：步骤一 -> 遍历锁读列表，以三段复合键存入哈希映射返回。</p>
     *
     * @param rows 锁读得到的角色字段授权行列表（含已撤销行）
     * @return 按动作复合键索引的实体映射
     */
    private Map<String, RoleFieldPermissionEntity> indexRowsByActionKey(List<RoleFieldPermissionEntity> rows) {
        Map<String, RoleFieldPermissionEntity> index = new HashMap<>();
        if (rows == null) {
            return index;
        }
        for (RoleFieldPermissionEntity row : rows) {
            if (row == null) {
                continue;
            }
            index.put(buildActionKey(row.getResourceCode(), row.getFieldCode(), row.getActionType()), row);
        }
        return index;
    }

    /**
     * 从包含历史撤销行的列表中筛选当前仍有效的记录。
     *
     * <p>执行流程：步骤一 -> 过滤 deleted=0 的记录并返回新列表。</p>
     *
     * @param rows 含历史行的列表
     * @return 仅含有效行的列表
     */
    private List<RoleFieldPermissionEntity> filterActiveRows(List<RoleFieldPermissionEntity> rows) {
        List<RoleFieldPermissionEntity> active = new ArrayList<>();
        if (rows == null) {
            return active;
        }
        for (RoleFieldPermissionEntity row : rows) {
            if (row != null && DeletedEnum.NOT_DELETED.getValue().equals(row.getDeleted())) {
                active.add(row);
            }
        }
        return active;
    }

    /**
     * 判断指定字段动作在当前数据库中是否处于有效授予状态。
     *
     * <p>执行流程：步骤一 -> 按动作复合键查找记录 -> 步骤二 -> 存在且未删除时返回 true。</p>
     *
     * @param rowByActionKey 锁读动作索引
     * @param resourceCode   资源标识
     * @param fieldCode      字段标识
     * @param action         字段动作枚举
     * @return 处于有效状态返回 {@code true}
     */
    private boolean isActionActive(Map<String, RoleFieldPermissionEntity> rowByActionKey,
                                   String resourceCode,
                                   String fieldCode,
                                   FieldActionEnum action) {
        RoleFieldPermissionEntity row = rowByActionKey.get(buildActionKey(resourceCode, fieldCode, action.getValue()));
        return row != null && DeletedEnum.NOT_DELETED.getValue().equals(row.getDeleted());
    }

    /**
     * 拼接资源、字段与动作编码组成的唯一内部索引键。
     *
     * <p>执行流程：步骤一 -> 用空字符分隔三段标识，避免普通分隔符歧义。</p>
     *
     * @param resourceCode 资源标识
     * @param fieldCode    字段标识
     * @param actionType   动作编码
     * @return 复合索引键
     */
    private String buildActionKey(String resourceCode, String fieldCode, Integer actionType) {
        return resourceCode + "\0" + fieldCode + "\0" + actionType;
    }

    /**
     * 构造字段动作审计快照映射，仅记录查看与修改布尔值。
     *
     * <p>执行流程：步骤一 -> 按固定键序构造包含 canView 与 canEdit 的有序映射。</p>
     *
     * @param canView 是否可查看
     * @param canEdit 是否可修改
     * @return 审计前后值映射
     */
    private Map<String, Boolean> buildAuditActionMap(boolean canView, boolean canEdit) {
        Map<String, Boolean> state = new LinkedHashMap<>(2);
        state.put(AUDIT_KEY_CAN_VIEW, canView);
        state.put(AUDIT_KEY_CAN_EDIT, canEdit);
        return state;
    }

    /**
     * 获取当前 HTTP 请求绑定的审计状态对象，非 HTTP 场景返回 {@code null}。
     *
     * <p>执行流程：步骤一 -> 读取 RequestContextHolder -> 步骤二 -> 提取 AuditRequestState 属性并返回。</p>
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
