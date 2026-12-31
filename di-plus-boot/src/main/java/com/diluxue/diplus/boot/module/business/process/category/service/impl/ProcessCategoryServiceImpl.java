package com.diluxue.diplus.boot.module.business.process.category.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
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
import com.diluxue.diplus.boot.module.business.process.category.dao.ProcessCategoryDao;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryActionDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryMoveDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.entity.ProcessCategoryEntity;
import com.diluxue.diplus.boot.module.business.process.category.domain.vo.ProcessCategoryLogVO;
import com.diluxue.diplus.boot.module.business.process.category.domain.vo.ProcessCategoryVO;
import com.diluxue.diplus.boot.module.business.process.category.service.ProcessCategoryService;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.product.category.dao.ProductCategoryDao;
import com.diluxue.diplus.boot.module.business.product.category.domain.entity.ProductCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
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
 * 工序分类树核心业务服务实现。
 *
 * <p>负责无虚拟根多级树查询与定位、自动发 PC 码、编码全局唯一与同级名称唯一、
 * 部门/款号/款号分类跨模块权限与数据范围校验、款号全局独占核验、编辑保护不可见及已停用旧关联、
 * 同级调序、跨级防环移动及删前子分类/工序引用拦截。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessCategoryServiceImpl extends ServiceImpl<ProcessCategoryDao, ProcessCategoryEntity>
        implements ProcessCategoryService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 日志归属业务名称常量。 */
    private static final String BIZ_NAME = "工序分类";

    /** 来源模块操作权：部门查询。 */
    private static final String PERM_DEPT_QUERY = "system:department:query";

    /** 来源模块操作权：款号查询。 */
    private static final String PERM_ITEM_QUERY = "product:item:query";

    /** 来源模块操作权：款号分类查询。 */
    private static final String PERM_ITEM_CATEGORY_QUERY = "product:category:query";

    /** 跨资源标识：系统用户。 */
    private static final String RESOURCE_SYSTEM_USER = "systemUser";

    /** 跨资源标识：款号主档。 */
    private static final String RESOURCE_PRODUCT_ITEM = "productItem";

    /** 跨资源标识：款号分类。 */
    private static final String RESOURCE_PRODUCT_CATEGORY = "productCategory";

    /** 字段标识常量集合。 */
    private static final String FIELD_PARENT_ID = "parentId";
    private static final String FIELD_CODE = "code";
    private static final String FIELD_NAME = "name";
    private static final String FIELD_SORT_ORDER = "sortOrder";
    private static final String FIELD_DEPARTMENT_IDS = "departmentIds";
    private static final String FIELD_ITEM_IDS = "itemIds";
    private static final String FIELD_ITEM_CATEGORY_IDS = "itemCategoryIds";
    private static final String FIELD_REAL_NAME = "realName";

    /** 已停用款号展示后缀。 */
    private static final String DISABLED_SUFFIX = "（已停用）";

    private final FieldAccess fieldAccess;
    private final BizNoUtil bizNoUtil;
    private final UserService userService;
    private final DepartmentDao departmentDao;
    private final ProductItemDao productItemDao;
    private final ProductCategoryDao productCategoryDao;
    private final DataScopeOperations dataScopeOperations;
    private final DataChangeLogDao dataChangeLogDao;
    private final AuditEventPublisher auditEventPublisher;

    /**
     * 查询无虚拟根完整工序分类树（支持关键字定位并保留匹配节点的完整祖先路径）。
     *
     * <p>执行流程：步骤一 -> 按默认稳定序读取全部未删除工序分类 ->
     * 步骤二 -> 若提供关键字则仅按当前有权查看的编码/名称过滤并保留命中分支祖先链 ->
     * 步骤三 -> 批量填充审计人姓名及受控来源关联名称，构建多级树返回。</p>
     *
     * @param keyword 可选关键字
     * @return 工序分类顶级节点树列表
     */
    @Override
    public List<ProcessCategoryVO> queryTree(String keyword) {
        String normalizedKeyword = StringUtils.stripToNull(keyword);
        log.info("{} - 查询工序分类树, keyword: {}", BIZ_NAME, StringUtils.defaultString(normalizedKeyword));
        // 按同级排序号升序、创建时间与主键降序读取全部未删除分类
        List<ProcessCategoryEntity> allEntities = super.lambdaQuery()
                .orderByAsc(ProcessCategoryEntity::getSortOrder)
                .orderByDesc(ProcessCategoryEntity::getCreateTime, ProcessCategoryEntity::getId)
                .list();
        if (allEntities.isEmpty()) {
            return List.of();
        }
        List<ProcessCategoryVO> views = BeanUtil.copyList(allEntities, ProcessCategoryVO.class);
        userService.fillAuditNames(views, ProcessEnums.RESOURCE_PROCESS_CATEGORY, false);
        fillReferenceNames(views);

        // 关键字过滤仅基于当前用户有权查看的编码与名称，防止旁路探测无权文本
        if (normalizedKeyword != null) {
            boolean canViewCode = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_CATEGORY, FIELD_CODE);
            boolean canViewName = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_CATEGORY, FIELD_NAME);
            views = filterTreeViewsByKeyword(views, normalizedKeyword, canViewCode, canViewName);
        }
        return buildTree(views);
    }

    /**
     * 查询单条工序分类详情。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性并读取实体 ->
     * 步骤二 -> 转换为视图并填充审计人姓名（管理员详情保留 ID）与受控外部关联名称返回。</p>
     *
     * @param id 工序分类主键 ID
     * @return 工序分类详情视图
     */
    @Override
    public ProcessCategoryVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序分类 ID 不合法", "查询详情", String.valueOf(id));
        }
        log.info("{} - 查询工序分类详情, categoryId: {}", BIZ_NAME, id);
        ProcessCategoryEntity entity = super.getById(id);
        if (entity == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工序分类不存在", "查询详情", String.valueOf(id));
        }
        ProcessCategoryVO vo = BeanUtil.copy(entity, ProcessCategoryVO.class);
        userService.fillAuditNames(List.of(vo), ProcessEnums.RESOURCE_PROCESS_CATEGORY, true);
        fillReferenceNames(List.of(vo));
        return vo;
    }

    /**
     * 新建工序分类节点（留空发 PC 码，校验编码全局唯一、同级名称唯一、来源权限范围及款号全局独占）。
     *
     * <p>执行流程：步骤一 -> 规范化上级、名称与编码（留空发 PC 码） ->
     * 步骤二 -> 锁定上级（非顶级时）并核验编码全局唯一与同级名称唯一 ->
     * 步骤三 -> 校验并去重部门/款号/款号分类关联（含来源权限、数据范围、启用态与款号全局独占） ->
     * 步骤四 -> 留空排序号取同级最大加 1，复核会话落库并返回雪花主键 ID。</p>
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建工序分类主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PROCESS_CATEGORY_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新建工序分类"
    )
    public Long create(ProcessCategoryAddDTO input) {
        String name = StringUtils.stripToNull(input.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类名称不能为空", "新建工序分类", "blank");
        }
        Long parentId = input.getParentId() == null ? ProcessEnums.ROOT_PARENT_ID : input.getParentId();
        String rawCode = StringUtils.stripToNull(input.getCode());
        boolean autoGenerated = rawCode == null;
        String finalCode = autoGenerated ? bizNoUtil.generateOrderNo(BizOrderTypeEnum.PROCESS_CATEGORY) : rawCode;

        log.info("{} - 新建工序分类开始, code: {}", BIZ_NAME, finalCode);
        // 指定非顶级上级时锁定上级节点防止并发删除
        if (parentId != ProcessEnums.ROOT_PARENT_ID) {
            ProcessCategoryEntity parent = super.baseMapper.selectForUpdate(parentId);
            if (parent == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "上级工序分类不存在", "新建工序分类", String.valueOf(parentId));
            }
        }
        assertUniqueCodeAndSiblingName(finalCode, parentId, name, null, "新建工序分类");

        // 有序去重并校验关联部门、款号（全局独占）及款号分类
        List<Long> departmentIds = validateNewDepartmentIds(deduplicateIds(input.getDepartmentIds()), "新建工序分类");
        List<Long> itemIds = validateNewItemIds(deduplicateIds(input.getItemIds()), null, "新建工序分类");
        List<Long> itemCategoryIds = validateNewItemCategoryIds(deduplicateIds(input.getItemCategoryIds()), "新建工序分类");

        Integer sortOrder = input.getSortOrder();
        if (sortOrder == null) {
            Integer maxSort = super.baseMapper.selectMaxSortOrder(parentId);
            sortOrder = (maxSort == null ? 0 : maxSort) + 1;
        }

        ProcessCategoryEntity entity = new ProcessCategoryEntity();
        entity.setParentId(parentId);
        entity.setCode(finalCode);
        entity.setAutoCode(autoGenerated ? ProcessEnums.FLAG_YES : ProcessEnums.FLAG_NO);
        entity.setName(name);
        entity.setSortOrder(sortOrder);
        entity.setIsSampleIe(input.getIsSampleIe() == null ? ProcessEnums.FLAG_NO : input.getIsSampleIe());
        entity.setIsSampleAddIe(input.getIsSampleAddIe() == null ? ProcessEnums.FLAG_NO : input.getIsSampleAddIe());
        entity.setDepartmentIds(departmentIds);
        entity.setItemIds(itemIds);
        entity.setItemCategoryIds(itemCategoryIds);
        entity.setRemark(StringUtils.stripToNull(input.getRemark()));
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        RequestUtil.verifyCurrentSession();
        try {
            super.save(entity);
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工序分类编码或同级名称已存在", "新建工序分类", finalCode);
        }
        log.info("{} - 新建工序分类成功, categoryId: {}", BIZ_NAME, entity.getId());
        var createdId = entity.getId();
        pageFields.save("processCategory",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /**
     * 编辑工序分类节点（差异更新、编码唯一性、防环、款号全局独占与不可见/停用历史关联保护）。
     *
     * <p>执行流程：步骤一 -> 锁定目标行并核对版本号 ->
     * 步骤二 -> 通过 fieldAccess.merge 合并授权输入，改码时同步更新编码来源 ->
     * 步骤三 -> 若变更上级则锁树执行防环校验；校验变更后的编码与同级名称唯一 ->
     * 步骤四 -> 对显式提交的部门/款号/款号分类执行来源权限、范围、款号独占与不可见/停用历史关联保留合并 ->
     * 步骤五 -> 仅提交变化列并触发 @Version 乐观锁递增。</p>
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PROCESS_CATEGORY_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "编辑工序分类"
    )
    public void update(ProcessCategoryUpdateDTO input) {
        log.info("{} - 编辑工序分类开始, categoryId: {}", BIZ_NAME, input.getId());
        ProcessCategoryEntity current = lockAndCheckVersion(input.getId(), input.getVersion(), "编辑工序分类");

        ProcessCategoryUpdateDTO original = BeanUtil.copy(current, ProcessCategoryUpdateDTO.class);
        ProcessCategoryUpdateDTO merged = fieldAccess.merge(original, input);

        String nextCode = StringUtils.stripToNull(merged.getCode());
        String nextName = StringUtils.stripToNull(merged.getName());
        if (nextCode == null || nextName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类编码和名称不能为空", "编辑工序分类", String.valueOf(current.getId()));
        }

        Long nextParentId = merged.getParentId() == null ? ProcessEnums.ROOT_PARENT_ID : merged.getParentId();
        boolean parentChanged = !Objects.equals(current.getParentId(), nextParentId);
        if (parentChanged) {
            requireOperationPermission(ProcessEnums.PERM_CATEGORY_MOVE, "缺少工序分类移动权限，无法变更上级分类");
            validateNoCycleOnMove(current.getId(), nextParentId, "编辑工序分类");
        }

        if (!Objects.equals(current.getCode(), nextCode)
                || !Objects.equals(current.getName(), nextName)
                || parentChanged) {
            assertUniqueCodeAndSiblingName(nextCode, nextParentId, nextName, current.getId(), "编辑工序分类");
        }

        // 未显式提交关联字段时严格保留原值；显式提交时保护不可见或历史已停用关联不被误清
        List<Long> currentDeptIds = safeList(current.getDepartmentIds());
        List<Long> nextDeptIds = fieldAccess.submitted(input, FIELD_DEPARTMENT_IDS)
                ? mergeUpdatedDepartmentIds(currentDeptIds, deduplicateIds(merged.getDepartmentIds()))
                : currentDeptIds;

        List<Long> currentItemIds = safeList(current.getItemIds());
        List<Long> nextItemIds = fieldAccess.submitted(input, FIELD_ITEM_IDS)
                ? mergeUpdatedItemIds(current.getId(), currentItemIds, deduplicateIds(merged.getItemIds()))
                : currentItemIds;

        List<Long> currentItemCatIds = safeList(current.getItemCategoryIds());
        List<Long> nextItemCatIds = fieldAccess.submitted(input, FIELD_ITEM_CATEGORY_IDS)
                ? mergeUpdatedItemCategoryIds(currentItemCatIds, deduplicateIds(merged.getItemCategoryIds()))
                : currentItemCatIds;

        Integer nextSortOrder = merged.getSortOrder() == null ? current.getSortOrder() : merged.getSortOrder();
        Integer nextSampleIe = merged.getIsSampleIe() == null ? current.getIsSampleIe() : merged.getIsSampleIe();
        Integer nextSampleAddIe = merged.getIsSampleAddIe() == null ? current.getIsSampleAddIe() : merged.getIsSampleAddIe();
        String nextRemark = StringUtils.stripToNull(merged.getRemark());

        // 组装差异更新：JSON 列通过携带新值的 entity 字段交由 LongJsonListTypeHandler 持久化，其余标量列用 wrapper 显式控制
        boolean changed = false;
        ProcessCategoryEntity patch = new ProcessCategoryEntity();
        patch.setVersion(current.getVersion());
        LambdaUpdateWrapper<ProcessCategoryEntity> wrapper = Wrappers.lambdaUpdate(ProcessCategoryEntity.class)
                .eq(ProcessCategoryEntity::getId, current.getId());

        if (parentChanged) {
            wrapper.set(ProcessCategoryEntity::getParentId, nextParentId);
            changed = true;
        }
        if (!Objects.equals(current.getCode(), nextCode)) {
            wrapper.set(ProcessCategoryEntity::getCode, nextCode).set(ProcessCategoryEntity::getAutoCode, ProcessEnums.FLAG_NO);
            changed = true;
        }
        if (!Objects.equals(current.getName(), nextName)) {
            wrapper.set(ProcessCategoryEntity::getName, nextName);
            changed = true;
        }
        if (!Objects.equals(current.getSortOrder(), nextSortOrder)) {
            wrapper.set(ProcessCategoryEntity::getSortOrder, nextSortOrder);
            changed = true;
        }
        if (!Objects.equals(current.getIsSampleIe(), nextSampleIe)) {
            wrapper.set(ProcessCategoryEntity::getIsSampleIe, nextSampleIe);
            changed = true;
        }
        if (!Objects.equals(current.getIsSampleAddIe(), nextSampleAddIe)) {
            wrapper.set(ProcessCategoryEntity::getIsSampleAddIe, nextSampleAddIe);
            changed = true;
        }
        if (!Objects.equals(currentDeptIds, nextDeptIds)) {
            patch.setDepartmentIds(nextDeptIds);
            changed = true;
        }
        if (!Objects.equals(currentItemIds, nextItemIds)) {
            patch.setItemIds(nextItemIds);
            changed = true;
        }
        if (!Objects.equals(currentItemCatIds, nextItemCatIds)) {
            patch.setItemCategoryIds(nextItemCatIds);
            changed = true;
        }
        if (!Objects.equals(current.getRemark(), nextRemark)) {
            wrapper.set(ProcessCategoryEntity::getRemark, nextRemark);
            changed = true;
        }
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("processCategory", input.getId(), input.getExtensions(), false);
        if (!changed && !extensionsChanged) {
            return;
        }

        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, wrapper)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序分类数据已变更，请刷新后重试",
                        "编辑工序分类", String.valueOf(current.getId()));
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工序分类编码或同级名称已存在",
                    "编辑工序分类", String.valueOf(current.getId()));
        }
        log.info("{} - 编辑工序分类成功, categoryId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 同级上移或下移调整工序分类排序号。
     *
     * <p>执行流程：步骤一 -> 校验 sortOrder 修改权与方向合法性 ->
     * 步骤二 -> 锁定目标节点并按默认序锁定同级全部节点 ->
     * 步骤三 -> 校验边界并互换位置，撞号时重排最小连续行段并发布提交后审计事件。</p>
     *
     * @param input 调序请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveOrder(ProcessCategoryOrderMoveDTO input) {
        fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_CATEGORY, FIELD_SORT_ORDER);
        String direction = StringUtils.trimToEmpty(input.getDirection());
        boolean moveUp = ProcessEnums.DIRECTION_UP.equals(direction);
        boolean moveDown = ProcessEnums.DIRECTION_DOWN.equals(direction);
        if (!moveUp && !moveDown) {
            throw businessError(UserErrorCode.PARAM_ERROR, "移动方向仅支持 UP 或 DOWN", "分类调序", direction);
        }

        log.info("{} - 同级调整分类排序开始, categoryId: {}", BIZ_NAME, input.getId());
        ProcessCategoryEntity target = lockAndCheckVersion(input.getId(), input.getVersion(), "分类调序");
        List<ProcessCategoryEntity> siblings = super.baseMapper.selectSiblingsForUpdate(target.getParentId());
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
                    "分类调序", String.valueOf(input.getId()));
        }

        int low = siblings.get(first).getSortOrder() == null ? 0 : siblings.get(first).getSortOrder();
        int high = siblings.get(first + 1).getSortOrder() == null ? 0 : siblings.get(first + 1).getSortOrder();
        Collections.swap(siblings, first, first + 1);
        long previous = first == 0 ? -1L : (siblings.get(first - 1).getSortOrder() == null ? 0 : siblings.get(first - 1).getSortOrder());

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        String operation = moveUp ? "上移工序分类排序" : "下移工序分类排序";

        for (int i = first; i < siblings.size(); i++) {
            ProcessCategoryEntity item = siblings.get(i);
            int itemSort = item.getSortOrder() == null ? 0 : item.getSortOrder();
            if (i > first + 1 && itemSort > previous) {
                break;
            }
            long nextSort = Math.max(previous + 1, i == first ? low : high);
            if (nextSort > Integer.MAX_VALUE) {
                throw businessError(UserErrorCode.PARAM_ERROR, "排序号已达上限，请先调小排序号",
                        "分类调序", String.valueOf(item.getId()));
            }
            if (itemSort != (int) nextSort) {
                int affected = super.baseMapper.updateSortOrder(item.getId(), (int) nextSort, item.getVersion(), operatorId, now);
                if (affected != 1) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序分类数据已变更，请刷新后重试",
                            "分类调序", String.valueOf(item.getId()));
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
        log.info("{} - 同级调整分类排序成功, categoryId: {}", BIZ_NAME, input.getId());
    }

    /**
     * 跨级子树移动工序分类至目标上级（禁止移入原上级、自身或子孙节点，移入后排目标上级末尾）。
     *
     * <p>执行流程：步骤一 -> 校验 parentId 字段修改权 ->
     * 步骤二 -> 锁全树核验节点存在、版本号一致、非原上级、目标上级存在且不成环 ->
     * 步骤三 -> 校验目标上级下无重名分类，计算目标上级末尾排序号 ->
     * 步骤四 -> 带版本更新 parentId 与 sortOrder 并发布提交后审计事件。</p>
     *
     * @param input 子树移动请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void move(ProcessCategoryMoveDTO input) {
        fieldAccess.requireEdit(ProcessEnums.RESOURCE_PROCESS_CATEGORY, FIELD_PARENT_ID);
        Long targetParentId = input.getTargetParentId() == null ? ProcessEnums.ROOT_PARENT_ID : input.getTargetParentId();
        log.info("{} - 移动工序分类开始, categoryId: {}", BIZ_NAME, input.getId());

        // 锁全树以防止并发成环移动与目标上级被并发删除
        List<ProcessCategoryEntity> allNodes = super.baseMapper.selectAllForUpdate();
        Map<Long, ProcessCategoryEntity> byId = allNodes.stream()
                .collect(Collectors.toMap(ProcessCategoryEntity::getId, Function.identity()));
        ProcessCategoryEntity current = byId.get(input.getId());
        if (current == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工序分类不存在", "移动分类", String.valueOf(input.getId()));
        }
        if (!Objects.equals(current.getVersion(), input.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序分类数据已变更，请刷新后重试",
                    "移动分类", String.valueOf(input.getId()));
        }
        if (Objects.equals(current.getParentId(), targetParentId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "目标上级分类与当前上级相同，无需移动",
                    "移动分类", String.valueOf(input.getId()));
        }
        assertNoCycleInLockedTree(current.getId(), targetParentId, byId, "移动分类");

        // 校验目标上级下不存在同名未删除分类
        boolean duplicateName = allNodes.stream().anyMatch(node ->
                !Objects.equals(node.getId(), current.getId())
                        && Objects.equals(node.getParentId(), targetParentId)
                        && Objects.equals(node.getName(), current.getName()));
        if (duplicateName) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "目标上级分类下已存在同名分类",
                    "移动分类", current.getName());
        }

        int nextSort = allNodes.stream()
                .filter(node -> Objects.equals(node.getParentId(), targetParentId))
                .mapToInt(node -> node.getSortOrder() == null ? 0 : node.getSortOrder())
                .max()
                .orElse(0) + 1;

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        int affected = super.baseMapper.updateParentAndSortOrder(
                current.getId(), targetParentId, nextSort, current.getVersion(), operatorId, now);
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序分类数据已变更，请刷新后重试",
                    "移动分类", String.valueOf(current.getId()));
        }
        List<AuditFieldChange> changes = List.of(
                AuditFieldChange.builder().field(FIELD_PARENT_ID).label("上级分类")
                        .before(String.valueOf(current.getParentId())).after(String.valueOf(targetParentId)).build(),
                AuditFieldChange.builder().field(FIELD_SORT_ORDER).label("排序号")
                        .before(String.valueOf(current.getSortOrder())).after(String.valueOf(nextSort)).build()
        );
        publishAuditEventAfterCommit(current.getId(), DataChangeLogActionEnum.UPDATE, "移动工序分类", changes);
        log.info("{} - 移动工序分类成功, categoryId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 单条逻辑删除工序分类（锁内核验无未删除子分类且无归属未删除工序）。
     *
     * <p>执行流程：步骤一 -> 悲观锁定目标分类并校验存在性与版本号 ->
     * 步骤二 -> 核验不存在未删除子分类且不存在归属未删除工序 ->
     * 步骤三 -> 复核会话，带版本号执行逻辑删除并发布提交后删除审计事件。</p>
     *
     * @param input 单条删除定位参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ProcessCategoryActionDTO input) {
        log.info("{} - 删除工序分类开始, categoryId: {}", BIZ_NAME, input.getId());
        ProcessCategoryEntity current = lockAndCheckVersion(input.getId(), input.getVersion(), "删除工序分类");
        if (super.baseMapper.existsChild(current.getId())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "请先删除下级子分类", "删除工序分类", String.valueOf(current.getId()));
        }
        if (super.baseMapper.existsOperationByCategoryId(current.getId())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "该工序分类下存在未删除工序，无法删除",
                    "删除工序分类", String.valueOf(current.getId()));
        }

        RequestUtil.verifyCurrentSession();
        int affected = super.baseMapper.softDeleteByIdAndVersion(
                current.getId(), current.getVersion(), RequestUtil.getRequestUserId(), DateUtil.now());
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序分类数据已变更，请刷新后重试",
                    "删除工序分类", String.valueOf(current.getId()));
        }
        publishAuditEventAfterCommit(current.getId(), DataChangeLogActionEnum.DELETE, "删除工序分类", List.of());
        log.info("{} - 删除工序分类成功, categoryId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 分页查询指定工序分类的受控变更摘要日志（强制绑定业务类型 402）。
     *
     * <p>执行流程：步骤一 -> 校验主键与目标分类存在 ->
     * 步骤二 -> 强制绑定业务类型 402 查询日志 -> 步骤三 -> 裁剪操作人姓名/主键返回。</p>
     *
     * @param id    工序分类主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @Override
    public PageResult<ProcessCategoryLogVO> queryLogs(Long id, DataChangeLogQueryDTO query) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工序分类 ID 不合法", "查询变更日志", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        boolean exists = super.lambdaQuery()
                .select(ProcessCategoryEntity::getId)
                .eq(ProcessCategoryEntity::getId, id)
                .exists();
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工序分类不存在", "查询变更日志", String.valueOf(id));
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
        safeQuery.setBusinessType(DataChangeLogBusinessTypeEnum.PROCESS_CATEGORY_VALUE);
        safeQuery.setTargetDataId(id);

        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);
        boolean canViewOperatorName = fieldAccess.canView(RESOURCE_SYSTEM_USER, FIELD_REAL_NAME);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean includeOperatorId = canViewOperatorName
                && currentUser != null
                && Boolean.TRUE.equals(currentUser.getAdministratorFlag());

        List<ProcessCategoryLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            ProcessCategoryLogVO vo = new ProcessCategoryLogVO();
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
     * 收集指定工序分类及其全部未删除子孙分类的主键集合（含自身）。
     *
     * <p>执行流程：步骤一 -> 查询全部未删除分类的 id 与 parentId ->
     * 步骤二 -> 若目标分类不存在返回仅含自身的单元素列表 -> 步骤三 -> BFS 收集全部后代节点主键返回。</p>
     *
     * @param categoryId 目标工序分类主键 ID
     * @return 自身与全部未删除子孙主键列表
     */
    @Override
    public List<Long> listSelfAndDescendantIds(Long categoryId) {
        if (categoryId == null || categoryId <= 0) {
            return List.of();
        }
        List<ProcessCategoryEntity> all = super.lambdaQuery()
                .select(ProcessCategoryEntity::getId, ProcessCategoryEntity::getParentId)
                .list();
        Map<Long, List<Long>> childrenMap = new HashMap<>();
        boolean found = false;
        for (ProcessCategoryEntity node : all) {
            if (Objects.equals(node.getId(), categoryId)) {
                found = true;
            }
            childrenMap.computeIfAbsent(node.getParentId(), k -> new ArrayList<>()).add(node.getId());
        }
        if (!found) {
            return List.of(categoryId);
        }
        Set<Long> visited = new LinkedHashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        visited.add(categoryId);
        queue.add(categoryId);
        while (!queue.isEmpty()) {
            Long current = queue.poll();
            for (Long childId : childrenMap.getOrDefault(current, List.of())) {
                if (visited.add(childId)) {
                    queue.add(childId);
                }
            }
        }
        return List.copyOf(visited);
    }

    /** 批量按来源查询权、数据范围与字段查看权裁剪关联 ID 并填充部门/款号/款号分类展示名称。 */
    private void fillReferenceNames(List<ProcessCategoryVO> views) {
        if (views.isEmpty()) {
            return;
        }
        boolean canViewDeptField = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_CATEGORY, FIELD_DEPARTMENT_IDS);
        boolean hasDeptQuery = hasOperationPermission(PERM_DEPT_QUERY);
        boolean canAccessDept = canViewDeptField && hasDeptQuery;

        boolean canViewItemField = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_CATEGORY, FIELD_ITEM_IDS);
        boolean hasItemQuery = hasOperationPermission(PERM_ITEM_QUERY);
        boolean canAccessItem = canViewItemField && hasItemQuery;
        boolean canViewItemName = canAccessItem && fieldAccess.canView(RESOURCE_PRODUCT_ITEM, FIELD_NAME);

        boolean canViewItemCatField = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_CATEGORY, FIELD_ITEM_CATEGORY_IDS);
        boolean hasItemCatQuery = hasOperationPermission(PERM_ITEM_CATEGORY_QUERY);
        boolean canAccessItemCat = canViewItemCatField && hasItemCatQuery;
        boolean canViewItemCatName = canAccessItemCat && fieldAccess.canView(RESOURCE_PRODUCT_CATEGORY, FIELD_NAME);

        Set<Long> allDeptIds = new LinkedHashSet<>();
        Set<Long> allItemIds = new LinkedHashSet<>();
        Set<Long> allItemCatIds = new LinkedHashSet<>();
        for (ProcessCategoryVO vo : views) {
            if (canAccessDept && vo.getDepartmentIds() != null) {
                allDeptIds.addAll(vo.getDepartmentIds());
            }
            if (canAccessItem && vo.getItemIds() != null) {
                allItemIds.addAll(vo.getItemIds());
            }
            if (canAccessItemCat && vo.getItemCategoryIds() != null) {
                allItemCatIds.addAll(vo.getItemCategoryIds());
            }
        }

        Map<Long, String> deptNameMap = loadVisibleDepartmentNames(allDeptIds);
        Map<Long, String> itemNameMap = loadVisibleItemNames(allItemIds);
        Map<Long, String> itemCatNameMap = loadVisibleItemCategoryNames(allItemCatIds);

        for (ProcessCategoryVO vo : views) {
            if (!canAccessDept) {
                vo.setDepartmentIds(null);
                vo.setDepartmentNames(null);
            } else {
                List<Long> visibleDeptIds = filterVisibleIds(vo.getDepartmentIds(), deptNameMap.keySet());
                vo.setDepartmentIds(visibleDeptIds);
                vo.setDepartmentNames(mapOrderedNames(visibleDeptIds, deptNameMap));
            }
            if (!canAccessItem) {
                vo.setItemIds(null);
                vo.setItemNames(null);
            } else {
                List<Long> visibleItemIds = filterVisibleIds(vo.getItemIds(), itemNameMap.keySet());
                vo.setItemIds(visibleItemIds);
                vo.setItemNames(canViewItemName ? mapOrderedNames(visibleItemIds, itemNameMap) : null);
            }
            if (!canAccessItemCat) {
                vo.setItemCategoryIds(null);
                vo.setItemCategoryNames(null);
            } else {
                List<Long> visibleItemCatIds = filterVisibleIds(vo.getItemCategoryIds(), itemCatNameMap.keySet());
                vo.setItemCategoryIds(visibleItemCatIds);
                vo.setItemCategoryNames(canViewItemCatName ? mapOrderedNames(visibleItemCatIds, itemCatNameMap) : null);
            }
        }
    }

    /** 按原始顺序裁剪为当前权限与数据范围内可见的主键子集。 */
    private List<Long> filterVisibleIds(List<Long> ids, Set<Long> visibleIdSet) {
        if (ids == null) {
            return null;
        }
        if (ids.isEmpty() || visibleIdSet.isEmpty()) {
            return List.of();
        }
        List<Long> result = new ArrayList<>(ids.size());
        for (Long id : ids) {
            if (visibleIdSet.contains(id)) {
                result.add(id);
            }
        }
        return result;
    }

    /** 批量加载有效部门名称映射。 */
    private Map<Long, String> loadVisibleDepartmentNames(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<DepartmentEntity> rows = departmentDao.selectList(Wrappers.lambdaQuery(DepartmentEntity.class)
                .select(DepartmentEntity::getId, DepartmentEntity::getDepartmentName)
                .in(DepartmentEntity::getId, ids));
        Map<Long, String> map = new HashMap<>(rows.size());
        for (DepartmentEntity row : rows) {
            map.put(row.getId(), row.getDepartmentName());
        }
        return map;
    }

    /** 在 PRODUCT_ITEM 数据范围内批量加载可见款号名称（停用款号追加已停用标识）。 */
    private Map<Long, String> loadVisibleItemNames(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        LambdaQueryWrapper<ProductItemEntity> wrapper = Wrappers.lambdaQuery(ProductItemEntity.class)
                .select(ProductItemEntity::getId, ProductItemEntity::getName, ProductItemEntity::getDisabledFlag)
                .in(ProductItemEntity::getId, ids);
        List<ProductItemEntity> rows = productItemDao.selectList(
                dataScopeOperations.query(wrapper, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId));
        Map<Long, String> map = new HashMap<>(rows.size());
        for (ProductItemEntity row : rows) {
            String label = Boolean.TRUE.equals(row.getDisabledFlag()) ? row.getName() + DISABLED_SUFFIX : row.getName();
            map.put(row.getId(), label);
        }
        return map;
    }

    /** 在 PRODUCT_CATEGORY 数据范围内批量加载可见款号分类名称。 */
    private Map<Long, String> loadVisibleItemCategoryNames(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        LambdaQueryWrapper<ProductCategoryEntity> wrapper = Wrappers.lambdaQuery(ProductCategoryEntity.class)
                .select(ProductCategoryEntity::getId, ProductCategoryEntity::getName)
                .in(ProductCategoryEntity::getId, ids);
        List<ProductCategoryEntity> rows = productCategoryDao.selectList(
                dataScopeOperations.query(wrapper, DataScopeTypeEnum.PRODUCT_CATEGORY, ProductCategoryEntity::getDepartmentId));
        Map<Long, String> map = new HashMap<>(rows.size());
        for (ProductCategoryEntity row : rows) {
            map.put(row.getId(), row.getName());
        }
        return map;
    }

    /** 按原始有序 ID 集合映射可见展示名称（跳过不可见或已删除来源项）。 */
    private List<String> mapOrderedNames(List<Long> ids, Map<Long, String> nameMap) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<String> result = new ArrayList<>(ids.size());
        for (Long id : ids) {
            String name = nameMap.get(id);
            if (name != null) {
                result.add(name);
            }
        }
        return result;
    }

    /** 新建时校验关联部门权限与存在性。 */
    private List<Long> validateNewDepartmentIds(List<Long> ids, String action) {
        if (ids.isEmpty()) {
            return List.of();
        }
        requireOperationPermission(PERM_DEPT_QUERY, "缺少部门查询权限，无法关联部门");
        Set<Long> existing = departmentDao.selectList(Wrappers.lambdaQuery(DepartmentEntity.class)
                        .select(DepartmentEntity::getId).in(DepartmentEntity::getId, ids))
                .stream().map(DepartmentEntity::getId).collect(Collectors.toSet());
        if (existing.size() != ids.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "所选关联部门不存在或已删除", action, String.valueOf(ids.size()));
        }
        return ids;
    }

    /** 编辑显式提交部门集合时校验权限与新增部门存在性。 */
    private List<Long> mergeUpdatedDepartmentIds(List<Long> original, List<Long> submitted) {
        requireOperationPermission(PERM_DEPT_QUERY, "缺少部门查询权限，无法修改关联部门");
        Set<Long> originalSet = new HashSet<>(original);
        List<Long> added = submitted.stream().filter(id -> !originalSet.contains(id)).toList();
        if (!added.isEmpty()) {
            Set<Long> existing = departmentDao.selectList(Wrappers.lambdaQuery(DepartmentEntity.class)
                            .select(DepartmentEntity::getId).in(DepartmentEntity::getId, added))
                    .stream().map(DepartmentEntity::getId).collect(Collectors.toSet());
            if (existing.size() != added.size()) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "新关联的部门不存在或已删除", "编辑工序分类", String.valueOf(added.size()));
            }
        }
        return submitted;
    }

    /** 执行流程：校验款号来源权限 -> 在操作范围和阶段内依次加共享锁 -> 核实启用态及全局独占。 */
    private List<Long> validateNewItemIds(List<Long> ids, Long excludeCategoryId, String action) {
        if (ids.isEmpty()) {
            return List.of();
        }
        requireOperationPermission(PERM_ITEM_QUERY, "缺少款号查询权限，无法关联款号");
        LambdaQueryWrapper<ProductItemEntity> wrapper = Wrappers.lambdaQuery(ProductItemEntity.class)
                .select(ProductItemEntity::getId, ProductItemEntity::getDisabledFlag)
                .in(ProductItemEntity::getId, ids);
        // 锁内核对本次新增关系的真实阶段，保证来源转款与绑定不能穿插。
        List<ProductItemEntity> visible = productItemDao.selectList(
                dataScopeOperations.query(wrapper, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId)
                        .orderByAsc(ProductItemEntity::getId).last("FOR SHARE"));
        if (visible.size() != ids.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选款号不存在、已删除或超出当前数据权限范围", action, String.valueOf(ids.size()));
        }
        for (ProductItemEntity item : visible) {
            if (Boolean.TRUE.equals(item.getDisabledFlag())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "禁止新关联已停用的款号", action, String.valueOf(item.getId()));
            }
        }
        assertItemExclusivity(ids, excludeCategoryId, action);
        return ids;
    }

    /** 执行流程：锁定原可见款号 -> 校验新增项 -> 将不可见历史关系按原顺序合并，避免前端漏传时误清。 */
    private List<Long> mergeUpdatedItemIds(Long categoryId, List<Long> original, List<Long> submitted) {
        requireOperationPermission(PERM_ITEM_QUERY, "缺少款号查询权限，无法修改关联款号");
        // 先定位原值中当前操作者不可见的款号，合并时自动原样保留避免误清
        Set<Long> visibleOriginalIds = original.isEmpty() ? Set.of()
                : productItemDao.selectList(dataScopeOperations.query(
                        Wrappers.lambdaQuery(ProductItemEntity.class).select(ProductItemEntity::getId).in(ProductItemEntity::getId, original),
                        DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId)
                        .orderByAsc(ProductItemEntity::getId).last("FOR SHARE"))
                .stream().map(ProductItemEntity::getId).collect(Collectors.toSet());

        Set<Long> originalSet = new HashSet<>(original);
        List<Long> added = submitted.stream().filter(id -> !originalSet.contains(id)).toList();
        if (!added.isEmpty()) {
            validateNewItemIds(added, categoryId, "编辑工序分类");
        }
        // 按提交顺序保留可见项，再追加原值中对当前用户不可见的历史项
        LinkedHashSet<Long> merged = new LinkedHashSet<>(submitted);
        for (Long oldId : original) {
            if (!visibleOriginalIds.contains(oldId)) {
                merged.add(oldId);
            }
        }
        List<Long> finalList = new ArrayList<>(merged);
        if (!finalList.isEmpty()) {
            assertItemExclusivity(finalList, categoryId, "编辑工序分类");
        }
        return finalList;
    }

    /** 新建时校验关联款号分类权限与数据范围。 */
    private List<Long> validateNewItemCategoryIds(List<Long> ids, String action) {
        if (ids.isEmpty()) {
            return List.of();
        }
        requireOperationPermission(PERM_ITEM_CATEGORY_QUERY, "缺少款号分类查询权限，无法关联款号分类");
        LambdaQueryWrapper<ProductCategoryEntity> wrapper = Wrappers.lambdaQuery(ProductCategoryEntity.class)
                .select(ProductCategoryEntity::getId)
                .in(ProductCategoryEntity::getId, ids);
        List<ProductCategoryEntity> visible = productCategoryDao.selectList(
                dataScopeOperations.query(wrapper, DataScopeTypeEnum.PRODUCT_CATEGORY, ProductCategoryEntity::getDepartmentId));
        if (visible.size() != ids.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选款号分类不存在、已删除或超出当前数据权限范围",
                    action, String.valueOf(ids.size()));
        }
        return ids;
    }

    /** 编辑显式提交款号分类集合时校验新增分类范围并保留当前操作者不可见的历史旧关联。 */
    private List<Long> mergeUpdatedItemCategoryIds(List<Long> original, List<Long> submitted) {
        requireOperationPermission(PERM_ITEM_CATEGORY_QUERY, "缺少款号分类查询权限，无法修改关联款号分类");
        Set<Long> visibleOriginalIds = original.isEmpty() ? Set.of()
                : productCategoryDao.selectList(dataScopeOperations.query(
                        Wrappers.lambdaQuery(ProductCategoryEntity.class).select(ProductCategoryEntity::getId).in(ProductCategoryEntity::getId, original),
                        DataScopeTypeEnum.PRODUCT_CATEGORY, ProductCategoryEntity::getDepartmentId))
                .stream().map(ProductCategoryEntity::getId).collect(Collectors.toSet());

        Set<Long> originalSet = new HashSet<>(original);
        List<Long> added = submitted.stream().filter(id -> !originalSet.contains(id)).toList();
        if (!added.isEmpty()) {
            validateNewItemCategoryIds(added, "编辑工序分类");
        }
        LinkedHashSet<Long> merged = new LinkedHashSet<>(submitted);
        for (Long oldId : original) {
            if (!visibleOriginalIds.contains(oldId)) {
                merged.add(oldId);
            }
        }
        return new ArrayList<>(merged);
    }

    /** 校验给定款号集合未被任何其他未删除工序分类占用（款号全局独占约束）。 */
    private void assertItemExclusivity(List<Long> itemIds, Long excludeCategoryId, String action) {
        List<ProcessCategoryEntity> occupying = super.baseMapper.selectCategoriesOccupyingItems(itemIds, excludeCategoryId);
        if (!occupying.isEmpty()) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "所选款号已归属于其他工序分类，同一款号仅允许归属一个工序分类",
                    action, String.valueOf(occupying.get(0).getId()));
        }
    }

    /** 校验编码全局唯一与同上级名称唯一。 */
    private void assertUniqueCodeAndSiblingName(String code, Long parentId, String name, Long excludeId, String action) {
        boolean codeExists = super.lambdaQuery()
                .select(ProcessCategoryEntity::getId)
                .eq(ProcessCategoryEntity::getCode, code)
                .ne(excludeId != null, ProcessCategoryEntity::getId, excludeId)
                .exists();
        if (codeExists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工序分类编码已存在", action, code);
        }
        boolean nameExists = super.lambdaQuery()
                .select(ProcessCategoryEntity::getId)
                .eq(ProcessCategoryEntity::getParentId, parentId)
                .eq(ProcessCategoryEntity::getName, name)
                .ne(excludeId != null, ProcessCategoryEntity::getId, excludeId)
                .exists();
        if (nameExists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "同上级下已存在相同名称的工序分类", action, name);
        }
    }

    /** 锁树验证编辑更换上级不构成环且目标上级存在。 */
    private void validateNoCycleOnMove(Long nodeId, Long targetParentId, String action) {
        List<ProcessCategoryEntity> allNodes = super.baseMapper.selectAllForUpdate();
        Map<Long, ProcessCategoryEntity> byId = allNodes.stream()
                .collect(Collectors.toMap(ProcessCategoryEntity::getId, Function.identity()));
        assertNoCycleInLockedTree(nodeId, targetParentId, byId, action);
    }

    /** 在已锁定的全树节点映射中校验目标上级存在且非自身或自身子孙。 */
    private void assertNoCycleInLockedTree(Long nodeId, Long targetParentId,
                                           Map<Long, ProcessCategoryEntity> byId, String action) {
        if (targetParentId == ProcessEnums.ROOT_PARENT_ID) {
            return;
        }
        if (Objects.equals(nodeId, targetParentId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "上级分类不能选择自身", action, String.valueOf(nodeId));
        }
        if (!byId.containsKey(targetParentId)) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "目标上级分类不存在", action, String.valueOf(targetParentId));
        }
        // 沿目标上级向上追溯至根节点，若经过 nodeId 则说明目标位于当前子树下
        Long cursor = targetParentId;
        Set<Long> seen = new HashSet<>();
        while (cursor != null && cursor != ProcessEnums.ROOT_PARENT_ID && seen.add(cursor)) {
            if (Objects.equals(cursor, nodeId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "不能将分类移动到自身下级分类中", action, String.valueOf(nodeId));
            }
            ProcessCategoryEntity parent = byId.get(cursor);
            cursor = parent == null ? null : parent.getParentId();
        }
    }

    /** 按关键字过滤分类列表并保留命中分支的全部祖先节点。 */
    private List<ProcessCategoryVO> filterTreeViewsByKeyword(List<ProcessCategoryVO> views,
                                                             String keyword,
                                                             boolean canViewCode,
                                                             boolean canViewName) {
        if (!canViewCode && !canViewName) {
            return List.of();
        }
        Map<Long, ProcessCategoryVO> byId = views.stream()
                .collect(Collectors.toMap(ProcessCategoryVO::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        Set<Long> keptIds = new HashSet<>();
        for (ProcessCategoryVO vo : views) {
            boolean matched = (canViewCode && StringUtils.containsIgnoreCase(vo.getCode(), keyword))
                    || (canViewName && StringUtils.containsIgnoreCase(vo.getName(), keyword));
            if (matched) {
                Long cursor = vo.getId();
                Set<Long> guard = new HashSet<>();
                while (cursor != null && cursor != ProcessEnums.ROOT_PARENT_ID && guard.add(cursor)) {
                    keptIds.add(cursor);
                    ProcessCategoryVO node = byId.get(cursor);
                    cursor = node == null ? null : node.getParentId();
                }
            }
        }
        return views.stream().filter(vo -> keptIds.contains(vo.getId())).toList();
    }

    /** 将平铺有序视图组装为无虚拟根多级树结构。 */
    private List<ProcessCategoryVO> buildTree(List<ProcessCategoryVO> views) {
        Map<Long, ProcessCategoryVO> nodeMap = new LinkedHashMap<>(views.size());
        for (ProcessCategoryVO vo : views) {
            vo.setChildren(new ArrayList<>());
            nodeMap.put(vo.getId(), vo);
        }
        List<ProcessCategoryVO> roots = new ArrayList<>();
        for (ProcessCategoryVO vo : nodeMap.values()) {
            Long parentId = vo.getParentId();
            ProcessCategoryVO parent = (parentId == null || parentId == ProcessEnums.ROOT_PARENT_ID)
                    ? null : nodeMap.get(parentId);
            if (parent == null) {
                roots.add(vo);
            } else {
                parent.getChildren().add(vo);
            }
        }
        return roots;
    }

    /** 悲观锁定单条未删除分类并核对版本号。 */
    private ProcessCategoryEntity lockAndCheckVersion(Long id, Integer expectedVersion, String action) {
        ProcessCategoryEntity current = super.baseMapper.selectForUpdate(id);
        if (current == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工序分类不存在", action, String.valueOf(id));
        }
        if (!Objects.equals(current.getVersion(), expectedVersion)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工序分类数据已变更，请刷新后重试",
                    action, String.valueOf(id));
        }
        return current;
    }

    /** 校验当前登录用户具备指定操作权。 */
    private void requireOperationPermission(String permissionCode, String message) {
        if (!hasOperationPermission(permissionCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION, message, "权限校验", permissionCode);
        }
    }

    /** 判断当前用户是否具备指定操作权限码（超级管理员放行）。 */
    private boolean hasOperationPermission(String permissionCode) {
        RequestUser user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) {
            return true;
        }
        UserPermission permission = RequestUtil.getUserPermission();
        return permission != null
                && permission.getPermissionList() != null
                && permission.getPermissionList().contains(permissionCode);
    }

    /** 有序去重 ID 列表。 */
    private List<Long> deduplicateIds(List<Long> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(new LinkedHashSet<>(raw));
    }

    /** 安全归一化可空列表为空不可变列表。 */
    private List<Long> safeList(List<Long> raw) {
        return raw == null ? List.of() : raw;
    }

    /** 事务提交后发布工序分类（402）数据变更审计事件。 */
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
                DataChangeLogBusinessTypeEnum.PROCESS_CATEGORY_VALUE,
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

    /** 统一记录错误日志并构造业务异常。 */
    private BusinessException businessError(UserErrorCode code, String message, String operation, String keyValue) {
        BusinessException exception = new BusinessException(code, message);
        log.error("{} - {}, target: {}", BIZ_NAME, operation, keyValue, exception);
        return exception;
    }
}
