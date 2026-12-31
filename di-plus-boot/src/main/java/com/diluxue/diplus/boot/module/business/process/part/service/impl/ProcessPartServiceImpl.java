package com.diluxue.diplus.boot.module.business.process.part.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.process.part.dao.ProcessPartDao;
import com.diluxue.diplus.boot.module.business.process.part.domain.bo.ProcessPartPreparedBO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartAddDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartBatchDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartMoveDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.query.ProcessPartQueryDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.entity.ProcessPartEntity;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartExcelVO;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartLogVO;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartVO;
import com.diluxue.diplus.boot.module.business.process.part.service.ProcessPartService;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteDao;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 部位档案核心业务服务实现。
 *
 * <p>负责 4 种固定部位类型独立多级树查询、留空发 PT 码、{@code (partType, code)} 与同类型同级 {@code name} 唯一、
 * 编辑禁改 {@code partType}、默认工序仅推荐不反写 {@code process_operation_part}、批量启停、同类型调序与防环移动、
 * 删前无批外子部位及无工序关联校验、11 列仅新增拓扑导入及树序展平全量导出。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessPartServiceImpl extends ServiceImpl<ProcessPartDao, ProcessPartEntity>
        implements ProcessPartService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 日志归属业务名称常量。 */
    private static final String BIZ_NAME = "部位档案";

    /** 系统用户资源与姓名字段标识。 */
    private static final String RESOURCE_SYSTEM_USER = "systemUser";
    private static final String FIELD_REAL_NAME = "realName";

    /** 部位字段标识常量。 */
    private static final String FIELD_PARENT_ID = "parentId";
    private static final String FIELD_CODE = "code";
    private static final String FIELD_SHORT_CODE = "shortCode";
    private static final String FIELD_NAME = "name";
    private static final String FIELD_SORT_ORDER = "sortOrder";
    private static final String FIELD_STATUS = "status";
    private static final String FIELD_REMARK = "remark";
    private static final String FIELD_DEFAULT_OP_ID = "defaultOperationId";

    /** 导出布尔值文字。 */
    private static final String TEXT_YES = "是";
    private static final String TEXT_NO = "否";

    /** 删前工艺路线引用冲突提示最多附带的款号数量。 */
    private static final int MAX_CONFLICT_ITEM_CODES = 5;

    private final FieldAccess fieldAccess;
    private final BizNoUtil bizNoUtil;
    private final UserService userService;
    private final ProcessOperationDao processOperationDao;
    private final DataChangeLogDao dataChangeLogDao;
    private final AuditEventPublisher auditEventPublisher;
    private final ProductItemRouteDao productItemRouteDao;
    private final DataScopeResolver dataScopeResolver;

    /**
     * 按部位类型查询无虚拟根多级树表（带筛选条件时仅基于有查看权的字段匹配并保留命中分支祖先链）。
     *
     * <p>执行流程：步骤一 -> 读取该部位类型全部未删除部位（按默认稳定序） ->
     * 步骤二 -> 转换为视图并填充审计人姓名与默认工序跨资源码名 ->
     * 步骤三 -> 若存在筛选条件则过滤并保留祖先路径，构建多级树返回。</p>
     *
     * @param query 部位类型（必填）与筛选条件
     * @return 顶级部位树节点列表
     */
    @Override
    public List<ProcessPartVO> queryTree(ProcessPartQueryDTO query) {
        log.info("{} - 查询部位档案树, partType: {}", BIZ_NAME, query.getPartType());
        List<ProcessPartEntity> entities = super.baseMapper.selectTreeList(query.getPartType());
        if (entities.isEmpty()) {
            return List.of();
        }
        List<ProcessPartVO> views = BeanUtil.copyList(entities, ProcessPartVO.class);
        enrichViews(views, false);
        List<ProcessPartVO> filtered = filterViewsIfNeeded(views, query);
        return buildTree(filtered);
    }

    /**
     * 查询单条部位档案详情。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性并读取实体 ->
     * 步骤二 -> 转换视图并填充审计人姓名（管理员详情保留 ID）与默认工序跨资源码名返回。</p>
     *
     * @param id 部位主键 ID
     * @return 部位详情视图
     */
    @Override
    public ProcessPartVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "部位 ID 不合法", "查询详情", String.valueOf(id));
        }
        log.info("{} - 查询部位详情, partId: {}", BIZ_NAME, id);
        ProcessPartEntity entity = super.getById(id);
        if (entity == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "部位档案不存在", "查询详情", String.valueOf(id));
        }
        ProcessPartVO vo = BeanUtil.copy(entity, ProcessPartVO.class);
        enrichViews(List.of(vo), true);
        return vo;
    }

    /**
     * 新建部位档案（留空发 PT 码，按 (partType, code) 与同类型同级 name 查重；默认工序绝不反向写关联表）。
     *
     * <p>执行流程：步骤一 -> 规范化名称、上级部位与编码（留空发 PT 码） ->
     * 步骤二 -> 非顶级时锁定上级部位核验同部位类型存在；校验 (partType, code) 与同类型同级 name 唯一 ->
     * 步骤三 -> 若指定默认工序则校验存在且启用（绝不写 process_operation_part） ->
     * 步骤四 -> 复核会话、落库并返回雪花主键 ID。</p>
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建部位主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PROCESS_PART_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新建部位档案"
    )
    public Long create(ProcessPartAddDTO input) {
        String name = StringUtils.stripToNull(input.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "部位名称不能为空", "新建部位", "blank");
        }
        Integer partType = input.getPartType();
        Long parentId = input.getParentId() == null ? ProcessEnums.ROOT_PARENT_ID : input.getParentId();
        String rawCode = StringUtils.stripToNull(input.getCode());
        boolean autoGenerated = rawCode == null;
        String finalCode = autoGenerated ? bizNoUtil.generateOrderNo(BizOrderTypeEnum.PROCESS_PART) : rawCode;

        log.info("{} - 新建部位开始, code: {}", BIZ_NAME, finalCode);
        // 指定上级部位时锁定上级核验归属同一部位类型
        if (parentId != ProcessEnums.ROOT_PARENT_ID) {
            ProcessPartEntity parent = super.baseMapper.selectForUpdate(parentId);
            if (parent == null || !Objects.equals(parent.getPartType(), partType)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "上级部位不存在或不属于当前部位类型", "新建部位", String.valueOf(parentId));
            }
        }
        assertUniqueCodeAndSiblingName(partType, finalCode, parentId, name, null, "新建部位");

        // 默认工序仅作部位自身推荐属性，仅校启用存在，绝不反向改写 process_operation_part
        if (input.getDefaultOperationId() != null) {
            assertDefaultOperationEnabled(input.getDefaultOperationId(), "新建部位");
        }

        Integer sortOrder = input.getSortOrder();
        if (sortOrder == null) {
            Integer maxSort = super.baseMapper.selectMaxSortOrder(partType, parentId);
            sortOrder = (maxSort == null ? 0 : maxSort) + 1;
        }

        ProcessPartEntity entity = new ProcessPartEntity();
        entity.setPartType(partType);
        entity.setParentId(parentId);
        entity.setCode(finalCode);
        entity.setAutoCode(autoGenerated ? ProcessEnums.FLAG_YES : ProcessEnums.FLAG_NO);
        entity.setShortCode(StringUtils.stripToNull(input.getShortCode()));
        entity.setName(name);
        entity.setNameEn(StringUtils.stripToNull(input.getNameEn()));
        entity.setNameTw(StringUtils.stripToNull(input.getNameTw()));
        entity.setNameVi(StringUtils.stripToNull(input.getNameVi()));
        entity.setNameJa(StringUtils.stripToNull(input.getNameJa()));
        entity.setDefaultOperationId(input.getDefaultOperationId());
        entity.setIsAccessoryBomPart(input.getIsAccessoryBomPart() == null ? ProcessEnums.FLAG_NO : input.getIsAccessoryBomPart());
        entity.setPartIdentification(input.getPartIdentification());
        entity.setSortOrder(sortOrder);
        entity.setStatus(ProcessEnums.EnableStatus.ENABLED.getValue());
        entity.setRemark(StringUtils.stripToNull(input.getRemark()));
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        RequestUtil.verifyCurrentSession();
        try {
            super.save(entity);
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "同部位类型下编码或同级名称已存在", "新建部位", finalCode);
        }
        log.info("{} - 新建部位成功, partId: {}", BIZ_NAME, entity.getId());
        var createdId = entity.getId();
        pageFields.save("processPart",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /**
     * 编辑部位档案（禁止改 partType，差异更新、编码唯一性、同类型防环与默认工序校验，不反写关联表）。
     *
     * <p>执行流程：步骤一 -> 悲观锁行并校验版本号 ->
     * 步骤二 -> 通过 fieldAccess.merge 合并授权输入，校验编码唯一性 ->
     * 步骤三 -> 上级变化时校验移动权与同类型防环；变更编码/名称/上级时查重；变更默认工序时校启用态 ->
     * 步骤四 -> 仅更新变化列并触发 @Version 乐观锁递增。</p>
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PROCESS_PART_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "编辑部位档案"
    )
    public void update(ProcessPartUpdateDTO input) {
        log.info("{} - 编辑部位开始, partId: {}", BIZ_NAME, input.getId());
        ProcessPartEntity current = lockAndCheckVersion(input.getId(), input.getVersion(), "编辑部位");

        ProcessPartUpdateDTO original = BeanUtil.copy(current, ProcessPartUpdateDTO.class);
        ProcessPartUpdateDTO merged = fieldAccess.merge(original, input);

        String nextCode = StringUtils.stripToNull(merged.getCode());
        String nextName = StringUtils.stripToNull(merged.getName());
        if (nextCode == null || nextName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "部位编码和名称不能为空", "编辑部位", String.valueOf(current.getId()));
        }

        Long nextParentId = merged.getParentId() == null ? ProcessEnums.ROOT_PARENT_ID : merged.getParentId();
        boolean parentChanged = !Objects.equals(current.getParentId(), nextParentId);
        if (parentChanged) {
            requireOperationPermission(ProcessEnums.PERM_PART_MOVE, "缺少部位移动权限，无法变更上级部位");
            List<ProcessPartEntity> sameTypeNodes = super.baseMapper.selectAllByTypeForUpdate(current.getPartType());
            Map<Long, ProcessPartEntity> byId = sameTypeNodes.stream()
                    .collect(Collectors.toMap(ProcessPartEntity::getId, Function.identity()));
            assertNoCycleInSameTypeTree(current.getId(), nextParentId, byId, "编辑部位");
        }

        if (!Objects.equals(current.getCode(), nextCode)
                || !Objects.equals(current.getName(), nextName)
                || parentChanged) {
            assertUniqueCodeAndSiblingName(current.getPartType(), nextCode, nextParentId, nextName, current.getId(), "编辑部位");
        }

        // 仅当默认工序发生变化且非空时校验目标工序启用态，编辑其他字段时不误清已停用历史默认工序
        if (!Objects.equals(current.getDefaultOperationId(), merged.getDefaultOperationId())
                && merged.getDefaultOperationId() != null) {
            assertDefaultOperationEnabled(merged.getDefaultOperationId(), "编辑部位");
        }

        LambdaUpdateWrapper<ProcessPartEntity> wrapper = Wrappers.lambdaUpdate(ProcessPartEntity.class)
                .eq(ProcessPartEntity::getId, current.getId());
        wrapper.set(parentChanged, ProcessPartEntity::getParentId, nextParentId);
        if (!Objects.equals(current.getCode(), nextCode)) {
            wrapper.set(ProcessPartEntity::getCode, nextCode).set(ProcessPartEntity::getAutoCode, ProcessEnums.FLAG_NO);
        }
        setTextDiff(wrapper, current.getShortCode(), merged.getShortCode(), ProcessPartEntity::getShortCode);
        wrapper.set(!Objects.equals(current.getName(), nextName), ProcessPartEntity::getName, nextName);
        setTextDiff(wrapper, current.getNameEn(), merged.getNameEn(), ProcessPartEntity::getNameEn);
        setTextDiff(wrapper, current.getNameTw(), merged.getNameTw(), ProcessPartEntity::getNameTw);
        setTextDiff(wrapper, current.getNameVi(), merged.getNameVi(), ProcessPartEntity::getNameVi);
        setTextDiff(wrapper, current.getNameJa(), merged.getNameJa(), ProcessPartEntity::getNameJa);
        wrapper.set(!Objects.equals(current.getDefaultOperationId(), merged.getDefaultOperationId()),
                ProcessPartEntity::getDefaultOperationId, merged.getDefaultOperationId());
        Integer nextBom = merged.getIsAccessoryBomPart() == null ? current.getIsAccessoryBomPart() : merged.getIsAccessoryBomPart();
        wrapper.set(!Objects.equals(current.getIsAccessoryBomPart(), nextBom), ProcessPartEntity::getIsAccessoryBomPart, nextBom);
        wrapper.set(!Objects.equals(current.getPartIdentification(), merged.getPartIdentification()),
                ProcessPartEntity::getPartIdentification, merged.getPartIdentification());
        Integer nextSort = merged.getSortOrder() == null ? current.getSortOrder() : merged.getSortOrder();
        wrapper.set(!Objects.equals(current.getSortOrder(), nextSort), ProcessPartEntity::getSortOrder, nextSort);
        setTextDiff(wrapper, current.getRemark(), merged.getRemark(), ProcessPartEntity::getRemark);

        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("processPart", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(wrapper.getSqlSet())) {
            return;
        }
        ProcessPartEntity patch = new ProcessPartEntity();
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, wrapper)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "部位数据已变更，请刷新后重试",
                        "编辑部位", String.valueOf(current.getId()));
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "同部位类型下编码或同级名称已存在",
                    "编辑部位", String.valueOf(current.getId()));
        }
        log.info("{} - 编辑部位成功, partId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 批量启用或停用部位档案（前置状态不符整批拒绝）。
     *
     * <p>执行流程：步骤一 -> 校验 status 字段修改权与批内主键去重 ->
     * 步骤二 -> 按主键升序锁定目标行并核验版本号与前置状态 ->
     * 步骤三 -> 带前置状态与版本号条件更新并投递提交后审计事件。</p>
     *
     * @param input        批量定位参数
     * @param targetStatus 目标启停状态（0 停用、1 启用）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(ProcessPartBatchDTO input, int targetStatus) {
        fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_STATUS);
        boolean enable = targetStatus == ProcessEnums.EnableStatus.ENABLED.getValue();
        int expectedStatus = enable ? ProcessEnums.EnableStatus.DISABLED.getValue() : ProcessEnums.EnableStatus.ENABLED.getValue();
        String action = enable ? "启用部位档案" : "停用部位档案";

        Map<Long, Integer> versionById = extractUniqueItems(input, action);
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - {}开始, count: {}", BIZ_NAME, action, sortedIds.size());

        List<ProcessPartEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的部位，请刷新后重试", action, String.valueOf(sortedIds.size()));
        }
        Map<Long, ProcessPartEntity> byId = locked.stream()
                .collect(Collectors.toMap(ProcessPartEntity::getId, Function.identity()));

        for (Long id : sortedIds) {
            ProcessPartEntity row = byId.get(id);
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "部位数据已变更，请刷新后重试", action, String.valueOf(id));
            }
            if (!Objects.equals(row.getStatus(), expectedStatus)) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        enable ? "仅停用态部位允许启用，批内存在非停用记录" : "仅启用态部位允许停用，批内存在非启用记录",
                        action, String.valueOf(id));
            }
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (Long id : sortedIds) {
            ProcessPartEntity row = byId.get(id);
            int affected = super.baseMapper.updateStatusByIdAndVersion(
                    id, expectedStatus, targetStatus, row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "部位状态已变更，请刷新后重试", action, String.valueOf(id));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field(FIELD_STATUS)
                    .label("启停状态")
                    .before(ProcessEnums.EnableStatus.describe(expectedStatus))
                    .after(ProcessEnums.EnableStatus.describe(targetStatus))
                    .build());
            publishAuditEventAfterCommit(id, DataChangeLogActionEnum.UPDATE, action, changes);
        }
        log.info("{} - {}成功, count: {}", BIZ_NAME, action, sortedIds.size());
    }

    /**
     * 同类型同级上移或下移调整部位排序号。
     *
     * <p>执行流程：步骤一 -> 校验 sortOrder 修改权与方向 ->
     * 步骤二 -> 锁定目标节点并按默认序锁定同类型同级节点 ->
     * 步骤三 -> 校验边界、互换并在撞号时重排最小连续行段。</p>
     *
     * @param input 调序请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveOrder(ProcessPartOrderMoveDTO input) {
        fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_SORT_ORDER);
        String direction = StringUtils.trimToEmpty(input.getDirection());
        boolean moveUp = ProcessEnums.DIRECTION_UP.equals(direction);
        boolean moveDown = ProcessEnums.DIRECTION_DOWN.equals(direction);
        if (!moveUp && !moveDown) {
            throw businessError(UserErrorCode.PARAM_ERROR, "移动方向仅支持 UP 或 DOWN", "部位调序", direction);
        }

        log.info("{} - 同类型同级调序开始, partId: {}", BIZ_NAME, input.getId());
        ProcessPartEntity target = lockAndCheckVersion(input.getId(), input.getVersion(), "部位调序");
        List<ProcessPartEntity> siblings = super.baseMapper.selectSiblingsForUpdate(target.getPartType(), target.getParentId());
        int currentIndex = -1;
        for (int i = 0; i < siblings.size(); i++) {
            if (Objects.equals(siblings.get(i).getId(), target.getId())) {
                currentIndex = i;
                break;
            }
        }
        int first = moveUp ? currentIndex - 1 : currentIndex;
        if (currentIndex < 0 || first < 0 || first + 1 >= siblings.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, moveUp ? "已位于同级首位，无法上移" : "已位于同级末位，无法下移",
                    "部位调序", String.valueOf(input.getId()));
        }

        int low = siblings.get(first).getSortOrder() == null ? 0 : siblings.get(first).getSortOrder();
        int high = siblings.get(first + 1).getSortOrder() == null ? 0 : siblings.get(first + 1).getSortOrder();
        Collections.swap(siblings, first, first + 1);
        long previous = first == 0 ? -1L : (siblings.get(first - 1).getSortOrder() == null ? 0 : siblings.get(first - 1).getSortOrder());

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        String operation = moveUp ? "上移部位排序" : "下移部位排序";

        for (int i = first; i < siblings.size(); i++) {
            ProcessPartEntity item = siblings.get(i);
            int itemSort = item.getSortOrder() == null ? 0 : item.getSortOrder();
            if (i > first + 1 && itemSort > previous) {
                break;
            }
            long nextSort = Math.max(previous + 1, i == first ? low : high);
            if (nextSort > Integer.MAX_VALUE) {
                throw businessError(UserErrorCode.PARAM_ERROR, "排序号已达上限，请先调小排序号",
                        "部位调序", String.valueOf(item.getId()));
            }
            if (itemSort != (int) nextSort) {
                int affected = super.baseMapper.updateSortOrder(item.getId(), (int) nextSort, item.getVersion(), operatorId, now);
                if (affected != 1) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "部位数据已变更，请刷新后重试",
                            "部位调序", String.valueOf(item.getId()));
                }
                List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                        .field(FIELD_SORT_ORDER)
                        .label("排序号")
                        .before(String.valueOf(itemSort))
                        .after(String.valueOf((int) nextSort))
                        .build());
                publishAuditEventAfterCommit(item.getId(), DataChangeLogActionEnum.UPDATE, operation, changes);
            }
            previous = nextSort;
        }
        log.info("{} - 同类型同级调序成功, partId: {}", BIZ_NAME, input.getId());
    }

    /**
     * 同类型内跨级子树移动部位（禁止跨部位类型移动、禁止成环，移入后排目标上级末尾）。
     *
     * <p>执行流程：步骤一 -> 校验 parentId 修改权 ->
     * 步骤二 -> 锁定目标节点并锁定同类型整棵树，校验版本、非原上级、目标同类型存在且不成环 ->
     * 步骤三 -> 校验目标上级下无重名部位，计算末尾排序号并带版本更新落库。</p>
     *
     * @param input 移动请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void move(ProcessPartMoveDTO input) {
        fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_PARENT_ID);
        Long targetParentId = input.getTargetParentId() == null ? ProcessEnums.ROOT_PARENT_ID : input.getTargetParentId();
        log.info("{} - 移动部位开始, partId: {}", BIZ_NAME, input.getId());

        ProcessPartEntity initial = lockAndCheckVersion(input.getId(), input.getVersion(), "移动部位");
        List<ProcessPartEntity> sameTypeNodes = super.baseMapper.selectAllByTypeForUpdate(initial.getPartType());
        Map<Long, ProcessPartEntity> byId = sameTypeNodes.stream()
                .collect(Collectors.toMap(ProcessPartEntity::getId, Function.identity()));
        ProcessPartEntity current = byId.get(input.getId());
        if (current == null || !Objects.equals(current.getVersion(), input.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "部位数据已变更，请刷新后重试", "移动部位", String.valueOf(input.getId()));
        }
        if (Objects.equals(current.getParentId(), targetParentId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "目标上级部位与当前上级相同，无需移动", "移动部位", String.valueOf(input.getId()));
        }
        assertNoCycleInSameTypeTree(current.getId(), targetParentId, byId, "移动部位");

        boolean duplicateName = sameTypeNodes.stream().anyMatch(node ->
                !Objects.equals(node.getId(), current.getId())
                        && Objects.equals(node.getParentId(), targetParentId)
                        && Objects.equals(node.getName(), current.getName()));
        if (duplicateName) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "目标上级部位下已存在同名部位", "移动部位", current.getName());
        }

        int nextSort = sameTypeNodes.stream()
                .filter(node -> Objects.equals(node.getParentId(), targetParentId))
                .mapToInt(node -> node.getSortOrder() == null ? 0 : node.getSortOrder())
                .max()
                .orElse(0) + 1;

        RequestUtil.verifyCurrentSession();
        int affected = super.baseMapper.updateParentAndSortOrder(
                current.getId(), targetParentId, nextSort, current.getVersion(), RequestUtil.getRequestUserId(), DateUtil.now());
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "部位数据已变更，请刷新后重试", "移动部位", String.valueOf(current.getId()));
        }
        List<AuditFieldChange> changes = List.of(
                AuditFieldChange.builder().field(FIELD_PARENT_ID).label("上级部位")
                        .before(String.valueOf(current.getParentId())).after(String.valueOf(targetParentId)).build(),
                AuditFieldChange.builder().field(FIELD_SORT_ORDER).label("排序号")
                        .before(String.valueOf(current.getSortOrder())).after(String.valueOf(nextSort)).build()
        );
        publishAuditEventAfterCommit(current.getId(), DataChangeLogActionEnum.UPDATE, "移动部位档案", changes);
        log.info("{} - 移动部位成功, partId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 批量逻辑删除部位档案（锁检无批外子部位且无 process_operation_part 有效关联）。
     *
     * <p>执行流程：步骤一 -> 校验批量定位项并按主键升序锁定目标行 ->
     * 步骤二 -> 逐条校验版本、无批外未删除子部位、无工序关联 ->
     * 步骤三 -> 逐条带版本软删并发布提交后删除审计事件。</p>
     *
     * @param input 批量删除定位参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ProcessPartBatchDTO input) {
        Map<Long, Integer> versionById = extractUniqueItems(input, "删除部位档案");
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - 批量删除部位开始, count: {}", BIZ_NAME, sortedIds.size());

        List<ProcessPartEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的部位，请刷新后重试",
                    "删除部位档案", String.valueOf(sortedIds.size()));
        }
        Map<Long, ProcessPartEntity> byId = locked.stream()
                .collect(Collectors.toMap(ProcessPartEntity::getId, Function.identity()));

        for (Long id : sortedIds) {
            ProcessPartEntity row = byId.get(id);
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "部位数据已变更，请刷新后重试",
                        "删除部位档案", String.valueOf(id));
            }
            if (super.baseMapper.existsChildExcludingBatch(id, sortedIds)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "存在未删除的下级子部位，无法删除",
                        "删除部位档案", String.valueOf(id));
            }
            if (super.baseMapper.existsOperationPartRef(id)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "该部位已被工序档案关联，无法删除",
                        "删除部位档案", String.valueOf(id));
            }
        }
        // 始终核验全量反向引用，仅有实际款号查询和编码查看权时向联表传递当前范围。
        var itemScope = hasOperationPermission("product:item:query") && fieldAccess.canView("productItem", FIELD_CODE)
                ? dataScopeResolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM) : null;
        // 款号不在可见范围内时仍命中锁定的工艺路线，不能因此放行删除。
        List<String> refRouteItemCodes = productItemRouteDao.selectReferencingItemCodesByPartIds(
                sortedIds, MAX_CONFLICT_ITEM_CODES, itemScope);
        if (refRouteItemCodes != null && !refRouteItemCodes.isEmpty()) {
            // 只要有一个受限来源就统一提示，错误日志也不写入隐藏款号。
            if (refRouteItemCodes.stream().anyMatch(StringUtils::isBlank)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "该部位已被工艺路线引用，无法删除",
                        "删除部位档案", String.valueOf(sortedIds.size()));
            }
            // 仅展示权限范围内的原始业务编码。
            String itemSummary = String.join("、", refRouteItemCodes);
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "该部位已被款号【" + itemSummary + "】的工艺路线引用，无法删除",
                    "删除部位档案", itemSummary);
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (Long id : sortedIds) {
            ProcessPartEntity row = byId.get(id);
            int affected = super.baseMapper.softDeleteByIdAndVersion(id, row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "部位数据已变更，请刷新后重试",
                        "删除部位档案", String.valueOf(id));
            }
            publishAuditEventAfterCommit(id, DataChangeLogActionEnum.DELETE, "删除部位档案", List.of());
        }
        log.info("{} - 批量删除部位成功, count: {}", BIZ_NAME, sortedIds.size());
    }

    /**
     * 按当前部位类型与筛选条件按树形展示序展平全量导出（上限 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 查询并构建筛选后的部位树 ->
     * 步骤二 -> 前序遍历展平树节点并校验非空与 10,000 行上限 ->
     * 步骤三 -> 转换枚举、上级名称、默认工序名称与审计文本返回。</p>
     *
     * @param query 部位类型与筛选条件
     * @return 受控导出模型列表
     */
    @Override
    public List<ProcessPartExcelVO> queryExport(ProcessPartQueryDTO query) {
        log.info("{} - 导出部位档案开始, partType: {}", BIZ_NAME, query.getPartType());
        List<ProcessPartEntity> entities = super.baseMapper.selectTreeList(query.getPartType());
        if (entities.isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前筛选条件下没有可导出的部位数据", "导出部位档案", "0");
        }
        Map<Long, String> parentNameById = new HashMap<>(entities.size());
        for (ProcessPartEntity e : entities) {
            parentNameById.put(e.getId(), e.getName());
        }
        List<ProcessPartVO> views = BeanUtil.copyList(entities, ProcessPartVO.class);
        enrichViews(views, false);
        List<ProcessPartVO> filtered = filterViewsIfNeeded(views, query);
        List<ProcessPartVO> tree = buildTree(filtered);

        List<ProcessPartVO> flattened = new ArrayList<>();
        flattenPreOrder(tree, flattened);
        if (flattened.isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前筛选条件下没有可导出的部位数据", "导出部位档案", "0");
        }
        if (flattened.size() > ProcessEnums.MAX_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "导出数据超过上限 " + ProcessEnums.MAX_EXPORT_ROWS + " 行，请缩小筛选范围后重试",
                    "导出部位档案", String.valueOf(flattened.size()));
        }

        boolean canViewName = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_NAME);
        List<ProcessPartExcelVO> result = new ArrayList<>(flattened.size());
        for (ProcessPartVO vo : flattened) {
            ProcessPartExcelVO excel = new ProcessPartExcelVO();
            excel.setPartType(ProcessEnums.PartType.describe(vo.getPartType()));
            excel.setParentName(canViewName && vo.getParentId() != null && vo.getParentId() != ProcessEnums.ROOT_PARENT_ID
                    ? StringUtils.defaultString(parentNameById.get(vo.getParentId())) : "");
            excel.setCode(vo.getCode());
            excel.setShortCode(vo.getShortCode());
            excel.setName(vo.getName());
            excel.setNameEn(vo.getNameEn());
            excel.setNameTw(vo.getNameTw());
            excel.setNameVi(vo.getNameVi());
            excel.setNameJa(vo.getNameJa());
            excel.setDefaultOperationName(vo.getDefaultOperationName());
            excel.setIsAccessoryBomPart(Objects.equals(vo.getIsAccessoryBomPart(), ProcessEnums.FLAG_YES) ? TEXT_YES : TEXT_NO);
            excel.setPartIdentification(ProcessEnums.PartIdentification.describe(vo.getPartIdentification()));
            excel.setSortOrder(vo.getSortOrder() == null ? "" : String.valueOf(vo.getSortOrder()));
            excel.setStatus(ProcessEnums.EnableStatus.describe(vo.getStatus()));
            excel.setRemark(vo.getRemark());
            excel.setCreateByName(vo.getCreateByName());
            excel.setCreateTime(formatDateTime(vo.getCreateTime()));
            excel.setUpdateByName(vo.getUpdateByName());
            excel.setUpdateTime(formatDateTime(vo.getUpdateTime()));
            result.add(excel);
        }
        return result;
    }

    /**
     * 查询部位下拉选项列表（仅拼接有查看权的编码与名称，均无权时回退主键 ID）。
     *
     * <p>执行流程：步骤一 -> 校验 code/name 字段查看权 ->
     * 步骤二 -> 按 partType/onlyEnabled/excludeId 最小字段查询未删除部位 ->
     * 步骤三 -> 组装防泄露选项列表返回。</p>
     *
     * @param partType    可选部位类型过滤
     * @param onlyEnabled 是否仅返回启用态部位
     * @param excludeId   可选排除部位 ID
     * @return 下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions(Integer partType, Boolean onlyEnabled, Long excludeId) {
        boolean canViewCode = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_CODE);
        boolean canViewName = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_NAME);
        List<ProcessPartEntity> rows = super.lambdaQuery()
                .select(ProcessPartEntity::getId, ProcessPartEntity::getPartType,
                        ProcessPartEntity::getCode, ProcessPartEntity::getName)
                .eq(partType != null, ProcessPartEntity::getPartType, partType)
                .eq(Boolean.TRUE.equals(onlyEnabled), ProcessPartEntity::getStatus, ProcessEnums.EnableStatus.ENABLED.getValue())
                .ne(excludeId != null && excludeId > 0, ProcessPartEntity::getId, excludeId)
                .orderByAsc(ProcessPartEntity::getPartType, ProcessPartEntity::getSortOrder)
                .orderByDesc(ProcessPartEntity::getCreateTime, ProcessPartEntity::getId)
                .list();
        List<SelectOptionVO> options = new ArrayList<>(rows.size());
        for (ProcessPartEntity row : rows) {
            String label = buildSafeOptionLabel(row.getId(),
                    canViewCode ? row.getCode() : null,
                    canViewName ? row.getName() : null);
            options.add(new SelectOptionVO(row.getId(), label));
        }
        return options;
    }

    /**
     * 分页查询指定部位档案的受控变更摘要日志（强制绑定业务类型 404）。
     *
     * <p>执行流程：步骤一 -> 校验主键与部位存在 ->
     * 步骤二 -> 绑定业务类型 404 查询日志 -> 步骤三 -> 裁剪操作人信息返回。</p>
     *
     * @param id    部位主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @Override
    public PageResult<ProcessPartLogVO> queryLogs(Long id, DataChangeLogQueryDTO query) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "部位 ID 不合法", "查询变更日志", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        boolean exists = super.lambdaQuery()
                .select(ProcessPartEntity::getId)
                .eq(ProcessPartEntity::getId, id)
                .exists();
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "部位档案不存在", "查询变更日志", String.valueOf(id));
        }
        DataChangeLogQueryDTO safeQuery = new DataChangeLogQueryDTO();
        if (query != null) {
            safeQuery.setPageNum(query.getPageNum());
            safeQuery.setPageSize(query.getPageSize());
            safeQuery.setSearchCount(query.getSearchCount());
            safeQuery.setKeywords(query.getKeywords());
            safeQuery.setOperatorUserId(query.getOperatorUserId());
            safeQuery.setOperatorUserName(query.getOperatorUserName());
            safeQuery.setChangeAction(query.getChangeAction());
            safeQuery.setSourceType(query.getSourceType());
            safeQuery.setStartDate(query.getStartDate());
            safeQuery.setEndDate(query.getEndDate());
        }
        safeQuery.setBusinessType(DataChangeLogBusinessTypeEnum.PROCESS_PART_VALUE);
        safeQuery.setTargetDataId(id);

        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);
        boolean canViewOperatorName = fieldAccess.canView(RESOURCE_SYSTEM_USER, FIELD_REAL_NAME);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean includeOperatorId = canViewOperatorName
                && currentUser != null
                && Boolean.TRUE.equals(currentUser.getAdministratorFlag());

        List<ProcessPartLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            ProcessPartLogVO vo = new ProcessPartLogVO();
            vo.setId(item.getId());
            vo.setTargetDataId(item.getTargetDataId());
            vo.setBusinessType(item.getBusinessType());
            vo.setChangeAction(item.getChangeAction());
            vo.setSourceType(item.getSourceType());
            vo.setOccurTime(item.getOccurTime() != null ? item.getOccurTime() : item.getCreateTime());
            vo.setCreateTime(item.getCreateTime());
            vo.setOperation(item.getOperation());
            vo.setChangeSummary(StringUtils.isNotBlank(item.getChangeSummary()) ? item.getChangeSummary() : item.getOperation());
            vo.setOperatorUserId(includeOperatorId ? item.getOperatorUserId() : null);
            vo.setOperatorUserName(canViewOperatorName ? item.getOperatorUserName() : null);
            safeList.add(vo);
        }
        return PageUtil.convert2PageResult(page, safeList);
    }

    /**
     * 在单个本地事务中按父子拓扑顺序整批保存 11 列仅新增导入预检结果。
     *
     * <p>执行流程：步骤一 -> 复核会话、新建权限与每行提交字段修改权 ->
     * 步骤二 -> 为自动发号行批量生成 PT 编码并按同批父子依赖拓扑排序 ->
     * 步骤三 -> 依次解析实际 parentId、计算排序号并落库，并发唯一键冲突时整批回滚 ->
     * 步骤四 -> 逐档投递提交后新增审计事件。</p>
     *
     * @param prepared 预检全部通过的准备对象列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<ProcessPartPreparedBO> prepared) {
        if (prepared == null || prepared.isEmpty()) {
            return;
        }
        RequestUtil.verifyCurrentSession();
        requireOperationPermission(ProcessEnums.PERM_PART_CREATE, "缺少部位档案新建权限");
        log.info("{} - 事务保存导入部位开始, count: {}", BIZ_NAME, prepared.size());

        int autoCount = 0;
        for (ProcessPartPreparedBO bo : prepared) {
            if (bo.isAutoCode()) {
                autoCount++;
            }
            if (bo.getSubmittedFields() != null) {
                for (String field : bo.getSubmittedFields()) {
                    fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_PART, field);
                }
            }
        }

        Iterator<String> autoCodeIter = autoCount > 0
                ? bizNoUtil.generateOrderNos(BizOrderTypeEnum.PROCESS_PART, autoCount).iterator()
                : Collections.emptyIterator();

        // 按父子拓扑序排序，确保同批父节点先于子节点插入取得主键 ID
        List<ProcessPartPreparedBO> topoOrdered = topologicalSort(prepared);
        Map<String, Long> insertedByTypeCode = new HashMap<>(topoOrdered.size());
        Map<String, Integer> maxSortCache = new HashMap<>();

        for (ProcessPartPreparedBO bo : topoOrdered) {
            Long parentId = ProcessEnums.ROOT_PARENT_ID;
            if (bo.getExistingParentId() != null) {
                parentId = bo.getExistingParentId();
            } else if (bo.getParentCode() != null) {
                Long resolved = insertedByTypeCode.get(bo.getPartType() + ":" + bo.getParentCode());
                if (resolved == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR,
                            "第 " + bo.getRowNumber() + " 行上级部位编码解析失败：" + bo.getParentCode(),
                            "导入保存", bo.getParentCode());
                }
                parentId = resolved;
            }

            String finalCode = bo.isAutoCode() ? autoCodeIter.next() : bo.getCode();
            String sortKey = bo.getPartType() + ":" + parentId;
            final Long finalParentId = parentId;
            int nextSort = maxSortCache.computeIfAbsent(sortKey, k -> {
                Integer max = super.baseMapper.selectMaxSortOrder(bo.getPartType(), finalParentId);
                return max == null ? 0 : max;
            }) + 1;
            maxSortCache.put(sortKey, nextSort);

            ProcessPartEntity entity = new ProcessPartEntity();
            entity.setPartType(bo.getPartType());
            entity.setParentId(parentId);
            entity.setCode(finalCode);
            entity.setAutoCode(bo.isAutoCode() ? ProcessEnums.FLAG_YES : ProcessEnums.FLAG_NO);
            entity.setShortCode(bo.getShortCode());
            entity.setName(bo.getName());
            entity.setNameEn(bo.getNameEn());
            entity.setNameTw(bo.getNameTw());
            entity.setNameVi(bo.getNameVi());
            entity.setNameJa(bo.getNameJa());
            entity.setIsAccessoryBomPart(bo.getIsAccessoryBomPart() == null ? ProcessEnums.FLAG_NO : bo.getIsAccessoryBomPart());
            entity.setSortOrder(nextSort);
            entity.setStatus(ProcessEnums.EnableStatus.ENABLED.getValue());
            entity.setRemark(bo.getRemark());
            entity.setVersion(0);
            entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
            try {
                super.save(entity);
                pageFields.save("processPart", entity.getId(), null, true);
            } catch (DuplicateKeyException duplicate) {
                throw businessError(UserErrorCode.ALREADY_EXIST,
                        "第 " + bo.getRowNumber() + " 行部位编码或同级名称已被并发占用",
                        "导入保存", finalCode);
            }
            insertedByTypeCode.put(bo.getPartType() + ":" + finalCode, entity.getId());
            publishAuditEventAfterCommit(entity.getId(), DataChangeLogActionEnum.INSERT, "导入新建部位档案", List.of());
        }
        log.info("{} - 事务保存导入部位成功, count: {}", BIZ_NAME, topoOrdered.size());
    }

    /** 批量填充审计人姓名与默认工序跨资源码名。 */
    private void enrichViews(List<ProcessPartVO> rows, boolean detail) {
        if (rows.isEmpty()) {
            return;
        }
        userService.fillAuditNames(rows, ProcessEnums.RESOURCE_PROCESS_PART, detail);
        boolean canViewDefaultOp = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_DEFAULT_OP_ID);
        if (!canViewDefaultOp) {
            return;
        }
        Set<Long> opIds = new LinkedHashSet<>();
        for (ProcessPartVO vo : rows) {
            if (vo.getDefaultOperationId() != null) {
                opIds.add(vo.getDefaultOperationId());
            }
        }
        if (opIds.isEmpty()) {
            return;
        }
        Map<Long, ProcessOperationEntity> opMap = processOperationDao.selectList(Wrappers.lambdaQuery(ProcessOperationEntity.class)
                        .select(ProcessOperationEntity::getId, ProcessOperationEntity::getCode, ProcessOperationEntity::getName)
                        .in(ProcessOperationEntity::getId, opIds))
                .stream().collect(Collectors.toMap(ProcessOperationEntity::getId, Function.identity()));
        for (ProcessPartVO vo : rows) {
            if (vo.getDefaultOperationId() != null) {
                ProcessOperationEntity op = opMap.get(vo.getDefaultOperationId());
                if (op != null) {
                    vo.setDefaultOperationCode(op.getCode());
                    vo.setDefaultOperationName(op.getName());
                }
            }
        }
    }

    /** 按筛选条件过滤部位视图并保留命中分支的完整祖先路径（仅匹配当前用户有查看权的字段）。 */
    private List<ProcessPartVO> filterViewsIfNeeded(List<ProcessPartVO> views, ProcessPartQueryDTO query) {
        String keyword = StringUtils.stripToNull(query.getKeyword());
        String code = StringUtils.stripToNull(query.getCode());
        String name = StringUtils.stripToNull(query.getName());
        Integer status = query.getStatus();
        String remark = StringUtils.stripToNull(query.getRemark());
        if (keyword == null && code == null && name == null && status == null && remark == null) {
            return views;
        }

        boolean canViewCode = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_CODE);
        boolean canViewShortCode = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_SHORT_CODE);
        boolean canViewName = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_NAME);
        boolean canViewStatus = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_STATUS);
        boolean canViewRemark = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_PART, FIELD_REMARK);

        Map<Long, ProcessPartVO> byId = views.stream()
                .collect(Collectors.toMap(ProcessPartVO::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        Set<Long> keptIds = new HashSet<>();
        for (ProcessPartVO vo : views) {
            boolean ok = true;
            if (keyword != null) {
                boolean kwHit = (canViewCode && StringUtils.containsIgnoreCase(vo.getCode(), keyword))
                        || (canViewShortCode && StringUtils.containsIgnoreCase(vo.getShortCode(), keyword))
                        || (canViewName && StringUtils.containsIgnoreCase(vo.getName(), keyword));
                ok = ok && kwHit;
            }
            if (code != null) {
                ok = ok && canViewCode && StringUtils.containsIgnoreCase(vo.getCode(), code);
            }
            if (name != null) {
                ok = ok && canViewName && StringUtils.containsIgnoreCase(vo.getName(), name);
            }
            if (status != null) {
                ok = ok && canViewStatus && Objects.equals(vo.getStatus(), status);
            }
            if (remark != null) {
                ok = ok && canViewRemark && StringUtils.containsIgnoreCase(vo.getRemark(), remark);
            }
            if (ok) {
                Long cursor = vo.getId();
                Set<Long> guard = new HashSet<>();
                while (cursor != null && cursor != ProcessEnums.ROOT_PARENT_ID && guard.add(cursor)) {
                    keptIds.add(cursor);
                    ProcessPartVO node = byId.get(cursor);
                    cursor = node == null ? null : node.getParentId();
                }
            }
        }
        return views.stream().filter(vo -> keptIds.contains(vo.getId())).toList();
    }

    /** 将平铺部位视图按父子关系组装为无虚拟根多级树。 */
    private List<ProcessPartVO> buildTree(List<ProcessPartVO> views) {
        Map<Long, ProcessPartVO> nodeMap = new LinkedHashMap<>(views.size());
        for (ProcessPartVO vo : views) {
            vo.setChildren(new ArrayList<>());
            nodeMap.put(vo.getId(), vo);
        }
        List<ProcessPartVO> roots = new ArrayList<>();
        for (ProcessPartVO vo : nodeMap.values()) {
            Long parentId = vo.getParentId();
            ProcessPartVO parent = (parentId == null || parentId == ProcessEnums.ROOT_PARENT_ID)
                    ? null : nodeMap.get(parentId);
            if (parent == null) {
                roots.add(vo);
            } else {
                parent.getChildren().add(vo);
            }
        }
        return roots;
    }

    /** 前序遍历展平多级部位树（保持树形展示顺序导出）。 */
    private void flattenPreOrder(List<ProcessPartVO> nodes, List<ProcessPartVO> target) {
        for (ProcessPartVO node : nodes) {
            target.add(node);
            if (node.getChildren() != null && !node.getChildren().isEmpty()) {
                flattenPreOrder(node.getChildren(), target);
            }
        }
    }

    /** 对同批导入记录按父子依赖执行拓扑排序（保证父节点先落库取得主键）。 */
    private List<ProcessPartPreparedBO> topologicalSort(List<ProcessPartPreparedBO> items) {
        Map<String, ProcessPartPreparedBO> batchByTypeCode = new HashMap<>();
        for (ProcessPartPreparedBO bo : items) {
            if (!bo.isAutoCode() && bo.getCode() != null) {
                batchByTypeCode.put(bo.getPartType() + ":" + bo.getCode(), bo);
            }
        }
        List<ProcessPartPreparedBO> ordered = new ArrayList<>(items.size());
        Set<ProcessPartPreparedBO> visited = new HashSet<>();
        Set<ProcessPartPreparedBO> visiting = new HashSet<>();
        for (ProcessPartPreparedBO bo : items) {
            visitTopo(bo, batchByTypeCode, visiting, visited, ordered);
        }
        return ordered;
    }

    /** 深度优先拓扑访问节点，检测并拦截任何未预期环路。 */
    private void visitTopo(ProcessPartPreparedBO node,
                           Map<String, ProcessPartPreparedBO> batchByTypeCode,
                           Set<ProcessPartPreparedBO> visiting,
                           Set<ProcessPartPreparedBO> visited,
                           List<ProcessPartPreparedBO> ordered) {
        if (visited.contains(node)) {
            return;
        }
        if (!visiting.add(node)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "导入数据存在循环上下级引用", "导入保存", String.valueOf(node.getRowNumber()));
        }
        if (node.getExistingParentId() == null && node.getParentCode() != null) {
            ProcessPartPreparedBO parent = batchByTypeCode.get(node.getPartType() + ":" + node.getParentCode());
            if (parent != null) {
                visitTopo(parent, batchByTypeCode, visiting, visited, ordered);
            }
        }
        visiting.remove(node);
        visited.add(node);
        ordered.add(node);
    }

    /** 校验 (partType, code) 与同类型同上级 name 唯一。 */
    private void assertUniqueCodeAndSiblingName(Integer partType, String code, Long parentId, String name,
                                                Long excludeId, String action) {
        boolean codeExists = super.lambdaQuery()
                .select(ProcessPartEntity::getId)
                .eq(ProcessPartEntity::getPartType, partType)
                .eq(ProcessPartEntity::getCode, code)
                .ne(excludeId != null, ProcessPartEntity::getId, excludeId)
                .exists();
        if (codeExists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "同部位类型下部位编码已存在", action, code);
        }
        boolean nameExists = super.lambdaQuery()
                .select(ProcessPartEntity::getId)
                .eq(ProcessPartEntity::getPartType, partType)
                .eq(ProcessPartEntity::getParentId, parentId)
                .eq(ProcessPartEntity::getName, name)
                .ne(excludeId != null, ProcessPartEntity::getId, excludeId)
                .exists();
        if (nameExists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "同部位类型同上级下部位名称已存在", action, name);
        }
    }

    /** 校验默认工序存在未删除且处于启用态（仅推荐属性校验，绝不修改 process_operation_part）。 */
    private void assertDefaultOperationEnabled(Long operationId, String action) {
        ProcessOperationEntity op = processOperationDao.selectOne(Wrappers.lambdaQuery(ProcessOperationEntity.class)
                .select(ProcessOperationEntity::getId, ProcessOperationEntity::getStatus)
                .eq(ProcessOperationEntity::getId, operationId));
        if (op == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "所选默认工序不存在或已删除", action, String.valueOf(operationId));
        }
        if (!Objects.equals(op.getStatus(), ProcessEnums.EnableStatus.ENABLED.getValue())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "默认工序必须选择启用态工序", action, String.valueOf(operationId));
        }
    }

    /** 在已锁定的同部位类型树中校验目标上级存在、同类型且不构成循环。 */
    private void assertNoCycleInSameTypeTree(Long nodeId, Long targetParentId,
                                             Map<Long, ProcessPartEntity> sameTypeById, String action) {
        if (targetParentId == ProcessEnums.ROOT_PARENT_ID) {
            return;
        }
        if (Objects.equals(nodeId, targetParentId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "上级部位不能选择自身", action, String.valueOf(nodeId));
        }
        if (!sameTypeById.containsKey(targetParentId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "目标上级部位不存在或不属于当前部位类型（禁止跨类型移动）",
                    action, String.valueOf(targetParentId));
        }
        Long cursor = targetParentId;
        Set<Long> seen = new HashSet<>();
        while (cursor != null && cursor != ProcessEnums.ROOT_PARENT_ID && seen.add(cursor)) {
            if (Objects.equals(cursor, nodeId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "不能将部位移动到自身下级子部位中", action, String.valueOf(nodeId));
            }
            ProcessPartEntity parent = sameTypeById.get(cursor);
            cursor = parent == null ? null : parent.getParentId();
        }
    }

    /** 悲观锁定单条未删除部位并校验版本号。 */
    private ProcessPartEntity lockAndCheckVersion(Long id, Integer expectedVersion, String action) {
        ProcessPartEntity current = super.baseMapper.selectForUpdate(id);
        if (current == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "部位档案不存在", action, String.valueOf(id));
        }
        if (!Objects.equals(current.getVersion(), expectedVersion)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "部位数据已变更，请刷新后重试", action, String.valueOf(id));
        }
        return current;
    }

    /** 提取去重后的批量定位项映射。 */
    private Map<Long, Integer> extractUniqueItems(ProcessPartBatchDTO input, String action) {
        Map<Long, Integer> versionById = new LinkedHashMap<>();
        for (ProcessPartBatchDTO.Item item : input.getItems()) {
            if (versionById.putIfAbsent(item.getId(), item.getVersion()) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "操作列表中存在重复部位", action, String.valueOf(item.getId()));
            }
        }
        return versionById;
    }

    /** 可空文本列差异设置。 */
    private void setTextDiff(LambdaUpdateWrapper<ProcessPartEntity> wrapper,
                             String oldValue,
                             String rawNewValue,
                             SFunction<ProcessPartEntity, String> getter) {
        String nextValue = StringUtils.stripToNull(rawNewValue);
        wrapper.set(!Objects.equals(oldValue, nextValue), getter, nextValue);
    }

    /** 安全拼接防泄露下拉展示标签。 */
    private String buildSafeOptionLabel(Long id, String code, String name) {
        boolean hasCode = StringUtils.isNotBlank(code);
        boolean hasName = StringUtils.isNotBlank(name);
        if (hasCode && hasName) {
            return code + " - " + name;
        }
        if (hasName) {
            return name;
        }
        if (hasCode) {
            return code;
        }
        return String.valueOf(id);
    }

    /** 执行流程：管理员按原策略放行 -> 其他账号复用当前登录的最终动作集合。 */
    private boolean hasOperationPermission(String permissionCode) {
        // 权限来自当前执行身份，不能根据用户名称或部门推断。
        RequestUser user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) {
            return true;
        }
        // 无权限集合或缺少指定动作时拒绝。
        UserPermission permission = RequestUtil.getUserPermission();
        return permission != null && permission.getPermissionList() != null
                && permission.getPermissionList().contains(permissionCode);
    }

    /** 执行流程：按原动作校验 -> 缺权时返回统一拒绝。 */
    private void requireOperationPermission(String permissionCode, String message) {
        if (!hasOperationPermission(permissionCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION, message, "权限校验", permissionCode);
        }
    }

    /** 事务提交后发布部位档案（404）数据变更审计事件。 */
    private void publishAuditEventAfterCommit(Long targetId,
                                              DataChangeLogActionEnum action,
                                              String operation,
                                              List<AuditFieldChange> fields) {
        AuditContext context = AuditContextHolder.get();
        if (context == null) {
            RequestUser user = RequestUtil.getRequestUser();
            context = AuditContext.builder()
                    .requestId(UUID.randomUUID().toString())
                    .userId(user == null ? null : user.getUserId())
                    .userType(user == null || user.getUserType() == null ? null : user.getUserType().getValue())
                    .userName(user == null ? null : user.getUserName())
                    .occurTime(DateUtil.now())
                    .clientIp(user == null ? null : user.getIp())
                    .userAgent(user == null ? null : user.getUserAgent())
                    .build();
        }
        List<AuditFieldChange> safeFields = fields == null ? List.of() : List.copyOf(fields);
        String summary = safeFields.isEmpty() ? operation : operation + "，变更字段 " + safeFields.size() + " 个";
        DataChangeAuditEventCommand event = new DataChangeAuditEventCommand(
                context,
                targetId,
                DataChangeLogBusinessTypeEnum.PROCESS_PART_VALUE,
                action.getValue(),
                AuditChangeSourceTypeEnum.HUMAN.getValue(),
                null,
                operation,
                null,
                null,
                null,
                null,
                summary,
                safeFields
        );
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    auditEventPublisher.publish(event);
                }
            });
            return;
        }
        auditEventPublisher.publish(event);
    }

    /** 格式化导出时间文本。 */
    private String formatDateTime(LocalDateTime time) {
        return time == null ? "" : DateUtil.format(time, DateFormatterEnum.YMD_HMS);
    }

    /** 统一记录错误日志并构造业务异常。 */
    private BusinessException businessError(UserErrorCode code, String message, String operation, String keyValue) {
        BusinessException exception = new BusinessException(code, message);
        log.error("{} - {}, target: {}", BIZ_NAME, operation, keyValue, exception);
        return exception;
    }
}
