package com.diluxue.diplus.boot.module.system.role.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeService;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDataScopeDao;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleDataScopeUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleDataScopeEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleDataScopeVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleDataScopeService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.CollectionUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * 角色与数据范围关联领域服务实现，负责真实配置读取、整栏原值并发校验及差异化保存与提交后权限刷新登记。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
@Slf4j
public class RoleDataScopeServiceImpl extends ServiceImpl<RoleDataScopeDao, RoleDataScopeEntity>
        implements RoleDataScopeService {

    /**
     * 有效业务主键的最小正整数边界。
     */
    private static final long MIN_VALID_ID = 1L;

    /**
     * 审计差异明细中标识角色数据范围授权来源的固定编码。
     */
    private static final String AUDIT_SOURCE_ROLE_DATA_SCOPE = "ROLE_DATA_SCOPE";

    /**
     * 审计差异明细中标识角色数据范围配置集合的项名称。
     */
    private static final String AUDIT_ITEM_SCOPE_LIST = "dataScopeItemList";

    @Resource
    private RoleDao roleDao;

    @Resource
    private UserRoleDao userRoleDao;

    @Resource
    private DataScopeService dataScopeService;

    @Resource
    @Lazy
    private DataScopeResolver dataScopeResolver;

    @Resource
    @Lazy
    private UserService userService;

    @Resource
    private SessionRevocationService sessionRevocationService;

    /**
     * 查询指定角色真实配置过的业务数据范围列表，不补运行时默认范围，非指定部门统一返回空部门数组。
     *
     * <p>执行流程：步骤一 -> 核实操作者管理端身份 ->
     * 步骤二 -> 读取该角色有效范围行 ->
     * 步骤三 -> 按业务类型升序规范化输出，非指定部门返回空列表、指定部门去重排序。</p>
     *
     * @param roleId 目标角色主键标识
     * @return 该角色实际配置的业务数据范围视图列表
     */
    @Override
    public List<RoleDataScopeVO> getRoleDataScopeList(Long roleId) {
        log.info("角色数据范围 - 查询配置列表, roleId: {}", roleId);
        // 核实当前操作者为启用的平台管理员
        dataScopeResolver.requireAdmin();
        List<RoleDataScopeEntity> entityList = super.getBaseMapper().listByRoleId(roleId);
        if (CollectionUtils.isEmpty(entityList)) {
            return new ArrayList<>();
        }
        // 按业务类型升序整理实际配置，保证非指定部门项对外统一返回空数组
        Map<Integer, RoleDataScopeVO> normalized = new TreeMap<>();
        for (RoleDataScopeEntity entity : entityList) {
            if (entity == null || entity.getDataScopeType() == null || entity.getViewType() == null) {
                continue;
            }
            normalized.put(entity.getDataScopeType(), normalizeEntity(entity));
        }
        return new ArrayList<>(normalized.values());
    }

    /**
     * 按整栏原值核对并发保存角色数据范围配置，仅增删改有差异的业务行并保留未动历史行，提交后刷新全体成员权限。
     *
     * <p>执行流程：步骤一 -> 核实操作者身份并校验角色主键、原值与目标列表非空 ->
     * 步骤二 -> 规范化原值列表与目标列表（目标列表调用 DataScopeService.normalizeScope 校验部门存在性） ->
     * 步骤三 -> 锁定未删除角色并锁读当前有效数据范围行 ->
     * 步骤四 -> 比对整栏原值；不符立即抛 30038（即使目标恰等于现值） ->
     * 步骤五 -> 全无变化时直接返回；有变化时复核会话并按业务类型差异执行新增、修改或撤销，逐项校验影响行数 ->
     * 步骤六 -> 登记审计差异与该角色全部有效成员的提交后权限刷新。</p>
     *
     * @param roleDataScopeUpdateDTO 目标角色主键、打开时的原范围列表与保存目标范围列表
     * @return 固定返回 {@code null}，沿用原接口响应结构
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String updateRoleDataScopeList(RoleDataScopeUpdateDTO roleDataScopeUpdateDTO) {
        // 核实当前操作者真实账号存在且启用
        UserEntity operator = dataScopeResolver.requireAdmin();
        if (roleDataScopeUpdateDTO == null) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "请求参数不能为空");
            log.error("角色数据范围 - 请求体为空, roleId: {}", (Object) null, exception);
            throw exception;
        }
        Long roleId = roleDataScopeUpdateDTO.getRoleId();
        if (roleId == null || roleId < MIN_VALID_ID) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "角色ID无效");
            log.error("角色数据范围 - 角色主键无效, roleId: {}", roleId, exception);
            throw exception;
        }
        // 旧客户端或缺失整栏原值时拒绝保存，提示刷新页面重新加载最新配置
        if (roleDataScopeUpdateDTO.getBeforeDataScopeItemList() == null) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.PARAM_ERROR, "缺少原数据范围配置，请刷新页面后重试");
            log.error("角色数据范围 - 缺少整栏原值, roleId: {}", roleId, exception);
            throw exception;
        }
        if (roleDataScopeUpdateDTO.getDataScopeItemList() == null) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "缺少数据范围配置");
            log.error("角色数据范围 - 目标配置列表为空, roleId: {}", roleId, exception);
            throw exception;
        }
        log.info("角色数据范围 - 批量更新配置开始, roleId: {}", roleId);

        // 规范化并校验原值与目标列表（拒绝空元素与重复业务类型，目标指定部门同时核实存在性）
        Map<Integer, RoleDataScopeVO> beforeMap = parseScopeList(
                roleDataScopeUpdateDTO.getBeforeDataScopeItemList(), false, roleId);
        Map<Integer, RoleDataScopeVO> targetMap = parseScopeList(
                roleDataScopeUpdateDTO.getDataScopeItemList(), true, roleId);

        // 按主键加行锁锁定未删除角色，保证首次授权也能与其他并发保存串行执行
        RoleEntity lockedRole = roleDao.lockById(roleId);
        if (lockedRole == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "角色不存在");
            log.error("角色数据范围 - 锁定目标角色不存在, roleId: {}", roleId, exception);
            throw exception;
        }

        // 在角色锁内以 FOR UPDATE 锁读该角色全部当前有效数据范围行
        List<RoleDataScopeEntity> currentRows = super.getBaseMapper().lockScopes(roleId);
        Map<Integer, RoleDataScopeVO> currentMap = new TreeMap<>();
        Map<Integer, List<RoleDataScopeEntity>> currentRowsByType = new LinkedHashMap<>();
        if (currentRows != null) {
            for (RoleDataScopeEntity row : currentRows) {
                if (row == null || row.getDataScopeType() == null || row.getViewType() == null) {
                    continue;
                }
                currentRowsByType.computeIfAbsent(row.getDataScopeType(), ignored -> new ArrayList<>()).add(row);
                currentMap.put(row.getDataScopeType(), normalizeEntity(row));
            }
        }

        // 核对整栏规范化原值；任一业务项与现值不符即抛出 30038（即使目标恰好等于现值）
        if (!scopeMapsEqual(currentMap, beforeMap)) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.AUTHORIZATION_CONFLICT, "角色数据范围已变化，请刷新后重新核对");
            log.error("角色数据范围 - 整栏原值冲突拒绝保存, roleId: {}", roleId, exception);
            throw exception;
        }
        // 目标与数据库现值完全一致时，不写库、不改更新时间、不刷新成员权限
        if (scopeMapsEqual(currentMap, targetMap)) {
            log.info("角色数据范围 - 配置无变化跳过写入, roleId: {}", roleId);
            return null;
        }

        // 锁后首次写入前复核当前会话令牌与代次
        RequestUtil.verifyCurrentSession();
        Long operatorId = operator == null || operator.getId() == null ? 0L : operator.getId();
        LocalDateTime now = DateUtil.now();

        // 合并全部涉及的业务类型，仅持久化有差异的业务项，未变化项原样保留不改写时间
        Set<Integer> allTypes = new TreeSet<>();
        allTypes.addAll(currentMap.keySet());
        allTypes.addAll(targetMap.keySet());
        for (Integer scopeType : allTypes) {
            RoleDataScopeVO currentItem = currentMap.get(scopeType);
            RoleDataScopeVO targetItem = targetMap.get(scopeType);
            if (scopesEqual(currentItem, targetItem)) {
                continue;
            }
            List<RoleDataScopeEntity> existingRows = currentRowsByType.getOrDefault(scopeType, List.of());
            if (targetItem == null) {
                // 目标省略该业务表示撤销，带未删除前置条件逻辑删除对应有效行并核对行数
                revokeRows(existingRows, roleId, operatorId, now);
            } else if (existingRows.isEmpty()) {
                // 原先未配置该业务时插入新有效行
                insertScopeRow(roleId, targetItem, operatorId, now);
            } else {
                // 已存在有效行时更新首行（若历史脏数据存在多余同业务行则先撤销多余行）并核对影响行数
                RoleDataScopeEntity primary = existingRows.get(0);
                if (existingRows.size() > 1) {
                    revokeRows(existingRows.subList(1, existingRows.size()), roleId, operatorId, now);
                }
                updateScopeRow(primary, roleId, targetItem, operatorId, now);
            }
        }

        // 记录锁后真实数据范围前后差异到请求审计状态
        AuditRequestState auditState = currentAuditState();
        if (auditState != null) {
            auditState.recordGrantChange(AUDIT_SOURCE_ROLE_DATA_SCOPE, roleId, AUDIT_ITEM_SCOPE_LIST,
                    List.copyOf(currentMap.values()), List.copyOf(targetMap.values()));
        }

        // 事务内收集该角色全部有效成员并登记统一提交后刷新权限，无成员时落定审计状态
        scheduleRoleMembersRevocation(roleId, auditState);
        log.info("角色数据范围 - 批量更新配置完成, roleId: {}", roleId);
        return null;
    }

    /**
     * 按角色主键逻辑删除全部有效数据范围配置，供角色删除同事务级联清理使用。
     *
     * <p>执行流程：步骤一 -> 角色主键为空直接返回 -> 步骤二 -> 调用 DAO 清理该角色全部有效数据范围。</p>
     *
     * @param roleId 目标角色主键标识
     */
    @Override
    public void deleteByRoleId(Long roleId) {
        if (roleId == null) {
            return;
        }
        log.info("角色数据范围 - 按角色清理数据范围配置, roleId: {}", roleId);
        super.getBaseMapper().deleteByRoleId(roleId);
    }

    /**
     * 解析并规范化请求体中的角色数据范围配置列表，检测空元素与重复业务类型。
     *
     * <p>执行流程：步骤一 -> 遍历配置项，拦截空元素与重复业务类型 ->
     * 步骤二 -> 目标列表委托 DataScopeService.normalizeScope 校验部门存在性；原值列表做结构与去重排序规范化 ->
     * 步骤三 -> 返回按业务类型升序组织的映射表。</p>
     *
     * @param items              原始配置项列表
     * @param checkDeptExistence 是否检查指定部门在部门表中存在
     * @param roleId             目标角色主键
     * @return 按业务类型编码索引的规范化范围映射
     */
    private Map<Integer, RoleDataScopeVO> parseScopeList(
            List<RoleDataScopeUpdateDTO.RoleUpdateDataScopeListFormItem> items,
            boolean checkDeptExistence,
            Long roleId) {
        Map<Integer, RoleDataScopeVO> map = new TreeMap<>();
        for (RoleDataScopeUpdateDTO.RoleUpdateDataScopeListFormItem item : items) {
            if (item == null || item.getDataScopeType() == null || item.getViewType() == null) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "数据范围配置项不完整");
                log.error("角色数据范围 - 配置项缺少必填属性, roleId: {}", roleId, exception);
                throw exception;
            }
            if (map.containsKey(item.getDataScopeType())) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "数据范围类型重复");
                log.error("角色数据范围 - 同一业务类型重复提交, roleId: {}", roleId, exception);
                throw exception;
            }
            RoleDataScopeVO normalized = checkDeptExistence
                    ? dataScopeService.normalizeScope(item.getDataScopeType(), item.getViewType(), item.getDepartmentIds())
                    : normalizeBeforeItem(item.getDataScopeType(), item.getViewType(), item.getDepartmentIds(), roleId);
            map.put(item.getDataScopeType(), normalized);
        }
        return map;
    }

    /**
     * 规范化原值数据范围项（校验枚举与指定部门正整数格式并去重排序，不因历史已删部门阻断撤销）。
     *
     * <p>执行流程：步骤一 -> 校验业务类型与可见范围编码有效 ->
     * 步骤二 -> 指定部门校验非空正整数并去重排序，其他范围统一为空列表。</p>
     *
     * @param dataScopeType 业务类型编码
     * @param viewType      可见范围编码
     * @param departmentIds 部门主键列表
     * @param roleId        目标角色主键
     * @return 规范化后的范围视图对象
     */
    private RoleDataScopeVO normalizeBeforeItem(Integer dataScopeType,
                                                Integer viewType,
                                                List<Long> departmentIds,
                                                Long roleId) {
        boolean validType = Arrays.stream(DataScopeTypeEnum.values())
                .anyMatch(type -> type.getValue().equals(dataScopeType));
        if (!validType) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "数据范围类型无效");
            log.error("角色数据范围 - 原值业务类型无效, roleId: {}", roleId, exception);
            throw exception;
        }
        boolean validView = Arrays.stream(DataScopeViewTypeEnum.values())
                .anyMatch(view -> view.getValue().equals(viewType));
        if (!validView) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "可见范围配置无效");
            log.error("角色数据范围 - 原值可见范围无效, roleId: {}", roleId, exception);
            throw exception;
        }
        RoleDataScopeVO vo = new RoleDataScopeVO();
        vo.setDataScopeType(dataScopeType);
        vo.setViewType(viewType);
        if (DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.equalsValue(viewType)) {
            if (departmentIds == null || departmentIds.isEmpty()
                    || departmentIds.stream().anyMatch(id -> id == null || id < MIN_VALID_ID)) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "指定部门范围必须包含有效部门");
                log.error("角色数据范围 - 原值指定部门非法, roleId: {}", roleId, exception);
                throw exception;
            }
            vo.setDepartmentIds(new ArrayList<>(departmentIds.stream().distinct().sorted().toList()));
        } else {
            vo.setDepartmentIds(new ArrayList<>());
        }
        return vo;
    }

    /**
     * 将数据库实体转换为规范化对外展示与比对对象，非指定部门项统一返回空部门列表。
     *
     * <p>执行流程：步骤一 -> 复制业务类型与可见范围 ->
     * 步骤二 -> 指定部门提取有效正整数去重排序，其他范围返回空列表。</p>
     *
     * @param entity 数据库角色数据范围实体
     * @return 规范化后的视图对象
     */
    private RoleDataScopeVO normalizeEntity(RoleDataScopeEntity entity) {
        RoleDataScopeVO vo = new RoleDataScopeVO();
        vo.setDataScopeType(entity.getDataScopeType());
        vo.setViewType(entity.getViewType());
        if (DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.equalsValue(entity.getViewType())
                && entity.getDepartmentIds() != null) {
            List<Long> sorted = entity.getDepartmentIds().stream()
                    .filter(id -> id != null && id >= MIN_VALID_ID)
                    .distinct()
                    .sorted()
                    .toList();
            vo.setDepartmentIds(new ArrayList<>(sorted));
        } else {
            vo.setDepartmentIds(new ArrayList<>());
        }
        return vo;
    }

    /**
     * 插入单条新增的角色数据范围有效行并校验影响行数。
     *
     * <p>执行流程：步骤一 -> 构造实体（非指定部门落库空列表或 null 与现有一致） ->
     * 步骤二 -> 调用 baseMapper.insert 并核对影响行数为 1。</p>
     *
     * @param roleId     目标角色主键
     * @param targetItem 规范化后的目标范围配置
     * @param operatorId 当前操作人主键
     * @param now        当前业务时间
     */
    private void insertScopeRow(Long roleId, RoleDataScopeVO targetItem, Long operatorId, LocalDateTime now) {
        List<Long> storedDepartments = DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.equalsValue(targetItem.getViewType())
                ? new ArrayList<>(targetItem.getDepartmentIds()) : List.of();
        RoleDataScopeEntity entity = RoleDataScopeEntity.builder()
                .roleId(roleId)
                .dataScopeType(targetItem.getDataScopeType())
                .viewType(targetItem.getViewType())
                .departmentIds(storedDepartments)
                .deleted(DeletedEnum.NOT_DELETED.getValue())
                .createBy(operatorId)
                .createTime(now)
                .updateBy(operatorId)
                .updateTime(now)
                .build();
        int inserted = super.getBaseMapper().insert(entity);
        if (inserted != 1) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.AUTHORIZATION_CONFLICT, "角色数据范围写入失败，请重试");
            log.error("角色数据范围 - 新增行受影响行数异常, roleId: {}", roleId, exception);
            throw exception;
        }
    }

    /**
     * 使用带实体条件更新单条有效角色数据范围行，带上原可见范围前置条件并校验影响行数。
     *
     * <p>执行流程：步骤一 -> 构造承载新可见范围与部门集合的更新实体 ->
     * 步骤二 -> 构造带主键、角色、未删除及原可见范围条件的 LambdaUpdateWrapper ->
     * 步骤三 -> 执行更新并校验精确命中 1 行。</p>
     *
     * @param existing   当前数据库有效行
     * @param roleId     目标角色主键
     * @param targetItem 规范化后的目标范围配置
     * @param operatorId 当前操作人主键
     * @param now        当前业务时间
     */
    private void updateScopeRow(RoleDataScopeEntity existing,
                                Long roleId,
                                RoleDataScopeVO targetItem,
                                Long operatorId,
                                LocalDateTime now) {
        List<Long> storedDepartments = DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.equalsValue(targetItem.getViewType())
                ? new ArrayList<>(targetItem.getDepartmentIds()) : List.of();
        RoleDataScopeEntity updateEntity = RoleDataScopeEntity.builder()
                .viewType(targetItem.getViewType())
                .departmentIds(storedDepartments)
                .updateBy(operatorId)
                .updateTime(now)
                .build();
        LambdaUpdateWrapper<RoleDataScopeEntity> wrapper = Wrappers.lambdaUpdate(RoleDataScopeEntity.class)
                .eq(RoleDataScopeEntity::getId, existing.getId())
                .eq(RoleDataScopeEntity::getRoleId, roleId)
                .eq(RoleDataScopeEntity::getViewType, existing.getViewType());
        int updated = super.getBaseMapper().update(updateEntity, wrapper);
        if (updated != 1) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.AUTHORIZATION_CONFLICT, "角色数据范围更新冲突，请刷新后重试");
            log.error("角色数据范围 - 更新行受影响行数异常, rowId: {}", existing.getId(), exception);
            throw exception;
        }
    }

    /**
     * 按原有效行主键集合带未删除前置条件逻辑撤销被移除的数据范围行并核对受影响行数。
     *
     * <p>执行流程：步骤一 -> 收集有效行主键 -> 步骤二 -> 执行条件更新置 deleted=1 并核对影响行数等于预期行数。</p>
     *
     * @param rows       待撤销的有效行列表
     * @param roleId     所属角色主键
     * @param operatorId 当前操作人主键
     * @param now        当前业务时间
     */
    private void revokeRows(List<RoleDataScopeEntity> rows, Long roleId, Long operatorId, LocalDateTime now) {
        List<Long> ids = rows.stream().map(RoleDataScopeEntity::getId).filter(Objects::nonNull).toList();
        if (ids.isEmpty()) {
            return;
        }
        int revoked = super.getBaseMapper().update(null, Wrappers.lambdaUpdate(RoleDataScopeEntity.class)
                .set(RoleDataScopeEntity::getDeleted, DeletedEnum.DELETED.getValue())
                .set(RoleDataScopeEntity::getUpdateBy, operatorId)
                .set(RoleDataScopeEntity::getUpdateTime, now)
                .in(RoleDataScopeEntity::getId, ids)
                .eq(RoleDataScopeEntity::getRoleId, roleId));
        if (revoked != ids.size()) {
            BusinessException exception = new BusinessException(
                    UserErrorCode.AUTHORIZATION_CONFLICT, "角色数据范围撤销冲突，请刷新后重试");
            log.error("角色数据范围 - 撤销行受影响行数异常, roleId: {}", roleId, exception);
            throw exception;
        }
    }

    /**
     * 比较两份按业务类型索引的规范化数据范围映射是否完全一致。
     *
     * <p>执行流程：步骤一 -> 比对键集合大小与内容 -> 步骤二 -> 逐项比对范围视图值是否一致。</p>
     *
     * @param left  左侧映射
     * @param right 右侧映射
     * @return 完全一致返回 {@code true}
     */
    private boolean scopeMapsEqual(Map<Integer, RoleDataScopeVO> left, Map<Integer, RoleDataScopeVO> right) {
        if (left.size() != right.size() || !left.keySet().equals(right.keySet())) {
            return false;
        }
        for (Map.Entry<Integer, RoleDataScopeVO> entry : left.entrySet()) {
            if (!scopesEqual(entry.getValue(), right.get(entry.getKey()))) {
                return false;
            }
        }
        return true;
    }

    /**
     * 比较两项规范化后的业务数据范围配置是否语义相等。
     *
     * <p>执行流程：步骤一 -> 均为空返回 true，单空返回 false -> 步骤二 -> 比对业务类型、可见范围与规范化部门集合。</p>
     *
     * @param left  左侧范围项
     * @param right 右侧范围项
     * @return 相等返回 {@code true}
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
     * 在事务内查询角色全部有效成员并登记提交后刷新权限，无成员时按事务状态落定审计结果。
     *
     * <p>执行流程：步骤一 -> 查询该角色全部未删除管理端成员主键 ->
     * 步骤二 -> 有成员时委托 sessionRevocationService.refreshPermissionsAfterCommit ->
     * 步骤三 -> 无成员时注册提交/回滚回调落定审计状态。</p>
     *
     * @param roleId     目标角色主键
     * @param auditState 当前请求审计状态
     */
    private void scheduleRoleMembersRevocation(Long roleId, AuditRequestState auditState) {
        Set<Long> memberIds = userRoleDao.selectAdminUserIdsByRoleId(roleId);
        if (memberIds != null && !memberIds.isEmpty()) {
            List<UserEntity> affectedUsers = userService.listByIds(memberIds);
            if (affectedUsers != null && !affectedUsers.isEmpty()) {
                sessionRevocationService.refreshPermissionsAfterCommit(affectedUsers);
                return;
            }
        }
        if (auditState == null) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            auditState.finishGrantChanges(true, List.of());
            return;
        }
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
