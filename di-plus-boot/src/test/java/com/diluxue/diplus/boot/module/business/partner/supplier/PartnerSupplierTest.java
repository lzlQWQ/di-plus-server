package com.diluxue.diplus.boot.module.business.partner.supplier;

import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExternalAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExternalUpdateDTO;
import com.diluxue.diplus.boot.module.system.openapi.OpenSourceAspect;
import org.mockito.Mockito;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerBasicReferences;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.serializer.LongJsonSerializer;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.enumeration.ExcelImportStatusEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.category.domain.entity.PartnerCategoryEntity;
import com.diluxue.diplus.boot.module.business.partner.category.service.PartnerCategoryService;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.controller.admin.PartnerSupplierController;
import com.diluxue.diplus.boot.module.business.partner.supplier.dao.PartnerSupplierAttachmentDao;
import com.diluxue.diplus.boot.module.business.partner.supplier.dao.PartnerSupplierDao;
import com.diluxue.diplus.boot.module.business.partner.supplier.dao.PartnerSupplierPayTypeDao;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierActionDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAttachmentAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAttachmentUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierImportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierPayTypeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierPayTypeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerTranslationImportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.query.PartnerSupplierQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerAttachmentEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierPayTypeEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierAttachmentVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierExcelVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierPayTypeVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerTranslationExcelVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerSupplierImporter;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerSupplierService;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerTranslationImporter;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.impl.PartnerSupplierServiceImpl;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import lombok.Data;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.diluxue.diplus.boot.module.business.srm.profile.service.ProfileService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 往来单位供应商档案核心业务、三类审核状态机、付款方式与附件维护、导入导出、字段权限与 XML 单元测试。
 *
 * @author lzl
 * @since 2026/12/23
 */
class PartnerSupplierTest {

    /** 测试供应商主键一（超过 JS 安全整数边界，核对字符串精度无损）。 */
    private static final long SUPPLIER_ID_1 = 1933058779095904301L;

    /** 测试供应商主键二。 */
    private static final long SUPPLIER_ID_2 = 1933058779095904302L;

    /** 测试付款方式字典项主键一。 */
    private static final long DICT_PAY_TYPE_M30_ID = 9001L;

    /** 测试附件明细主键一。 */
    private static final long ATTACHMENT_ID_1 = 3933058779095904601L;

    /** 测试文件主键一。 */
    private static final long FILE_ID_1 = 88001L;

    /** 测试分类末级节点主键。 */
    private static final long LEAF_CATEGORY_ID = 4933058779095904701L;

    /** 当前操作用户主键。 */
    private static final long OPERATOR_ID = 1001L;

    /** Jakarta 校验器工厂（单测类级复用）。 */
    private static ValidatorFactory validatorFactory;

    /** Jakarta 校验器实例。 */
    private static Validator validator;

    private PartnerSupplierDao partnerSupplierDao;
    private PartnerSupplierPayTypeDao partnerSupplierPayTypeDao;
    private PartnerSupplierAttachmentDao partnerSupplierAttachmentDao;
    private PartnerArchiveService partnerArchiveService;
    private ProfileService profiles;
    private PartnerCategoryService partnerCategoryService;
    private DictDao dictDao;
    private DictDataDao dictDataDao;
    private FileDao fileDao;
    private UserDao userDao;
    private RoleDao roleDao;
    private FieldAccess fieldAccess;
    private PartnerSupplierServiceImpl service;
    private PartnerSupplierImporter supplierImporter;
    private PartnerTranslationImporter translationImporter;

    /**
     * 初始化 MyBatis-Plus 实体元数据与 Jakarta 校验器。
     *
     * <p>执行流程：步骤一 -> 注册供应商领域全部实体 TableInfo 元数据 ->
     * 步骤二 -> 构造默认 Bean Validation 校验器。</p>
     */
    @BeforeAll
    static void initMeta() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "partner-supplier-test");
        TableInfoHelper.initTableInfo(assistant, PartnerArchiveEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerSupplierEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerSupplierPayTypeEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerAttachmentEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerCategoryEntity.class);
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    /**
     * 释放测试类级校验器工厂资源。
     *
     * <p>执行流程：步骤一 -> 关闭校验器工厂释放底层缓存。</p>
     */
    @AfterAll
    static void closeMeta() {
        if (validatorFactory != null) {
            validatorFactory.close();
        }
    }

    /**
     * 初始化每个测试用例所需的协作替身、受控字段注册表及被测服务与导入器。
     *
     * <p>执行流程：步骤一 -> 创建全部协作 mock 并注册 11 个供应商受控模型与跨资源依赖定义 ->
     * 步骤二 -> 构造业务服务与双导入器并配置默认配置与超级管理员上下文。</p>
     */
    @BeforeEach
    void setUp() {
        partnerSupplierDao = mock(PartnerSupplierDao.class);
        partnerSupplierPayTypeDao = mock(PartnerSupplierPayTypeDao.class);
        partnerSupplierAttachmentDao = mock(PartnerSupplierAttachmentDao.class);
        partnerArchiveService = mock(PartnerArchiveService.class);
        partnerCategoryService = mock(PartnerCategoryService.class);
        dictDao = mock(DictDao.class);
        dictDataDao = mock(DictDataDao.class);
        fileDao = mock(FileDao.class);
        userDao = mock(UserDao.class);
        roleDao = mock(RoleDao.class);

        fieldAccess = new FieldAccess(
                TestUserFieldsVO.class,
                TestSupplierCategoryFieldsVO.class,
                ProfileVO.class,
                ProfileVO.CreateFields.class,
                PartnerSupplierExternalAddDTO.class,
                PartnerSupplierExternalUpdateDTO.class,
                PartnerSupplierVO.class,
                PartnerSupplierVO.CreateFields.class,
                PartnerSupplierAddDTO.class,
                PartnerSupplierUpdateDTO.class,
                PartnerSupplierExcelVO.class,
                PartnerTranslationExcelVO.class,
                PartnerSupplierPayTypeVO.class,
                PartnerSupplierPayTypeAddDTO.class,
                PartnerSupplierPayTypeUpdateDTO.class,
                PartnerSupplierAttachmentVO.class,
                PartnerSupplierAttachmentAddDTO.class,
                PartnerSupplierAttachmentUpdateDTO.class
        );

        service = new PartnerSupplierServiceImpl(
                partnerArchiveService,
                partnerCategoryService,
                partnerSupplierPayTypeDao,
                partnerSupplierAttachmentDao,
                dictDao,
                dictDataDao,
                fileDao,
                userDao,
                roleDao,
                fieldAccess, org.mockito.Mockito.mock(com.diluxue.diplus.boot.module.system.user.service.UserService.class));
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        profiles = mock(ProfileService.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<ProfileService> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(profiles);
        ReflectionTestUtils.setField(service, "externalProfiles", provider);
        ReflectionTestUtils.setField(service, "basicReferences", org.mockito.Mockito.mock(PartnerBasicReferences.class));
        ReflectionTestUtils.setField(service, "baseMapper", partnerSupplierDao);
        ReflectionTestUtils.setField(service, "entityClass", PartnerSupplierEntity.class);
        ReflectionTestUtils.setField(service, "mapperClass", PartnerSupplierDao.class);

        supplierImporter = new PartnerSupplierImporter(
                validator,
                service,
                partnerArchiveService,
                partnerCategoryService,
                partnerSupplierDao,
                dictDao,
                dictDataDao,
                fieldAccess
        );
        translationImporter = new PartnerTranslationImporter(
                validator,
                service,
                partnerArchiveService,
                partnerSupplierDao,
                fieldAccess
        );

        when(partnerArchiveService.queryConfiguration(PartnerArchiveEnum.SUPPLIER, false))
                .thenReturn(defaultConfig(false, false));
        when(partnerArchiveService.mergeContacts(eq(PartnerArchiveEnum.SUPPLIER), anyList(), any(), anyBoolean()))
                .thenReturn(List.of());
        when(partnerArchiveService.queryCategoryIds(anyLong())).thenReturn(List.of());
        when(partnerArchiveService.queryCategoryIdMap(any())).thenReturn(Map.of());

        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
    }

    /**
     * 清理当前线程上下文，防止权限与用户信息泄漏至后续测试。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove() 清理当前线程变量。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证 11 个供应商受控模型注册成功、绝未注册证书/跟单人/备用 4-15，并验证输出裁剪与长整型字符串序列化。
     *
     * <p>执行流程：步骤一 -> 核对三组资源受控定义存在且未登记禁用字段 ->
     * 步骤二 -> 切换为部分查看权普通账号序列化 PartnerSupplierVO 并断言输出键集合。</p>
     */
    @Test
    void fieldAccessRegistrationAndViewFilterContract() throws Exception {
        assertNotNull(fieldAccess.definition("partnerSupplier", "code"));
        assertTrue(fieldAccess.definition("partnerSupplier", "extendStr1").editable());
        assertTrue(fieldAccess.definition("partnerSupplier", "extendStr3").editable());
        assertFalse(fieldAccess.definition("partnerSupplier", "checkState").editable());
        assertFalse(fieldAccess.definition("partnerSupplier", "filesState").editable());
        assertNotNull(fieldAccess.definition("partnerSupplierPayType", "isDefault"));
        assertNotNull(fieldAccess.definition("partnerSupplierAttachment", "fileId"));

        // 严禁注册供应商证书、跟单人与备用 4-15/数字/日期字段
        assertNull(fieldAccess.definition("partnerSupplierCertificate", "name"));
        assertNull(fieldAccess.definition("partnerSupplier", "merchandiserUserCode"));
        assertNull(fieldAccess.definition("partnerSupplier", "merchandiserNickName"));
        assertNull(fieldAccess.definition("partnerSupplier", "extendStr4"));
        assertNull(fieldAccess.definition("partnerSupplier", "extendNum1"));
        assertNull(fieldAccess.definition("partnerSupplier", "extendDate1"));

        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:query"), List.of(
                grant("partnerSupplier", "code", true, false),
                grant("partnerSupplier", "name", true, false),
                grant("partnerSupplier", "taxRate", true, false)
        ));

        ObjectMapper mapper = new ObjectMapper();
        SimpleModule longModule = new SimpleModule();
        longModule.addSerializer(Long.class, LongJsonSerializer.INSTANCE);
        longModule.addSerializer(Long.TYPE, LongJsonSerializer.INSTANCE);
        mapper.registerModule(longModule);
        mapper.registerModule(FieldAccess.jacksonModule(() -> fieldAccess));

        PartnerSupplierVO vo = new PartnerSupplierVO();
        vo.setId(SUPPLIER_ID_1);
        vo.setVersion(2);
        vo.setExtensionVersion(1);
        vo.setCode("PS001");
        vo.setName("华盛面料");
        vo.setTaxRate(new BigDecimal("13.0000"));
        vo.setEnterpriseTaxNumber("91440300MA5D0001XX");
        vo.setBankAccount1("6225880011223344");

        JsonNode tree = mapper.readTree(mapper.writeValueAsString(vo));
        assertEquals(String.valueOf(SUPPLIER_ID_1), tree.get("id").asText());
        assertEquals("PS001", tree.get("code").asText());
        assertEquals("华盛面料", tree.get("name").asText());
        assertTrue(tree.has("taxRate"));
        assertFalse(tree.has("enterpriseTaxNumber"));
        assertFalse(tree.has("bankAccount1"));
    }

    /**
     * 反射校验 PartnerSupplierController 全部 28 个端点的路径、HTTP 方法、权限码与防重注解。
     *
     * <p>执行流程：步骤一 -> 校验类级路径 /admin/partner/supplier ->
     * 步骤二 -> 逐一核对主档、动作、审核、付款方式、附件、日志及普通/多语言导入导出全部端点。</p>
     */
    @Test
    void controllerRoutesAndPermissionsContract() throws Exception {
        RequestMapping classMapping = PartnerSupplierController.class.getAnnotation(RequestMapping.class);
        assertNotNull(classMapping);
        assertArrayEquals(new String[]{"/admin/partner/supplier"}, classMapping.value());

        assertGetEndpoint("queryConfiguration", "/configuration", "partner:supplier:query");
        assertGetEndpoint("queryPage", "/page", "partner:supplier:query");
        assertGetEndpoint("queryDetail", "/{id}", "partner:supplier:detail");
        assertGetEndpoint("queryPayTypes", "/{id}/pay-types", "partner:supplier:payTypeQuery");
        assertGetEndpoint("queryLogs", "/{id}/logs", "partner:supplier:logQuery");
        assertGetEndpoint("downloadTemplate", "/import-template", "partner:supplier:import");
        assertGetEndpoint("downloadTranslationTemplate", "/translations/import-template", "partner:supplier:translationImport");
        assertGetEndpoint("exportTranslations", "/translations/exports", "partner:supplier:translationExport");

        Method queryAttachments = findMethod("queryAttachments");
        assertArrayEquals(new String[]{"/{id}/attachments"}, queryAttachments.getAnnotation(GetMapping.class).value());
        SaCheckPermission attPerm = queryAttachments.getAnnotation(SaCheckPermission.class);
        assertEquals(SaMode.AND, attPerm.mode());
        assertArrayEquals(new String[]{"partner:supplier:attachmentQuery", "partner:supplier:attachmentList"}, attPerm.value());

        assertWriteEndpoint("create", PostMapping.class, "", new String[]{"partner:supplier:create"}, SaMode.AND);
        assertWriteEndpoint("createExternal", PostMapping.class, "/external", new String[]{"partner:supplier:create"}, SaMode.AND);
        assertWriteEndpoint("updateExternal", PutMapping.class, "/external", new String[]{"partner:supplier:update"}, SaMode.AND);
        assertWriteEndpoint("update", PutMapping.class, "", new String[]{"partner:supplier:update"}, SaMode.AND);
        assertWriteEndpoint("updateStatus", PutMapping.class, "/status",
                new String[]{"partner:supplier:enable", "partner:supplier:disable"}, SaMode.OR);
        assertWriteEndpoint("updateExtension", PutMapping.class, "/extension", new String[]{"partner:supplier:extension"}, SaMode.AND);
        assertWriteEndpoint("updateOrder", PutMapping.class, "/order",
                new String[]{"partner:supplier:up", "partner:supplier:down"}, SaMode.OR);
        assertWriteEndpoint("updateApproval", PutMapping.class, "/approval",
                new String[]{"partner:supplier:approve", "partner:supplier:revoke"}, SaMode.OR);
        assertWriteEndpoint("updateFinanceApproval", PutMapping.class, "/finance-approval",
                new String[]{"partner:supplier:financeApprove", "partner:supplier:financeRevoke"}, SaMode.OR);
        assertWriteEndpoint("updateAttachmentApproval", PutMapping.class, "/attachment-approval",
                new String[]{"partner:supplier:attachmentApprove", "partner:supplier:attachmentRevoke"}, SaMode.OR);
        assertWriteEndpoint("createPayTypes", PostMapping.class, "/pay-types", new String[]{"partner:supplier:payTypeUpdate"}, SaMode.AND);
        assertWriteEndpoint("updatePayTypes", PutMapping.class, "/pay-types", new String[]{"partner:supplier:payTypeUpdate"}, SaMode.AND);
        assertWriteEndpoint("deletePayTypes", DeleteMapping.class, "/pay-types", new String[]{"partner:supplier:payTypeUpdate"}, SaMode.AND);
        assertWriteEndpoint("createAttachments", PostMapping.class, "/attachments", new String[]{"partner:supplier:attachmentUpdate"}, SaMode.AND);
        assertWriteEndpoint("updateAttachments", PutMapping.class, "/attachments", new String[]{"partner:supplier:attachmentUpdate"}, SaMode.AND);
        assertWriteEndpoint("deleteAttachments", DeleteMapping.class, "/attachments", new String[]{"partner:supplier:attachmentUpdate"}, SaMode.AND);
        assertWriteEndpoint("importExcel", PostMapping.class, "/imports/excel", new String[]{"partner:supplier:import"}, SaMode.AND);
        assertWriteEndpoint("importRows", PostMapping.class, "/imports", new String[]{"partner:supplier:import"}, SaMode.AND);
        assertPostExportEndpoint("exportExcel", "/exports", "partner:supplier:export");
        assertWriteEndpoint("importTranslationsExcel", PostMapping.class, "/translations/imports/excel",
                new String[]{"partner:supplier:translationImport"}, SaMode.AND);
        assertWriteEndpoint("importTranslationRows", PostMapping.class, "/translations/imports",
                new String[]{"partner:supplier:translationImport"}, SaMode.AND);
    }

    /**
     * 验证新建留空自动生成 PS 编码、允许无简称、开启条码默认入库(1)、企业税号组合查重及关闭多语言拦截译名。
     *
     * <p>执行流程：步骤一 -> 留空编码与简称并开启条码建档，断言生成 PS 编码、sortOrder 顺延、bindType=1 与默认未审 ->
     * 步骤二 -> 验证税号冲突、税号+账号一冲突与关闭多语言提交英文名均抛出业务异常。</p>
     */
    @Test
    void createSupplierAutoCodeAndTaxUniquenessAndBarcodeDefaults() {
        when(partnerArchiveService.generateCode(PartnerArchiveEnum.SUPPLIER)).thenReturn("PS202612230001");
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.SUPPLIER)).thenReturn(List.of());
        when(partnerSupplierDao.selectMaxSortOrder()).thenReturn(20);
        when(partnerArchiveService.create(any(PartnerArchiveEntity.class), any())).thenReturn(SUPPLIER_ID_1);
        when(partnerSupplierDao.insert(any(PartnerSupplierEntity.class))).thenReturn(1);

        PartnerSupplierAddDTO input = new PartnerSupplierAddDTO();
        input.setName("华盛纺织有限公司");
        input.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC);
        input.setIsProviderBarcode(PartnerArchiveEnum.FLAG_YES);
        input.setEnterpriseTaxNumber("  91440300MA5D0001XX  ");
        input.setBankAccount1("6225880011223344");

        Long createdId = service.create(input);
        assertEquals(SUPPLIER_ID_1, createdId);

        ArgumentCaptor<PartnerArchiveEntity> archiveCaptor = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(partnerArchiveService).create(archiveCaptor.capture(), isNull());
        assertEquals("PS202612230001", archiveCaptor.getValue().getCode());
        assertNull(archiveCaptor.getValue().getShortName());

        ArgumentCaptor<PartnerSupplierEntity> extCaptor = ArgumentCaptor.forClass(PartnerSupplierEntity.class);
        verify(partnerSupplierDao).insert(extCaptor.capture());
        assertEquals(SUPPLIER_ID_1, extCaptor.getValue().getId());
        assertEquals(21, extCaptor.getValue().getSortOrder());
        assertEquals(PartnerSupplierEnum.BIND_TYPE_INBOUND, extCaptor.getValue().getBindType());
        assertEquals(PartnerArchiveEnum.FLAG_NO, extCaptor.getValue().getCspVsPsConsistency());
        assertEquals("91440300MA5D0001XX", extCaptor.getValue().getEnterpriseTaxNumber());
        assertEquals(PartnerSupplierEnum.AUDIT_UNCHECKED, extCaptor.getValue().getCheckState());
        assertEquals(PartnerSupplierEnum.AUDIT_UNCHECKED, extCaptor.getValue().getFinanceState());
        assertEquals(PartnerSupplierEnum.AUDIT_UNCHECKED, extCaptor.getValue().getFilesState());

        // 税号 + 账号一组合冲突必须拒绝
        when(partnerSupplierDao.existsTaxNumberWithBankAccount("91440300MA5D0001XX", "6225880011223344", 1, null))
                .thenReturn(true);
        assertThrows(BusinessException.class, () -> service.create(input));

        // 仅企业税号重复也必须拒绝
        when(partnerSupplierDao.existsTaxNumberWithBankAccount(anyString(), anyString(), anyInt(), any())).thenReturn(false);
        when(partnerSupplierDao.existsActiveTaxNumber("91440300MA5D0001XX", null)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.create(input));

        // 企业未启用多语言时提交四语译名必须拒绝
        when(partnerSupplierDao.existsActiveTaxNumber(anyString(), any())).thenReturn(false);
        PartnerSupplierAddDTO intlInput = new PartnerSupplierAddDTO();
        intlInput.setName("多语供应商");
        intlInput.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_ALL);
        intlInput.setNameEn("Global Fabric");
        assertThrows(BusinessException.class, () -> service.create(intlInput));
    }

    /** 仅展示建档不产生本地审核，启用时也不授予未申请的本地组合和评分。 */
    @Test
    void externalSupplierUsesPlatformCodeAndNeverForgesApprovals() {
        var input = new PartnerSupplierExternalAddDTO();
        input.setName("DEMO 供方");
        input.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC);
        input.setExternalMode("DISPLAY");
        input.setExternalBasis("DEMO-PASS-01");
        // 直接从普通后台调用专用控制器也必须拒绝。
        assertThrows(BusinessException.class, () -> service.createExternal(input));
        when(partnerArchiveService.generateCode(PartnerArchiveEnum.SUPPLIER)).thenReturn("PS2612301000001001");
        when(partnerArchiveService.create(any(PartnerArchiveEntity.class), any())).thenReturn(SUPPLIER_ID_1);
        when(partnerSupplierDao.insert(any(PartnerSupplierEntity.class))).thenReturn(1);
        try (var source = Mockito.mockStatic(OpenSourceAspect.class)) {
            source.when(OpenSourceAspect::current).thenReturn(new OpenSourceAspect.Source(17, 10, OPERATOR_ID,
                    "partner/supplier/external", "DEMO-S1", 1));
            assertEquals(SUPPLIER_ID_1, service.createExternal(input));
        }
        var main = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(partnerArchiveService).create(main.capture(), any());
        assertEquals("PS2612301000001001", main.getValue().getCode());
        assertEquals("openapi:17", main.getValue().getSourceTenantId());
        assertEquals("DEMO-S1", main.getValue().getSourceId());
        assertEquals("DISPLAY", main.getValue().getExternalMode());
        assertEquals(PartnerArchiveEnum.STATUS_DISABLED, main.getValue().getStatus());
        var extension = ArgumentCaptor.forClass(PartnerSupplierEntity.class);
        verify(partnerSupplierDao).insert(extension.capture());
        assertEquals(PartnerSupplierEnum.AUDIT_UNCHECKED, extension.getValue().getCheckState());
        assertEquals(PartnerSupplierEnum.AUDIT_UNCHECKED, extension.getValue().getFinanceState());
        assertEquals(PartnerSupplierEnum.AUDIT_UNCHECKED, extension.getValue().getFilesState());
    }

    /** 来源应用、来源键和新接入标识同时匹配才可写入。分类、资金与评分始终保留。 */
    @Test
    void externalUpdateRejectsLocalLegacyAndOtherOwners() {
        var archive = makeArchive(SUPPLIER_ID_1, "PS001", "DEMO 供方", PartnerArchiveEnum.STATUS_ENABLED, 2);
        archive.setBankAccount1("DEMO-ACCOUNT");
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(archive);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0));
        var input = new PartnerSupplierExternalUpdateDTO();
        input.setId(SUPPLIER_ID_1);
        input.setVersion(2);
        input.setExtensionVersion(1);
        input.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC);
        input.setName("DEMO 供方");
        input.setExternalMode("REVOKED");
        input.setExternalBasis("DEMO-REVOKE-01");
        try (var source = Mockito.mockStatic(OpenSourceAspect.class)) {
            source.when(OpenSourceAspect::current).thenReturn(new OpenSourceAspect.Source(17, 10, OPERATOR_ID,
                    "partner/supplier/external", "DEMO-S1", 2));
            assertThrows(BusinessException.class, () -> service.updateExternal(input));
            archive.setSourceTenantId("openapi:17");
            archive.setSourceId("DEMO-S1");
            assertThrows(BusinessException.class, () -> service.updateExternal(input));
            archive.setExternalMode("PURCHASE");
            archive.setSourceTenantId("openapi:18");
            assertThrows(BusinessException.class, () -> service.updateExternal(input));
            archive.setSourceTenantId("openapi:17");
            archive.setSourceId("DEMO-s1");
            assertThrows(BusinessException.class, () -> service.updateExternal(input));
            archive.setSourceId("DEMO-S1");
            service.updateExternal(input);
        }
        var target = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(partnerArchiveService).update(eq(archive), target.capture(), Mockito.isNull());
        assertEquals("REVOKED", target.getValue().getExternalMode());
        assertEquals(PartnerArchiveEnum.STATUS_DISABLED, target.getValue().getStatus());
        assertEquals("DEMO-ACCOUNT", target.getValue().getBankAccount1());
        verify(partnerSupplierDao, never()).update(any(PartnerSupplierEntity.class), any(Wrapper.class));
    }

    /**
     * 准备未准入的已绑定供应商 -> 普通账号修改有权字段并夹带只读字段 -> 校验主档、供货类型及来源 -> 失效版本拒绝。
     */
    @Test
    void localWriterCanChangeAssignedFieldsWithoutTakingOverExternalSource() {
        // 外部仅授权物料，本地已经停用，仍可按权限改资料。
        var archive = makeArchive(SUPPLIER_ID_1, "PS001", "演示供方", PartnerArchiveEnum.STATUS_DISABLED, 2);
        archive.setSourceTenantId("openapi:17");
        archive.setSourceId("DEMO-S1");
        archive.setExternalMode("MATERIAL");
        archive.setExternalBasis("DEMO-ALLOW-01");
        archive.setLocalDisabled(PartnerArchiveEnum.FLAG_YES);
        // 模拟未审核的供货档案和已锁定双版本。
        var ext = makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0);
        ext.setIsSpecified(PartnerArchiveEnum.FLAG_NO);
        ext.setIsProviderBarcode(PartnerArchiveEnum.FLAG_NO);
        ext.setCspVsPsConsistency(PartnerArchiveEnum.FLAG_NO);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(archive);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(ext);
        when(partnerSupplierDao.update(any(PartnerSupplierEntity.class), any(Wrapper.class))).thenReturn(1);
        // 员工仅可编辑供货类型和备注，名称只读且没有改名权。
        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:update"), List.of(
                grant("partnerSupplier", "supplierType", true, true),
                grant("partnerSupplier", "remark", true, true),
                grant("partnerSupplier", "name", true, false)));
        // 同时提交授权值与本应只读的名称，服务合并不能扩大字段权。
        var input = new PartnerSupplierUpdateDTO();
        input.setId(SUPPLIER_ID_1);
        input.setVersion(2);
        input.setExtensionVersion(1);
        input.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_ALL);
        input.setRemark("本地补录");
        input.setName("不可改名");
        RequestUtil.recordSubmittedProperties(input, Set.of("name", "remark", "supplierType"));
        service.update(input);

        // 仅备注和供货类型生效，来源身份、外部状态和本地限制都不改变。
        var target = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(partnerArchiveService).update(eq(archive), target.capture(), isNull());
        assertEquals("演示供方", target.getValue().getName());
        assertEquals("本地补录", target.getValue().getRemark());
        assertEquals("openapi:17", target.getValue().getSourceTenantId());
        assertEquals("DEMO-S1", target.getValue().getSourceId());
        assertEquals("MATERIAL", target.getValue().getExternalMode());
        assertEquals("DEMO-ALLOW-01", target.getValue().getExternalBasis());
        assertEquals(PartnerArchiveEnum.FLAG_YES, target.getValue().getLocalDisabled());
        assertEquals(PartnerArchiveEnum.STATUS_DISABLED, target.getValue().getStatus());
        // 供货类型变更仍要核实没有本地准入及供货组合。
        verify(partnerArchiveService).requireUnmanaged(SUPPLIER_ID_1);
        var patch = ArgumentCaptor.forClass(PartnerSupplierEntity.class);
        verify(partnerSupplierDao).update(patch.capture(), any(Wrapper.class));
        assertEquals(PartnerSupplierEnum.SUPPLIER_TYPE_ALL, patch.getValue().getSupplierType());
        // 外部更新推进版本后，旧表单须拒绝，不能反向覆盖来源更正。
        ext.setVersion(2);
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                assertThrows(BusinessException.class, () -> service.update(input)).getErrorCode());
    }

    /**
     * 旧扩展版本拒绝 -> 已审保留原资料时允许暂停与恢复 -> 本地停用优先 -> 本地解除停用后可按外部核准恢复。
     */
    @Test
    void sourceSyncPreservesLocalDisablementAndRespectsApprovedData() {
        // 模拟来源暂停前本地已停用的供应商及最新双版本。
        var archive = makeArchive(SUPPLIER_ID_1, "PS001", "演示供方", PartnerArchiveEnum.STATUS_DISABLED, 2);
        archive.setSourceTenantId("openapi:17");
        archive.setSourceId("DEMO-S1");
        archive.setExternalMode("MATERIAL");
        archive.setLocalDisabled(PartnerArchiveEnum.FLAG_YES);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(archive);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 1, 0, 0));
        // 仅专用来源能推进外部核准范围。
        var input = new PartnerSupplierExternalUpdateDTO();
        input.setId(SUPPLIER_ID_1);
        input.setVersion(2);
        input.setExtensionVersion(0);
        input.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC);
        input.setName("演示供方");
        input.setExternalMode("SUSPENDED");
        input.setExternalBasis("DEMO-PAUSE");
        try (var source = Mockito.mockStatic(OpenSourceAspect.class)) {
            source.when(OpenSourceAspect::current).thenReturn(new OpenSourceAspect.Source(17, 10, OPERATOR_ID,
                    "partner/supplier/external", "DEMO-S1", 2));
            // 本地改过供货资料后，旧版本请求不能覆盖。
            assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                    assertThrows(BusinessException.class, () -> service.updateExternal(input)).getErrorCode());
            input.setExtensionVersion(1);
            // 已审核的资料不能借暂停改动。保留现状的同一动作可办。
            input.setRemark("绕过审核的改动");
            assertThrows(BusinessException.class, () -> service.updateExternal(input));
            input.setRemark(null);
            input.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_ACCESSORY);
            assertThrows(BusinessException.class, () -> service.updateExternal(input));
            input.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC);
            service.updateExternal(input);

            // 同一来源恢复时，比较本地停用与仅外部暂停两种情况。
            archive.setExternalMode("SUSPENDED");
            input.setExternalMode("MATERIAL");
            input.setExternalBasis("DEMO-RESUME");
            service.updateExternal(input);
            archive.setLocalDisabled(PartnerArchiveEnum.FLAG_NO);
            service.updateExternal(input);
        }
        // 三次成功写入中，只有最后一笔可以恢复启用。
        var target = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(partnerArchiveService, times(3)).update(eq(archive), target.capture(), isNull());
        assertEquals(List.of("SUSPENDED", "MATERIAL", "MATERIAL"),
                target.getAllValues().stream().map(PartnerArchiveEntity::getExternalMode).toList());
        assertEquals(List.of(PartnerArchiveEnum.STATUS_DISABLED, PartnerArchiveEnum.STATUS_DISABLED, PartnerArchiveEnum.STATUS_ENABLED),
                target.getAllValues().stream().map(PartnerArchiveEntity::getStatus).toList());
        verify(partnerSupplierDao, never()).update(any(PartnerSupplierEntity.class), any(Wrapper.class));
    }

    /**
     * 两条合规记录反序入参 -> 两档一起核对简称 -> 冲突时第一条状态及审计均不得先行写入。
     */
    @Test
    void batchEnableRejectsConflictsBeforeAnyWrite() {
        // 混用外部核准和普通供应商，两条均符合启用前置条件。
        var first = makeArchive(SUPPLIER_ID_1, "PS001", "甲供应商", PartnerArchiveEnum.STATUS_DISABLED, 2);
        first.setExternalMode("MATERIAL");
        var second = makeArchive(SUPPLIER_ID_2, "PS002", "乙供应商", PartnerArchiveEnum.STATUS_DISABLED, 2);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(first);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_2, 2)).thenReturn(second);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0));
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_2)).thenReturn(makeExtension(SUPPLIER_ID_2, 20, 0, 0, 0));
        // 只有整批传入时，才能发现两个原本停用的档案互相占用。
        doThrow(new BusinessException(UserErrorCode.ALREADY_EXIST, "供应商简称冲突"))
                .when(partnerArchiveService).validateSupplierEnable(Set.of(SUPPLIER_ID_1, SUPPLIER_ID_2));
        var action = new PartnerSupplierActionDTO();
        action.setTargets(List.of(targetOf(SUPPLIER_ID_2, 2, 1), targetOf(SUPPLIER_ID_1, 2, 1)));
        action.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        // 业务错误按原码返回，不能有单行成功写入。
        assertEquals(UserErrorCode.ALREADY_EXIST, assertThrows(BusinessException.class, () -> service.changeStatus(action)).getErrorCode());
        verify(partnerSupplierDao, never()).updateArchiveStatus(any(), anyInt(), anyInt());
        verify(partnerArchiveService, never()).publishBatchAuditEvent(any(), anyLong(), any(), anyString(), anyList());
    }

    /**
     * 本地停用 -> 逐项核对未核准状态禁止启用 -> 核准后本地恢复并清除限制 -> 普通开放入口拒绝启停。
     */
    @Test
    void localStatusRespectsExternalQualificationAndWritesAnIndependentFlag() {
        // 使用未在 SRM 准入的外部供方，直接走原档启停。
        var archive = makeArchive(SUPPLIER_ID_1, "PS001", "演示供方", PartnerArchiveEnum.STATUS_ENABLED, 2);
        archive.setExternalMode("MATERIAL");
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(archive);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0));
        when(partnerSupplierDao.updateArchiveStatus(any(PartnerArchiveEntity.class), anyInt(), eq(2))).thenReturn(1);
        // 本地停用必须留下可持续的限制。
        var action = new PartnerSupplierActionDTO();
        action.setTargets(List.of(targetOf(SUPPLIER_ID_1, 2, 1)));
        action.setStatus(PartnerArchiveEnum.STATUS_DISABLED);
        service.changeStatus(action);
        archive.setStatus(PartnerArchiveEnum.STATUS_DISABLED);
        archive.setLocalDisabled(PartnerArchiveEnum.FLAG_YES);
        action.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        // 仅展示、暂停、撤回都不能凭本地启用转为可用。
        for (String mode : List.of("DISPLAY", "SUSPENDED", "REVOKED")) {
            archive.setExternalMode(mode);
            assertThrows(BusinessException.class, () -> service.changeStatus(action));
        }
        // 已重新核准，可显式在本地恢复。
        archive.setExternalMode("PURCHASE");
        service.changeStatus(action);
        RequestUtil.setOpenAccount(77L);
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.changeStatus(action)).getErrorCode());
        // 只有两个合规动作真正写入，停用写 1、启用写 0。
        var patches = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(partnerSupplierDao, times(2)).updateArchiveStatus(patches.capture(), anyInt(), eq(2));
        // 停用、未通过核准和普通应用拒绝均不做范围查重，只有合规启用才需要。
        verify(partnerArchiveService).validateSupplierEnable(Set.of(SUPPLIER_ID_1));
        assertEquals(List.of(PartnerArchiveEnum.FLAG_YES, PartnerArchiveEnum.FLAG_NO),
                patches.getAllValues().stream().map(PartnerArchiveEntity::getLocalDisabled).toList());
    }

    /**
     * 验证只填供应商名称和类型时可按默认关闭条码建档。
     *
     * <p>执行流程：步骤一 -> 准备自动编号与正常写入条件 -> 步骤二 -> 不提交条码开关和方向建档 ->
     * 步骤三 -> 核对写入扩展表的开关为关闭且方向为空。</p>
     */
    @Test
    void createSupplierWithoutBarcodeKeepsDirectionNull() {
        // 为最小建档请求提供可用的自动编码和空的同身份查重范围。
        when(partnerArchiveService.generateCode(PartnerArchiveEnum.SUPPLIER)).thenReturn("PS2612231000001001");
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.SUPPLIER)).thenReturn(List.of());
        // 主档与扩展表均允许新增，排除写入冲突对默认值断言的影响。
        when(partnerArchiveService.create(any(PartnerArchiveEntity.class), any())).thenReturn(SUPPLIER_ID_1);
        when(partnerSupplierDao.insert(any(PartnerSupplierEntity.class))).thenReturn(1);

        // 模拟页面保留默认面料类型，只填写供应商名称。
        PartnerSupplierAddDTO input = new PartnerSupplierAddDTO();
        input.setName("青禾纺织有限公司");
        input.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC);
        // 建档必须返回主档编号，不能因空方向而中断。
        assertEquals(SUPPLIER_ID_1, service.create(input));

        // 核对实际待写入的扩展实体，关闭条码时不应补入库方向。
        ArgumentCaptor<PartnerSupplierEntity> inserted = ArgumentCaptor.forClass(PartnerSupplierEntity.class);
        verify(partnerSupplierDao).insert(inserted.capture());
        assertEquals(PartnerArchiveEnum.FLAG_NO, inserted.getValue().getIsProviderBarcode());
        assertNull(inserted.getValue().getBindType());
    }

    /**
     * 验证条码关闭且方向为空的供应商可改其他字段，开启时显式选择的出库方向不会被覆盖。
     *
     * <p>执行流程：步骤一 -> 锁定未审核的本地档案 -> 步骤二 -> 仅改地址，验证不会写扩展表 ->
     * 步骤三 -> 开启条码并指定出库，验证写入方向。</p>
     */
    @Test
    void updateSupplierAllowsNullDirectionAndPreservesExplicitOutbound() {
        // 用启用未审的本地档案通过身份和版本校验。
        PartnerArchiveEntity archive = makeArchive(SUPPLIER_ID_1, "PS001", "华盛面料", PartnerArchiveEnum.STATUS_ENABLED, 2);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(archive);
        // 模拟新建后的默认扩展状态，未开启条码也未指定方向。
        PartnerSupplierEntity ext = makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0);
        ext.setIsSpecified(PartnerArchiveEnum.FLAG_NO);
        ext.setCspVsPsConsistency(PartnerArchiveEnum.FLAG_NO);
        ext.setIsProviderBarcode(PartnerArchiveEnum.FLAG_NO);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(ext);

        // 按表单差异提交地址，不提交条码字段。
        PartnerSupplierUpdateDTO input = new PartnerSupplierUpdateDTO();
        input.setId(SUPPLIER_ID_1);
        input.setVersion(2);
        input.setExtensionVersion(1);
        input.setAddress("青禾路十八号");
        RequestUtil.recordSubmittedProperties(input, Set.of("address"));
        // 仅修改主档资料时，空方向不应触发扩展表变更。
        service.update(input);
        verify(partnerSupplierDao, never()).update(any(PartnerSupplierEntity.class), any(Wrapper.class));

        // 基于同一初始状态独立提交条码开关和出库方向，模拟扩展更新成功。
        input.setIsProviderBarcode(PartnerArchiveEnum.FLAG_YES);
        input.setBindType(PartnerSupplierEnum.BIND_TYPE_OUTBOUND);
        RequestUtil.recordSubmittedProperties(input, Set.of("isProviderBarcode", "bindType"));
        when(partnerSupplierDao.update(any(PartnerSupplierEntity.class), any(Wrapper.class))).thenReturn(1);
        service.update(input);

        // 显式选择优先于入库默认值，检查实际更新列。
        ArgumentCaptor<PartnerSupplierEntity> updated = ArgumentCaptor.forClass(PartnerSupplierEntity.class);
        verify(partnerSupplierDao).update(updated.capture(), any(Wrapper.class));
        assertEquals(PartnerArchiveEnum.FLAG_YES, updated.getValue().getIsProviderBarcode());
        assertEquals(PartnerSupplierEnum.BIND_TYPE_OUTBOUND, updated.getValue().getBindType());
    }

    /**
     * 验证表单编辑的改名权、审核锁与外部来源写入边界。
     *
     * <p>执行流程：步骤一 -> 未审本地供应商表单修改 extendStr1 成功 ->
     * 步骤二 -> 已审档案拒绝 -> 步骤三 -> 旧下发允许本地维护、拒绝普通开放接口改写 -> 步骤四 -> 缺少改名权限时拒绝。</p>
     */
    @Test
    void updateEnforcesRenameAuditAndSourceIsolation() {
        PartnerArchiveEntity archive = makeArchive(SUPPLIER_ID_1, "PS001", "华盛面料", PartnerArchiveEnum.STATUS_ENABLED, 2);
        PartnerSupplierEntity ext = makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0);
        ext.setIsSpecified(PartnerArchiveEnum.FLAG_NO);
        ext.setCspVsPsConsistency(PartnerArchiveEnum.FLAG_NO);
        ext.setIsProviderBarcode(PartnerArchiveEnum.FLAG_NO);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(archive);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(ext);

        PartnerSupplierUpdateDTO input = new PartnerSupplierUpdateDTO();
        input.setId(SUPPLIER_ID_1);
        input.setVersion(2);
        input.setExtensionVersion(1);
        input.setExtendStr1("新备用字段1");
        RequestUtil.recordSubmittedProperties(input, Set.of("extendStr1"));

        service.update(input);
        verify(partnerArchiveService).update(eq(archive), any(PartnerArchiveEntity.class), isNull());

        // 已普通审核禁止编辑
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 1, 0, 0));
        assertThrows(BusinessException.class, () -> service.update(input));

        // 旧下发供应商可在本地维护，不能由普通开放接口接管。
        PartnerArchiveEntity externalArchive = makeArchive(SUPPLIER_ID_1, "PS001", "华盛面料", PartnerArchiveEnum.STATUS_ENABLED, 2);
        externalArchive.setSourceTenantId("tenant-ext");
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(externalArchive);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(ext);
        service.update(input);
        // 原始来源企业标识不应被表单清空。
        var target = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(partnerArchiveService).update(eq(externalArchive), target.capture(), isNull());
        assertEquals("tenant-ext", target.getValue().getSourceTenantId());
        assertEquals("新备用字段1", target.getValue().getExtendStr1());
        // 同一执行人经普通开放入口调用时，不因持有管理权限而解除来源隔离。
        RequestUtil.setOpenAccount(77L);
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.update(input)).getErrorCode());
        RequestUtil.setOpenAccount(null);

        // 实际改名缺少 partner:supplier:rename 必须拒绝
        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:update"), List.of(
                grant("partnerSupplier", "name", true, true)
        ));
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(archive);
        PartnerSupplierUpdateDTO renameInput = new PartnerSupplierUpdateDTO();
        renameInput.setId(SUPPLIER_ID_1);
        renameInput.setVersion(2);
        renameInput.setExtensionVersion(1);
        renameInput.setName("改名后供应商");
        RequestUtil.recordSubmittedProperties(renameInput, Set.of("name"));
        assertThrows(BusinessException.class, () -> service.update(renameInput));
    }

    /**
     * 验证启停与修改备用字段 1 的精准操作权、字段权、防重态及审核锁。
     *
     * <p>执行流程：步骤一 -> 启用记录执行停用成功且不改审核态；重复同态停用整批拒绝 ->
     * 步骤二 -> 未审本地记录修改 extendStr1 成功；已审或无 extendStr1 修改权拒绝。</p>
     */
    @Test
    void changeStatusAndExtensionEnforceLocksAndPermissions() {
        PartnerArchiveEntity enabled = makeArchive(SUPPLIER_ID_1, "PS001", "华盛面料", PartnerArchiveEnum.STATUS_ENABLED, 2);
        PartnerSupplierEntity ext = makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(enabled);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(ext);
        when(partnerSupplierDao.updateArchiveStatus(any(PartnerArchiveEntity.class), eq(PartnerArchiveEnum.STATUS_ENABLED), eq(2)))
                .thenReturn(1);

        PartnerSupplierActionDTO disableReq = new PartnerSupplierActionDTO();
        disableReq.setTargets(List.of(targetOf(SUPPLIER_ID_1, 2, 1)));
        disableReq.setStatus(PartnerArchiveEnum.STATUS_DISABLED);
        service.changeStatus(disableReq);
        verify(partnerSupplierDao).updateArchiveStatus(any(PartnerArchiveEntity.class), eq(PartnerArchiveEnum.STATUS_ENABLED), eq(2));

        // 重复同态（当前已是停用再停用）拒绝
        PartnerArchiveEntity disabled = makeArchive(SUPPLIER_ID_1, "PS001", "华盛面料", PartnerArchiveEnum.STATUS_DISABLED, 2);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(disabled);
        assertThrows(BusinessException.class, () -> service.changeStatus(disableReq));

        // 修改备用字段 1：未审本地成功，已审拒绝，无字段修改权拒绝
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(enabled);
        when(partnerSupplierDao.updateArchiveExtendStr1(any(PartnerArchiveEntity.class), eq(2))).thenReturn(1);
        PartnerSupplierActionDTO extReq = new PartnerSupplierActionDTO();
        extReq.setTargets(List.of(targetOf(SUPPLIER_ID_1, 2, 1)));
        extReq.setExtendStr1("快捷更新备用1");
        service.changeExtension(extReq);
        verify(partnerSupplierDao).updateArchiveExtendStr1(any(PartnerArchiveEntity.class), eq(2));

        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 1, 0, 0));
        assertThrows(BusinessException.class, () -> service.changeExtension(extReq));

        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(ext);
        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:extension"), List.of(
                grant("partnerSupplier", "extendStr1", true, false)
        ));
        assertThrows(BusinessException.class, () -> service.changeExtension(extReq));
    }

    /**
     * 验证本页调序禁止按供货类型/字典分类筛选、核验本页相邻性与外来记录，并仅交换 sortOrder。
     *
     * <p>执行流程：步骤一 -> 传入 supplierType 或 supplierCategory 筛选时调序直接拒绝 ->
     * 步骤二 -> 无筛选重查本页两行相邻，上移第二行准确交换两行 sortOrder ->
     * 步骤三 -> 本地可调整外来供应商顺序，普通开放接口调整被拒。</p>
     */
    @Test
    void changeOrderValidatesFilterAdjacencyAndExternalRows() {
        PartnerSupplierActionDTO filtered = buildOrderAction(
                targetOf(SUPPLIER_ID_2, 2, 1), targetOf(SUPPLIER_ID_1, 2, 1), PartnerSupplierEnum.DIRECTION_UP);
        filtered.getQuery().setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC);
        assertThrows(BusinessException.class, () -> service.changeOrder(filtered));

        PartnerSupplierActionDTO filteredCat = buildOrderAction(
                targetOf(SUPPLIER_ID_2, 2, 1), targetOf(SUPPLIER_ID_1, 2, 1), PartnerSupplierEnum.DIRECTION_UP);
        filteredCat.getQuery().setSupplierCategory("CAT_A");
        assertThrows(BusinessException.class, () -> service.changeOrder(filteredCat));

        // 正常无筛选相邻两行上移
        PartnerSupplierVO vo1 = makeVo(SUPPLIER_ID_1, "PS001", "甲供应商", 10);
        PartnerSupplierVO vo2 = makeVo(SUPPLIER_ID_2, "PS002", "乙供应商", 20);
        when(partnerSupplierDao.queryPage(any(Page.class), any(PartnerSupplierQueryDTO.class), isNull()))
                .thenReturn(List.of(vo1, vo2));
        PartnerArchiveEntity a1 = makeArchive(SUPPLIER_ID_1, "PS001", "甲供应商", 1, 2);
        PartnerArchiveEntity a2 = makeArchive(SUPPLIER_ID_2, "PS002", "乙供应商", 1, 2);
        PartnerSupplierEntity e1 = makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0);
        PartnerSupplierEntity e2 = makeExtension(SUPPLIER_ID_2, 20, 0, 0, 0);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(a1);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_2, 2)).thenReturn(a2);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(e1);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_2)).thenReturn(e2);
        when(partnerSupplierDao.updateSortOrder(any(PartnerSupplierEntity.class), eq(1))).thenReturn(1);

        PartnerSupplierActionDTO validUp = buildOrderAction(
                targetOf(SUPPLIER_ID_2, 2, 1), targetOf(SUPPLIER_ID_1, 2, 1), PartnerSupplierEnum.DIRECTION_UP);
        service.changeOrder(validUp);

        ArgumentCaptor<PartnerSupplierEntity> orderCaptor = ArgumentCaptor.forClass(PartnerSupplierEntity.class);
        verify(partnerSupplierDao, times(2)).updateSortOrder(orderCaptor.capture(), eq(1));
        List<PartnerSupplierEntity> patches = orderCaptor.getAllValues();
        assertTrue(patches.stream().anyMatch(p -> SUPPLIER_ID_2 == p.getId() && Integer.valueOf(10).equals(p.getSortOrder())));
        assertTrue(patches.stream().anyMatch(p -> SUPPLIER_ID_1 == p.getId() && Integer.valueOf(20).equals(p.getSortOrder())));

        // 相邻行含外来供应商时，本地允许重新排序，开放应用整批拒绝。
        PartnerArchiveEntity externalA1 = makeArchive(SUPPLIER_ID_1, "PS001", "甲供应商", 1, 2);
        externalA1.setSourceTenantId("ext-tenant");
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(externalA1);
        service.changeOrder(validUp);
        RequestUtil.setOpenAccount(77L);
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.changeOrder(validUp)).getErrorCode());
        verify(partnerSupplierDao, times(4)).updateSortOrder(any(PartnerSupplierEntity.class), eq(1));
    }

    /**
     * 验证普通审核、财务审核与附件列表独立审核三套状态机的合法流转与非法越级拦截。
     *
     * <p>执行流程：步骤一 -> 00→10 普通审核写入审核人/时间；11 时越级撤普通审拒绝 ->
     * 步骤二 -> 10→11 财审成功、00 直接财审拒绝、11→10 撤财审清空财审人/时间 ->
     * 步骤三 -> 附件审核无有效附件行拒绝，存在有效附件行时 0→1 成功、1→0 撤审成功。</p>
     */
    @Test
    void threeApprovalStateMachinesEnforceExactTransitions() {
        PartnerArchiveEntity local = makeArchive(SUPPLIER_ID_1, "PS001", "华盛面料", 1, 2);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(local);

        // 本地操作外部核准档案，普通、财务和附件审核仍各自核对操作权与状态。
        local.setExternalMode("PURCHASE");
        local.setSourceTenantId("openapi:17");
        local.setSourceId("DEMO-S1");

        // 1. 普通审核 00 -> 10
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0));
        when(partnerSupplierDao.updateCheckState(any(PartnerSupplierEntity.class), eq(0), eq(0), eq(1))).thenReturn(1);
        service.changeApproval(approvalAction(SUPPLIER_ID_1, 2, 1, true));
        ArgumentCaptor<PartnerSupplierEntity> checkCaptor = ArgumentCaptor.forClass(PartnerSupplierEntity.class);
        verify(partnerSupplierDao).updateCheckState(checkCaptor.capture(), eq(0), eq(0), eq(1));
        assertEquals(1, checkCaptor.getValue().getCheckState());
        assertEquals(OPERATOR_ID, checkCaptor.getValue().getCheckBy());
        assertNotNull(checkCaptor.getValue().getCheckTime());

        // 11 状态下禁止越级撤销普通审核
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 1, 1, 0));
        assertThrows(BusinessException.class, () -> service.changeApproval(approvalAction(SUPPLIER_ID_1, 2, 1, false)));

        // 2. 财务审核：00 禁止直接财审；10 -> 11 成功
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0));
        assertThrows(BusinessException.class, () -> service.changeFinanceApproval(approvalAction(SUPPLIER_ID_1, 2, 1, true)));

        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 1, 0, 0));
        when(partnerSupplierDao.updateFinanceState(any(PartnerSupplierEntity.class), eq(1), eq(0), eq(1))).thenReturn(1);
        service.changeFinanceApproval(approvalAction(SUPPLIER_ID_1, 2, 1, true));
        ArgumentCaptor<PartnerSupplierEntity> finCaptor = ArgumentCaptor.forClass(PartnerSupplierEntity.class);
        verify(partnerSupplierDao).updateFinanceState(finCaptor.capture(), eq(1), eq(0), eq(1));
        assertEquals(1, finCaptor.getValue().getFinanceState());
        assertNotNull(finCaptor.getValue().getFinanceName());
        assertNotNull(finCaptor.getValue().getFinanceTime());

        // 3. 附件独立审核：无有效附件拒绝；存在有效附件时 0 -> 1 与 1 -> 0 均成功
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 1, 1, 0));
        when(partnerSupplierDao.existsSupplierAttachment(SUPPLIER_ID_1)).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.changeAttachmentApproval(approvalAction(SUPPLIER_ID_1, 2, 1, true)));

        when(partnerSupplierDao.existsSupplierAttachment(SUPPLIER_ID_1)).thenReturn(true);
        when(partnerSupplierDao.updateFilesState(any(PartnerSupplierEntity.class), eq(0), eq(1))).thenReturn(1);
        service.changeAttachmentApproval(approvalAction(SUPPLIER_ID_1, 2, 1, true));
        verify(partnerSupplierDao).updateFilesState(any(PartnerSupplierEntity.class), eq(0), eq(1));

        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 1, 1, 1));
        when(partnerSupplierDao.updateFilesState(any(PartnerSupplierEntity.class), eq(1), eq(1))).thenReturn(1);
        service.changeAttachmentApproval(approvalAction(SUPPLIER_ID_1, 2, 1, false));
        verify(partnerSupplierDao).updateFilesState(any(PartnerSupplierEntity.class), eq(1), eq(1));

        // 即使有代办人的权限，普通开放应用仍不能替外部来源档案调整三类审核。
        RequestUtil.setOpenAccount(77L);
        var revoke = approvalAction(SUPPLIER_ID_1, 2, 1, false);
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.changeApproval(revoke)).getErrorCode());
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.changeFinanceApproval(revoke)).getErrorCode());
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.changeAttachmentApproval(revoke)).getErrorCode());
    }

    /**
     * 验证付款方式明细允许同名、拒绝双默认、单默认回写主档 payTypeId 清 payTypeName 及无权拦截与已审父档拦截。
     *
     * <p>执行流程：步骤一 -> 模拟 partner_pay_type 启用字典项 ->
     * 步骤二 -> 新增两条同名行（1 默认 + 1 非默认）成功并验证回写主档 payTypeId=9001 且 payTypeName=null ->
     * 步骤三 -> 验证双默认拒绝、缺主档 payTypeId 修改权拒绝及已审父档拒绝。</p>
     */
    @Test
    void payTypesMaintainAndSyncDefaultToArchive() {
        stubEnabledPayTypeDict();
        PartnerArchiveEntity archive = makeArchive(SUPPLIER_ID_1, "PS001", "华盛面料", 1, 2);
        // 外部专用来源在未审核时允许本地维护付款方式。
        archive.setExternalMode("PURCHASE");
        archive.setPayTypeName("历史旧付款名");
        PartnerSupplierEntity ext = makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(archive);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(ext);
        when(partnerSupplierDao.lockPayTypesBySupplier(SUPPLIER_ID_1)).thenReturn(List.of());
        when(partnerSupplierPayTypeDao.insert(any(PartnerSupplierPayTypeEntity.class))).thenReturn(1);

        PartnerSupplierPayTypeAddDTO.Row row1 = new PartnerSupplierPayTypeAddDTO.Row();
        row1.setSortOrder(1);
        row1.setName("月结30天");
        row1.setIsDefault(PartnerArchiveEnum.FLAG_YES);
        row1.setRemark("主合同");

        PartnerSupplierPayTypeAddDTO.Row row2 = new PartnerSupplierPayTypeAddDTO.Row();
        row2.setSortOrder(2);
        row2.setName("月结30天");
        row2.setIsDefault(PartnerArchiveEnum.FLAG_NO);
        row2.setRemark("辅料补充");

        PartnerSupplierPayTypeAddDTO addReq = new PartnerSupplierPayTypeAddDTO();
        addReq.setArchiveId(SUPPLIER_ID_1);
        addReq.setVersion(2);
        addReq.setExtensionVersion(1);
        addReq.setRows(List.of(row1, row2));

        service.createPayTypes(addReq);
        verify(partnerSupplierPayTypeDao, times(2)).insert(any(PartnerSupplierPayTypeEntity.class));

        ArgumentCaptor<PartnerArchiveEntity> deltaCaptor = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(partnerArchiveService).update(eq(archive), deltaCaptor.capture(), isNull());
        assertEquals(DICT_PAY_TYPE_M30_ID, deltaCaptor.getValue().getPayTypeId());
        assertNull(deltaCaptor.getValue().getPayTypeName());

        // 两个默认项拒绝
        row2.setIsDefault(PartnerArchiveEnum.FLAG_YES);
        assertThrows(BusinessException.class, () -> service.createPayTypes(addReq));
        row2.setIsDefault(PartnerArchiveEnum.FLAG_NO);

        // 缺少主档 payTypeId 修改权且回写主档时必须拒绝
        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:payTypeUpdate"), List.of(
                grant("partnerSupplierPayType", "sortOrder", true, true),
                grant("partnerSupplierPayType", "name", true, true),
                grant("partnerSupplierPayType", "isDefault", true, true),
                grant("partnerSupplierPayType", "remark", true, true),
                grant("partnerSupplier", "payTypeId", true, false)
        ));
        assertThrows(BusinessException.class, () -> service.createPayTypes(addReq));

        // 已普通审核父档拒绝维护付款方式
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 1, 0, 0));
        assertThrows(BusinessException.class, () -> service.createPayTypes(addReq));
    }

    /**
     * 验证供应商附件列表固定 file_type=2、核验文件绑定、拦截未知字段及受 filesState=1 独立锁保护。
     *
     * <p>执行流程：步骤一 -> 附件未审时新增附件行成功，验证强制落库 supplier_id 与 file_type=2 并调用 verifyBinding ->
     * 步骤二 -> 验证附件已审 (filesState=1) 拒绝新增与删除，且伪造 agreementId 等未知字段拒绝。</p>
     */
    @Test
    void attachmentsMaintainEnforceFileTypeAuditLockAndBinding() {
        PartnerArchiveEntity archive = makeArchive(SUPPLIER_ID_1, "PS001", "华盛面料", 1, 2);
        // 外部专用来源与本地档案沿用相同的附件审核状态。
        archive.setExternalMode("PURCHASE");
        // 即使主档普通已审 (checkState=1)，只要附件未审 (filesState=0) 仍允许维护附件列表
        PartnerSupplierEntity extUnlocked = makeExtension(SUPPLIER_ID_1, 10, 1, 0, 0);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(archive);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(extUnlocked);
        when(partnerSupplierAttachmentDao.selectList(any(Wrapper.class))).thenReturn(List.of());
        when(partnerSupplierAttachmentDao.insert(any(PartnerAttachmentEntity.class))).thenReturn(1);

        PartnerSupplierAttachmentAddDTO.Row attRow = new PartnerSupplierAttachmentAddDTO.Row();
        attRow.setName("营业执照副本");
        attRow.setFileId(FILE_ID_1);
        attRow.setIsErect(PartnerArchiveEnum.FLAG_NO);

        PartnerSupplierAttachmentAddDTO addReq = new PartnerSupplierAttachmentAddDTO();
        addReq.setArchiveId(SUPPLIER_ID_1);
        addReq.setVersion(2);
        addReq.setExtensionVersion(1);
        addReq.setRows(List.of(attRow));

        service.createAttachments(addReq);
        verify(partnerArchiveService).verifyBinding(
                FILE_ID_1, SUPPLIER_ID_1, PartnerArchiveService.FIELD_SUPPLIER_ATTACHMENT_FILE_ID);

        ArgumentCaptor<PartnerAttachmentEntity> attCaptor = ArgumentCaptor.forClass(PartnerAttachmentEntity.class);
        verify(partnerSupplierAttachmentDao).insert(attCaptor.capture());
        assertEquals(SUPPLIER_ID_1, attCaptor.getValue().getSupplierId());
        assertEquals(PartnerSupplierEnum.ATTACHMENT_FILE_TYPE_FILE, attCaptor.getValue().getFileType());
        assertNull(attCaptor.getValue().getAgreementId());
        assertNull(attCaptor.getValue().getChangeId());

        // 伪造 agreementId 等非允许字段必须拒绝
        PartnerSupplierAttachmentAddDTO.Row badRow = new PartnerSupplierAttachmentAddDTO.Row();
        badRow.setName("非法附件");
        badRow.captureOtherProperty("agreementId", "123");
        PartnerSupplierAttachmentAddDTO badReq = new PartnerSupplierAttachmentAddDTO();
        badReq.setArchiveId(SUPPLIER_ID_1);
        badReq.setVersion(2);
        badReq.setExtensionVersion(1);
        badReq.setRows(List.of(badRow));
        assertThrows(BusinessException.class, () -> service.createAttachments(badReq));

        // 附件已审核 (filesState=1) 锁定新增与删除
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 1, 0, 1));
        assertThrows(BusinessException.class, () -> service.createAttachments(addReq));

        PartnerSupplierAttachmentUpdateDTO.Row delRow = new PartnerSupplierAttachmentUpdateDTO.Row();
        delRow.setId(ATTACHMENT_ID_1);
        delRow.setVersion(0);
        PartnerSupplierAttachmentUpdateDTO delReq = new PartnerSupplierAttachmentUpdateDTO();
        delReq.setArchiveId(SUPPLIER_ID_1);
        delReq.setVersion(2);
        delReq.setExtensionVersion(1);
        delReq.setRows(List.of(delRow));
        assertThrows(BusinessException.class, () -> service.deleteAttachments(delReq));
    }

    /**
     * 同一外部供应商先验证本地的两种明细 -> 切换各自审核状态 -> 从普通开放入口复核只读和禁写。
     */
    @Test
    void externalRowWorkbookUsesSeparateAuditAndCallerChecks() {
        // 只替换已授权数据查询，真实执行分组权限、来源及审核校验。
        var supplier = Mockito.spy(service);
        var detail = makeVo(SUPPLIER_ID_1, "PS001", "演示供方", 10);
        detail.setExternalManaged(true);
        Mockito.doReturn(detail).when(supplier).queryDetail(SUPPLIER_ID_1);
        Mockito.doReturn(List.of()).when(supplier).queryAttachments(SUPPLIER_ID_1);
        Mockito.doReturn(List.of()).when(supplier).queryPayTypes(SUPPLIER_ID_1);
        // 本地可预览未审核的付款方式和附件。
        assertEquals(SUPPLIER_ID_1, supplier.queryRowSheet(SUPPLIER_ID_1, "payTypes", true).getId());
        assertEquals(SUPPLIER_ID_1, supplier.queryRowSheet(SUPPLIER_ID_1, "attachments", true).getId());
        // 主档审核锁付款方式，但附件仍由独立审核决定。
        detail.setCheckState(PartnerSupplierEnum.AUDIT_CHECKED);
        assertThrows(BusinessException.class, () -> supplier.queryRowSheet(SUPPLIER_ID_1, "payTypes", true));
        assertEquals(SUPPLIER_ID_1, supplier.queryRowSheet(SUPPLIER_ID_1, "attachments", true).getId());
        detail.setFilesState(PartnerSupplierEnum.AUDIT_CHECKED);
        assertThrows(BusinessException.class, () -> supplier.queryRowSheet(SUPPLIER_ID_1, "attachments", true));
        // 已授查看的开放调用仍可读取，预览写入则不能从普通接口绕过来源约束。
        detail.setCheckState(PartnerSupplierEnum.AUDIT_UNCHECKED);
        RequestUtil.setOpenAccount(77L);
        assertEquals(SUPPLIER_ID_1, supplier.queryRowSheet(SUPPLIER_ID_1, "payTypes", false).getId());
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> supplier.queryRowSheet(SUPPLIER_ID_1, "payTypes", true)).getErrorCode());
    }

    /**
     * 按档案编码导入外部供应商 -> 复核本地更新、来源不变及审核锁 -> 验证普通开放应用的预检和写入均被拒。
     */
    @Test
    void externalImportAllowsLocalWriterAndProtectsSourceInTransaction() {
        // 仅展示的供应商也可在本地维护备注，不能把来源及启停状态改作常规本地档案。
        var archive = makeArchive(SUPPLIER_ID_1, "PS001", "演示供方", PartnerArchiveEnum.STATUS_DISABLED, 2);
        archive.setSourceTenantId("openapi:17");
        archive.setSourceId("DEMO-S1");
        archive.setExternalMode("DISPLAY");
        var ext = makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0);
        when(partnerArchiveService.list(any(Wrapper.class))).thenReturn(List.of(archive));
        when(partnerSupplierDao.selectList(any(Wrapper.class))).thenReturn(List.of(ext));
        when(partnerCategoryService.list(any(Wrapper.class))).thenReturn(List.of());
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.SUPPLIER)).thenReturn(List.of(archive));
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, null)).thenReturn(archive);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(ext);
        // 复用普通导入协议核对预检和服务写入。
        var data = new PartnerSupplierImportDTO();
        data.setSupplierType("面料");
        data.setName("演示供方");
        data.setCode("PS001");
        data.setRemark("本地导入");
        var row = new ExcelImportRowDTO<PartnerSupplierImportDTO>();
        row.setRowNumber(2);
        row.setData(data);
        var request = new ExcelImportRequestDTO<PartnerSupplierImportDTO>();
        request.setRows(List.of(row));
        assertEquals(ExcelImportStatusEnum.SUCCESS, supplierImporter.importRows(request).getStatus());

        // 普通审核锁及调用端归属必须在预检、保存两次检查。
        ext.setCheckState(PartnerSupplierEnum.AUDIT_CHECKED);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, supplierImporter.importRows(request).getStatus());
        assertThrows(BusinessException.class, () -> service.saveImported(List.of(data)));
        ext.setCheckState(PartnerSupplierEnum.AUDIT_UNCHECKED);
        RequestUtil.setOpenAccount(77L);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, supplierImporter.importRows(request).getStatus());
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.saveImported(List.of(data))).getErrorCode());
        // 只有首次本地导入实际落库，保留主档身份、来源和范围。
        var delta = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(partnerArchiveService).update(eq(archive), delta.capture(), any());
        assertEquals("本地导入", delta.getValue().getRemark());
        assertEquals("openapi:17", delta.getValue().getSourceTenantId());
        assertEquals("DEMO-S1", delta.getValue().getSourceId());
        assertEquals("DISPLAY", delta.getValue().getExternalMode());
        assertEquals(PartnerArchiveEnum.STATUS_DISABLED, delta.getValue().getStatus());
    }

    /**
     * 验证三级分类预检。不同上级允许出现同名缺码节点，只有手填分类编码才需相应修改权。
     */
    @Test
    void importAllowsUnnamedCategoryCodesWithoutGrantAndChecksManualCodes() {
        var writer = mock(PartnerSupplierService.class);
        var importer = new PartnerSupplierImporter(validator, writer, partnerArchiveService, partnerCategoryService,
                partnerSupplierDao, dictDao, dictDataDao, fieldAccess);
        when(partnerArchiveService.list(any(Wrapper.class))).thenReturn(List.of());
        when(partnerSupplierDao.selectList(any(Wrapper.class))).thenReturn(List.of());
        when(partnerCategoryService.list(any(Wrapper.class))).thenReturn(List.of());
        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:import", "partner:supplier:create",
                        "partner:supplierCategory:create"),
                List.of(grant("partnerSupplier", "name", true, true),
                        grant("partnerSupplier", "code", true, true),
                        grant("partnerSupplier", "supplierType", true, true),
                        grant("partnerSupplier", "categoryIds", true, true),
                        grant("partnerSupplierCategory", "name", true, true),
                        grant("partnerSupplierCategory", "parentId", true, true)));
        var rows = new java.util.ArrayList<ExcelImportRowDTO<PartnerSupplierImportDTO>>();
        for (int i = 1; i <= 2; i++) {
            var input = new PartnerSupplierImportDTO();
            input.setSupplierType("面料");
            input.setName("供应商" + i);
            input.setCode("00" + i);
            input.setFirstCategoryName("一级类别" + i);
            input.setSecondCategoryName("二级同名");
            input.setThirdCategoryName("三级同名");
            var row = new ExcelImportRowDTO<PartnerSupplierImportDTO>();
            row.setRowNumber(i + 1);
            row.setData(input);
            rows.add(row);
        }
        var request = new ExcelImportRequestDTO<PartnerSupplierImportDTO>();
        request.setRows(rows);
        assertEquals(2, importer.importRows(request).getSavedCount());
        rows.get(1).getData().setThirdCategoryCode("0003");
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                () -> importer.importRows(request)).getErrorCode());
        verify(writer).saveImported(anyList());
    }

    /**
     * 验证普通 25 列导入模板顺序、整批预检拦截、供货类型映射、空白保留与完整三级分类追加规则。
     *
     * <p>执行流程：步骤一 -> 校验 25 列导入预检拦截非法税率格式不落库 ->
     * 步骤二 -> 验证 saveImported：面料=1/其他=3、完整三级路径调用 resolveOrCreatePath 追加分类末尾、不完整路径不建节点不改原分类。</p>
     */
    @Test
    void standard25ColumnImporterPrecheckAndThreeLevelCategoryPath() {
        assertEquals(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC, PartnerSupplierEnum.parseImportSupplierType("面料"));
        assertEquals(PartnerSupplierEnum.SUPPLIER_TYPE_ACCESSORY, PartnerSupplierEnum.parseImportSupplierType("辅料"));
        assertEquals(PartnerSupplierEnum.SUPPLIER_TYPE_ALL, PartnerSupplierEnum.parseImportSupplierType("其他自定义类型"));

        // 预检失败：非法税率（超过 4 位小数）返回 VALIDATION_FAILED 且不写库
        when(partnerArchiveService.list(any(Wrapper.class))).thenReturn(List.of());
        when(partnerSupplierDao.selectList(any(Wrapper.class))).thenReturn(List.of());
        when(partnerCategoryService.list(any(Wrapper.class))).thenReturn(List.of());

        PartnerSupplierImportDTO invalidRow = new PartnerSupplierImportDTO();
        invalidRow.setSupplierType("面料");
        invalidRow.setName("校验失败供应商");
        invalidRow.setCode("PS-BAD-1");
        invalidRow.setTaxRate("13.12345");

        ExcelImportRowDTO<PartnerSupplierImportDTO> rowWrapper = new ExcelImportRowDTO<>();
        rowWrapper.setRowNumber(2);
        rowWrapper.setData(invalidRow);
        ExcelImportRequestDTO<PartnerSupplierImportDTO> req = new ExcelImportRequestDTO<>();
        req.setRows(List.of(rowWrapper));

        ExcelImportResultVO<PartnerSupplierImportDTO> failedResult = supplierImporter.importRows(req);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, failedResult.getStatus());
        assertEquals(0, failedResult.getSavedCount());
        assertEquals(1, failedResult.getInvalidCount());
        verify(partnerArchiveService, never()).create(any(), any());

        // 事务保存：已有供应商空白不覆盖，完整三级路径追加到原分类末尾，不完整路径不调 resolveOrCreatePath
        PartnerArchiveEntity existing = makeArchive(SUPPLIER_ID_1, "PS-EXIST", "原供应商名", 1, 2);
        existing.setRemark("保留原备注");
        PartnerSupplierEntity existingExt = makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0);
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.SUPPLIER)).thenReturn(List.of(existing));
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, null)).thenReturn(existing);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(existingExt);
        when(partnerArchiveService.queryCategoryIds(SUPPLIER_ID_1)).thenReturn(List.of(100L));
        when(partnerCategoryService.resolveOrCreatePath(
                eq(PartnerArchiveEnum.SUPPLIER),
                eq(List.of("一级", "二级", "三级")),
                eq(List.of("C1", "C2", "C3"))))
                .thenReturn(LEAF_CATEGORY_ID);
        when(partnerSupplierDao.update(any(PartnerSupplierEntity.class), any(Wrapper.class))).thenReturn(1);

        PartnerSupplierImportDTO updateFullPath = new PartnerSupplierImportDTO();
        updateFullPath.setSupplierType("复合供货");
        updateFullPath.setName("原供应商名");
        updateFullPath.setCode("PS-EXIST");
        updateFullPath.setRemark("   ");
        updateFullPath.setFirstCategoryName("一级");
        updateFullPath.setFirstCategoryCode("C1");
        updateFullPath.setSecondCategoryName("二级");
        updateFullPath.setSecondCategoryCode("C2");
        updateFullPath.setThirdCategoryName("三级");
        updateFullPath.setThirdCategoryCode("C3");

        service.saveImported(List.of(updateFullPath));
        verify(partnerCategoryService).resolveOrCreatePath(
                PartnerArchiveEnum.SUPPLIER, List.of("一级", "二级", "三级"), List.of("C1", "C2", "C3"));
        ArgumentCaptor<PartnerArchiveEntity> updArchiveCaptor = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        ArgumentCaptor<List<Long>> catsCaptor = ArgumentCaptor.forClass(List.class);
        verify(partnerArchiveService).update(eq(existing), updArchiveCaptor.capture(), catsCaptor.capture());
        assertEquals("保留原备注", updArchiveCaptor.getValue().getRemark());
        assertEquals(List.of(100L, LEAF_CATEGORY_ID), catsCaptor.getValue());

        // 不完整三级路径：绝不调用 resolveOrCreatePath
        PartnerSupplierImportDTO incompletePath = new PartnerSupplierImportDTO();
        incompletePath.setSupplierType("辅料");
        incompletePath.setName("原供应商名");
        incompletePath.setCode("PS-EXIST");
        incompletePath.setFirstCategoryName("一级");
        incompletePath.setFirstCategoryCode("C1");
        service.saveImported(List.of(incompletePath));
        verify(partnerCategoryService, times(1)).resolveOrCreatePath(any(), anyList(), anyList());
    }

    /**
     * 验证多语言 6 列导入在 useIntl 关闭时直接拒绝，开启时核对名称一致且空白译名不覆盖原值。
     *
     * <p>执行流程：步骤一 -> useIntl=false 时 importRows 直接抛出业务异常 ->
     * 步骤二 -> useIntl=true 时核对名称不一致返回 VALIDATION_FAILED；一致时仅非空白译名更新。</p>
     */
    @Test
    void translation6ColumnImporterEnforcesIntlFlagNameCheckAndBlankPreserve() {
        PartnerTranslationImportDTO dto = new PartnerTranslationImportDTO();
        dto.setCode("PS001");
        dto.setName("华盛面料");
        dto.setNameEn("Huasheng Fabric");
        dto.setNameTw("   ");

        ExcelImportRowDTO<PartnerTranslationImportDTO> row = new ExcelImportRowDTO<>();
        row.setRowNumber(2);
        row.setData(dto);
        ExcelImportRequestDTO<PartnerTranslationImportDTO> req = new ExcelImportRequestDTO<>();
        req.setRows(List.of(row));

        // 1. useIntl 关闭直接拒绝
        when(partnerArchiveService.queryConfiguration(PartnerArchiveEnum.SUPPLIER, false))
                .thenReturn(defaultConfig(false, false));
        assertThrows(BusinessException.class, () -> translationImporter.importRows(req));

        // 2. 开启多语言，但名称不一致预检失败不写库
        when(partnerArchiveService.queryConfiguration(PartnerArchiveEnum.SUPPLIER, false))
                .thenReturn(defaultConfig(false, true));
        PartnerArchiveEntity existing = makeArchive(SUPPLIER_ID_1, "PS001", "另一家名称", 1, 2);
        PartnerSupplierEntity existingExt = makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0);
        existingExt.setNameTw("原繁体名");
        when(partnerArchiveService.list(any(Wrapper.class))).thenReturn(List.of(existing));
        when(partnerSupplierDao.selectList(any(Wrapper.class))).thenReturn(List.of(existingExt));

        ExcelImportResultVO<PartnerTranslationImportDTO> mismatch = translationImporter.importRows(req);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, mismatch.getStatus());
        assertEquals(0, mismatch.getSavedCount());

        // 3. 外部来源档案允许本地导入译名，空白列不覆盖旧值。
        existing.setName("华盛面料");
        existing.setSourceTenantId("openapi:17");
        existing.setSourceId("DEMO-S1");
        existing.setExternalMode("MATERIAL");
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.SUPPLIER)).thenReturn(List.of(existing));
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, null)).thenReturn(existing);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(existingExt);
        when(partnerSupplierDao.update(any(PartnerSupplierEntity.class), any(Wrapper.class))).thenReturn(1);

        ExcelImportResultVO<PartnerTranslationImportDTO> ok = translationImporter.importRows(req);
        assertEquals(ExcelImportStatusEnum.SUCCESS, ok.getStatus());
        assertEquals(1, ok.getSavedCount());
        ArgumentCaptor<PartnerSupplierEntity> updExtCaptor = ArgumentCaptor.forClass(PartnerSupplierEntity.class);
        verify(partnerSupplierDao).update(updExtCaptor.capture(), any(Wrapper.class));
        assertEquals("Huasheng Fabric", updExtCaptor.getValue().getNameEn());
        assertNull(updExtCaptor.getValue().getNameTw());

        // 4. 普通开放入口既不得通过预检，也不得直接调用事务写入。
        RequestUtil.setOpenAccount(77L);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, translationImporter.importRows(req).getStatus());
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.saveTranslations(List.of(dto))).getErrorCode());
    }

    /**
     * 验证普通当前页导出拒绝页外/重复 ID 并完成服务端文字转换，及多语言跨页导出 10,000/10,001 边界。
     *
     * <p>执行流程：步骤一 -> 重查当前页返回两行，验证按 rowIds 逆序投影并转换供货类型/状态/审核文字；页外 ID 与重复 ID 拒绝 ->
     * 步骤二 -> 验证多语言导出在 useIntl=false 拒绝、10,000 行放行、10,001 行拒绝。</p>
     */
    @Test
    void currentPageExportAndTranslation10000LimitContract() {
        PartnerSupplierVO vo1 = makeVo(SUPPLIER_ID_1, "PS001", "甲供应商", 10);
        vo1.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC);
        vo1.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        vo1.setCheckState(PartnerSupplierEnum.AUDIT_CHECKED);

        PartnerSupplierVO vo2 = makeVo(SUPPLIER_ID_2, "PS002", "乙供应商", 20);
        vo2.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_ACCESSORY);
        vo2.setStatus(PartnerArchiveEnum.STATUS_DISABLED);
        vo2.setCheckState(PartnerSupplierEnum.AUDIT_UNCHECKED);

        when(partnerSupplierDao.queryPage(any(Page.class), any(PartnerSupplierQueryDTO.class), isNull()))
                .thenReturn(List.of(vo1, vo2));

        PartnerSupplierExportDTO exportReq = new PartnerSupplierExportDTO();
        exportReq.setQuery(defaultPageQuery());
        exportReq.setRowIds(List.of(SUPPLIER_ID_2, SUPPLIER_ID_1));
        exportReq.setColumnKeys(List.of("name", "supplierType", "status"));

        List<PartnerSupplierExcelVO> exported = service.queryExport(exportReq);
        assertEquals(2, exported.size());
        assertEquals("乙供应商", exported.get(0).getName());
        assertEquals("辅料", exported.get(0).getSupplierType());
        assertEquals("停用", exported.get(0).getStatus());
        assertEquals("甲供应商", exported.get(1).getName());
        assertEquals("面料", exported.get(1).getSupplierType());
        assertEquals("启用", exported.get(1).getStatus());
        assertEquals("已审核", exported.get(1).getCheckState());

        // 重复行 ID、页外 ID 与当前页子集均拒绝（子集与页外返回 30038）
        exportReq.setRowIds(List.of(SUPPLIER_ID_1, SUPPLIER_ID_1));
        assertThrows(BusinessException.class, () -> service.queryExport(exportReq));
        exportReq.setRowIds(List.of(SUPPLIER_ID_1, 99999999L));
        BusinessException outOfPageEx = assertThrows(BusinessException.class, () -> service.queryExport(exportReq));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, outOfPageEx.getErrorCode());
        exportReq.setRowIds(List.of(SUPPLIER_ID_1));
        BusinessException subsetEx = assertThrows(BusinessException.class, () -> service.queryExport(exportReq));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, subsetEx.getErrorCode());

        // 多语言跨页导出：关闭多语言拒绝
        when(partnerArchiveService.queryConfiguration(PartnerArchiveEnum.SUPPLIER, false))
                .thenReturn(defaultConfig(false, false));
        assertThrows(BusinessException.class, () -> service.queryTranslations(new PartnerSupplierQueryDTO()));

        // 开启多语言：10,000 行允许，10,001 行拒绝
        when(partnerArchiveService.queryConfiguration(PartnerArchiveEnum.SUPPLIER, false))
                .thenReturn(defaultConfig(false, true));
        List<PartnerSupplierVO> exactMax = Collections.nCopies(PartnerSupplierService.MAX_TRANSLATION_EXPORT_ROWS, vo1);
        when(partnerSupplierDao.queryTranslationList(any(PartnerSupplierQueryDTO.class), isNull(), eq(10_001)))
                .thenReturn(exactMax);
        assertEquals(PartnerSupplierService.MAX_TRANSLATION_EXPORT_ROWS,
                service.queryTranslations(new PartnerSupplierQueryDTO()).size());

        List<PartnerSupplierVO> overflow = new ArrayList<>(exactMax);
        overflow.add(vo2);
        when(partnerSupplierDao.queryTranslationList(any(PartnerSupplierQueryDTO.class), isNull(), eq(10_001)))
                .thenReturn(overflow);
        assertThrows(BusinessException.class, () -> service.queryTranslations(new PartnerSupplierQueryDTO()));
    }

    /**
     * 离线解析 PartnerSupplierDao.xml 校验 SQL 合法性、逐表逻辑删除与绝不访问供应商证书表。
     *
     * <p>执行流程：步骤一 -> 读取 XML 原文断言不包含 partner_supplier_certificate ->
     * 步骤二 -> 用 XMLMapperBuilder 解析生成 BoundSql 并断言 queryPage、queryTranslationList 与 existsSupplierAttachment 的关键约束。</p>
     */
    @Test
    void mapperXmlParsesCleanlyEnforcesLogicalDeleteAndForbidsCertificateTable() throws Exception {
        String resource = "mapper/business/partner/PartnerSupplierDao.xml";
        String xmlText;
        try (InputStream raw = Resources.getResourceAsStream(resource)) {
            assertNotNull(raw, "PartnerSupplierDao.xml 资源必须存在");
            xmlText = new String(raw.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertFalse(xmlText.contains("partner_supplier_certificate"), "严禁在任何 SQL 中访问供应商证书表");

        Configuration config = new MybatisConfiguration();
        try (InputStream stream = Resources.getResourceAsStream(resource)) {
            com.diluxue.diplus.boot.module.business.ExtensionSqlFixture.register(config);
            XMLMapperBuilder builder = new XMLMapperBuilder(stream, config, resource, config.getSqlFragments());
            builder.parse();
        }

        PartnerSupplierQueryDTO query = new PartnerSupplierQueryDTO();
        query.setKeyword("华盛");
        query.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC);
        BoundSql pageBound = config.getMappedStatement(PartnerSupplierDao.class.getName() + ".queryPage")
                .getBoundSql(Map.of("query", query, "categoryIds", List.of(100L, 101L)));
        String pageSql = normalizeSql(pageBound.getSql());
        assertTrue(pageSql.contains("a.archive_type = 1"));
        assertTrue(pageSql.contains("a.deleted = 0"));
        assertTrue(pageSql.contains("s.deleted = 0"));
        assertTrue(pageSql.contains("ac.deleted = 0"));
        assertTrue(pageSql.contains("ESCAPE '\\\\'"));
        assertTrue(pageSql.contains("ORDER BY a.code ASC, s.sort_order ASC, a.id ASC"));

        BoundSql attBound = config.getMappedStatement(PartnerSupplierDao.class.getName() + ".existsSupplierAttachment")
                .getBoundSql(Map.of("supplierId", SUPPLIER_ID_1));
        String attSql = normalizeSql(attBound.getSql());
        assertTrue(attSql.contains("file_type = 2"));
        assertTrue(attSql.contains("agreement_id IS NULL"));
        assertTrue(attSql.contains("change_id IS NULL"));
        assertTrue(attSql.contains("deleted = 0"));

        // 供应商启停与本地限制一并按旧版本、前置状态更新，普通档案无需触碰本地限制列。
        var statusStatement = config.getMappedStatement(PartnerSupplierDao.class.getName() + ".updateArchiveStatus");
        var patch = new PartnerArchiveEntity();
        assertFalse(statusStatement.getBoundSql(Map.of("patch", patch)).getSql().contains("local_disabled"));
        for (int flag : List.of(PartnerArchiveEnum.FLAG_NO, PartnerArchiveEnum.FLAG_YES)) {
            // 解除限制的 0 值也必须进入更新。
            patch.setLocalDisabled(flag);
            String statusSql = normalizeSql(statusStatement.getBoundSql(Map.of("patch", patch)).getSql());
            assertTrue(statusSql.contains("local_disabled = ?"));
            assertTrue(statusSql.contains("AND status = ? AND version = ?"));
        }
    }

    /**
     * 供应商详情的供货类型办理入口按授权区分已准入、未准入和不可见。
     * 步骤一 -> 准备单一身份供应商 -> 步骤二 -> 切换准入投影结果 -> 步骤三 -> 逐次核对详情。
     */
    @Test
    void detailUsesAuthorizedAdmissionProjection() {
        // 用有效主档和扩展资料进入完整详情装配流程。
        when(partnerArchiveService.getOne(any(Wrapper.class), eq(false)))
                .thenReturn(makeArchive(SUPPLIER_ID_1, "PS001", "华盛面料", PartnerArchiveEnum.STATUS_ENABLED, 2));
        when(partnerSupplierDao.selectById(SUPPLIER_ID_1)).thenReturn(makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0));
        // 三次打开同一记录分别返回已准入、尚未准入和无查看权。
        Mockito.doAnswer(call -> {
            var vo = call.getArgument(0, PartnerSupplierVO.class);
            vo.setAdmitted(true);
            vo.setSupplierTypeChangeAllowed(false);
            return null;
        }).doAnswer(call -> {
            call.getArgument(0, PartnerSupplierVO.class).setAdmitted(false);
            return null;
        }).doNothing().when(profiles).fillSupplierAdmission(any(PartnerSupplierVO.class));
        // 无查看权时不可默认返回 false，以免披露准入信息。
        var linked = service.queryDetail(SUPPLIER_ID_1);
        assertEquals(Boolean.TRUE, linked.getAdmitted());
        assertEquals(Boolean.FALSE, linked.getSupplierTypeChangeAllowed());
        assertEquals(Boolean.FALSE, linked.getCodeWritable());
        assertEquals(Boolean.FALSE, linked.getSupplierTypeWritable());
        assertEquals(Boolean.TRUE, linked.getBasicWritable());
        var pending = service.queryDetail(SUPPLIER_ID_1);
        assertEquals(Boolean.FALSE, pending.getAdmitted());
        assertEquals(Boolean.TRUE, pending.getCodeWritable());
        assertEquals(Boolean.TRUE, pending.getSupplierTypeWritable());
        verify(profiles, times(2)).fillSupplierAdmission(any(PartnerSupplierVO.class));
        verify(partnerArchiveService, never()).allowsIdentityEdit(SUPPLIER_ID_1);
        // 状态不可见时改码与供货类型共用一次内部校验，结果不得反向回填。
        when(partnerArchiveService.allowsIdentityEdit(SUPPLIER_ID_1)).thenReturn(true);
        var hidden = service.queryDetail(SUPPLIER_ID_1);
        assertNull(hidden.getAdmitted());
        assertNull(hidden.getSupplierTypeChangeAllowed());
        assertEquals(Boolean.TRUE, hidden.getCodeWritable());
        assertEquals(Boolean.TRUE, hidden.getSupplierTypeWritable());
        verify(partnerArchiveService).allowsIdentityEdit(SUPPLIER_ID_1);
    }

    /** 状态不可见时仅返回已授权字段的可办性，禁止混用准入、普通审核与附件审核。 */
    @Test
    void hiddenStatesOnlyExposeAuthorizedEditCapabilities() {
        var archive = makeArchive(SUPPLIER_ID_1, "PS001", "华盛面料", PartnerArchiveEnum.STATUS_ENABLED, 2);
        archive.setSourceTenantId("DEMO");
        var extension = makeExtension(SUPPLIER_ID_1, 10, 0, 0, 1);
        when(partnerArchiveService.getOne(any(Wrapper.class), eq(false))).thenReturn(archive);
        when(partnerSupplierDao.selectById(SUPPLIER_ID_1)).thenReturn(extension);
        when(partnerArchiveService.allowsIdentityEdit(SUPPLIER_ID_1)).thenReturn(false, true);
        var grants = List.of(grant("partnerSupplier", "supplierType", true, true),
                grant("partnerSupplier", "code", true, false), grant("partnerSupplierAttachment", "name", true, true),
                grant("partnerSupplierPayType", "name", true, true));
        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:detail"), grants);
        var readonly = service.queryDetail(SUPPLIER_ID_1);
        assertNull(readonly.getBasicWritable());
        assertNull(readonly.getSupplierTypeWritable());
        assertNull(readonly.getAttachmentWritable());
        assertNull(readonly.getPayTypeWritable());
        verify(partnerArchiveService, never()).allowsIdentityEdit(SUPPLIER_ID_1);

        // 只有启停权，或没有额外改名权，均不能由详情推导基本资料可办性。
        var nameOnly = List.of(grant("partnerSupplier", "status", true, true), grant("partnerSupplier", "name", true, true));
        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:detail", "partner:supplier:update"), nameOnly);
        assertNull(service.queryDetail(SUPPLIER_ID_1).getBasicWritable());
        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:detail", "partner:supplier:update", "partner:supplier:rename"), nameOnly);
        assertEquals(Boolean.TRUE, service.queryDetail(SUPPLIER_ID_1).getBasicWritable());
        verify(partnerArchiveService, never()).allowsIdentityEdit(SUPPLIER_ID_1);

        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:detail", "partner:supplier:update",
                "partner:supplier:attachmentList", "partner:supplier:attachmentQuery", "partner:supplier:attachmentUpdate",
                "partner:supplier:payTypeQuery", "partner:supplier:payTypeUpdate"), grants);
        var linked = service.queryDetail(SUPPLIER_ID_1);
        assertNull(linked.getAdmitted());
        assertNull(linked.getCodeWritable());
        assertEquals(Boolean.TRUE, linked.getBasicWritable());
        assertEquals(Boolean.FALSE, linked.getSupplierTypeWritable());
        assertEquals(Boolean.TRUE, linked.getPayTypeWritable());
        assertEquals(Boolean.FALSE, linked.getAttachmentWritable());
        assertEquals(Boolean.TRUE, service.queryDetail(SUPPLIER_ID_1).getSupplierTypeWritable());

        extension.setCheckState(1);
        extension.setFilesState(0);
        var checked = service.queryDetail(SUPPLIER_ID_1);
        assertEquals(Boolean.FALSE, checked.getBasicWritable());
        assertEquals(Boolean.FALSE, checked.getSupplierTypeWritable());
        assertEquals(Boolean.FALSE, checked.getPayTypeWritable());
        assertEquals(Boolean.TRUE, checked.getAttachmentWritable());
        verify(partnerArchiveService, times(2)).allowsIdentityEdit(SUPPLIER_ID_1);
        var mapper = new ObjectMapper().registerModule(FieldAccess.jacksonModule(() -> fieldAccess));
        var output = mapper.valueToTree(checked);
        assertFalse(output.has("checkState"));
        assertFalse(output.has("filesState"));
        assertFalse(output.has("admitted"));
        assertFalse(output.has("codeWritable"));
        assertFalse(output.path("supplierTypeWritable").asBoolean(true));
        assertTrue(output.path("attachmentWritable").asBoolean(false));
    }

    /**
     * 验证审核专项缺陷修复：详情双重扩展冲突、导入预检与锁内重验、附件名 160 上限、表头筛调序拦截及 update 不设主键。
     *
     * <p>执行流程：步骤一 -> 验证 queryDetail 遭遇双重身份扩展冲突直接拒绝 ->
     * 步骤二 -> 验证导入预检（create/update/2-3级 parentId）与锁内重验（批内重码与权限） ->
     * 步骤三 -> 验证附件名 161 字符拒绝、changeOrder 拦截 headerFilters 的 supplierType/supplierCategory ->
     * 步骤四 -> 验证 persistExtensionDiff 的 update(entity, wrapper) 实体不携带主键。</p>
     */
    @Test
    void auditFixesEnforceSingleExtensionImportGuardsLengthAndUpdateContract() {
        // 1. queryDetail 拒绝双重扩展冲突
        PartnerArchiveEntity archive = makeArchive(SUPPLIER_ID_1, "PS001", "华盛面料", 1, 2);
        PartnerSupplierEntity ext = makeExtension(SUPPLIER_ID_1, 10, 0, 0, 0);
        when(partnerArchiveService.getOne(any(Wrapper.class), eq(false))).thenReturn(archive);
        when(partnerSupplierDao.selectById(SUPPLIER_ID_1)).thenReturn(ext);
        doThrow(new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "双重扩展冲突"))
                .when(partnerArchiveService).assertSingleExtension(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1);
        BusinessException dualEx = assertThrows(BusinessException.class, () -> service.queryDetail(SUPPLIER_ID_1));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, dualEx.getErrorCode());

        // 2. changeOrder 拦截 headerFilters 中传入 supplierType 或 supplierCategory
        PartnerSupplierActionDTO headerTypeOrder = buildOrderAction(
                targetOf(SUPPLIER_ID_2, 2, 1), targetOf(SUPPLIER_ID_1, 2, 1), PartnerSupplierEnum.DIRECTION_UP);
        PageParam.HeaderFilter typeFilter = new PageParam.HeaderFilter();
        typeFilter.setField("supplierType");
        typeFilter.setValue("面料");
        headerTypeOrder.getQuery().setHeaderFilters(List.of(typeFilter));
        assertThrows(BusinessException.class, () -> service.changeOrder(headerTypeOrder));

        PartnerSupplierActionDTO headerCatOrder = buildOrderAction(
                targetOf(SUPPLIER_ID_2, 2, 1), targetOf(SUPPLIER_ID_1, 2, 1), PartnerSupplierEnum.DIRECTION_UP);
        PageParam.HeaderFilter catFilter = new PageParam.HeaderFilter();
        catFilter.setField("supplierCategory");
        catFilter.setValue("A");
        headerCatOrder.getQuery().setHeaderFilters(List.of(catFilter));
        assertThrows(BusinessException.class, () -> service.changeOrder(headerCatOrder));

        // 3. 附件名称超过 160 字符拒绝，恰好 160 字符放行
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, 2)).thenReturn(archive);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(ext);
        when(partnerSupplierAttachmentDao.selectList(any(Wrapper.class))).thenReturn(List.of());
        when(partnerSupplierAttachmentDao.insert(any(PartnerAttachmentEntity.class))).thenReturn(1);

        PartnerSupplierAttachmentAddDTO.Row overRow = new PartnerSupplierAttachmentAddDTO.Row();
        overRow.setName("a".repeat(161));
        PartnerSupplierAttachmentAddDTO attReq = new PartnerSupplierAttachmentAddDTO();
        attReq.setArchiveId(SUPPLIER_ID_1);
        attReq.setVersion(2);
        attReq.setExtensionVersion(1);
        attReq.setRows(List.of(overRow));
        assertThrows(BusinessException.class, () -> service.createAttachments(attReq));

        overRow.setName("a".repeat(160));
        service.createAttachments(attReq);
        verify(partnerSupplierAttachmentDao).insert(any(PartnerAttachmentEntity.class));

        // 4. saveImported 锁内拒绝批内重复编码
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.SUPPLIER)).thenReturn(List.of());
        PartnerSupplierImportDTO dup1 = new PartnerSupplierImportDTO();
        dup1.setSupplierType("面料");
        dup1.setName("供应商甲");
        dup1.setCode("PS-DUP-01");
        PartnerSupplierImportDTO dup2 = new PartnerSupplierImportDTO();
        dup2.setSupplierType("面料");
        dup2.setName("供应商乙");
        dup2.setCode("PS-DUP-01");
        when(partnerArchiveService.create(any(PartnerArchiveEntity.class), anyList())).thenReturn(SUPPLIER_ID_1);
        when(partnerSupplierDao.insert(any(PartnerSupplierEntity.class))).thenReturn(1);
        assertThrows(BusinessException.class, () -> service.saveImported(List.of(dup1, dup2)));

        // 5. PartnerSupplierImporter：新增缺 create 权拒绝；更新缺 update 权拒绝；补建 2/3 级缺 parentId 权拒绝
        when(partnerArchiveService.list(any(Wrapper.class))).thenReturn(List.of());
        when(partnerSupplierDao.selectList(any(Wrapper.class))).thenReturn(List.of());
        when(partnerCategoryService.list(any(Wrapper.class))).thenReturn(List.of());

        ExcelImportRowDTO<PartnerSupplierImportDTO> newRowWrapper = new ExcelImportRowDTO<>();
        newRowWrapper.setRowNumber(2);
        newRowWrapper.setData(dup1);
        ExcelImportRequestDTO<PartnerSupplierImportDTO> impReq = new ExcelImportRequestDTO<>();
        impReq.setRows(List.of(newRowWrapper));

        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:import"), List.of(
                grant("partnerSupplier", "supplierType", true, true),
                grant("partnerSupplier", "name", true, true),
                grant("partnerSupplier", "code", true, true)
        ));
        assertThrows(BusinessException.class, () -> supplierImporter.importRows(impReq));

        // 已有编码走更新：缺 partner:supplier:update 拒绝
        when(partnerArchiveService.list(any(Wrapper.class))).thenReturn(List.of(archive));
        when(partnerSupplierDao.selectList(any(Wrapper.class))).thenReturn(List.of(ext));
        PartnerSupplierImportDTO updRow = new PartnerSupplierImportDTO();
        updRow.setSupplierType("面料");
        updRow.setName("华盛面料");
        updRow.setCode("PS001");
        newRowWrapper.setData(updRow);
        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:import", "partner:supplier:create"), List.of(
                grant("partnerSupplier", "supplierType", true, true),
                grant("partnerSupplier", "name", true, true),
                grant("partnerSupplier", "code", true, true)
        ));
        assertThrows(BusinessException.class, () -> supplierImporter.importRows(impReq));

        // 补建 2/3 级分类缺少 partnerSupplierCategory.parentId 修改权拒绝
        PartnerSupplierImportDTO pathRow = new PartnerSupplierImportDTO();
        pathRow.setSupplierType("面料");
        pathRow.setName("华盛面料");
        pathRow.setCode("PS001");
        pathRow.setFirstCategoryName("一级新类");
        pathRow.setSecondCategoryName("二级新类");
        pathRow.setThirdCategoryName("三级新类");
        newRowWrapper.setData(pathRow);
        setCurrentUser(OPERATOR_ID, false,
                List.of("partner:supplier:import", "partner:supplier:update", "partner:supplierCategory:create"),
                List.of(
                        grant("partnerSupplier", "supplierType", true, true),
                        grant("partnerSupplier", "name", true, true),
                        grant("partnerSupplier", "code", true, true),
                        grant("partnerSupplier", "categoryIds", true, true),
                        grant("partnerSupplierCategory", "code", true, true),
                        grant("partnerSupplierCategory", "name", true, true),
                        grant("partnerSupplierCategory", "parentId", true, false)
                ));
        assertThrows(BusinessException.class, () -> supplierImporter.importRows(impReq));

        // 6. saveTranslations 锁内缺少 rename 或译名字段修改权拒绝；有全权更新时 update(entity, wrapper) 实体不设主键
        when(partnerArchiveService.queryConfiguration(PartnerArchiveEnum.SUPPLIER, false))
                .thenReturn(defaultConfig(false, true));
        PartnerTranslationImportDTO transRow = new PartnerTranslationImportDTO();
        transRow.setCode("PS001");
        transRow.setName("华盛面料");
        transRow.setNameEn("Huasheng Textile");
        when(partnerArchiveService.list(any(Wrapper.class))).thenReturn(List.of(archive));
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID_1, null)).thenReturn(archive);
        when(partnerSupplierDao.lockExtension(SUPPLIER_ID_1)).thenReturn(ext);

        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:translationImport", "partner:supplier:update"), List.of(
                grant("partnerSupplier", "nameEn", true, true)
        ));
        assertThrows(BusinessException.class, () -> service.saveTranslations(List.of(transRow)));

        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        when(partnerSupplierDao.update(any(PartnerSupplierEntity.class), any(Wrapper.class))).thenReturn(1);
        service.saveTranslations(List.of(transRow));
        ArgumentCaptor<PartnerSupplierEntity> updateEntityCaptor = ArgumentCaptor.forClass(PartnerSupplierEntity.class);
        verify(partnerSupplierDao).update(updateEntityCaptor.capture(), any(Wrapper.class));
        assertNull(updateEntityCaptor.getValue().getId(), "update(entity, wrapper) 实体严禁设置主键");
    }

    private void stubEnabledPayTypeDict() {
        DictEntity dict = new DictEntity();
        dict.setId(500L);
        dict.setDictCode(PartnerSupplierService.DICT_PAY_TYPE);
        dict.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        dict.setDisabledFlag(false);
        when(dictDao.selectByCode(PartnerSupplierService.DICT_PAY_TYPE)).thenReturn(dict);

        DictDataVO item1 = new DictDataVO();
        item1.setId(DICT_PAY_TYPE_M30_ID);
        item1.setDataLabel("月结30天");
        item1.setDataValue("M30");
        item1.setDisabledFlag(false);
        when(dictDataDao.queryByDictId(500L)).thenReturn(List.of(item1));
    }

    private static PartnerConfigurationVO defaultConfig(boolean allowDuplicateName, boolean useIntl) {
        PartnerConfigurationVO vo = new PartnerConfigurationVO();
        vo.setAutoCodeEnabled(true);
        vo.setAllowDuplicateName(allowDuplicateName);
        vo.setUseIntl(useIntl);
        vo.setCertificateEnabled(false);
        vo.setImportEnabled(true);
        vo.setTranslationImportEnabled(useIntl);
        return vo;
    }

    private static PartnerArchiveEntity makeArchive(Long id,
                                                    String code,
                                                    String name,
                                                    Integer status,
                                                    Integer version) {
        PartnerArchiveEntity entity = new PartnerArchiveEntity();
        entity.setId(id);
        entity.setArchiveType(PartnerArchiveEnum.SUPPLIER.getValue());
        entity.setCode(code);
        entity.setName(name);
        entity.setShortName(name);
        entity.setStatus(status);
        entity.setVersion(version);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        entity.setOtherContacts(List.of());
        entity.setPcRoleIds(List.of());
        return entity;
    }

    private static PartnerSupplierEntity makeExtension(Long id,
                                                       Integer sortOrder,
                                                       Integer checkState,
                                                       Integer financeState,
                                                       Integer filesState) {
        PartnerSupplierEntity entity = new PartnerSupplierEntity();
        entity.setId(id);
        entity.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC);
        entity.setSortOrder(sortOrder);
        entity.setCheckState(checkState);
        entity.setFinanceState(financeState);
        entity.setFilesState(filesState);
        entity.setVersion(1);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return entity;
    }

    private static PartnerSupplierVO makeVo(Long id, String code, String name, Integer sortOrder) {
        PartnerSupplierVO vo = new PartnerSupplierVO();
        vo.setId(id);
        vo.setVersion(2);
        vo.setExtensionVersion(1);
        vo.setArchiveType(PartnerArchiveEnum.SUPPLIER.getValue());
        vo.setCode(code);
        vo.setName(name);
        vo.setSupplierType(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC);
        vo.setSortOrder(sortOrder);
        vo.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        vo.setCheckState(PartnerSupplierEnum.AUDIT_UNCHECKED);
        vo.setFinanceState(PartnerSupplierEnum.AUDIT_UNCHECKED);
        vo.setFilesState(PartnerSupplierEnum.AUDIT_UNCHECKED);
        return vo;
    }

    private static PartnerSupplierActionDTO.Target targetOf(Long id, Integer version, Integer extVersion) {
        PartnerSupplierActionDTO.Target target = new PartnerSupplierActionDTO.Target();
        target.setId(id);
        target.setVersion(version);
        target.setExtensionVersion(extVersion);
        return target;
    }

    private static PartnerSupplierActionDTO approvalAction(Long id, Integer version, Integer extVersion, boolean approved) {
        PartnerSupplierActionDTO action = new PartnerSupplierActionDTO();
        action.setTargets(List.of(targetOf(id, version, extVersion)));
        action.setApproved(approved);
        return action;
    }

    private static PartnerSupplierActionDTO buildOrderAction(PartnerSupplierActionDTO.Target current,
                                                             PartnerSupplierActionDTO.Target adjacent,
                                                             String direction) {
        PartnerSupplierActionDTO action = new PartnerSupplierActionDTO();
        action.setId(current.getId());
        action.setVersion(current.getVersion());
        action.setExtensionVersion(current.getExtensionVersion());
        action.setAdjacentId(adjacent.getId());
        action.setAdjacentVersion(adjacent.getVersion());
        action.setAdjacentExtensionVersion(adjacent.getExtensionVersion());
        action.setDirection(direction);
        action.setQuery(defaultPageQuery());
        return action;
    }

    private static PartnerSupplierQueryDTO defaultPageQuery() {
        PartnerSupplierQueryDTO query = new PartnerSupplierQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(10L);
        return query;
    }

    private static void assertGetEndpoint(String methodName, String expectedPath, String expectedPerm) {
        Method method = findMethod(methodName);
        GetMapping mapping = method.getAnnotation(GetMapping.class);
        assertNotNull(mapping, methodName + " 必须标注 @GetMapping");
        assertArrayEquals(new String[]{expectedPath}, mapping.value());
        SaCheckPermission perm = method.getAnnotation(SaCheckPermission.class);
        assertNotNull(perm, methodName + " 必须标注 @SaCheckPermission");
        assertArrayEquals(new String[]{expectedPerm}, perm.value());
    }

    private static void assertPostExportEndpoint(String methodName, String expectedPath, String expectedPerm) {
        Method method = findMethod(methodName);
        PostMapping mapping = method.getAnnotation(PostMapping.class);
        assertNotNull(mapping, methodName + " 必须标注 @PostMapping");
        assertArrayEquals(new String[]{expectedPath}, mapping.value());
        SaCheckPermission perm = method.getAnnotation(SaCheckPermission.class);
        assertNotNull(perm, methodName + " 必须标注 @SaCheckPermission");
        assertArrayEquals(new String[]{expectedPerm}, perm.value());
    }

    private static void assertWriteEndpoint(String methodName,
                                            Class<?> mappingAnnotation,
                                            String expectedPath,
                                            String[] expectedPerms,
                                            SaMode expectedMode) {
        Method method = findMethod(methodName);
        String[] paths;
        if (mappingAnnotation == PostMapping.class) {
            paths = method.getAnnotation(PostMapping.class).value();
        } else if (mappingAnnotation == PutMapping.class) {
            paths = method.getAnnotation(PutMapping.class).value();
        } else if (mappingAnnotation == DeleteMapping.class) {
            paths = method.getAnnotation(DeleteMapping.class).value();
        } else {
            throw new IllegalArgumentException("不支持的映射注解: " + mappingAnnotation);
        }
        String[] expected = expectedPath.isEmpty() ? new String[]{} : new String[]{expectedPath};
        assertArrayEquals(expected, paths, methodName + " 路径不匹配");
        SaCheckPermission perm = method.getAnnotation(SaCheckPermission.class);
        assertNotNull(perm, methodName + " 必须标注 @SaCheckPermission");
        assertEquals(expectedMode, perm.mode());
        assertArrayEquals(expectedPerms, perm.value());
        assertNotNull(method.getAnnotation(RepeatSubmit.class), methodName + " 必须标注 @RepeatSubmit");
    }

    private static Method findMethod(String name) {
        return Arrays.stream(PartnerSupplierController.class.getDeclaredMethods())
                .filter(m -> m.getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("未找到控制器方法: " + name));
    }

    private static void setCurrentUser(long userId,
                                       boolean administratorFlag,
                                       List<String> permissions,
                                       List<UserPermission.FieldGrant> grants) {
        RequestUtil.setRequestUser(new StubRequestUser(userId, administratorFlag));
        UserPermission userPermission = new UserPermission();
        userPermission.setPermissionList(permissions);
        userPermission.setFieldPermissions(grants);
        RequestUtil.setPermissionSource(() -> userPermission);
    }

    private static UserPermission.FieldGrant grant(String resource, String field, boolean canView, boolean canEdit) {
        UserPermission.FieldGrant item = new UserPermission.FieldGrant();
        item.setResourceCode(resource);
        item.setFieldCode(field);
        item.setCanView(canView);
        item.setCanEdit(canEdit);
        return item;
    }

    private static String normalizeSql(String sql) {
        return Arrays.stream(sql.trim().split("\\s+")).reduce((left, right) -> left + " " + right).orElse("");
    }

    /** 测试用认证用户替身。 */
    private record StubRequestUser(Long id, Boolean administratorFlag) implements RequestUser {

        @Override
        public Long getId() {
            return id;
        }

        @Override
        public String getUserName() {
            return "测试审核员";
        }

        @Override
        public UserTypeEnum getUserType() {
            return UserTypeEnum.ADMIN_USER;
        }

        @Override
        public String getIp() {
            return "127.0.0.1";
        }

        @Override
        public String getUserAgent() {
            return "JUnit";
        }

        @Override
        public Boolean getAdministratorFlag() {
            return administratorFlag;
        }
    }

    /** 测试字段权限注册：员工姓名跨资源来源定义。 */
    @Data
    @FieldResource(value = "systemUser", name = "用户管理", purpose = FieldResource.Purpose.OUTPUT)
    static class TestUserFieldsVO {

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "姓名", editable = true)
        private String realName;
    }

    /** 测试字段权限注册：供应商分类树字段定义（供导入补建路径权校验）。 */
    @Data
    @FieldResource(value = "partnerSupplierCategory", name = "供应商分类", purpose = FieldResource.Purpose.OUTPUT)
    static class TestSupplierCategoryFieldsVO {

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类编码", editable = true)
        private String code;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类名称", editable = true)
        private String name;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级分类", editable = true)
        private Long parentId;
    }
}
