package com.diluxue.diplus.boot.module.business.product;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.enumeration.ExcelImportStatusEnum;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.craft.dao.ProductCraftCategoryDao;
import com.diluxue.diplus.boot.module.business.product.craft.dao.ProductCraftDao;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftAddDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryActionDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftEntity;
import com.diluxue.diplus.boot.module.business.product.craft.service.ProductCraftCategoryService;
import com.diluxue.diplus.boot.module.business.product.craft.service.impl.ProductCraftCategoryServiceImpl;
import com.diluxue.diplus.boot.module.business.product.craft.service.impl.ProductCraftServiceImpl;
import com.diluxue.diplus.boot.module.business.product.size.dao.ProductSizeDao;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.ProductSizeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.size.domain.entity.ProductSizeEntity;
import com.diluxue.diplus.boot.module.business.product.size.service.impl.ProductSizeServiceImpl;
import com.diluxue.diplus.boot.module.business.product.sizegroup.dao.ProductSizeGroupDao;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.dto.ProductSizeGroupUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.entity.ProductSizeGroupEntity;
import com.diluxue.diplus.boot.module.business.product.sizegroup.service.impl.ProductSizeGroupServiceImpl;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartCategoryDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartValueDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartActionDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartBatchSaveDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartImportDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.query.ProductSizePartQueryDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartEntity;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartValueEntity;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartCategoryVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartMatrixVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartCategoryService;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartImporter;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartService;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.impl.ProductSizePartCategoryServiceImpl;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.impl.ProductSizePartServiceImpl;
import com.diluxue.diplus.boot.module.business.product.suitpart.dao.ProductSuitPartDao;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartAddDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartBatchVersionDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.entity.ProductSuitPartEntity;
import com.diluxue.diplus.boot.module.business.product.suitpart.service.impl.ProductSuitPartServiceImpl;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 产品基础 3 档案（套装部位、工艺说明及分类、尺寸部位及分类）与尺码反向拦截核心服务单元测试。
 *
 * <p>覆盖 SP/CF/CR/ZC/ZP 发号及授权改码、四语种不自动复制、受保护文件防跨记录盗绑与权限收回拒绝、
 * 尺寸部位分类更换尺码组与跨异组移动 D01 特殊清空权限裁决、真实 Jackson 绑定下的整分类原子保存逐行权限合并、
 * 双删除语义、13 列同步导入整批回滚、动态尺码列导出及尺码组/尺码删除与移组反向引用拦截。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
class ProductBaseArchivesServiceTest {

    /** 生产字段权限注册表。 */
    private final FieldAccess fieldAccess = MvcConfig.fieldAccess();

    /** 生产主 ObjectMapper，用于真实 JSON 反序列化测试。 */
    private final ObjectMapper objectMapper = buildPrimaryMapper(fieldAccess);

    /**
     * 预先初始化全部涉及实体的 MyBatis-Plus Lambda 元数据缓存。
     *
     * <p>执行流程：步骤一 -> 逐个调用 TableInfoHelper.initTableInfo 注册实体元数据。</p>
     */
    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ProductSuitPartEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductCraftCategoryEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductCraftEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductSizePartCategoryEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductSizePartEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductSizePartValueEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductSizeGroupEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductSizeEntity.class);
        TableInfoHelper.initTableInfo(assistant, FileEntity.class);
    }

    /**
     * 每次测试结束后清理线程上下文。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove 清理当前线程用户与权限源。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证套装部位留空发 SP 码及授权改码、四语种不自动复制中文、带版本删除冲突整批拒绝及下拉防泄露。
     *
     * <p>执行流程：步骤一 -> 测试留空新建自动发 SP 码且四语种保持空串 ->
     * 步骤二 -> 测试仅查看编码不写入、授权改码转手工来源及重号拦截 ->
     * 步骤三 -> 测试批量删除版本冲突整批拒绝 ->
     * 步骤四 -> 测试无编码和名称查看权时下拉选项回退主键 ID。</p>
     */
    @Test
    void suitPartAllowsAuthorizedCodeCorrectionWithoutAutoCopyAndChecksVersionedDelete() {
        bindAdmin(1001L);
        ProductSuitPartDao dao = mock(ProductSuitPartDao.class);
        BizNoUtil bizNoUtil = mock(BizNoUtil.class);
        UserService userService = mock(UserService.class);
        DataChangeLogDao logDao = mock(DataChangeLogDao.class);
        AuditEventPublisher publisher = mock(AuditEventPublisher.class);
        ProductSuitPartServiceImpl service = new ProductSuitPartServiceImpl(fieldAccess, bizNoUtil, userService, logDao, publisher);
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", dao);

        when(bizNoUtil.generateOrderNo(BizOrderTypeEnum.PRODUCT_SUIT_PART)).thenReturn("SP2612240800000001");
        when(dao.exists(any())).thenReturn(false);
        when(dao.insert(any(ProductSuitPartEntity.class))).thenAnswer(inv -> {
            ProductSuitPartEntity e = inv.getArgument(0);
            e.setId(901L);
            return 1;
        });

        ProductSuitPartAddDTO add = new ProductSuitPartAddDTO();
        add.setName("上衣");
        Long createdId = service.create(add);
        assertEquals(901L, createdId);

        ArgumentCaptor<ProductSuitPartEntity> captor = ArgumentCaptor.forClass(ProductSuitPartEntity.class);
        verify(dao).insert(captor.capture());
        ProductSuitPartEntity saved = captor.getValue();
        assertEquals("SP2612240800000001", saved.getCode());
        assertEquals(ProductArchiveEnums.FLAG_YES, saved.getAutoCode());
        assertEquals("", saved.getNameEn());
        assertEquals("", saved.getNameTw());
        assertEquals("", saved.getNameVi());
        assertEquals("", saved.getNameJa());

        // 已有自动编码仅在授权且实际改码时转手工来源。
        ProductSuitPartEntity existing = saved;
        when(dao.selectForUpdate(901L)).thenReturn(existing);
        ProductSuitPartUpdateDTO update = new ProductSuitPartUpdateDTO();
        update.setId(901L);
        update.setVersion(0);
        update.setCode(" 001-自定义A ");
        bindNormalUser(1002L, List.of(ProductArchiveEnums.PERM_SUIT_PART_UPDATE), List.of(
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SUIT_PART, "code", true, false)));
        RequestUtil.recordSubmittedProperties(update, Set.of("code"));
        service.update(update);
        verify(dao, never()).update(any(), any());

        bindNormalUser(1002L, List.of(ProductArchiveEnums.PERM_SUIT_PART_UPDATE), List.of(
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SUIT_PART, "code", true, true)));
        RequestUtil.recordSubmittedProperties(update, Set.of("code"));
        when(dao.update(any(), any())).thenAnswer(inv -> {
            LambdaUpdateWrapper<ProductSuitPartEntity> patch = inv.getArgument(1);
            assertTrue(patch.getSqlSet().contains("auto_code"));
            assertTrue(patch.getParamNameValuePairs().containsValue("001-自定义A"));
            assertTrue(patch.getParamNameValuePairs().containsValue(ProductArchiveEnums.FLAG_NO));
            return 1;
        });
        service.update(update);
        verify(dao).update(any(), any());
        when(dao.exists(any())).thenReturn(true);
        assertEquals(UserErrorCode.ALREADY_EXIST, assertThrows(BusinessException.class, () -> service.update(update)).getErrorCode());
        bindAdmin(1001L);

        // 批量删除版本冲突整批拒绝
        ProductSuitPartBatchVersionDTO.Item delItem = new ProductSuitPartBatchVersionDTO.Item();
        delItem.setId(901L);
        delItem.setVersion(99);
        ProductSuitPartBatchVersionDTO delDto = new ProductSuitPartBatchVersionDTO();
        delDto.setItems(List.of(delItem));
        when(dao.selectByIdsForUpdate(List.of(901L))).thenReturn(List.of(existing));
        BusinessException conflictEx = assertThrows(BusinessException.class, () -> service.delete(delDto));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, conflictEx.getErrorCode());
        verify(dao, never()).softDeleteByIdAndVersion(any(), any(), any(), any());

        // 下拉选项无编码/名称查看权时回退主键 ID
        bindNormalUser(1002L, List.of(), List.of());
        when(dao.selectList(any())).thenReturn(List.of(existing));
        List<SelectOptionVO> options = service.queryOptions();
        assertEquals(1, options.size());
        assertEquals("901", options.get(0).getLabel());
    }

    /**
     * 验证工艺说明分类删前锁检、受保护文件跨记录盗绑拦截与收回查看权后流式读取拒绝。
     *
     * <p>执行流程：步骤一 -> 分类下存在工艺说明时删除拦截 ->
     * 步骤二 -> 工艺说明新建尝试盗绑其他记录文件或非 craft/ 目录文件均抛 NO_PERMISSION ->
     * 步骤三 -> streamFile 在草稿非上传人或已绑定且无 imageFileIds 查看权时抛 30005 且不调用 openStream；有查看权时正常流式返回。</p>
     *
     * @throws Exception 流读取测试异常
     */
    @Test
    void craftCategoryDeleteGuardAndCraftProtectedFileSecurity() throws Exception {
        bindAdmin(1001L);
        ProductCraftCategoryDao catDao = mock(ProductCraftCategoryDao.class);
        ProductCraftDao craftDao = mock(ProductCraftDao.class);
        BizNoUtil bizNoUtil = mock(BizNoUtil.class);
        UserService userService = mock(UserService.class);
        DataChangeLogDao logDao = mock(DataChangeLogDao.class);
        AuditEventPublisher publisher = mock(AuditEventPublisher.class);
        FileDao fileDao = mock(FileDao.class);
        IFileStorageService storageService = mock(IFileStorageService.class);
        ProductCraftCategoryService catService = mock(ProductCraftCategoryService.class);

        ProductCraftCategoryServiceImpl catServiceImpl = new ProductCraftCategoryServiceImpl(
                fieldAccess, bizNoUtil, userService, craftDao, logDao, publisher);
        ReflectionTestUtils.setField(catServiceImpl, "baseMapper", catDao);

        // 1. 分类存在归属工艺说明 -> 拒绝删除
        ProductCraftCategoryEntity catEntity = new ProductCraftCategoryEntity();
        catEntity.setId(11L);
        catEntity.setVersion(1);
        when(catDao.selectForUpdate(11L)).thenReturn(catEntity);
        when(catDao.countChildrenForUpdate(11L)).thenReturn(0);
        when(craftDao.countByCategoryIdForUpdate(11L)).thenReturn(2);
        ProductCraftCategoryActionDTO delCat = new ProductCraftCategoryActionDTO();
        delCat.setId(11L);
        delCat.setVersion(1);
        BusinessException delCatEx = assertThrows(BusinessException.class, () -> catServiceImpl.delete(delCat));
        assertTrue(delCatEx.getMessage().contains("2"));

        // 2. 工艺说明保存防跨记录盗绑
        ProductCraftServiceImpl craftService = new ProductCraftServiceImpl(
                fieldAccess, bizNoUtil, userService, catService, catDao, fileDao, storageService, logDao, publisher);
        ReflectionTestUtils.setField(craftService, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(craftService, "baseMapper", craftDao);

        when(bizNoUtil.generateOrderNo(BizOrderTypeEnum.PRODUCT_CRAFT)).thenReturn("CR2612240800000001");
        when(craftDao.exists(any())).thenReturn(false);

        FileEntity stolenFile = new FileEntity();
        stolenFile.setId(801L);
        stolenFile.setFolderType(FileFolderTypeEnum.PRODUCT_TECH_ARCHIVE.getValue());
        stolenFile.setFileKey("private/product/tech-archive/craft/2026/a.png");
        stolenFile.setFileName("a.png");
        stolenFile.setFileType("png");
        stolenFile.setCreateBy(1001L);
        stolenFile.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        when(fileDao.selectByIdForUpdate(801L)).thenReturn(stolenFile);
        when(craftDao.existsOtherFileBinding(801L, null)).thenReturn(true);

        ProductCraftAddDTO craftAdd = new ProductCraftAddDTO();
        craftAdd.setCategoryId(11L);
        craftAdd.setName("烫钻工艺");
        craftAdd.setImageFileIds(List.of(801L));
        BusinessException stealEx = assertThrows(BusinessException.class, () -> craftService.create(craftAdd));
        assertEquals(UserErrorCode.NO_PERMISSION, stealEx.getErrorCode());

        // 3. streamFile：已绑定文件，撤销 imageFileIds 查看权 -> 30005 且不调用 openStream
        ProductCraftEntity boundCraft = new ProductCraftEntity();
        boundCraft.setId(501L);
        boundCraft.setImageFileIds(List.of(801L));
        when(fileDao.selectById(801L)).thenReturn(stolenFile);
        when(craftDao.selectByFileId(801L)).thenReturn(List.of(boundCraft));

        bindNormalUser(2002L, List.of(ProductArchiveEnums.PERM_CRAFT_QUERY), List.of());
        MockHttpServletResponse deniedResp = new MockHttpServletResponse();
        BusinessException streamDenied = assertThrows(BusinessException.class,
                () -> craftService.streamFile(801L, false, deniedResp));
        assertEquals(UserErrorCode.NO_PERMISSION, streamDenied.getErrorCode());
        verify(storageService, never()).openStream(any());

        // 授予 imageFileIds 查看权 -> 调用 openStream 输出字节与安全头
        bindNormalUser(2002L, List.of(ProductArchiveEnums.PERM_CRAFT_QUERY),
                List.of(new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_CRAFT, "imageFileIds", true, false)));
        byte[] payload = "PNGDATA".getBytes(StandardCharsets.UTF_8);
        when(storageService.openStream(stolenFile.getFileKey())).thenReturn(new ByteArrayInputStream(payload));
        MockHttpServletResponse okResp = new MockHttpServletResponse();
        craftService.streamFile(801L, false, okResp);
        assertArrayEquals(payload, okResp.getContentAsByteArray());
        assertEquals("nosniff", okResp.getHeader("X-Content-Type-Options"));
        assertEquals("image/png", okResp.getContentType());
    }

    /**
     * 验证尺寸部位分类正背面图不赋反及更换尺码组时 D01 特殊清空权限裁决与级联清空。
     *
     * <p>执行流程：步骤一 -> 新建分类核对 frontImageFileId 与 backImageFileId 严格不赋反 ->
     * 步骤二 -> 更换尺码组时原 baseSizeId 非空且缺 baseSizeId 修改权，拒绝操作 ->
     * 步骤三 -> 补齐 baseSizeId 修改权但存在非空尺码明细且缺 sizeValues 修改权，拒绝操作 ->
     * 步骤四 -> 权限齐全时允许更换并调用 softDeleteByCategoryId 级联清空分类明细。</p>
     */
    @Test
    void sizePartCategoryPreservesDiagramSidesAndEnforcesD01OnSizeGroupChange() {
        ProductSizePartCategoryDao catDao = mock(ProductSizePartCategoryDao.class);
        ProductSizePartDao partDao = mock(ProductSizePartDao.class);
        ProductSizePartValueDao valDao = mock(ProductSizePartValueDao.class);
        ProductSizeGroupDao groupDao = mock(ProductSizeGroupDao.class);
        ProductSizeDao sizeDao = mock(ProductSizeDao.class);
        FileDao fileDao = mock(FileDao.class);
        BizNoUtil bizNoUtil = mock(BizNoUtil.class);
        UserService userService = mock(UserService.class);
        DataScopeOperations scopes = mock(DataScopeOperations.class);
        DataChangeLogDao logDao = mock(DataChangeLogDao.class);
        AuditEventPublisher publisher = mock(AuditEventPublisher.class);

        when(scopes.query(any(LambdaQueryWrapper.class), any(), any())).thenAnswer(inv -> inv.getArgument(0));

        ProductSizePartCategoryServiceImpl catService = new ProductSizePartCategoryServiceImpl(
                fieldAccess, bizNoUtil, userService, scopes, groupDao, sizeDao,
                partDao, valDao, fileDao, logDao, publisher);
        ReflectionTestUtils.setField(catService, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(catService, "baseMapper", catDao);

        // 1. 新建分类：正背面图独立保存，绝不赋反
        bindAdmin(1001L);
        when(bizNoUtil.generateOrderNo(BizOrderTypeEnum.PRODUCT_SIZE_PART_CATEGORY)).thenReturn("ZC2612240800000001");
        when(catDao.exists(any())).thenReturn(false);
        when(catDao.selectMaxSortOrder(0L)).thenReturn(0);
        when(fileDao.selectByIdForUpdate(701L)).thenReturn(validSizePartFile(701L, 1001L));
        when(fileDao.selectByIdForUpdate(702L)).thenReturn(validSizePartFile(702L, 1001L));
        when(catDao.insert(any(ProductSizePartCategoryEntity.class))).thenAnswer(inv -> {
            ProductSizePartCategoryEntity e = inv.getArgument(0);
            e.setId(51L);
            return 1;
        });

        ProductSizePartCategoryAddDTO add = new ProductSizePartCategoryAddDTO();
        add.setName("上装");
        add.setFrontImageFileId(701L);
        add.setBackImageFileId(702L);
        catService.create(add);

        ArgumentCaptor<ProductSizePartCategoryEntity> insertCaptor = ArgumentCaptor.forClass(ProductSizePartCategoryEntity.class);
        verify(catDao).insert(insertCaptor.capture());
        assertEquals(701L, insertCaptor.getValue().getFrontImageFileId());
        assertEquals(702L, insertCaptor.getValue().getBackImageFileId());

        // 2. 更换尺码组 D01 规则校验
        ProductSizePartCategoryEntity current = new ProductSizePartCategoryEntity();
        current.setId(51L);
        current.setParentId(0L);
        current.setCode("ZC01");
        current.setAutoCode(0);
        current.setName("上装");
        current.setSizeGroupId(10L);
        current.setBaseSizeId(101L);
        current.setDetailSkipFlag(0);
        current.setSortOrder(1);
        current.setRemark("");
        current.setVersion(1);
        when(catDao.selectForUpdate(51L)).thenReturn(current);

        ProductSizeGroupEntity newGroup = new ProductSizeGroupEntity();
        newGroup.setId(20L);
        newGroup.setDisabledFlag(false);
        when(groupDao.selectOne(any())).thenReturn(newGroup);

        ProductSizePartCategoryUpdateDTO changeGroup = new ProductSizePartCategoryUpdateDTO();
        changeGroup.setId(51L);
        changeGroup.setVersion(1);
        changeGroup.setSizeGroupId(20L);
        RequestUtil.recordSubmittedProperties(changeGroup, Set.of("sizeGroupId"));

        // 2a. 仅授予 sizeGroupId 改权，缺少 baseSizeId 改权 -> 30005
        bindNormalUser(2001L, List.of("product:sizeGroup:query", ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_UPDATE), List.of(
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, "sizeGroupId", true, true)
        ));
        BusinessException noBaseEx = assertThrows(BusinessException.class, () -> catService.update(changeGroup));
        assertEquals(UserErrorCode.NO_PERMISSION, noBaseEx.getErrorCode());

        // 2b. 补齐 baseSizeId 改权，但分类下有非空尺寸明细且缺 productSizePart.sizeValues 改权 -> 30005
        when(valDao.existsNonEmptyByCategoryIdForUpdate(51L)).thenReturn(true);
        bindNormalUser(2001L, List.of("product:sizeGroup:query", ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_UPDATE), List.of(
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, "sizeGroupId", true, true),
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, "baseSizeId", true, true)
        ));
        BusinessException noValuesEx = assertThrows(BusinessException.class, () -> catService.update(changeGroup));
        assertEquals(UserErrorCode.NO_PERMISSION, noValuesEx.getErrorCode());
        verify(valDao, never()).softDeleteByCategoryId(any(), any(), any());

        // 2c. 权限齐全 -> 事务更新分类并级联软删该分类下全部尺寸明细
        bindNormalUser(2001L, List.of("product:sizeGroup:query", ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_UPDATE), List.of(
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, "sizeGroupId", true, true),
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, "baseSizeId", true, true),
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART, "sizeValues", true, true)
        ));
        when(catDao.update(any(), any())).thenReturn(1);
        catService.update(changeGroup);
        verify(valDao, times(1)).softDeleteByCategoryId(eq(51L), eq(2001L), any());
    }

    /**
     * 验证尺寸部位整分类保存真实 Jackson 绑定逐行权限合并、跨分类行 ID 拒绝、双删除与跨异组移动 D01 拦截。
     *
     * <p>执行流程：步骤一 -> 通过主 ObjectMapper 反序列化整分类保存 JSON（混合新增+修改+删除+省略+清空+0值+无权夹带） ->
     * 步骤二 -> 验证跨分类行 ID 立即抛 NO_PERMISSION ->
     * 步骤三 -> 验证合法混合提交仅更新有权字段、保留省略/无权字段并级联软删 deleteItems ->
     * 步骤四 -> 验证跨不同尺码组移动存在非空明细时缺 sizeValues 修改权被拒（D01）。</p>
     *
     * @throws Exception JSON 解析异常
     */
    @Test
    void sizePartBatchSaveCrossCategoryGuardMoveD01AndDynamicExport() throws Exception {
        ProductSizePartDao partDao = mock(ProductSizePartDao.class);
        ProductSizePartCategoryDao catDao = mock(ProductSizePartCategoryDao.class);
        ProductSizePartValueDao valDao = mock(ProductSizePartValueDao.class);
        ProductSizePartCategoryService catService = mock(ProductSizePartCategoryService.class);
        ProductSizeGroupDao groupDao = mock(ProductSizeGroupDao.class);
        ProductSizeDao sizeDao = mock(ProductSizeDao.class);
        FileDao fileDao = mock(FileDao.class);
        IFileStorageService storageService = mock(IFileStorageService.class);
        BizNoUtil bizNoUtil = mock(BizNoUtil.class);
        UserService userService = mock(UserService.class);
        DataScopeOperations scopes = mock(DataScopeOperations.class);
        DataChangeLogDao logDao = mock(DataChangeLogDao.class);
        AuditEventPublisher publisher = mock(AuditEventPublisher.class);

        when(scopes.query(any(LambdaQueryWrapper.class), any(), any())).thenAnswer(inv -> inv.getArgument(0));

        ProductSizePartServiceImpl service = new ProductSizePartServiceImpl(
                fieldAccess, bizNoUtil, userService, scopes, catService, catDao, valDao,
                groupDao, sizeDao, fileDao, storageService, logDao, publisher);
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", partDao);

        ProductSizePartCategoryEntity cat1 = new ProductSizePartCategoryEntity();
        cat1.setId(10L);
        cat1.setSizeGroupId(100L);
        cat1.setVersion(1);
        when(catDao.selectForUpdate(10L)).thenReturn(cat1);

        // 1. 跨分类行 ID 拒绝
        bindAdmin(1001L);
        ProductSizePartEntity otherCatRow = new ProductSizePartEntity();
        otherCatRow.setId(999L);
        otherCatRow.setCategoryId(99L);
        otherCatRow.setVersion(1);
        when(partDao.selectByIdsForUpdate(List.of(999L))).thenReturn(List.of(otherCatRow));
        ProductSizePartBatchSaveDTO crossCatDto = objectMapper.readValue("""
                {"categoryId":"10","categoryVersion":1,"rows":[{"id":"999","version":1,"name":"篡改"}]}
                """, ProductSizePartBatchSaveDTO.class);
        BusinessException crossEx = assertThrows(BusinessException.class, () -> service.saveBatch(crossCatDto));
        assertEquals(UserErrorCode.NO_PERMISSION, crossEx.getErrorCode());

        // 2. 真实 Jackson 绑定混合增/改/删：授予 name/positiveError/status 改权，不授予 remark(locationRemark) 改权
        bindNormalUser(2001L, List.of(
                ProductArchiveEnums.PERM_SIZE_PART_CREATE,
                ProductArchiveEnums.PERM_SIZE_PART_UPDATE,
                ProductArchiveEnums.PERM_SIZE_PART_DELETE
        ), List.of(
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART, "name", true, true),
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART, "positiveError", true, true),
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART, "status", true, true)
        ));

        ProductSizePartEntity existingRow = new ProductSizePartEntity();
        existingRow.setId(101L);
        existingRow.setCategoryId(10L);
        existingRow.setCode("ZP01");
        existingRow.setAutoCode(0);
        existingRow.setName("胸围");
        existingRow.setUnit("cm");
        existingRow.setPositiveError(new BigDecimal("1.5000"));
        existingRow.setLocationRemark("原位置备注");
        existingRow.setStatus(1);
        existingRow.setSortOrder(1);
        existingRow.setVersion(2);

        ProductSizePartEntity toDeleteRow = new ProductSizePartEntity();
        toDeleteRow.setId(102L);
        toDeleteRow.setCategoryId(10L);
        toDeleteRow.setVersion(1);

        when(partDao.selectByIdsForUpdate(List.of(101L))).thenReturn(List.of(existingRow));
        when(partDao.selectByIdsForUpdate(List.of(102L))).thenReturn(List.of(toDeleteRow));
        when(partDao.softDeleteByIdAndVersion(eq(102L), eq(1), eq(2001L), any())).thenReturn(1);
        when(bizNoUtil.generateOrderNos(BizOrderTypeEnum.PRODUCT_SIZE_PART, 1))
                .thenReturn(new LinkedHashSet<>(List.of("ZP2612240800000009")));
        when(partDao.selectMaxSortOrder(10L)).thenReturn(2);
        when(partDao.insert(any(ProductSizePartEntity.class))).thenAnswer(inv -> {
            ProductSizePartEntity e = inv.getArgument(0);
            e.setId(103L);
            return 1;
        });
        when(partDao.update(any(), any())).thenReturn(1);
        when(sizeDao.selectList(any())).thenReturn(List.of());

        ProductSizePartBatchSaveDTO mixedDto = objectMapper.readValue("""
                {
                  "categoryId": "10",
                  "categoryVersion": 1,
                  "rows": [
                    {
                      "id": "101",
                      "version": 2,
                      "positiveError": null,
                      "status": 0,
                      "locationRemark": "越权夹带修改"
                    },
                    {
                      "name": "肩宽",
                      "status": 0,
                      "locationRemark": "越权夹带新增"
                    }
                  ],
                  "deleteItems": [
                    { "id": "102", "version": 1 }
                  ]
                }
                """, ProductSizePartBatchSaveDTO.class);

        service.saveBatch(mixedDto);

        // 核验待删行触发级联软删尺码明细
        verify(valDao).softDeleteBySizePartIds(eq(List.of(102L)), eq(2001L), any());
        verify(partDao).softDeleteByIdAndVersion(eq(102L), eq(1), eq(2001L), any());
        // 核验新增行自动发 ZP 码、保留 status=0、忽略无权 locationRemark
        ArgumentCaptor<ProductSizePartEntity> addCaptor = ArgumentCaptor.forClass(ProductSizePartEntity.class);
        verify(partDao).insert(addCaptor.capture());
        assertEquals("ZP2612240800000009", addCaptor.getValue().getCode());
        assertEquals(0, addCaptor.getValue().getStatus());
        assertEquals("", addCaptor.getValue().getLocationRemark());

        // 3. 跨不同尺码组移动 D01：源分类尺码组 100 -> 目标分类尺码组 200，存在非空明细且缺 sizeValues 改权 -> 30005
        ProductSizePartCategoryEntity targetCat = new ProductSizePartCategoryEntity();
        targetCat.setId(20L);
        targetCat.setSizeGroupId(200L);
        targetCat.setVersion(1);
        when(catDao.selectForUpdate(20L)).thenReturn(targetCat);
        when(catDao.selectBatchIds(any())).thenReturn(List.of(cat1));
        when(partDao.existsCodeInCategory(eq(20L), eq("ZP01"), anyList())).thenReturn(false);
        when(valDao.existsNonEmptyBySizePartIdsForUpdate(List.of(101L))).thenReturn(true);

        bindNormalUser(2001L, List.of(ProductArchiveEnums.PERM_SIZE_PART_MOVE), List.of(
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART, "categoryId", true, true)
        ));
        ProductSizePartActionDTO.Item moveItem = new ProductSizePartActionDTO.Item();
        moveItem.setId(101L);
        moveItem.setVersion(2);
        ProductSizePartActionDTO.Move moveDto = new ProductSizePartActionDTO.Move();
        moveDto.setTargetCategoryId(20L);
        moveDto.setItems(List.of(moveItem));

        BusinessException moveDenied = assertThrows(BusinessException.class, () -> service.move(moveDto));
        assertEquals(UserErrorCode.NO_PERMISSION, moveDenied.getErrorCode());

        // 4. 动态尺码列导出：选中有尺码组分类 + 有 sizeValues/productSize 查看权 -> 产出动态尺码列；无 sizeValues 查看权 -> 动态列为空
        ProductSizePartVO exportRow = new ProductSizePartVO();
        exportRow.setId(101L);
        exportRow.setCategoryId(10L);
        exportRow.setCode("ZP01");
        exportRow.setName("胸围");
        exportRow.setStatus(1);
        when(partDao.queryExportList(any(), anyInt())).thenReturn(List.of(exportRow));
        when(catDao.selectById(10L)).thenReturn(cat1);
        when(groupDao.selectCount(any())).thenReturn(1L);

        ProductSizeEntity sizeS = new ProductSizeEntity();
        sizeS.setId(301L);
        sizeS.setCode("S");
        sizeS.setName("S码");
        when(sizeDao.selectList(any())).thenReturn(List.of(sizeS));

        ProductSizePartValueEntity valS = new ProductSizePartValueEntity();
        valS.setSizePartId(101L);
        valS.setSizeId(301L);
        valS.setSizeValue(new BigDecimal("98.5000"));
        when(valDao.selectBySizePartIds(List.of(101L))).thenReturn(List.of(valS));

        ProductSizePartQueryDTO exportQuery = new ProductSizePartQueryDTO();
        exportQuery.setCategoryId(10L);

        // 4a. 有 sizeValues 与 productSize.name 查看权
        bindNormalUser(2001L, List.of("product:sizeGroup:query"), List.of(
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART, "name", true, false),
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART, "sizeValues", true, false),
                new UserPermission.FieldGrant("productSize", "name", true, false)
        ));
        ProductSizePartService.ExportData withDynamic = service.queryExportData(exportQuery);
        assertEquals(1, withDynamic.dynamicColumns().size());
        assertEquals("S码", withDynamic.dynamicColumns().get(0).title());
        assertEquals(List.of("98.5"), withDynamic.dynamicColumns().get(0).values());

        // 4b. 撤销 sizeValues 查看权 -> 不输出动态尺码列
        bindNormalUser(2001L, List.of("product:sizeGroup:query"), List.of(
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART, "name", true, false),
                new UserPermission.FieldGrant("productSize", "name", true, false)
        ));
        ProductSizePartService.ExportData withoutDynamic = service.queryExportData(exportQuery);
        assertTrue(withoutDynamic.dynamicColumns().isEmpty());
    }

    /**
     * 验证 13 列同步导入器（ProductSizePartImporter）：重复编码与非法数值阻断保存，全对时一次调用 saveImported。
     *
     * <p>执行流程：步骤一 -> 构造两行同分类重复编码，验证返回 VALIDATION_FAILED 且不调用 saveImported ->
     * 步骤二 -> 修正编码与负误差后全量重传，验证返回 SUCCESS 且一次委托 saveImported。</p>
     */
    @Test
    void sizePartImporterBlocksOnErrorsAndSavesOnceWhenAllValid() {
        bindAdmin(1001L);
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        ProductSizePartService service = mock(ProductSizePartService.class);
        ProductSizePartCategoryDao catDao = mock(ProductSizePartCategoryDao.class);
        ProductSizePartDao partDao = mock(ProductSizePartDao.class);

        ProductSizePartImporter importer = new ProductSizePartImporter(validator, fieldAccess, service, catDao, partDao);

        ProductSizePartCategoryEntity cat = new ProductSizePartCategoryEntity();
        cat.setId(10L);
        cat.setCode("ZC01");
        when(catDao.selectList(any())).thenReturn(List.of(cat));
        when(partDao.selectList(any())).thenReturn(List.of());

        // 1. 批内重复编码 -> 校验失败，不保存
        ProductSizePartImportDTO row1 = new ProductSizePartImportDTO();
        row1.setCategoryCode("ZC01");
        row1.setCode("001");
        row1.setName("胸围");
        row1.setPositiveError("-0.5");

        ProductSizePartImportDTO row2 = new ProductSizePartImportDTO();
        row2.setCategoryCode("ZC01");
        row2.setCode("001");
        row2.setName("腰围");

        ExcelImportRequestDTO<ProductSizePartImportDTO> badReq = buildImportRequest(row1, row2);
        ExcelImportResultVO<ProductSizePartImportDTO> badRes = importer.importRows(badReq);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, badRes.getStatus());
        assertEquals(0, badRes.getSavedCount());
        verify(service, never()).saveImported(anyList());

        // 2. 修正后重传（一行保留前导零旧码，一行留空自动发号）-> 一次提交
        row2.setCode("");
        row2.setStatus("停用");
        ExcelImportRequestDTO<ProductSizePartImportDTO> okReq = buildImportRequest(row1, row2);
        ExcelImportResultVO<ProductSizePartImportDTO> okRes = importer.importRows(okReq);
        assertEquals(ExcelImportStatusEnum.SUCCESS, okRes.getStatus());
        assertEquals(2, okRes.getSavedCount());
        verify(service, times(1)).saveImported(anyList());
    }

    /**
     * 验证尺码组删除、尺码删除与尺码跨组移动的反向引用拦截（R03）。
     *
     * <p>执行流程：步骤一 -> 尺码组被 product_size_part_category 引用时 delete 抛 PARAM_ERROR ->
     * 步骤二 -> 尺码被 base_size_id 或 product_size_part_value 引用时 delete 抛 PARAM_ERROR ->
     * 步骤三 -> 尺码跨组移动时被尺寸部位明细引用抛 PARAM_ERROR。</p>
     */
    @Test
    void blocksSizeGroupDeleteAndSizeDeleteOrMoveWhenReferencedBySizePart() {
        bindAdmin(1001L);
        DataScopeOperations scopes = mock(DataScopeOperations.class);
        DataScopeResolver resolver = mock(DataScopeResolver.class);
        BizNoUtil bizNoUtil = mock(BizNoUtil.class);
        ProductSizePartCategoryDao sizePartCategoryDao = mock(ProductSizePartCategoryDao.class);
        ProductSizePartValueDao sizePartValueDao = mock(ProductSizePartValueDao.class);
        ResolvedDataScope allScope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1001L, List.of());
        when(resolver.resolve(any(DataScopeTypeEnum.class))).thenReturn(allScope);

        // 1. 尺码组删除反向拦截
        ProductSizeGroupDao groupDao = mock(ProductSizeGroupDao.class);
        ProductSizeGroupServiceImpl groupService = new ProductSizeGroupServiceImpl(
                fieldAccess, scopes, resolver, bizNoUtil, sizePartCategoryDao);
        ReflectionTestUtils.setField(groupService, "baseMapper", groupDao);

        ProductSizeGroupEntity group = new ProductSizeGroupEntity();
        group.setId(100L);
        group.setVersion(1);
        when(groupDao.lockTarget(100L, allScope)).thenReturn(group);
        when(groupDao.hasReferences(100L)).thenReturn(false);
        when(sizePartCategoryDao.existsBySizeGroupId(100L)).thenReturn(true);

        ProductSizeGroupUpdateDTO delGroup = new ProductSizeGroupUpdateDTO();
        delGroup.setId(100L);
        delGroup.setVersion(1);
        BusinessException groupEx = assertThrows(BusinessException.class, () -> groupService.delete(delGroup));
        assertEquals(UserErrorCode.PARAM_ERROR, groupEx.getErrorCode());
        verify(groupDao, never()).changeDeletion(any(), eq(true), any());

        // 2. 尺码删除与跨组移动反向拦截
        ProductSizeDao sizeDao = mock(ProductSizeDao.class);
        ProductSizeServiceImpl sizeService = new ProductSizeServiceImpl(
                fieldAccess, scopes, resolver, null, groupDao, bizNoUtil, sizePartCategoryDao, sizePartValueDao);
        ReflectionTestUtils.setField(sizeService, "baseMapper", sizeDao);

        ProductSizeEntity size = new ProductSizeEntity();
        size.setId(301L);
        size.setGroupId(100L);
        size.setCode("S");
        size.setName("S");
        size.setAutoCode(false);
        size.setVersion(1);
        when(sizeDao.lockTarget(301L, allScope)).thenReturn(size);
        when(sizeDao.hasReferences(301L)).thenReturn(false);
        when(sizePartCategoryDao.existsByBaseSizeId(301L)).thenReturn(true);

        ProductSizeUpdateDTO delSize = new ProductSizeUpdateDTO();
        delSize.setId(301L);
        delSize.setVersion(1);
        BusinessException sizeDelEx = assertThrows(BusinessException.class, () -> sizeService.delete(delSize));
        assertEquals(UserErrorCode.PARAM_ERROR, sizeDelEx.getErrorCode());

        // 尺码跨组移动：base_size_id 无引用但 product_size_part_value 有引用 -> 拒绝移组
        when(sizePartCategoryDao.existsByBaseSizeId(301L)).thenReturn(false);
        when(sizePartValueDao.existsBySizeId(301L)).thenReturn(true);
        ProductSizeGroupEntity targetGroup = new ProductSizeGroupEntity();
        targetGroup.setId(200L);
        when(groupDao.lockTarget(200L, allScope)).thenReturn(targetGroup);

        ProductSizeUpdateDTO moveSize = new ProductSizeUpdateDTO();
        moveSize.setId(301L);
        moveSize.setGroupId(200L);
        moveSize.setVersion(1);
        RequestUtil.recordSubmittedProperties(moveSize, Set.of("groupId"));
        BusinessException sizeMoveEx = assertThrows(BusinessException.class, () -> sizeService.update(moveSize));
        assertEquals(UserErrorCode.PARAM_ERROR, sizeMoveEx.getErrorCode());
        verify(sizeDao, never()).update(any(), any());
    }

    /**
     * 验证矩阵无可见尺码时不泄漏明细（R02）、尺码列 sizeId 与测量图 measureImageFile 装配（R01/R03）、
     * 仅改尺码明细时递增主表乐观锁版本并防并发覆盖、以及保护历史停用/越界尺码明细不误删（R05）。
     *
     * <p>执行流程：步骤一 -> 无尺码查询权调用 queryMatrix，验证即使数据库存在明细也不泄漏且不查明细表 ->
     * 步骤二 -> 有尺码查询权调用 queryMatrix，验证 SizeColumnVO.sizeId 与 measureImageFile 正确回填 ->
     * 步骤三 -> saveBatch 仅改 sizeValues（清空可见启用 M 码、修改 S 码，数据库另有历史停用/越界旧尺码 999），验证不误删 999 且触发主表版本递增 ->
     * 步骤四 -> 模拟并发版本冲突（partDao.update 返回 0），验证精确抛出 AUTHORIZATION_CONFLICT（30038）。</p>
     *
     * @throws Exception JSON 解析异常
     */
    @Test
    void sizePartMatrixEmptyVisibleSizesDoesNotLeakAndBatchValueSyncLocksVersionAndPreservesHiddenSizes() throws Exception {
        ProductSizePartDao partDao = mock(ProductSizePartDao.class);
        ProductSizePartCategoryDao catDao = mock(ProductSizePartCategoryDao.class);
        ProductSizePartValueDao valDao = mock(ProductSizePartValueDao.class);
        ProductSizePartCategoryService catService = mock(ProductSizePartCategoryService.class);
        ProductSizeGroupDao groupDao = mock(ProductSizeGroupDao.class);
        ProductSizeDao sizeDao = mock(ProductSizeDao.class);
        FileDao fileDao = mock(FileDao.class);
        IFileStorageService storageService = mock(IFileStorageService.class);
        BizNoUtil bizNoUtil = mock(BizNoUtil.class);
        UserService userService = mock(UserService.class);
        DataScopeOperations scopes = mock(DataScopeOperations.class);
        DataChangeLogDao logDao = mock(DataChangeLogDao.class);
        AuditEventPublisher publisher = mock(AuditEventPublisher.class);

        when(scopes.query(any(LambdaQueryWrapper.class), any(), any())).thenAnswer(inv -> inv.getArgument(0));

        ProductSizePartServiceImpl service = new ProductSizePartServiceImpl(
                fieldAccess, bizNoUtil, userService, scopes, catService, catDao, valDao,
                groupDao, sizeDao, fileDao, storageService, logDao, publisher);
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", partDao);

        ProductSizePartCategoryVO catVo = new ProductSizePartCategoryVO();
        catVo.setId(10L);
        catVo.setSizeGroupId(100L);
        when(catService.queryDetail(10L)).thenReturn(catVo);

        ProductSizePartVO rowVo = new ProductSizePartVO();
        rowVo.setId(101L);
        rowVo.setCategoryId(10L);
        rowVo.setName("衣长");
        rowVo.setMeasureImageFileId(603L);
        when(partDao.queryMatrixRows(eq(10L), any())).thenReturn(List.of(rowVo));

        FileEntity measureFile = validSizePartFile(603L, 1001L);
        measureFile.setFileSize(888L);
        when(fileDao.selectList(any())).thenReturn(List.of(measureFile));

        // 1. R02：用户仅有 sizeValues 查看权但无 product:sizeGroup:query（visibleSizes 为空）-> sizeValues 必须为空列表且不查库泄漏
        bindNormalUser(2001L, List.of(ProductArchiveEnums.PERM_SIZE_PART_QUERY), List.of(
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART, "sizeValues", true, false),
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART, "measureImageFileId", true, false)
        ));
        ProductSizePartMatrixVO emptySizeMatrix = service.queryMatrix(10L, new ProductSizePartQueryDTO());
        assertTrue(emptySizeMatrix.getSizes().isEmpty());
        assertNotNull(emptySizeMatrix.getRows().get(0).getSizeValues());
        assertTrue(emptySizeMatrix.getRows().get(0).getSizeValues().isEmpty());
        assertNotNull(emptySizeMatrix.getRows().get(0).getMeasureImageFile());
        assertEquals(603L, emptySizeMatrix.getRows().get(0).getMeasureImageFile().getId());
        verify(valDao, never()).selectBySizePartIds(anyList());

        // 2. R01：具备 product:sizeGroup:query 时，尺码列使用 sizeId 且仅透出可见尺码明细
        bindNormalUser(2001L, List.of(ProductArchiveEnums.PERM_SIZE_PART_QUERY, "product:sizeGroup:query"), List.of(
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART, "sizeValues", true, false)
        ));
        when(groupDao.selectCount(any())).thenReturn(1L);
        ProductSizeEntity sizeS = new ProductSizeEntity();
        sizeS.setId(301L);
        sizeS.setCode("S");
        sizeS.setName("小码");
        sizeS.setSortOrder(1);
        ProductSizeEntity sizeM = new ProductSizeEntity();
        sizeM.setId(302L);
        sizeM.setCode("M");
        sizeM.setName("中码");
        sizeM.setSortOrder(2);
        when(sizeDao.selectList(any())).thenReturn(List.of(sizeS, sizeM));

        ProductSizePartValueEntity valS = new ProductSizePartValueEntity();
        valS.setId(801L);
        valS.setSizePartId(101L);
        valS.setSizeId(301L);
        valS.setSizeValue(new BigDecimal("68.0000"));
        ProductSizePartValueEntity valM = new ProductSizePartValueEntity();
        valM.setId(802L);
        valM.setSizePartId(101L);
        valM.setSizeId(302L);
        valM.setSizeValue(new BigDecimal("70.0000"));
        ProductSizePartValueEntity valDisabledOrOutOfScope = new ProductSizePartValueEntity();
        valDisabledOrOutOfScope.setId(899L);
        valDisabledOrOutOfScope.setSizePartId(101L);
        valDisabledOrOutOfScope.setSizeId(999L);
        valDisabledOrOutOfScope.setSizeValue(new BigDecimal("80.0000"));
        when(valDao.selectBySizePartIds(List.of(101L))).thenReturn(List.of(valS, valM, valDisabledOrOutOfScope));

        ProductSizePartMatrixVO visibleMatrix = service.queryMatrix(10L, new ProductSizePartQueryDTO());
        assertEquals(2, visibleMatrix.getSizes().size());
        assertEquals(301L, visibleMatrix.getSizes().get(0).getSizeId());
        assertEquals(302L, visibleMatrix.getSizes().get(1).getSizeId());
        assertEquals(2, visibleMatrix.getRows().get(0).getSizeValues().size());

        // 3. R05：saveBatch 仅修改 sizeValues（更新 301、清空可见 302，数据库存在历史停用/越界 999）-> 不误删 999 且主表带版本递增
        ProductSizePartCategoryEntity catEntity = new ProductSizePartCategoryEntity();
        catEntity.setId(10L);
        catEntity.setSizeGroupId(100L);
        catEntity.setVersion(1);
        when(catDao.selectForUpdate(10L)).thenReturn(catEntity);

        ProductSizePartEntity existingPart = new ProductSizePartEntity();
        existingPart.setId(101L);
        existingPart.setCategoryId(10L);
        existingPart.setCode("ZP01");
        existingPart.setAutoCode(0);
        existingPart.setName("衣长");
        existingPart.setUnit("cm");
        existingPart.setStatus(1);
        existingPart.setSortOrder(1);
        existingPart.setVersion(2);
        when(partDao.selectByIdsForUpdate(List.of(101L))).thenReturn(List.of(existingPart));
        when(partDao.update(isNull(), any())).thenReturn(1);

        bindNormalUser(2001L, List.of(
                ProductArchiveEnums.PERM_SIZE_PART_UPDATE,
                "product:sizeGroup:query"
        ), List.of(
                new UserPermission.FieldGrant(ProductArchiveEnums.RESOURCE_SIZE_PART, "sizeValues", true, true)
        ));

        ProductSizePartBatchSaveDTO valueOnlyDto = objectMapper.readValue("""
                {
                  "categoryId": "10",
                  "categoryVersion": 1,
                  "rows": [
                    {
                      "id": "101",
                      "version": 2,
                      "sizeValues": [
                        { "sizeId": "301", "sizeValue": "69.5000" }
                      ]
                    }
                  ]
                }
                """, ProductSizePartBatchSaveDTO.class);

        service.saveBatch(valueOnlyDto);

        // 软删仅发生 1 次（针对可见启用 302），绝不误删历史停用/越界 999；更新仅发生 1 次（针对 301）
        verify(valDao, times(1)).update(isNull(), any());
        verify(valDao, times(1)).update(any(ProductSizePartValueEntity.class), any());
        // 仅改尺码明细时，必须执行带期望版本的主表版本递增更新
        verify(partDao, times(1)).update(isNull(), any());

        // 4. R05 并发冲突：仅改尺码明细时若主表版本递增受影响行数 != 1 -> 精确抛出 AUTHORIZATION_CONFLICT（30038）
        when(partDao.update(isNull(), any())).thenReturn(0);
        BusinessException conflictEx = assertThrows(BusinessException.class, () -> service.saveBatch(valueOnlyDto));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, conflictEx.getErrorCode());
    }

    /** 构造归属 size-part/ 受保护目录的模拟文件实体。 */
    private FileEntity validSizePartFile(Long id, Long creatorId) {
        FileEntity file = new FileEntity();
        file.setId(id);
        file.setFolderType(FileFolderTypeEnum.PRODUCT_TECH_ARCHIVE.getValue());
        file.setFileKey("private/product/tech-archive/size-part/2026/" + id + ".png");
        file.setFileName(id + ".png");
        file.setFileType("png");
        file.setCreateBy(creatorId);
        file.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return file;
    }

    /** 构造全量重传导入请求。 */
    private ExcelImportRequestDTO<ProductSizePartImportDTO> buildImportRequest(ProductSizePartImportDTO... dtos) {
        ExcelImportRequestDTO<ProductSizePartImportDTO> req = new ExcelImportRequestDTO<>();
        java.util.List<ExcelImportRowDTO<ProductSizePartImportDTO>> rows = new java.util.ArrayList<>();
        for (int i = 0; i < dtos.length; i++) {
            ExcelImportRowDTO<ProductSizePartImportDTO> row = new ExcelImportRowDTO<>();
            row.setRowNumber(i + 2);
            row.setData(dtos[i]);
            rows.add(row);
        }
        req.setRows(rows);
        return req;
    }

    /** 构建与生产一致的主 ObjectMapper。 */
    private ObjectMapper buildPrimaryMapper(FieldAccess access) {
        JsonConfig jsonConfig = new JsonConfig();
        ReflectionTestUtils.setField(jsonConfig, "fieldAccess", access);
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        jsonConfig.customizer().customize(builder);
        return builder.build();
    }

    /** 绑定超级管理员会话上下文。 */
    private void bindAdmin(Long userId) {
        RequestUtil.setRequestUser(stubUser(userId, "管理员", true));
        UserPermission permission = new UserPermission();
        permission.setPermissionList(List.of());
        permission.setFieldPermissions(List.of());
        RequestUtil.setPermissionSource(() -> permission);
        RequestUtil.setSessionVerifier(() -> { });
    }

    /** 绑定普通非管理员用户上下文与指定操作权限、字段权限。 */
    private void bindNormalUser(Long userId, List<String> perms, List<UserPermission.FieldGrant> fieldGrants) {
        RequestUtil.setRequestUser(stubUser(userId, "普通用户", false));
        UserPermission permission = new UserPermission();
        permission.setPermissionList(perms);
        permission.setFieldPermissions(fieldGrants);
        RequestUtil.setPermissionSource(() -> permission);
        RequestUtil.setSessionVerifier(() -> { });
    }

    /** 构造测试用户上下文。 */
    private RequestUser stubUser(Long userId, String userName, boolean admin) {
        return new RequestUser() {
            @Override
            public Long getId() {
                return userId;
            }

            @Override
            public UserTypeEnum getUserType() {
                return UserTypeEnum.ADMIN_USER;
            }

            @Override
            public String getUserName() {
                return userName;
            }

            @Override
            public Boolean getAdministratorFlag() {
                return admin;
            }

            @Override
            public String getIp() {
                return "127.0.0.1";
            }

            @Override
            public String getUserAgent() {
                return "JUnit";
            }
        };
    }
}
