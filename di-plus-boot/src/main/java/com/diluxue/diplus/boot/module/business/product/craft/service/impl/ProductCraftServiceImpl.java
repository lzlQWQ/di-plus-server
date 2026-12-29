package com.diluxue.diplus.boot.module.business.product.craft.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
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
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.craft.dao.ProductCraftCategoryDao;
import com.diluxue.diplus.boot.module.business.product.craft.dao.ProductCraftDao;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftAddDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftBatchVersionDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.query.ProductCraftQueryDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftEntity;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftExcelVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftLogVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftVO;
import com.diluxue.diplus.boot.module.business.product.craft.service.ProductCraftCategoryService;
import com.diluxue.diplus.boot.module.business.product.craft.service.ProductCraftService;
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
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
 * 工艺说明核心业务服务实现。
 *
 * <p>负责按分类（含子孙展开）分页/详情查询、留空发 {@code CR} 码锁码新建、差异编辑、
 * 受保护私有目录 {@code craft/} 文件绑定防盗绑与流式鉴权读取、带版本批量逻辑删除、
 * 排除二进制原文件的跨页受控导出、下拉选项及受控变更日志查询。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductCraftServiceImpl extends ServiceImpl<ProductCraftDao, ProductCraftEntity>
        implements ProductCraftService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 日志归属业务名称常量。 */
    private static final String BIZ_NAME = "工艺说明";

    /** 系统用户资源标识。 */
    private static final String RESOURCE_SYSTEM_USER = "systemUser";

    /** 系统用户姓名字段标识。 */
    private static final String FIELD_REAL_NAME = "realName";

    /** 工艺说明编码字段标识。 */
    private static final String FIELD_CODE = "code";

    /** 工艺说明名称字段标识。 */
    private static final String FIELD_NAME = "name";

    /** 工艺说明图片字段标识。 */
    private static final String FIELD_IMAGE_FILE_IDS = "imageFileIds";

    /** 工艺说明附件字段标识。 */
    private static final String FIELD_ATTACHMENT_FILE_IDS = "attachmentFileIds";

    /** 表头空白筛选项无命中哨兵值。 */
    private static final String HEADER_NO_MATCH = "__NO_MATCH__";

    /** 允许内联预览的安全媒体类型白名单（防止 HTML/SVG 等可执行内容内联渲染）。 */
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
    private final ProductCraftCategoryService productCraftCategoryService;
    private final ProductCraftCategoryDao productCraftCategoryDao;
    private final FileDao fileDao;
    private final IFileStorageService fileStorageService;
    private final DataChangeLogDao dataChangeLogDao;
    private final AuditEventPublisher auditEventPublisher;

    /**
     * 分页查询工艺说明列表（选中分类时自动展开包含全部未删除子孙分类）。
     *
     * <p>执行流程：步骤一 -> 校验表头筛选排序白名单及跨资源分类名称查看权 ->
     * 步骤二 -> 若提供 categoryId 则展开含全部未删除子孙分类 ID 列表 ->
     * 步骤三 -> 执行分页 SQL 查询，批量填充审计人姓名与受保护图片/附件元数据后返回。</p>
     *
     * @param query 分页与筛选查询参数
     * @return 工艺说明分页视图结果
     */
    @Override
    public PageResult<ProductCraftVO> queryPage(ProductCraftQueryDTO query) {
        ProductCraftQueryDTO safeQuery = prepareSafeQuery(query);
        log.info("{} - 分页查询工艺说明, pageNum: {}", BIZ_NAME, safeQuery.getPageNum());
        // 展开选中分类及全部未删除子孙分类，支持按任意层级分类浏览
        List<Long> categoryIds = safeQuery.getCategoryId() == null
                ? null
                : productCraftCategoryService.listSelfAndDescendantIds(safeQuery.getCategoryId());
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        safeQuery.prepareFilters(pageFields, "productCraft", query==null ? null : query.getExtensionFilter());
        List<ProductCraftVO> rows = super.baseMapper.queryPage(page, safeQuery, categoryIds);
        userService.fillAuditNames(rows, ProductArchiveEnums.RESOURCE_CRAFT, false);
        fillFileMetadata(rows);
        return PageUtil.convert2PageResult(page, rows);
    }

    /**
     * 查询单条工艺说明详情（含分类名称、受保护图片与附件元数据列表）。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性并读取未删除记录 ->
     * 步骤二 -> 补齐所属分类名称、审计人姓名及受保护图片/附件元数据返回。</p>
     *
     * @param id 工艺说明主键 ID
     * @return 工艺说明详情视图
     */
    @Override
    public ProductCraftVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工艺说明 ID 不合法", "查询详情", String.valueOf(id));
        }
        log.info("{} - 查询工艺说明详情, craftId: {}", BIZ_NAME, id);
        ProductCraftEntity entity = super.baseMapper.selectOne(Wrappers.lambdaQuery(ProductCraftEntity.class)
                .eq(ProductCraftEntity::getId, id));
        if (entity == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工艺说明不存在", "查询详情", String.valueOf(id));
        }
        ProductCraftVO vo = BeanUtil.copy(entity, ProductCraftVO.class);
        ProductCraftCategoryEntity category = productCraftCategoryDao.selectById(entity.getCategoryId());
        vo.setCategoryName(category == null ? null : category.getName());
        userService.fillAuditNames(List.of(vo), ProductArchiveEnums.RESOURCE_CRAFT, true);
        fillFileMetadata(List.of(vo));
        return vo;
    }

    /**
     * 新建工艺说明（留空发 CR 码并锁码，校验所属分类有效与受保护文件归属 craft/ 防盗绑）。
     *
     * <p>执行流程：步骤一 -> 规范化名称与可选编码，留空调用 BizNoUtil 发放 CR 编码 ->
     * 步骤二 -> 悲观锁定所属分类核验存在未删，校验编码全局唯一 ->
     * 步骤三 -> 有序去重图片/附件文件 ID 并逐一锁查 file 表防跨记录盗绑 ->
     * 步骤四 -> 复核会话、落库并返回雪花主键 ID。</p>
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建工艺说明主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新建工艺说明"
    )
    public Long create(ProductCraftAddDTO input) {
        String name = StringUtils.stripToNull(input.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工艺说明名称不能为空", "新建工艺说明", "blank");
        }
        String rawCode = StringUtils.stripToNull(input.getCode());
        boolean autoGenerated = rawCode == null;
        String finalCode = autoGenerated ? bizNoUtil.generateOrderNo(BizOrderTypeEnum.PRODUCT_CRAFT) : rawCode;

        log.info("{} - 新建工艺说明开始, code: {}", BIZ_NAME, finalCode);
        // 锁查所属分类，确保归属有效且与分类删除串行化
        ProductCraftCategoryEntity category = productCraftCategoryDao.selectForUpdate(input.getCategoryId());
        if (category == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "所属工艺说明分类不存在",
                    "新建工艺说明", String.valueOf(input.getCategoryId()));
        }
        assertUniqueCode(finalCode, null, "新建工艺说明");

        // 有序去重图片与附件列表，并逐个校验受保护文件归属 craft/ 子目录且未被其他记录占用
        List<Long> imageIds = deduplicateIds(input.getImageFileIds());
        List<Long> attachmentIds = deduplicateIds(input.getAttachmentFileIds());
        assertDisjointFileGroups(imageIds, attachmentIds, "新建工艺说明");
        verifyCraftFileBindings(imageIds, Set.of(), null, "新建工艺说明");
        verifyCraftFileBindings(attachmentIds, Set.of(), null, "新建工艺说明");

        ProductCraftEntity entity = new ProductCraftEntity();
        entity.setCategoryId(category.getId());
        entity.setCode(finalCode);
        entity.setAutoCode(autoGenerated ? ProductArchiveEnums.FLAG_YES : ProductArchiveEnums.FLAG_NO);
        entity.setName(name);
        entity.setDescription(normalizeOptionalText(input.getDescription()));
        entity.setImageFileIds(imageIds);
        entity.setAttachmentFileIds(attachmentIds);
        entity.setRemark(normalizeOptionalText(input.getRemark()));
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        RequestUtil.verifyCurrentSession();
        try {
            super.save(entity);
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工艺说明编码已存在", "新建工艺说明", finalCode);
        }
        log.info("{} - 新建工艺说明成功, craftId: {}", BIZ_NAME, entity.getId());
        var createdId = entity.getId();
        pageFields.save("productCraft",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /**
     * 编辑工艺说明（锁行、自动编码锁码、受控差异合并、防盗绑校验与乐观锁更新）。
     *
     * <p>执行流程：步骤一 -> 悲观锁定当前工艺说明并核对版本号 ->
     * 步骤二 -> 通过 fieldAccess.merge 合并授权输入，自动编码拒绝改码 ->
     * 步骤三 -> 所属分类或编码变更时分别校验有效性与全局唯一性 ->
     * 步骤四 -> 对新增绑定的图片/附件文件逐一锁查防盗绑 ->
     * 步骤五 -> 仅提交变化列并触发 @Version 乐观锁递增。</p>
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "编辑工艺说明"
    )
    public void update(ProductCraftUpdateDTO input) {
        log.info("{} - 编辑工艺说明开始, craftId: {}", BIZ_NAME, input.getId());
        ProductCraftEntity current = lockAndCheckVersion(input.getId(), input.getVersion(), "编辑工艺说明");

        ProductCraftUpdateDTO original = BeanUtil.copy(current, ProductCraftUpdateDTO.class);
        ProductCraftUpdateDTO merged = fieldAccess.merge(original, input);

        String nextCode = StringUtils.stripToNull(merged.getCode());
        String nextName = StringUtils.stripToNull(merged.getName());
        if (nextCode == null || nextName == null || merged.getCategoryId() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所属分类、编码和名称不能为空",
                    "编辑工艺说明", String.valueOf(current.getId()));
        }
        if (Objects.equals(current.getAutoCode(), ProductArchiveEnums.FLAG_YES)
                && !Objects.equals(current.getCode(), nextCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "系统自动生成的编码不可修改",
                    "编辑工艺说明", String.valueOf(current.getId()));
        }

        if (!Objects.equals(current.getCategoryId(), merged.getCategoryId())) {
            ProductCraftCategoryEntity targetCategory = productCraftCategoryDao.selectForUpdate(merged.getCategoryId());
            if (targetCategory == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "所属工艺说明分类不存在",
                        "编辑工艺说明", String.valueOf(merged.getCategoryId()));
            }
        }
        if (!Objects.equals(current.getCode(), nextCode)) {
            assertUniqueCode(nextCode, current.getId(), "编辑工艺说明");
        }

        List<Long> currentImageIds = safeList(current.getImageFileIds());
        List<Long> currentAttachmentIds = safeList(current.getAttachmentFileIds());
        List<Long> nextImageIds = fieldAccess.submitted(input, FIELD_IMAGE_FILE_IDS)
                ? deduplicateIds(merged.getImageFileIds())
                : currentImageIds;
        List<Long> nextAttachmentIds = fieldAccess.submitted(input, FIELD_ATTACHMENT_FILE_IDS)
                ? deduplicateIds(merged.getAttachmentFileIds())
                : currentAttachmentIds;

        // 禁止同一文件同时绑定到图片与附件两个字段，并核验全部新增绑定文件的合法归属
        assertDisjointFileGroups(nextImageIds, nextAttachmentIds, "编辑工艺说明");
        Set<Long> ownExistingFiles = new HashSet<>(currentImageIds);
        ownExistingFiles.addAll(currentAttachmentIds);
        if (!Objects.equals(currentImageIds, nextImageIds)) {
            verifyCraftFileBindings(nextImageIds, ownExistingFiles, current.getId(), "编辑工艺说明");
        }
        if (!Objects.equals(currentAttachmentIds, nextAttachmentIds)) {
            verifyCraftFileBindings(nextAttachmentIds, ownExistingFiles, current.getId(), "编辑工艺说明");
        }

        String nextDescription = normalizeOptionalText(merged.getDescription());
        String nextRemark = normalizeOptionalText(merged.getRemark());

        boolean changed = false;
        ProductCraftEntity patch = new ProductCraftEntity();
        patch.setVersion(current.getVersion());
        LambdaUpdateWrapper<ProductCraftEntity> wrapper = Wrappers.lambdaUpdate(ProductCraftEntity.class)
                .eq(ProductCraftEntity::getId, current.getId());

        if (!Objects.equals(current.getCategoryId(), merged.getCategoryId())) {
            wrapper.set(ProductCraftEntity::getCategoryId, merged.getCategoryId());
            changed = true;
        }
        if (!Objects.equals(current.getCode(), nextCode)) {
            wrapper.set(ProductCraftEntity::getCode, nextCode);
            changed = true;
        }
        if (!Objects.equals(current.getName(), nextName)) {
            wrapper.set(ProductCraftEntity::getName, nextName);
            changed = true;
        }
        if (!Objects.equals(current.getDescription(), nextDescription)) {
            wrapper.set(ProductCraftEntity::getDescription, nextDescription);
            changed = true;
        }
        if (!Objects.equals(currentImageIds, nextImageIds)) {
            patch.setImageFileIds(nextImageIds);
            changed = true;
        }
        if (!Objects.equals(currentAttachmentIds, nextAttachmentIds)) {
            patch.setAttachmentFileIds(nextAttachmentIds);
            changed = true;
        }
        if (!Objects.equals(current.getRemark(), nextRemark)) {
            wrapper.set(ProductCraftEntity::getRemark, nextRemark);
            changed = true;
        }
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("productCraft", input.getId(), input.getExtensions(), false);
        if (!changed && !extensionsChanged) {
            return;
        }

        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, wrapper)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工艺说明数据已变更，请刷新后重试",
                        "编辑工艺说明", String.valueOf(current.getId()));
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工艺说明编码已存在",
                    "编辑工艺说明", String.valueOf(current.getId()));
        }
        log.info("{} - 编辑工艺说明成功, craftId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 单条或批量带版本逻辑删除工艺说明（下游单据引用为快照模式，删除明细不拦下游）。
     *
     * <p>执行流程：步骤一 -> 核验批内主键无重复并按升序排列 ->
     * 步骤二 -> 按主键升序悲观锁定全部目标行，校验全部存在且版本号一致 ->
     * 步骤三 -> 供货分类仍引用任一工艺则拒绝整批，否则复核会话并带版本执行逻辑删除和审计。</p>
     *
     * @param input 带版本批量定位参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ProductCraftBatchVersionDTO input) {
        Map<Long, Integer> versionById = new LinkedHashMap<>();
        for (ProductCraftBatchVersionDTO.Item item : input.getItems()) {
            if (versionById.putIfAbsent(item.getId(), item.getVersion()) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除列表中存在重复工艺说明",
                        "删除工艺说明", String.valueOf(item.getId()));
            }
        }
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - 批量删除工艺说明开始, count: {}", BIZ_NAME, sortedIds.size());

        List<ProductCraftEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的工艺说明，请刷新后重试",
                    "删除工艺说明", String.valueOf(sortedIds.size()));
        }
        Map<Long, ProductCraftEntity> byId = locked.stream()
                .collect(Collectors.toMap(ProductCraftEntity::getId, Function.identity()));

        for (Long id : sortedIds) {
            ProductCraftEntity row = byId.get(id);
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工艺说明数据已变更，请刷新后重试",
                        "删除工艺说明", String.valueOf(id));
            }
        }

        // 供货分类实时引用工艺主键，须在同一批的第一条写入前核对全部映射。
        if (super.baseMapper.referencedBySupplyCategory(sortedIds)) {
            // 仅返回冲突原因，不展示超出当前工艺权限的供货分类名称。
            throw businessError(UserErrorCode.PARAM_ERROR, "所选工艺仍被供货分类引用，请先解除映射",
                    "删除工艺说明", String.valueOf(sortedIds.size()));
        }
        // 所有版本和实时引用均已核对后才开始整批写入。
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (Long id : sortedIds) {
            ProductCraftEntity row = byId.get(id);
            int affected = super.baseMapper.softDeleteByIdAndVersion(id, row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工艺说明数据已变更，请刷新后重试",
                        "删除工艺说明", String.valueOf(id));
            }
            publishAuditEventAfterCommit(id, DataChangeLogActionEnum.DELETE, "删除工艺说明", List.of());
        }
        log.info("{} - 批量删除工艺说明成功, count: {}", BIZ_NAME, sortedIds.size());
    }

    /**
     * 经受保护目录、草稿上传人或已绑定记录字段查看权校验后，调用 {@code IFileStorageService.openStream} 流式输出文件。
     *
     * <p>执行流程：步骤一 -> 复核当前会话并校验文件存在、未删且严格归属 craft/ 受保护子目录 ->
     * 步骤二 -> 反查绑定该文件的未删除工艺说明记录：未绑定草稿仅放行上传人本人；已绑定则校验对应图片或附件字段查看权 ->
     * 步骤三 -> 仅对安全白名单后缀开放 inline 预览，下载或其余类型强制 attachment + octet-stream ->
     * 步骤四 -> 调用 fileStorageService.openStream 流式写出至 HTTP 响应并关闭流。</p>
     *
     * @param fileId   公共文件主键 ID
     * @param download 是否以附件下载模式返回
     * @param response HTTP 响应对象
     * @throws IOException 读取存储流或写入响应失败时抛出
     */
    @Override
    public void streamFile(Long fileId, boolean download, HttpServletResponse response) throws IOException {
        if (fileId == null || fileId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "文件 ID 不合法", "读取工艺说明文件", String.valueOf(fileId));
        }
        RequestUtil.verifyCurrentSession();
        FileEntity file = fileDao.selectById(fileId);
        if (file == null
                || DeletedEnum.DELETED.equalsValue(file.getDeleted())
                || !FileFolderTypeEnum.PRODUCT_TECH_ARCHIVE.equalsValue(file.getFolderType())
                || !FileFolderTypeEnum.isProductCraftKey(file.getFileKey())) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "文件不存在或不属于工艺说明目录",
                    "读取工艺说明文件", String.valueOf(fileId));
        }

        // 反查绑定记录以区分草稿上传人鉴权与已绑定字段查看权鉴权
        List<ProductCraftEntity> bindings = super.baseMapper.selectByFileId(fileId);
        if (bindings.isEmpty()) {
            Long currentUserId = RequestUtil.getRequestUserId();
            if (currentUserId == null || !Objects.equals(file.getCreateBy(), currentUserId)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "无权访问他人上传的草稿文件",
                        "读取工艺说明文件", String.valueOf(fileId));
            }
        } else {
            boolean canViewImages = fieldAccess.canView(ProductArchiveEnums.RESOURCE_CRAFT, FIELD_IMAGE_FILE_IDS);
            boolean canViewAttachments = fieldAccess.canView(ProductArchiveEnums.RESOURCE_CRAFT, FIELD_ATTACHMENT_FILE_IDS);
            boolean allowed = false;
            for (ProductCraftEntity craft : bindings) {
                if (canViewImages && safeList(craft.getImageFileIds()).contains(fileId)) {
                    allowed = true;
                    break;
                }
                if (canViewAttachments && safeList(craft.getAttachmentFileIds()).contains(fileId)) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) {
                throw businessError(UserErrorCode.NO_PERMISSION, "当前账号无权查看该工艺说明文件",
                        "读取工艺说明文件", String.valueOf(fileId));
            }
        }

        log.info("{} - 流式读取工艺说明受保护文件, fileId: {}", BIZ_NAME, fileId);
        writeProtectedStream(file, download, response);
    }

    /**
     * 按当前筛选条件与排序跨页全量查询导出数据（上限 10,000 行，不含图片与附件二进制原文件）。
     *
     * <p>执行流程：步骤一 -> 校验表头筛选排序与分类展开 ->
     * 步骤二 -> 查询上限加 1 条判界，空结果或超限立即拒绝 ->
     * 步骤三 -> 批量填充审计人姓名并转换为导出模型列表返回。</p>
     *
     * @param query 筛选与排序参数
     * @return 受控导出模型列表
     */
    @Override
    public List<ProductCraftExcelVO> queryExport(ProductCraftQueryDTO query) {
        ProductCraftQueryDTO safeQuery = prepareSafeQuery(query);
        log.info("{} - 导出工艺说明开始, keyword: {}", BIZ_NAME, StringUtils.defaultString(safeQuery.getKeyword()));
        List<Long> categoryIds = safeQuery.getCategoryId() == null
                ? null
                : productCraftCategoryService.listSelfAndDescendantIds(safeQuery.getCategoryId());
        List<ProductCraftVO> rows = super.baseMapper.queryExportList(safeQuery, categoryIds, ProductArchiveEnums.MAX_EXPORT_ROWS + 1);
        if (rows.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "当前筛选条件下没有可导出的工艺说明数据", "导出工艺说明", "0");
        }
        if (rows.size() > ProductArchiveEnums.MAX_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "导出数据超过上限 " + ProductArchiveEnums.MAX_EXPORT_ROWS + " 行，请缩小筛选范围后重试",
                    "导出工艺说明", String.valueOf(rows.size()));
        }
        userService.fillAuditNames(rows, ProductArchiveEnums.RESOURCE_CRAFT, false);
        List<ProductCraftExcelVO> result = new ArrayList<>(rows.size());
        for (ProductCraftVO row : rows) {
            ProductCraftExcelVO excel = new ProductCraftExcelVO();
            excel.setCategoryName(row.getCategoryName());
            excel.setCode(row.getCode());
            excel.setName(row.getName());
            excel.setDescription(row.getDescription());
            excel.setRemark(row.getRemark());
            excel.setCreateByName(row.getCreateByName());
            excel.setCreateTime(formatDateTime(row.getCreateTime()));
            excel.setUpdateByName(row.getUpdateByName());
            excel.setUpdateTime(formatDateTime(row.getUpdateTime()));
            result.add(excel);
        }
        return result;
    }

    /**
     * 查询工艺说明下拉选项列表（按字段查看权安全拼接标签，均无查看权回退主键 ID）。
     *
     * <p>执行流程：步骤一 -> 核验 code 与 name 字段查看权 ->
     * 步骤二 -> 最小字段按默认稳定序查询全部未删除工艺说明 ->
     * 步骤三 -> 按权限拼接可见文案返回。</p>
     *
     * @return 下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions() {
        boolean canViewCode = fieldAccess.canView(ProductArchiveEnums.RESOURCE_CRAFT, FIELD_CODE);
        boolean canViewName = fieldAccess.canView(ProductArchiveEnums.RESOURCE_CRAFT, FIELD_NAME);
        List<ProductCraftEntity> rows = super.baseMapper.selectList(Wrappers.lambdaQuery(ProductCraftEntity.class)
                .select(ProductCraftEntity::getId, ProductCraftEntity::getCode, ProductCraftEntity::getName)
                .orderByDesc(ProductCraftEntity::getCreateTime, ProductCraftEntity::getId));
        List<SelectOptionVO> options = new ArrayList<>(rows.size());
        for (ProductCraftEntity row : rows) {
            String label = buildSafeOptionLabel(row.getId(),
                    canViewCode ? row.getCode() : null,
                    canViewName ? row.getName() : null);
            options.add(new SelectOptionVO(row.getId(), label));
        }
        return options;
    }

    /**
     * 分页查询指定工艺说明的受控变更摘要日志（强制绑定业务类型 104）。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性与记录存在 ->
     * 步骤二 -> 强制绑定业务类型 104 与 targetDataId 执行分页查询 ->
     * 步骤三 -> 按 systemUser.realName 裁剪操作人信息返回。</p>
     *
     * @param id    工艺说明主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @Override
    public PageResult<ProductCraftLogVO> queryLogs(Long id, DataChangeLogQueryDTO query) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "工艺说明 ID 不合法", "查询变更日志", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        boolean exists = super.baseMapper.exists(Wrappers.lambdaQuery(ProductCraftEntity.class)
                .eq(ProductCraftEntity::getId, id));
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工艺说明不存在", "查询变更日志", String.valueOf(id));
        }

        DataChangeLogQueryDTO safeQuery = copySafeLogQuery(query, DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_VALUE, id);
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);
        boolean canViewOperatorName = fieldAccess.canView(RESOURCE_SYSTEM_USER, FIELD_REAL_NAME);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean includeOperatorId = canViewOperatorName
                && currentUser != null
                && Boolean.TRUE.equals(currentUser.getAdministratorFlag());

        List<ProductCraftLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            ProductCraftLogVO vo = new ProductCraftLogVO();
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

    /** 校验新增绑定文件严格归属 craft/ 受保护子目录、未被其他记录占用且草稿属于当前上传人。 */
    private void verifyCraftFileBindings(List<Long> targetFileIds, Set<Long> ownExistingFiles,
                                         Long currentCraftId, String action) {
        List<Long> newlyBound = targetFileIds.stream()
                .filter(id -> !ownExistingFiles.contains(id))
                .sorted()
                .toList();
        if (newlyBound.isEmpty()) {
            return;
        }
        Long currentUserId = RequestUtil.getRequestUserId();
        for (Long fileId : newlyBound) {
            FileEntity file = fileDao.selectByIdForUpdate(fileId);
            if (file == null
                    || DeletedEnum.DELETED.equalsValue(file.getDeleted())
                    || !FileFolderTypeEnum.PRODUCT_TECH_ARCHIVE.equalsValue(file.getFolderType())
                    || !FileFolderTypeEnum.isProductCraftKey(file.getFileKey())) {
                throw businessError(UserErrorCode.NO_PERMISSION, "目标文件不存在或不属于工艺说明受保护目录",
                        action, String.valueOf(fileId));
            }
            if (super.baseMapper.existsOtherFileBinding(fileId, currentCraftId)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "该文件已绑定其他工艺说明记录，禁止跨记录复用",
                        action, String.valueOf(fileId));
            }
            if (currentUserId == null || !Objects.equals(file.getCreateBy(), currentUserId)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "无权绑定他人上传的草稿文件",
                        action, String.valueOf(fileId));
            }
        }
    }

    /** 禁止同一文件 ID 在单条工艺说明中同时绑定到图片与附件字段。 */
    private void assertDisjointFileGroups(List<Long> imageIds, List<Long> attachmentIds, String action) {
        if (imageIds.isEmpty() || attachmentIds.isEmpty()) {
            return;
        }
        Set<Long> imageSet = new HashSet<>(imageIds);
        for (Long attachmentId : attachmentIds) {
            if (imageSet.contains(attachmentId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "同一文件不能同时作为图片和附件绑定",
                        action, String.valueOf(attachmentId));
            }
        }
    }

    /** 批量回填受保护图片与附件轻量元数据（不含直链 URL 与存储键）。 */
    private void fillFileMetadata(List<ProductCraftVO> views) {
        if (views.isEmpty()) {
            return;
        }
        boolean canViewImages = fieldAccess.canView(ProductArchiveEnums.RESOURCE_CRAFT, FIELD_IMAGE_FILE_IDS);
        boolean canViewAttachments = fieldAccess.canView(ProductArchiveEnums.RESOURCE_CRAFT, FIELD_ATTACHMENT_FILE_IDS);
        Set<Long> allFileIds = new LinkedHashSet<>();
        for (ProductCraftVO vo : views) {
            if (canViewImages && vo.getImageFileIds() != null) {
                allFileIds.addAll(vo.getImageFileIds());
            }
            if (canViewAttachments && vo.getAttachmentFileIds() != null) {
                allFileIds.addAll(vo.getAttachmentFileIds());
            }
        }
        Map<Long, ProductCraftVO.FileItem> metaById = new HashMap<>();
        if (!allFileIds.isEmpty()) {
            List<FileEntity> files = fileDao.selectList(Wrappers.lambdaQuery(FileEntity.class)
                    .select(FileEntity::getId, FileEntity::getFileName, FileEntity::getFileSize, FileEntity::getFileType)
                    .eq(FileEntity::getDeleted, DeletedEnum.NOT_DELETED.getValue())
                    .in(FileEntity::getId, allFileIds));
            for (FileEntity file : files) {
                ProductCraftVO.FileItem item = new ProductCraftVO.FileItem();
                item.setId(file.getId());
                item.setFileName(file.getFileName());
                item.setFileSize(file.getFileSize());
                item.setFileType(file.getFileType());
                metaById.put(file.getId(), item);
            }
        }
        for (ProductCraftVO vo : views) {
            vo.setImageFiles(canViewImages ? resolveFileItems(vo.getImageFileIds(), metaById) : null);
            vo.setAttachmentFiles(canViewAttachments ? resolveFileItems(vo.getAttachmentFileIds(), metaById) : null);
        }
    }

    /** 按原始 ID 顺序组装轻量文件元数据列表。 */
    private List<ProductCraftVO.FileItem> resolveFileItems(List<Long> fileIds,
                                                           Map<Long, ProductCraftVO.FileItem> metaById) {
        if (fileIds == null || fileIds.isEmpty()) {
            return List.of();
        }
        List<ProductCraftVO.FileItem> items = new ArrayList<>(fileIds.size());
        for (Long fileId : fileIds) {
            ProductCraftVO.FileItem meta = metaById.get(fileId);
            if (meta != null) {
                items.add(meta);
            }
        }
        return items;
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

    /** 无副作用复制并校验查询条件，包含跨资源分类名称表头权限核验与 LIKE 转义。 */
    ProductCraftQueryDTO prepareSafeQuery(ProductCraftQueryDTO query) {
        ProductCraftQueryDTO source = query == null ? new ProductCraftQueryDTO() : query;
        ProductCraftQueryDTO safe = new ProductCraftQueryDTO();
        safe.setPageNum(source.getPageNum());
        safe.setPageSize(source.getPageSize());
        safe.setSearchCount(source.getSearchCount());
        safe.setSortItemList(source.getSortItemList());
        safe.setHeaderSort(source.getHeaderSort());
        safe.setCategoryId(source.getCategoryId());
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
        // 若表头筛选或排序引用了跨资源 categoryName，额外校验分类名称查看权
        boolean usesCategoryName = (safe.getHeaderSort() != null && "categoryName".equals(safe.getHeaderSort().getField()))
                || (safe.getHeaderFilters() != null && safe.getHeaderFilters().stream()
                .anyMatch(f -> f != null && "categoryName".equals(f.getField())));
        if (usesCategoryName && !fieldAccess.canView(ProductArchiveEnums.RESOURCE_CRAFT_CATEGORY, FIELD_NAME)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少工艺说明分类名称查看权，无法按分类名称筛选或排序",
                    "表头校验", "categoryName");
        }
        safe.setKeyword(escapeLikeTerm(source.getKeyword()));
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

    /** 校验工艺说明编码全局唯一性。 */
    private void assertUniqueCode(String code, Long excludeId, String action) {
        boolean codeExists = super.baseMapper.exists(Wrappers.lambdaQuery(ProductCraftEntity.class)
                .eq(ProductCraftEntity::getCode, code)
                .ne(excludeId != null, ProductCraftEntity::getId, excludeId));
        if (codeExists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "工艺说明编码已存在", action, code);
        }
    }

    /** 悲观锁定单条未删除工艺说明并核对版本号。 */
    private ProductCraftEntity lockAndCheckVersion(Long id, Integer expectedVersion, String action) {
        ProductCraftEntity current = super.baseMapper.selectForUpdate(id);
        if (current == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "工艺说明不存在", action, String.valueOf(id));
        }
        if (!Objects.equals(current.getVersion(), expectedVersion)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "工艺说明数据已变更，请刷新后重试",
                    action, String.valueOf(id));
        }
        return current;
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

    /** 返回非空有序列表副本，避免空指针。 */
    private List<Long> safeList(List<Long> source) {
        return source == null ? List.of() : source;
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

    /** 在事务提交后发布工艺说明数据变更审计事件（104）。 */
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
                DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_VALUE,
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

    /** 将日期时间按标准格式转为导出文本。 */
    private String formatDateTime(LocalDateTime time) {
        return time == null ? "" : DateUtil.format(time, DateFormatterEnum.YMD_HMS);
    }

    /** 统一打印 error 日志并构造业务异常。 */
    private BusinessException businessError(UserErrorCode code, String message, String operation, String keyValue) {
        BusinessException exception = new BusinessException(code, message);
        log.error("{} - {}, target: {}", BIZ_NAME, operation, keyValue, exception);
        return exception;
    }
}
