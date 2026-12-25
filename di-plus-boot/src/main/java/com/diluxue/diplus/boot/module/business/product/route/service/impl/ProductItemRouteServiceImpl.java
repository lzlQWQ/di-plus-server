package com.diluxue.diplus.boot.module.business.product.route.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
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
import com.diluxue.diplus.boot.module.business.basic.currency.dao.BasicCurrencyDao;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import com.diluxue.diplus.boot.module.business.process.part.dao.ProcessPartDao;
import com.diluxue.diplus.boot.module.business.process.part.domain.entity.ProcessPartEntity;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetPartDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetPartEntity;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteDao;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteHeaderDao;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteAuditDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteCopyDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteRowDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.ProductItemRouteSaveDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.query.ProductItemRouteItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.entity.ProductItemRouteEntity;
import com.diluxue.diplus.boot.module.business.product.route.domain.entity.ProductItemRouteHeaderEntity;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteDetailVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteHeaderVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteItemSummaryVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteLogVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteVO;
import com.diluxue.diplus.boot.module.business.product.route.service.ProductItemRouteService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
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
import java.util.Collection;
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
 * 款工艺路线核心业务服务实现。
 *
 * <p>继承款号档案 {@code PRODUCT_ITEM} 数据范围，提供左侧款号摘要分页、整款详情及授权候选、
 * 单事务原子保存（首次建头并发兜底、逐行字段权限合并、独立删除权与非空字段改权校验、五元组唯一）、
 * 跨款复制（源查目标改权过滤、款色按编码映射目标款色 ID、覆盖非空字段改权校验）、
 * 单级审核/撤审条件状态流转、受保护文件防盗绑与流式读取以及受控变更记录查询。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductItemRouteServiceImpl extends ServiceImpl<ProductItemRouteDao, ProductItemRouteEntity>
        implements ProductItemRouteService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 统一日志所属业务名称。 */
    private static final String BIZ_NAME = "款工艺路线";

    /** 款工艺路线字段权限资源标识。 */
    private static final String RESOURCE_ROUTE = ProductArchiveEnums.RESOURCE_ITEM_ROUTE;

    /** 款号主档字段权限资源标识。 */
    private static final String RESOURCE_PRODUCT_ITEM = "productItem";

    /** 款号分类字段权限资源标识。 */
    private static final String RESOURCE_PRODUCT_CATEGORY = "productCategory";

    /** 系统员工字段权限资源标识。 */
    private static final String RESOURCE_SYSTEM_USER = "systemUser";

    /** 字段标识常量集合，避免散落魔法值。 */
    private static final String FIELD_SUB_ITEM_ID = "subItemId";
    private static final String FIELD_SORT_ORDER = "sortOrder";
    private static final String FIELD_OUTSOURCE_ID = "outsourceId";
    private static final String FIELD_FACTORY_ID = "factoryId";
    private static final String FIELD_PART_ID = "partId";
    private static final String FIELD_PATTERN_CODE = "patternCode";
    private static final String FIELD_PATTERN_NAME = "patternName";
    private static final String FIELD_CURRENCY_ID = "currencyId";
    private static final String FIELD_EXCHANGE_RATE = "exchangeRate";
    private static final String FIELD_ORIGINAL_PRICE = "originalPrice";
    private static final String FIELD_PRICE = "price";
    private static final String FIELD_OTHER_COST = "otherCost";
    private static final String FIELD_COLOR_IDS = "colorIds";
    private static final String FIELD_CRAFT_REMARK = "craftRemark";
    private static final String FIELD_REMARK = "remark";
    private static final String FIELD_IMAGE_FILE_IDS = "imageFileIds";
    private static final String FIELD_COLOR_IMAGE_FILE_IDS = "colorImageFileIds";
    private static final String FIELD_POSITION_IMAGE_FILE_IDS = "positionImageFileIds";
    private static final String FIELD_ATTACHMENT_FILE_IDS = "attachmentFileIds";
    private static final String FIELD_CHECK_BY = "checkBy";
    private static final String FIELD_ITEM_PARTS = "parts";
    private static final String FIELD_ITEM_COLORS = "colors";
    private static final String FIELD_CATEGORY_NAME = "categoryName";
    private static final String FIELD_NAME = "name";
    private static final String FIELD_REAL_NAME = "realName";

    /** 审核头初始版本号。 */
    private static final int INITIAL_VERSION = 0;

    /** 条件更新期望受影响行数。 */
    private static final int EXPECTED_AFFECTED_ROWS = 1;

    /** 表头空白筛选无命中哨兵值。 */
    private static final String HEADER_NO_MATCH = "__NO_MATCH__";

    /** 允许内联预览的安全媒体类型白名单（防止 HTML/SVG 等脚本内容内联执行）。 */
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
    private final DataScopeResolver dataScopeResolver;
    private final ProductItemRouteHeaderDao productItemRouteHeaderDao;
    private final ProductItemDao productItemDao;
    private final ProductItemColorDao productItemColorDao;
    private final ProductSetPartDao productSetPartDao;
    private final ProcessOutsourceDao processOutsourceDao;
    private final ProcessPartDao processPartDao;
    private final PartnerArchiveDao partnerArchiveDao;
    private final PartnerArchiveService partnerArchiveService;
    private final BasicCurrencyDao basicCurrencyDao;
    private final BasicCurrencyService basicCurrencyService;
    private final FileDao fileDao;
    private final IFileStorageService fileStorageService;
    private final UserService userService;
    private final DataChangeLogDao dataChangeLogDao;
    private final AuditEventPublisher auditEventPublisher;

    /**
     * 分页查询左侧款号摘要列表（按 {@code PRODUCT_ITEM} 数据范围过滤，支持未设工价筛选）。
     *
     * <p>执行流程：步骤一 -> 构造安全查询副本并校验表头筛选排序与跨资源分类名查看权 ->
     * 步骤二 -> 解析当前用户 PRODUCT_ITEM 数据范围 ->
     * 步骤三 -> 执行分页 SQL 查询款号摘要及路线计数与审核状态后返回。</p>
     *
     * @param query 款号筛选与表头筛选排序条件
     * @return 款号摘要分页视图结果
     */
    @Override
    public PageResult<ProductItemRouteItemSummaryVO> queryItemPage(ProductItemRouteItemQueryDTO query) {
        // 构造无副作用查询副本并校验表头白名单与跨资源字段查看权
        ProductItemRouteItemQueryDTO safeQuery = prepareSafeItemQuery(query);
        log.info("{} - 分页查询左侧款号列表, pageNum: {}", BIZ_NAME, safeQuery.getPageNum());
        // 解析当前登录人的 PRODUCT_ITEM 数据范围
        ResolvedDataScope scope = resolveItemScope();
        // 按标准分页参数执行范围分页查询
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        safeQuery.prepareFilters(pageFields, "productItemRoute", query==null ? null : query.getExtensionFilter());
        List<ProductItemRouteItemSummaryVO> rows = super.baseMapper.queryItemSummaryPage(page, safeQuery, scope);
        return PageUtil.convert2PageResult(page, rows);
    }

    /**
     * 查询指定款号的完整工艺路线、审核头与授权裁剪后的本款子款及款色候选。
     *
     * <p>执行流程：步骤一 -> 校验款号主键合法性并按 PRODUCT_ITEM 范围读取款号主档 ->
     * 步骤二 -> 读取审核头与有序未删除路线行 ->
     * 步骤三 -> 批量回填子款、款色、外发工序、加工厂、工序部位、币种、文件元数据及审计与审核人姓名并返回。</p>
     *
     * @param itemId 款号主键 ID
     * @return 整款工艺路线详情视图
     */
    @Override
    public ProductItemRouteDetailVO queryDetail(Long itemId) {
        if (itemId == null || itemId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "款号 ID 不合法", "查询款工艺路线详情", String.valueOf(itemId));
        }
        log.info("{} - 查询款工艺路线详情, itemId: {}", BIZ_NAME, itemId);
        // 解析款号数据范围并核验目标款号存在且处于授权范围内
        ResolvedDataScope scope = resolveItemScope();
        ProductItemEntity item = loadVisibleItem(itemId, scope, "查询款工艺路线详情");
        // 读取审核头与全部未删除路线并按权限组装详情视图
        ProductItemRouteHeaderEntity headerEntity = productItemRouteHeaderDao.selectById(itemId);
        List<ProductItemRouteEntity> routeEntities = super.baseMapper.selectByItemId(itemId);
        return buildDetailView(item, headerEntity, routeEntities, scope);
    }

    /**
     * 单事务原子保存整款工艺路线（支持混合新增、逐行受控差异编辑及带版本逻辑删除）。
     *
     * <p>执行流程：步骤一 -> 若包含待删项则先校验独立删除权限 product:route:delete ->
     * 步骤二 -> 解析 PRODUCT_ITEM 范围并悲观锁定目标款号 ->
     * 步骤三 -> 锁定或并发兜底初始化审核头，校验未审核状态与头版本号，锁读全部既有路线 ->
     * 步骤四 -> 校验待删项归属/版本及将被清除的非空业务字段改权（含 0） ->
     * 步骤五 -> 逐行按 submittedFields 与字段改权合并新增/修改行，校验外部档案有效态、本款子款/款色及文件防盗绑 ->
     * 步骤六 -> 校验最终留存行同款五元组唯一；无任何变化直接返回，有变化时先删后改再插、递增头版本并投递 107 审计事件。</p>
     *
     * @param input 整款工艺路线保存参数
     * @return 保存后的最新整款工艺路线详情视图
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductItemRouteDetailVO saveRoutes(ProductItemRouteSaveDTO input) {
        Long itemId = input.getItemId();
        List<ProductItemRouteRowDTO> submittedRows = input.getRows() == null ? List.of() : input.getRows();
        List<ProductItemRouteSaveDTO.DeleteItem> deleteItems = input.getDeleteItems() == null ? List.of() : input.getDeleteItems();
        log.info("{} - 保存款工艺路线开始, itemId: {}", BIZ_NAME, itemId);

        // 含删除项时必须独立核验 product:route:delete 操作权限
        if (!deleteItems.isEmpty()) {
            requireRouteDeletePermission(itemId);
        }

        // 解析款号数据范围并锁定目标款号，确保越界或已删除款号不可写
        ResolvedDataScope scope = resolveItemScope();
        ProductItemEntity item = lockVisibleItem(itemId, scope, "保存款工艺路线");

        // 锁定或并发兜底创建审核头，并校验未审核状态与乐观锁版本号
        ProductItemRouteHeaderEntity existingHeader = productItemRouteHeaderDao.selectHeaderForUpdate(itemId);
        ProductItemRouteHeaderEntity header = lockOrInitHeaderForUpdate(existingHeader, itemId, input.getHeaderVersion(), "保存款工艺路线");
        assertHeaderUnchecked(header, "保存款工艺路线");
        // 单改动态字段也要推进审核头版本，避免与业务编辑相互覆盖。
        boolean fieldsChanged = pageFields.save("productItemRoute", itemId, input.getExtensions(), existingHeader == null);

        // 悲观锁定当前款号下全部既有未删除工艺路线
        List<ProductItemRouteEntity> existingRows = super.baseMapper.selectByItemIdForUpdate(itemId);
        Map<Long, ProductItemRouteEntity> existingById = existingRows.stream()
                .collect(Collectors.toMap(ProductItemRouteEntity::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));

        // 校验待删项无重复、归属当前款号、版本号匹配且具备全部被清除非空业务字段修改权
        Map<Long, ProductItemRouteEntity> toDeleteById = validateDeleteItems(deleteItems, existingById);

        // 预加载当前款号有效可见套装子款与本款未删除款色集合，避免逐行重复查库
        Map<Long, ProductItemEntity> validSubItems = loadValidVisibleSubItems(item, scope);
        Set<Long> validColorIds = loadActiveItemColorIds(itemId);

        // 计算默认递增排序号起点，供未提交序号的新增行分配
        int nextSortOrder = existingRows.stream()
                .mapToInt(row -> row.getSortOrder() == null ? 0 : row.getSortOrder())
                .max()
                .orElse(-1) + 1;

        // 追踪批内新增绑定的草稿文件，防止同一草稿文件在单次保存中被跨行或跨字段重复盗绑
        Set<Long> claimedDraftFiles = new HashSet<>();
        // 收集修改行、新增行及审计摘要变更项
        List<ProductItemRouteEntity> mergedUpdates = new ArrayList<>();
        Map<Long, ProductItemRouteEntity> originalForUpdate = new LinkedHashMap<>();
        List<ProductItemRouteEntity> toInsert = new ArrayList<>();
        Set<Long> seenUpdateIds = new HashSet<>();
        List<AuditFieldChange> auditChanges = new ArrayList<>();

        for (ProductItemRouteRowDTO rowInput : submittedRows) {
            if (rowInput.getId() == null) {
                // 处理新增行：校验必填字段修改权与关联档案有效态
                ProductItemRouteEntity created = buildNewRouteEntity(
                        item, rowInput, validSubItems, validColorIds, claimedDraftFiles);
                if (created.getSortOrder() == null) {
                    created.setSortOrder(nextSortOrder);
                }
                nextSortOrder = Math.max(nextSortOrder, created.getSortOrder() + 1);
                toInsert.add(created);
                auditChanges.add(AuditFieldChange.builder()
                        .field("routeCreate")
                        .label("新增工艺路线")
                        .after("outsourceId=" + created.getOutsourceId())
                        .build());
            } else {
                // 处理修改行：校验不重复、不与待删项冲突、归属本款及行版本号一致
                Long routeId = rowInput.getId();
                if (!seenUpdateIds.add(routeId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "提交列表中存在重复的工艺路线 ID",
                            "保存款工艺路线", String.valueOf(routeId));
                }
                if (toDeleteById.containsKey(routeId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "同一条工艺路线不能同时修改和删除",
                            "保存款工艺路线", String.valueOf(routeId));
                }
                ProductItemRouteEntity existing = existingById.get(routeId);
                if (existing == null) {
                    throw businessError(UserErrorCode.DATA_NOT_EXIST, "待修改工艺路线不存在或不属于当前款号",
                            "保存款工艺路线", String.valueOf(routeId));
                }
                if (rowInput.getVersion() == null || !Objects.equals(existing.getVersion(), rowInput.getVersion())) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工艺路线行数据已变更，请刷新后重试",
                            "保存款工艺路线", String.valueOf(routeId));
                }
                ProductItemRouteEntity merged = mergeUpdatedRouteEntity(
                        item, existing, rowInput, validSubItems, validColorIds);
                // 校验修改行全部受保护文件在 4 类字段中互不重叠且新绑文件不跨记录盗绑
                Set<Long> ownExistingFiles = collectAllFilesOfRoute(existing);
                List<Long> targetRouteFiles = collectAndAssertDisjointFiles(
                        merged.getImageFileIds(), merged.getColorImageFileIds(),
                        merged.getPositionImageFileIds(), merged.getAttachmentFileIds());
                verifyRouteFileBindings(targetRouteFiles, ownExistingFiles, existing.getId(), claimedDraftFiles);
                if (hasRouteFieldChanges(existing, merged) || rowInput.getRowExtensions() != null && !rowInput.getRowExtensions().isEmpty()) {
                    mergedUpdates.add(merged);
                    originalForUpdate.put(routeId, existing);
                    auditChanges.add(AuditFieldChange.builder()
                            .field("routeUpdate:" + routeId)
                            .label("修改工艺路线")
                            .before("version=" + existing.getVersion())
                            .after("outsourceId=" + merged.getOutsourceId())
                            .build());
                }
            }
        }

        for (ProductItemRouteEntity deletedRow : toDeleteById.values()) {
            auditChanges.add(AuditFieldChange.builder()
                    .field("routeDelete:" + deletedRow.getId())
                    .label("删除工艺路线")
                    .before("outsourceId=" + deletedRow.getOutsourceId())
                    .build());
        }

        // 无删除、无新增且全部修改行均无实际字段差异时直接返回最新视图，不递增版本号也不写审计日志
        if (!fieldsChanged && toDeleteById.isEmpty() && toInsert.isEmpty() && mergedUpdates.isEmpty()) {
            log.info("{} - 保存款工艺路线无实际变更, itemId: {}", BIZ_NAME, itemId);
            return buildDetailView(item, header, existingRows, scope);
        }

        // 汇总删除并更新后的最终留存路线集合，统一校验同款五元组唯一性
        List<ProductItemRouteEntity> finalRows = new ArrayList<>();
        Map<Long, ProductItemRouteEntity> updatedById = mergedUpdates.stream()
                .collect(Collectors.toMap(ProductItemRouteEntity::getId, Function.identity()));
        for (ProductItemRouteEntity row : existingRows) {
            if (toDeleteById.containsKey(row.getId())) {
                continue;
            }
            finalRows.add(updatedById.getOrDefault(row.getId(), row));
        }
        finalRows.addAll(toInsert);
        assertUniqueFiveTuples(finalRows, "保存款工艺路线");

        // 写库前复核当前会话有效性，确保注销或换代会话立即中止
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();

        try {
            // 第一步先执行软删除，提前释放同款五元组唯一键占用
            for (ProductItemRouteEntity deletedRow : toDeleteById.values()) {
                int affected = super.baseMapper.softDeleteByIdAndVersion(
                        deletedRow.getId(), itemId, deletedRow.getVersion(), operatorId, now);
                if (affected != EXPECTED_AFFECTED_ROWS) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工艺路线已变更，请刷新后重试",
                            "保存款工艺路线", String.valueOf(deletedRow.getId()));
                }
            }
            // 第二步逐行执行差异更新，显式置空被清空的可空列并触发 @Version 乐观锁
            for (ProductItemRouteEntity merged : mergedUpdates) {
                ProductItemRouteEntity before = originalForUpdate.get(merged.getId());
                persistUpdatedRoute(before, merged);
            }
            // 第三步批量插入新增行
            for (ProductItemRouteEntity created : toInsert) {
                super.save(created);
            }
            // 增量保存，未提交的老路线也保留其动态列。新路线用入库后分配的行键。
            var byId = submittedRows.stream().filter(r -> r.getId() != null)
                    .collect(Collectors.toMap(ProductItemRouteRowDTO::getId, Function.identity()));
            var patches = new ArrayList<ProductItemRouteRowDTO>();
            var oldKeys = new ArrayList<Long>();
            for (var old : existingRows) {
                if (toDeleteById.containsKey(old.getId())) continue;
                patches.add(byId.getOrDefault(old.getId(), new ProductItemRouteRowDTO()));
                oldKeys.add(old.getId());
            }
            for (var inputRow : submittedRows) if (inputRow.getId() == null) {
                patches.add(inputRow);
                oldKeys.add(null);
            }
            pageFields.saveRows("productItemRoute", itemId, "routes", patches, oldKeys,
                    finalRows.stream().map(ProductItemRouteEntity::getId).toList(), false);
            // 第四步递增审核头聚合版本号，确保并发写串行可感知
            int headerAffected = productItemRouteHeaderDao.incrementVersionIfUnchecked(
                    itemId, header.getVersion(), operatorId, now);
            if (headerAffected != EXPECTED_AFFECTED_ROWS) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "款工艺路线审核状态或版本已变更，请刷新后重试",
                        "保存款工艺路线", String.valueOf(itemId));
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST,
                    "同一款号下存在重复的（子款号、外发工序、工序部位、花型编码）工艺路线",
                    "保存款工艺路线", String.valueOf(itemId));
        }

        // 注册事务提交后投递 107 审计日志事件，确保回滚不产生脏日志
        publishAuditEventAfterCommit(itemId, DataChangeLogActionEnum.UPDATE, "保存款工艺路线", auditChanges);
        log.info("{} - 保存款工艺路线成功, itemId: {}", BIZ_NAME, itemId);

        // 重读最新审核头与有序未删除路线返回调用方
        ProductItemRouteHeaderEntity latestHeader = productItemRouteHeaderDao.selectById(itemId);
        List<ProductItemRouteEntity> latestRoutes = super.baseMapper.selectByItemId(itemId);
        return buildDetailView(item, latestHeader, latestRoutes, scope);
    }

    /**
     * 从源款号复制工艺路线到目标款号（支持追加或覆盖，按读写权过滤并按款色编码映射目标款色 ID）。
     *
     * <p>执行流程：步骤一 -> 校验源款与目标款不相同，且操作者具备必填外发工序查看与修改权 ->
     * 步骤二 -> 按主键升序锁定源款与目标款核验均在 PRODUCT_ITEM 范围内 ->
     * 步骤三 -> 读取源款路线并校验非空，锁或初始化目标款审核头并核验未审与版本号 ->
     * 步骤四 -> 覆盖模式且目标款已有路线时，核验目标既有路线全部被清除非空业务字段修改权 ->
     * 步骤五 -> 逐字段按源查+目标改权过滤、款色按编码映射目标款色 ID、子款按目标套装组成裁剪 ->
     * 步骤六 -> 校验最终五元组无冲突，写库并递增目标头版本，提交后投递 107 审计事件。</p>
     *
     * @param input 复制工艺路线请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void copyRoutes(ProductItemRouteCopyDTO input) {
        Long sourceItemId = input.getSourceItemId();
        Long targetItemId = input.getTargetItemId();
        boolean coverFlag = Boolean.TRUE.equals(input.getCoverFlag());
        if (Objects.equals(sourceItemId, targetItemId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "源款号与目标款号不能相同",
                    "复制款工艺路线", String.valueOf(targetItemId));
        }
        // 外发工序为路线核心必填字段，复制必须同时具备源查看权、目标修改权及外发工序查询权
        if (!canCopyField(FIELD_OUTSOURCE_ID) || !hasOperationPermission(ProcessEnums.PERM_OUTSOURCE_QUERY)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少外发工序查看、修改或查询权限，无法复制工艺路线",
                    "复制款工艺路线", String.valueOf(targetItemId));
        }
        log.info("{} - 复制款工艺路线开始, targetItemId: {}", BIZ_NAME, targetItemId);

        // 按主键升序加锁核验源款与目标款均处于当前用户 PRODUCT_ITEM 范围内，消除双款互拷死锁风险
        ResolvedDataScope scope = resolveItemScope();
        List<Long> sortedItemIds = sourceItemId < targetItemId
                ? List.of(sourceItemId, targetItemId)
                : List.of(targetItemId, sourceItemId);
        List<ProductItemEntity> lockedItems = productItemDao.lockItems(sortedItemIds, scope);
        Map<Long, ProductItemEntity> itemById = lockedItems.stream()
                .collect(Collectors.toMap(ProductItemEntity::getId, Function.identity()));
        ProductItemEntity sourceItem = itemById.get(sourceItemId);
        ProductItemEntity targetItem = itemById.get(targetItemId);
        if (sourceItem == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "源款号不存在或超出数据范围",
                    "复制款工艺路线", String.valueOf(sourceItemId));
        }
        if (targetItem == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "目标款号不存在或超出数据范围",
                    "复制款工艺路线", String.valueOf(targetItemId));
        }

        // 读取源款未删除工艺路线
        List<ProductItemRouteEntity> sourceRoutes = super.baseMapper.selectByItemId(sourceItemId);
        if (sourceRoutes == null || sourceRoutes.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "源款号没有可复制的工艺路线",
                    "复制款工艺路线", String.valueOf(sourceItemId));
        }

        // 锁定或初始化目标款审核头，校验未审核状态与期望头版本号
        ProductItemRouteHeaderEntity existingHeader = productItemRouteHeaderDao.selectHeaderForUpdate(targetItemId);
        ProductItemRouteHeaderEntity targetHeader = lockOrInitHeaderForUpdate(existingHeader,
                targetItemId, input.getTargetHeaderVersion(), "复制款工艺路线");
        assertHeaderUnchecked(targetHeader, "复制款工艺路线");
        if (existingHeader == null) pageFields.save("productItemRoute", targetItemId, null, true);

        // 锁读目标款既有未删除路线
        List<ProductItemRouteEntity> targetExisting = super.baseMapper.selectByItemIdForUpdate(targetItemId);

        // 覆盖模式且目标款已有路线时，逐行校验目标既有路线中全部将被清除的非空业务字段修改权（含 0/false）
        if (coverFlag && !targetExisting.isEmpty()) {
            for (ProductItemRouteEntity existingRow : targetExisting) {
                assertClearFieldPermissions(existingRow, "覆盖复制款工艺路线");
            }
        }

        // 预加载目标套装可见有效子款集合（仅目标为套装且有权查看套装组成时保留匹配子款）
        boolean canCopySubItem = canCopyField(FIELD_SUB_ITEM_ID)
                && fieldAccess.canView(RESOURCE_PRODUCT_ITEM, FIELD_ITEM_PARTS)
                && Boolean.TRUE.equals(targetItem.getSetFlag());
        Set<Long> targetValidSubItemIds = canCopySubItem
                ? loadValidVisibleSubItems(targetItem, scope).keySet()
                : Set.of();

        // 预加载源款色 ID -> 色号 与 目标款色 色号 -> ID 映射，实现跨款按色号精准映射
        boolean canCopyColors = canCopyField(FIELD_COLOR_IDS)
                && fieldAccess.canView(RESOURCE_PRODUCT_ITEM, FIELD_ITEM_COLORS);
        Map<Long, String> sourceColorCodeById = canCopyColors ? loadActiveColorCodeById(sourceItemId) : Map.of();
        Map<String, Long> targetColorIdByCode = canCopyColors ? loadActiveColorIdByCode(targetItemId) : Map.of();

        // 计算追加模式下的默认序号起点
        int fallbackSort = coverFlag ? 0 : targetExisting.stream()
                .mapToInt(r -> r.getSortOrder() == null ? 0 : r.getSortOrder())
                .max()
                .orElse(-1) + 1;

        // 工序部位复制需同时具备字段读写权与部位查询权限，缺权时过滤置空
        boolean canCopyPart = canCopyField(FIELD_PART_ID) && hasOperationPermission(ProcessEnums.PERM_PART_QUERY);

        List<ProductItemRouteEntity> copiedRows = new ArrayList<>(sourceRoutes.size());
        for (ProductItemRouteEntity src : sourceRoutes) {
            ProductItemRouteEntity copy = new ProductItemRouteEntity();
            copy.setItemId(targetItemId);
            // 子款仅在目标为套装且具备相同有效可见子款组成时保留，否则清空
            Long mappedSubItemId = (canCopySubItem && src.getSubItemId() != null && targetValidSubItemIds.contains(src.getSubItemId()))
                    ? src.getSubItemId()
                    : null;
            copy.setSubItemId(mappedSubItemId);
            copy.setSortOrder(canCopyField(FIELD_SORT_ORDER) && src.getSortOrder() != null ? src.getSortOrder() : fallbackSort++);
            copy.setOutsourceId(src.getOutsourceId());
            copy.setFactoryId(canCopyField(FIELD_FACTORY_ID) ? src.getFactoryId() : null);
            copy.setPartId(canCopyPart ? src.getPartId() : null);
            copy.setPatternCode(canCopyField(FIELD_PATTERN_CODE) ? normalizeRequiredEmptyText(src.getPatternCode()) : "");
            copy.setPatternName(canCopyField(FIELD_PATTERN_NAME) ? normalizeRequiredEmptyText(src.getPatternName()) : "");
            copy.setCurrencyId(canCopyField(FIELD_CURRENCY_ID) ? src.getCurrencyId() : null);
            copy.setExchangeRate(canCopyField(FIELD_EXCHANGE_RATE) ? src.getExchangeRate() : null);
            copy.setOriginalPrice(canCopyField(FIELD_ORIGINAL_PRICE) ? src.getOriginalPrice() : null);
            copy.setPrice(canCopyField(FIELD_PRICE) ? src.getPrice() : null);
            copy.setOtherCost(canCopyField(FIELD_OTHER_COST) ? src.getOtherCost() : null);
            // 成衣颜色按源款色编码匹配目标款色编码并转换为目标款 product_item_color.id
            copy.setColorIds(mapColorIdsByCode(src.getColorIds(), sourceColorCodeById, targetColorIdByCode));
            copy.setCraftRemark(canCopyField(FIELD_CRAFT_REMARK) ? normalizeRequiredEmptyText(src.getCraftRemark()) : "");
            copy.setRemark(canCopyField(FIELD_REMARK) ? normalizeRequiredEmptyText(src.getRemark()) : "");
            // 4 类受保护文件关联仅在操作者同时具备源查看权与目标修改权时复制
            copy.setImageFileIds(canCopyField(FIELD_IMAGE_FILE_IDS) ? copyIdList(src.getImageFileIds()) : List.of());
            copy.setColorImageFileIds(canCopyField(FIELD_COLOR_IMAGE_FILE_IDS) ? copyIdList(src.getColorImageFileIds()) : List.of());
            copy.setPositionImageFileIds(canCopyField(FIELD_POSITION_IMAGE_FILE_IDS) ? copyIdList(src.getPositionImageFileIds()) : List.of());
            copy.setAttachmentFileIds(canCopyField(FIELD_ATTACHMENT_FILE_IDS) ? copyIdList(src.getAttachmentFileIds()) : List.of());
            copy.setVersion(INITIAL_VERSION);
            copy.setDeleted(DeletedEnum.NOT_DELETED.getValue());
            copiedRows.add(copy);
        }

        // 校验最终路线集合同款五元组不冲突（追加模式联合既有行检查，覆盖模式检查批内冲突）
        List<ProductItemRouteEntity> finalRows = new ArrayList<>();
        if (!coverFlag) {
            finalRows.addAll(targetExisting);
        }
        finalRows.addAll(copiedRows);
        assertUniqueFiveTuples(finalRows, "复制款工艺路线");

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();

        try {
            if (coverFlag && !targetExisting.isEmpty()) {
                super.baseMapper.softDeleteByItemId(targetItemId, operatorId, now);
            }
            for (ProductItemRouteEntity copy : copiedRows) {
                super.save(copy);
            }
            var incoming = sourceRoutes.stream().map(src -> {
                var dto = new ProductItemRouteRowDTO();
                dto.setId(src.getId());
                return dto;
            }).toList();
            pageFields.fillRows("productItemRoute", sourceItemId, "routes", incoming, ProductItemRouteRowDTO::getId);
            var patches = new ArrayList<ProductItemRouteRowDTO>();
            var oldKeys = new ArrayList<Long>();
            if (!coverFlag) for (var old : targetExisting) {
                oldKeys.add(old.getId());
                patches.add(new ProductItemRouteRowDTO());
            }
            for (var src : incoming) {
                if (src.getRowExtensions() != null) src.setRowExtensions(src.getRowExtensions().entrySet().stream()
                        .filter(e -> fieldAccess.canEdit("productItemRoute", e.getKey() + "_new"))
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
                patches.add(src);
                oldKeys.add(null);
            }
            pageFields.saveRows("productItemRoute", targetItemId, "routes", patches, oldKeys,
                    finalRows.stream().map(ProductItemRouteEntity::getId).toList(), false);
            int headerAffected = productItemRouteHeaderDao.incrementVersionIfUnchecked(
                    targetItemId, targetHeader.getVersion(), operatorId, now);
            if (headerAffected != EXPECTED_AFFECTED_ROWS) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "目标款工艺路线状态或版本已变更，请刷新后重试",
                        "复制款工艺路线", String.valueOf(targetItemId));
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST,
                    "复制后的工艺路线存在重复的（子款号、外发工序、工序部位、花型编码）组合",
                    "复制款工艺路线", String.valueOf(targetItemId));
        }

        List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                .field("copyRoutes")
                .label(coverFlag ? "覆盖复制工艺路线" : "追加复制工艺路线")
                .before("sourceItemId=" + sourceItemId)
                .after("copiedCount=" + copiedRows.size())
                .build());
        publishAuditEventAfterCommit(targetItemId, DataChangeLogActionEnum.UPDATE,
                coverFlag ? "覆盖复制款工艺路线" : "追加复制款工艺路线", changes);
        log.info("{} - 复制款工艺路线成功, targetItemId: {}", BIZ_NAME, targetItemId);
    }

    /**
     * 审核指定款号工艺路线并锁定编辑（要求至少存在 1 条未删除路线，执行条件状态流转防重）。
     *
     * <p>执行流程：步骤一 -> 校验目标款号处于 PRODUCT_ITEM 范围 ->
     * 步骤二 -> 悲观锁定审核头，核验存在、未审核状态与版本号 ->
     * 步骤三 -> 锁检至少存在 1 条未删除路线 ->
     * 步骤四 -> 复核会话，执行带前置状态与版本的条件更新，提交后发布 107 审计事件并返回最新审核头。</p>
     *
     * @param input 审核定位参数
     * @return 最新聚合审核头视图
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductItemRouteHeaderVO audit(ProductItemRouteAuditDTO input) {
        Long itemId = input.getItemId();
        log.info("{} - 审核款工艺路线开始, itemId: {}", BIZ_NAME, itemId);
        ResolvedDataScope scope = resolveItemScope();
        loadVisibleItem(itemId, scope, "审核款工艺路线");

        ProductItemRouteHeaderEntity header = productItemRouteHeaderDao.selectHeaderForUpdate(itemId);
        if (header == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "款号尚无工艺路线，不能审核",
                    "审核款工艺路线", String.valueOf(itemId));
        }
        if (!Objects.equals(header.getVersion(), input.getHeaderVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "款工艺路线版本已变更，请刷新后重试",
                    "审核款工艺路线", String.valueOf(itemId));
        }
        if (!ProductArchiveEnums.RouteCheckState.UNCHECKED.equalsValue(header.getCheckState())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "款工艺路线已审核，请勿重复审核",
                    "审核款工艺路线", String.valueOf(itemId));
        }

        // 锁读该款全部未删除路线，严禁对空路线款号执行审核
        List<ProductItemRouteEntity> routes = super.baseMapper.selectByItemIdForUpdate(itemId);
        if (routes == null || routes.isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "款号尚无工艺路线，不能审核",
                    "审核款工艺路线", String.valueOf(itemId));
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        int affected = productItemRouteHeaderDao.conditionalUpdateAudit(
                itemId,
                ProductArchiveEnums.RouteCheckState.UNCHECKED.getValue(),
                ProductArchiveEnums.RouteCheckState.CHECKED.getValue(),
                operatorId,
                now,
                header.getVersion(),
                operatorId,
                now
        );
        if (affected != EXPECTED_AFFECTED_ROWS) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "款工艺路线审核状态已变更，请刷新后重试",
                    "审核款工艺路线", String.valueOf(itemId));
        }

        List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                .field("checkState")
                .label("审核状态")
                .before(ProductArchiveEnums.RouteCheckState.UNCHECKED.getDesc())
                .after(ProductArchiveEnums.RouteCheckState.CHECKED.getDesc())
                .build());
        publishAuditEventAfterCommit(itemId, DataChangeLogActionEnum.UPDATE, "审核款工艺路线", changes);
        log.info("{} - 审核款工艺路线成功, itemId: {}", BIZ_NAME, itemId);

        ProductItemRouteHeaderEntity updated = new ProductItemRouteHeaderEntity();
        updated.setItemId(itemId);
        updated.setCheckState(ProductArchiveEnums.RouteCheckState.CHECKED.getValue());
        updated.setCheckBy(operatorId);
        updated.setCheckTime(now);
        updated.setVersion(header.getVersion() + 1);
        return buildHeaderView(itemId, updated);
    }

    /**
     * 撤消审核指定款号工艺路线并解锁编辑（清空审核人与审核时间，执行条件状态流转防重）。
     *
     * <p>执行流程：步骤一 -> 校验目标款号处于 PRODUCT_ITEM 范围 ->
     * 步骤二 -> 悲观锁定审核头，核验存在、已审核状态与版本号 ->
     * 步骤三 -> 复核会话，执行带前置状态与版本的条件更新清空审核人/时间，提交后发布 107 审计事件并返回最新审核头。</p>
     *
     * @param input 撤审定位参数
     * @return 最新聚合审核头视图
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductItemRouteHeaderVO unaudit(ProductItemRouteAuditDTO input) {
        Long itemId = input.getItemId();
        log.info("{} - 撤消审核款工艺路线开始, itemId: {}", BIZ_NAME, itemId);
        ResolvedDataScope scope = resolveItemScope();
        loadVisibleItem(itemId, scope, "撤消审核款工艺路线");

        ProductItemRouteHeaderEntity header = productItemRouteHeaderDao.selectHeaderForUpdate(itemId);
        if (header == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "款工艺路线审核记录不存在",
                    "撤消审核款工艺路线", String.valueOf(itemId));
        }
        if (!Objects.equals(header.getVersion(), input.getHeaderVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "款工艺路线版本已变更，请刷新后重试",
                    "撤消审核款工艺路线", String.valueOf(itemId));
        }
        if (!ProductArchiveEnums.RouteCheckState.CHECKED.equalsValue(header.getCheckState())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "款工艺路线未审核，无法撤消审核",
                    "撤消审核款工艺路线", String.valueOf(itemId));
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        int affected = productItemRouteHeaderDao.conditionalUpdateAudit(
                itemId,
                ProductArchiveEnums.RouteCheckState.CHECKED.getValue(),
                ProductArchiveEnums.RouteCheckState.UNCHECKED.getValue(),
                null,
                null,
                header.getVersion(),
                operatorId,
                now
        );
        if (affected != EXPECTED_AFFECTED_ROWS) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "款工艺路线审核状态已变更，请刷新后重试",
                    "撤消审核款工艺路线", String.valueOf(itemId));
        }

        List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                .field("checkState")
                .label("审核状态")
                .before(ProductArchiveEnums.RouteCheckState.CHECKED.getDesc())
                .after(ProductArchiveEnums.RouteCheckState.UNCHECKED.getDesc())
                .build());
        publishAuditEventAfterCommit(itemId, DataChangeLogActionEnum.UPDATE, "撤消审核款工艺路线", changes);
        log.info("{} - 撤消审核款工艺路线成功, itemId: {}", BIZ_NAME, itemId);

        ProductItemRouteHeaderEntity updated = new ProductItemRouteHeaderEntity();
        updated.setItemId(itemId);
        updated.setCheckState(ProductArchiveEnums.RouteCheckState.UNCHECKED.getValue());
        updated.setCheckBy(null);
        updated.setCheckTime(null);
        updated.setVersion(header.getVersion() + 1);
        return buildHeaderView(itemId, updated);
    }

    /**
     * 经业务鉴权后流式读取款工艺路线受保护文件（支持草稿上传人本人或已绑定记录范围与字段查看权校验）。
     *
     * <p>执行流程：步骤一 -> 校验文件 ID 合法性、复核会话并校验文件归属 item-route/ 受保护目录 ->
     * 步骤二 -> 反查绑定路线：无绑定时校验草稿上传人本人；已绑定时核验至少一条所属款号处于 PRODUCT_ITEM 范围且具备对应文件字段查看权 ->
     * 步骤三 -> 调用 fileStorageService.openStream 输出安全响应流。</p>
     *
     * @param fileId   公共文件主键 ID
     * @param download 是否以附件下载头输出
     * @param response HTTP 响应对象
     * @throws IOException 读取存储流或写出响应失败时抛出
     */
    @Override
    public void streamFile(Long fileId, boolean download, HttpServletResponse response) throws IOException {
        if (fileId == null || fileId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "文件 ID 不合法", "读取款工艺路线文件", String.valueOf(fileId));
        }
        RequestUtil.verifyCurrentSession();
        FileEntity file = fileDao.selectById(fileId);
        if (file == null
                || DeletedEnum.DELETED.equalsValue(file.getDeleted())
                || !FileFolderTypeEnum.PRODUCT_TECH_ARCHIVE.equalsValue(file.getFolderType())
                || !FileFolderTypeEnum.isProductItemRouteKey(file.getFileKey())) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "文件不存在或不属于款工艺路线受保护目录",
                    "读取款工艺路线文件", String.valueOf(fileId));
        }

        // 反查绑定记录以区分草稿上传人校验与已绑定款号范围/字段查看权校验
        List<ProductItemRouteEntity> bindings = super.baseMapper.selectByFileId(fileId);
        if (bindings == null || bindings.isEmpty()) {
            Long currentUserId = RequestUtil.getRequestUserId();
            if (currentUserId == null || !Objects.equals(file.getCreateBy(), currentUserId)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "无权访问他人上传的草稿文件",
                        "读取款工艺路线文件", String.valueOf(fileId));
            }
        } else {
            // 仅认可处于当前用户 PRODUCT_ITEM 数据范围内的绑定款号
            Set<Long> boundItemIds = bindings.stream()
                    .map(ProductItemRouteEntity::getItemId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            ResolvedDataScope scope = resolveItemScope();
            List<Long> visibleIds = boundItemIds.isEmpty()
                    ? List.of()
                    : super.baseMapper.selectVisibleItemIds(boundItemIds, scope);
            Set<Long> visibleItemSet = new HashSet<>(visibleIds == null ? List.of() : visibleIds);

            boolean canViewImages = fieldAccess.canView(RESOURCE_ROUTE, FIELD_IMAGE_FILE_IDS);
            boolean canViewColorImages = fieldAccess.canView(RESOURCE_ROUTE, FIELD_COLOR_IMAGE_FILE_IDS);
            boolean canViewPositionImages = fieldAccess.canView(RESOURCE_ROUTE, FIELD_POSITION_IMAGE_FILE_IDS);
            boolean canViewAttachments = fieldAccess.canView(RESOURCE_ROUTE, FIELD_ATTACHMENT_FILE_IDS);

            boolean allowed = false;
            for (ProductItemRouteEntity route : bindings) {
                if (!visibleItemSet.contains(route.getItemId())) {
                    continue;
                }
                if ((canViewImages && safeList(route.getImageFileIds()).contains(fileId))
                        || (canViewColorImages && safeList(route.getColorImageFileIds()).contains(fileId))
                        || (canViewPositionImages && safeList(route.getPositionImageFileIds()).contains(fileId))
                        || (canViewAttachments && safeList(route.getAttachmentFileIds()).contains(fileId))) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) {
                throw businessError(UserErrorCode.NO_PERMISSION, "当前账号无权查看该款工艺路线文件",
                        "读取款工艺路线文件", String.valueOf(fileId));
            }
        }

        log.info("{} - 流式读取款工艺路线受保护文件, fileId: {}", BIZ_NAME, fileId);
        writeProtectedStream(file, download, response);
    }

    /**
     * 分页查询指定款号工艺路线的受控变更摘要日志（强制绑定业务类型 107 并校验 {@code PRODUCT_ITEM} 范围）。
     *
     * <p>执行流程：步骤一 -> 校验款号主键合法性、复核会话并校验款号在 PRODUCT_ITEM 范围内 ->
     * 步骤二 -> 强制绑定业务类型 107 与 targetDataId 执行分页查询 ->
     * 步骤三 -> 按 systemUser.realName 裁剪操作人姓名，非管理员清除操作人主键后返回。</p>
     *
     * @param itemId 所属款号主键 ID
     * @param query  日志分页与筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @Override
    public PageResult<ProductItemRouteLogVO> queryLogs(Long itemId, DataChangeLogQueryDTO query) {
        if (itemId == null || itemId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "款号 ID 不合法", "查询变更日志", String.valueOf(itemId));
        }
        RequestUtil.verifyCurrentSession();
        ResolvedDataScope scope = resolveItemScope();
        loadVisibleItem(itemId, scope, "查询变更日志");

        DataChangeLogQueryDTO safeQuery = copySafeLogQuery(query, DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_ROUTE_VALUE, itemId);
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);

        boolean canViewOperatorName = fieldAccess.canView(RESOURCE_SYSTEM_USER, FIELD_REAL_NAME);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean includeOperatorId = canViewOperatorName
                && currentUser != null
                && Boolean.TRUE.equals(currentUser.getAdministratorFlag());

        List<ProductItemRouteLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            ProductItemRouteLogVO vo = new ProductItemRouteLogVO();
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

    /** 构造整款工艺路线详情视图（聚合款号信息、审核头、路线行与授权裁剪后的本款子款及款色候选）。 */
    private ProductItemRouteDetailVO buildDetailView(ProductItemEntity item,
                                                     ProductItemRouteHeaderEntity headerEntity,
                                                     List<ProductItemRouteEntity> routeEntities,
                                                     ResolvedDataScope scope) {
        ProductItemRouteDetailVO detail = new ProductItemRouteDetailVO();
        detail.setItemId(item.getId());
        detail.setItemCode(item.getCode());
        detail.setItemName(item.getName());
        detail.setSetFlag(Boolean.TRUE.equals(item.getSetFlag()));
        detail.setHeader(buildHeaderView(item.getId(), headerEntity));

        // 依据 productItem.parts 与 productItemRoute.subItemId 双重授权准备本款可见子款映射
        boolean canViewSubItem = fieldAccess.canView(RESOURCE_ROUTE, FIELD_SUB_ITEM_ID)
                && fieldAccess.canView(RESOURCE_PRODUCT_ITEM, FIELD_ITEM_PARTS);
        Map<Long, ProductItemEntity> visibleSubItemMap = canViewSubItem && Boolean.TRUE.equals(item.getSetFlag())
                ? loadValidVisibleSubItems(item, scope)
                : Map.of();

        // 依据 productItem.colors 与 productItemRoute.colorIds 双重授权准备本款款色映射（绝不依赖 productColor）
        boolean canViewColors = fieldAccess.canView(RESOURCE_ROUTE, FIELD_COLOR_IDS)
                && fieldAccess.canView(RESOURCE_PRODUCT_ITEM, FIELD_ITEM_COLORS);
        List<ProductItemColorEntity> activeColors = canViewColors ? loadActiveItemColors(item.getId()) : List.of();
        Map<Long, ProductItemColorEntity> colorById = activeColors.stream()
                .collect(Collectors.toMap(ProductItemColorEntity::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));

        List<ProductItemRouteEntity> safeEntities = routeEntities == null ? List.of() : routeEntities;
        List<ProductItemRouteVO> routeViews = buildRouteViews(safeEntities, canViewSubItem, visibleSubItemMap, canViewColors, colorById);
        pageFields.fillRows("productItemRoute", item.getId(), "routes", routeViews, ProductItemRouteVO::getId);
        detail.setRoutes(routeViews);

        // 仅套装且具备双重授权时返回子款候选，否则省略
        if (canViewSubItem && Boolean.TRUE.equals(item.getSetFlag())) {
            List<ProductItemRouteDetailVO.SubItemOptionVO> subOptions = new ArrayList<>(visibleSubItemMap.size());
            for (ProductItemEntity child : visibleSubItemMap.values()) {
                ProductItemRouteDetailVO.SubItemOptionVO opt = new ProductItemRouteDetailVO.SubItemOptionVO();
                opt.setId(child.getId());
                opt.setCode(child.getCode());
                opt.setName(child.getName());
                subOptions.add(opt);
            }
            detail.setSubItemOptions(subOptions);
        } else {
            detail.setSubItemOptions(null);
        }

        // 仅具备 productItem.colors 与 productItemRoute.colorIds 双重查看权时返回本款款色候选
        if (canViewColors) {
            List<ProductItemRouteDetailVO.ColorOptionVO> colorOptions = new ArrayList<>(activeColors.size());
            for (ProductItemColorEntity color : activeColors) {
                ProductItemRouteDetailVO.ColorOptionVO opt = new ProductItemRouteDetailVO.ColorOptionVO();
                opt.setId(color.getId());
                opt.setCode(color.getCode());
                opt.setName(color.getName());
                colorOptions.add(opt);
            }
            detail.setColorOptions(colorOptions);
        } else {
            detail.setColorOptions(null);
        }
        return detail;
    }

    /** 组装聚合审核头视图，严格按人员信息输出规范处理审核人主键与姓名。 */
    private ProductItemRouteHeaderVO buildHeaderView(Long itemId, ProductItemRouteHeaderEntity headerEntity) {
        ProductItemRouteHeaderVO header = new ProductItemRouteHeaderVO();
        header.setItemId(itemId);
        if (headerEntity == null) {
            header.setCheckState(ProductArchiveEnums.RouteCheckState.UNCHECKED.getValue());
            header.setVersion(INITIAL_VERSION);
            return header;
        }
        header.setCheckState(headerEntity.getCheckState() == null
                ? ProductArchiveEnums.RouteCheckState.UNCHECKED.getValue()
                : headerEntity.getCheckState());
        header.setCheckTime(headerEntity.getCheckTime());
        header.setVersion(headerEntity.getVersion() == null ? INITIAL_VERSION : headerEntity.getVersion());

        boolean canViewCheckBy = fieldAccess.canView(RESOURCE_ROUTE, FIELD_CHECK_BY);
        Long checkById = headerEntity.getCheckBy();
        if (canViewCheckBy && checkById != null && checkById > 0) {
            UserEntity checker = userService.getById(checkById);
            header.setCheckByName(checker == null ? null : checker.getRealName());
            RequestUser actor = RequestUtil.getRequestUser();
            boolean showCheckById = actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag());
            header.setCheckBy(showCheckById ? checkById : null);
        } else {
            header.setCheckBy(null);
            header.setCheckByName(null);
        }
        return header;
    }

    /** 批量转换并回填工艺路线明细行视图（零 N+1 查询，按权限裁剪子款、款色、关联码名及受保护文件元数据）。 */
    private List<ProductItemRouteVO> buildRouteViews(List<ProductItemRouteEntity> entities,
                                                     boolean canViewSubItem,
                                                     Map<Long, ProductItemEntity> visibleSubItemMap,
                                                     boolean canViewColors,
                                                     Map<Long, ProductItemColorEntity> colorById) {
        if (entities.isEmpty()) {
            return List.of();
        }
        Set<Long> outsourceIds = new LinkedHashSet<>();
        Set<Long> factoryIds = new LinkedHashSet<>();
        Set<Long> partIds = new LinkedHashSet<>();
        Set<Long> currencyIds = new LinkedHashSet<>();

        for (ProductItemRouteEntity entity : entities) {
            if (entity.getOutsourceId() != null) {
                outsourceIds.add(entity.getOutsourceId());
            }
            if (entity.getFactoryId() != null) {
                factoryIds.add(entity.getFactoryId());
            }
            if (entity.getPartId() != null) {
                partIds.add(entity.getPartId());
            }
            if (entity.getCurrencyId() != null) {
                currencyIds.add(entity.getCurrencyId());
            }
        }

        // 批量加载外发工序、加工厂、工序部位与币种基础展示列（历史停用或过期记录允许正常回显）
        Map<Long, ProcessOutsourceEntity> outsourceMap = loadOutsourceMap(outsourceIds);
        Map<Long, PartnerArchiveEntity> factoryMap = loadFactoryMap(factoryIds);
        Map<Long, ProcessPartEntity> partMap = loadPartMap(partIds);
        Map<Long, BasicCurrencyEntity> currencyMap = loadCurrencyMap(currencyIds);

        List<ProductItemRouteVO> views = new ArrayList<>(entities.size());
        for (ProductItemRouteEntity entity : entities) {
            ProductItemRouteVO vo = BeanUtil.copy(entity, ProductItemRouteVO.class);

            // 子款号回显必须同时具备 productItemRoute.subItemId 与 productItem.parts 查看权且在可见子款集合内
            if (canViewSubItem && entity.getSubItemId() != null) {
                ProductItemEntity child = visibleSubItemMap.get(entity.getSubItemId());
                if (child != null) {
                    vo.setSubItemId(child.getId());
                    vo.setSubItemCode(child.getCode());
                    vo.setSubItemName(child.getName());
                } else {
                    vo.setSubItemId(null);
                    vo.setSubItemCode(null);
                    vo.setSubItemName(null);
                }
            } else {
                vo.setSubItemId(null);
                vo.setSubItemCode(null);
                vo.setSubItemName(null);
            }

            // 外发工序展示列回填
            ProcessOutsourceEntity outsource = entity.getOutsourceId() == null ? null : outsourceMap.get(entity.getOutsourceId());
            if (outsource != null) {
                vo.setOutsourceCode(outsource.getCode());
                vo.setOutsourceName(outsource.getName());
                vo.setOutsourceType(outsource.getOutsourceType());
            }

            // 加工厂展示列回填
            PartnerArchiveEntity factory = entity.getFactoryId() == null ? null : factoryMap.get(entity.getFactoryId());
            if (factory != null) {
                vo.setFactoryCode(factory.getCode());
                vo.setFactoryName(factory.getName());
            }

            // 工序部位展示列回填
            ProcessPartEntity part = entity.getPartId() == null ? null : partMap.get(entity.getPartId());
            if (part != null) {
                vo.setPartCode(part.getCode());
                vo.setPartName(part.getName());
            }

            // 币种展示列回填
            BasicCurrencyEntity currency = entity.getCurrencyId() == null ? null : currencyMap.get(entity.getCurrencyId());
            if (currency != null) {
                vo.setCurrencyCode(currency.getCode());
                vo.setCurrencyName(currency.getName());
            }

            // 成衣颜色仅按 productItemRoute.colorIds + productItem.colors 授权，不映射 productColor
            if (canViewColors) {
                List<Long> ids = safeList(entity.getColorIds());
                vo.setColorIds(ids);
                List<String> names = new ArrayList<>(ids.size());
                for (Long colorId : ids) {
                    ProductItemColorEntity color = colorById.get(colorId);
                    if (color != null) {
                        names.add(StringUtils.isNotBlank(color.getName()) ? color.getName() : color.getCode());
                    }
                }
                vo.setColorNames(names);
            } else {
                vo.setColorIds(null);
                vo.setColorNames(null);
            }
            views.add(vo);
        }

        // 批量填充审计人姓名（详情模式仅超管保留审计人员主键）与 4 类受保护文件元数据
        userService.fillAuditNames(views, RESOURCE_ROUTE, true);
        fillRouteFileMetadata(views);
        return views;
    }

    /** 构造新增工艺路线持久化实体，严格按字段修改权与有效态规则校验。 */
    private ProductItemRouteEntity buildNewRouteEntity(ProductItemEntity item,
                                                       ProductItemRouteRowDTO rowInput,
                                                       Map<Long, ProductItemEntity> validSubItems,
                                                       Set<Long> validColorIds,
                                                       Set<Long> claimedDraftFiles) {
        // 外发工序为路线核心必填字段，新增行必须具备修改权并传入有效启用外发工序
        if (!fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_OUTSOURCE_ID)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少外发工序字段修改权限，无法新增工艺路线",
                    "保存款工艺路线", String.valueOf(item.getId()));
        }
        if (rowInput.getOutsourceId() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "外发工序不能为空",
                    "保存款工艺路线", String.valueOf(item.getId()));
        }
        verifyEnabledOutsource(rowInput.getOutsourceId(), "保存款工艺路线");

        ProductItemRouteEntity entity = new ProductItemRouteEntity();
        entity.setItemId(item.getId());
        entity.setOutsourceId(rowInput.getOutsourceId());

        // 子款号仅在提交、具备修改权与 productItem.parts 查看权时采纳
        Long subItemId = null;
        if (rowInput.isSubmitted(FIELD_SUB_ITEM_ID)
                && canWriteSubItem()
                && rowInput.getSubItemId() != null) {
            verifySubItem(item, rowInput.getSubItemId(), validSubItems, "保存款工艺路线");
            subItemId = rowInput.getSubItemId();
        }
        entity.setSubItemId(subItemId);

        // 序号允许 0，未提交或无改权时留空交由调用方分配顺延默认序号
        Integer sortOrder = (rowInput.isSubmitted(FIELD_SORT_ORDER)
                && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_SORT_ORDER))
                ? rowInput.getSortOrder()
                : null;
        entity.setSortOrder(sortOrder);

        // 加工厂、工序部位、币种在新选非空时校验有效/启用态与来源引用权
        Long factoryId = null;
        if (rowInput.isSubmitted(FIELD_FACTORY_ID)
                && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_FACTORY_ID)
                && rowInput.getFactoryId() != null) {
            partnerArchiveService.referenceName(PartnerArchiveEnum.FACTORY, rowInput.getFactoryId());
            factoryId = rowInput.getFactoryId();
        }
        entity.setFactoryId(factoryId);

        Long partId = null;
        if (rowInput.isSubmitted(FIELD_PART_ID)
                && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_PART_ID)
                && rowInput.getPartId() != null) {
            verifyEnabledPart(rowInput.getPartId(), "保存款工艺路线");
            partId = rowInput.getPartId();
        }
        entity.setPartId(partId);

        entity.setPatternCode(rowInput.isSubmitted(FIELD_PATTERN_CODE) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_PATTERN_CODE)
                ? normalizeRequiredEmptyText(rowInput.getPatternCode()) : "");
        entity.setPatternName(rowInput.isSubmitted(FIELD_PATTERN_NAME) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_PATTERN_NAME)
                ? normalizeRequiredEmptyText(rowInput.getPatternName()) : "");

        Long currencyId = null;
        if (rowInput.isSubmitted(FIELD_CURRENCY_ID)
                && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_CURRENCY_ID)
                && rowInput.getCurrencyId() != null) {
            basicCurrencyService.verifyReference(rowInput.getCurrencyId());
            currencyId = rowInput.getCurrencyId();
        }
        entity.setCurrencyId(currencyId);

        entity.setExchangeRate(rowInput.isSubmitted(FIELD_EXCHANGE_RATE) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_EXCHANGE_RATE)
                ? rowInput.getExchangeRate() : null);
        entity.setOriginalPrice(rowInput.isSubmitted(FIELD_ORIGINAL_PRICE) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_ORIGINAL_PRICE)
                ? rowInput.getOriginalPrice() : null);
        entity.setPrice(rowInput.isSubmitted(FIELD_PRICE) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_PRICE)
                ? rowInput.getPrice() : null);
        entity.setOtherCost(rowInput.isSubmitted(FIELD_OTHER_COST) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_OTHER_COST)
                ? rowInput.getOtherCost() : null);

        // 成衣颜色需同时具备 productItemRoute.colorIds 修改权与 productItem.colors 查看权
        List<Long> colorIds = List.of();
        if (rowInput.isSubmitted(FIELD_COLOR_IDS) && canWriteColors()) {
            colorIds = deduplicateIds(rowInput.getColorIds());
            verifyItemColors(colorIds, validColorIds, "保存款工艺路线");
        }
        entity.setColorIds(colorIds);

        entity.setCraftRemark(rowInput.isSubmitted(FIELD_CRAFT_REMARK) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_CRAFT_REMARK)
                ? normalizeRequiredEmptyText(rowInput.getCraftRemark()) : "");
        entity.setRemark(rowInput.isSubmitted(FIELD_REMARK) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_REMARK)
                ? normalizeRequiredEmptyText(rowInput.getRemark()) : "");

        // 4 类受保护文件按修改权采集、有序去重、校验互不重叠并锁查防盗绑
        List<Long> imageFileIds = rowInput.isSubmitted(FIELD_IMAGE_FILE_IDS) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_IMAGE_FILE_IDS)
                ? deduplicateIds(rowInput.getImageFileIds()) : List.of();
        List<Long> colorImageFileIds = rowInput.isSubmitted(FIELD_COLOR_IMAGE_FILE_IDS) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_COLOR_IMAGE_FILE_IDS)
                ? deduplicateIds(rowInput.getColorImageFileIds()) : List.of();
        List<Long> positionImageFileIds = rowInput.isSubmitted(FIELD_POSITION_IMAGE_FILE_IDS) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_POSITION_IMAGE_FILE_IDS)
                ? deduplicateIds(rowInput.getPositionImageFileIds()) : List.of();
        List<Long> attachmentFileIds = rowInput.isSubmitted(FIELD_ATTACHMENT_FILE_IDS) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_ATTACHMENT_FILE_IDS)
                ? deduplicateIds(rowInput.getAttachmentFileIds()) : List.of();

        List<Long> allTargetFiles = collectAndAssertDisjointFiles(
                imageFileIds, colorImageFileIds, positionImageFileIds, attachmentFileIds);
        verifyRouteFileBindings(allTargetFiles, Set.of(), null, claimedDraftFiles);

        entity.setImageFileIds(imageFileIds);
        entity.setColorImageFileIds(colorImageFileIds);
        entity.setPositionImageFileIds(positionImageFileIds);
        entity.setAttachmentFileIds(attachmentFileIds);
        entity.setVersion(INITIAL_VERSION);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return entity;
    }

    /** 逐字段按 submittedFields 与字段改权合并修改行（省略与无权夹带保留原值，变更关联时校验新值有效态）。 */
    private ProductItemRouteEntity mergeUpdatedRouteEntity(ProductItemEntity item,
                                                           ProductItemRouteEntity existing,
                                                           ProductItemRouteRowDTO rowInput,
                                                           Map<Long, ProductItemEntity> validSubItems,
                                                           Set<Long> validColorIds) {
        ProductItemRouteEntity target = new ProductItemRouteEntity();
        target.setId(existing.getId());
        target.setItemId(existing.getItemId());
        target.setVersion(existing.getVersion());
        target.setDeleted(existing.getDeleted());

        // 子款号合并（仅变更且非空时校验套装归属与可见子款）
        Long nextSubItemId = existing.getSubItemId();
        if (rowInput.isSubmitted(FIELD_SUB_ITEM_ID) && canWriteSubItem()) {
            nextSubItemId = rowInput.getSubItemId();
            if (nextSubItemId != null && !Objects.equals(nextSubItemId, existing.getSubItemId())) {
                verifySubItem(item, nextSubItemId, validSubItems, "保存款工艺路线");
            }
        }
        target.setSubItemId(nextSubItemId);

        // 序号合并（0 为有效非空值，不允许清空为 null）
        Integer nextSortOrder = existing.getSortOrder() == null ? 0 : existing.getSortOrder();
        if (rowInput.isSubmitted(FIELD_SORT_ORDER) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_SORT_ORDER)) {
            if (rowInput.getSortOrder() == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "序号不能为空",
                        "保存款工艺路线", String.valueOf(existing.getId()));
            }
            nextSortOrder = rowInput.getSortOrder();
        }
        target.setSortOrder(nextSortOrder);

        // 外发工序合并（不可清空，变更时校验启用态，未变更允许保留历史停用外发工序）
        Long nextOutsourceId = existing.getOutsourceId();
        if (rowInput.isSubmitted(FIELD_OUTSOURCE_ID) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_OUTSOURCE_ID)) {
            if (rowInput.getOutsourceId() == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "外发工序不能为空",
                        "保存款工艺路线", String.valueOf(existing.getId()));
            }
            nextOutsourceId = rowInput.getOutsourceId();
            if (!Objects.equals(nextOutsourceId, existing.getOutsourceId())) {
                verifyEnabledOutsource(nextOutsourceId, "保存款工艺路线");
            }
        }
        target.setOutsourceId(nextOutsourceId);

        // 加工厂合并（仅新选或变更且非空时校验启用加工厂与引用权，未变更保留历史停用加工厂）
        Long nextFactoryId = existing.getFactoryId();
        if (rowInput.isSubmitted(FIELD_FACTORY_ID) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_FACTORY_ID)) {
            nextFactoryId = rowInput.getFactoryId();
            if (nextFactoryId != null && !Objects.equals(nextFactoryId, existing.getFactoryId())) {
                partnerArchiveService.referenceName(PartnerArchiveEnum.FACTORY, nextFactoryId);
            }
        }
        target.setFactoryId(nextFactoryId);

        // 工序部位合并（仅变更且非空时校验启用态，未变更保留历史停用部位）
        Long nextPartId = existing.getPartId();
        if (rowInput.isSubmitted(FIELD_PART_ID) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_PART_ID)) {
            nextPartId = rowInput.getPartId();
            if (nextPartId != null && !Objects.equals(nextPartId, existing.getPartId())) {
                verifyEnabledPart(nextPartId, "保存款工艺路线");
            }
        }
        target.setPartId(nextPartId);

        // 花型编码、花型名称合并
        target.setPatternCode(rowInput.isSubmitted(FIELD_PATTERN_CODE) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_PATTERN_CODE)
                ? normalizeRequiredEmptyText(rowInput.getPatternCode())
                : normalizeRequiredEmptyText(existing.getPatternCode()));
        target.setPatternName(rowInput.isSubmitted(FIELD_PATTERN_NAME) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_PATTERN_NAME)
                ? normalizeRequiredEmptyText(rowInput.getPatternName())
                : normalizeRequiredEmptyText(existing.getPatternName()));

        // 币种合并（仅变更且非空时校验有效期与币种引用权，未变更保留历史过期币种）
        Long nextCurrencyId = existing.getCurrencyId();
        if (rowInput.isSubmitted(FIELD_CURRENCY_ID) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_CURRENCY_ID)) {
            nextCurrencyId = rowInput.getCurrencyId();
            if (nextCurrencyId != null && !Objects.equals(nextCurrencyId, existing.getCurrencyId())) {
                basicCurrencyService.verifyReference(nextCurrencyId);
            }
        }
        target.setCurrencyId(nextCurrencyId);

        // 汇率、原币单价、工价、其他费用合并（显式提交 null 清空，提交 0 保留为 0）
        target.setExchangeRate(rowInput.isSubmitted(FIELD_EXCHANGE_RATE) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_EXCHANGE_RATE)
                ? rowInput.getExchangeRate() : existing.getExchangeRate());
        target.setOriginalPrice(rowInput.isSubmitted(FIELD_ORIGINAL_PRICE) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_ORIGINAL_PRICE)
                ? rowInput.getOriginalPrice() : existing.getOriginalPrice());
        target.setPrice(rowInput.isSubmitted(FIELD_PRICE) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_PRICE)
                ? rowInput.getPrice() : existing.getPrice());
        target.setOtherCost(rowInput.isSubmitted(FIELD_OTHER_COST) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_OTHER_COST)
                ? rowInput.getOtherCost() : existing.getOtherCost());

        // 成衣颜色合并（变更时核验全部款色 ID 归属本款未删除款色）
        List<Long> nextColorIds = safeList(existing.getColorIds());
        if (rowInput.isSubmitted(FIELD_COLOR_IDS) && canWriteColors()) {
            nextColorIds = deduplicateIds(rowInput.getColorIds());
            if (!Objects.equals(nextColorIds, safeList(existing.getColorIds()))) {
                verifyItemColors(nextColorIds, validColorIds, "保存款工艺路线");
            }
        }
        target.setColorIds(nextColorIds);

        // 工艺说明与备注合并
        target.setCraftRemark(rowInput.isSubmitted(FIELD_CRAFT_REMARK) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_CRAFT_REMARK)
                ? normalizeRequiredEmptyText(rowInput.getCraftRemark())
                : normalizeRequiredEmptyText(existing.getCraftRemark()));
        target.setRemark(rowInput.isSubmitted(FIELD_REMARK) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_REMARK)
                ? normalizeRequiredEmptyText(rowInput.getRemark())
                : normalizeRequiredEmptyText(existing.getRemark()));

        // 4 类受保护文件合并（防盗绑锁检在调用方按本行既有文件集合统一执行）
        List<Long> nextImageIds = rowInput.isSubmitted(FIELD_IMAGE_FILE_IDS) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_IMAGE_FILE_IDS)
                ? deduplicateIds(rowInput.getImageFileIds()) : safeList(existing.getImageFileIds());
        List<Long> nextColorImageIds = rowInput.isSubmitted(FIELD_COLOR_IMAGE_FILE_IDS) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_COLOR_IMAGE_FILE_IDS)
                ? deduplicateIds(rowInput.getColorImageFileIds()) : safeList(existing.getColorImageFileIds());
        List<Long> nextPositionImageIds = rowInput.isSubmitted(FIELD_POSITION_IMAGE_FILE_IDS) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_POSITION_IMAGE_FILE_IDS)
                ? deduplicateIds(rowInput.getPositionImageFileIds()) : safeList(existing.getPositionImageFileIds());
        List<Long> nextAttachmentIds = rowInput.isSubmitted(FIELD_ATTACHMENT_FILE_IDS) && fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_ATTACHMENT_FILE_IDS)
                ? deduplicateIds(rowInput.getAttachmentFileIds()) : safeList(existing.getAttachmentFileIds());

        target.setImageFileIds(nextImageIds);
        target.setColorImageFileIds(nextColorImageIds);
        target.setPositionImageFileIds(nextPositionImageIds);
        target.setAttachmentFileIds(nextAttachmentIds);
        return target;
    }

    /** 汇总单条工艺路线当前已绑定的全部 4 类受保护文件 ID 集合。 */
    private Set<Long> collectAllFilesOfRoute(ProductItemRouteEntity route) {
        Set<Long> existingFiles = new HashSet<>();
        existingFiles.addAll(safeList(route.getImageFileIds()));
        existingFiles.addAll(safeList(route.getColorImageFileIds()));
        existingFiles.addAll(safeList(route.getPositionImageFileIds()));
        existingFiles.addAll(safeList(route.getAttachmentFileIds()));
        return existingFiles;
    }

    /** 仅更新发生实际变化的列（可空字段显式置 NULL）并触发 @Version 乐观锁递增。 */
    private void persistUpdatedRoute(ProductItemRouteEntity before, ProductItemRouteEntity after) {
        LambdaUpdateWrapper<ProductItemRouteEntity> wrapper = Wrappers.lambdaUpdate(ProductItemRouteEntity.class)
                .eq(ProductItemRouteEntity::getId, before.getId())
                .eq(ProductItemRouteEntity::getItemId, before.getItemId());
        ProductItemRouteEntity patch = new ProductItemRouteEntity();
        patch.setVersion(before.getVersion());

        if (!Objects.equals(before.getSubItemId(), after.getSubItemId())) {
            wrapper.set(ProductItemRouteEntity::getSubItemId, after.getSubItemId());
        }
        if (!Objects.equals(before.getSortOrder(), after.getSortOrder())) {
            patch.setSortOrder(after.getSortOrder());
        }
        if (!Objects.equals(before.getOutsourceId(), after.getOutsourceId())) {
            patch.setOutsourceId(after.getOutsourceId());
        }
        if (!Objects.equals(before.getFactoryId(), after.getFactoryId())) {
            wrapper.set(ProductItemRouteEntity::getFactoryId, after.getFactoryId());
        }
        if (!Objects.equals(before.getPartId(), after.getPartId())) {
            wrapper.set(ProductItemRouteEntity::getPartId, after.getPartId());
        }
        if (!Objects.equals(normalizeRequiredEmptyText(before.getPatternCode()), after.getPatternCode())) {
            patch.setPatternCode(after.getPatternCode());
        }
        if (!Objects.equals(normalizeRequiredEmptyText(before.getPatternName()), after.getPatternName())) {
            patch.setPatternName(after.getPatternName());
        }
        if (!Objects.equals(before.getCurrencyId(), after.getCurrencyId())) {
            wrapper.set(ProductItemRouteEntity::getCurrencyId, after.getCurrencyId());
        }
        if (!sameDecimal(before.getExchangeRate(), after.getExchangeRate())) {
            wrapper.set(ProductItemRouteEntity::getExchangeRate, after.getExchangeRate());
        }
        if (!sameDecimal(before.getOriginalPrice(), after.getOriginalPrice())) {
            wrapper.set(ProductItemRouteEntity::getOriginalPrice, after.getOriginalPrice());
        }
        if (!sameDecimal(before.getPrice(), after.getPrice())) {
            wrapper.set(ProductItemRouteEntity::getPrice, after.getPrice());
        }
        if (!sameDecimal(before.getOtherCost(), after.getOtherCost())) {
            wrapper.set(ProductItemRouteEntity::getOtherCost, after.getOtherCost());
        }
        if (!Objects.equals(safeList(before.getColorIds()), after.getColorIds())) {
            patch.setColorIds(after.getColorIds());
        }
        if (!Objects.equals(normalizeRequiredEmptyText(before.getCraftRemark()), after.getCraftRemark())) {
            patch.setCraftRemark(after.getCraftRemark());
        }
        if (!Objects.equals(normalizeRequiredEmptyText(before.getRemark()), after.getRemark())) {
            patch.setRemark(after.getRemark());
        }
        if (!Objects.equals(safeList(before.getImageFileIds()), after.getImageFileIds())) {
            patch.setImageFileIds(after.getImageFileIds());
        }
        if (!Objects.equals(safeList(before.getColorImageFileIds()), after.getColorImageFileIds())) {
            patch.setColorImageFileIds(after.getColorImageFileIds());
        }
        if (!Objects.equals(safeList(before.getPositionImageFileIds()), after.getPositionImageFileIds())) {
            patch.setPositionImageFileIds(after.getPositionImageFileIds());
        }
        if (!Objects.equals(safeList(before.getAttachmentFileIds()), after.getAttachmentFileIds())) {
            patch.setAttachmentFileIds(after.getAttachmentFileIds());
        }

        boolean updated = super.update(patch, wrapper);
        if (!updated) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工艺路线已变更，请刷新后重试",
                    "保存款工艺路线", String.valueOf(before.getId()));
        }
    }

    /** 校验两行工艺路线是否存在实际业务字段变化。 */
    private boolean hasRouteFieldChanges(ProductItemRouteEntity before, ProductItemRouteEntity after) {
        return !Objects.equals(before.getSubItemId(), after.getSubItemId())
                || !Objects.equals(before.getSortOrder(), after.getSortOrder())
                || !Objects.equals(before.getOutsourceId(), after.getOutsourceId())
                || !Objects.equals(before.getFactoryId(), after.getFactoryId())
                || !Objects.equals(before.getPartId(), after.getPartId())
                || !Objects.equals(normalizeRequiredEmptyText(before.getPatternCode()), after.getPatternCode())
                || !Objects.equals(normalizeRequiredEmptyText(before.getPatternName()), after.getPatternName())
                || !Objects.equals(before.getCurrencyId(), after.getCurrencyId())
                || !sameDecimal(before.getExchangeRate(), after.getExchangeRate())
                || !sameDecimal(before.getOriginalPrice(), after.getOriginalPrice())
                || !sameDecimal(before.getPrice(), after.getPrice())
                || !sameDecimal(before.getOtherCost(), after.getOtherCost())
                || !Objects.equals(safeList(before.getColorIds()), after.getColorIds())
                || !Objects.equals(normalizeRequiredEmptyText(before.getCraftRemark()), after.getCraftRemark())
                || !Objects.equals(normalizeRequiredEmptyText(before.getRemark()), after.getRemark())
                || !Objects.equals(safeList(before.getImageFileIds()), after.getImageFileIds())
                || !Objects.equals(safeList(before.getColorImageFileIds()), after.getColorImageFileIds())
                || !Objects.equals(safeList(before.getPositionImageFileIds()), after.getPositionImageFileIds())
                || !Objects.equals(safeList(before.getAttachmentFileIds()), after.getAttachmentFileIds());
    }

    /** 校验待删项无重复、归属本款、版本一致且具备全部将被清除非空业务字段修改权。 */
    private Map<Long, ProductItemRouteEntity> validateDeleteItems(
            List<ProductItemRouteSaveDTO.DeleteItem> deleteItems,
            Map<Long, ProductItemRouteEntity> existingById) {
        Map<Long, ProductItemRouteEntity> toDeleteById = new LinkedHashMap<>();
        for (ProductItemRouteSaveDTO.DeleteItem item : deleteItems) {
            Long id = item.getId();
            if (toDeleteById.containsKey(id)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "待删除列表中存在重复的工艺路线 ID",
                        "删除款工艺路线", String.valueOf(id));
            }
            ProductItemRouteEntity existing = existingById.get(id);
            if (existing == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "待删除工艺路线不存在或不属于当前款号",
                        "删除款工艺路线", String.valueOf(id));
            }
            if (!Objects.equals(existing.getVersion(), item.getVersion())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "待删除工艺路线已变更，请刷新后重试",
                        "删除款工艺路线", String.valueOf(id));
            }
            // 按 D01/D02 规则核验该行全部实际将被清除的非空业务字段修改权（含有效 0）
            assertClearFieldPermissions(existing, "删除款工艺路线");
            toDeleteById.put(id, existing);
        }
        return toDeleteById;
    }

    /**
     * 按特殊清空与删除权限规则，核验目标路线行中全部实际非空业务字段的修改权。
     *
     * <p>规则要点：数字 0（如 sortOrder=0、price=0）属有效非空值，必须要求对应字段修改权；
     * 原值为 null、空字符串或空集合的字段不额外要求修改权。</p>
     */
    private void assertClearFieldPermissions(ProductItemRouteEntity row, String action) {
        if (row.getSubItemId() != null) {
            requireRouteFieldEdit(FIELD_SUB_ITEM_ID, row.getId(), action);
        }
        if (row.getSortOrder() != null) {
            requireRouteFieldEdit(FIELD_SORT_ORDER, row.getId(), action);
        }
        if (row.getOutsourceId() != null) {
            requireRouteFieldEdit(FIELD_OUTSOURCE_ID, row.getId(), action);
        }
        if (row.getFactoryId() != null) {
            requireRouteFieldEdit(FIELD_FACTORY_ID, row.getId(), action);
        }
        if (row.getPartId() != null) {
            requireRouteFieldEdit(FIELD_PART_ID, row.getId(), action);
        }
        if (StringUtils.isNotEmpty(row.getPatternCode())) {
            requireRouteFieldEdit(FIELD_PATTERN_CODE, row.getId(), action);
        }
        if (StringUtils.isNotEmpty(row.getPatternName())) {
            requireRouteFieldEdit(FIELD_PATTERN_NAME, row.getId(), action);
        }
        if (row.getCurrencyId() != null) {
            requireRouteFieldEdit(FIELD_CURRENCY_ID, row.getId(), action);
        }
        if (row.getExchangeRate() != null) {
            requireRouteFieldEdit(FIELD_EXCHANGE_RATE, row.getId(), action);
        }
        if (row.getOriginalPrice() != null) {
            requireRouteFieldEdit(FIELD_ORIGINAL_PRICE, row.getId(), action);
        }
        if (row.getPrice() != null) {
            requireRouteFieldEdit(FIELD_PRICE, row.getId(), action);
        }
        if (row.getOtherCost() != null) {
            requireRouteFieldEdit(FIELD_OTHER_COST, row.getId(), action);
        }
        if (row.getColorIds() != null && !row.getColorIds().isEmpty()) {
            requireRouteFieldEdit(FIELD_COLOR_IDS, row.getId(), action);
        }
        if (StringUtils.isNotEmpty(row.getCraftRemark())) {
            requireRouteFieldEdit(FIELD_CRAFT_REMARK, row.getId(), action);
        }
        if (StringUtils.isNotEmpty(row.getRemark())) {
            requireRouteFieldEdit(FIELD_REMARK, row.getId(), action);
        }
        if (row.getImageFileIds() != null && !row.getImageFileIds().isEmpty()) {
            requireRouteFieldEdit(FIELD_IMAGE_FILE_IDS, row.getId(), action);
        }
        if (row.getColorImageFileIds() != null && !row.getColorImageFileIds().isEmpty()) {
            requireRouteFieldEdit(FIELD_COLOR_IMAGE_FILE_IDS, row.getId(), action);
        }
        if (row.getPositionImageFileIds() != null && !row.getPositionImageFileIds().isEmpty()) {
            requireRouteFieldEdit(FIELD_POSITION_IMAGE_FILE_IDS, row.getId(), action);
        }
        if (row.getAttachmentFileIds() != null && !row.getAttachmentFileIds().isEmpty()) {
            requireRouteFieldEdit(FIELD_ATTACHMENT_FILE_IDS, row.getId(), action);
        }
    }

    /** 校验单个路线字段修改权，无权时返回 30005 业务拒绝且不泄露原值。 */
    private void requireRouteFieldEdit(String fieldCode, Long routeId, String action) {
        if (!fieldAccess.canEdit(RESOURCE_ROUTE, fieldCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION,
                    "缺少被清除业务字段的修改权限，无法执行" + action,
                    action, String.valueOf(routeId));
        }
    }

    /** 锁定或首次并发建头兜底初始化审核头，并校验客户端提交的期望版本号。 */
    private ProductItemRouteHeaderEntity lockOrInitHeaderForUpdate(ProductItemRouteHeaderEntity header, Long itemId, Integer expectedVersion, String action) {
        if (header == null) {
            if (!Objects.equals(expectedVersion, INITIAL_VERSION)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "款工艺路线审核头版本已变更，请刷新后重试",
                        action, String.valueOf(itemId));
            }
            ProductItemRouteHeaderEntity created = new ProductItemRouteHeaderEntity();
            created.setItemId(itemId);
            created.setCheckState(ProductArchiveEnums.RouteCheckState.UNCHECKED.getValue());
            created.setVersion(INITIAL_VERSION);
            try {
                productItemRouteHeaderDao.insert(created);
            } catch (DuplicateKeyException duplicate) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "款工艺路线已被并发初始化，请刷新后重试",
                        action, String.valueOf(itemId));
            }
            header = productItemRouteHeaderDao.selectHeaderForUpdate(itemId);
            if (header == null) {
                header = created;
            }
            return header;
        }
        if (!Objects.equals(header.getVersion(), expectedVersion)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "款工艺路线已被他人修改，请刷新后重试",
                    action, String.valueOf(itemId));
        }
        return header;
    }

    /** 校验审核头处于未审核解锁状态。 */
    private void assertHeaderUnchecked(ProductItemRouteHeaderEntity header, String action) {
        if (!ProductArchiveEnums.RouteCheckState.UNCHECKED.equalsValue(header.getCheckState())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "款工艺路线已审核锁定，请先撤消审核后再操作",
                    action, String.valueOf(header.getItemId()));
        }
    }

    /** 校验当前账号具备独立删除工艺路线操作权（product:route:delete）。 */
    private void requireRouteDeletePermission(Long itemId) {
        if (hasOperationPermission(ProductArchiveEnums.PERM_ROUTE_DELETE)) {
            return;
        }
        throw businessError(UserErrorCode.NO_PERMISSION, "缺少删除款工艺路线权限（product:route:delete）",
                "删除款工艺路线", String.valueOf(itemId));
    }

    /** 判断当前登录人是否具备指定菜单操作权限（超级管理员默认放行）。 */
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

    /** 校验同款留存路线的五元组 (itemId, subItemId, outsourceId, partId, patternCode) 无重复。 */
    private void assertUniqueFiveTuples(List<ProductItemRouteEntity> rows, String action) {
        Set<String> seen = new HashSet<>(rows.size());
        for (ProductItemRouteEntity row : rows) {
            String key = buildFiveTupleKey(row);
            if (!seen.add(key)) {
                throw businessError(UserErrorCode.ALREADY_EXIST,
                        "同一款号下存在重复的（子款号、外发工序、工序部位、花型编码）工艺路线",
                        action, key);
            }
        }
    }

    /** 构造与数据库生成列 active_route_key 同口径的五元组唯一键。 */
    private String buildFiveTupleKey(ProductItemRouteEntity row) {
        long sub = row.getSubItemId() == null ? 0L : row.getSubItemId();
        long part = row.getPartId() == null ? 0L : row.getPartId();
        String pattern = normalizeRequiredEmptyText(row.getPatternCode());
        return row.getItemId() + ":" + sub + ":" + row.getOutsourceId() + ":" + part + ":" + pattern;
    }

    /** 校验操作者具备外发工序来源查询权，且所选外发工序存在、未删除并为启用状态。 */
    private void verifyEnabledOutsource(Long outsourceId, String action) {
        if (!hasOperationPermission(ProcessEnums.PERM_OUTSOURCE_QUERY)) {
            throw businessError(UserErrorCode.NO_PERMISSION,
                    "缺少外发工序查询权限（" + ProcessEnums.PERM_OUTSOURCE_QUERY + "），无法绑定外发工序",
                    action, String.valueOf(outsourceId));
        }
        ProcessOutsourceEntity outsource = processOutsourceDao.selectById(outsourceId);
        if (outsource == null || !ProcessEnums.EnableStatus.ENABLED.equalsValue(outsource.getStatus())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选外发工序不存在或已停用，请重新选择",
                    action, String.valueOf(outsourceId));
        }
    }

    /** 校验操作者具备工序部位来源查询权，且所选工序部位存在、未删除并为启用状态。 */
    private void verifyEnabledPart(Long partId, String action) {
        if (!hasOperationPermission(ProcessEnums.PERM_PART_QUERY)) {
            throw businessError(UserErrorCode.NO_PERMISSION,
                    "缺少工序部位查询权限（" + ProcessEnums.PERM_PART_QUERY + "），无法绑定工序部位",
                    action, String.valueOf(partId));
        }
        ProcessPartEntity part = processPartDao.selectById(partId);
        if (part == null || !ProcessEnums.EnableStatus.ENABLED.equalsValue(part.getStatus())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选工序部位不存在或已停用，请重新选择",
                    action, String.valueOf(partId));
        }
    }

    /** 校验套装子款合法性：非套装禁填，套装须为有效可见套装组成子款。 */
    private void verifySubItem(ProductItemEntity item,
                               Long subItemId,
                               Map<Long, ProductItemEntity> validSubItems,
                               String action) {
        if (!Boolean.TRUE.equals(item.getSetFlag())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "非套装款号不允许指定子款号",
                    action, String.valueOf(item.getId()));
        }
        if (!validSubItems.containsKey(subItemId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选子款不属于当前套装的有效可见组成，请重新选择",
                    action, String.valueOf(subItemId));
        }
    }

    /** 校验所选成衣颜色 ID 全部归属本款有效款色。 */
    private void verifyItemColors(List<Long> colorIds, Set<Long> validColorIds, String action) {
        for (Long colorId : colorIds) {
            if (!validColorIds.contains(colorId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选成衣颜色不属于当前款号的有效款色",
                        action, String.valueOf(colorId));
            }
        }
    }

    /** 禁止同一文件 ID 在单条路线行的 4 类受保护文件字段中重复绑定，并返回合并后的全部文件 ID 列表。 */
    private List<Long> collectAndAssertDisjointFiles(List<Long> imageIds,
                                                     List<Long> colorImageIds,
                                                     List<Long> positionImageIds,
                                                     List<Long> attachmentIds) {
        Set<Long> seen = new LinkedHashSet<>();
        List<List<Long>> groups = List.of(imageIds, colorImageIds, positionImageIds, attachmentIds);
        for (List<Long> group : groups) {
            for (Long fileId : group) {
                if (!seen.add(fileId)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "同一文件不能在同一条工艺路线的多个文件字段中重复绑定",
                            "保存款工艺路线", String.valueOf(fileId));
                }
            }
        }
        return new ArrayList<>(seen);
    }

    /** 校验新增绑定的受保护文件严格归属 item-route/ 目录、未被其他路线占用、批内未重复盗绑且为本人上传草稿。 */
    private void verifyRouteFileBindings(List<Long> targetFileIds,
                                         Set<Long> ownExistingFiles,
                                         Long currentRouteId,
                                         Set<Long> claimedDraftFiles) {
        List<Long> newlyBound = targetFileIds.stream()
                .filter(id -> !ownExistingFiles.contains(id))
                .sorted()
                .toList();
        if (newlyBound.isEmpty()) {
            return;
        }
        Long currentUserId = RequestUtil.getRequestUserId();
        for (Long fileId : newlyBound) {
            if (!claimedDraftFiles.add(fileId)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "同一草稿文件不能在单次保存中跨路线重复绑定",
                        "保存款工艺路线", String.valueOf(fileId));
            }
            FileEntity file = fileDao.selectByIdForUpdate(fileId);
            if (file == null
                    || DeletedEnum.DELETED.equalsValue(file.getDeleted())
                    || !FileFolderTypeEnum.PRODUCT_TECH_ARCHIVE.equalsValue(file.getFolderType())
                    || !FileFolderTypeEnum.isProductItemRouteKey(file.getFileKey())) {
                throw businessError(UserErrorCode.NO_PERMISSION, "目标文件不存在或不属于款工艺路线受保护目录",
                        "保存款工艺路线", String.valueOf(fileId));
            }
            if (super.baseMapper.existsOtherFileBinding(fileId, currentRouteId)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "该文件已绑定其他工艺路线记录，禁止跨记录盗绑",
                        "保存款工艺路线", String.valueOf(fileId));
            }
            if (currentUserId == null || !Objects.equals(file.getCreateBy(), currentUserId)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "无权绑定他人上传的草稿文件",
                        "保存款工艺路线", String.valueOf(fileId));
            }
        }
    }

    /** 批量回填 4 类受保护文件轻量元数据（按字段查看权裁剪，绝不返回存储键与直链 URL）。 */
    private void fillRouteFileMetadata(List<ProductItemRouteVO> views) {
        boolean canViewImages = fieldAccess.canView(RESOURCE_ROUTE, FIELD_IMAGE_FILE_IDS);
        boolean canViewColorImages = fieldAccess.canView(RESOURCE_ROUTE, FIELD_COLOR_IMAGE_FILE_IDS);
        boolean canViewPositionImages = fieldAccess.canView(RESOURCE_ROUTE, FIELD_POSITION_IMAGE_FILE_IDS);
        boolean canViewAttachments = fieldAccess.canView(RESOURCE_ROUTE, FIELD_ATTACHMENT_FILE_IDS);

        Set<Long> allFileIds = new LinkedHashSet<>();
        for (ProductItemRouteVO vo : views) {
            if (canViewImages && vo.getImageFileIds() != null) {
                allFileIds.addAll(vo.getImageFileIds());
            }
            if (canViewColorImages && vo.getColorImageFileIds() != null) {
                allFileIds.addAll(vo.getColorImageFileIds());
            }
            if (canViewPositionImages && vo.getPositionImageFileIds() != null) {
                allFileIds.addAll(vo.getPositionImageFileIds());
            }
            if (canViewAttachments && vo.getAttachmentFileIds() != null) {
                allFileIds.addAll(vo.getAttachmentFileIds());
            }
        }

        Map<Long, ProductItemRouteVO.FileItem> metaById = new HashMap<>();
        if (!allFileIds.isEmpty()) {
            List<FileEntity> files = fileDao.selectList(Wrappers.lambdaQuery(FileEntity.class)
                    .select(FileEntity::getId, FileEntity::getFileName, FileEntity::getFileType, FileEntity::getFileSize)
                    .eq(FileEntity::getDeleted, DeletedEnum.NOT_DELETED.getValue())
                    .in(FileEntity::getId, allFileIds));
            for (FileEntity file : files) {
                ProductItemRouteVO.FileItem item = new ProductItemRouteVO.FileItem();
                item.setId(file.getId());
                item.setFileName(file.getFileName());
                item.setFileType(file.getFileType());
                item.setFileSize(file.getFileSize());
                metaById.put(file.getId(), item);
            }
        }

        for (ProductItemRouteVO vo : views) {
            vo.setImageFiles(canViewImages ? resolveFileItems(vo.getImageFileIds(), metaById) : null);
            vo.setColorImageFiles(canViewColorImages ? resolveFileItems(vo.getColorImageFileIds(), metaById) : null);
            vo.setPositionImageFiles(canViewPositionImages ? resolveFileItems(vo.getPositionImageFileIds(), metaById) : null);
            vo.setAttachmentFiles(canViewAttachments ? resolveFileItems(vo.getAttachmentFileIds(), metaById) : null);
        }
    }

    /** 按原始文件 ID 顺序组装轻量文件元数据列表。 */
    private List<ProductItemRouteVO.FileItem> resolveFileItems(List<Long> fileIds,
                                                               Map<Long, ProductItemRouteVO.FileItem> metaById) {
        if (fileIds == null || fileIds.isEmpty()) {
            return List.of();
        }
        List<ProductItemRouteVO.FileItem> items = new ArrayList<>(fileIds.size());
        for (Long fileId : fileIds) {
            ProductItemRouteVO.FileItem meta = metaById.get(fileId);
            if (meta != null) {
                items.add(meta);
            }
        }
        return items;
    }

    /** 解析当前登录人的 PRODUCT_ITEM 数据范围。 */
    private ResolvedDataScope resolveItemScope() {
        return dataScopeResolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
    }

    /** 只读加载处于 PRODUCT_ITEM 数据范围内的款号主档，不存在或越界统一报 DATA_NOT_EXIST。 */
    private ProductItemEntity loadVisibleItem(Long itemId, ResolvedDataScope scope, String action) {
        List<Long> visibleIds = super.baseMapper.selectVisibleItemIds(List.of(itemId), scope);
        if (visibleIds == null || !visibleIds.contains(itemId)) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "款号不存在或超出数据范围",
                    action, String.valueOf(itemId));
        }
        ProductItemEntity item = productItemDao.selectById(itemId);
        if (item == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "款号不存在或超出数据范围",
                    action, String.valueOf(itemId));
        }
        return item;
    }

    /** 悲观锁定处于 PRODUCT_ITEM 数据范围内的目标款号。 */
    private ProductItemEntity lockVisibleItem(Long itemId, ResolvedDataScope scope, String action) {
        List<ProductItemEntity> locked = productItemDao.lockItems(List.of(itemId), scope);
        if (locked == null || locked.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "款号不存在或超出数据范围",
                    action, String.valueOf(itemId));
        }
        return locked.get(0);
    }

    /** 加载指定套装款号的有效且当前用户可见的子款集合（内建子款随父款归属，外部子款额外校验 PRODUCT_ITEM 范围）。 */
    private Map<Long, ProductItemEntity> loadValidVisibleSubItems(ProductItemEntity parentItem, ResolvedDataScope scope) {
        if (!Boolean.TRUE.equals(parentItem.getSetFlag())) {
            return Map.of();
        }
        List<ProductSetPartEntity> parts = productSetPartDao.selectList(Wrappers.lambdaQuery(ProductSetPartEntity.class)
                .select(ProductSetPartEntity::getChildItemId, ProductSetPartEntity::getSortOrder, ProductSetPartEntity::getId)
                .eq(ProductSetPartEntity::getSetItemId, parentItem.getId())
                .orderByAsc(ProductSetPartEntity::getSortOrder, ProductSetPartEntity::getId));
        if (parts == null || parts.isEmpty()) {
            return Map.of();
        }
        List<Long> orderedChildIds = parts.stream()
                .map(ProductSetPartEntity::getChildItemId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (orderedChildIds.isEmpty()) {
            return Map.of();
        }
        List<ProductItemEntity> children = productItemDao.selectList(Wrappers.lambdaQuery(ProductItemEntity.class)
                .select(ProductItemEntity::getId, ProductItemEntity::getOwnerSetId,
                        ProductItemEntity::getCode, ProductItemEntity::getName)
                .in(ProductItemEntity::getId, orderedChildIds));
        Map<Long, ProductItemEntity> childById = children == null
                ? Map.of()
                : children.stream().collect(Collectors.toMap(ProductItemEntity::getId, Function.identity()));

        // 外部子款需额外通过 PRODUCT_ITEM 数据范围校验；内建子款（ownerSetId == parentId）随已验父款可见
        List<Long> externalChildIds = new ArrayList<>();
        for (Long childId : orderedChildIds) {
            ProductItemEntity child = childById.get(childId);
            if (child != null && !Objects.equals(child.getOwnerSetId(), parentItem.getId())) {
                externalChildIds.add(childId);
            }
        }
        Set<Long> visibleExternalIds = externalChildIds.isEmpty()
                ? Set.of()
                : new HashSet<>(safeList(super.baseMapper.selectVisibleItemIds(externalChildIds, scope)));

        Map<Long, ProductItemEntity> result = new LinkedHashMap<>();
        for (Long childId : orderedChildIds) {
            ProductItemEntity child = childById.get(childId);
            if (child == null) {
                continue;
            }
            if (Objects.equals(child.getOwnerSetId(), parentItem.getId()) || visibleExternalIds.contains(childId)) {
                result.put(childId, child);
            }
        }
        return result;
    }

    /** 按排序号升序加载指定款号的全部未删除款色。 */
    private List<ProductItemColorEntity> loadActiveItemColors(Long itemId) {
        List<ProductItemColorEntity> list = productItemColorDao.selectList(Wrappers.lambdaQuery(ProductItemColorEntity.class)
                .select(ProductItemColorEntity::getId, ProductItemColorEntity::getCode,
                        ProductItemColorEntity::getName, ProductItemColorEntity::getSortOrder)
                .eq(ProductItemColorEntity::getItemId, itemId)
                .orderByAsc(ProductItemColorEntity::getSortOrder, ProductItemColorEntity::getId));
        return list == null ? List.of() : list;
    }

    /** 加载指定款号全部未删除款色 ID 集合。 */
    private Set<Long> loadActiveItemColorIds(Long itemId) {
        return loadActiveItemColors(itemId).stream()
                .map(ProductItemColorEntity::getId)
                .collect(Collectors.toSet());
    }

    /** 加载源款色 ID 到色号的映射表。 */
    private Map<Long, String> loadActiveColorCodeById(Long itemId) {
        Map<Long, String> map = new HashMap<>();
        for (ProductItemColorEntity color : loadActiveItemColors(itemId)) {
            if (color.getId() != null && StringUtils.isNotBlank(color.getCode())) {
                map.put(color.getId(), color.getCode().trim());
            }
        }
        return map;
    }

    /** 加载目标款色色号到 ID 的映射表。 */
    private Map<String, Long> loadActiveColorIdByCode(Long itemId) {
        Map<String, Long> map = new HashMap<>();
        for (ProductItemColorEntity color : loadActiveItemColors(itemId)) {
            if (color.getId() != null && StringUtils.isNotBlank(color.getCode())) {
                map.putIfAbsent(color.getCode().trim(), color.getId());
            }
        }
        return map;
    }

    /** 按源款色编码匹配目标款色编码并转换为目标款 product_item_color.id 有序去重列表。 */
    private List<Long> mapColorIdsByCode(List<Long> sourceColorIds,
                                         Map<Long, String> sourceColorCodeById,
                                         Map<String, Long> targetColorIdByCode) {
        if (sourceColorIds == null || sourceColorIds.isEmpty()
                || sourceColorCodeById.isEmpty() || targetColorIdByCode.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<Long> mapped = new LinkedHashSet<>();
        for (Long sourceColorId : sourceColorIds) {
            String code = sourceColorCodeById.get(sourceColorId);
            if (code == null) {
                continue;
            }
            Long targetColorId = targetColorIdByCode.get(code);
            if (targetColorId != null) {
                mapped.add(targetColorId);
            }
        }
        return new ArrayList<>(mapped);
    }

    /** 批量加载外发工序基础展示列。 */
    private Map<Long, ProcessOutsourceEntity> loadOutsourceMap(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<ProcessOutsourceEntity> list = processOutsourceDao.selectList(Wrappers.lambdaQuery(ProcessOutsourceEntity.class)
                .select(ProcessOutsourceEntity::getId, ProcessOutsourceEntity::getCode,
                        ProcessOutsourceEntity::getName, ProcessOutsourceEntity::getOutsourceType)
                .in(ProcessOutsourceEntity::getId, ids));
        return list == null ? Map.of() : list.stream().collect(Collectors.toMap(ProcessOutsourceEntity::getId, Function.identity()));
    }

    /** 批量加载加工厂主档基础展示列。 */
    private Map<Long, PartnerArchiveEntity> loadFactoryMap(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<PartnerArchiveEntity> list = partnerArchiveDao.selectList(Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                .select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getCode, PartnerArchiveEntity::getName)
                .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.FACTORY.getValue())
                .in(PartnerArchiveEntity::getId, ids));
        return list == null ? Map.of() : list.stream().collect(Collectors.toMap(PartnerArchiveEntity::getId, Function.identity()));
    }

    /** 批量加载工序部位基础展示列。 */
    private Map<Long, ProcessPartEntity> loadPartMap(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<ProcessPartEntity> list = processPartDao.selectList(Wrappers.lambdaQuery(ProcessPartEntity.class)
                .select(ProcessPartEntity::getId, ProcessPartEntity::getCode, ProcessPartEntity::getName)
                .in(ProcessPartEntity::getId, ids));
        return list == null ? Map.of() : list.stream().collect(Collectors.toMap(ProcessPartEntity::getId, Function.identity()));
    }

    /** 批量加载币种基础展示列。 */
    private Map<Long, BasicCurrencyEntity> loadCurrencyMap(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<BasicCurrencyEntity> list = basicCurrencyDao.selectList(Wrappers.lambdaQuery(BasicCurrencyEntity.class)
                .select(BasicCurrencyEntity::getId, BasicCurrencyEntity::getCode, BasicCurrencyEntity::getName)
                .in(BasicCurrencyEntity::getId, ids));
        return list == null ? Map.of() : list.stream().collect(Collectors.toMap(BasicCurrencyEntity::getId, Function.identity()));
    }

    /** 判断当前账号是否允许修改子款号字段（同时要求 productItemRoute.subItemId 修改权与 productItem.parts 查看权）。 */
    private boolean canWriteSubItem() {
        return fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_SUB_ITEM_ID)
                && fieldAccess.canView(RESOURCE_PRODUCT_ITEM, FIELD_ITEM_PARTS);
    }

    /** 判断当前账号是否允许修改成衣颜色字段（同时要求 productItemRoute.colorIds 修改权与 productItem.colors 查看权）。 */
    private boolean canWriteColors() {
        return fieldAccess.canEdit(RESOURCE_ROUTE, FIELD_COLOR_IDS)
                && fieldAccess.canView(RESOURCE_PRODUCT_ITEM, FIELD_ITEM_COLORS);
    }

    /** 判断当前账号是否同时具备某路线字段的源查看权与目标修改权。 */
    private boolean canCopyField(String fieldCode) {
        return fieldAccess.canView(RESOURCE_ROUTE, fieldCode)
                && fieldAccess.canEdit(RESOURCE_ROUTE, fieldCode);
    }

    /** 无副作用复制左侧款号分页查询条件，校验表头权限并转义 LIKE 通配符。 */
    private ProductItemRouteItemQueryDTO prepareSafeItemQuery(ProductItemRouteItemQueryDTO query) {
        ProductItemRouteItemQueryDTO source = query == null ? new ProductItemRouteItemQueryDTO() : query;
        ProductItemRouteItemQueryDTO safe = new ProductItemRouteItemQueryDTO();
        safe.setPageNum(source.getPageNum());
        safe.setPageSize(source.getPageSize());
        safe.setSearchCount(source.getSearchCount());
        safe.setSortItemList(source.getSortItemList());
        safe.setHeaderSort(source.getHeaderSort());
        safe.setCategoryId(source.getCategoryId());
        safe.setNoPriceOnly(source.getNoPriceOnly());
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

        // 若表头筛选或排序引用了跨资源 categoryName，额外校验 productCategory.name 查看权
        boolean usesCategoryName = (safe.getHeaderSort() != null && FIELD_CATEGORY_NAME.equals(safe.getHeaderSort().getField()))
                || (safe.getHeaderFilters() != null && safe.getHeaderFilters().stream()
                .anyMatch(f -> f != null && FIELD_CATEGORY_NAME.equals(f.getField())));
        if (usesCategoryName && !fieldAccess.canView(RESOURCE_PRODUCT_CATEGORY, FIELD_NAME)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少款号分类名称查看权，无法按分类名称筛选或排序",
                    "表头校验", FIELD_CATEGORY_NAME);
        }

        safe.setCode(escapeLikeTerm(source.getCode()));
        safe.setName(escapeLikeTerm(source.getName()));
        if (safe.getHeaderFilters() != null && !safe.getHeaderFilters().isEmpty()) {
            for (PageParam.HeaderFilter filter : safe.getHeaderFilters()) {
                if (filter != null) {
                    String trimmed = StringUtils.stripToNull(filter.getValue());
                    filter.setValue(trimmed == null ? HEADER_NO_MATCH : escapeLikeRaw(trimmed));
                }
            }
        }
        return safe;
    }

    /** 打开受保护文件流并设置安全响应头写出 HTTP 响应。 */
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

    /** 复制安全日志查询条件并强制绑定业务类型与所属款号主键。 */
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

    /** 在事务提交后发布款工艺路线数据变更审计事件（业务类型 107）。 */
    private void publishAuditEventAfterCommit(Long itemId,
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
        String summary = safeFields.isEmpty() ? operation : operation + "，变更项 " + safeFields.size() + " 条";
        DataChangeAuditEventCommand event = new DataChangeAuditEventCommand(
                context,
                itemId,
                DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_ROUTE_VALUE,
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

    /** 比较两个高精度数值在数值语义上是否等价（兼容尾零差异，区分 null 与 0）。 */
    private boolean sameDecimal(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        return a.compareTo(b) == 0;
    }

    /** 有序去重正数主键列表。 */
    private List<Long> deduplicateIds(List<Long> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<Long> unique = new LinkedHashSet<>();
        for (Long id : raw) {
            if (id != null && id > 0) {
                unique.add(id);
            }
        }
        return new ArrayList<>(unique);
    }

    /** 复制非空有序主键列表副本。 */
    private List<Long> copyIdList(List<Long> source) {
        return source == null || source.isEmpty() ? List.of() : new ArrayList<>(source);
    }

    /** 返回非空列表引用，避免空指针。 */
    private List<Long> safeList(List<Long> source) {
        return source == null ? List.of() : source;
    }

    /** 规范化数据库非空默认空串的文本属性（去首尾空白，null 归为空串）。 */
    private String normalizeRequiredEmptyText(String raw) {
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

    /** 统一打印 error 日志并构造可抛出业务异常。 */
    private BusinessException businessError(UserErrorCode code, String message, String operation, String keyValue) {
        BusinessException exception = new BusinessException(code, message);
        log.error("{} - {}, target: {}", BIZ_NAME, operation, keyValue, exception);
        return exception;
    }
}
