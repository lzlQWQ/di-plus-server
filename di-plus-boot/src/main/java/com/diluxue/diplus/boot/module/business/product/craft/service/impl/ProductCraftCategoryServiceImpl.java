package com.diluxue.diplus.boot.module.business.product.craft.service.impl;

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
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.craft.dao.ProductCraftCategoryDao;
import com.diluxue.diplus.boot.module.business.product.craft.dao.ProductCraftDao;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryActionDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftCategoryLogVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftCategoryVO;
import com.diluxue.diplus.boot.module.business.product.craft.service.ProductCraftCategoryService;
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
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 工艺说明分类树核心业务服务实现。
 *
 * <p>负责无虚拟根多级分类树查询定位、留空发 {@code CF} 码与锁码、编码全局唯一与同级名称唯一、
 * 同级相邻调序（含撞号最小连续行段重排）、跨级防环子树移动、删前锁检子分类与归属工艺说明。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductCraftCategoryServiceImpl extends ServiceImpl<ProductCraftCategoryDao, ProductCraftCategoryEntity>
        implements ProductCraftCategoryService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 日志归属业务名称常量。 */
    private static final String BIZ_NAME = "工艺说明分类";

    /** 跨资源标识：系统用户。 */
    private static final String RESOURCE_SYSTEM_USER = "systemUser";

    /** 系统用户姓名字段标识。 */
    private static final String FIELD_REAL_NAME = "realName";

    /** 分类上级字段标识。 */
    private static final String FIELD_PARENT_ID = "parentId";

    /** 分类编码字段标识。 */
    private static final String FIELD_CODE = "code";

    /** 分类名称字段标识。 */
    private static final String FIELD_NAME = "name";

    /** 分类排序号字段标识。 */
    private static final String FIELD_SORT_ORDER = "sortOrder";

    private final FieldAccess fieldAccess;
    private final BizNoUtil bizNoUtil;
    private final UserService userService;
    private final ProductCraftDao productCraftDao;
    private final DataChangeLogDao dataChangeLogDao;
    private final AuditEventPublisher auditEventPublisher;

    /**
     * 查询无虚拟根完整工艺说明分类树（支持按有权查看的编码或名称定位并保留完整祖先链）。
     *
     * <p>执行流程：步骤一 -> 按默认稳定序读取全部未删除工艺说明分类 ->
     * 步骤二 -> 批量填充审计人姓名与上级分类名称 ->
     * 步骤三 -> 若提供关键字则按有权查看的 code/name 过滤并保留命中分支祖先链 ->
     * 步骤四 -> 构建无虚拟根多级树返回。</p>
     *
     * @param keyword 可选定位关键字
     * @return 顶级工艺说明分类树节点列表
     */
    @Override
    public List<ProductCraftCategoryVO> queryTree(String keyword) {
        String normalizedKeyword = StringUtils.stripToNull(keyword);
        log.info("{} - 查询工艺说明分类树, keyword: {}", BIZ_NAME, StringUtils.defaultString(normalizedKeyword));
        // 按同级排序号升序、创建时间与主键降序读取全部未删除分类
        List<ProductCraftCategoryEntity> allEntities = super.baseMapper.selectList(Wrappers.lambdaQuery(ProductCraftCategoryEntity.class)
                .orderByAsc(ProductCraftCategoryEntity::getSortOrder)
                .orderByDesc(ProductCraftCategoryEntity::getCreateTime, ProductCraftCategoryEntity::getId));
        if (allEntities.isEmpty()) {
            return List.of();
        }
        List<ProductCraftCategoryVO> views = BeanUtil.copyList(allEntities, ProductCraftCategoryVO.class);
        userService.fillAuditNames(views, ProductArchiveEnums.RESOURCE_CRAFT_CATEGORY, false);
        fillParentNames(views);

        // 关键字过滤仅基于当前用户有权查看的编码与名称，防止旁路探测无权文本
        if (normalizedKeyword != null) {
            boolean canViewCode = fieldAccess.canView(ProductArchiveEnums.RESOURCE_CRAFT_CATEGORY, FIELD_CODE);
            boolean canViewName = fieldAccess.canView(ProductArchiveEnums.RESOURCE_CRAFT_CATEGORY, FIELD_NAME);
            views = filterTreeViewsByKeyword(views, normalizedKeyword, canViewCode, canViewName);
        }
        return buildTree(views);
    }

    /**
     * 查询单条工艺说明分类详情。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性并读取未删除实体 ->
     * 步骤二 -> 组装详情视图、填充审计人姓名及上级分类名称返回。</p>
     *
     * @param id 分类主键 ID
     * @return 工艺说明分类详情视图
     */
    @Override
    public ProductCraftCategoryVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工艺说明分类 ID 不合法", "查询详情", String.valueOf(id));
        }
        log.info("{} - 查询工艺说明分类详情, categoryId: {}", BIZ_NAME, id);
        ProductCraftCategoryEntity entity = super.baseMapper.selectOne(Wrappers.lambdaQuery(ProductCraftCategoryEntity.class)
                .eq(ProductCraftCategoryEntity::getId, id));
        if (entity == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工艺说明分类不存在", "查询详情", String.valueOf(id));
        }
        ProductCraftCategoryVO vo = BeanUtil.copy(entity, ProductCraftCategoryVO.class);
        userService.fillAuditNames(List.of(vo), ProductArchiveEnums.RESOURCE_CRAFT_CATEGORY, true);
        if (vo.getParentId() != null && vo.getParentId() > ProductArchiveEnums.ROOT_PARENT_ID) {
            ProductCraftCategoryEntity parent = super.baseMapper.selectOne(Wrappers.lambdaQuery(ProductCraftCategoryEntity.class)
                    .select(ProductCraftCategoryEntity::getName)
                    .eq(ProductCraftCategoryEntity::getId, vo.getParentId()));
            vo.setParentName(parent == null ? null : parent.getName());
        }
        return vo;
    }

    /**
     * 新建工艺说明分类（留空发 CF 码并锁码，校验编码全局唯一与同级名称唯一）。
     *
     * <p>执行流程：步骤一 -> 规范化上级、名称与编码，留空调用 BizNoUtil 发放 CF 编码 ->
     * 步骤二 -> 指定非顶级上级时加行锁核验存在，校验编码全局唯一与同级名称唯一 ->
     * 步骤三 -> 留空排序号取同级最大加 1，复核会话落库并返回雪花主键 ID。</p>
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建分类雪花主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_CATEGORY_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新建工艺说明分类"
    )
    public Long create(ProductCraftCategoryAddDTO input) {
        String name = StringUtils.stripToNull(input.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类名称不能为空", "新建工艺说明分类", "blank");
        }
        Long parentId = input.getParentId() == null ? ProductArchiveEnums.ROOT_PARENT_ID : input.getParentId();
        String rawCode = StringUtils.stripToNull(input.getCode());
        boolean autoGenerated = rawCode == null;
        String finalCode = autoGenerated ? bizNoUtil.generateOrderNo(BizOrderTypeEnum.PRODUCT_CRAFT_CATEGORY) : rawCode;

        log.info("{} - 新建工艺说明分类开始, code: {}", BIZ_NAME, finalCode);
        // 非顶级分类先锁上级节点，防止并发删除上级
        if (parentId != ProductArchiveEnums.ROOT_PARENT_ID) {
            ProductCraftCategoryEntity parent = super.baseMapper.selectForUpdate(parentId);
            if (parent == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "上级工艺说明分类不存在",
                        "新建工艺说明分类", String.valueOf(parentId));
            }
        }
        assertUniqueCodeAndSiblingName(finalCode, parentId, name, null, "新建工艺说明分类");

        Integer sortOrder = input.getSortOrder();
        if (sortOrder == null) {
            Integer maxSort = super.baseMapper.selectMaxSortOrder(parentId);
            sortOrder = (maxSort == null ? 0 : maxSort) + 1;
        }

        ProductCraftCategoryEntity entity = new ProductCraftCategoryEntity();
        entity.setParentId(parentId);
        entity.setCode(finalCode);
        entity.setAutoCode(autoGenerated ? ProductArchiveEnums.FLAG_YES : ProductArchiveEnums.FLAG_NO);
        entity.setName(name);
        entity.setSortOrder(sortOrder);
        entity.setRemark(normalizeOptionalText(input.getRemark()));
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        RequestUtil.verifyCurrentSession();
        try {
            super.save(entity);
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工艺说明分类编码或同级名称已存在", "新建工艺说明分类", finalCode);
        }
        log.info("{} - 新建工艺说明分类成功, categoryId: {}", BIZ_NAME, entity.getId());
        var createdId = entity.getId();
        pageFields.save("productCraftCategory",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /**
     * 编辑工艺说明分类（差异更新、自动编码锁定、防环校验与乐观锁）。
     *
     * <p>执行流程：步骤一 -> 锁定目标行并校验版本号 ->
     * 步骤二 -> 调用 fieldAccess.merge 合并授权输入，自动编码拒绝改码 ->
     * 步骤三 -> 变更上级时校验移动权限并锁全树防环；编码、名称或上级变化时复核唯一性 ->
     * 步骤四 -> 仅提交变化列并触发 @Version 乐观锁递增。</p>
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_CATEGORY_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "编辑工艺说明分类"
    )
    public void update(ProductCraftCategoryUpdateDTO input) {
        log.info("{} - 编辑工艺说明分类开始, categoryId: {}", BIZ_NAME, input.getId());
        ProductCraftCategoryEntity current = lockAndCheckVersion(input.getId(), input.getVersion(), "编辑工艺说明分类");

        ProductCraftCategoryUpdateDTO original = BeanUtil.copy(current, ProductCraftCategoryUpdateDTO.class);
        ProductCraftCategoryUpdateDTO merged = fieldAccess.merge(original, input);

        String nextCode = StringUtils.stripToNull(merged.getCode());
        String nextName = StringUtils.stripToNull(merged.getName());
        if (nextCode == null || nextName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类编码和名称不能为空",
                    "编辑工艺说明分类", String.valueOf(current.getId()));
        }
        if (Objects.equals(current.getAutoCode(), ProductArchiveEnums.FLAG_YES)
                && !Objects.equals(current.getCode(), nextCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "系统自动生成的编码不可修改",
                    "编辑工艺说明分类", String.valueOf(current.getId()));
        }

        Long nextParentId = merged.getParentId() == null ? ProductArchiveEnums.ROOT_PARENT_ID : merged.getParentId();
        boolean parentChanged = !Objects.equals(current.getParentId(), nextParentId);
        if (parentChanged) {
            requireOperationPermission(ProductArchiveEnums.PERM_CRAFT_CATEGORY_MOVE, "缺少工艺说明分类移动权限，无法变更上级分类");
            validateNoCycleOnMove(current.getId(), nextParentId, "编辑工艺说明分类");
        }

        if (!Objects.equals(current.getCode(), nextCode)
                || !Objects.equals(current.getName(), nextName)
                || parentChanged) {
            assertUniqueCodeAndSiblingName(nextCode, nextParentId, nextName, current.getId(), "编辑工艺说明分类");
        }

        Integer nextSortOrder = merged.getSortOrder() == null ? current.getSortOrder() : merged.getSortOrder();
        String nextRemark = normalizeOptionalText(merged.getRemark());

        LambdaUpdateWrapper<ProductCraftCategoryEntity> wrapper = Wrappers.lambdaUpdate(ProductCraftCategoryEntity.class)
                .eq(ProductCraftCategoryEntity::getId, current.getId());
        wrapper.set(parentChanged, ProductCraftCategoryEntity::getParentId, nextParentId);
        wrapper.set(!Objects.equals(current.getCode(), nextCode), ProductCraftCategoryEntity::getCode, nextCode);
        wrapper.set(!Objects.equals(current.getName(), nextName), ProductCraftCategoryEntity::getName, nextName);
        wrapper.set(!Objects.equals(current.getSortOrder(), nextSortOrder), ProductCraftCategoryEntity::getSortOrder, nextSortOrder);
        wrapper.set(!Objects.equals(current.getRemark(), nextRemark), ProductCraftCategoryEntity::getRemark, nextRemark);

        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("productCraftCategory", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(wrapper.getSqlSet())) {
            return;
        }

        ProductCraftCategoryEntity patch = new ProductCraftCategoryEntity();
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, wrapper)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工艺说明分类数据已变更，请刷新后重试",
                        "编辑工艺说明分类", String.valueOf(current.getId()));
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工艺说明分类编码或同级名称已存在",
                    "编辑工艺说明分类", String.valueOf(current.getId()));
        }
        log.info("{} - 编辑工艺说明分类成功, categoryId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 同级上移或下移调整工艺说明分类排序号。
     *
     * <p>执行流程：步骤一 -> 校验 sortOrder 修改权与方向合法性 ->
     * 步骤二 -> 锁定目标分类校验版本，并按默认序锁定全部同级节点核验边界 ->
     * 步骤三 -> 交换相邻节点并在撞号时仅重排最小连续行段，带版本更新并投递提交后审计事件。</p>
     *
     * @param input 调序请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sort(ProductCraftCategoryOrderMoveDTO input) {
        fieldAccess.requireEdit(ProductArchiveEnums.RESOURCE_CRAFT_CATEGORY, FIELD_SORT_ORDER);
        String direction = StringUtils.trimToEmpty(input.getDirection());
        boolean moveUp = ProductArchiveEnums.DIRECTION_UP.equals(direction);
        boolean moveDown = ProductArchiveEnums.DIRECTION_DOWN.equals(direction);
        if (!moveUp && !moveDown) {
            throw businessError(UserErrorCode.PARAM_ERROR, "移动方向仅支持 UP 或 DOWN", "分类调序", direction);
        }

        log.info("{} - 同级调整工艺说明分类排序开始, categoryId: {}", BIZ_NAME, input.getId());
        ProductCraftCategoryEntity target = lockAndCheckVersion(input.getId(), input.getVersion(), "分类调序");
        List<ProductCraftCategoryEntity> siblings = super.baseMapper.selectSiblingsForUpdate(target.getParentId());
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
        long previous = first == 0 ? -1L
                : (siblings.get(first - 1).getSortOrder() == null ? 0 : siblings.get(first - 1).getSortOrder());

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        String operation = moveUp ? "上移工艺说明分类排序" : "下移工艺说明分类排序";

        for (int i = first; i < siblings.size(); i++) {
            ProductCraftCategoryEntity item = siblings.get(i);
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
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工艺说明分类数据已变更，请刷新后重试",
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
        log.info("{} - 同级调整工艺说明分类排序成功, categoryId: {}", BIZ_NAME, input.getId());
    }

    /**
     * 跨级子树移动工艺说明分类至目标上级（禁止移入原上级、自身或子孙，移入后排目标末尾）。
     *
     * <p>执行流程：步骤一 -> 校验 parentId 修改权 ->
     * 步骤二 -> 锁全树核验节点存在、版本号一致、非原上级、目标存在且不成环 ->
     * 步骤三 -> 校验目标上级下无重名分类，计算目标上级末尾排序号 ->
     * 步骤四 -> 带版本更新 parentId 与 sortOrder 并投递提交后审计事件。</p>
     *
     * @param input 移动请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void move(ProductCraftCategoryActionDTO.Move input) {
        fieldAccess.requireEdit(ProductArchiveEnums.RESOURCE_CRAFT_CATEGORY, FIELD_PARENT_ID);
        Long targetParentId = input.getTargetParentId() == null ? ProductArchiveEnums.ROOT_PARENT_ID : input.getTargetParentId();
        log.info("{} - 移动工艺说明分类开始, categoryId: {}", BIZ_NAME, input.getId());

        // 锁全树防止并发成环移动与目标上级并发删除
        List<ProductCraftCategoryEntity> allNodes = super.baseMapper.selectAllForUpdate();
        Map<Long, ProductCraftCategoryEntity> byId = allNodes.stream()
                .collect(Collectors.toMap(ProductCraftCategoryEntity::getId, Function.identity()));
        ProductCraftCategoryEntity current = byId.get(input.getId());
        if (current == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工艺说明分类不存在", "移动分类", String.valueOf(input.getId()));
        }
        if (!Objects.equals(current.getVersion(), input.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工艺说明分类数据已变更，请刷新后重试",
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
            throw businessError(UserErrorCode.ALREADY_EXIST, "目标上级分类下已存在同名分类", "移动分类", current.getName());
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
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工艺说明分类数据已变更，请刷新后重试",
                    "移动分类", String.valueOf(current.getId()));
        }
        List<AuditFieldChange> changes = List.of(
                AuditFieldChange.builder().field(FIELD_PARENT_ID).label("上级分类")
                        .before(String.valueOf(current.getParentId())).after(String.valueOf(targetParentId)).build(),
                AuditFieldChange.builder().field(FIELD_SORT_ORDER).label("排序号")
                        .before(String.valueOf(current.getSortOrder())).after(String.valueOf(nextSort)).build()
        );
        publishAuditEventAfterCommit(current.getId(), DataChangeLogActionEnum.UPDATE, "移动工艺说明分类", changes);
        log.info("{} - 移动工艺说明分类成功, categoryId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 单条逻辑删除工艺说明分类（锁内核验无未删除子分类且无归属未删除工艺说明）。
     *
     * <p>执行流程：步骤一 -> 悲观锁定目标分类并核验存在性与版本号 ->
     * 步骤二 -> 锁检未删除子分类数量与归属未删除工艺说明数量，任一大于 0 提示具体数量拒绝 ->
     * 步骤三 -> 复核会话带版本执行逻辑删除并投递提交后删除审计事件。</p>
     *
     * @param input 单条删除定位参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ProductCraftCategoryActionDTO input) {
        log.info("{} - 删除工艺说明分类开始, categoryId: {}", BIZ_NAME, input.getId());
        ProductCraftCategoryEntity current = lockAndCheckVersion(input.getId(), input.getVersion(), "删除工艺说明分类");
        int childCount = super.baseMapper.countChildrenForUpdate(current.getId());
        if (childCount > 0) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "该分类下存在 " + childCount + " 个未删除子分类，请先删除子分类",
                    "删除工艺说明分类", String.valueOf(current.getId()));
        }
        int craftCount = productCraftDao.countByCategoryIdForUpdate(current.getId());
        if (craftCount > 0) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "该分类下存在 " + craftCount + " 条未删除工艺说明，无法删除",
                    "删除工艺说明分类", String.valueOf(current.getId()));
        }

        RequestUtil.verifyCurrentSession();
        int affected = super.baseMapper.softDeleteByIdAndVersion(
                current.getId(), current.getVersion(), RequestUtil.getRequestUserId(), DateUtil.now());
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工艺说明分类数据已变更，请刷新后重试",
                    "删除工艺说明分类", String.valueOf(current.getId()));
        }
        publishAuditEventAfterCommit(current.getId(), DataChangeLogActionEnum.DELETE, "删除工艺说明分类", List.of());
        log.info("{} - 删除工艺说明分类成功, categoryId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 分页查询指定工艺说明分类的受控变更摘要日志（强制绑定业务类型 103）。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性与目标分类存在 ->
     * 步骤二 -> 强制绑定业务类型 103 与目标主键查询日志 -> 步骤三 -> 裁剪操作人姓名/主键返回。</p>
     *
     * @param id    分类主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @Override
    public PageResult<ProductCraftCategoryLogVO> queryLogs(Long id, DataChangeLogQueryDTO query) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工艺说明分类 ID 不合法", "查询变更日志", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        boolean exists = super.baseMapper.exists(Wrappers.lambdaQuery(ProductCraftCategoryEntity.class)
                .eq(ProductCraftCategoryEntity::getId, id));
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工艺说明分类不存在", "查询变更日志", String.valueOf(id));
        }
        DataChangeLogQueryDTO safeQuery = copySafeLogQuery(query, DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_CATEGORY_VALUE, id);
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);
        boolean canViewOperatorName = fieldAccess.canView(RESOURCE_SYSTEM_USER, FIELD_REAL_NAME);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean includeOperatorId = canViewOperatorName
                && currentUser != null
                && Boolean.TRUE.equals(currentUser.getAdministratorFlag());

        List<ProductCraftCategoryLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            ProductCraftCategoryLogVO vo = new ProductCraftCategoryLogVO();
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
     * 收集指定工艺说明分类及其全部未删除子孙分类主键列表（含自身）。
     *
     * <p>执行流程：步骤一 -> 投影全部未删除分类的 id 与 parentId ->
     * 步骤二 -> 目标不存在时返回仅含自身的单元素列表 -> 步骤三 -> BFS 收集全部后代节点主键返回。</p>
     *
     * @param categoryId 目标工艺说明分类 ID
     * @return 自身与全部未删除子孙主键列表
     */
    @Override
    public List<Long> listSelfAndDescendantIds(Long categoryId) {
        if (categoryId == null || categoryId <= 0) {
            return List.of();
        }
        List<ProductCraftCategoryEntity> all = super.baseMapper.selectList(Wrappers.lambdaQuery(ProductCraftCategoryEntity.class)
                .select(ProductCraftCategoryEntity::getId, ProductCraftCategoryEntity::getParentId));
        Map<Long, List<Long>> childrenMap = new HashMap<>();
        boolean found = false;
        for (ProductCraftCategoryEntity node : all) {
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

    /** 批量回填各节点的上级分类名称。 */
    private void fillParentNames(List<ProductCraftCategoryVO> views) {
        Map<Long, String> nameById = new HashMap<>(views.size());
        for (ProductCraftCategoryVO vo : views) {
            nameById.put(vo.getId(), vo.getName());
        }
        for (ProductCraftCategoryVO vo : views) {
            if (vo.getParentId() != null && vo.getParentId() > ProductArchiveEnums.ROOT_PARENT_ID) {
                vo.setParentName(nameById.get(vo.getParentId()));
            }
        }
    }

    /** 按有权查看的编码与名称关键字过滤节点，并保留全部命中节点的祖先链。 */
    private List<ProductCraftCategoryVO> filterTreeViewsByKeyword(List<ProductCraftCategoryVO> views,
                                                                  String keyword,
                                                                  boolean canViewCode,
                                                                  boolean canViewName) {
        if (!canViewCode && !canViewName) {
            return List.of();
        }
        String lower = keyword.toLowerCase(Locale.ROOT);
        Map<Long, ProductCraftCategoryVO> byId = views.stream()
                .collect(Collectors.toMap(ProductCraftCategoryVO::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        Set<Long> keptIds = new HashSet<>();
        for (ProductCraftCategoryVO vo : views) {
            boolean matched = (canViewCode && vo.getCode() != null && vo.getCode().toLowerCase(Locale.ROOT).contains(lower))
                    || (canViewName && vo.getName() != null && vo.getName().toLowerCase(Locale.ROOT).contains(lower));
            if (matched) {
                Long cursor = vo.getId();
                Set<Long> guard = new HashSet<>();
                while (cursor != null && cursor > ProductArchiveEnums.ROOT_PARENT_ID && guard.add(cursor)) {
                    keptIds.add(cursor);
                    ProductCraftCategoryVO node = byId.get(cursor);
                    cursor = node == null ? null : node.getParentId();
                }
            }
        }
        return views.stream().filter(vo -> keptIds.contains(vo.getId())).toList();
    }

    /** 将扁平有序列表构造成无虚拟根多级树。 */
    private List<ProductCraftCategoryVO> buildTree(List<ProductCraftCategoryVO> views) {
        Map<Long, ProductCraftCategoryVO> byId = new LinkedHashMap<>(views.size());
        for (ProductCraftCategoryVO vo : views) {
            vo.setChildren(new ArrayList<>());
            byId.put(vo.getId(), vo);
        }
        List<ProductCraftCategoryVO> roots = new ArrayList<>();
        for (ProductCraftCategoryVO vo : views) {
            Long parentId = vo.getParentId();
            if (parentId == null || parentId == ProductArchiveEnums.ROOT_PARENT_ID || !byId.containsKey(parentId)) {
                roots.add(vo);
            } else {
                byId.get(parentId).getChildren().add(vo);
            }
        }
        return roots;
    }

    /** 校验编码全局唯一与同上级下名称唯一。 */
    private void assertUniqueCodeAndSiblingName(String code, Long parentId, String name, Long excludeId, String action) {
        boolean codeExists = super.baseMapper.exists(Wrappers.lambdaQuery(ProductCraftCategoryEntity.class)
                .eq(ProductCraftCategoryEntity::getCode, code)
                .ne(excludeId != null, ProductCraftCategoryEntity::getId, excludeId));
        if (codeExists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工艺说明分类编码已存在", action, code);
        }
        boolean nameExists = super.baseMapper.exists(Wrappers.lambdaQuery(ProductCraftCategoryEntity.class)
                .eq(ProductCraftCategoryEntity::getParentId, parentId)
                .eq(ProductCraftCategoryEntity::getName, name)
                .ne(excludeId != null, ProductCraftCategoryEntity::getId, excludeId));
        if (nameExists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "同级分类下已存在同名分类", action, name);
        }
    }

    /** 锁全树防环校验（用于编辑修改 parentId 场景）。 */
    private void validateNoCycleOnMove(Long currentId, Long targetParentId, String action) {
        List<ProductCraftCategoryEntity> allNodes = super.baseMapper.selectAllForUpdate();
        Map<Long, ProductCraftCategoryEntity> byId = allNodes.stream()
                .collect(Collectors.toMap(ProductCraftCategoryEntity::getId, Function.identity()));
        assertNoCycleInLockedTree(currentId, targetParentId, byId, action);
    }

    /** 在已锁全树快照中核验目标上级有效且不指向自身或子孙节点。 */
    private void assertNoCycleInLockedTree(Long currentId, Long targetParentId,
                                           Map<Long, ProductCraftCategoryEntity> byId, String action) {
        if (Objects.equals(targetParentId, ProductArchiveEnums.ROOT_PARENT_ID)) {
            return;
        }
        if (Objects.equals(currentId, targetParentId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "不能将分类移动到自身下", action, String.valueOf(currentId));
        }
        if (!byId.containsKey(targetParentId)) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "目标上级工艺说明分类不存在", action, String.valueOf(targetParentId));
        }
        Long cursor = targetParentId;
        Set<Long> visited = new HashSet<>();
        while (cursor != null && cursor > ProductArchiveEnums.ROOT_PARENT_ID && visited.add(cursor)) {
            if (Objects.equals(cursor, currentId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "不能将分类移动到自身的子分类下", action, String.valueOf(currentId));
            }
            ProductCraftCategoryEntity node = byId.get(cursor);
            cursor = node == null ? null : node.getParentId();
        }
    }

    /** 悲观锁定单条未删除分类并核对版本号。 */
    private ProductCraftCategoryEntity lockAndCheckVersion(Long id, Integer expectedVersion, String action) {
        ProductCraftCategoryEntity current = super.baseMapper.selectForUpdate(id);
        if (current == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工艺说明分类不存在", action, String.valueOf(id));
        }
        if (!Objects.equals(current.getVersion(), expectedVersion)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工艺说明分类数据已变更，请刷新后重试",
                    action, String.valueOf(id));
        }
        return current;
    }

    /** 校验组合操作所需的额外功能操作权限（超级管理员放行）。 */
    private void requireOperationPermission(String permission, String message) {
        RequestUser currentUser = RequestUtil.getRequestUser();
        if (currentUser != null && Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
            return;
        }
        UserPermission userPermission = RequestUtil.getUserPermission();
        if (userPermission == null || userPermission.getPermissionList() == null
                || !userPermission.getPermissionList().contains(permission)) {
            throw businessError(UserErrorCode.NO_PERMISSION, message, "权限校验", permission);
        }
    }

    /** 规范化非空默认空串的选填文本。 */
    private String normalizeOptionalText(String raw) {
        return raw == null ? "" : raw.strip();
    }

    /** 复制安全的变更日志查询条件并强制绑定业务类型与目标主键。 */
    private DataChangeLogQueryDTO copySafeLogQuery(DataChangeLogQueryDTO source, int businessType, Long targetDataId) {
        DataChangeLogQueryDTO safe = new DataChangeLogQueryDTO();
        if (source != null) {
            safe.setPageNum(source.getPageNum());
            safe.setPageSize(source.getPageSize());
            safe.setSearchCount(source.getSearchCount());
            safe.setKeywords(source.getKeywords());
            safe.setOperatorUserId(source.getOperatorUserId());
            safe.setOperatorUserName(source.getOperatorUserName());
            safe.setChangeAction(source.getChangeAction());
            safe.setSourceType(source.getSourceType());
            safe.setStartDate(source.getStartDate());
            safe.setEndDate(source.getEndDate());
        }
        safe.setBusinessType(businessType);
        safe.setTargetDataId(targetDataId);
        return safe;
    }

    /** 在事务提交后发布工艺说明分类数据变更审计事件（103）。 */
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
                DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_CATEGORY_VALUE,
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

    /** 统一打印 error 日志并构造业务异常。 */
    private BusinessException businessError(UserErrorCode code, String message, String operation, String keyValue) {
        BusinessException exception = new BusinessException(code, message);
        log.error("{} - {}, target: {}", BIZ_NAME, operation, keyValue, exception);
        return exception;
    }
}
