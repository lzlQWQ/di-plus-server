package com.diluxue.diplus.boot.module.business.product.sizepart.service.impl;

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
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.size.dao.ProductSizeDao;
import com.diluxue.diplus.boot.module.business.product.size.domain.entity.ProductSizeEntity;
import com.diluxue.diplus.boot.module.business.product.sizegroup.dao.ProductSizeGroupDao;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.entity.ProductSizeGroupEntity;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartCategoryDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartValueDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryActionDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartCategoryLogVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartCategoryVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartCategoryService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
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
 * 尺寸部位分类树核心业务服务实现。
 *
 * <p>负责无虚拟根多级分类树、留空发 {@code ZC} 码与锁码、启用尺码组关联（编辑保护历史停用旧尺码组）、
 * 更换或清空尺码组时按 D01 规则校验实际被清除非空 {@code baseSizeId} 与 {@code productSizePart.sizeValues} 修改权并级联清空明细、
 * 正背面测量示意图独立赋值防赋反及 {@code size-part/} 防盗绑、同级调序、跨级防环移动与删前锁检。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductSizePartCategoryServiceImpl extends ServiceImpl<ProductSizePartCategoryDao, ProductSizePartCategoryEntity>
        implements ProductSizePartCategoryService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 日志归属业务名称常量。 */
    private static final String BIZ_NAME = "尺寸部位分类";

    /** 来源模块操作权：尺码组与尺码查询。 */
    private static final String PERM_SIZE_GROUP_QUERY = "product:sizeGroup:query";

    /** 跨资源标识：系统用户。 */
    private static final String RESOURCE_SYSTEM_USER = "systemUser";

    /** 跨资源标识：尺码组。 */
    private static final String RESOURCE_SIZE_GROUP = "productSizeGroup";

    /** 跨资源标识：尺码。 */
    private static final String RESOURCE_SIZE = "productSize";

    /** 字段标识常量集合。 */
    private static final String FIELD_REAL_NAME = "realName";
    private static final String FIELD_PARENT_ID = "parentId";
    private static final String FIELD_CODE = "code";
    private static final String FIELD_NAME = "name";
    private static final String FIELD_SORT_ORDER = "sortOrder";
    private static final String FIELD_BASE_SIZE_ID = "baseSizeId";
    private static final String FIELD_FRONT_IMAGE_FILE_ID = "frontImageFileId";
    private static final String FIELD_BACK_IMAGE_FILE_ID = "backImageFileId";
    private static final String FIELD_SIZE_VALUES = "sizeValues";

    private final FieldAccess fieldAccess;
    private final BizNoUtil bizNoUtil;
    private final UserService userService;
    private final DataScopeOperations dataScopeOperations;
    private final ProductSizeGroupDao productSizeGroupDao;
    private final ProductSizeDao productSizeDao;
    private final ProductSizePartDao productSizePartDao;
    private final ProductSizePartValueDao productSizePartValueDao;
    private final FileDao fileDao;
    private final DataChangeLogDao dataChangeLogDao;
    private final AuditEventPublisher auditEventPublisher;

    /**
     * 查询无虚拟根完整尺寸部位分类树（附尺码组名称、基准尺码与正背面图元数据，支持关键字定位）。
     *
     * <p>执行流程：步骤一 -> 按默认稳定序读取全部未删除分类 ->
     * 步骤二 -> 批量填充审计人姓名、上级分类名、受控尺码组/基准尺码展示信息与正背面图元数据 ->
     * 步骤三 -> 若传入关键字则按有权查看的编码/名称过滤并保留祖先链 ->
     * 步骤四 -> 构建无虚拟根多级树返回。</p>
     *
     * @param keyword 可选定位关键字
     * @return 顶级尺寸部位分类节点树列表
     */
    @Override
    public List<ProductSizePartCategoryVO> queryTree(String keyword) {
        String normalizedKeyword = StringUtils.stripToNull(keyword);
        log.info("{} - 查询尺寸部位分类树, keyword: {}", BIZ_NAME, StringUtils.defaultString(normalizedKeyword));
        List<ProductSizePartCategoryEntity> allEntities = super.baseMapper.selectList(Wrappers.lambdaQuery(ProductSizePartCategoryEntity.class)
                .orderByAsc(ProductSizePartCategoryEntity::getSortOrder)
                .orderByDesc(ProductSizePartCategoryEntity::getCreateTime, ProductSizePartCategoryEntity::getId));
        if (allEntities.isEmpty()) {
            return List.of();
        }
        List<ProductSizePartCategoryVO> views = BeanUtil.copyList(allEntities, ProductSizePartCategoryVO.class);
        userService.fillAuditNames(views, ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, false);
        fillParentNames(views);
        fillSizeReferences(views);
        fillDiagramMetadata(views);

        if (normalizedKeyword != null) {
            boolean canViewCode = fieldAccess.canView(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, FIELD_CODE);
            boolean canViewName = fieldAccess.canView(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, FIELD_NAME);
            views = filterTreeViewsByKeyword(views, normalizedKeyword, canViewCode, canViewName);
        }
        return buildTree(views);
    }

    /**
     * 查询单条尺寸部位分类详情（供表单编辑与动态矩阵顶部展示复用）。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性并读取未删除实体 ->
     * 步骤二 -> 填充审计人姓名、上级分类名、受控尺码组/基准尺码与正背面图元数据返回。</p>
     *
     * @param id 分类主键 ID
     * @return 尺寸部位分类详情视图
     */
    @Override
    public ProductSizePartCategoryVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "尺寸部位分类 ID 不合法", "查询详情", String.valueOf(id));
        }
        log.info("{} - 查询尺寸部位分类详情, categoryId: {}", BIZ_NAME, id);
        ProductSizePartCategoryEntity entity = super.baseMapper.selectOne(Wrappers.lambdaQuery(ProductSizePartCategoryEntity.class)
                .eq(ProductSizePartCategoryEntity::getId, id));
        if (entity == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "尺寸部位分类不存在", "查询详情", String.valueOf(id));
        }
        ProductSizePartCategoryVO vo = BeanUtil.copy(entity, ProductSizePartCategoryVO.class);
        userService.fillAuditNames(List.of(vo), ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, true);
        if (vo.getParentId() != null && vo.getParentId() > ProductArchiveEnums.ROOT_PARENT_ID) {
            ProductSizePartCategoryEntity parent = super.baseMapper.selectOne(Wrappers.lambdaQuery(ProductSizePartCategoryEntity.class)
                    .select(ProductSizePartCategoryEntity::getName)
                    .eq(ProductSizePartCategoryEntity::getId, vo.getParentId()));
            vo.setParentName(parent == null ? null : parent.getName());
        }
        fillSizeReferences(List.of(vo));
        fillDiagramMetadata(List.of(vo));
        return vo;
    }

    /**
     * 新建尺寸部位分类（留空发 ZC 码，校验启用尺码组、基准尺码归属与正背面图防盗绑）。
     *
     * <p>执行流程：步骤一 -> 规范化上级、名称与编码，留空发 ZC 码 ->
     * 步骤二 -> 锁定非顶级上级节点并核验编码全局唯一、同级名称唯一 ->
     * 步骤三 -> 校验可选尺码组（启用态且在范围）、基准尺码（归属该尺码组且启用）与正背面图（独立赋值、不重复、归属 size-part/ 防盗绑） ->
     * 步骤四 -> 计算排序号，复核会话落库并返回雪花主键 ID。</p>
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建分类主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_CATEGORY_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新建尺寸部位分类"
    )
    public Long create(ProductSizePartCategoryAddDTO input) {
        String name = StringUtils.stripToNull(input.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类名称不能为空", "新建尺寸部位分类", "blank");
        }
        Long parentId = input.getParentId() == null ? ProductArchiveEnums.ROOT_PARENT_ID : input.getParentId();
        String rawCode = StringUtils.stripToNull(input.getCode());
        boolean autoGenerated = rawCode == null;
        String finalCode = autoGenerated
                ? bizNoUtil.generateOrderNo(BizOrderTypeEnum.PRODUCT_SIZE_PART_CATEGORY)
                : rawCode;

        log.info("{} - 新建尺寸部位分类开始, code: {}", BIZ_NAME, finalCode);
        if (parentId != ProductArchiveEnums.ROOT_PARENT_ID) {
            ProductSizePartCategoryEntity parent = super.baseMapper.selectForUpdate(parentId);
            if (parent == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "上级尺寸部位分类不存在",
                        "新建尺寸部位分类", String.valueOf(parentId));
            }
        }
        assertUniqueCodeAndSiblingName(finalCode, parentId, name, null, "新建尺寸部位分类");

        Long sizeGroupId = input.getSizeGroupId();
        Long baseSizeId = input.getBaseSizeId();
        if (sizeGroupId != null) {
            verifyEnabledSizeGroup(sizeGroupId, "新建尺寸部位分类");
        }
        if (baseSizeId != null) {
            if (sizeGroupId == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "请先绑定尺码组后再设置基准尺码",
                        "新建尺寸部位分类", String.valueOf(baseSizeId));
            }
            verifyEnabledBaseSize(sizeGroupId, baseSizeId, "新建尺寸部位分类");
        }

        // 正背面示意图独立校验，严禁赋反且禁止正背面共用同一文件 ID
        Long frontImageFileId = input.getFrontImageFileId();
        Long backImageFileId = input.getBackImageFileId();
        assertDistinctDiagramFiles(frontImageFileId, backImageFileId, "新建尺寸部位分类");
        verifyNewDiagramBinding(frontImageFileId, null, "新建尺寸部位分类");
        verifyNewDiagramBinding(backImageFileId, null, "新建尺寸部位分类");

        Integer sortOrder = input.getSortOrder();
        if (sortOrder == null) {
            Integer maxSort = super.baseMapper.selectMaxSortOrder(parentId);
            sortOrder = (maxSort == null ? 0 : maxSort) + 1;
        }

        ProductSizePartCategoryEntity entity = new ProductSizePartCategoryEntity();
        entity.setParentId(parentId);
        entity.setCode(finalCode);
        entity.setAutoCode(autoGenerated ? ProductArchiveEnums.FLAG_YES : ProductArchiveEnums.FLAG_NO);
        entity.setName(name);
        entity.setSizeGroupId(sizeGroupId);
        entity.setBaseSizeId(baseSizeId);
        entity.setDetailSkipFlag(input.getDetailSkipFlag() == null ? ProductArchiveEnums.FLAG_NO : input.getDetailSkipFlag());
        entity.setFrontImageFileId(frontImageFileId);
        entity.setBackImageFileId(backImageFileId);
        entity.setSortOrder(sortOrder);
        entity.setRemark(normalizeOptionalText(input.getRemark()));
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        RequestUtil.verifyCurrentSession();
        try {
            super.save(entity);
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "尺寸部位分类编码或同级名称已存在", "新建尺寸部位分类", finalCode);
        }
        log.info("{} - 新建尺寸部位分类成功, categoryId: {}", BIZ_NAME, entity.getId());
        var createdId = entity.getId();
        pageFields.save("productSizePartCategory",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /**
     * 编辑尺寸部位分类（更换或清空尺码组按 D01 规则校验权限并事务清空基准尺码与分类全部尺码明细）。
     *
     * <p>执行流程：步骤一 -> 锁定分类行并核对版本号 ->
     * 步骤二 -> 通过 fieldAccess.merge 合并授权输入，自动编码拒绝改码 ->
     * 步骤三 -> 若变更上级则校验移动权限并锁树防环；编码/名称/上级变更时查重 ->
     * 步骤四 -> 若更换或清空 sizeGroupId：校验新尺码组启用（非空时），按 D01 锁内核验实际将被清空的非空 baseSizeId 与非空 sizeValues 修改权，通过后清空 baseSizeId 并软删该分类下全部 product_size_part_value；若未改尺码组则保留历史停用尺码组并校验新选 baseSizeId ->
     * 步骤五 -> 校验新增绑定的正背面测量示意图（严禁赋反），差异写入并触发乐观锁递增。</p>
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_CATEGORY_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "编辑尺寸部位分类"
    )
    public void update(ProductSizePartCategoryUpdateDTO input) {
        log.info("{} - 编辑尺寸部位分类开始, categoryId: {}", BIZ_NAME, input.getId());
        ProductSizePartCategoryEntity current = lockAndCheckVersion(input.getId(), input.getVersion(), "编辑尺寸部位分类");

        ProductSizePartCategoryUpdateDTO original = BeanUtil.copy(current, ProductSizePartCategoryUpdateDTO.class);
        ProductSizePartCategoryUpdateDTO merged = fieldAccess.merge(original, input);

        String nextCode = StringUtils.stripToNull(merged.getCode());
        String nextName = StringUtils.stripToNull(merged.getName());
        if (nextCode == null || nextName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "分类编码和名称不能为空",
                    "编辑尺寸部位分类", String.valueOf(current.getId()));
        }
        if (Objects.equals(current.getAutoCode(), ProductArchiveEnums.FLAG_YES)
                && !Objects.equals(current.getCode(), nextCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "系统自动生成的编码不可修改",
                    "编辑尺寸部位分类", String.valueOf(current.getId()));
        }

        Long nextParentId = merged.getParentId() == null ? ProductArchiveEnums.ROOT_PARENT_ID : merged.getParentId();
        boolean parentChanged = !Objects.equals(current.getParentId(), nextParentId);
        if (parentChanged) {
            requireOperationPermission(ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_MOVE, "缺少尺寸部位分类移动权限，无法变更上级分类");
            validateNoCycleOnMove(current.getId(), nextParentId, "编辑尺寸部位分类");
        }
        if (!Objects.equals(current.getCode(), nextCode)
                || !Objects.equals(current.getName(), nextName)
                || parentChanged) {
            assertUniqueCodeAndSiblingName(nextCode, nextParentId, nextName, current.getId(), "编辑尺寸部位分类");
        }

        Long nextSizeGroupId = merged.getSizeGroupId();
        Long nextBaseSizeId = merged.getBaseSizeId();
        boolean sizeGroupChanged = !Objects.equals(current.getSizeGroupId(), nextSizeGroupId);
        boolean shouldClearSizeValues = false;

        if (sizeGroupChanged) {
            // 新选非空尺码组必须启用且在数据范围内
            if (nextSizeGroupId != null) {
                verifyEnabledSizeGroup(nextSizeGroupId, "编辑尺寸部位分类");
            }
            // D01 规则：更换或清空尺码组会清空原非空 baseSizeId 及该分类下全部非空尺寸/跳码明细，须在事务锁内独立裁决修改权
            if (current.getBaseSizeId() != null) {
                fieldAccess.requireEdit(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, FIELD_BASE_SIZE_ID);
            }
            boolean hasNonEmptyValues = productSizePartValueDao.existsNonEmptyByCategoryIdForUpdate(current.getId());
            if (hasNonEmptyValues) {
                fieldAccess.requireEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_SIZE_VALUES);
            }
            // 权限校验全部通过后，强制清空基准尺码并标记后续事务内级联软删尺码明细
            nextBaseSizeId = null;
            shouldClearSizeValues = true;
        } else if (!Objects.equals(current.getBaseSizeId(), nextBaseSizeId) && nextBaseSizeId != null) {
            // 未更换尺码组但改选了基准尺码：要求分类已绑定尺码组且目标尺码属于该尺码组并启用
            if (nextSizeGroupId == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "请先绑定尺码组后再设置基准尺码",
                        "编辑尺寸部位分类", String.valueOf(current.getId()));
            }
            verifyEnabledBaseSize(nextSizeGroupId, nextBaseSizeId, "编辑尺寸部位分类");
        }

        // 正背面测量示意图独立校验，严格保持正面归 front、背面归 back，防止互反与跨记录盗绑
        Long nextFrontImageFileId = merged.getFrontImageFileId();
        Long nextBackImageFileId = merged.getBackImageFileId();
        assertDistinctDiagramFiles(nextFrontImageFileId, nextBackImageFileId, "编辑尺寸部位分类");
        Set<Long> ownExistingFiles = new HashSet<>();
        if (current.getFrontImageFileId() != null) {
            ownExistingFiles.add(current.getFrontImageFileId());
        }
        if (current.getBackImageFileId() != null) {
            ownExistingFiles.add(current.getBackImageFileId());
        }
        if (nextFrontImageFileId != null && !ownExistingFiles.contains(nextFrontImageFileId)) {
            verifyNewDiagramBinding(nextFrontImageFileId, current.getId(), "编辑尺寸部位分类");
        }
        if (nextBackImageFileId != null && !ownExistingFiles.contains(nextBackImageFileId)) {
            verifyNewDiagramBinding(nextBackImageFileId, current.getId(), "编辑尺寸部位分类");
        }

        Integer nextDetailSkipFlag = merged.getDetailSkipFlag() == null ? current.getDetailSkipFlag() : merged.getDetailSkipFlag();
        Integer nextSortOrder = merged.getSortOrder() == null ? current.getSortOrder() : merged.getSortOrder();
        String nextRemark = normalizeOptionalText(merged.getRemark());

        LambdaUpdateWrapper<ProductSizePartCategoryEntity> wrapper = Wrappers.lambdaUpdate(ProductSizePartCategoryEntity.class)
                .eq(ProductSizePartCategoryEntity::getId, current.getId());
        wrapper.set(parentChanged, ProductSizePartCategoryEntity::getParentId, nextParentId);
        wrapper.set(!Objects.equals(current.getCode(), nextCode), ProductSizePartCategoryEntity::getCode, nextCode);
        wrapper.set(!Objects.equals(current.getName(), nextName), ProductSizePartCategoryEntity::getName, nextName);
        wrapper.set(sizeGroupChanged, ProductSizePartCategoryEntity::getSizeGroupId, nextSizeGroupId);
        wrapper.set(!Objects.equals(current.getBaseSizeId(), nextBaseSizeId), ProductSizePartCategoryEntity::getBaseSizeId, nextBaseSizeId);
        wrapper.set(!Objects.equals(current.getDetailSkipFlag(), nextDetailSkipFlag), ProductSizePartCategoryEntity::getDetailSkipFlag, nextDetailSkipFlag);
        wrapper.set(!Objects.equals(current.getFrontImageFileId(), nextFrontImageFileId), ProductSizePartCategoryEntity::getFrontImageFileId, nextFrontImageFileId);
        wrapper.set(!Objects.equals(current.getBackImageFileId(), nextBackImageFileId), ProductSizePartCategoryEntity::getBackImageFileId, nextBackImageFileId);
        wrapper.set(!Objects.equals(current.getSortOrder(), nextSortOrder), ProductSizePartCategoryEntity::getSortOrder, nextSortOrder);
        wrapper.set(!Objects.equals(current.getRemark(), nextRemark), ProductSizePartCategoryEntity::getRemark, nextRemark);

        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("productSizePartCategory", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(wrapper.getSqlSet())) {
            return;
        }

        ProductSizePartCategoryEntity patch = new ProductSizePartCategoryEntity();
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, wrapper)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位分类数据已变更，请刷新后重试",
                        "编辑尺寸部位分类", String.valueOf(current.getId()));
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "尺寸部位分类编码或同级名称已存在",
                    "编辑尺寸部位分类", String.valueOf(current.getId()));
        }

        // 更换或清空尺码组时，在同事务内级联逻辑删除该分类下全部尺寸与跳码明细
        if (shouldClearSizeValues) {
            productSizePartValueDao.softDeleteByCategoryId(
                    current.getId(), RequestUtil.getRequestUserId(), DateUtil.now());
        }
        log.info("{} - 编辑尺寸部位分类成功, categoryId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 同级上移或下移调整尺寸部位分类排序号。
     *
     * <p>执行流程：步骤一 -> 校验 sortOrder 修改权与方向合法性 ->
     * 步骤二 -> 锁定目标分类与全部同级节点并核验边界 ->
     * 步骤三 -> 交换相邻节点并在撞号时仅重排最小连续行段，带版本更新并投递提交后审计事件。</p>
     *
     * @param input 调序请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sort(ProductSizePartCategoryOrderMoveDTO input) {
        fieldAccess.requireEdit(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, FIELD_SORT_ORDER);
        String direction = StringUtils.trimToEmpty(input.getDirection());
        boolean moveUp = ProductArchiveEnums.DIRECTION_UP.equals(direction);
        boolean moveDown = ProductArchiveEnums.DIRECTION_DOWN.equals(direction);
        if (!moveUp && !moveDown) {
            throw businessError(UserErrorCode.PARAM_ERROR, "移动方向仅支持 UP 或 DOWN", "分类调序", direction);
        }

        log.info("{} - 同级调整尺寸部位分类排序开始, categoryId: {}", BIZ_NAME, input.getId());
        ProductSizePartCategoryEntity target = lockAndCheckVersion(input.getId(), input.getVersion(), "分类调序");
        List<ProductSizePartCategoryEntity> siblings = super.baseMapper.selectSiblingsForUpdate(target.getParentId());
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
        String operation = moveUp ? "上移尺寸部位分类排序" : "下移尺寸部位分类排序";

        for (int i = first; i < siblings.size(); i++) {
            ProductSizePartCategoryEntity item = siblings.get(i);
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
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位分类数据已变更，请刷新后重试",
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
        log.info("{} - 同级调整尺寸部位分类排序成功, categoryId: {}", BIZ_NAME, input.getId());
    }

    /**
     * 跨级子树移动尺寸部位分类至目标上级（防环、校验目标上级同名、排目标末尾）。
     *
     * <p>执行流程：步骤一 -> 校验 parentId 修改权 ->
     * 步骤二 -> 锁全树核验存在、版本、非原上级、目标存在且不成环 ->
     * 步骤三 -> 校验目标上级下无重名分类并计算目标末尾排序号 ->
     * 步骤四 -> 带版本更新 parentId 与 sortOrder 并投递提交后审计事件。</p>
     *
     * @param input 移动请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void move(ProductSizePartCategoryActionDTO.Move input) {
        fieldAccess.requireEdit(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, FIELD_PARENT_ID);
        Long targetParentId = input.getTargetParentId() == null ? ProductArchiveEnums.ROOT_PARENT_ID : input.getTargetParentId();
        log.info("{} - 移动尺寸部位分类开始, categoryId: {}", BIZ_NAME, input.getId());

        List<ProductSizePartCategoryEntity> allNodes = super.baseMapper.selectAllForUpdate();
        Map<Long, ProductSizePartCategoryEntity> byId = allNodes.stream()
                .collect(Collectors.toMap(ProductSizePartCategoryEntity::getId, Function.identity()));
        ProductSizePartCategoryEntity current = byId.get(input.getId());
        if (current == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "尺寸部位分类不存在", "移动分类", String.valueOf(input.getId()));
        }
        if (!Objects.equals(current.getVersion(), input.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位分类数据已变更，请刷新后重试",
                    "移动分类", String.valueOf(input.getId()));
        }
        if (Objects.equals(current.getParentId(), targetParentId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "目标上级分类与当前上级相同，无需移动",
                    "移动分类", String.valueOf(input.getId()));
        }
        assertNoCycleInLockedTree(current.getId(), targetParentId, byId, "移动分类");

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
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位分类数据已变更，请刷新后重试",
                    "移动分类", String.valueOf(current.getId()));
        }
        List<AuditFieldChange> changes = List.of(
                AuditFieldChange.builder().field(FIELD_PARENT_ID).label("上级分类")
                        .before(String.valueOf(current.getParentId())).after(String.valueOf(targetParentId)).build(),
                AuditFieldChange.builder().field(FIELD_SORT_ORDER).label("排序号")
                        .before(String.valueOf(current.getSortOrder())).after(String.valueOf(nextSort)).build()
        );
        publishAuditEventAfterCommit(current.getId(), DataChangeLogActionEnum.UPDATE, "移动尺寸部位分类", changes);
        log.info("{} - 移动尺寸部位分类成功, categoryId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 单条逻辑删除尺寸部位分类（锁内核验无未删除子分类且无归属未删除尺寸部位）。
     *
     * <p>执行流程：步骤一 -> 悲观锁定目标分类并核验版本 ->
     * 步骤二 -> 锁检未删除子分类数量与归属未删除尺寸部位数量，任一大于 0 提示具体数量拒绝 ->
     * 步骤三 -> 复核会话带版本软删并投递提交后删除审计事件。</p>
     *
     * @param input 单条删除定位参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ProductSizePartCategoryActionDTO input) {
        log.info("{} - 删除尺寸部位分类开始, categoryId: {}", BIZ_NAME, input.getId());
        ProductSizePartCategoryEntity current = lockAndCheckVersion(input.getId(), input.getVersion(), "删除尺寸部位分类");
        int childCount = super.baseMapper.countChildrenForUpdate(current.getId());
        if (childCount > 0) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "该分类下存在 " + childCount + " 个未删除子分类，请先删除子分类",
                    "删除尺寸部位分类", String.valueOf(current.getId()));
        }
        int partCount = productSizePartDao.countByCategoryIdForUpdate(current.getId());
        if (partCount > 0) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "该分类下存在 " + partCount + " 条未删除尺寸部位，无法删除",
                    "删除尺寸部位分类", String.valueOf(current.getId()));
        }

        RequestUtil.verifyCurrentSession();
        int affected = super.baseMapper.softDeleteByIdAndVersion(
                current.getId(), current.getVersion(), RequestUtil.getRequestUserId(), DateUtil.now());
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位分类数据已变更，请刷新后重试",
                    "删除尺寸部位分类", String.valueOf(current.getId()));
        }
        publishAuditEventAfterCommit(current.getId(), DataChangeLogActionEnum.DELETE, "删除尺寸部位分类", List.of());
        log.info("{} - 删除尺寸部位分类成功, categoryId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 分页查询指定尺寸部位分类的受控变更摘要日志（强制绑定业务类型 105）。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性与分类存在 ->
     * 步骤二 -> 强制绑定业务类型 105 与目标主键分页查询 -> 步骤三 -> 裁剪操作人信息返回。</p>
     *
     * @param id    分类主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @Override
    public PageResult<ProductSizePartCategoryLogVO> queryLogs(Long id, DataChangeLogQueryDTO query) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "尺寸部位分类 ID 不合法", "查询变更日志", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        boolean exists = super.baseMapper.exists(Wrappers.lambdaQuery(ProductSizePartCategoryEntity.class)
                .eq(ProductSizePartCategoryEntity::getId, id));
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "尺寸部位分类不存在", "查询变更日志", String.valueOf(id));
        }
        DataChangeLogQueryDTO safeQuery = copySafeLogQuery(query, DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_CATEGORY_VALUE, id);
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);
        boolean canViewOperatorName = fieldAccess.canView(RESOURCE_SYSTEM_USER, FIELD_REAL_NAME);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean includeOperatorId = canViewOperatorName
                && currentUser != null
                && Boolean.TRUE.equals(currentUser.getAdministratorFlag());

        List<ProductSizePartCategoryLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            ProductSizePartCategoryLogVO vo = new ProductSizePartCategoryLogVO();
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

    /** 核验新选尺码组存在、启用且处于当前用户的 PRODUCT_SIZE_GROUP 数据范围内。 */
    private void verifyEnabledSizeGroup(Long sizeGroupId, String action) {
        requireOperationPermission(PERM_SIZE_GROUP_QUERY, "缺少尺码组查询权限，无法绑定尺码组");
        ProductSizeGroupEntity group = productSizeGroupDao.selectOne(dataScopeOperations.query(
                Wrappers.lambdaQuery(ProductSizeGroupEntity.class)
                        .select(ProductSizeGroupEntity::getId, ProductSizeGroupEntity::getDisabledFlag)
                        .eq(ProductSizeGroupEntity::getId, sizeGroupId),
                DataScopeTypeEnum.PRODUCT_SIZE_GROUP,
                ProductSizeGroupEntity::getDepartmentId));
        if (group == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "所选尺码组不存在或无权访问", action, String.valueOf(sizeGroupId));
        }
        if (Boolean.TRUE.equals(group.getDisabledFlag())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选尺码组已停用，请选择启用状态的尺码组", action, String.valueOf(sizeGroupId));
        }
    }

    /** 核验新选基准尺码存在、启用、归属目标尺码组且处于 PRODUCT_SIZE 数据范围内。 */
    private void verifyEnabledBaseSize(Long sizeGroupId, Long baseSizeId, String action) {
        requireOperationPermission(PERM_SIZE_GROUP_QUERY, "缺少尺码查询权限，无法设置基准尺码");
        ProductSizeEntity size = productSizeDao.selectOne(dataScopeOperations.query(
                Wrappers.lambdaQuery(ProductSizeEntity.class)
                        .select(ProductSizeEntity::getId, ProductSizeEntity::getGroupId, ProductSizeEntity::getDisabledFlag)
                        .eq(ProductSizeEntity::getId, baseSizeId),
                DataScopeTypeEnum.PRODUCT_SIZE,
                ProductSizeEntity::getDepartmentId));
        if (size == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "所选基准尺码不存在或无权访问", action, String.valueOf(baseSizeId));
        }
        if (!Objects.equals(size.getGroupId(), sizeGroupId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选基准尺码不属于当前分类绑定的尺码组", action, String.valueOf(baseSizeId));
        }
        if (Boolean.TRUE.equals(size.getDisabledFlag())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选基准尺码已停用，请选择启用状态的尺码", action, String.valueOf(baseSizeId));
        }
    }

    /** 禁止同一分类正背面示意图共用同一个受保护文件 ID。 */
    private void assertDistinctDiagramFiles(Long frontFileId, Long backFileId, String action) {
        if (frontFileId != null && Objects.equals(frontFileId, backFileId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "正面与背面测量示意图不能绑定同一个文件", action, String.valueOf(frontFileId));
        }
    }

    /** 锁查并核验新绑定的正/背面示意图严格归属 size-part/ 受保护目录且未被其他记录占用。 */
    private void verifyNewDiagramBinding(Long fileId, Long excludeCategoryId, String action) {
        if (fileId == null) {
            return;
        }
        FileEntity file = fileDao.selectByIdForUpdate(fileId);
        if (file == null
                || DeletedEnum.DELETED.equalsValue(file.getDeleted())
                || !FileFolderTypeEnum.PRODUCT_TECH_ARCHIVE.equalsValue(file.getFolderType())
                || !FileFolderTypeEnum.isProductSizePartKey(file.getFileKey())) {
            throw businessError(UserErrorCode.NO_PERMISSION, "目标示意图不存在或不属于尺寸部位受保护目录",
                    action, String.valueOf(fileId));
        }
        if (super.baseMapper.existsOtherFileBinding(fileId, excludeCategoryId)
                || productSizePartDao.existsOtherFileBinding(fileId, null)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "该测量图已绑定其他记录，禁止跨记录复用",
                    action, String.valueOf(fileId));
        }
        Long currentUserId = RequestUtil.getRequestUserId();
        if (currentUserId == null || !Objects.equals(file.getCreateBy(), currentUserId)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "无权绑定他人上传的草稿示意图",
                    action, String.valueOf(fileId));
        }
    }

    /** 批量按来源操作权、数据范围与字段查看权填充尺码组名称与基准尺码编码/名称。 */
    private void fillSizeReferences(List<ProductSizePartCategoryVO> views) {
        if (views.isEmpty() || !hasOperationPermission(PERM_SIZE_GROUP_QUERY)) {
            return;
        }
        boolean canViewGroupName = fieldAccess.canView(RESOURCE_SIZE_GROUP, FIELD_NAME);
        boolean canViewSizeCode = fieldAccess.canView(RESOURCE_SIZE, FIELD_CODE);
        boolean canViewSizeName = fieldAccess.canView(RESOURCE_SIZE, FIELD_NAME);

        Set<Long> groupIds = new LinkedHashSet<>();
        Set<Long> sizeIds = new LinkedHashSet<>();
        for (ProductSizePartCategoryVO vo : views) {
            if (canViewGroupName && vo.getSizeGroupId() != null) {
                groupIds.add(vo.getSizeGroupId());
            }
            if ((canViewSizeCode || canViewSizeName) && vo.getBaseSizeId() != null) {
                sizeIds.add(vo.getBaseSizeId());
            }
        }

        Map<Long, String> groupNameMap = new HashMap<>();
        if (!groupIds.isEmpty()) {
            List<ProductSizeGroupEntity> groups = productSizeGroupDao.selectList(dataScopeOperations.query(
                    Wrappers.lambdaQuery(ProductSizeGroupEntity.class)
                            .select(ProductSizeGroupEntity::getId, ProductSizeGroupEntity::getName)
                            .in(ProductSizeGroupEntity::getId, groupIds),
                    DataScopeTypeEnum.PRODUCT_SIZE_GROUP,
                    ProductSizeGroupEntity::getDepartmentId));
            for (ProductSizeGroupEntity group : groups) {
                groupNameMap.put(group.getId(), group.getName());
            }
        }

        Map<Long, ProductSizeEntity> sizeMap = new HashMap<>();
        if (!sizeIds.isEmpty()) {
            List<ProductSizeEntity> sizes = productSizeDao.selectList(dataScopeOperations.query(
                    Wrappers.lambdaQuery(ProductSizeEntity.class)
                            .select(ProductSizeEntity::getId, ProductSizeEntity::getCode, ProductSizeEntity::getName)
                            .in(ProductSizeEntity::getId, sizeIds),
                    DataScopeTypeEnum.PRODUCT_SIZE,
                    ProductSizeEntity::getDepartmentId));
            for (ProductSizeEntity size : sizes) {
                sizeMap.put(size.getId(), size);
            }
        }

        for (ProductSizePartCategoryVO vo : views) {
            if (canViewGroupName && vo.getSizeGroupId() != null) {
                vo.setSizeGroupName(groupNameMap.get(vo.getSizeGroupId()));
            }
            if (vo.getBaseSizeId() != null) {
                ProductSizeEntity size = sizeMap.get(vo.getBaseSizeId());
                if (size != null) {
                    if (canViewSizeCode) {
                        vo.setBaseSizeCode(size.getCode());
                    }
                    if (canViewSizeName) {
                        vo.setBaseSizeName(size.getName());
                    }
                }
            }
        }
    }

    /** 批量回填正背面测量示意图的轻量元数据（不含直链 URL 与存储键）。 */
    private void fillDiagramMetadata(List<ProductSizePartCategoryVO> views) {
        if (views.isEmpty()) {
            return;
        }
        boolean canViewFront = fieldAccess.canView(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, FIELD_FRONT_IMAGE_FILE_ID);
        boolean canViewBack = fieldAccess.canView(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, FIELD_BACK_IMAGE_FILE_ID);
        Set<Long> fileIds = new LinkedHashSet<>();
        for (ProductSizePartCategoryVO vo : views) {
            if (canViewFront && vo.getFrontImageFileId() != null) {
                fileIds.add(vo.getFrontImageFileId());
            }
            if (canViewBack && vo.getBackImageFileId() != null) {
                fileIds.add(vo.getBackImageFileId());
            }
        }
        Map<Long, ProductSizePartCategoryVO.FileItem> metaById = new HashMap<>();
        if (!fileIds.isEmpty()) {
            List<FileEntity> files = fileDao.selectList(Wrappers.lambdaQuery(FileEntity.class)
                    .select(FileEntity::getId, FileEntity::getFileName, FileEntity::getFileSize, FileEntity::getFileType)
                    .eq(FileEntity::getDeleted, DeletedEnum.NOT_DELETED.getValue())
                    .in(FileEntity::getId, fileIds));
            for (FileEntity file : files) {
                ProductSizePartCategoryVO.FileItem item = new ProductSizePartCategoryVO.FileItem();
                item.setId(file.getId());
                item.setFileName(file.getFileName());
                item.setFileSize(file.getFileSize());
                item.setFileType(file.getFileType());
                metaById.put(file.getId(), item);
            }
        }
        for (ProductSizePartCategoryVO vo : views) {
            vo.setFrontImageFile(canViewFront && vo.getFrontImageFileId() != null ? metaById.get(vo.getFrontImageFileId()) : null);
            vo.setBackImageFile(canViewBack && vo.getBackImageFileId() != null ? metaById.get(vo.getBackImageFileId()) : null);
        }
    }

    /** 批量回填各节点的上级分类名称。 */
    private void fillParentNames(List<ProductSizePartCategoryVO> views) {
        Map<Long, String> nameById = new HashMap<>(views.size());
        for (ProductSizePartCategoryVO vo : views) {
            nameById.put(vo.getId(), vo.getName());
        }
        for (ProductSizePartCategoryVO vo : views) {
            if (vo.getParentId() != null && vo.getParentId() > ProductArchiveEnums.ROOT_PARENT_ID) {
                vo.setParentName(nameById.get(vo.getParentId()));
            }
        }
    }

    /** 按有权查看的编码与名称关键字过滤树节点并保留祖先路径。 */
    private List<ProductSizePartCategoryVO> filterTreeViewsByKeyword(List<ProductSizePartCategoryVO> views,
                                                                     String keyword,
                                                                     boolean canViewCode,
                                                                     boolean canViewName) {
        if (!canViewCode && !canViewName) {
            return List.of();
        }
        String lower = keyword.toLowerCase(Locale.ROOT);
        Map<Long, ProductSizePartCategoryVO> byId = views.stream()
                .collect(Collectors.toMap(ProductSizePartCategoryVO::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        Set<Long> keptIds = new HashSet<>();
        for (ProductSizePartCategoryVO vo : views) {
            boolean matched = (canViewCode && vo.getCode() != null && vo.getCode().toLowerCase(Locale.ROOT).contains(lower))
                    || (canViewName && vo.getName() != null && vo.getName().toLowerCase(Locale.ROOT).contains(lower));
            if (matched) {
                Long cursor = vo.getId();
                Set<Long> guard = new HashSet<>();
                while (cursor != null && cursor > ProductArchiveEnums.ROOT_PARENT_ID && guard.add(cursor)) {
                    keptIds.add(cursor);
                    ProductSizePartCategoryVO node = byId.get(cursor);
                    cursor = node == null ? null : node.getParentId();
                }
            }
        }
        return views.stream().filter(vo -> keptIds.contains(vo.getId())).toList();
    }

    /** 构造无虚拟根多级树。 */
    private List<ProductSizePartCategoryVO> buildTree(List<ProductSizePartCategoryVO> views) {
        Map<Long, ProductSizePartCategoryVO> byId = new LinkedHashMap<>(views.size());
        for (ProductSizePartCategoryVO vo : views) {
            vo.setChildren(new ArrayList<>());
            byId.put(vo.getId(), vo);
        }
        List<ProductSizePartCategoryVO> roots = new ArrayList<>();
        for (ProductSizePartCategoryVO vo : views) {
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
        boolean codeExists = super.baseMapper.exists(Wrappers.lambdaQuery(ProductSizePartCategoryEntity.class)
                .eq(ProductSizePartCategoryEntity::getCode, code)
                .ne(excludeId != null, ProductSizePartCategoryEntity::getId, excludeId));
        if (codeExists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "尺寸部位分类编码已存在", action, code);
        }
        boolean nameExists = super.baseMapper.exists(Wrappers.lambdaQuery(ProductSizePartCategoryEntity.class)
                .eq(ProductSizePartCategoryEntity::getParentId, parentId)
                .eq(ProductSizePartCategoryEntity::getName, name)
                .ne(excludeId != null, ProductSizePartCategoryEntity::getId, excludeId));
        if (nameExists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "同级分类下已存在同名分类", action, name);
        }
    }

    /** 锁全树执行防环校验。 */
    private void validateNoCycleOnMove(Long currentId, Long targetParentId, String action) {
        List<ProductSizePartCategoryEntity> allNodes = super.baseMapper.selectAllForUpdate();
        Map<Long, ProductSizePartCategoryEntity> byId = allNodes.stream()
                .collect(Collectors.toMap(ProductSizePartCategoryEntity::getId, Function.identity()));
        assertNoCycleInLockedTree(currentId, targetParentId, byId, action);
    }

    /** 在已锁全树快照中核验目标上级有效且不指向自身或子孙节点。 */
    private void assertNoCycleInLockedTree(Long currentId, Long targetParentId,
                                           Map<Long, ProductSizePartCategoryEntity> byId, String action) {
        if (Objects.equals(targetParentId, ProductArchiveEnums.ROOT_PARENT_ID)) {
            return;
        }
        if (Objects.equals(currentId, targetParentId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "不能将分类移动到自身下", action, String.valueOf(currentId));
        }
        if (!byId.containsKey(targetParentId)) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "目标上级尺寸部位分类不存在", action, String.valueOf(targetParentId));
        }
        Long cursor = targetParentId;
        Set<Long> visited = new HashSet<>();
        while (cursor != null && cursor > ProductArchiveEnums.ROOT_PARENT_ID && visited.add(cursor)) {
            if (Objects.equals(cursor, currentId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "不能将分类移动到自身的子分类下", action, String.valueOf(currentId));
            }
            ProductSizePartCategoryEntity node = byId.get(cursor);
            cursor = node == null ? null : node.getParentId();
        }
    }

    /** 悲观锁定单条未删除分类并核对版本号。 */
    private ProductSizePartCategoryEntity lockAndCheckVersion(Long id, Integer expectedVersion, String action) {
        ProductSizePartCategoryEntity current = super.baseMapper.selectForUpdate(id);
        if (current == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "尺寸部位分类不存在", action, String.valueOf(id));
        }
        if (!Objects.equals(current.getVersion(), expectedVersion)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位分类数据已变更，请刷新后重试",
                    action, String.valueOf(id));
        }
        return current;
    }

    /** 判断当前账号是否拥有指定操作权限（超级管理员返回 true）。 */
    private boolean hasOperationPermission(String permission) {
        RequestUser currentUser = RequestUtil.getRequestUser();
        if (currentUser != null && Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
            return true;
        }
        UserPermission userPermission = RequestUtil.getUserPermission();
        return userPermission != null
                && userPermission.getPermissionList() != null
                && userPermission.getPermissionList().contains(permission);
    }

    /** 校验组合操作所需的额外功能权限。 */
    private void requireOperationPermission(String permission, String message) {
        if (!hasOperationPermission(permission)) {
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

    /** 在事务提交后发布尺寸部位分类数据变更审计事件（105）。 */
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
                DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_CATEGORY_VALUE,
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
