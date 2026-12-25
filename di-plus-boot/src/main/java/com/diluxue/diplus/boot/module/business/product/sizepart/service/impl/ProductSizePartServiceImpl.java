package com.diluxue.diplus.boot.module.business.product.sizepart.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.size.dao.ProductSizeDao;
import com.diluxue.diplus.boot.module.business.product.size.domain.entity.ProductSizeEntity;
import com.diluxue.diplus.boot.module.business.product.sizegroup.dao.ProductSizeGroupDao;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.entity.ProductSizeGroupEntity;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartCategoryDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartValueDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.bo.ProductSizePartPreparedBO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartActionDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartBatchRowDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartBatchSaveDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.query.ProductSizePartQueryDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartEntity;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartValueEntity;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartCategoryVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartExcelVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartLogVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartMatrixVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartValueItemVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartCategoryService;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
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
 * 尺寸部位档案核心业务服务实现。
 *
 * <p>负责汇总分页、单分类动态尺码矩阵加载、整分类原子保存（逐行按 {@code submittedFields} 与字段改权合并并复用统一内部删除逻辑）、
 * 分类内相邻调序、精准二次鉴权批量启停、跨分类移动（源/目标异组且含非空尺码明细时按 D01 校验 {@code sizeValues} 修改权后清空）、
 * 受保护测量图/示意图流式鉴权读取、13 列同步仅新增导入落库、固定列 + 已鉴权动态尺码列导出、下拉选项及变更记录查询。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductSizePartServiceImpl extends ServiceImpl<ProductSizePartDao, ProductSizePartEntity>
        implements ProductSizePartService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 日志归属业务名称常量。 */
    private static final String BIZ_NAME = "尺寸部位档案";

    /** 来源模块操作权：尺码组与尺码查询。 */
    private static final String PERM_SIZE_GROUP_QUERY = "product:sizeGroup:query";

    /** 跨资源标识：系统用户。 */
    private static final String RESOURCE_SYSTEM_USER = "systemUser";

    /** 跨资源标识：尺码。 */
    private static final String RESOURCE_SIZE = "productSize";

    /** 字段标识常量集合。 */
    private static final String FIELD_REAL_NAME = "realName";
    private static final String FIELD_CATEGORY_ID = "categoryId";
    private static final String FIELD_CODE = "code";
    private static final String FIELD_NAME = "name";
    private static final String FIELD_UNIT = "unit";
    private static final String FIELD_MEASURE_METHOD = "measureMethod";
    private static final String FIELD_POSITIVE_ERROR = "positiveError";
    private static final String FIELD_NEGATIVE_ERROR = "negativeError";
    private static final String FIELD_ERROR_TEXT = "errorText";
    private static final String FIELD_PERMISSIBLE_TOLERANCE = "permissibleTolerance";
    private static final String FIELD_PRE_SKIP_RULE = "preSkipRule";
    private static final String FIELD_NEXT_SKIP_RULE = "nextSkipRule";
    private static final String FIELD_LOCATION_REMARK = "locationRemark";
    private static final String FIELD_MEASURE_IMAGE_FILE_ID = "measureImageFileId";
    private static final String FIELD_STATUS = "status";
    private static final String FIELD_SORT_ORDER = "sortOrder";
    private static final String FIELD_SIZE_VALUES = "sizeValues";
    private static final String FIELD_BASE_SIZE_ID = "baseSizeId";
    private static final String FIELD_DETAIL_SKIP_FLAG = "detailSkipFlag";
    private static final String FIELD_FRONT_IMAGE_FILE_ID = "frontImageFileId";
    private static final String FIELD_BACK_IMAGE_FILE_ID = "backImageFileId";

    /** 表头空白或非法筛选项的无命中哨兵值。 */
    static final String HEADER_NO_MATCH = "__NO_MATCH__";

    /** 安全内联预览媒体类型白名单（防止 HTML/SVG 等可执行脚本内联渲染）。 */
    private static final Map<String, String> SAFE_INLINE_MEDIA_TYPES = Map.of(
            "png", MediaType.IMAGE_PNG_VALUE,
            "jpg", MediaType.IMAGE_JPEG_VALUE,
            "jpeg", MediaType.IMAGE_JPEG_VALUE,
            "gif", MediaType.IMAGE_GIF_VALUE,
            "webp", "image/webp",
            "bmp", "image/bmp",
            "pdf", MediaType.APPLICATION_PDF_VALUE
    );

    private final FieldAccess fieldAccess;
    private final BizNoUtil bizNoUtil;
    private final UserService userService;
    private final DataScopeOperations dataScopeOperations;
    private final ProductSizePartCategoryService productSizePartCategoryService;
    private final ProductSizePartCategoryDao productSizePartCategoryDao;
    private final ProductSizePartValueDao productSizePartValueDao;
    private final ProductSizeGroupDao productSizeGroupDao;
    private final ProductSizeDao productSizeDao;
    private final FileDao fileDao;
    private final IFileStorageService fileStorageService;
    private final DataChangeLogDao dataChangeLogDao;
    private final AuditEventPublisher auditEventPublisher;

    /**
     * 汇总分页查询尺寸部位档案（未选定具体分类时浏览全部分类汇总列表）。
     *
     * <p>执行流程：步骤一 -> 克隆并校验静态表头筛选排序白名单及跨资源分类名称查看权 ->
     * 步骤二 -> 执行汇总分页 SQL（默认按 category_id ASC, sort_order ASC, create_time DESC, id DESC） ->
     * 步骤三 -> 批量填充审计人姓名与测量图轻量元数据后返回。</p>
     *
     * @param query 分页与筛选参数
     * @return 尺寸部位分页视图结果
     */
    @Override
    public PageResult<ProductSizePartVO> queryPage(ProductSizePartQueryDTO query) {
        ProductSizePartQueryDTO safeQuery = prepareSafeQuery(query);
        log.info("{} - 汇总分页查询尺寸部位, pageNum: {}", BIZ_NAME, safeQuery.getPageNum());
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        safeQuery.prepareFilters(pageFields, "productSizePart", query==null ? null : query.getExtensionFilter());
        List<ProductSizePartVO> rows = super.baseMapper.queryPage(page, safeQuery);
        userService.fillAuditNames(rows, ProductArchiveEnums.RESOURCE_SIZE_PART, false);
        fillMeasureImageMetadata(rows);
        return PageUtil.convert2PageResult(page, rows);
    }

    /**
     * 查询单分类动态尺码矩阵（返回分类配置 + 有序启用尺码列 + 尺寸部位行及尺码明细）。
     *
     * <p>执行流程：步骤一 -> 校验 categoryId 必填且合法，加载分类详情（含尺码组、基码与正背面图） ->
     * 步骤二 -> 若分类绑定尺码组且操作者有来源查权与范围，按排序号升序加载启用尺码列 ->
     * 步骤三 -> 按分类内默认序查询尺寸部位行，填充审计人姓名、测量图元数据与已授权的 sizeValues 列表后返回。</p>
     *
     * @param categoryId 所属尺寸部位分类 ID
     * @param query      可选筛选参数
     * @return 单分类动态尺码矩阵视图
     */
    @Override
    public ProductSizePartMatrixVO queryMatrix(Long categoryId, ProductSizePartQueryDTO query) {
        if (categoryId == null || categoryId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "请先选择具体的尺寸部位分类", "查询尺寸部位矩阵", String.valueOf(categoryId));
        }
        log.info("{} - 查询单分类尺寸部位矩阵, categoryId: {}", BIZ_NAME, categoryId);
        // 复用分类详情服务获取受控的分类配置、尺码组名、基码名及正背面图元数据
        ProductSizePartCategoryVO category = productSizePartCategoryService.queryDetail(categoryId);

        // 查询所属尺码组下的有序启用尺码列（核验来源查询权与数据范围）
        List<ProductSizeEntity> visibleSizes = loadVisibleEnabledSizes(category.getSizeGroupId());
        List<ProductSizePartMatrixVO.SizeColumnVO> sizeColumns = new ArrayList<>(visibleSizes.size());
        for (ProductSizeEntity size : visibleSizes) {
            ProductSizePartMatrixVO.SizeColumnVO col = new ProductSizePartMatrixVO.SizeColumnVO();
            col.setSizeId(size.getId());
            col.setCode(size.getCode());
            col.setName(size.getName());
            col.setSortOrder(size.getSortOrder());
            sizeColumns.add(col);
        }

        ProductSizePartQueryDTO safeQuery = prepareSafeQuery(query);
        List<ProductSizePartVO> rows = super.baseMapper.queryMatrixRows(categoryId, safeQuery);
        userService.fillAuditNames(rows, ProductArchiveEnums.RESOURCE_SIZE_PART, false);
        fillMeasureImageMetadata(rows);
        fillSizeValues(rows, visibleSizes);

        ProductSizePartMatrixVO matrix = new ProductSizePartMatrixVO();
        matrix.setCategory(category);
        matrix.setSizes(sizeColumns);
        matrix.setRows(rows);
        return matrix;
    }

    /**
     * 整分类矩阵单事务原子保存（分类基码/跳码配置 + 部位新增/修改/删除 + 尺码明细）。
     *
     * <p>执行流程：步骤一 -> 悲观锁定目标分类并校验存在性与 categoryVersion ->
     * 步骤二 -> 核验顶层分类配置变更权限与基码归属，核验新增/修改/删除所需操作权 ->
     * 步骤三 -> 校验 deleteItems 与修改行均无重复、互不重叠、全部归属当前分类且版本号匹配 ->
     * 步骤四 -> 先调用 deleteInternal 级联软删待删行释放同分类编码，再逐行按 submittedFields 与字段改权合并并校验编码唯一、测量图防盗绑与尺码值合法 ->
     * 步骤五 -> 单事务落库分类配置、新增/修改部位与尺码明细，投递提交后变更审计事件。</p>
     *
     * @param input 整分类批量保存请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveBatch(ProductSizePartBatchSaveDTO input) {
        Long categoryId = input.getCategoryId();
        log.info("{} - 整分类原子保存尺寸部位开始, categoryId: {}", BIZ_NAME, categoryId);

        // 1. 悲观锁定当前分类并核验版本
        ProductSizePartCategoryEntity category = productSizePartCategoryDao.selectForUpdate(categoryId);
        if (category == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "尺寸部位分类不存在", "整分类保存", String.valueOf(categoryId));
        }
        if (!Objects.equals(category.getVersion(), input.getCategoryVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位分类数据已变更，请刷新后重试",
                    "整分类保存", String.valueOf(categoryId));
        }

        // 2. 合并顶层分类扩展配置（baseSizeId、detailSkipFlag），仅当提交且有权修改且值变化时更新分类
        boolean updateBaseSize = false;
        Long nextBaseSizeId = category.getBaseSizeId();
        if (input.isSubmitted(FIELD_BASE_SIZE_ID)
                && fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, FIELD_BASE_SIZE_ID)) {
            if (!Objects.equals(category.getBaseSizeId(), input.getBaseSizeId())) {
                requireOperationPermission(ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_UPDATE,
                        "缺少尺寸部位分类编辑权限，无法修改基准尺码");
                if (input.getBaseSizeId() != null) {
                    if (category.getSizeGroupId() == null) {
                        throw businessError(UserErrorCode.PARAM_ERROR, "当前分类未绑定尺码组，无法设置基准尺码",
                                "整分类保存", String.valueOf(categoryId));
                    }
                    verifyEnabledBaseSize(category.getSizeGroupId(), input.getBaseSizeId(), "整分类保存");
                }
                nextBaseSizeId = input.getBaseSizeId();
                updateBaseSize = true;
            }
        }
        boolean updateDetailSkip = false;
        Integer nextDetailSkipFlag = category.getDetailSkipFlag();
        if (input.isSubmitted(FIELD_DETAIL_SKIP_FLAG)
                && fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, FIELD_DETAIL_SKIP_FLAG)) {
            Integer targetFlag = input.getDetailSkipFlag() == null ? ProductArchiveEnums.FLAG_NO : input.getDetailSkipFlag();
            if (!Objects.equals(category.getDetailSkipFlag(), targetFlag)) {
                requireOperationPermission(ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_UPDATE,
                        "缺少尺寸部位分类编辑权限，无法修改明细跳码开关");
                nextDetailSkipFlag = targetFlag;
                updateDetailSkip = true;
            }
        }

        List<ProductSizePartBatchRowDTO> rows = input.getRows() == null ? List.of() : input.getRows();
        List<ProductSizePartActionDTO.Item> deleteItems = input.getDeleteItems() == null ? List.of() : input.getDeleteItems();

        // 3. 分类统计新增、修改与删除动作，分别校验操作权限
        List<ProductSizePartBatchRowDTO> createRows = new ArrayList<>();
        List<ProductSizePartBatchRowDTO> updateRows = new ArrayList<>();
        for (ProductSizePartBatchRowDTO row : rows) {
            if (row.getId() == null) {
                createRows.add(row);
            } else {
                updateRows.add(row);
            }
        }
        if (!deleteItems.isEmpty()) {
            requireOperationPermission(ProductArchiveEnums.PERM_SIZE_PART_DELETE, "缺少尺寸部位删除权限");
        }
        if (!createRows.isEmpty()) {
            requireOperationPermission(ProductArchiveEnums.PERM_SIZE_PART_CREATE, "缺少尺寸部位新建权限");
        }
        if (!updateRows.isEmpty()) {
            requireOperationPermission(ProductArchiveEnums.PERM_SIZE_PART_UPDATE, "缺少尺寸部位编辑权限");
        }

        // 4. 校验待删与待改主键集合无重复且互不重叠
        Set<Long> deleteIdSet = new HashSet<>();
        for (ProductSizePartActionDTO.Item item : deleteItems) {
            if (!deleteIdSet.add(item.getId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "待删除列表中存在重复尺寸部位",
                        "整分类保存", String.valueOf(item.getId()));
            }
        }
        Map<Long, ProductSizePartBatchRowDTO> updateRowById = new LinkedHashMap<>();
        for (ProductSizePartBatchRowDTO row : updateRows) {
            if (row.getVersion() == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "编辑尺寸部位行必须携带版本号",
                        "整分类保存", String.valueOf(row.getId()));
            }
            if (deleteIdSet.contains(row.getId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "同一尺寸部位不能同时提交修改与删除",
                        "整分类保存", String.valueOf(row.getId()));
            }
            if (updateRowById.putIfAbsent(row.getId(), row) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "保存列表中存在重复尺寸部位 ID",
                        "整分类保存", String.valueOf(row.getId()));
            }
        }

        // 5. 按主键升序锁全部修改行，核验存在、归属当前分类（防跨分类篡改）与版本一致
        Map<Long, ProductSizePartEntity> lockedUpdateById = new HashMap<>();
        if (!updateRowById.isEmpty()) {
            List<Long> sortedUpdateIds = updateRowById.keySet().stream().sorted().toList();
            List<ProductSizePartEntity> lockedUpdates = super.baseMapper.selectByIdsForUpdate(sortedUpdateIds);
            if (lockedUpdates.size() != sortedUpdateIds.size()) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的尺寸部位，请刷新后重试",
                        "整分类保存", String.valueOf(categoryId));
            }
            for (ProductSizePartEntity locked : lockedUpdates) {
                if (!Objects.equals(locked.getCategoryId(), categoryId)) {
                    throw businessError(UserErrorCode.NO_PERMISSION, "禁止在当前分类下修改其他分类的尺寸部位",
                            "整分类保存", String.valueOf(locked.getId()));
                }
                ProductSizePartBatchRowDTO row = updateRowById.get(locked.getId());
                if (!Objects.equals(locked.getVersion(), row.getVersion())) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位数据已变更，请刷新后重试",
                            "整分类保存", String.valueOf(locked.getId()));
                }
                lockedUpdateById.put(locked.getId(), locked);
            }
        }

        // 6. 先执行统一内部删除逻辑（校验归属与版本并级联软删尺码明细，释放同分类编码）
        if (!deleteItems.isEmpty()) {
            deleteInternal(categoryId, deleteItems, "整分类保存删除");
        }

        // 7. 预读本分类所绑尺码组下当前用户可见且启用态的尺码主键集合（用于校验 sizeValues 归属并保护历史停用/越界明细）
        Set<Long> allowedSizeIds = loadVisibleEnabledSizes(category.getSizeGroupId()).stream()
                .map(ProductSizeEntity::getId)
                .collect(Collectors.toSet());

        // 8. 统计字段修改权快照与自动发号需求
        boolean canEditCode = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_CODE);
        boolean canEditName = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_NAME);
        boolean canEditUnit = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_UNIT);
        boolean canEditMeasureMethod = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_MEASURE_METHOD);
        boolean canEditPosErr = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_POSITIVE_ERROR);
        boolean canEditNegErr = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_NEGATIVE_ERROR);
        boolean canEditErrText = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_ERROR_TEXT);
        boolean canEditTolerance = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_PERMISSIBLE_TOLERANCE);
        boolean canEditPreSkip = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_PRE_SKIP_RULE);
        boolean canEditNextSkip = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_NEXT_SKIP_RULE);
        boolean canEditLocRemark = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_LOCATION_REMARK);
        boolean canEditMeasureImg = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_MEASURE_IMAGE_FILE_ID);
        boolean canEditStatus = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_STATUS);
        boolean canEditSortOrder = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_SORT_ORDER);
        boolean canEditSizeValues = fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_SIZE_VALUES);

        int autoCodeCount = 0;
        for (ProductSizePartBatchRowDTO row : createRows) {
            if (!canEditName) {
                throw businessError(UserErrorCode.NO_PERMISSION, "缺少尺寸部位名称修改权限，无法新增尺寸部位",
                        "整分类保存", String.valueOf(categoryId));
            }
            String submittedCode = (row.isSubmitted(FIELD_CODE) && canEditCode) ? StringUtils.stripToNull(row.getCode()) : null;
            if (submittedCode == null) {
                autoCodeCount++;
            }
        }
        List<String> autoCodes = autoCodeCount > 0
                ? new ArrayList<>(bizNoUtil.generateOrderNos(BizOrderTypeEnum.PRODUCT_SIZE_PART, autoCodeCount))
                : List.of();
        int autoCodeCursor = 0;

        Integer currentMaxSort = super.baseMapper.selectMaxSortOrder(categoryId);
        int nextDefaultSort = (currentMaxSort == null ? 0 : currentMaxSort) + 1;

        // 用于批内编码查重、测量图防批内重复绑定
        Set<String> batchCodes = new HashSet<>();
        Set<Long> batchUsedFileIds = new HashSet<>();
        List<Long> excludeFromDbCodeCheck = new ArrayList<>(lockedUpdateById.keySet());
        excludeFromDbCodeCheck.addAll(deleteIdSet);

        // 9. 预构造待插入与待更新记录并完成全部业务校验
        List<ProductSizePartEntity> toInsertEntities = new ArrayList<>(createRows.size());
        List<List<ProductSizePartBatchRowDTO.SizeValueInput>> toInsertValues = new ArrayList<>(createRows.size());

        for (ProductSizePartBatchRowDTO row : createRows) {
            String name = row.isSubmitted(FIELD_NAME) ? StringUtils.stripToNull(row.getName()) : null;
            if (name == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "新增尺寸部位名称不能为空", "整分类保存", String.valueOf(categoryId));
            }
            String submittedCode = (row.isSubmitted(FIELD_CODE) && canEditCode) ? StringUtils.stripToNull(row.getCode()) : null;
            boolean autoCode = submittedCode == null;
            String finalCode = autoCode ? autoCodes.get(autoCodeCursor++) : submittedCode;

            if (!batchCodes.add(finalCode)) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "同一分类内存在重复部位编码：" + finalCode,
                        "整分类保存", finalCode);
            }
            if (!autoCode && super.baseMapper.existsCodeInCategory(categoryId, finalCode, excludeFromDbCodeCheck)) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "分类内已存在相同部位编码：" + finalCode,
                        "整分类保存", finalCode);
            }

            Long measureImgId = (row.isSubmitted(FIELD_MEASURE_IMAGE_FILE_ID) && canEditMeasureImg)
                    ? row.getMeasureImageFileId() : null;
            if (measureImgId != null) {
                if (!batchUsedFileIds.add(measureImgId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "同一测量图不能同时绑定多条尺寸部位",
                            "整分类保存", String.valueOf(measureImgId));
                }
                verifyNewMeasureImageBinding(measureImgId, null, "整分类保存");
            }

            List<ProductSizePartBatchRowDTO.SizeValueInput> validValues = List.of();
            if (row.isSubmitted(FIELD_SIZE_VALUES) && canEditSizeValues) {
                validValues = validateSizeValueInputs(row.getSizeValues(), category.getSizeGroupId(), allowedSizeIds, "整分类保存");
            }

            String unit = (row.isSubmitted(FIELD_UNIT) && canEditUnit)
                    ? StringUtils.defaultIfBlank(StringUtils.stripToNull(row.getUnit()), ProductArchiveEnums.DEFAULT_SIZE_PART_UNIT)
                    : ProductArchiveEnums.DEFAULT_SIZE_PART_UNIT;
            Integer status = (row.isSubmitted(FIELD_STATUS) && canEditStatus && row.getStatus() != null)
                    ? row.getStatus()
                    : ProductArchiveEnums.EnableStatus.ENABLED.getValue();
            Integer sortOrder = (row.isSubmitted(FIELD_SORT_ORDER) && canEditSortOrder && row.getSortOrder() != null)
                    ? row.getSortOrder()
                    : nextDefaultSort++;

            ProductSizePartEntity entity = new ProductSizePartEntity();
            entity.setCategoryId(categoryId);
            entity.setCode(finalCode);
            entity.setAutoCode(autoCode ? ProductArchiveEnums.FLAG_YES : ProductArchiveEnums.FLAG_NO);
            entity.setName(name);
            entity.setUnit(unit);
            entity.setMeasureMethod((row.isSubmitted(FIELD_MEASURE_METHOD) && canEditMeasureMethod)
                    ? normalizeOptionalText(row.getMeasureMethod()) : "");
            entity.setPositiveError((row.isSubmitted(FIELD_POSITIVE_ERROR) && canEditPosErr)
                    ? row.getPositiveError() : null);
            entity.setNegativeError((row.isSubmitted(FIELD_NEGATIVE_ERROR) && canEditNegErr)
                    ? row.getNegativeError() : null);
            entity.setErrorText((row.isSubmitted(FIELD_ERROR_TEXT) && canEditErrText)
                    ? normalizeOptionalText(row.getErrorText()) : "");
            entity.setPermissibleTolerance((row.isSubmitted(FIELD_PERMISSIBLE_TOLERANCE) && canEditTolerance)
                    ? normalizeOptionalText(row.getPermissibleTolerance()) : "");
            entity.setPreSkipRule((row.isSubmitted(FIELD_PRE_SKIP_RULE) && canEditPreSkip)
                    ? row.getPreSkipRule() : null);
            entity.setNextSkipRule((row.isSubmitted(FIELD_NEXT_SKIP_RULE) && canEditNextSkip)
                    ? row.getNextSkipRule() : null);
            entity.setLocationRemark((row.isSubmitted(FIELD_LOCATION_REMARK) && canEditLocRemark)
                    ? normalizeOptionalText(row.getLocationRemark()) : "");
            entity.setMeasureImageFileId(measureImgId);
            entity.setStatus(status);
            entity.setSortOrder(sortOrder);
            entity.setVersion(0);
            entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

            toInsertEntities.add(entity);
            toInsertValues.add(validValues);
        }

        // 10. 逐行校验修改行（按 submittedFields 与 canEdit 严格合并原值）
        List<ProductSizePartEntity> updatedCurrents = new ArrayList<>();
        List<LambdaUpdateWrapper<ProductSizePartEntity>> updateWrappers = new ArrayList<>();
        Map<Long, List<ProductSizePartBatchRowDTO.SizeValueInput>> toSyncValuesByPartId = new LinkedHashMap<>();

        for (ProductSizePartBatchRowDTO row : updateRows) {
            ProductSizePartEntity current = lockedUpdateById.get(row.getId());
            String nextCode = (row.isSubmitted(FIELD_CODE) && canEditCode)
                    ? StringUtils.stripToNull(row.getCode())
                    : current.getCode();
            if (nextCode == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "尺寸部位编码不能为空",
                        "整分类保存", String.valueOf(current.getId()));
            }
            if (Objects.equals(current.getAutoCode(), ProductArchiveEnums.FLAG_YES)
                    && !Objects.equals(current.getCode(), nextCode)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "系统自动生成的编码不可修改",
                        "整分类保存", String.valueOf(current.getId()));
            }
            if (!batchCodes.add(nextCode)) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "同一分类内存在重复部位编码：" + nextCode,
                        "整分类保存", nextCode);
            }
            if (!Objects.equals(current.getCode(), nextCode)
                    && super.baseMapper.existsCodeInCategory(categoryId, nextCode, excludeFromDbCodeCheck)) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "分类内已存在相同部位编码：" + nextCode,
                        "整分类保存", nextCode);
            }

            String nextName = (row.isSubmitted(FIELD_NAME) && canEditName)
                    ? StringUtils.stripToNull(row.getName())
                    : current.getName();
            if (nextName == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "尺寸部位名称不能为空",
                        "整分类保存", String.valueOf(current.getId()));
            }
            String nextUnit = (row.isSubmitted(FIELD_UNIT) && canEditUnit)
                    ? StringUtils.defaultIfBlank(StringUtils.stripToNull(row.getUnit()), ProductArchiveEnums.DEFAULT_SIZE_PART_UNIT)
                    : current.getUnit();
            String nextMeasureMethod = (row.isSubmitted(FIELD_MEASURE_METHOD) && canEditMeasureMethod)
                    ? normalizeOptionalText(row.getMeasureMethod())
                    : current.getMeasureMethod();
            BigDecimal nextPosErr = (row.isSubmitted(FIELD_POSITIVE_ERROR) && canEditPosErr)
                    ? row.getPositiveError()
                    : current.getPositiveError();
            BigDecimal nextNegErr = (row.isSubmitted(FIELD_NEGATIVE_ERROR) && canEditNegErr)
                    ? row.getNegativeError()
                    : current.getNegativeError();
            String nextErrText = (row.isSubmitted(FIELD_ERROR_TEXT) && canEditErrText)
                    ? normalizeOptionalText(row.getErrorText())
                    : current.getErrorText();
            String nextTolerance = (row.isSubmitted(FIELD_PERMISSIBLE_TOLERANCE) && canEditTolerance)
                    ? normalizeOptionalText(row.getPermissibleTolerance())
                    : current.getPermissibleTolerance();
            BigDecimal nextPreSkip = (row.isSubmitted(FIELD_PRE_SKIP_RULE) && canEditPreSkip)
                    ? row.getPreSkipRule()
                    : current.getPreSkipRule();
            BigDecimal nextNextSkip = (row.isSubmitted(FIELD_NEXT_SKIP_RULE) && canEditNextSkip)
                    ? row.getNextSkipRule()
                    : current.getNextSkipRule();
            String nextLocRemark = (row.isSubmitted(FIELD_LOCATION_REMARK) && canEditLocRemark)
                    ? normalizeOptionalText(row.getLocationRemark())
                    : current.getLocationRemark();
            Long nextMeasureImg = (row.isSubmitted(FIELD_MEASURE_IMAGE_FILE_ID) && canEditMeasureImg)
                    ? row.getMeasureImageFileId()
                    : current.getMeasureImageFileId();
            if (nextMeasureImg != null) {
                if (!batchUsedFileIds.add(nextMeasureImg)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "同一测量图不能同时绑定多条尺寸部位",
                            "整分类保存", String.valueOf(nextMeasureImg));
                }
                if (!Objects.equals(current.getMeasureImageFileId(), nextMeasureImg)) {
                    verifyNewMeasureImageBinding(nextMeasureImg, current.getId(), "整分类保存");
                }
            }
            Integer nextStatus = (row.isSubmitted(FIELD_STATUS) && canEditStatus && row.getStatus() != null)
                    ? row.getStatus()
                    : current.getStatus();
            Integer nextSortOrder = (row.isSubmitted(FIELD_SORT_ORDER) && canEditSortOrder && row.getSortOrder() != null)
                    ? row.getSortOrder()
                    : current.getSortOrder();

            if (row.isSubmitted(FIELD_SIZE_VALUES) && canEditSizeValues) {
                List<ProductSizePartBatchRowDTO.SizeValueInput> validValues = validateSizeValueInputs(
                        row.getSizeValues(), category.getSizeGroupId(), allowedSizeIds, "整分类保存");
                toSyncValuesByPartId.put(current.getId(), validValues);
            }

            LambdaUpdateWrapper<ProductSizePartEntity> wrapper = Wrappers.lambdaUpdate(ProductSizePartEntity.class)
                    .eq(ProductSizePartEntity::getId, current.getId());
            wrapper.set(!Objects.equals(current.getCode(), nextCode), ProductSizePartEntity::getCode, nextCode);
            wrapper.set(!Objects.equals(current.getName(), nextName), ProductSizePartEntity::getName, nextName);
            wrapper.set(!Objects.equals(current.getUnit(), nextUnit), ProductSizePartEntity::getUnit, nextUnit);
            wrapper.set(!Objects.equals(current.getMeasureMethod(), nextMeasureMethod), ProductSizePartEntity::getMeasureMethod, nextMeasureMethod);
            wrapper.set(!equalsDecimal(current.getPositiveError(), nextPosErr), ProductSizePartEntity::getPositiveError, nextPosErr);
            wrapper.set(!equalsDecimal(current.getNegativeError(), nextNegErr), ProductSizePartEntity::getNegativeError, nextNegErr);
            wrapper.set(!Objects.equals(current.getErrorText(), nextErrText), ProductSizePartEntity::getErrorText, nextErrText);
            wrapper.set(!Objects.equals(current.getPermissibleTolerance(), nextTolerance), ProductSizePartEntity::getPermissibleTolerance, nextTolerance);
            wrapper.set(!equalsDecimal(current.getPreSkipRule(), nextPreSkip), ProductSizePartEntity::getPreSkipRule, nextPreSkip);
            wrapper.set(!equalsDecimal(current.getNextSkipRule(), nextNextSkip), ProductSizePartEntity::getNextSkipRule, nextNextSkip);
            wrapper.set(!Objects.equals(current.getLocationRemark(), nextLocRemark), ProductSizePartEntity::getLocationRemark, nextLocRemark);
            wrapper.set(!Objects.equals(current.getMeasureImageFileId(), nextMeasureImg), ProductSizePartEntity::getMeasureImageFileId, nextMeasureImg);
            wrapper.set(!Objects.equals(current.getStatus(), nextStatus), ProductSizePartEntity::getStatus, nextStatus);
            wrapper.set(!Objects.equals(current.getSortOrder(), nextSortOrder), ProductSizePartEntity::getSortOrder, nextSortOrder);

            // 已校验本分类归属和行版本；动态值、尺寸值和固定属性共享一次行版本更新。
            boolean extensionsChanged = row.getExtensions() != null
                    && pageFields.save("productSizePart", current.getId(), row.getExtensions(), false);
            if (extensionsChanged || StringUtils.isNotBlank(wrapper.getSqlSet())) {
                updatedCurrents.add(current);
                updateWrappers.add(wrapper);
            }
        }

        // 11. 复核会话并统一落库
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();

        if (updateBaseSize || updateDetailSkip) {
            LambdaUpdateWrapper<ProductSizePartCategoryEntity> catWrapper = Wrappers.lambdaUpdate(ProductSizePartCategoryEntity.class)
                    .eq(ProductSizePartCategoryEntity::getId, category.getId());
            catWrapper.set(updateBaseSize, ProductSizePartCategoryEntity::getBaseSizeId, nextBaseSizeId);
            catWrapper.set(updateDetailSkip, ProductSizePartCategoryEntity::getDetailSkipFlag, nextDetailSkipFlag);
            ProductSizePartCategoryEntity catPatch = new ProductSizePartCategoryEntity();
            catPatch.setVersion(category.getVersion());
            if (!productSizePartCategoryService.update(catPatch, catWrapper)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位分类数据已变更，请刷新后重试",
                        "整分类保存", String.valueOf(categoryId));
            }
            List<AuditFieldChange> catChanges = new ArrayList<>();
            if (updateBaseSize) {
                catChanges.add(AuditFieldChange.builder().field(FIELD_BASE_SIZE_ID).label("基准尺码")
                        .before(String.valueOf(category.getBaseSizeId())).after(String.valueOf(nextBaseSizeId)).build());
            }
            if (updateDetailSkip) {
                catChanges.add(AuditFieldChange.builder().field(FIELD_DETAIL_SKIP_FLAG).label("是否明细跳码")
                        .before(String.valueOf(category.getDetailSkipFlag())).after(String.valueOf(nextDetailSkipFlag)).build());
            }
            publishAuditEventAfterCommit(DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_CATEGORY_VALUE,
                    category.getId(), DataChangeLogActionEnum.UPDATE, "保存尺寸部位矩阵配置", catChanges);
        }

        try {
            for (int i = 0; i < toInsertEntities.size(); i++) {
                ProductSizePartEntity entity = toInsertEntities.get(i);
                super.save(entity);
                var dynamicValues=createRows.get(i).getExtensions();
                pageFields.save("productSizePart",entity.getId(),dynamicValues,true);
                List<ProductSizePartBatchRowDTO.SizeValueInput> vals = toInsertValues.get(i);
                insertSizeValues(entity.getId(), vals);
                publishAuditEventAfterCommit(DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_VALUE,
                        entity.getId(), DataChangeLogActionEnum.INSERT, "新建尺寸部位档案", List.of());
            }
            for (int i = 0; i < updatedCurrents.size(); i++) {
                ProductSizePartEntity current = updatedCurrents.get(i);
                ProductSizePartEntity patch = new ProductSizePartEntity();
                patch.setVersion(current.getVersion());
                if (!super.update(patch, updateWrappers.get(i))) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位数据已变更，请刷新后重试",
                            "整分类保存", String.valueOf(current.getId()));
                }
                publishAuditEventAfterCommit(DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_VALUE,
                        current.getId(), DataChangeLogActionEnum.UPDATE, "编辑尺寸部位档案", List.of());
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "同一分类内尺寸部位编码重复", "整分类保存", String.valueOf(categoryId));
        }

        // 同步修改行的尺码明细（按可见启用 sizeId 原地更新/新增/软删，仅改明细时递增主表乐观锁版本）
        if (!toSyncValuesByPartId.isEmpty()) {
            Set<Long> updatedIdsAlreadyAudited = updatedCurrents.stream()
                    .map(ProductSizePartEntity::getId)
                    .collect(Collectors.toSet());
            for (Map.Entry<Long, List<ProductSizePartBatchRowDTO.SizeValueInput>> entry : toSyncValuesByPartId.entrySet()) {
                boolean valueChanged = syncSizeValuesForPart(entry.getKey(), entry.getValue(), allowedSizeIds, operatorId, now);
                if (valueChanged && !updatedIdsAlreadyAudited.contains(entry.getKey())) {
                    ProductSizePartEntity current = lockedUpdateById.get(entry.getKey());
                    int expectedVersion = current.getVersion() == null ? 0 : current.getVersion();
                    int affected = super.baseMapper.update(null, Wrappers.lambdaUpdate(ProductSizePartEntity.class)
                            .eq(ProductSizePartEntity::getId, current.getId())
                            .eq(ProductSizePartEntity::getVersion, expectedVersion)
                            .set(ProductSizePartEntity::getVersion, expectedVersion + 1)
                            .set(ProductSizePartEntity::getUpdateBy, operatorId)
                            .set(ProductSizePartEntity::getUpdateTime, now));
                    if (affected != 1) {
                        throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位数据已变更，请刷新后重试",
                                "整分类保存", String.valueOf(current.getId()));
                    }
                    publishAuditEventAfterCommit(DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_VALUE,
                            entry.getKey(), DataChangeLogActionEnum.UPDATE, "编辑尺寸部位尺码明细",
                            List.of(AuditFieldChange.builder().field(FIELD_SIZE_VALUES).label("尺码明细")
                                    .before("原明细").after("已更新").build()));
                }
            }
        }
        log.info("{} - 整分类原子保存尺寸部位成功, categoryId: {}", BIZ_NAME, categoryId);
    }

    /**
     * 同分类内上移或下移调整尺寸部位排序号。
     *
     * <p>执行流程：步骤一 -> 校验 sortOrder 修改权与方向合法性 ->
     * 步骤二 -> 悲观锁定目标部位校验版本，并按默认序锁定同分类全部部位核验相邻边界 ->
     * 步骤三 -> 交换相邻行并在撞号时仅重排最小连续行段，带版本更新并投递提交后审计事件。</p>
     *
     * @param input 调序请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sort(ProductSizePartOrderMoveDTO input) {
        fieldAccess.requireEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_SORT_ORDER);
        String direction = StringUtils.trimToEmpty(input.getDirection());
        boolean moveUp = ProductArchiveEnums.DIRECTION_UP.equals(direction);
        boolean moveDown = ProductArchiveEnums.DIRECTION_DOWN.equals(direction);
        if (!moveUp && !moveDown) {
            throw businessError(UserErrorCode.PARAM_ERROR, "移动方向仅支持 UP 或 DOWN", "调整排序", direction);
        }

        log.info("{} - 同分类调整尺寸部位排序开始, sizePartId: {}", BIZ_NAME, input.getId());
        ProductSizePartEntity target = super.baseMapper.selectForUpdate(input.getId());
        if (target == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "尺寸部位不存在", "调整排序", String.valueOf(input.getId()));
        }
        if (!Objects.equals(target.getVersion(), input.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位数据已变更，请刷新后重试",
                    "调整排序", String.valueOf(input.getId()));
        }

        List<ProductSizePartEntity> siblings = super.baseMapper.selectByCategoryForOrderMove(target.getCategoryId());
        int currentIndex = -1;
        for (int i = 0; i < siblings.size(); i++) {
            if (Objects.equals(siblings.get(i).getId(), target.getId())) {
                currentIndex = i;
                break;
            }
        }
        int first = moveUp ? currentIndex - 1 : currentIndex;
        if (currentIndex < 0 || first < 0 || first + 1 >= siblings.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, moveUp ? "已位于首位，无法上移" : "已位于末位，无法下移",
                    "调整排序", String.valueOf(input.getId()));
        }

        int low = siblings.get(first).getSortOrder() == null ? 0 : siblings.get(first).getSortOrder();
        int high = siblings.get(first + 1).getSortOrder() == null ? 0 : siblings.get(first + 1).getSortOrder();
        Collections.swap(siblings, first, first + 1);
        long previous = first == 0 ? -1L
                : (siblings.get(first - 1).getSortOrder() == null ? 0 : siblings.get(first - 1).getSortOrder());

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        String operation = moveUp ? "上移尺寸部位排序" : "下移尺寸部位排序";

        for (int i = first; i < siblings.size(); i++) {
            ProductSizePartEntity item = siblings.get(i);
            int itemSort = item.getSortOrder() == null ? 0 : item.getSortOrder();
            if (i > first + 1 && itemSort > previous) {
                break;
            }
            long nextSort = Math.max(previous + 1, i == first ? low : high);
            if (nextSort > Integer.MAX_VALUE) {
                throw businessError(UserErrorCode.PARAM_ERROR, "排序号已达上限，请先调小排序号",
                        "调整排序", String.valueOf(item.getId()));
            }
            if (itemSort != (int) nextSort) {
                int affected = super.baseMapper.updateSortOrder(item.getId(), (int) nextSort, item.getVersion(), operatorId, now);
                if (affected != 1) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位数据已变更，请刷新后重试",
                            "调整排序", String.valueOf(item.getId()));
                }
                List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                        .field(FIELD_SORT_ORDER)
                        .label("排序号")
                        .before(String.valueOf(itemSort))
                        .after(String.valueOf((int) nextSort))
                        .build());
                publishAuditEventAfterCommit(DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_VALUE,
                        item.getId(), DataChangeLogActionEnum.UPDATE, operation, changes);
            }
            previous = nextSort;
        }
        log.info("{} - 同分类调整尺寸部位排序成功, sizePartId: {}", BIZ_NAME, input.getId());
    }

    /**
     * 单条或批量启停尺寸部位（精确二次鉴权 enable/disable 与 status 修改权，前置状态不符整批拒绝）。
     *
     * <p>执行流程：步骤一 -> 按目标状态校验 enable 或 disable 操作权及 status 字段修改权 ->
     * 步骤二 -> 按主键升序锁定全部目标行，核验存在、版本一致且前置状态不等于目标状态 ->
     * 步骤三 -> 复核会话，逐条执行带前置状态与版本号的条件更新并投递提交后审计事件。</p>
     *
     * @param input 批量启停请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(ProductSizePartActionDTO.Status input) {
        Integer targetStatus = input.getStatus();
        boolean enableAction = ProductArchiveEnums.EnableStatus.ENABLED.equalsValue(targetStatus);
        requireOperationPermission(
                enableAction ? ProductArchiveEnums.PERM_SIZE_PART_ENABLE : ProductArchiveEnums.PERM_SIZE_PART_DISABLE,
                enableAction ? "缺少尺寸部位启用权限" : "缺少尺寸部位停用权限");
        fieldAccess.requireEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_STATUS);

        Map<Long, Integer> versionById = deduplicateVersionItems(input.getItems(), "批量启停");
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - 批量启停尺寸部位开始, count: {}", BIZ_NAME, sortedIds.size());

        List<ProductSizePartEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的尺寸部位，请刷新后重试",
                    "批量启停", String.valueOf(sortedIds.size()));
        }
        Map<Long, ProductSizePartEntity> byId = locked.stream()
                .collect(Collectors.toMap(ProductSizePartEntity::getId, Function.identity()));

        Integer expectedStatus = enableAction
                ? ProductArchiveEnums.EnableStatus.DISABLED.getValue()
                : ProductArchiveEnums.EnableStatus.ENABLED.getValue();
        for (Long id : sortedIds) {
            ProductSizePartEntity row = byId.get(id);
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位数据已变更，请刷新后重试",
                        "批量启停", String.valueOf(id));
            }
            if (!Objects.equals(row.getStatus(), expectedStatus)) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        enableAction ? "所选记录中存在已启用项，整批启用已拒绝" : "所选记录中存在已停用项，整批停用已拒绝",
                        "批量启停", String.valueOf(id));
            }
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        String operation = enableAction ? "启用尺寸部位档案" : "停用尺寸部位档案";
        for (Long id : sortedIds) {
            ProductSizePartEntity row = byId.get(id);
            int affected = super.baseMapper.conditionalUpdateStatus(
                    id, expectedStatus, targetStatus, row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位状态已变更，请刷新后重试",
                        "批量启停", String.valueOf(id));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field(FIELD_STATUS)
                    .label("启用状态")
                    .before(ProductArchiveEnums.EnableStatus.describe(expectedStatus))
                    .after(ProductArchiveEnums.EnableStatus.describe(targetStatus))
                    .build());
            publishAuditEventAfterCommit(DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_VALUE,
                    id, DataChangeLogActionEnum.UPDATE, operation, changes);
        }
        log.info("{} - 批量启停尺寸部位成功, count: {}", BIZ_NAME, sortedIds.size());
    }

    /**
     * 单条或批量带版本跨分类移动尺寸部位（异组且存在非空尺码明细时按 D01 校验 sizeValues 修改权后清空明细）。
     *
     * <p>执行流程：步骤一 -> 校验 categoryId 修改权 ->
     * 步骤二 -> 锁定目标分类与全部被移动尺寸部位，核验存在、版本匹配、非原分类且目标分类编码无批内/库内冲突 ->
     * 步骤三 -> 比对各源分类与目标分类尺码组；对异组移动行锁检非空尺码明细，存在则校验 sizeValues 修改权（缺权拒绝） ->
     * 步骤四 -> 复核会话，清空异组行尺码明细，带版本移动全部行至目标分类末尾并投递提交后审计事件。</p>
     *
     * @param input 跨分类移动请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void move(ProductSizePartActionDTO.Move input) {
        fieldAccess.requireEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_CATEGORY_ID);
        Map<Long, Integer> versionById = deduplicateVersionItems(input.getItems(), "跨分类移动");
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        Long targetCategoryId = input.getTargetCategoryId();
        log.info("{} - 跨分类移动尺寸部位开始, targetCategoryId: {}", BIZ_NAME, targetCategoryId);

        ProductSizePartCategoryEntity targetCategory = productSizePartCategoryDao.selectForUpdate(targetCategoryId);
        if (targetCategory == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "目标尺寸部位分类不存在",
                    "跨分类移动", String.valueOf(targetCategoryId));
        }

        List<ProductSizePartEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的尺寸部位，请刷新后重试",
                    "跨分类移动", String.valueOf(sortedIds.size()));
        }
        Map<Long, ProductSizePartEntity> byId = locked.stream()
                .collect(Collectors.toMap(ProductSizePartEntity::getId, Function.identity()));

        Set<Long> sourceCategoryIds = new LinkedHashSet<>();
        Set<String> movingCodes = new HashSet<>();
        for (Long id : sortedIds) {
            ProductSizePartEntity row = byId.get(id);
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位数据已变更，请刷新后重试",
                        "跨分类移动", String.valueOf(id));
            }
            if (Objects.equals(row.getCategoryId(), targetCategoryId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选尺寸部位已属于目标分类，无需移动",
                        "跨分类移动", String.valueOf(id));
            }
            if (!movingCodes.add(row.getCode())) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "待移动记录中存在重复编码：" + row.getCode(),
                        "跨分类移动", row.getCode());
            }
            if (super.baseMapper.existsCodeInCategory(targetCategoryId, row.getCode(), List.of())) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "目标分类中已存在相同编码：" + row.getCode(),
                        "跨分类移动", row.getCode());
            }
            sourceCategoryIds.add(row.getCategoryId());
        }

        // 加载各源分类以判定哪些行跨越了不同尺码组
        List<ProductSizePartCategoryEntity> sourceCategories = productSizePartCategoryDao.selectBatchIds(sourceCategoryIds);
        Map<Long, Long> sizeGroupByCategoryId = new HashMap<>();
        for (ProductSizePartCategoryEntity cat : sourceCategories) {
            sizeGroupByCategoryId.put(cat.getId(), cat.getSizeGroupId());
        }
        List<Long> diffGroupPartIds = new ArrayList<>();
        for (Long id : sortedIds) {
            ProductSizePartEntity row = byId.get(id);
            Long sourceGroupId = sizeGroupByCategoryId.get(row.getCategoryId());
            if (!Objects.equals(sourceGroupId, targetCategory.getSizeGroupId())) {
                diffGroupPartIds.add(id);
            }
        }

        // D01 规则：跨不同尺码组移动且存在非空尺码明细时，必须具备 sizeValues 修改权
        if (!diffGroupPartIds.isEmpty()) {
            boolean hasNonEmptyValues = productSizePartValueDao.existsNonEmptyBySizePartIdsForUpdate(diffGroupPartIds);
            if (hasNonEmptyValues) {
                fieldAccess.requireEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_SIZE_VALUES);
            }
        }

        Integer maxSort = super.baseMapper.selectMaxSortOrder(targetCategoryId);
        int nextSort = (maxSort == null ? 0 : maxSort) + 1;

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();

        if (!diffGroupPartIds.isEmpty()) {
            productSizePartValueDao.softDeleteBySizePartIds(diffGroupPartIds, operatorId, now);
        }

        for (Long id : sortedIds) {
            ProductSizePartEntity row = byId.get(id);
            int assignedSort = nextSort++;
            int affected = super.baseMapper.updateCategoryAndSortOrder(
                    id, targetCategoryId, assignedSort, row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位数据已变更，请刷新后重试",
                        "跨分类移动", String.valueOf(id));
            }
            List<AuditFieldChange> changes = List.of(
                    AuditFieldChange.builder().field(FIELD_CATEGORY_ID).label("所属分类")
                            .before(String.valueOf(row.getCategoryId())).after(String.valueOf(targetCategoryId)).build(),
                    AuditFieldChange.builder().field(FIELD_SORT_ORDER).label("排序号")
                            .before(String.valueOf(row.getSortOrder())).after(String.valueOf(assignedSort)).build()
            );
            publishAuditEventAfterCommit(DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_VALUE,
                    id, DataChangeLogActionEnum.UPDATE, "跨分类移动尺寸部位", changes);
        }
        log.info("{} - 跨分类移动尺寸部位成功, count: {}", BIZ_NAME, sortedIds.size());
    }

    /**
     * 汇总列表独立批量删除入口（与 {@link #saveBatch} 共用统一内部删除逻辑）。
     *
     * <p>执行流程：步骤一 -> 委托统一内部删除方法 deleteInternal(null, items) 完成锁行、版本核验、级联软删尺码明细及审计投递。</p>
     *
     * @param input 带版本批量定位参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ProductSizePartActionDTO input) {
        deleteInternal(null, input.getItems(), "删除尺寸部位");
    }

    /**
     * 经受保护目录、草稿上传人或分类正背面图/部位测量图字段查看权校验后流式输出文件。
     *
     * <p>执行流程：步骤一 -> 复核会话并校验文件存在、未删且严格归属 size-part/ 受保护子目录 ->
     * 步骤二 -> 联合反查尺寸部位分类正背面图与尺寸部位测量图绑定关系：未绑定草稿仅允许上传人本人读取；
     * 已绑定则校验对应操作查询权与字段查看权 ->
     * 步骤三 -> 调用 fileStorageService.openStream 安全流式写出。</p>
     *
     * @param fileId   公共文件主键 ID
     * @param download 是否以附件下载模式返回
     * @param response HTTP 响应对象
     * @throws IOException 读取存储流或写入响应失败时抛出
     */
    @Override
    public void streamFile(Long fileId, boolean download, HttpServletResponse response) throws IOException {
        if (fileId == null || fileId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "文件 ID 不合法", "读取尺寸部位文件", String.valueOf(fileId));
        }
        RequestUtil.verifyCurrentSession();
        FileEntity file = fileDao.selectById(fileId);
        if (file == null
                || DeletedEnum.DELETED.equalsValue(file.getDeleted())
                || !FileFolderTypeEnum.PRODUCT_TECH_ARCHIVE.equalsValue(file.getFolderType())
                || !FileFolderTypeEnum.isProductSizePartKey(file.getFileKey())) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "文件不存在或不属于尺寸部位目录",
                    "读取尺寸部位文件", String.valueOf(fileId));
        }

        List<ProductSizePartCategoryEntity> categoryBindings = productSizePartCategoryDao.selectByFileId(fileId);
        List<ProductSizePartEntity> partBindings = super.baseMapper.selectByFileId(fileId);

        if (categoryBindings.isEmpty() && partBindings.isEmpty()) {
            Long currentUserId = RequestUtil.getRequestUserId();
            if (currentUserId == null || !Objects.equals(file.getCreateBy(), currentUserId)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "无权访问他人上传的草稿图片",
                        "读取尺寸部位文件", String.valueOf(fileId));
            }
        } else {
            boolean allowed = false;
            if (!categoryBindings.isEmpty() && hasOperationPermission(ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_QUERY)) {
                boolean canViewFront = fieldAccess.canView(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, FIELD_FRONT_IMAGE_FILE_ID);
                boolean canViewBack = fieldAccess.canView(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, FIELD_BACK_IMAGE_FILE_ID);
                for (ProductSizePartCategoryEntity cat : categoryBindings) {
                    if ((canViewFront && Objects.equals(cat.getFrontImageFileId(), fileId))
                            || (canViewBack && Objects.equals(cat.getBackImageFileId(), fileId))) {
                        allowed = true;
                        break;
                    }
                }
            }
            if (!allowed && !partBindings.isEmpty() && hasOperationPermission(ProductArchiveEnums.PERM_SIZE_PART_QUERY)) {
                if (fieldAccess.canView(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_MEASURE_IMAGE_FILE_ID)) {
                    allowed = true;
                }
            }
            if (!allowed) {
                throw businessError(UserErrorCode.NO_PERMISSION, "当前账号无权查看该尺寸部位测量图",
                        "读取尺寸部位文件", String.valueOf(fileId));
            }
        }

        log.info("{} - 流式读取尺寸部位受保护文件, fileId: {}", BIZ_NAME, fileId);
        writeProtectedStream(file, download, response);
    }

    /**
     * 整批单事务保存 13 列同步导入准备对象（仅新增，任一失败整体回滚）。
     *
     * <p>执行流程：步骤一 -> 统计自动编码行数并批量生成 ZP 编号 ->
     * 步骤二 -> 按分类 ID 升序锁定全部涉及分类并读取各分类最大排序号 ->
     * 步骤三 -> 复核会话，逐条落库尺寸部位并投递提交后审计事件，遇唯一冲突整体回滚。</p>
     *
     * @param prepared 校验通过的导入准备对象列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<ProductSizePartPreparedBO> prepared) {
        if (prepared == null || prepared.isEmpty()) {
            return;
        }
        log.info("{} - 整批保存导入尺寸部位开始, count: {}", BIZ_NAME, prepared.size());

        int autoCodeCount = 0;
        Set<Long> categoryIds = new LinkedHashSet<>();
        for (ProductSizePartPreparedBO item : prepared) {
            if (item.isAutoCode()) {
                autoCodeCount++;
            }
            categoryIds.add(item.getCategoryId());
        }
        List<String> autoCodes = autoCodeCount > 0
                ? new ArrayList<>(bizNoUtil.generateOrderNos(BizOrderTypeEnum.PRODUCT_SIZE_PART, autoCodeCount))
                : List.of();
        int autoCodeCursor = 0;

        // 按分类 ID 升序锁定全部涉及分类并初始化各分类末尾排序号
        List<Long> sortedCategoryIds = categoryIds.stream().sorted().toList();
        Map<Long, Integer> nextSortByCategory = new HashMap<>(sortedCategoryIds.size());
        for (Long catId : sortedCategoryIds) {
            ProductSizePartCategoryEntity lockedCat = productSizePartCategoryDao.selectForUpdate(catId);
            if (lockedCat == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "导入目标尺寸部位分类已不存在，请刷新后重传",
                        "导入保存", String.valueOf(catId));
            }
            Integer maxSort = super.baseMapper.selectMaxSortOrder(catId);
            nextSortByCategory.put(catId, (maxSort == null ? 0 : maxSort) + 1);
        }

        RequestUtil.verifyCurrentSession();
        try {
            for (ProductSizePartPreparedBO item : prepared) {
                String finalCode = item.isAutoCode() ? autoCodes.get(autoCodeCursor++) : item.getCode();
                int assignedSort = nextSortByCategory.get(item.getCategoryId());
                nextSortByCategory.put(item.getCategoryId(), assignedSort + 1);

                ProductSizePartEntity entity = new ProductSizePartEntity();
                entity.setCategoryId(item.getCategoryId());
                entity.setCode(finalCode);
                entity.setAutoCode(item.isAutoCode() ? ProductArchiveEnums.FLAG_YES : ProductArchiveEnums.FLAG_NO);
                entity.setName(item.getName());
                entity.setUnit(item.getUnit());
                entity.setMeasureMethod(item.getMeasureMethod());
                entity.setPositiveError(item.getPositiveError());
                entity.setNegativeError(item.getNegativeError());
                entity.setErrorText(item.getErrorText());
                entity.setPermissibleTolerance(item.getPermissibleTolerance());
                entity.setPreSkipRule(item.getPreSkipRule());
                entity.setNextSkipRule(item.getNextSkipRule());
                entity.setLocationRemark(item.getLocationRemark());
                entity.setMeasureImageFileId(null);
                entity.setStatus(item.getStatus());
                entity.setSortOrder(assignedSort);
                entity.setVersion(0);
                entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

                super.save(entity);
                pageFields.save("productSizePart", entity.getId(), null, true);
                publishAuditEventAfterCommit(DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_VALUE,
                        entity.getId(), DataChangeLogActionEnum.INSERT, "导入尺寸部位档案", List.of());
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "导入数据中存在分类内重复编码，请刷新后重试",
                    "导入保存", String.valueOf(prepared.size()));
        }
        log.info("{} - 整批保存导入尺寸部位成功, count: {}", BIZ_NAME, prepared.size());
    }

    /**
     * 按当前筛选与排序条件组装受控固定列与已鉴权动态尺码列导出数据包（上限 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 校验表头筛选排序白名单并查询上限加 1 条判界，空数据或超限拒绝 ->
     * 步骤二 -> 批量补齐审计人姓名并转换固定列导出模型 ->
     * 步骤三 -> 若指定了分类且该分类绑定尺码组，且当前账号具备 sizeValues 查看权与来源尺码查看权/范围，
     * 按尺码排序构造 List<ExcelUtil.DynamicColumn> 返回，否则动态列为空列表。</p>
     *
     * @param query 筛选与排序参数
     * @return 受控固定列与动态尺码列导出数据包
     */
    @Override
    public ExportData queryExportData(ProductSizePartQueryDTO query) {
        ProductSizePartQueryDTO safeQuery = prepareSafeQuery(query);
        log.info("{} - 导出尺寸部位开始, categoryId: {}", BIZ_NAME, safeQuery.getCategoryId());
        List<ProductSizePartVO> rows = super.baseMapper.queryExportList(safeQuery, ProductArchiveEnums.MAX_EXPORT_ROWS + 1);
        if (rows.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "当前筛选条件下没有可导出的尺寸部位数据", "导出尺寸部位", "0");
        }
        if (rows.size() > ProductArchiveEnums.MAX_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "导出数据超过上限 " + ProductArchiveEnums.MAX_EXPORT_ROWS + " 行，请缩小筛选范围后重试",
                    "导出尺寸部位", String.valueOf(rows.size()));
        }

        userService.fillAuditNames(rows, ProductArchiveEnums.RESOURCE_SIZE_PART, false);
        List<ProductSizePartExcelVO> fixedRows = new ArrayList<>(rows.size());
        for (ProductSizePartVO row : rows) {
            ProductSizePartExcelVO excel = new ProductSizePartExcelVO();
            excel.setCategoryName(row.getCategoryName());
            excel.setCode(row.getCode());
            excel.setName(row.getName());
            excel.setUnit(row.getUnit());
            excel.setMeasureMethod(row.getMeasureMethod());
            excel.setPositiveError(formatDecimal(row.getPositiveError()));
            excel.setNegativeError(formatDecimal(row.getNegativeError()));
            excel.setErrorText(row.getErrorText());
            excel.setPermissibleTolerance(row.getPermissibleTolerance());
            excel.setPreSkipRule(formatDecimal(row.getPreSkipRule()));
            excel.setNextSkipRule(formatDecimal(row.getNextSkipRule()));
            excel.setLocationRemark(row.getLocationRemark());
            excel.setStatus(ProductArchiveEnums.EnableStatus.describe(row.getStatus()));
            excel.setSortOrder(row.getSortOrder() == null ? "" : String.valueOf(row.getSortOrder()));
            excel.setCreateByName(row.getCreateByName());
            excel.setCreateTime(formatDateTime(row.getCreateTime()));
            excel.setUpdateByName(row.getUpdateByName());
            excel.setUpdateTime(formatDateTime(row.getUpdateTime()));
            fixedRows.add(excel);
        }

        List<ExcelUtil.DynamicColumn> dynamicColumns = buildDynamicSizeColumns(safeQuery.getCategoryId(), rows);
        return new ExportData(fixedRows, dynamicColumns);
    }

    /**
     * 查询尺寸部位下拉选项列表（仅启用态，可选按分类过滤，按查看权安全拼接标签）。
     *
     * <p>执行流程：步骤一 -> 核验 code 与 name 查看权 ->
     * 步骤二 -> 最小字段按分类内排序号升序查询启用尺寸部位 ->
     * 步骤三 -> 按权限拼接可见文案，均无权回退主键 ID 返回。</p>
     *
     * @param categoryId 可选所属分类 ID
     * @return 下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions(Long categoryId) {
        boolean canViewCode = fieldAccess.canView(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_CODE);
        boolean canViewName = fieldAccess.canView(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_NAME);
        List<ProductSizePartEntity> rows = super.baseMapper.selectList(Wrappers.lambdaQuery(ProductSizePartEntity.class)
                .select(ProductSizePartEntity::getId, ProductSizePartEntity::getCode, ProductSizePartEntity::getName)
                .eq(categoryId != null && categoryId > 0, ProductSizePartEntity::getCategoryId, categoryId)
                .eq(ProductSizePartEntity::getStatus, ProductArchiveEnums.EnableStatus.ENABLED.getValue())
                .orderByAsc(ProductSizePartEntity::getCategoryId, ProductSizePartEntity::getSortOrder)
                .orderByDesc(ProductSizePartEntity::getCreateTime, ProductSizePartEntity::getId));
        List<SelectOptionVO> options = new ArrayList<>(rows.size());
        for (ProductSizePartEntity row : rows) {
            String label = buildSafeOptionLabel(row.getId(),
                    canViewCode ? row.getCode() : null,
                    canViewName ? row.getName() : null);
            options.add(new SelectOptionVO(row.getId(), label));
        }
        return options;
    }

    /**
     * 分页查询指定尺寸部位的受控变更摘要日志（强制绑定业务类型 106）。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性与记录存在 ->
     * 步骤二 -> 强制绑定业务类型 106 与 targetDataId 执行日志分页查询 ->
     * 步骤三 -> 裁剪操作人姓名及管理员专属主键返回。</p>
     *
     * @param id    尺寸部位主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @Override
    public PageResult<ProductSizePartLogVO> queryLogs(Long id, DataChangeLogQueryDTO query) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "尺寸部位 ID 不合法", "查询变更日志", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        boolean exists = super.baseMapper.exists(Wrappers.lambdaQuery(ProductSizePartEntity.class)
                .eq(ProductSizePartEntity::getId, id));
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "尺寸部位不存在", "查询变更日志", String.valueOf(id));
        }
        DataChangeLogQueryDTO safeQuery = copySafeLogQuery(query, DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_VALUE, id);
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);
        boolean canViewOperatorName = fieldAccess.canView(RESOURCE_SYSTEM_USER, FIELD_REAL_NAME);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean includeOperatorId = canViewOperatorName
                && currentUser != null
                && Boolean.TRUE.equals(currentUser.getAdministratorFlag());

        List<ProductSizePartLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            ProductSizePartLogVO vo = new ProductSizePartLogVO();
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
     * 统一内部删除校验与级联逻辑删除方法（供汇总独立 DELETE 与矩阵 PUT /batch 共用）。
     *
     * <p>执行流程：步骤一 -> 去重并按主键升序排列定位项 ->
     * 步骤二 -> 按主键升序锁行校验全部存在、可选归属分类匹配及版本号一致 ->
     * 步骤三 -> 复核会话，级联逻辑删除对应 product_size_part_value 并带版本软删部位主行，投递提交后审计事件。</p>
     *
     * @param expectedCategoryId 期望归属分类 ID（矩阵内删除传分类 ID，汇总独立删除传 {@code null}）
     * @param items              带版本待删定位列表
     * @param action             日志操作描述
     */
    private void deleteInternal(Long expectedCategoryId,
                                List<ProductSizePartActionDTO.Item> items,
                                String action) {
        Map<Long, Integer> versionById = deduplicateVersionItems(items, action);
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - 执行统一尺寸部位删除开始, count: {}", BIZ_NAME, sortedIds.size());

        List<ProductSizePartEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的尺寸部位，请刷新后重试",
                    action, String.valueOf(sortedIds.size()));
        }
        Map<Long, ProductSizePartEntity> byId = locked.stream()
                .collect(Collectors.toMap(ProductSizePartEntity::getId, Function.identity()));

        for (Long id : sortedIds) {
            ProductSizePartEntity row = byId.get(id);
            if (expectedCategoryId != null && !Objects.equals(row.getCategoryId(), expectedCategoryId)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "禁止在当前分类下删除其他分类的尺寸部位",
                        action, String.valueOf(id));
            }
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位数据已变更，请刷新后重试",
                        action, String.valueOf(id));
            }
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();

        // 级联软删对应全部尺码与跳码明细
        productSizePartValueDao.softDeleteBySizePartIds(sortedIds, operatorId, now);
        for (Long id : sortedIds) {
            ProductSizePartEntity row = byId.get(id);
            int affected = super.baseMapper.softDeleteByIdAndVersion(id, row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "尺寸部位数据已变更，请刷新后重试",
                        action, String.valueOf(id));
            }
            publishAuditEventAfterCommit(DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_VALUE,
                    id, DataChangeLogActionEnum.DELETE, "删除尺寸部位档案", List.of());
        }
        log.info("{} - 执行统一尺寸部位删除成功, count: {}", BIZ_NAME, sortedIds.size());
    }

    /** 校验并组装选中分类下的已授权动态尺码导出列（无尺码组或无权限返回空列表）。 */
    private List<ExcelUtil.DynamicColumn> buildDynamicSizeColumns(Long categoryId, List<ProductSizePartVO> rows) {
        if (categoryId == null || rows.isEmpty()) {
            return List.of();
        }
        if (!fieldAccess.canView(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_SIZE_VALUES)) {
            return List.of();
        }
        ProductSizePartCategoryEntity category = productSizePartCategoryDao.selectById(categoryId);
        if (category == null || category.getSizeGroupId() == null) {
            return List.of();
        }
        boolean canViewSizeName = fieldAccess.canView(RESOURCE_SIZE, FIELD_NAME);
        boolean canViewSizeCode = fieldAccess.canView(RESOURCE_SIZE, FIELD_CODE);
        if (!canViewSizeName && !canViewSizeCode) {
            return List.of();
        }

        List<ProductSizeEntity> sizes = loadVisibleEnabledSizes(category.getSizeGroupId());
        if (sizes.isEmpty()) {
            return List.of();
        }

        List<Long> partIds = rows.stream().map(ProductSizePartVO::getId).toList();
        List<ProductSizePartValueEntity> allValues = productSizePartValueDao.selectBySizePartIds(partIds);
        Map<Long, Map<Long, BigDecimal>> valueMatrix = new HashMap<>();
        for (ProductSizePartValueEntity v : allValues) {
            if (v.getSizeValue() != null) {
                valueMatrix.computeIfAbsent(v.getSizePartId(), k -> new HashMap<>())
                        .put(v.getSizeId(), v.getSizeValue());
            }
        }

        List<ExcelUtil.DynamicColumn> dynamicColumns = new ArrayList<>(sizes.size());
        for (ProductSizeEntity size : sizes) {
            String title = canViewSizeName && StringUtils.isNotBlank(size.getName())
                    ? size.getName()
                    : (canViewSizeCode && StringUtils.isNotBlank(size.getCode()) ? size.getCode() : String.valueOf(size.getId()));
            List<Object> colValues = new ArrayList<>(rows.size());
            for (ProductSizePartVO row : rows) {
                Map<Long, BigDecimal> bySize = valueMatrix.get(row.getId());
                BigDecimal val = bySize == null ? null : bySize.get(size.getId());
                colValues.add(formatDecimal(val));
            }
            dynamicColumns.add(new ExcelUtil.DynamicColumn(title, colValues));
        }
        return dynamicColumns;
    }

    /** 按来源查询权与数据范围读取目标尺码组下有序启用尺码列表。 */
    private List<ProductSizeEntity> loadVisibleEnabledSizes(Long sizeGroupId) {
        if (sizeGroupId == null || !hasOperationPermission(PERM_SIZE_GROUP_QUERY)) {
            return List.of();
        }
        // 先校验尺码组本身在 PRODUCT_SIZE_GROUP 范围内可见
        boolean groupVisible = productSizeGroupDao.selectCount(dataScopeOperations.query(
                Wrappers.lambdaQuery(ProductSizeGroupEntity.class)
                        .eq(ProductSizeGroupEntity::getId, sizeGroupId),
                DataScopeTypeEnum.PRODUCT_SIZE_GROUP,
                ProductSizeGroupEntity::getDepartmentId)) > 0;
        if (!groupVisible) {
            return List.of();
        }
        return productSizeDao.selectList(dataScopeOperations.query(
                Wrappers.lambdaQuery(ProductSizeEntity.class)
                        .select(ProductSizeEntity::getId, ProductSizeEntity::getCode,
                                ProductSizeEntity::getName, ProductSizeEntity::getSortOrder)
                        .eq(ProductSizeEntity::getGroupId, sizeGroupId)
                        .eq(ProductSizeEntity::getDisabledFlag, false)
                        .orderByAsc(ProductSizeEntity::getSortOrder)
                        .orderByDesc(ProductSizeEntity::getCreateTime, ProductSizeEntity::getId),
                DataScopeTypeEnum.PRODUCT_SIZE,
                ProductSizeEntity::getDepartmentId));
    }

    /** 校验单行提交的尺码明细（无重复 sizeId、归属当前可见启用尺码集合、sizeValue 非负且最多 4 位小数）。 */
    private List<ProductSizePartBatchRowDTO.SizeValueInput> validateSizeValueInputs(
            List<ProductSizePartBatchRowDTO.SizeValueInput> inputs,
            Long sizeGroupId,
            Set<Long> allowedSizeIds,
            String action) {
        if (inputs == null || inputs.isEmpty()) {
            return List.of();
        }
        if (sizeGroupId == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前分类未绑定尺码组，不能保存尺码尺寸值", action, "nullGroup");
        }
        List<ProductSizePartBatchRowDTO.SizeValueInput> cleaned = new ArrayList<>();
        Set<Long> seenSizeIds = new HashSet<>();
        for (ProductSizePartBatchRowDTO.SizeValueInput item : inputs) {
            if (item == null || item.getSizeId() == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "尺码明细中的尺码 ID 不能为空", action, "nullSizeId");
            }
            if (!seenSizeIds.add(item.getSizeId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "同一尺寸部位下存在重复尺码明细",
                        action, String.valueOf(item.getSizeId()));
            }
            if (!allowedSizeIds.contains(item.getSizeId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "尺码明细中的尺码不属于当前分类绑定的尺码组",
                        action, String.valueOf(item.getSizeId()));
            }
            if (item.getSizeValue() != null && item.getSizeValue().compareTo(BigDecimal.ZERO) < 0) {
                throw businessError(UserErrorCode.PARAM_ERROR, "尺码尺寸值不能小于 0",
                        action, String.valueOf(item.getSizeId()));
            }
            if (item.getSizeValue() != null || item.getSkipValue() != null) {
                cleaned.add(item);
            }
        }
        return cleaned;
    }

    /** 为新增尺寸部位插入全部非空尺码明细。 */
    private void insertSizeValues(Long sizePartId, List<ProductSizePartBatchRowDTO.SizeValueInput> values) {
        if (values == null || values.isEmpty()) {
            return;
        }
        for (ProductSizePartBatchRowDTO.SizeValueInput item : values) {
            ProductSizePartValueEntity entity = new ProductSizePartValueEntity();
            entity.setSizePartId(sizePartId);
            entity.setSizeId(item.getSizeId());
            entity.setSizeValue(item.getSizeValue());
            entity.setSkipValue(item.getSkipValue());
            entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
            productSizePartValueDao.insert(entity);
        }
    }

    /** 按当前可见启用尺码集合差量同步单条尺寸部位的尺码与跳码明细（保护历史停用与越界尺码明细不误删），返回是否发生实际变更。 */
    private boolean syncSizeValuesForPart(Long sizePartId,
                                          List<ProductSizePartBatchRowDTO.SizeValueInput> targetInputs,
                                          Set<Long> allowedSizeIds,
                                          Long operatorId,
                                          LocalDateTime now) {
        List<ProductSizePartValueEntity> existing = productSizePartValueDao.selectBySizePartIds(List.of(sizePartId));
        Map<Long, ProductSizePartValueEntity> existingBySizeId = existing.stream()
                .collect(Collectors.toMap(ProductSizePartValueEntity::getSizeId, Function.identity(), (a, b) -> a));
        Map<Long, ProductSizePartBatchRowDTO.SizeValueInput> targetBySizeId = new LinkedHashMap<>();
        for (ProductSizePartBatchRowDTO.SizeValueInput item : targetInputs) {
            targetBySizeId.put(item.getSizeId(), item);
        }

        boolean changed = false;
        // 1. 仅软删本次可见启用尺码集合内被清空的旧明细，严禁静默软删历史停用或越界尺码明细
        for (ProductSizePartValueEntity old : existing) {
            if (allowedSizeIds.contains(old.getSizeId()) && !targetBySizeId.containsKey(old.getSizeId())) {
                productSizePartValueDao.update(null, Wrappers.lambdaUpdate(ProductSizePartValueEntity.class)
                        .eq(ProductSizePartValueEntity::getId, old.getId())
                        .set(ProductSizePartValueEntity::getDeleted, DeletedEnum.DELETED.getValue())
                        .set(ProductSizePartValueEntity::getUpdateBy, operatorId)
                        .set(ProductSizePartValueEntity::getUpdateTime, now));
                changed = true;
            }
        }
        // 2. 更新变化项并插入新增项
        for (ProductSizePartBatchRowDTO.SizeValueInput input : targetInputs) {
            ProductSizePartValueEntity old = existingBySizeId.get(input.getSizeId());
            if (old == null) {
                ProductSizePartValueEntity created = new ProductSizePartValueEntity();
                created.setSizePartId(sizePartId);
                created.setSizeId(input.getSizeId());
                created.setSizeValue(input.getSizeValue());
                created.setSkipValue(input.getSkipValue());
                created.setDeleted(DeletedEnum.NOT_DELETED.getValue());
                productSizePartValueDao.insert(created);
                changed = true;
            } else if (!equalsDecimal(old.getSizeValue(), input.getSizeValue())
                    || !equalsDecimal(old.getSkipValue(), input.getSkipValue())) {
                ProductSizePartValueEntity patch = new ProductSizePartValueEntity();
                LambdaUpdateWrapper<ProductSizePartValueEntity> wrapper = Wrappers.lambdaUpdate(ProductSizePartValueEntity.class)
                        .eq(ProductSizePartValueEntity::getId, old.getId())
                        .set(ProductSizePartValueEntity::getSizeValue, input.getSizeValue())
                        .set(ProductSizePartValueEntity::getSkipValue, input.getSkipValue());
                productSizePartValueDao.update(patch, wrapper);
                changed = true;
            }
        }
        return changed;
    }

    /** 校验新选基准尺码有效、启用、归属当前尺码组且在 PRODUCT_SIZE 范围内。 */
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

    /** 锁查并核验新绑定的测量图严格归属 size-part/ 受保护目录且未被其他分类或部位占用。 */
    private void verifyNewMeasureImageBinding(Long fileId, Long excludeSizePartId, String action) {
        FileEntity file = fileDao.selectByIdForUpdate(fileId);
        if (file == null
                || DeletedEnum.DELETED.equalsValue(file.getDeleted())
                || !FileFolderTypeEnum.PRODUCT_TECH_ARCHIVE.equalsValue(file.getFolderType())
                || !FileFolderTypeEnum.isProductSizePartKey(file.getFileKey())) {
            throw businessError(UserErrorCode.NO_PERMISSION, "目标测量图不存在或不属于尺寸部位受保护目录",
                    action, String.valueOf(fileId));
        }
        if (productSizePartCategoryDao.existsOtherFileBinding(fileId, null)
                || super.baseMapper.existsOtherFileBinding(fileId, excludeSizePartId)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "该测量图已绑定其他记录，禁止跨记录复用",
                    action, String.valueOf(fileId));
        }
        Long currentUserId = RequestUtil.getRequestUserId();
        if (currentUserId == null || !Objects.equals(file.getCreateBy(), currentUserId)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "无权绑定他人上传的草稿测量图",
                    action, String.valueOf(fileId));
        }
    }

    /** 批量填充测量图轻量元数据（不含直链 URL 与存储键）。 */
    private void fillMeasureImageMetadata(List<ProductSizePartVO> rows) {
        if (rows.isEmpty() || !fieldAccess.canView(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_MEASURE_IMAGE_FILE_ID)) {
            return;
        }
        Set<Long> fileIds = rows.stream()
                .map(ProductSizePartVO::getMeasureImageFileId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (fileIds.isEmpty()) {
            return;
        }
        List<FileEntity> files = fileDao.selectList(Wrappers.lambdaQuery(FileEntity.class)
                .select(FileEntity::getId, FileEntity::getFileName, FileEntity::getFileSize, FileEntity::getFileType)
                .eq(FileEntity::getDeleted, DeletedEnum.NOT_DELETED.getValue())
                .in(FileEntity::getId, fileIds));
        Map<Long, ProductSizePartCategoryVO.FileItem> metaById = new HashMap<>(files.size());
        for (FileEntity file : files) {
            ProductSizePartCategoryVO.FileItem item = new ProductSizePartCategoryVO.FileItem();
            item.setId(file.getId());
            item.setFileName(file.getFileName());
            item.setFileSize(file.getFileSize());
            item.setFileType(file.getFileType());
            metaById.put(file.getId(), item);
        }
        for (ProductSizePartVO row : rows) {
            if (row.getMeasureImageFileId() != null) {
                row.setMeasureImageFile(metaById.get(row.getMeasureImageFileId()));
            }
        }
    }

    /** 批量填充矩阵各行的尺码尺寸值与明细跳码列表（仅在具备 sizeValues 查看权且存在可见启用尺码时加载）。 */
    private void fillSizeValues(List<ProductSizePartVO> rows, List<ProductSizeEntity> visibleSizes) {
        if (rows.isEmpty()) {
            return;
        }
        if (!fieldAccess.canView(ProductArchiveEnums.RESOURCE_SIZE_PART, FIELD_SIZE_VALUES)) {
            for (ProductSizePartVO row : rows) {
                row.setSizeValues(null);
            }
            return;
        }
        Set<Long> visibleSizeIds = visibleSizes.stream().map(ProductSizeEntity::getId).collect(Collectors.toSet());
        if (visibleSizeIds.isEmpty()) {
            for (ProductSizePartVO row : rows) {
                row.setSizeValues(List.of());
            }
            return;
        }
        List<Long> partIds = rows.stream().map(ProductSizePartVO::getId).toList();
        List<ProductSizePartValueEntity> entities = productSizePartValueDao.selectBySizePartIds(partIds);
        Map<Long, List<ProductSizePartValueItemVO>> byPartId = new HashMap<>();
        for (ProductSizePartValueEntity entity : entities) {
            if (!visibleSizeIds.contains(entity.getSizeId())) {
                continue;
            }
            ProductSizePartValueItemVO item = new ProductSizePartValueItemVO();
            item.setSizeId(entity.getSizeId());
            item.setSizeValue(entity.getSizeValue());
            item.setSkipValue(entity.getSkipValue());
            byPartId.computeIfAbsent(entity.getSizePartId(), k -> new ArrayList<>()).add(item);
        }
        for (ProductSizePartVO row : rows) {
            row.setSizeValues(byPartId.getOrDefault(row.getId(), List.of()));
        }
    }

    /** 打开受保护文件流并设置安全响应头后写入 HTTP 响应。 */
    private void writeProtectedStream(FileEntity file, boolean download, HttpServletResponse response) throws IOException {
        String fileName = StringUtils.defaultIfBlank(file.getFileName(), "file");
        String ext = extractExtension(fileName, file.getFileType());
        String inlineMediaType = SAFE_INLINE_MEDIA_TYPES.get(ext);
        boolean forceAttachment = download || inlineMediaType == null;

        String encodedName = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        String dispositionType = forceAttachment ? "attachment" : "inline";
        String contentType = forceAttachment ? MediaType.APPLICATION_OCTET_STREAM_VALUE : inlineMediaType;

        try (InputStream inputStream = fileStorageService.openStream(file.getFileKey())) {
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");
            response.setContentType(contentType);
            if (file.getFileSize() != null && file.getFileSize() >= 0) {
                response.setHeader(HttpHeaders.CONTENT_LENGTH, String.valueOf(file.getFileSize()));
            }
            response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                    dispositionType + "; filename*=UTF-8''" + encodedName);
            response.setHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION);
            inputStream.transferTo(response.getOutputStream());
            response.flushBuffer();
        }
    }

    /** 提取小写文件扩展名用于判定安全预览白名单。 */
    private String extractExtension(String fileName, String fileType) {
        if (StringUtils.isNotBlank(fileType)) {
            String clean = fileType.trim().toLowerCase(Locale.ROOT);
            if (clean.startsWith(".")) {
                clean = clean.substring(1);
            }
            if (!clean.isEmpty()) {
                return clean;
            }
        }
        int dot = fileName.lastIndexOf('.');
        if (dot >= 0 && dot + 1 < fileName.length()) {
            return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        }
        return "";
    }

    /** 无副作用复制并校验查询条件，含跨资源分类名称表头权限核验、状态/整数预解析与 LIKE 转义。 */
    ProductSizePartQueryDTO prepareSafeQuery(ProductSizePartQueryDTO query) {
        ProductSizePartQueryDTO source = query == null ? new ProductSizePartQueryDTO() : query;
        ProductSizePartQueryDTO safe = new ProductSizePartQueryDTO();
        safe.setPageNum(source.getPageNum());
        safe.setPageSize(source.getPageSize());
        safe.setSearchCount(source.getSearchCount());
        safe.setSortItemList(source.getSortItemList());
        safe.setHeaderSort(source.getHeaderSort());
        safe.setCategoryId(source.getCategoryId());
        safe.setStatus(source.getStatus());
        if (source.getHeaderFilters() != null) {
            List<PageParam.HeaderFilter> copied = new ArrayList<>(source.getHeaderFilters().size());
            for (PageParam.HeaderFilter filter : source.getHeaderFilters()) {
                if (filter == null) {
                    copied.add(null);
                    continue;
                }
                PageParam.HeaderFilter cloned = new PageParam.HeaderFilter();
                cloned.setField(filter.getField());
                cloned.setValue(filter.getValue());
                copied.add(cloned);
            }
            safe.setHeaderFilters(copied);
        }
        PageUtil.validateHeaders(safe);
        boolean usesCategoryName = (safe.getHeaderSort() != null && "categoryName".equals(safe.getHeaderSort().getField()))
                || (safe.getHeaderFilters() != null && safe.getHeaderFilters().stream()
                .anyMatch(f -> f != null && "categoryName".equals(f.getField())));
        if (usesCategoryName && !fieldAccess.canView(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, FIELD_NAME)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少尺寸部位分类名称查看权，无法按分类名称筛选或排序",
                    "表头校验", "categoryName");
        }
        safe.setKeyword(escapeLikeTerm(source.getKeyword()));
        safe.setCode(escapeLikeTerm(source.getCode()));
        safe.setName(escapeLikeTerm(source.getName()));
        if (safe.getHeaderFilters() != null && !safe.getHeaderFilters().isEmpty()) {
            for (PageParam.HeaderFilter filter : safe.getHeaderFilters()) {
                if (filter != null) {
                    filter.setValue(normalizeHeaderFilterValue(filter.getField(), filter.getValue()));
                }
            }
        }
        return safe;
    }

    /** 按表头字段类型预解析状态枚举/整数或转义 LIKE 文本。 */
    private String normalizeHeaderFilterValue(String field, String rawValue) {
        String trimmed = StringUtils.stripToNull(rawValue);
        if (trimmed == null) {
            return HEADER_NO_MATCH;
        }
        if (FIELD_STATUS.equals(field)) {
            for (ProductArchiveEnums.EnableStatus item : ProductArchiveEnums.EnableStatus.values()) {
                if (String.valueOf(item.getValue()).equals(trimmed) || item.getDesc().equals(trimmed)) {
                    return String.valueOf(item.getValue());
                }
            }
            return HEADER_NO_MATCH;
        }
        if (FIELD_SORT_ORDER.equals(field)) {
            try {
                return String.valueOf(Integer.parseInt(trimmed));
            } catch (NumberFormatException ignored) {
                return HEADER_NO_MATCH;
            }
        }
        return escapeLikeRaw(trimmed);
    }

    /** 校验批内定位项主键无重复并映射为 id -> version。 */
    private Map<Long, Integer> deduplicateVersionItems(List<ProductSizePartActionDTO.Item> items, String action) {
        Map<Long, Integer> versionById = new LinkedHashMap<>();
        for (ProductSizePartActionDTO.Item item : items) {
            if (versionById.putIfAbsent(item.getId(), item.getVersion()) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "批量操作列表中存在重复尺寸部位",
                        action, String.valueOf(item.getId()));
            }
        }
        return versionById;
    }

    /** 数值语义比较（避免 BigDecimal.equals 因标度不同误判变化，如 10.0 与 10.00）。 */
    private boolean equalsDecimal(BigDecimal left, BigDecimal right) {
        if (left == null && right == null) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        return left.compareTo(right) == 0;
    }

    /** 将高精度数值格式化为去尾零的普通字符串（空值返回空串）。 */
    private String formatDecimal(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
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

    /** 校验组合操作所需的额外功能操作权限。 */
    private void requireOperationPermission(String permission, String message) {
        if (!hasOperationPermission(permission)) {
            throw businessError(UserErrorCode.NO_PERMISSION, message, "权限校验", permission);
        }
    }

    /** 规范化非空默认空串的选填文本。 */
    private String normalizeOptionalText(String raw) {
        return raw == null ? "" : raw.strip();
    }

    /** 清理首尾空白并转义 SQL LIKE 通配符。 */
    private String escapeLikeTerm(String raw) {
        String trimmed = StringUtils.stripToNull(raw);
        return trimmed == null ? null : escapeLikeRaw(trimmed);
    }

    /** 转义 SQL LIKE 特殊字符。 */
    private String escapeLikeRaw(String raw) {
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** 安全组装防泄露下拉标签。 */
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

    /** 在事务提交后异步投递数据变更审计事件。 */
    private void publishAuditEventAfterCommit(int businessType,
                                              Long targetId,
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
                businessType,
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

    /** 格式化日期时间为标准导出字符串。 */
    private String formatDateTime(LocalDateTime time) {
        return time == null ? "" : DateUtil.format(time, DateFormatterEnum.YMD_HMS);
    }

    /** 统一打印 error 日志并构造业务异常。 */
    private BusinessException businessError(UserErrorCode code, String message, String operation, String keyValue) {
        BusinessException exception = new BusinessException(code, message);
        log.error("{} - {}, target: {}", BIZ_NAME, operation, keyValue, exception);
        return exception;
    }

    /** 使用原查询列 -> 核对记录存在性 -> 套用尺寸部位原详情保护。 */
    @Override
    public ProductSizePartVO queryDetail(Long id) {
        // 该档案全公司共享，关联字段按下方原服务规则复核。
        ProductSizePartVO row = super.baseMapper.queryDetail(id);
        if (row == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "尺寸部位记录不可用", "查询尺寸部位", String.valueOf(id));
        }
        // 与原矩阵共用分类、可见尺码及附件元数据校验。
        List<ProductSizePartVO> rows = List.of(row);
        userService.fillAuditNames(rows, ProductArchiveEnums.RESOURCE_SIZE_PART, false);
        fillMeasureImageMetadata(rows);
        if (row.getCategoryId() != null) {
            ProductSizePartCategoryVO category = productSizePartCategoryService.queryDetail(row.getCategoryId());
            fillSizeValues(rows, loadVisibleEnabledSizes(category.getSizeGroupId()));
        }
        return row;
    }
}
