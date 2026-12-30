package com.diluxue.diplus.boot.module.business.partner.factory;

import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerBasicReferences;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.serializer.LongJsonSerializer;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldRequestAdvice;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.enumeration.ExcelImportStatusEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.node.service.ApsNodeService;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerArchiveVO;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.bo.PartnerContactBO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.service.impl.PartnerArchiveSnapshotProvider;
import com.diluxue.diplus.boot.module.business.partner.category.dao.PartnerCategoryDao;
import com.diluxue.diplus.boot.module.business.partner.category.domain.entity.PartnerCategoryEntity;
import com.diluxue.diplus.boot.module.business.partner.category.service.PartnerCategoryService;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import com.diluxue.diplus.boot.module.business.partner.factory.controller.admin.PartnerFactoryController;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryDao;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryLineDao;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryTypeDao;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryActionDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryExportDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryImportDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryLineAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryLineUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.query.PartnerFactoryQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryLineEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryTypeEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryExcelVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryLineVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryVO;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryImporter;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryService;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryTypeService;
import com.diluxue.diplus.boot.module.business.partner.factory.service.impl.PartnerFactoryServiceImpl;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceVO;
import com.diluxue.diplus.boot.module.business.schedule.dao.ScheduleCapacityDao;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 加工厂档案与生产线核心业务、字段权限、20 列 Excel 导入、当前页导出、XML SQL 及接口契约单元测试。
 *
 * @author lzl
 * @since 2026/12/23
 */
class PartnerFactoryTest {

    /** 加工厂测试主键一（超过 JS 安全整数边界，核对长整型字符串契约）。 */
    private static final long FACTORY_ID_1 = 1933058779095905001L;

    /** 加工厂测试主键二。 */
    private static final long FACTORY_ID_2 = 1933058779095905002L;

    /** 测试加工类型字典项主键一。 */
    private static final long TYPE_ID_1 = 2933058779095906001L;

    /** 测试加工类型字典项主键二。 */
    private static final long TYPE_ID_2 = 2933058779095906002L;

    /** 测试加工厂分类主键一。 */
    private static final long CATEGORY_ID_1 = 3933058779095907001L;

    /** 测试生产线主键一。 */
    private static final long LINE_ID_1 = 4933058779095908001L;

    /** 测试生产线主键二。 */
    private static final long LINE_ID_2 = 4933058779095908002L;

    /** 测试字典目录主键：加工类型。 */
    private static final long DICT_ID_FACTORY_TYPE = 5001L;

    /** 测试字典目录主键：发票类型。 */
    private static final long DICT_ID_INVOICE_TYPE = 5002L;

    /** 测试字典项主键：增值税专票。 */
    private static final long INVOICE_TYPE_ID_1 = 5101L;

    /** 当前测试操作人用户主键。 */
    private static final long OPERATOR_ID = 1001L;

    /** 共享 Jakarta Validator 工厂，所有测试结束后关闭。 */
    private static ValidatorFactory validatorFactory;

    /** 共享 Jakarta Validator 实例。 */
    private static Validator validator;

    /** 模拟共用往来单位档案服务。 */
    private PartnerArchiveService partnerArchiveService;

    /** 模拟主档 DAO。 */
    private PartnerArchiveDao partnerArchiveDao;

    /** 模拟分类服务。 */
    private PartnerCategoryService partnerCategoryService;

    /** 模拟分类 DAO。 */
    private PartnerCategoryDao partnerCategoryDao;

    /** 模拟加工类型服务。 */
    private PartnerFactoryTypeService partnerFactoryTypeService;

    /** 模拟加工厂加工类型关系 DAO。 */
    private PartnerFactoryTypeDao partnerFactoryTypeDao;

    /** 模拟加工厂扩展 DAO。 */
    private PartnerFactoryDao partnerFactoryDao;

    /** 模拟加工厂生产线 DAO。 */
    private PartnerFactoryLineDao partnerFactoryLineDao;

    /** 模拟已设产能但尚未排产的生产线引用。 */
    private ScheduleCapacityDao scheduleCapacityDao;

    /** 模拟字典目录 DAO。 */
    private DictDao dictDao;

    /** 模拟字典项 DAO。 */
    private DictDataDao dictDataDao;

    /** 模拟角色 DAO。 */
    private RoleDao roleDao;

    /** 模拟文件 DAO。 */
    private FileDao fileDao;

    /** 模拟用户 DAO。 */
    private UserDao userDao;

    /** 模拟客户档案跨模块服务。 */
    private CustomerArchiveService customerArchiveService;

    /** 模拟外发工序 DAO，用于 B06 加工厂外发工序有序多选读写与权限测试。 */
    private ProcessOutsourceDao processOutsourceDao;

    /** 模拟生产节点服务，用于 T3B 加工厂生产节点范围过滤与反查测试。 */
    private ApsNodeService apsNodeService;

    /** 模拟生产节点 DAO，用于 T3B 写事务悲观锁校验测试。 */
    private ApsNodeDao apsNodeDao;

    /** 模拟雪花主键生成器，用于批量写入加工厂节点关联行测试。 */
    private SnowflakeIdGenerator snowflakeIdGenerator;

    /** 真实构造的加工厂与生产线字段权限注册表。 */
    private FieldAccess fieldAccess;

    /** 被测加工厂档案与生产线业务服务实现。 */
    private PartnerFactoryServiceImpl factoryService;

    /**
     * 初始化 MyBatis-Plus 实体元数据与 Jakarta 参数校验器。
     *
     * <p>执行流程：步骤一 -> 注册主档、加工厂扩展、加工类型关系、生产线与字典实体元数据 ->
     * 步骤二 -> 构建共享 Jakarta Validator 实例。</p>
     */
    @BeforeAll
    static void initMeta() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "partner-factory-test");
        TableInfoHelper.initTableInfo(assistant, PartnerArchiveEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerFactoryEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerFactoryTypeEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerFactoryLineEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerCategoryEntity.class);
        TableInfoHelper.initTableInfo(assistant, DictEntity.class);
        TableInfoHelper.initTableInfo(assistant, DictDataEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProcessOutsourceEntity.class);

        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    /**
     * 释放测试共享的校验器工厂资源。
     *
     * <p>执行流程：步骤一 -> 关闭非空的 ValidatorFactory。</p>
     */
    @AfterAll
    static void destroyMeta() {
        if (validatorFactory != null) {
            validatorFactory.close();
        }
    }

    /**
     * 为每个测试用例初始化模拟依赖、真实字段权限注册表与被测服务。
     *
     * <p>执行流程：步骤一 -> 创建全部 DAO 与依赖服务替身 ->
     * 步骤二 -> 构造包含加工厂与生产线全部受控模型的真实 FieldAccess ->
     * 步骤三 -> 实例化 PartnerFactoryServiceImpl 并注入父类 baseMapper 与默认管理员上下文。</p>
     */
    @BeforeEach
    void setUp() {
        partnerArchiveService = mock(PartnerArchiveService.class);
        partnerArchiveDao = mock(PartnerArchiveDao.class);
        partnerCategoryService = mock(PartnerCategoryService.class);
        partnerCategoryDao = mock(PartnerCategoryDao.class);
        partnerFactoryTypeService = mock(PartnerFactoryTypeService.class);
        partnerFactoryTypeDao = mock(PartnerFactoryTypeDao.class);
        partnerFactoryDao = mock(PartnerFactoryDao.class);
        partnerFactoryLineDao = mock(PartnerFactoryLineDao.class);
        // 单独控制当日产能设置的引用结果。
        scheduleCapacityDao = mock(ScheduleCapacityDao.class);
        dictDao = mock(DictDao.class);
        dictDataDao = mock(DictDataDao.class);
        roleDao = mock(RoleDao.class);
        fileDao = mock(FileDao.class);
        userDao = mock(UserDao.class);
        customerArchiveService = mock(CustomerArchiveService.class);
        processOutsourceDao = mock(ProcessOutsourceDao.class);
        apsNodeService = mock(ApsNodeService.class);
        apsNodeDao = mock(ApsNodeDao.class);
        snowflakeIdGenerator = mock(SnowflakeIdGenerator.class);
        // 递增雪花主键模拟序列，用于批量写入生产节点关联行断言
        AtomicLong snowSeq = new AtomicLong(8933058779095900001L);
        when(snowflakeIdGenerator.nextLongId()).thenAnswer(inv -> snowSeq.getAndIncrement());
        // Mockito 对装箱 Long 默认返回 0L 而非 null，显式对齐未命中同码同名客户时返回 null 的真实契约
        when(customerArchiveService.findActiveIdByCodeAndName(anyString(), anyString())).thenReturn(null);
        when(customerArchiveService.findActiveIdByCodeAndNameCurrentRead(anyString(), anyString())).thenReturn(null);

        fieldAccess = new FieldAccess(
                UserVO.class,
                CustomerArchiveVO.class,
                StubProcessGroupVO.class,
                StubProcessOperationVO.class,
                StubMaterialCategoryVO.class,
                ProcessOutsourceVO.class,
                ApsNodeVO.class,
                ProfileVO.class,
                PartnerFactoryVO.class,
                PartnerFactoryVO.CreateFields.class,
                PartnerFactoryAddDTO.class,
                PartnerFactoryUpdateDTO.class,
                PartnerFactoryExcelVO.class,
                PartnerFactoryLineVO.class,
                PartnerFactoryLineAddDTO.class,
                PartnerFactoryLineUpdateDTO.class
        );

        factoryService = new PartnerFactoryServiceImpl(
                partnerArchiveService,
                partnerArchiveDao,
                partnerCategoryService,
                partnerCategoryDao,
                partnerFactoryTypeService,
                partnerFactoryTypeDao,
                partnerFactoryLineDao,
                scheduleCapacityDao,
                dictDao,
                dictDataDao,
                roleDao,
                fileDao,
                fieldAccess,
                customerArchiveService,
                processOutsourceDao,
                apsNodeService,
                apsNodeDao,
                snowflakeIdGenerator,
                org.mockito.Mockito.mock(com.diluxue.diplus.boot.module.system.user.service.UserService.class));
        ReflectionTestUtils.setField(factoryService, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(factoryService, "basicReferences", org.mockito.Mockito.mock(PartnerBasicReferences.class));
        ReflectionTestUtils.setField(factoryService, "baseMapper", partnerFactoryDao);
        ReflectionTestUtils.setField(factoryService, "entityClass", PartnerFactoryEntity.class);
        ReflectionTestUtils.setField(factoryService, "mapperClass", PartnerFactoryDao.class);

        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
    }

    /**
     * 清理当前线程的用户与权限上下文。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove() 清理线程局部变量。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证加工厂与生产线全部受控模型注册、其他联系人 6 锚点定义、序列化裁剪及 FieldRequestAdvice 过滤。
     *
     * <p>执行流程：步骤一 -> 核对 FieldAccess 已登记 partnerFactory、partnerFactoryLine 与 6 个联系人锚点 ->
     * 步骤二 -> 切换为部分查看权账号序列化 PartnerFactoryVO，验证授权字段保留、无权字段省略、长整型转字符串 ->
     * 步骤三 -> 验证 FieldRequestAdvice 对无修改权更新字段抛 30005、且放行 PLAIN 的 otherContacts 由服务层逐项鉴权。</p>
     */
    @Test
    void fieldAccessRegistrationSerializationAndRequestAdviceContract() throws Exception {
        assertNotNull(fieldAccess.definition("partnerFactory", "code"));
        assertTrue(fieldAccess.definition("partnerFactory", "code").editable());
        assertNotNull(fieldAccess.definition("partnerFactory", "nodeIds"));
        assertTrue(fieldAccess.definition("partnerFactory", "nodeIds").editable());
        assertNotNull(fieldAccess.definition("partnerFactory", "otherContactSlot"));
        assertNotNull(fieldAccess.definition("partnerFactory", "otherContactName"));
        assertNotNull(fieldAccess.definition("partnerFactory", "otherContactPhone"));
        assertNotNull(fieldAccess.definition("partnerFactory", "otherContactEmail"));
        assertNotNull(fieldAccess.definition("partnerFactory", "otherContactPosition"));
        assertNotNull(fieldAccess.definition("partnerFactory", "otherContactRemark"));
        assertFalse(fieldAccess.definition("partnerFactory", "createTime").editable());
        assertNotNull(fieldAccess.definition("partnerFactoryLine", "factoryPremises"));
        assertTrue(fieldAccess.definition("partnerFactoryLine", "averageEfficiency").editable());

        // 普通用户仅被授予 code 与 name 查看权，无 taxNumber、bankAccount1 查看权
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:query"), List.of(
                grant("partnerFactory", "code", true, false),
                grant("partnerFactory", "name", true, false)
        ));

        ObjectMapper mapper = new ObjectMapper();
        SimpleModule longModule = new SimpleModule();
        longModule.addSerializer(Long.class, LongJsonSerializer.INSTANCE);
        mapper.registerModule(longModule);
        mapper.registerModule(FieldAccess.jacksonModule(() -> fieldAccess));

        PartnerFactoryVO vo = new PartnerFactoryVO();
        vo.setId(FACTORY_ID_1);
        vo.setVersion(3);
        vo.setExtensionVersion(2);
        vo.setCode("PF2612230001");
        vo.setName("顺德制衣厂");
        // 即使装配结果含准入信息，未授权 srmProfile.admitted 仍应在响应中裁剪。
        vo.setAdmitted(true);
        vo.setTaxNumber("91440606MA000001");
        vo.setBankAccount1("6222021000000001");

        JsonNode tree = mapper.readTree(mapper.writeValueAsString(vo));
        assertEquals(String.valueOf(FACTORY_ID_1), tree.get("id").asText());
        assertEquals("PF2612230001", tree.get("code").asText());
        assertEquals("顺德制衣厂", tree.get("name").asText());
        assertFalse(tree.has("admitted"));
        assertFalse(tree.has("taxNumber"));
        assertFalse(tree.has("bankAccount1"));
        assertFalse(tree.has("otherContactSlotPerm"));

        // 验证 FieldRequestAdvice：更新入口无 address 修改权却提交 address 时自动剥离无权字段、保留有权字段
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:update"), List.of(
                grant("partnerFactory", "name", true, true)
        ));
        FieldRequestAdvice advice = new FieldRequestAdvice(fieldAccess, mapper);
        Method updateMethod = PartnerFactoryController.class.getMethod("update", PartnerFactoryUpdateDTO.class);
        MethodParameter updateParam = new MethodParameter(updateMethod, 0);
        String mixedUpdateJson = "{\"id\":\"" + FACTORY_ID_1 + "\",\"version\":1,\"extensionVersion\":1,\"name\":\"新名\",\"address\":\"越权地址\"}";
        HttpInputMessage filteredUpdate = advice.beforeBodyRead(
                new SimpleHttpInputMessage(mixedUpdateJson),
                updateParam,
                PartnerFactoryUpdateDTO.class,
                MappingJackson2HttpMessageConverter.class);
        JsonNode filteredTree = mapper.readTree(filteredUpdate.getBody());
        assertEquals("新名", filteredTree.get("name").asText());
        assertFalse(filteredTree.has("address"));

        // 验证新增入口缺必填字段（email）修改权直接抛 30005
        Method createMethod = PartnerFactoryController.class.getMethod("create", PartnerFactoryAddDTO.class);
        MethodParameter createParam = new MethodParameter(createMethod, 0);
        String createJson = "{\"name\":\"工厂\",\"shortName\":\"厂\",\"email\":\"a@b.com\",\"contactName\":\"张\",\"contactPhone\":\"138\",\"address\":\"地址\"}";
        BusinessException noCreateFieldEx = assertThrows(BusinessException.class, () -> advice.beforeBodyRead(
                new SimpleHttpInputMessage(createJson),
                createParam,
                PartnerFactoryAddDTO.class,
                MappingJackson2HttpMessageConverter.class));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), noCreateFieldEx.getErrorCode().getCode());

        // 放行 PLAIN 的 otherContacts，确保仅具子属性修改权时不会在入口被误拦截
        String contactsJson = "{\"id\":\"" + FACTORY_ID_1 + "\",\"version\":1,\"extensionVersion\":1,\"otherContacts\":[{\"phone\":\"13800138000\"}]}";
        HttpInputMessage filtered = advice.beforeBodyRead(
                new SimpleHttpInputMessage(contactsJson),
                updateParam,
                PartnerFactoryUpdateDTO.class,
                MappingJackson2HttpMessageConverter.class);
        assertNotNull(filtered);

        // 验证编辑差异字段 addedNodeIds 与 removedNodeIds 均映射 partnerFactory.nodeIds：
        // 无权时自动剥离不阻断其他合法字段，有权时允许同一请求同时携带两者
        String unauthorizedNodeDeltaJson = "{\"id\":\"" + FACTORY_ID_1
                + "\",\"version\":1,\"extensionVersion\":1,\"name\":\"合法改名\",\"addedNodeIds\":[\"9001\"],\"removedNodeIds\":[\"9002\"]}";
        HttpInputMessage strippedNodeDelta = advice.beforeBodyRead(
                new SimpleHttpInputMessage(unauthorizedNodeDeltaJson),
                updateParam,
                PartnerFactoryUpdateDTO.class,
                MappingJackson2HttpMessageConverter.class);
        JsonNode strippedTree = mapper.readTree(strippedNodeDelta.getBody());
        assertEquals("合法改名", strippedTree.get("name").asText());
        assertFalse(strippedTree.has("addedNodeIds"));
        assertFalse(strippedTree.has("removedNodeIds"));

        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:update"), List.of(
                grant("partnerFactory", "nodeIds", true, true)
        ));
        String authorizedNodeDeltaJson = "{\"id\":\"" + FACTORY_ID_1
                + "\",\"version\":1,\"extensionVersion\":1,\"addedNodeIds\":[\"9001\"],\"removedNodeIds\":[\"9002\"]}";
        HttpInputMessage keptNodeDelta = advice.beforeBodyRead(
                new SimpleHttpInputMessage(authorizedNodeDeltaJson),
                updateParam,
                PartnerFactoryUpdateDTO.class,
                MappingJackson2HttpMessageConverter.class);
        JsonNode keptTree = mapper.readTree(keptNodeDelta.getBody());
        assertEquals("9001", keptTree.get("addedNodeIds").get(0).asText());
        assertEquals("9002", keptTree.get("removedNodeIds").get(0).asText());
    }

    /**
     * 验证新增加工厂留空编码自动发号 PF、7 项必填校验、交接点仅允许手工选 2/4/7/8、效率边界及排产默认项。
     *
     * <p>执行流程：步骤一 -> 留空编码并传入交接点 7（洗水）、效率 2 与多选加工类型，验证自动发号、排产 7 项默认与有序落库 ->
     * 步骤二 -> 验证效率为 0 与 2.01 均被拒绝 ->
     * 步骤三 -> 验证手工新选历史交接点 1/3/5 被拒绝 ->
     * 步骤四 -> 验证缺少邮箱等表单 7 项标星必填字段被拒绝。</p>
     */
    @Test
    void createFactoryAutoCodeDefaultsEfficiencyAndHandoverPoint() {
        when(partnerArchiveService.generateCode(PartnerArchiveEnum.FACTORY)).thenReturn("PF2612230001");
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY)).thenReturn(Collections.emptyList());
        when(partnerArchiveService.mergeContacts(eq(PartnerArchiveEnum.FACTORY), any(), any(), eq(true)))
                .thenReturn(Collections.emptyList());
        when(partnerArchiveService.create(any(PartnerArchiveEntity.class), eq(List.of(CATEGORY_ID_1))))
                .thenReturn(FACTORY_ID_1);
        when(partnerFactoryTypeService.lockAndValidateTypeIds(List.of(TYPE_ID_2, TYPE_ID_1)))
                .thenReturn(List.of(TYPE_ID_2, TYPE_ID_1));
        when(partnerFactoryDao.insert(any(PartnerFactoryEntity.class))).thenReturn(1);
        when(partnerFactoryTypeDao.insert(any(PartnerFactoryTypeEntity.class))).thenReturn(1);

        PartnerFactoryAddDTO addDTO = buildValidCreateDTO();
        addDTO.setCode(null);
        addDTO.setHandoverPoint(PartnerFactoryEnum.HandoverPoint.WASHING.getValue());
        addDTO.setProduceEfficiency(new BigDecimal("2"));
        addDTO.setTypeIds(List.of(TYPE_ID_2, TYPE_ID_1));
        addDTO.setCategoryIds(List.of(CATEGORY_ID_1));

        Long createdId = factoryService.create(addDTO);
        assertEquals(FACTORY_ID_1, createdId);

        // 核对自动发号、名称范围锁与加工厂恒不重名查重
        verify(partnerArchiveService).lockIdentityRange(PartnerArchiveEnum.FACTORY);
        verify(partnerArchiveService).generateCode(PartnerArchiveEnum.FACTORY);
        verify(partnerArchiveService).validateUniqueNameAndShortName(anyList(), any(PartnerArchiveEntity.class), eq(false));
        verify(partnerFactoryTypeService).lockAndValidateTypeIds(List.of(TYPE_ID_2, TYPE_ID_1));
        verify(partnerArchiveService).create(any(PartnerArchiveEntity.class), eq(List.of(CATEGORY_ID_1)));

        // 核对加工厂扩展表：scheduleCount 保留 null、apsIdx=0、五项排产开关默认 0、交接点=7
        ArgumentCaptor<PartnerFactoryEntity> extCaptor = ArgumentCaptor.forClass(PartnerFactoryEntity.class);
        verify(partnerFactoryDao).insert(extCaptor.capture());
        PartnerFactoryEntity insertedExt = extCaptor.getValue();
        assertEquals(FACTORY_ID_1, insertedExt.getId());
        assertEquals(7, insertedExt.getHandoverPoint());
        assertNull(insertedExt.getScheduleCount());
        assertEquals(0, insertedExt.getApsIdx());
        assertEquals(0, insertedExt.getIsAutoAps());
        assertEquals(0, insertedExt.getSendRefuse());
        assertEquals(0, insertedExt.getReturnRefuse());
        assertEquals(0, insertedExt.getIsGroupSchedule());
        assertEquals(0, insertedExt.getIsFactorySchedule());

        // 核对加工类型关系按前端选择顺序落库（TYPE_ID_2 排 1，TYPE_ID_1 排 2）
        ArgumentCaptor<PartnerFactoryTypeEntity> typeCaptor = ArgumentCaptor.forClass(PartnerFactoryTypeEntity.class);
        verify(partnerFactoryTypeDao, times(2)).insert(typeCaptor.capture());
        List<PartnerFactoryTypeEntity> insertedTypes = typeCaptor.getAllValues();
        assertEquals(TYPE_ID_2, insertedTypes.get(0).getTypeId());
        assertEquals(1, insertedTypes.get(0).getSortOrder());
        assertEquals(TYPE_ID_1, insertedTypes.get(1).getTypeId());
        assertEquals(2, insertedTypes.get(1).getSortOrder());

        // 边界：效率 = 0 与 2.01 均必须拒绝
        PartnerFactoryAddDTO zeroEff = buildValidCreateDTO();
        zeroEff.setProduceEfficiency(BigDecimal.ZERO);
        BusinessException zeroEx = assertThrows(BusinessException.class, () -> factoryService.create(zeroEff));
        assertEquals(UserErrorCode.PARAM_ERROR.getCode(), zeroEx.getErrorCode().getCode());

        PartnerFactoryAddDTO overEff = buildValidCreateDTO();
        overEff.setProduceEfficiency(new BigDecimal("2.01"));
        BusinessException overEx = assertThrows(BusinessException.class, () -> factoryService.create(overEff));
        assertEquals(UserErrorCode.PARAM_ERROR.getCode(), overEx.getErrorCode().getCode());

        // 边界：手工新建禁止选择历史交接点 1（裁床）/ 3（车缝）/ 5（尾部）
        for (int legacyValue : List.of(1, 3, 5)) {
            PartnerFactoryAddDTO legacyDto = buildValidCreateDTO();
            legacyDto.setHandoverPoint(legacyValue);
            BusinessException legacyEx = assertThrows(BusinessException.class, () -> factoryService.create(legacyDto));
            assertEquals(UserErrorCode.PARAM_ERROR.getCode(), legacyEx.getErrorCode().getCode());
        }

        // 边界：表单 7 项必填缺失（如缺少档案邮箱）必须拒绝
        PartnerFactoryAddDTO missingEmail = buildValidCreateDTO();
        missingEmail.setEmail("   ");
        BusinessException emailEx = assertThrows(BusinessException.class, () -> factoryService.create(missingEmail));
        assertEquals(UserErrorCode.PARAM_ERROR.getCode(), emailEx.getErrorCode().getCode());
    }

    /**
     * 验证编辑加工厂的两级乐观锁、实际改名检验 rename 权、历史交接点保留与禁新选、及存量 NULL 排产开关不被改写。
     *
     * <p>执行流程：步骤一 -> 构造存量加工厂（历史交接点 1、isGroupSchedule 与 isFactorySchedule 均为 NULL） ->
     * 步骤二 -> 无 rename 权但修改名称时抛 30005；无 rename 权但仅改地址时允许保存且保持交接点 1 与两个 NULL 排产开关不变 ->
     * 步骤三 -> 试图将交接点从 2 改为历史值 3 时抛参数错误 ->
     * 步骤四 -> 扩展版本号不一致时直接抛 30038 并发冲突。</p>
     */
    @Test
    void updateFactoryRenamePermissionLegacyHandoverNullScheduleAndVersionConflict() {
        PartnerArchiveEntity existArchive = buildArchive(FACTORY_ID_1, "PF001", "老牌洗水厂", 1, 2);
        existArchive.setShortName("老牌洗水");
        PartnerFactoryEntity existExt = buildExtension(FACTORY_ID_1, 1, 3);
        existExt.setIsGroupSchedule(null);
        existExt.setIsFactorySchedule(null);

        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 2)).thenReturn(existArchive);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(existExt);
        when(partnerArchiveService.mergeContacts(eq(PartnerArchiveEnum.FACTORY), any(), isNull(), eq(false)))
                .thenReturn(Collections.emptyList());
        when(partnerFactoryDao.updateById(any(PartnerFactoryEntity.class))).thenReturn(1);

        // 场景一：普通用户仅有 update 权与名称/地址字段修改权，但没有 partner:factory:rename 权 -> 实际改名必须被 30005 拦截
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:update"), List.of(
                grant("partnerFactory", "name", true, true),
                grant("partnerFactory", "address", true, true)
        ));
        PartnerFactoryUpdateDTO renameAttempt = new PartnerFactoryUpdateDTO();
        renameAttempt.setId(FACTORY_ID_1);
        renameAttempt.setVersion(2);
        renameAttempt.setExtensionVersion(3);
        renameAttempt.setName("试图改名");
        RequestUtil.recordSubmittedProperties(renameAttempt, Set.of("name"));
        BusinessException renameEx = assertThrows(BusinessException.class, () -> factoryService.update(renameAttempt));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), renameEx.getErrorCode().getCode());

        // 场景二：仅改地址，未改名称与交接点，历史交接点 1 合法保留，且扩展表无变化不会误改存量 NULL 排产开关
        PartnerFactoryUpdateDTO addressOnly = new PartnerFactoryUpdateDTO();
        addressOnly.setId(FACTORY_ID_1);
        addressOnly.setVersion(2);
        addressOnly.setExtensionVersion(3);
        addressOnly.setAddress("广州市番禺区新地址");
        RequestUtil.recordSubmittedProperties(addressOnly, Set.of("address"));
        factoryService.update(addressOnly);

        ArgumentCaptor<PartnerArchiveEntity> archiveUpdateCaptor = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(partnerArchiveService).update(eq(existArchive), archiveUpdateCaptor.capture(), isNull());
        assertEquals("广州市番禺区新地址", archiveUpdateCaptor.getValue().getAddress());
        // 扩展表字段无任何变化，绝不误写扩展表，历史交接点 1 与存量 NULL 排产开关保持不变
        verify(partnerFactoryDao, never()).update(any(), any());
        assertEquals(1, existExt.getHandoverPoint());
        assertNull(existExt.getIsGroupSchedule());
        assertNull(existExt.getIsFactorySchedule());

        // 场景三：管理员尝试将当前交接点 1 改选为另一个历史值 3（车缝），必须拒绝
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        PartnerFactoryUpdateDTO badHandover = new PartnerFactoryUpdateDTO();
        badHandover.setId(FACTORY_ID_1);
        badHandover.setVersion(2);
        badHandover.setExtensionVersion(3);
        badHandover.setHandoverPoint(3);
        RequestUtil.recordSubmittedProperties(badHandover, Set.of("handoverPoint"));
        BusinessException handoverEx = assertThrows(BusinessException.class, () -> factoryService.update(badHandover));
        assertEquals(UserErrorCode.PARAM_ERROR.getCode(), handoverEx.getErrorCode().getCode());

        // 场景四：扩展表版本号过期，必须返回 30038 并发冲突
        PartnerFactoryUpdateDTO staleExt = new PartnerFactoryUpdateDTO();
        staleExt.setId(FACTORY_ID_1);
        staleExt.setVersion(2);
        staleExt.setExtensionVersion(99);
        staleExt.setAddress("过期版本修改");
        RequestUtil.recordSubmittedProperties(staleExt, Set.of("address"));
        BusinessException conflictEx = assertThrows(BusinessException.class, () -> factoryService.update(staleExt));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), conflictEx.getErrorCode().getCode());
    }

    /**
     * 验证查询详情拒绝同时挂载有效供应商扩展的双重扩展冲突记录。
     *
     * <p>执行流程：步骤一 -> 模拟主档查询命中且 assertSingleExtension 抛出冲突异常 ->
     * 步骤二 -> 调用 queryDetail 断言立即拒绝且不继续读取加工厂扩展资料。</p>
     */
    @Test
    @SuppressWarnings("unchecked")
    void queryDetailRejectsDualExtensionConflict() {
        PartnerArchiveEntity existArchive = buildArchive(FACTORY_ID_1, "PF_DUAL", "冲突档案", 1, 1);
        LambdaQueryChainWrapper<PartnerArchiveEntity> archiveQuery = mock(LambdaQueryChainWrapper.class);
        when(partnerArchiveService.lambdaQuery()).thenReturn(archiveQuery);
        when(archiveQuery.eq(any(SFunction.class), any())).thenReturn(archiveQuery);
        when(archiveQuery.one()).thenReturn(existArchive);
        doThrow(new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "档案同时存在多种往来单位扩展记录"))
                .when(partnerArchiveService)
                .assertSingleExtension(PartnerArchiveEnum.FACTORY, FACTORY_ID_1);

        BusinessException dualEx = assertThrows(BusinessException.class, () -> factoryService.queryDetail(FACTORY_ID_1));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), dualEx.getErrorCode().getCode());
        verify(partnerArchiveService).assertSingleExtension(PartnerArchiveEnum.FACTORY, FACTORY_ID_1);
        verify(partnerFactoryDao, never()).selectOne(any());
    }

    /**
     * 验证导入或历史缺项加工厂（简称/邮箱/联系人/电话/地址均为空）支持局部修改其他字段，
     * 同时对本次显式提交修改为空白的标星字段仍保持严格拒绝。
     *
     * <p>执行流程：步骤一 -> 构造 5 项标星字段均为空的导入加工厂并仅提交 extendStr1 ->
     * 步骤二 -> 断言更新成功且原空字段保持 null ->
     * 步骤三 -> 显式提交将 email 改为空白字符串，断言抛出 PARAM_ERROR 30001。</p>
     */
    @Test
    void updateAllowsPartialEditOnImportedMissingRequiredFields() {
        PartnerArchiveEntity importedArchive = buildArchive(FACTORY_ID_1, "PF_IMP_01", "导入缺项工厂", 1, 1);
        importedArchive.setShortName(null);
        importedArchive.setEmail(null);
        importedArchive.setContactName(null);
        importedArchive.setContactPhone(null);
        importedArchive.setAddress(null);
        PartnerFactoryEntity importedExt = buildExtension(FACTORY_ID_1, 1, 1);

        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 1)).thenReturn(importedArchive);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(importedExt);
        when(partnerArchiveService.mergeContacts(eq(PartnerArchiveEnum.FACTORY), any(), isNull(), eq(false)))
                .thenReturn(Collections.emptyList());

        // 场景一：仅局部修改 extendStr1，未触碰 5 项历史缺项字段 -> 允许保存
        PartnerFactoryUpdateDTO partialDto = new PartnerFactoryUpdateDTO();
        partialDto.setId(FACTORY_ID_1);
        partialDto.setVersion(1);
        partialDto.setExtensionVersion(1);
        partialDto.setExtendStr1("局部更新备用1");
        RequestUtil.recordSubmittedProperties(partialDto, Set.of("extendStr1"));

        factoryService.update(partialDto);
        ArgumentCaptor<PartnerArchiveEntity> captor = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(partnerArchiveService).update(eq(importedArchive), captor.capture(), isNull());
        assertEquals("局部更新备用1", captor.getValue().getExtendStr1());
        assertNull(captor.getValue().getShortName());
        assertNull(captor.getValue().getEmail());
        assertNull(captor.getValue().getContactName());
        assertNull(captor.getValue().getContactPhone());
        assertNull(captor.getValue().getAddress());

        // 场景二：显式提交将 email 改为空白 -> 仍必须拒绝
        PartnerFactoryUpdateDTO blankEmailDto = new PartnerFactoryUpdateDTO();
        blankEmailDto.setId(FACTORY_ID_1);
        blankEmailDto.setVersion(1);
        blankEmailDto.setExtensionVersion(1);
        blankEmailDto.setEmail("   ");
        RequestUtil.recordSubmittedProperties(blankEmailDto, Set.of("email"));

        BusinessException blankEx = assertThrows(BusinessException.class, () -> factoryService.update(blankEmailDto));
        assertEquals(UserErrorCode.PARAM_ERROR.getCode(), blankEx.getErrorCode().getCode());
    }

    /**
     * 验证批量启停、快捷修改备用字段 1 及移动加工类型的严格鉴权、反重复同态启停与仅替加工类型规则。
     *
     * <p>执行流程：步骤一 -> 仅持 enable 权调用停用 status=0 抛 30005；对已启用加工厂再次启用抛 30038 ->
     * 步骤二 -> 验证 changeExtension 缺 extendStr1 修改权抛 30005、有权时可显式清空为 null ->
     * 步骤三 -> 验证 moveTypes 只替换加工类型关系为单一目标 typeId，且不触碰分类关系。</p>
     */
    @Test
    void dedicatedActionsStatusExtensionAndMoveTypesContract() {
        // 1. 启停：仅有 enable 权但尝试停用（status=0）必须报 30005
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:enable"), List.of(
                grant("partnerFactory", "status", true, true)
        ));
        PartnerFactoryActionDTO disableReq = buildActionTargets(FACTORY_ID_1, 1, 1);
        disableReq.setStatus(PartnerArchiveEnum.STATUS_DISABLED);
        BusinessException noDisableEx = assertThrows(BusinessException.class, () -> factoryService.changeStatus(disableReq));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), noDisableEx.getErrorCode().getCode());

        // 2. 启停：对已启用加工厂重复启用（1->1）必须拒绝（30001 参数/状态前置校验）
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        PartnerArchiveEntity enabledArchive = buildArchive(FACTORY_ID_1, "PF001", "工厂A", 1, 1);
        enabledArchive.setExtendStr1("旧备用1");
        PartnerFactoryEntity existExt = buildExtension(FACTORY_ID_1, 4, 1);
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 1)).thenReturn(enabledArchive);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(existExt);
        PartnerFactoryActionDTO dupEnableReq = buildActionTargets(FACTORY_ID_1, 1, 1);
        dupEnableReq.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        BusinessException sameStateEx = assertThrows(BusinessException.class, () -> factoryService.changeStatus(dupEnableReq));
        assertEquals(UserErrorCode.PARAM_ERROR.getCode(), sameStateEx.getErrorCode().getCode());

        // 3. 快捷修改备用字段 1：无 extendStr1 修改权抛 30005；有权时允许显式清空为 null
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:extension"), List.of(
                grant("partnerFactory", "extendStr1", true, false)
        ));
        PartnerFactoryActionDTO extReq = buildActionTargets(FACTORY_ID_1, 1, 1);
        extReq.setExtendStr1(null);
        BusinessException noExtEx = assertThrows(BusinessException.class, () -> factoryService.changeExtension(extReq));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), noExtEx.getErrorCode().getCode());

        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        when(partnerFactoryDao.updateArchiveExtendStr1(any(PartnerArchiveEntity.class), eq(1))).thenReturn(1);
        factoryService.changeExtension(extReq);
        ArgumentCaptor<PartnerArchiveEntity> extPatchCaptor = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(partnerFactoryDao).updateArchiveExtendStr1(extPatchCaptor.capture(), eq(1));
        assertNull(extPatchCaptor.getValue().getExtendStr1());

        // 4. 移动加工类型：仅将原类型（TYPE_ID_1）替换为单一目标 TYPE_ID_2，绝不动分类关系
        PartnerFactoryTypeEntity oldRel = new PartnerFactoryTypeEntity();
        oldRel.setId(9001L);
        oldRel.setFactoryId(FACTORY_ID_1);
        oldRel.setTypeId(TYPE_ID_1);
        oldRel.setSortOrder(1);
        oldRel.setVersion(0);
        oldRel.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        when(partnerFactoryTypeService.lockAndValidateTypeIds(List.of(TYPE_ID_2)))
                .thenReturn(List.of(TYPE_ID_2));
        when(partnerFactoryDao.selectAllFactoryTypesForUpdate(FACTORY_ID_1)).thenReturn(List.of(oldRel));
        when(partnerFactoryTypeDao.deleteById(9001L)).thenReturn(1);
        when(partnerFactoryTypeDao.insert(any(PartnerFactoryTypeEntity.class))).thenReturn(1);
        when(partnerFactoryDao.bumpExtensionVersion(eq(FACTORY_ID_1), eq(1), eq(OPERATOR_ID), any())).thenReturn(1);

        PartnerFactoryActionDTO moveReq = buildActionTargets(FACTORY_ID_1, 1, 1);
        moveReq.setTypeId(TYPE_ID_2);
        factoryService.moveTypes(moveReq);

        verify(partnerFactoryTypeService).lockAndValidateTypeIds(List.of(TYPE_ID_2));
        verify(partnerFactoryTypeDao).deleteById(9001L);
        verify(partnerFactoryTypeDao).insert(any(PartnerFactoryTypeEntity.class));
        verify(partnerArchiveService, never()).update(any(), any(), anyList());
    }

    /**
     * 验证生产线批量新增、编辑与删除：必填厂区/组别、两位小数精度、跨厂拒绝、行级字段权及不反写基本信息 workLineQty。
     *
     * <p>执行流程：步骤一 -> 批量新增两条生产线并断言不改写主档/扩展表 workLineQty ->
     * 步骤二 -> 验证超 2 位小数默认工时被拒绝 ->
     * 步骤三 -> 验证无 remarks 修改权却提交 remark 被 30005 拒绝 ->
     * 步骤四 -> 验证有日容量设置时禁止删除，无引用时按厂+版本条件删除且不反写 workLineQty。</p>
     */
    @Test
    void factoryLinesCreateUpdateDeleteAndWorkLineQtyIsolation() {
        PartnerArchiveEntity existArchive = buildArchive(FACTORY_ID_1, "PF001", "工厂A", 1, 1);
        PartnerFactoryEntity existExt = buildExtension(FACTORY_ID_1, 4, 2);
        existExt.setWorkLineQty(8);
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 1)).thenReturn(existArchive);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(existExt);
        when(partnerFactoryLineDao.insert(any(PartnerFactoryLineEntity.class))).thenReturn(1);

        // 批量新增两条生产线
        PartnerFactoryLineAddDTO addReq = new PartnerFactoryLineAddDTO();
        addReq.setArchiveId(FACTORY_ID_1);
        addReq.setVersion(1);
        addReq.setExtensionVersion(2);
        PartnerFactoryLineAddDTO.Row line1 = new PartnerFactoryLineAddDTO.Row();
        line1.setSortOrder(1);
        line1.setFactoryPremises("一厂区");
        line1.setGroupName("车缝一组");
        line1.setPeopleQty(25);
        line1.setDefaultWorkingHours(new BigDecimal("10.50"));
        line1.setDefaultDays(new BigDecimal("26.00"));
        line1.setDefaultAttendanceRate(new BigDecimal("95.50"));
        line1.setAverageEfficiency(new BigDecimal("82.25"));
        PartnerFactoryLineAddDTO.Row line2 = new PartnerFactoryLineAddDTO.Row();
        line2.setSortOrder(2);
        line2.setFactoryPremises("一厂区");
        line2.setGroupName("车缝二组");
        addReq.setRows(List.of(line1, line2));

        factoryService.createLines(addReq);
        verify(partnerFactoryLineDao, times(2)).insert(any(PartnerFactoryLineEntity.class));
        // 断言新增生产线绝不反写加工厂扩展表的手填 workLineQty（8）
        verify(partnerFactoryDao, never()).updateById(any(PartnerFactoryEntity.class));
        assertEquals(8, existExt.getWorkLineQty());

        // 超过 2 位小数的默认工时必须报错
        PartnerFactoryLineAddDTO.Row badScale = new PartnerFactoryLineAddDTO.Row();
        badScale.setFactoryPremises("一厂区");
        badScale.setGroupName("车缝三组");
        badScale.setDefaultWorkingHours(new BigDecimal("10.555"));
        PartnerFactoryLineAddDTO badScaleReq = new PartnerFactoryLineAddDTO();
        badScaleReq.setArchiveId(FACTORY_ID_1);
        badScaleReq.setVersion(1);
        badScaleReq.setExtensionVersion(2);
        badScaleReq.setRows(List.of(badScale));
        BusinessException scaleEx = assertThrows(BusinessException.class, () -> factoryService.createLines(badScaleReq));
        assertEquals(UserErrorCode.PARAM_ERROR.getCode(), scaleEx.getErrorCode().getCode());

        // 编辑行：仅授 groupName 修改权而提交 remark，无修改权字段被静默忽略，不写库、原备注保持不变
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:lineUpdate"), List.of(
                grant("partnerFactoryLine", "groupName", true, true)
        ));
        PartnerFactoryLineEntity existLine = new PartnerFactoryLineEntity();
        existLine.setId(LINE_ID_1);
        existLine.setFactoryId(FACTORY_ID_1);
        existLine.setFactoryPremises("一厂区");
        existLine.setGroupName("车缝一组");
        existLine.setRemark("原备注");
        existLine.setVersion(1);
        existLine.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        when(partnerFactoryDao.lockLineRows(FACTORY_ID_1, List.of(LINE_ID_1))).thenReturn(List.of(existLine));

        PartnerFactoryLineUpdateDTO.Row forbiddenRow = new PartnerFactoryLineUpdateDTO.Row();
        forbiddenRow.setId(LINE_ID_1);
        forbiddenRow.setVersion(1);
        forbiddenRow.setRemark("越权备注");
        PartnerFactoryLineUpdateDTO updateReq = new PartnerFactoryLineUpdateDTO();
        updateReq.setArchiveId(FACTORY_ID_1);
        updateReq.setVersion(1);
        updateReq.setExtensionVersion(2);
        updateReq.setRows(List.of(forbiddenRow));
        factoryService.updateLines(updateReq);
        verify(partnerFactoryLineDao, never()).update(any(), any());
        assertEquals("原备注", existLine.getRemark());

        // 新增生产线缺少必填字段（factoryPremises）修改权时必须直接报 30005
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:lineCreate"), List.of(
                grant("partnerFactoryLine", "groupName", true, true)
        ));
        BusinessException missingCreatePermEx = assertThrows(BusinessException.class, () -> factoryService.createLines(addReq));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), missingCreatePermEx.getErrorCode().getCode());

        // 删除行：仅定位 id/version，条件逻辑删除且不反写 workLineQty
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        when(partnerFactoryDao.logicDeleteLine(eq(LINE_ID_1), eq(FACTORY_ID_1), eq(1), eq(OPERATOR_ID), any()))
                .thenReturn(1);
        PartnerFactoryLineUpdateDTO.Row delRow = new PartnerFactoryLineUpdateDTO.Row();
        delRow.setId(LINE_ID_1);
        delRow.setVersion(1);
        PartnerFactoryLineUpdateDTO delReq = new PartnerFactoryLineUpdateDTO();
        delReq.setArchiveId(FACTORY_ID_1);
        delReq.setVersion(1);
        delReq.setExtensionVersion(2);
        delReq.setRows(List.of(delRow));
        // 仅配置日容量时也应拦截，后续模拟无配置以验证原正常流程。
        when(scheduleCapacityDao.referencesLines(Set.of(LINE_ID_1))).thenReturn(true, false);
        // 命中引用时整批不写库。
        assertThrows(BusinessException.class, () -> factoryService.deleteLines(delReq));
        verify(partnerFactoryDao, never()).logicDeleteLine(any(), any(), any(), any(), any());
        // 无引用时允许按版本删除。
        factoryService.deleteLines(delReq);
        verify(partnerFactoryDao).logicDeleteLine(eq(LINE_ID_1), eq(FACTORY_ID_1), eq(1), eq(OPERATOR_ID), any());
        verify(partnerFactoryDao, never()).updateById(any(PartnerFactoryEntity.class));
    }

    /**
     * 验证加工厂 20 列导入模板表头（严禁含分类列）、预检零写库、权限缺失直抛 30005、洗水导入落为 1 及已有档案空白不覆盖。
     *
     * <p>执行流程：步骤一 -> 导出真实 20 列模板工作簿并逐列断言表头顺序与不含任何分类列 ->
     * 步骤二 -> 验证批内编码重复时返回 VALIDATION_FAILED、savedCount=0 且不调 saveImported ->
     * 步骤三 -> 验证缺乏实际写入列修改权时直接抛 30005 ->
     * 步骤四 -> 验证真实 saveImported 落库时“洗水”导入转 1（区别于手工 7）、已有档案空白列保留原值。</p>
     */
    @Test
    void importerTwentyColumnsValidationPermissionsAndSaveImportedSemantics() throws Exception {
        PartnerFactoryService mockProxyService = mock(PartnerFactoryService.class);
        PartnerFactoryImporter importer = new PartnerFactoryImporter(
                validator,
                mockProxyService,
                partnerArchiveDao,
                dictDao,
                dictDataDao,
                fieldAccess
        );

        // 1. 验证模板下载恰好 20 列、严格保序且不包含 6 个分类列
        MockHttpServletResponse templateResp = new MockHttpServletResponse();
        importer.downloadTemplate(templateResp);
        List<String> expectedHeaders = List.of(
                "名称", "编码", "简称", "交接点", "类型",
                "开户银行", "银行账号", "开户银行2", "银行账号2", "收款人",
                "联系电话", "联系地址", "联系人", "税号", "付款方式",
                "税率", "票点", "发票类型", "备用字段1", "备用字段3"
        );
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(templateResp.getContentAsByteArray()))) {
            Row headerRow = wb.getSheetAt(0).getRow(0);
            assertEquals(26, headerRow.getLastCellNum());
            assertEquals("合同条款", headerRow.getCell(25).getStringCellValue());
            List<String> actualHeaders = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                actualHeaders.add(headerRow.getCell(i).getStringCellValue());
            }
            assertEquals(expectedHeaders, actualHeaders);
        }

        // 配置只读字典：加工类型（车缝、洗水）与发票类型（专票）
        stubImportDicts();
        when(partnerArchiveDao.selectList(any())).thenReturn(Collections.emptyList());

        // 2. 批内编码重复：返回 VALIDATION_FAILED，savedCount=0，不触发 saveImported
        ExcelImportRequestDTO<PartnerFactoryImportDTO> dupReq = new ExcelImportRequestDTO<>();
        dupReq.setRows(List.of(
                buildImportRow(2, "工厂甲", "PF100", "洗水"),
                buildImportRow(3, "工厂乙", "PF100", "外发加工")
        ));
        ExcelImportResultVO<PartnerFactoryImportDTO> dupResult = importer.importRows(dupReq);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, dupResult.getStatus());
        assertEquals(0, dupResult.getSavedCount());
        verify(mockProxyService, never()).saveImported(anyList());

        // 3. 缺权直抛 30005：无新建权或缺少实际写入列的修改权不得伪装为字段错误
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:import"), List.of(
                grant("partnerFactory", "code", true, true),
                grant("partnerFactory", "name", true, true)
        ));
        ExcelImportRequestDTO<PartnerFactoryImportDTO> noCreateReq = new ExcelImportRequestDTO<>();
        noCreateReq.setRows(List.of(buildImportRow(2, "工厂甲", "PF101", "外发加工")));
        BusinessException noCreateEx = assertThrows(BusinessException.class, () -> importer.importRows(noCreateReq));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), noCreateEx.getErrorCode().getCode());

        // 4. 真实 saveImported 落库语义：新建行“洗水”必须转为 1（裁床）；更新行空白单元格不覆盖已有简称/电话/交接点
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        PartnerArchiveEntity existingArchive = buildArchive(FACTORY_ID_1, "PF_EXIST", "存量加工厂", 1, 2);
        existingArchive.setShortName("原简称");
        existingArchive.setContactPhone("13900001111");
        PartnerFactoryEntity existingExt = buildExtension(FACTORY_ID_1, 4, 2);

        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY)).thenReturn(List.of(existingArchive));
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, null)).thenReturn(existingArchive);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(existingExt);
        when(partnerArchiveService.create(any(PartnerArchiveEntity.class), isNull())).thenReturn(FACTORY_ID_2);
        when(partnerFactoryDao.insert(any(PartnerFactoryEntity.class))).thenReturn(1);
        when(partnerFactoryDao.updateById(any(PartnerFactoryEntity.class))).thenReturn(1);
        when(partnerFactoryTypeDao.insert(any(PartnerFactoryTypeEntity.class))).thenReturn(1);

        PartnerFactoryImportDTO newRow = new PartnerFactoryImportDTO();
        newRow.setCode("PF_NEW");
        newRow.setName("新洗水工厂");
        newRow.setHandoverPoint("洗水");
        newRow.setFactoryType("车缝");
        newRow.setTaxRate("13");

        PartnerFactoryImportDTO updateRow = new PartnerFactoryImportDTO();
        updateRow.setCode("PF_EXIST");
        updateRow.setName("存量加工厂");
        updateRow.setShortName("   ");
        updateRow.setContactPhone(null);
        updateRow.setExtendStr1("仅改备用1");

        factoryService.saveImported(List.of(newRow, updateRow));

        // 校验新建工厂导入“洗水”落地为 1（裁床），与手工选“洗水”落地为 7 形成对比
        ArgumentCaptor<PartnerFactoryEntity> importedNewExt = ArgumentCaptor.forClass(PartnerFactoryEntity.class);
        verify(partnerFactoryDao).insert(importedNewExt.capture());
        assertEquals(PartnerFactoryEnum.HandoverPoint.CUT.getValue(), importedNewExt.getValue().getHandoverPoint());

        // 校验已有档案更新行：空白 shortName 与 null contactPhone 均保留原值，仅 extendStr1 更新
        ArgumentCaptor<PartnerArchiveEntity> importedUpdatedArchive = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(partnerArchiveService).update(eq(existingArchive), importedUpdatedArchive.capture(), isNull());
        assertEquals("原简称", importedUpdatedArchive.getValue().getShortName());
        assertEquals("13900001111", importedUpdatedArchive.getValue().getContactPhone());
        assertEquals("仅改备用1", importedUpdatedArchive.getValue().getExtendStr1());
    }

    /**
     * 验证当前页受控导出：重查当前页核对行集有效性与顺序、过滤无查看权列、拒绝页外/过期行 ID 及 0 可见列报 30005。
     *
     * <p>执行流程：步骤一 -> 模拟同源分页返回 [FACTORY_ID_1, FACTORY_ID_2] ->
     * 步骤二 -> 按调整后的行序 [FACTORY_ID_2, FACTORY_ID_1] 与列序导出，断言行序与导出工作簿列序一致 ->
     * 步骤三 -> 验证包含页外行 ID 时报 30038；验证无权查看全部请求列时报 30005。</p>
     */
    @Test
    void currentPageExportOrderColumnPermissionAndStaleRowRejection() throws Exception {
        PartnerFactoryVO vo1 = new PartnerFactoryVO();
        vo1.setId(FACTORY_ID_1);
        vo1.setCode("PF001");
        vo1.setName("加工厂一");
        vo1.setStatus(1);
        PartnerFactoryVO vo2 = new PartnerFactoryVO();
        vo2.setId(FACTORY_ID_2);
        vo2.setCode("PF002");
        vo2.setName("加工厂二");
        vo2.setStatus(0);

        when(partnerFactoryDao.queryPage(any(Page.class), any(PartnerFactoryQueryDTO.class)))
                .thenReturn(List.of(vo1, vo2));
        when(partnerFactoryTypeDao.selectList(any())).thenReturn(Collections.emptyList());
        when(partnerArchiveService.queryCategoryIdMap(anyCollection())).thenReturn(Collections.emptyMap());
        when(partnerArchiveService.filterVisibleContacts(eq(PartnerArchiveEnum.FACTORY), any()))
                .thenReturn(Collections.emptyList());

        // 普通账号仅获授 code 与 name 查看权，无 taxNumber 查看权
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:export"), List.of(
                grant("partnerFactory", "code", true, false),
                grant("partnerFactory", "name", true, false)
        ));

        PartnerFactoryQueryDTO pageQuery = new PartnerFactoryQueryDTO();
        pageQuery.setPageNum(1L);
        pageQuery.setPageSize(10L);

        PartnerFactoryExportDTO exportReq = new PartnerFactoryExportDTO();
        exportReq.setQuery(pageQuery);
        exportReq.setRowIds(List.of(FACTORY_ID_2, FACTORY_ID_1));
        exportReq.setColumnKeys(List.of("name", "taxNumber", "code"));

        List<PartnerFactoryExcelVO> rows = factoryService.queryExport(exportReq);
        assertEquals(2, rows.size());
        assertEquals("PF002", rows.get(0).getCode());
        assertEquals("PF001", rows.get(1).getCode());

        // 验证 ExcelUtil 导出按列序生成且自动裁掉无查看权的 taxNumber 列
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (FieldAccess.Scope ignored = fieldAccess.activate()) {
            ExcelUtil.exportExcel(response, "工厂导出.xlsx", PartnerFactoryExcelVO.class, rows, exportReq.getColumnKeys());
        }
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            Row header = wb.getSheetAt(0).getRow(0);
            assertEquals(2, header.getLastCellNum());
            assertEquals("名称", header.getCell(0).getStringCellValue());
            assertEquals("编码", header.getCell(1).getStringCellValue());
            assertEquals("加工厂二", wb.getSheetAt(0).getRow(1).getCell(0).getStringCellValue());
        }

        // 页外/过期行 ID 必须被 30038 拒绝
        PartnerFactoryExportDTO staleReq = new PartnerFactoryExportDTO();
        staleReq.setQuery(pageQuery);
        staleReq.setRowIds(List.of(FACTORY_ID_1, 99999999L));
        staleReq.setColumnKeys(List.of("code"));
        BusinessException staleEx = assertThrows(BusinessException.class, () -> factoryService.queryExport(staleReq));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), staleEx.getErrorCode().getCode());

        // 所选列全部无查看权时，受控动态列导出必须报 30005
        PartnerFactoryExportDTO zeroColReq = new PartnerFactoryExportDTO();
        zeroColReq.setQuery(pageQuery);
        zeroColReq.setRowIds(List.of(FACTORY_ID_1, FACTORY_ID_2));
        zeroColReq.setColumnKeys(List.of("taxNumber"));
        List<PartnerFactoryExcelVO> zeroRows = factoryService.queryExport(zeroColReq);
        try (FieldAccess.Scope ignored = fieldAccess.activate()) {
            BusinessException zeroColEx = assertThrows(BusinessException.class, () ->
                    ExcelUtil.exportExcel(new MockHttpServletResponse(), "工厂导出.xlsx",
                            PartnerFactoryExcelVO.class, zeroRows, zeroColReq.getColumnKeys()));
            assertEquals(UserErrorCode.NO_PERMISSION.getCode(), zeroColEx.getErrorCode().getCode());
        }
    }

    /**
     * 离线解析真实 {@code PartnerFactoryDao.xml}，验证动态 SQL 的加工类型 EXISTS、分类子树 EXISTS、表头筛选及行锁条件。
     *
     * <p>执行流程：步骤一 -> 使用 MyBatis XMLMapperBuilder 解析 PartnerFactoryDao.xml ->
     * 步骤二 -> 渲染 queryPage 动态 SQL（携带 typeId、categoryIds、isGroupSchedule 与表头过滤），验证 EXISTS 子查询与未删过滤 ->
     * 步骤三 -> 验证日产能引用使用当前读，父档及生产线锁定与删除保留乐观锁条件。</p>
     */
    @Test
    void partnerFactoryMapperXmlDynamicSqlContract() throws Exception {
        Configuration config = new Configuration();
        String resource = "mapper/business/partner/PartnerFactoryDao.xml";
        try (InputStream inputStream = Resources.getResourceAsStream(resource)) {
            com.diluxue.diplus.boot.module.business.ExtensionSqlFixture.register(config);
            XMLMapperBuilder builder = new XMLMapperBuilder(inputStream, config, resource, config.getSqlFragments());
            builder.parse();
        }

        // 解析排期域的反向引用查询，验证整批绑定产线 ID，并在获取产线锁后使用当前读。
        String capacityResource = "mapper/business/schedule/ScheduleCapacityDao.xml";
        try (InputStream stream = Resources.getResourceAsStream(capacityResource)) {
            // 与加工厂删除接口共用同一个 MyBatis 配置，避免命名空间冲突。
            new XMLMapperBuilder(stream, config, capacityResource, config.getSqlFragments()).parse();
        }
        // 两条生产线均须参与检查，查询只返回是否存在配置。
        BoundSql capacityReference = config.getMappedStatement(ScheduleCapacityDao.class.getName() + ".referencesLines")
                .getBoundSql(Map.of("lineIds", Set.of(LINE_ID_1, LINE_ID_2)));
        // 排除只检查首条或无行锁读取的回归。
        assertEquals(2, capacityReference.getParameterMappings().size());
        assertTrue(capacityReference.getSql().contains("FROM supply_schedule_capacity WHERE line_id IN"));
        assertTrue(capacityReference.getSql().contains("FOR SHARE"));

        PartnerFactoryQueryDTO query = new PartnerFactoryQueryDTO();
        query.setKeyword("顺德");
        query.setTypeId(TYPE_ID_2);
        query.setCategorySubtreeIds(List.of(CATEGORY_ID_1));
        query.setIsGroupSchedule(1);
        query.setStatus(1);
        query.setProcessId(3933058779095909001L);
        query.setNodeId(5933058779095901001L);

        BoundSql querySql = config.getMappedStatement(PartnerFactoryDao.class.getName() + ".queryPage")
                .getBoundSql(Map.of("query", query));
        String normalizedQuery = normalizeSql(querySql.getSql());
        assertTrue(normalizedQuery.contains("a.archive_type = 2"));
        assertTrue(normalizedQuery.contains("a.deleted = 0"));
        assertTrue(normalizedQuery.contains("f.deleted = 0"));
        assertTrue(normalizedQuery.contains("f.process_ids"));
        assertTrue(normalizedQuery.contains("JSON_CONTAINS(f.process_ids"));
        assertTrue(normalizedQuery.contains("EXISTS ( SELECT 1 FROM partner_factory_node pfn WHERE pfn.factory_id = a.id AND pfn.node_id = ? AND pfn.deleted = 0 )"));
        assertTrue(normalizedQuery.contains("EXISTS ( SELECT 1 FROM partner_factory_type pft WHERE pft.factory_id = a.id AND pft.type_id = ? AND pft.deleted = 0 )"));
        assertTrue(normalizedQuery.contains("EXISTS ( SELECT 1 FROM partner_archive_category pac WHERE pac.archive_id = a.id AND pac.deleted = 0 AND pac.category_id IN"));
        assertTrue(normalizedQuery.contains("f.is_group_schedule = ?"));
        assertTrue(normalizedQuery.contains("CASE WHEN f.customer_id IS NOT NULL THEN 1 ELSE 0 END AS is_gen_customer"));
        assertTrue(normalizedQuery.contains("f.customer_id"));

        BoundSql precheckByIdsSql = config.getMappedStatement(PartnerFactoryDao.class.getName() + ".selectBindingPrecheckByIds")
                .getBoundSql(Map.of("ids", List.of(FACTORY_ID_1, FACTORY_ID_2)));
        String normalizedPrecheckByIds = normalizeSql(precheckByIdsSql.getSql());
        assertTrue(normalizedPrecheckByIds.contains("a.archive_type = 2"));
        assertTrue(normalizedPrecheckByIds.contains("a.deleted = 0"));
        assertTrue(normalizedPrecheckByIds.contains("f.deleted = 0"));
        assertTrue(normalizedPrecheckByIds.contains("f.customer_id"));
        assertFalse(normalizedPrecheckByIds.toUpperCase().contains("FOR UPDATE"));

        BoundSql precheckByCodesSql = config.getMappedStatement(PartnerFactoryDao.class.getName() + ".selectBindingPrecheckByCodes")
                .getBoundSql(Map.of("codes", List.of("PF001", "PF002")));
        String normalizedPrecheckByCodes = normalizeSql(precheckByCodesSql.getSql());
        assertTrue(normalizedPrecheckByCodes.contains("a.archive_type = 2"));
        assertTrue(normalizedPrecheckByCodes.contains("a.deleted = 0"));
        assertTrue(normalizedPrecheckByCodes.contains("f.deleted = 0"));
        assertTrue(normalizedPrecheckByCodes.contains("f.customer_id"));
        assertFalse(normalizedPrecheckByCodes.toUpperCase().contains("FOR UPDATE"));

        BoundSql updateBindingSql = config.getMappedStatement(PartnerFactoryDao.class.getName() + ".updateCustomerBinding")
                .getBoundSql(Map.of(
                        "id", FACTORY_ID_1,
                        "isGenCustomer", 1,
                        "customerId", 9001L,
                        "expectedVersion", 2,
                        "updateBy", OPERATOR_ID,
                        "updateTime", java.time.LocalDateTime.now()));
        String normalizedUpdateBinding = normalizeSql(updateBindingSql.getSql());
        assertTrue(normalizedUpdateBinding.contains("is_gen_customer = ?"));
        assertTrue(normalizedUpdateBinding.contains("customer_id = ?"));
        assertTrue(normalizedUpdateBinding.contains("version = version + 1"));
        assertTrue(normalizedUpdateBinding.contains("deleted = 0"));
        assertTrue(normalizedUpdateBinding.contains("AND version = ?"));

        BoundSql lockExtSql = config.getMappedStatement(PartnerFactoryDao.class.getName() + ".lockExtension")
                .getBoundSql(Map.of("id", FACTORY_ID_1));
        assertTrue(normalizeSql(lockExtSql.getSql()).contains("deleted = 0 FOR UPDATE"));

        BoundSql lockLinesSql = config.getMappedStatement(PartnerFactoryDao.class.getName() + ".lockLineRows")
                .getBoundSql(Map.of("factoryId", FACTORY_ID_1, "ids", List.of(LINE_ID_1, LINE_ID_2)));
        String normalizedLockLines = normalizeSql(lockLinesSql.getSql());
        assertTrue(normalizedLockLines.contains("factory_id = ?"));
        assertTrue(normalizedLockLines.contains("deleted = 0"));
        assertTrue(normalizedLockLines.contains("ORDER BY id ASC FOR UPDATE"));

        BoundSql delLineSql = config.getMappedStatement(PartnerFactoryDao.class.getName() + ".logicDeleteLine")
                .getBoundSql(Map.of(
                        "id", LINE_ID_1,
                        "factoryId", FACTORY_ID_1,
                        "expectedVersion", 1,
                        "updateBy", OPERATOR_ID,
                        "updateTime", java.time.LocalDateTime.now()));
        String normalizedDelLine = normalizeSql(delLineSql.getSql());
        assertTrue(normalizedDelLine.contains("deleted = 1"));
        assertTrue(normalizedDelLine.contains("version = version + 1"));
        assertTrue(normalizedDelLine.contains("AND factory_id = ?"));
        assertTrue(normalizedDelLine.contains("AND version = ?"));

        BoundSql refByProcessSql = config.getMappedStatement(PartnerFactoryDao.class.getName()
                + ".selectReferencingFactoryNamesByProcessId")
                .getBoundSql(Map.of("processId", 3933058779095909001L, "limit", 5));
        String normalizedRefByProcess = normalizeSql(refByProcessSql.getSql());
        assertTrue(normalizedRefByProcess.contains("a.archive_type = 2"));
        assertTrue(normalizedRefByProcess.contains("a.deleted = 0"));
        assertTrue(normalizedRefByProcess.contains("f.deleted = 0"));
        assertTrue(normalizedRefByProcess.contains("JSON_CONTAINS(f.process_ids"));

        BoundSql queryNodesSql = config.getMappedStatement(PartnerFactoryDao.class.getName() + ".queryNodeIds")
                .getBoundSql(Map.of("factoryIds", List.of(FACTORY_ID_1, FACTORY_ID_2)));
        String normalizedQueryNodes = normalizeSql(queryNodesSql.getSql());
        assertTrue(normalizedQueryNodes.contains("FROM partner_factory_node"));
        assertTrue(normalizedQueryNodes.contains("deleted = 0"));
        assertTrue(normalizedQueryNodes.contains("factory_id IN"));
        assertTrue(normalizedQueryNodes.contains("ORDER BY id ASC"));

        PartnerFactoryDao.FactoryNodeRow sampleNodeRow = new PartnerFactoryDao.FactoryNodeRow();
        sampleNodeRow.setId(8933058779095900001L);
        sampleNodeRow.setFactoryId(FACTORY_ID_1);
        sampleNodeRow.setNodeId(5933058779095901001L);
        BoundSql insertNodesSql = config.getMappedStatement(PartnerFactoryDao.class.getName() + ".insertNodes")
                .getBoundSql(Map.of(
                        "factoryId", FACTORY_ID_1,
                        "rows", List.of(sampleNodeRow),
                        "operatorId", OPERATOR_ID,
                        "now", LocalDateTime.now()));
        String normalizedInsertNodes = normalizeSql(insertNodesSql.getSql());
        assertTrue(normalizedInsertNodes.contains("INSERT INTO partner_factory_node"));
        assertFalse(normalizedInsertNodes.contains("active_flag"));

        BoundSql deleteNodesSql = config.getMappedStatement(PartnerFactoryDao.class.getName() + ".deleteNodes")
                .getBoundSql(Map.of(
                        "factoryId", FACTORY_ID_1,
                        "nodeIds", List.of(5933058779095901001L),
                        "updateBy", OPERATOR_ID,
                        "updateTime", LocalDateTime.now()));
        String normalizedDeleteNodes = normalizeSql(deleteNodesSql.getSql());
        assertTrue(normalizedDeleteNodes.contains("UPDATE partner_factory_node"));
        assertTrue(normalizedDeleteNodes.contains("SET deleted = 1"));
        assertTrue(normalizedDeleteNodes.contains("WHERE factory_id = ? AND deleted = 0 AND node_id IN"));
    }

    /**
     * 通过反射核对 {@link PartnerFactoryController} 全部 REST 路由、Sa-Token 权限码及防重注解契约。
     *
     * <p>执行流程：步骤一 -> 逐方法读取控制器映射路径、@SaCheckPermission 与 @RepeatSubmit 注解 ->
     * 步骤二 -> 断言全部 16 个端点与计划及 T1 菜单权限码逐字一致。</p>
     */
    @Test
    void controllerEndpointsPermissionsAndRepeatSubmitContract() throws Exception {
        Method configMethod = PartnerFactoryController.class.getMethod("queryConfiguration");
        assertArrayEquals(new String[]{"/configuration"}, configMethod.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{"partner:factory:query"}, configMethod.getAnnotation(SaCheckPermission.class).value());

        Method pageMethod = PartnerFactoryController.class.getMethod("queryPage", PartnerFactoryQueryDTO.class);
        assertArrayEquals(new String[]{"/page"}, pageMethod.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{"partner:factory:query"}, pageMethod.getAnnotation(SaCheckPermission.class).value());

        Method detailMethod = PartnerFactoryController.class.getMethod("queryDetail", Long.class);
        assertArrayEquals(new String[]{"/{id}"}, detailMethod.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{"partner:factory:detail"}, detailMethod.getAnnotation(SaCheckPermission.class).value());

        Method createMethod = PartnerFactoryController.class.getMethod("create", PartnerFactoryAddDTO.class);
        assertNotNull(createMethod.getAnnotation(PostMapping.class));
        assertNotNull(createMethod.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{"partner:factory:create"}, createMethod.getAnnotation(SaCheckPermission.class).value());

        Method updateMethod = PartnerFactoryController.class.getMethod("update", PartnerFactoryUpdateDTO.class);
        assertNotNull(updateMethod.getAnnotation(PutMapping.class));
        assertNotNull(updateMethod.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{"partner:factory:update"}, updateMethod.getAnnotation(SaCheckPermission.class).value());

        Method statusMethod = PartnerFactoryController.class.getMethod("updateStatus", PartnerFactoryActionDTO.class);
        assertArrayEquals(new String[]{"/status"}, statusMethod.getAnnotation(PutMapping.class).value());
        assertNotNull(statusMethod.getAnnotation(RepeatSubmit.class));
        SaCheckPermission statusPerm = statusMethod.getAnnotation(SaCheckPermission.class);
        assertEquals(SaMode.OR, statusPerm.mode());
        assertArrayEquals(new String[]{"partner:factory:enable", "partner:factory:disable"}, statusPerm.value());

        Method extMethod = PartnerFactoryController.class.getMethod("updateExtension", PartnerFactoryActionDTO.class);
        assertArrayEquals(new String[]{"/extension"}, extMethod.getAnnotation(PutMapping.class).value());
        assertNotNull(extMethod.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{"partner:factory:extension"}, extMethod.getAnnotation(SaCheckPermission.class).value());

        Method moveMethod = PartnerFactoryController.class.getMethod("updateTypes", PartnerFactoryActionDTO.class);
        assertArrayEquals(new String[]{"/types"}, moveMethod.getAnnotation(PutMapping.class).value());
        assertNotNull(moveMethod.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{"partner:factory:move"}, moveMethod.getAnnotation(SaCheckPermission.class).value());

        Method genCustomerMethod = PartnerFactoryController.class.getMethod("generateCustomer", PartnerFactoryActionDTO.class);
        assertArrayEquals(new String[]{"/gen-customer"}, genCustomerMethod.getAnnotation(PutMapping.class).value());
        assertNotNull(genCustomerMethod.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{"partner:factory:genCustomer"}, genCustomerMethod.getAnnotation(SaCheckPermission.class).value());

        Method queryLinesMethod = PartnerFactoryController.class.getMethod("queryLines", Long.class);
        assertArrayEquals(new String[]{"/{id}/lines"}, queryLinesMethod.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{"partner:factory:lineQuery"}, queryLinesMethod.getAnnotation(SaCheckPermission.class).value());

        Method createLinesMethod = PartnerFactoryController.class.getMethod("createLines", PartnerFactoryLineAddDTO.class);
        assertArrayEquals(new String[]{"/lines"}, createLinesMethod.getAnnotation(PostMapping.class).value());
        assertNotNull(createLinesMethod.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{"partner:factory:lineCreate"}, createLinesMethod.getAnnotation(SaCheckPermission.class).value());

        Method updateLinesMethod = PartnerFactoryController.class.getMethod("updateLines", PartnerFactoryLineUpdateDTO.class);
        assertArrayEquals(new String[]{"/lines"}, updateLinesMethod.getAnnotation(PutMapping.class).value());
        assertNotNull(updateLinesMethod.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{"partner:factory:lineUpdate"}, updateLinesMethod.getAnnotation(SaCheckPermission.class).value());

        Method deleteLinesMethod = PartnerFactoryController.class.getMethod("deleteLines", PartnerFactoryLineUpdateDTO.class);
        assertArrayEquals(new String[]{"/lines"}, deleteLinesMethod.getAnnotation(DeleteMapping.class).value());
        assertNotNull(deleteLinesMethod.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{"partner:factory:lineDelete"}, deleteLinesMethod.getAnnotation(SaCheckPermission.class).value());

        Method exportMethod = PartnerFactoryController.class.getMethod(
                "exportExcel", PartnerFactoryExportDTO.class, jakarta.servlet.http.HttpServletResponse.class);
        assertArrayEquals(new String[]{"/exports"}, exportMethod.getAnnotation(PostMapping.class).value());
        assertArrayEquals(new String[]{"partner:factory:export"}, exportMethod.getAnnotation(SaCheckPermission.class).value());
    }

    /**
     * 验证 B02 表单新建/编辑勾选生成客户、取消解绑、保持开启改码改名联动同步及四分支授权矩阵。
     *
     * <p>执行流程：步骤一 -> 无 partner:factory:genCustomer 权时新建与编辑切换 isGenCustomer 均被拒绝 ->
     * 步骤二 -> 有权时新建勾选生成客户触发 bindOrGenerateForFactory 并随扩展写入 customerId ->
     * 步骤三 -> 编辑开启绑定走带旧版本条件更新 updateCustomerBinding 且校验影响行数；编辑取消绑定调 unbindFromFactory 不删客户 ->
     * 步骤四 -> 保持开启时优先传 oldCustomerId 同步原客户，缺少客户编码修改权时透传错误并回滚。</p>
     */
    @Test
    void formGenCustomerAuthorizationSyncAutoCodeLockAndUnbindContract() {
        long customerId = 1933058779095909001L;

        // 1. 新建勾选 isGenCustomer=1 但缺少 partner:factory:genCustomer 权限时直接拒绝
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:create"), List.of(
                grant("partnerFactory", "name", true, true),
                grant("partnerFactory", "shortName", true, true),
                grant("partnerFactory", "email", true, true),
                grant("partnerFactory", "contactName", true, true),
                grant("partnerFactory", "contactPhone", true, true),
                grant("partnerFactory", "address", true, true),
                grant("partnerFactory", "isGenCustomer", true, true)
        ));
        PartnerFactoryAddDTO createDto = buildValidCreateDTO();
        createDto.setIsGenCustomer(1);
        BusinessException noCreateGenPerm = assertThrows(BusinessException.class, () -> factoryService.create(createDto));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), noCreateGenPerm.getErrorCode().getCode());
        verify(customerArchiveService, never()).bindOrGenerateForFactory(anyLong(), anyString(), anyString(), any());

        // 2. 授予 partner:factory:genCustomer + isGenCustomer 改权后，新建自动绑定并持久化 customerId
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:create", "partner:factory:genCustomer"), List.of(
                grant("partnerFactory", "code", true, true),
                grant("partnerFactory", "name", true, true),
                grant("partnerFactory", "shortName", true, true),
                grant("partnerFactory", "email", true, true),
                grant("partnerFactory", "contactName", true, true),
                grant("partnerFactory", "contactPhone", true, true),
                grant("partnerFactory", "address", true, true),
                grant("partnerFactory", "isGenCustomer", true, true)
        ));
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY)).thenReturn(List.of());
        when(partnerFactoryTypeService.lockAndValidateTypeIds(any())).thenReturn(List.of());
        when(partnerArchiveService.create(any(PartnerArchiveEntity.class), any())).thenReturn(FACTORY_ID_1);
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_1, "PF_MANUAL_01", "华南洗水厂", null))
                .thenReturn(customerId);
        when(partnerFactoryDao.insert(any(PartnerFactoryEntity.class))).thenReturn(1);

        Long createdId = factoryService.create(createDto);
        assertEquals(FACTORY_ID_1, createdId);
        ArgumentCaptor<PartnerFactoryEntity> extCaptor = ArgumentCaptor.forClass(PartnerFactoryEntity.class);
        verify(partnerFactoryDao).insert(extCaptor.capture());
        assertEquals(1, extCaptor.getValue().getIsGenCustomer());
        assertEquals(customerId, extCaptor.getValue().getCustomerId());

        // 3. 表单编辑开启 isGenCustomer（0 -> 1）：无 genCustomer 权被拒；有权时走 updateCustomerBinding 验影响行数为 1
        PartnerArchiveEntity archive = buildArchive(FACTORY_ID_1, "PF001", "华南洗水厂", 1, 2);
        PartnerFactoryEntity extUnbound = buildExtension(FACTORY_ID_1, 2, 3);
        extUnbound.setIsGenCustomer(0);
        extUnbound.setCustomerId(null);
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 2)).thenReturn(archive);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(extUnbound);
        when(partnerArchiveService.queryCategoryIds(FACTORY_ID_1)).thenReturn(List.of());
        when(partnerFactoryTypeDao.selectList(any())).thenReturn(List.of());

        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:update"), List.of(
                grant("partnerFactory", "isGenCustomer", true, true)
        ));
        PartnerFactoryUpdateDTO enableDto = new PartnerFactoryUpdateDTO();
        enableDto.setId(FACTORY_ID_1);
        enableDto.setVersion(2);
        enableDto.setExtensionVersion(3);
        enableDto.setIsGenCustomer(1);
        RequestUtil.recordSubmittedProperties(enableDto, Set.of("isGenCustomer"));
        BusinessException noUpdateGenPerm = assertThrows(BusinessException.class, () -> factoryService.update(enableDto));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), noUpdateGenPerm.getErrorCode().getCode());

        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:update", "partner:factory:genCustomer"), List.of(
                grant("partnerFactory", "isGenCustomer", true, true)
        ));
        RequestUtil.recordSubmittedProperties(enableDto, Set.of("isGenCustomer"));
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_1, "PF001", "华南洗水厂", null))
                .thenReturn(customerId);
        when(partnerFactoryDao.updateCustomerBinding(eq(FACTORY_ID_1), eq(1), eq(customerId), eq(3), eq(OPERATOR_ID), any()))
                .thenReturn(1);
        factoryService.update(enableDto);
        verify(partnerFactoryDao).updateCustomerBinding(eq(FACTORY_ID_1), eq(1), eq(customerId), eq(3), eq(OPERATOR_ID), any());
        // isGenCustomer/customerId 已纳入快照提供器，不应重复调 publishBatchAuditEvent
        verify(partnerArchiveService, never()).publishBatchAuditEvent(any(), any(), any(), any(), any());

        // 4. 已有绑定且保持开启时，仅凭工厂编辑与改名权改码/改名（无需 genCustomer 权），优先传 oldCustomerId 同步原客户
        PartnerFactoryEntity extBound = buildExtension(FACTORY_ID_1, 2, 4);
        extBound.setIsGenCustomer(1);
        extBound.setCustomerId(customerId);
        when(partnerFactoryDao.selectBindingPrecheckByIds(List.of(FACTORY_ID_1)))
                .thenReturn(List.of(buildPrecheckVo(FACTORY_ID_1, "PF001", "华南洗水厂", customerId)));
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(extBound);
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY)).thenReturn(List.of(archive));
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:update", "partner:factory:rename"), List.of(
                grant("partnerFactory", "code", true, true),
                grant("partnerFactory", "name", true, true)
        ));
        PartnerFactoryUpdateDTO renameDto = new PartnerFactoryUpdateDTO();
        renameDto.setId(FACTORY_ID_1);
        renameDto.setVersion(2);
        renameDto.setExtensionVersion(4);
        renameDto.setCode("PF001_NEW");
        renameDto.setName("华南洗水新厂");
        RequestUtil.recordSubmittedProperties(renameDto, Set.of("code", "name"));
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_1, "PF001_NEW", "华南洗水新厂", customerId))
                .thenReturn(customerId);

        factoryService.update(renameDto);
        verify(customerArchiveService).bindOrGenerateForFactory(FACTORY_ID_1, "PF001_NEW", "华南洗水新厂", customerId);

        // 5. 关联客户缺少编码修改权时透传异常回滚
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_1, "PF001_LOCKED", "华南洗水厂", customerId))
                .thenThrow(new BusinessException(UserErrorCode.NO_PERMISSION, "缺少关联客户编码修改权限"));
        PartnerFactoryUpdateDTO autoCodeLockedDto = new PartnerFactoryUpdateDTO();
        autoCodeLockedDto.setId(FACTORY_ID_1);
        autoCodeLockedDto.setVersion(2);
        autoCodeLockedDto.setExtensionVersion(4);
        autoCodeLockedDto.setCode("PF001_LOCKED");
        RequestUtil.recordSubmittedProperties(autoCodeLockedDto, Set.of("code"));
        BusinessException autoCodeEx = assertThrows(BusinessException.class, () -> factoryService.update(autoCodeLockedDto));
        assertEquals(UserErrorCode.NO_PERMISSION, autoCodeEx.getErrorCode());

        // 6. 表单取消勾选（1 -> 0）：调 unbindFromFactory 解绑并置空 customer_id
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:update", "partner:factory:genCustomer"), List.of(
                grant("partnerFactory", "isGenCustomer", true, true)
        ));
        PartnerFactoryUpdateDTO disableDto = new PartnerFactoryUpdateDTO();
        disableDto.setId(FACTORY_ID_1);
        disableDto.setVersion(2);
        disableDto.setExtensionVersion(4);
        disableDto.setIsGenCustomer(0);
        RequestUtil.recordSubmittedProperties(disableDto, Set.of("isGenCustomer"));
        when(partnerFactoryDao.updateCustomerBinding(eq(FACTORY_ID_1), eq(0), isNull(), eq(4), eq(OPERATOR_ID), any()))
                .thenReturn(1);
        factoryService.update(disableDto);
        verify(customerArchiveService).unbindFromFactory(FACTORY_ID_1, customerId);
        verify(partnerFactoryDao).updateCustomerBinding(eq(FACTORY_ID_1), eq(0), isNull(), eq(4), eq(OPERATOR_ID), any());
    }

    /**
     * 验证 B02 批量生成客户、导入改名联动同步、无客户查权响应裁剪及快照扩展读取。
     *
     * <p>执行流程：步骤一 -> 批量 genCustomer 拒绝无关参数、验 isGenCustomer 改权、按升序锁厂绑定并写审计，唯一键冲突转 ALREADY_EXIST ->
     * 步骤二 -> Excel 导入改名对已绑定厂同步原客户名称，遇客户已审核拒绝整批回滚 ->
     * 步骤三 -> 列表/详情具备 customer:archive:query 时批量反查填充码名，缺少查权时不反查且清空关联键与码名 ->
     * 步骤四 -> 核对 PartnerArchiveSnapshotProvider 补读加工厂 isGenCustomer/customerId 与单独非快照扩展改动的审计补记。</p>
     */
    @Test
    void batchGenCustomerImportSyncCustomerQueryClippingAndSnapshotAuditContract() {
        long customerId1 = 1933058779095909011L;
        long customerId2 = 1933058779095909012L;

        // 1. 批量生成客户：禁止携带其他动作字段 & 缺 isGenCustomer 修改权报 30005
        PartnerFactoryActionDTO invalidParam = buildActionTargets(FACTORY_ID_1, 1, 2);
        invalidParam.setStatus(1);
        assertThrows(BusinessException.class, () -> factoryService.genCustomer(invalidParam));

        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:genCustomer"), List.of(
                grant("partnerFactory", "isGenCustomer", true, false)
        ));
        PartnerFactoryActionDTO batchReq = new PartnerFactoryActionDTO();
        batchReq.setTargets(List.of(
                buildActionTargets(FACTORY_ID_2, 1, 2).getTargets().get(0),
                buildActionTargets(FACTORY_ID_1, 1, 2).getTargets().get(0)
        ));
        BusinessException noFieldEdit = assertThrows(BusinessException.class, () -> factoryService.genCustomer(batchReq));
        assertEquals(UserErrorCode.NO_PERMISSION.getCode(), noFieldEdit.getErrorCode().getCode());

        // 2. 批量生成客户：按主键升序锁厂、逐厂调 bindOrGenerateForFactory、原子更新绑定与投递审计
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:genCustomer"), List.of(
                grant("partnerFactory", "isGenCustomer", true, true)
        ));
        PartnerArchiveEntity a1 = buildArchive(FACTORY_ID_1, "PF001", "工厂一", 1, 1);
        PartnerArchiveEntity a2 = buildArchive(FACTORY_ID_2, "PF002", "工厂二", 1, 1);
        PartnerFactoryEntity e1 = buildExtension(FACTORY_ID_1, 2, 2);
        e1.setIsGenCustomer(0);
        PartnerFactoryEntity e2 = buildExtension(FACTORY_ID_2, 2, 2);
        e2.setIsGenCustomer(0);
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 1)).thenReturn(a1);
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_2, 1)).thenReturn(a2);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(e1);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_2)).thenReturn(e2);
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_1, "PF001", "工厂一", null)).thenReturn(customerId1);
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_2, "PF002", "工厂二", null)).thenReturn(customerId2);
        when(partnerFactoryDao.updateCustomerBinding(eq(FACTORY_ID_1), eq(1), eq(customerId1), eq(2), eq(OPERATOR_ID), any()))
                .thenReturn(1);
        when(partnerFactoryDao.updateCustomerBinding(eq(FACTORY_ID_2), eq(1), eq(customerId2), eq(2), eq(OPERATOR_ID), any()))
                .thenReturn(1);

        factoryService.genCustomer(batchReq);
        verify(partnerFactoryDao).updateCustomerBinding(eq(FACTORY_ID_1), eq(1), eq(customerId1), eq(2), eq(OPERATOR_ID), any());
        verify(partnerFactoryDao).updateCustomerBinding(eq(FACTORY_ID_2), eq(1), eq(customerId2), eq(2), eq(OPERATOR_ID), any());
        verify(partnerArchiveService, times(2)).publishBatchAuditEvent(
                eq(PartnerArchiveEnum.FACTORY), anyLong(), any(), eq("加工厂生成客户"), anyList());

        // 唯一键冲突兜底转为 ALREADY_EXIST
        when(partnerFactoryDao.updateCustomerBinding(eq(FACTORY_ID_1), eq(1), eq(customerId1), eq(2), eq(OPERATOR_ID), any()))
                .thenThrow(new DuplicateKeyException("uk_active_customer"));
        BusinessException dupEx = assertThrows(BusinessException.class, () -> factoryService.genCustomer(batchReq));
        assertEquals(UserErrorCode.ALREADY_EXIST.getCode(), dupEx.getErrorCode().getCode());

        // 3. 导入改名同步：已绑定加工厂导入改名时同事务同步原绑定客户名称，遇客户已审核冲突抛异常整批回滚
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        PartnerArchiveEntity importExisting = buildArchive(FACTORY_ID_1, "PF_IMP_1", "旧厂名", 1, 1);
        PartnerFactoryEntity importExtBound = buildExtension(FACTORY_ID_1, 2, 3);
        importExtBound.setIsGenCustomer(1);
        importExtBound.setCustomerId(customerId1);
        when(partnerFactoryDao.selectBindingPrecheckByCodes(anyList()))
                .thenReturn(List.of(buildPrecheckVo(FACTORY_ID_1, "PF_IMP_1", "旧厂名", customerId1)));
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY)).thenReturn(List.of(importExisting));
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, null)).thenReturn(importExisting);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(importExtBound);
        when(partnerFactoryDao.update(any(), any())).thenReturn(1);
        when(dictDao.selectOne(any())).thenReturn(null);
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_1, "PF_IMP_1", "新厂名", customerId1))
                .thenReturn(customerId1);

        PartnerFactoryImportDTO importRow = buildImportRow(2, "新厂名", "PF_IMP_1", "外发加工").getData();
        importRow.setShortName("新简称");
        factoryService.saveImported(List.of(importRow));
        verify(customerArchiveService).bindOrGenerateForFactory(FACTORY_ID_1, "PF_IMP_1", "新厂名", customerId1);

        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_1, "PF_IMP_1", "审核锁新名", customerId1))
                .thenThrow(new BusinessException(UserErrorCode.PARAM_ERROR, "客户已业务审核，禁止修改"));
        PartnerFactoryImportDTO lockedImportRow = buildImportRow(2, "审核锁新名", "PF_IMP_1", "外发加工").getData();
        lockedImportRow.setShortName("新简称");
        BusinessException importLockedEx = assertThrows(BusinessException.class,
                () -> factoryService.saveImported(List.of(lockedImportRow)));
        assertTrue(importLockedEx.getMessage().contains("审核"));

        // 4. 列表查询客户码名裁剪：有 customer:archive:query 时反查填充；无查权时不反查且清空关联键与码名
        PartnerFactoryVO pageVoWithPerm = new PartnerFactoryVO();
        pageVoWithPerm.setId(FACTORY_ID_1);
        pageVoWithPerm.setIsGenCustomer(1);
        pageVoWithPerm.setCustomerId(customerId1);
        CustomerArchiveEntity customerBasic = new CustomerArchiveEntity();
        customerBasic.setId(customerId1);
        customerBasic.setCode("CU001");
        customerBasic.setName("顺德客户一");

        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:query", CustomerStatusEnum.PERM_QUERY), List.of(
                grant("partnerFactory", "isGenCustomer", true, false),
                grant("partnerFactory", "customerId", true, false),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "code", true, false),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "name", true, false)
        ));
        when(partnerFactoryDao.queryPage(any(Page.class), any(PartnerFactoryQueryDTO.class)))
                .thenReturn(List.of(pageVoWithPerm));
        when(customerArchiveService.queryBasicMapByIds(anyCollection()))
                .thenReturn(Map.of(customerId1, customerBasic));

        PartnerFactoryQueryDTO customerPageQuery = new PartnerFactoryQueryDTO();
        customerPageQuery.setPageNum(1L);
        customerPageQuery.setPageSize(10L);
        PageResult<PartnerFactoryVO> withCustomerQuery = factoryService.queryPage(customerPageQuery);
        assertEquals(customerId1, withCustomerQuery.getList().get(0).getCustomerId());
        assertEquals("CU001", withCustomerQuery.getList().get(0).getCustomerCode());
        assertEquals("顺德客户一", withCustomerQuery.getList().get(0).getCustomerName());

        PartnerFactoryVO pageVoWithoutPerm = new PartnerFactoryVO();
        pageVoWithoutPerm.setId(FACTORY_ID_1);
        pageVoWithoutPerm.setIsGenCustomer(1);
        pageVoWithoutPerm.setCustomerId(customerId1);
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:query"), List.of(
                grant("partnerFactory", "isGenCustomer", true, false),
                grant("partnerFactory", "customerId", true, false),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "code", true, false),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "name", true, false)
        ));
        when(partnerFactoryDao.queryPage(any(Page.class), any(PartnerFactoryQueryDTO.class)))
                .thenReturn(List.of(pageVoWithoutPerm));

        PageResult<PartnerFactoryVO> withoutCustomerQuery = factoryService.queryPage(customerPageQuery);
        assertNull(withoutCustomerQuery.getList().get(0).getCustomerId());
        assertNull(withoutCustomerQuery.getList().get(0).getCustomerCode());
        assertNull(withoutCustomerQuery.getList().get(0).getCustomerName());
        verify(customerArchiveService, times(1)).queryBasicMapByIds(anyCollection());

        // 5. PartnerArchiveSnapshotProvider 补读加工厂扩展 isGenCustomer 与 customerId
        PartnerArchiveSnapshotProvider snapshotProvider =
                new PartnerArchiveSnapshotProvider(partnerArchiveDao, partnerFactoryDao);
        when(partnerArchiveDao.selectOne(any())).thenReturn(a1);
        PartnerFactoryEntity snapExt = new PartnerFactoryEntity();
        snapExt.setId(FACTORY_ID_1);
        snapExt.setIsGenCustomer(1);
        snapExt.setCustomerId(customerId1);
        when(partnerFactoryDao.selectOne(any())).thenReturn(snapExt);

        Object snapshot = snapshotProvider.snapshot(FACTORY_ID_1);
        assertNotNull(snapshot);
        assertEquals(1, ReflectionTestUtils.getField(snapshot, "isGenCustomer"));
        assertEquals(customerId1, ReflectionTestUtils.getField(snapshot, "customerId"));

        // 6. 仅改非快照扩展字段（主档与客户绑定均无变化）时显式补记单条加工厂变更审计
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:update"), List.of(
                grant("partnerFactory", "dailyQty", true, true)
        ));
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 1)).thenReturn(a1);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(e1);
        when(partnerArchiveService.queryCategoryIds(FACTORY_ID_1)).thenReturn(List.of());
        when(partnerFactoryTypeDao.selectList(any())).thenReturn(List.of());
        when(partnerFactoryDao.update(any(), any())).thenReturn(1);
        PartnerFactoryUpdateDTO extOnlyDto = new PartnerFactoryUpdateDTO();
        extOnlyDto.setId(FACTORY_ID_1);
        extOnlyDto.setVersion(1);
        extOnlyDto.setExtensionVersion(2);
        extOnlyDto.setDailyQty(500);
        RequestUtil.recordSubmittedProperties(extOnlyDto, Set.of("dailyQty"));
        factoryService.update(extOnlyDto);
        verify(partnerArchiveService).publishBatchAuditEvent(
                eq(PartnerArchiveEnum.FACTORY), eq(FACTORY_ID_1), any(), eq("修改加工厂档案"), eq(List.of()));
    }

    /**
     * 验证加工厂 4 个写入口严格遵守全局锁序（先按主键升序锁 customer_archive，再锁 partner_archive 与 partner_factory）。
     *
     * <p>执行流程：步骤一 -> create 勾选生成且预探命中同码同名客户时先 lockByIds 再 lockIdentityRange ->
     * 步骤二 -> update 改码改名、开启复用与取消解绑均先预查并 lockByIds 再锁加工厂主档与扩展 ->
     * 步骤三 -> genCustomer 混合已绑与复用两厂且客户 ID 逆序时，先按客户 ID 升序一次性 lockByIds 再按厂 ID 升序锁厂 ->
     * 步骤四 -> saveImported 批量改名两厂且客户 ID 逆序时，先按客户 ID 升序一次性 lockByIds 再 lockIdentityRange。</p>
     */
    @Test
    void b02LockOrderCustomerBeforeFactoryAcrossAllFourWriteEntries() {
        long customerSmall = 1933058779095909010L;
        long customerLarge = 1933058779095909020L;
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());

        // 1. create：开启生成客户且预探命中同码同名客户 -> 严格先快照预探并 lockByIds，再 lockIdentityRange，锁后走当前读复核
        PartnerFactoryAddDTO createDto = buildValidCreateDTO();
        createDto.setIsGenCustomer(1);
        when(customerArchiveService.findActiveIdByCodeAndName("PF_MANUAL_01", "华南洗水厂"))
                .thenReturn(customerSmall);
        when(customerArchiveService.findActiveIdByCodeAndNameCurrentRead("PF_MANUAL_01", "华南洗水厂"))
                .thenReturn(customerSmall);
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY)).thenReturn(List.of());
        when(partnerFactoryTypeService.lockAndValidateTypeIds(any())).thenReturn(List.of());
        when(partnerArchiveService.create(any(PartnerArchiveEntity.class), any())).thenReturn(FACTORY_ID_1);
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_1, "PF_MANUAL_01", "华南洗水厂", null))
                .thenReturn(customerSmall);
        when(partnerFactoryDao.insert(any(PartnerFactoryEntity.class))).thenReturn(1);

        factoryService.create(createDto);
        InOrder createOrder = inOrder(customerArchiveService, partnerArchiveService);
        createOrder.verify(customerArchiveService).findActiveIdByCodeAndName("PF_MANUAL_01", "华南洗水厂");
        createOrder.verify(customerArchiveService).lockByIds(List.of(customerSmall));
        createOrder.verify(partnerArchiveService).lockIdentityRange(PartnerArchiveEnum.FACTORY);
        createOrder.verify(customerArchiveService).findActiveIdByCodeAndNameCurrentRead("PF_MANUAL_01", "华南洗水厂");
        createOrder.verify(customerArchiveService).bindOrGenerateForFactory(FACTORY_ID_1, "PF_MANUAL_01", "华南洗水厂", null);

        // 2. update（开启复用预探命中客户）：先预查 -> lockByIds -> 再锁加工厂主档与扩展 -> 锁后当前读复核
        PartnerArchiveEntity updArchive = buildArchive(FACTORY_ID_1, "PF_UPD_1", "更新厂一", 1, 2);
        PartnerFactoryEntity updExt = buildExtension(FACTORY_ID_1, 2, 3);
        when(partnerFactoryDao.selectBindingPrecheckByIds(List.of(FACTORY_ID_1)))
                .thenReturn(List.of(buildPrecheckVo(FACTORY_ID_1, "PF_UPD_1", "更新厂一", null)));
        when(customerArchiveService.findActiveIdByCodeAndName("PF_UPD_1", "更新厂一"))
                .thenReturn(customerLarge);
        when(customerArchiveService.findActiveIdByCodeAndNameCurrentRead("PF_UPD_1", "更新厂一"))
                .thenReturn(customerLarge);
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 2)).thenReturn(updArchive);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(updExt);
        when(partnerArchiveService.queryCategoryIds(FACTORY_ID_1)).thenReturn(List.of());
        when(partnerFactoryTypeDao.selectList(any())).thenReturn(List.of());
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_1, "PF_UPD_1", "更新厂一", null))
                .thenReturn(customerLarge);
        when(partnerFactoryDao.updateCustomerBinding(eq(FACTORY_ID_1), eq(1), eq(customerLarge), eq(3), eq(OPERATOR_ID), any()))
                .thenReturn(1);

        PartnerFactoryUpdateDTO updateDto = new PartnerFactoryUpdateDTO();
        updateDto.setId(FACTORY_ID_1);
        updateDto.setVersion(2);
        updateDto.setExtensionVersion(3);
        updateDto.setIsGenCustomer(1);
        RequestUtil.recordSubmittedProperties(updateDto, Set.of("isGenCustomer"));
        factoryService.update(updateDto);

        InOrder updateOrder = inOrder(partnerFactoryDao, customerArchiveService, partnerArchiveService);
        updateOrder.verify(partnerFactoryDao).selectBindingPrecheckByIds(List.of(FACTORY_ID_1));
        updateOrder.verify(customerArchiveService).lockByIds(List.of(customerLarge));
        updateOrder.verify(partnerArchiveService).lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 2);
        updateOrder.verify(partnerFactoryDao).lockExtension(FACTORY_ID_1);
        updateOrder.verify(customerArchiveService).findActiveIdByCodeAndNameCurrentRead("PF_UPD_1", "更新厂一");

        // 3. genCustomer（两厂逆序客户 ID：厂1预探命中 customerLarge，厂2已绑 customerSmall）：
        // 必须一次性按客户 ID 升序 lockByIds([customerSmall, customerLarge])，再按厂 ID 升序锁两厂并走当前读复核
        PartnerArchiveEntity a1 = buildArchive(FACTORY_ID_1, "PF_GEN_1", "生成厂一", 1, 1);
        PartnerArchiveEntity a2 = buildArchive(FACTORY_ID_2, "PF_GEN_2", "生成厂二", 1, 1);
        PartnerFactoryEntity e1 = buildExtension(FACTORY_ID_1, 2, 2);
        PartnerFactoryEntity e2 = buildExtension(FACTORY_ID_2, 2, 2);
        e2.setIsGenCustomer(1);
        e2.setCustomerId(customerSmall);
        when(partnerFactoryDao.selectBindingPrecheckByIds(List.of(FACTORY_ID_1, FACTORY_ID_2))).thenReturn(List.of(
                buildPrecheckVo(FACTORY_ID_1, "PF_GEN_1", "生成厂一", null),
                buildPrecheckVo(FACTORY_ID_2, "PF_GEN_2", "生成厂二", customerSmall)
        ));
        when(customerArchiveService.findActiveIdByCodeAndName("PF_GEN_1", "生成厂一")).thenReturn(customerLarge);
        when(customerArchiveService.findActiveIdByCodeAndNameCurrentRead("PF_GEN_1", "生成厂一")).thenReturn(customerLarge);
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 1)).thenReturn(a1);
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_2, 1)).thenReturn(a2);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(e1);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_2)).thenReturn(e2);
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_1, "PF_GEN_1", "生成厂一", null))
                .thenReturn(customerLarge);
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_2, "PF_GEN_2", "生成厂二", customerSmall))
                .thenReturn(customerSmall);
        when(partnerFactoryDao.updateCustomerBinding(eq(FACTORY_ID_1), eq(1), eq(customerLarge), eq(2), eq(OPERATOR_ID), any()))
                .thenReturn(1);

        PartnerFactoryActionDTO genReq = new PartnerFactoryActionDTO();
        genReq.setTargets(List.of(
                buildActionTargets(FACTORY_ID_2, 1, 2).getTargets().get(0),
                buildActionTargets(FACTORY_ID_1, 1, 2).getTargets().get(0)
        ));
        factoryService.genCustomer(genReq);

        InOrder genOrder = inOrder(partnerFactoryDao, customerArchiveService, partnerArchiveService);
        genOrder.verify(partnerFactoryDao).selectBindingPrecheckByIds(List.of(FACTORY_ID_1, FACTORY_ID_2));
        genOrder.verify(customerArchiveService).lockByIds(List.of(customerSmall, customerLarge));
        genOrder.verify(partnerArchiveService).lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 1);
        genOrder.verify(partnerFactoryDao).lockExtension(FACTORY_ID_1);
        genOrder.verify(customerArchiveService).findActiveIdByCodeAndNameCurrentRead("PF_GEN_1", "生成厂一");
        genOrder.verify(partnerArchiveService).lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_2, 1);
        genOrder.verify(partnerFactoryDao).lockExtension(FACTORY_ID_2);

        // 4. saveImported（两厂批量导入改名且客户 ID 逆序：厂1绑 customerLarge，厂2绑 customerSmall）：
        // 必须先按客户 ID 升序一次性 lockByIds([customerSmall, customerLarge])，再 lockIdentityRange
        PartnerArchiveEntity imp1 = buildArchive(FACTORY_ID_1, "PF_IMP_A", "导入旧厂一", 1, 1);
        PartnerArchiveEntity imp2 = buildArchive(FACTORY_ID_2, "PF_IMP_B", "导入旧厂二", 1, 1);
        PartnerFactoryEntity impExt1 = buildExtension(FACTORY_ID_1, 2, 1);
        impExt1.setIsGenCustomer(1);
        impExt1.setCustomerId(customerLarge);
        PartnerFactoryEntity impExt2 = buildExtension(FACTORY_ID_2, 2, 1);
        impExt2.setIsGenCustomer(1);
        impExt2.setCustomerId(customerSmall);
        when(partnerFactoryDao.selectBindingPrecheckByCodes(List.of("PF_IMP_A", "PF_IMP_B"))).thenReturn(List.of(
                buildPrecheckVo(FACTORY_ID_1, "PF_IMP_A", "导入旧厂一", customerLarge),
                buildPrecheckVo(FACTORY_ID_2, "PF_IMP_B", "导入旧厂二", customerSmall)
        ));
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY)).thenReturn(List.of(imp1, imp2));
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, null)).thenReturn(imp1);
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_2, null)).thenReturn(imp2);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(impExt1);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_2)).thenReturn(impExt2);
        when(partnerFactoryDao.update(any(), any())).thenReturn(1);
        when(dictDao.selectOne(any())).thenReturn(null);
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_1, "PF_IMP_A", "导入新厂一", customerLarge))
                .thenReturn(customerLarge);
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_2, "PF_IMP_B", "导入新厂二", customerSmall))
                .thenReturn(customerSmall);

        PartnerFactoryImportDTO row1 = buildImportRow(2, "导入新厂一", "PF_IMP_A", "外发加工").getData();
        PartnerFactoryImportDTO row2 = buildImportRow(3, "导入新厂二", "PF_IMP_B", "外发加工").getData();
        factoryService.saveImported(List.of(row1, row2));

        InOrder importOrder = inOrder(partnerFactoryDao, customerArchiveService, partnerArchiveService);
        importOrder.verify(partnerFactoryDao).selectBindingPrecheckByCodes(List.of("PF_IMP_A", "PF_IMP_B"));
        importOrder.verify(customerArchiveService).lockByIds(List.of(customerSmall, customerLarge));
        importOrder.verify(partnerArchiveService).lockIdentityRange(PartnerArchiveEnum.FACTORY);
        importOrder.verify(customerArchiveService).bindOrGenerateForFactory(FACTORY_ID_1, "PF_IMP_A", "导入新厂一", customerLarge);
        importOrder.verify(customerArchiveService).bindOrGenerateForFactory(FACTORY_ID_2, "PF_IMP_B", "导入新厂二", customerSmall);
    }

    /**
     * 验证 4 个写入口锁加工厂后若发现真实绑定客户或候选复用客户不在预锁集合内，严禁回头锁客户，立即抛 30038 回滚重试。
     *
     * <p>执行流程：步骤一 -> create 预探无客户、锁厂后并发出现同码同名客户时抛 AUTHORIZATION_CONFLICT 且不调 bind ->
     * 步骤二 -> update 锁厂后真实 customerId 漂移（改名与取消解绑）及开启绑定并发冒出新客户时均抛 30038 ->
     * 步骤三 -> genCustomer 锁厂后真实 customerId 不在已锁集合时抛 30038 且不调 bind ->
     * 步骤四 -> saveImported 锁厂后改名厂真实 customerId 不在已锁集合时抛 30038 整批中止且不回头锁客户。</p>
     */
    @Test
    void b02DriftAfterFactoryLockRejectsWithConflictWithoutReLockingCustomer() {
        long preCustomerId = 1933058779095909031L;
        long driftedCustomerId = 1933058779095909032L;
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());

        // 1. create 漂移：锁前快照读无同码同名客户，锁厂后走当前读（穿透 RR ReadView）检出未锁客户 driftedCustomerId -> 抛 30038 且不锁不绑
        PartnerFactoryAddDTO createDto = buildValidCreateDTO();
        createDto.setIsGenCustomer(1);
        when(customerArchiveService.findActiveIdByCodeAndName("PF_MANUAL_01", "华南洗水厂"))
                .thenReturn(null);
        when(customerArchiveService.findActiveIdByCodeAndNameCurrentRead("PF_MANUAL_01", "华南洗水厂"))
                .thenReturn(driftedCustomerId);
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY)).thenReturn(List.of());
        when(partnerFactoryTypeService.lockAndValidateTypeIds(any())).thenReturn(List.of());
        when(partnerArchiveService.create(any(PartnerArchiveEntity.class), any())).thenReturn(FACTORY_ID_1);

        BusinessException createDriftEx = assertThrows(BusinessException.class, () -> factoryService.create(createDto));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), createDriftEx.getErrorCode().getCode());
        verify(customerArchiveService, times(1)).findActiveIdByCodeAndName("PF_MANUAL_01", "华南洗水厂");
        verify(customerArchiveService, times(1)).findActiveIdByCodeAndNameCurrentRead("PF_MANUAL_01", "华南洗水厂");
        verify(customerArchiveService, never()).lockByIds(anyCollection());
        verify(customerArchiveService, never()).bindOrGenerateForFactory(anyLong(), anyString(), anyString(), any());

        // 2. update 漂移（已绑 customerId 由 preCustomerId 漂移为 driftedCustomerId）：改名与解绑均拒并防回头锁
        PartnerArchiveEntity archive = buildArchive(FACTORY_ID_1, "PF_DRIFT_1", "漂移厂一", 1, 2);
        PartnerFactoryEntity driftedExt = buildExtension(FACTORY_ID_1, 2, 3);
        driftedExt.setIsGenCustomer(1);
        driftedExt.setCustomerId(driftedCustomerId);
        when(partnerFactoryDao.selectBindingPrecheckByIds(List.of(FACTORY_ID_1)))
                .thenReturn(List.of(buildPrecheckVo(FACTORY_ID_1, "PF_DRIFT_1", "漂移厂一", preCustomerId)));
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 2)).thenReturn(archive);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(driftedExt);
        when(partnerArchiveService.queryCategoryIds(FACTORY_ID_1)).thenReturn(List.of());
        when(partnerFactoryTypeDao.selectList(any())).thenReturn(List.of());

        PartnerFactoryUpdateDTO renameDriftDto = new PartnerFactoryUpdateDTO();
        renameDriftDto.setId(FACTORY_ID_1);
        renameDriftDto.setVersion(2);
        renameDriftDto.setExtensionVersion(3);
        renameDriftDto.setName("漂移新厂名");
        RequestUtil.recordSubmittedProperties(renameDriftDto, Set.of("name"));
        BusinessException updateRenameDriftEx = assertThrows(BusinessException.class,
                () -> factoryService.update(renameDriftDto));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), updateRenameDriftEx.getErrorCode().getCode());

        PartnerFactoryUpdateDTO unbindDriftDto = new PartnerFactoryUpdateDTO();
        unbindDriftDto.setId(FACTORY_ID_1);
        unbindDriftDto.setVersion(2);
        unbindDriftDto.setExtensionVersion(3);
        unbindDriftDto.setIsGenCustomer(0);
        RequestUtil.recordSubmittedProperties(unbindDriftDto, Set.of("isGenCustomer"));
        BusinessException updateUnbindDriftEx = assertThrows(BusinessException.class,
                () -> factoryService.update(unbindDriftDto));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), updateUnbindDriftEx.getErrorCode().getCode());
        verify(customerArchiveService, never()).unbindFromFactory(anyLong(), anyLong());
        verify(customerArchiveService, never()).lockByIds(List.of(driftedCustomerId));

        // 2b. update 未绑转绑：锁厂后当前读检出并发新客户，或当前读 FOR SHARE NOWAIT 遇行锁竞争直抛 30038 -> 均立即终止且不调 bind
        PartnerFactoryEntity unboundExt = buildExtension(FACTORY_ID_1, 2, 3);
        when(partnerFactoryDao.selectBindingPrecheckByIds(List.of(FACTORY_ID_1)))
                .thenReturn(List.of(buildPrecheckVo(FACTORY_ID_1, "PF_DRIFT_1", "漂移厂一", null)));
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(unboundExt);
        when(customerArchiveService.findActiveIdByCodeAndName("PF_DRIFT_1", "漂移厂一")).thenReturn(null);
        when(customerArchiveService.findActiveIdByCodeAndNameCurrentRead("PF_DRIFT_1", "漂移厂一"))
                .thenReturn(driftedCustomerId);
        PartnerFactoryUpdateDTO enableDriftDto = new PartnerFactoryUpdateDTO();
        enableDriftDto.setId(FACTORY_ID_1);
        enableDriftDto.setVersion(2);
        enableDriftDto.setExtensionVersion(3);
        enableDriftDto.setIsGenCustomer(1);
        RequestUtil.recordSubmittedProperties(enableDriftDto, Set.of("isGenCustomer"));
        BusinessException updateEnableDriftEx = assertThrows(BusinessException.class,
                () -> factoryService.update(enableDriftDto));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), updateEnableDriftEx.getErrorCode().getCode());

        when(customerArchiveService.findActiveIdByCodeAndNameCurrentRead("PF_DRIFT_1", "漂移厂一"))
                .thenThrow(new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "关联客户正被并发修改，请刷新后重试"));
        BusinessException updateNowaitLockEx = assertThrows(BusinessException.class,
                () -> factoryService.update(enableDriftDto));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), updateNowaitLockEx.getErrorCode().getCode());
        verify(customerArchiveService, never()).bindOrGenerateForFactory(anyLong(), anyString(), anyString(), any());

        // 3. genCustomer 漂移：
        // 3a. 预探未绑定，锁厂后真实已绑定 driftedCustomerId -> 立即抛 30038
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(driftedExt);
        when(partnerFactoryDao.selectBindingPrecheckByIds(List.of(FACTORY_ID_1)))
                .thenReturn(List.of(buildPrecheckVo(FACTORY_ID_1, "PF_DRIFT_1", "漂移厂一", null)));
        when(customerArchiveService.findActiveIdByCodeAndName("PF_DRIFT_1", "漂移厂一")).thenReturn(null);
        PartnerFactoryActionDTO genReq = buildActionTargets(FACTORY_ID_1, 2, 3);
        BusinessException genDriftEx = assertThrows(BusinessException.class, () -> factoryService.genCustomer(genReq));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), genDriftEx.getErrorCode().getCode());
        // 3b. 未绑厂锁厂后当前读检出并发新客户 driftedCustomerId -> 立即抛 30038 且不调 bind
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(unboundExt);
        doReturn(driftedCustomerId).when(customerArchiveService)
                .findActiveIdByCodeAndNameCurrentRead("PF_DRIFT_1", "漂移厂一");
        BusinessException genCurrentReadDriftEx = assertThrows(BusinessException.class, () -> factoryService.genCustomer(genReq));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), genCurrentReadDriftEx.getErrorCode().getCode());
        verify(customerArchiveService, never()).bindOrGenerateForFactory(anyLong(), anyString(), anyString(), any());

        // 4. saveImported 漂移：预探无绑定未锁客户，锁厂后真实已绑定 driftedCustomerId -> 立即抛 30038 整批回滚且不回头锁
        when(partnerFactoryDao.selectBindingPrecheckByCodes(List.of("PF_DRIFT_1")))
                .thenReturn(List.of(buildPrecheckVo(FACTORY_ID_1, "PF_DRIFT_1", "漂移厂一", null)));
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY)).thenReturn(List.of(archive));
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, null)).thenReturn(archive);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(driftedExt);
        when(dictDao.selectOne(any())).thenReturn(null);

        PartnerFactoryImportDTO driftImportRow = buildImportRow(2, "导入漂移新厂名", "PF_DRIFT_1", "外发加工").getData();
        BusinessException importDriftEx = assertThrows(BusinessException.class,
                () -> factoryService.saveImported(List.of(driftImportRow)));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), importDriftEx.getErrorCode().getCode());
        verify(customerArchiveService, never()).bindOrGenerateForFactory(anyLong(), anyString(), anyString(), any());
        verify(customerArchiveService, never()).lockByIds(List.of(driftedCustomerId));
    }

    /**
     * 管理端读取本档实时准入状态，授权不足时不推定未准入，开放详情维持原范围。
     * 执行流程：限定有效加工厂及其扩展 -> 依次模拟未准入、已准入和不可见 ->
     * 切换代办及开放入口，验证只作内部改码判断，不返回准入状态。
     */
    @Test
    @SuppressWarnings("unchecked")
    void detailReadsCurrentAdmissionOnlyForTheVerifiedLocalFactory() {
        // 固定加工厂主档与唯一同键扩展，所有查询只命中该档案。
        var archive = buildArchive(FACTORY_ID_1, "PF01", "演示加工厂", 1, 2);
        var extension = buildExtension(FACTORY_ID_1, 2, 3);
        // 复用主档详情的身份限定查询，保持正常扩展装配逻辑。
        LambdaQueryChainWrapper<PartnerArchiveEntity> query = mock(LambdaQueryChainWrapper.class);
        when(partnerArchiveService.lambdaQuery()).thenReturn(query);
        when(query.eq(any(SFunction.class), any())).thenReturn(query);
        when(query.one()).thenReturn(archive);
        when(partnerFactoryDao.selectOne(any())).thenReturn(extension);
        when(partnerFactoryDao.selectOne(any(), anyBoolean())).thenReturn(extension);
        // 共用服务在准入前、准入后、无查看权时依次返回 false、true 及空映射。
        when(partnerArchiveService.admissionStates(PartnerArchiveEnum.FACTORY, List.of(FACTORY_ID_1)))
                .thenReturn(Map.of(FACTORY_ID_1, false), Map.of(FACTORY_ID_1, true), Map.of());
        when(partnerArchiveService.allowsIdentityEdit(FACTORY_ID_1)).thenReturn(true, false, true);
        // 管理端两次打开各取一次实时准入状态，不能另取改码状态造成同一详情前后不一致。
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        var pending = factoryService.queryDetail(FACTORY_ID_1);
        assertEquals(Boolean.FALSE, pending.getAdmitted());
        assertEquals(Boolean.TRUE, pending.getCodeWritable());
        verify(partnerArchiveService).admissionStates(PartnerArchiveEnum.FACTORY, List.of(FACTORY_ID_1));
        var admitted = factoryService.queryDetail(FACTORY_ID_1);
        assertEquals(Boolean.TRUE, admitted.getAdmitted());
        assertEquals(Boolean.FALSE, admitted.getCodeWritable());
        verify(partnerArchiveService, times(2)).admissionStates(PartnerArchiveEnum.FACTORY, List.of(FACTORY_ID_1));
        verify(partnerArchiveService, never()).allowsIdentityEdit(FACTORY_ID_1);
        // 不可见时内部核对改码资格，不将结果反推回准入字段。
        var hidden = factoryService.queryDetail(FACTORY_ID_1);
        assertNull(hidden.getAdmitted());
        assertEquals(Boolean.TRUE, hidden.getCodeWritable());
        verify(partnerArchiveService).allowsIdentityEdit(FACTORY_ID_1);
        // 应用代办有管理端人员身份，仍须按应用入口裁剪。
        RequestUtil.setOpenAccount(99L);
        var delegated = factoryService.queryDetail(FACTORY_ID_1);
        assertNull(delegated.getAdmitted());
        assertEquals(Boolean.FALSE, delegated.getCodeWritable());
        // 即使缺少已绑定的应用账号，开放入口也不能降级为管理端。
        RequestUtil.setOpenAccount(null);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        var open = factoryService.queryDetail(FACTORY_ID_1);
        assertNull(open.getAdmitted());
        assertEquals(Boolean.TRUE, open.getCodeWritable());
        verify(partnerArchiveService, times(3)).admissionStates(PartnerArchiveEnum.FACTORY, List.of(FACTORY_ID_1));
        verify(partnerArchiveService, times(3)).allowsIdentityEdit(FACTORY_ID_1);
    }

    /** 未授权查看准入及客户信息时，分别检查改码、改名，不额外读取客户资料。 */
    @Test
    @SuppressWarnings("unchecked")
    void hiddenFactoryAdmissionAndCustomerDoNotUnlockIdentityFields() {
        var archive = buildArchive(FACTORY_ID_1, "PF01", "演示加工厂", 1, 2);
        var extension = buildExtension(FACTORY_ID_1, 2, 3);
        LambdaQueryChainWrapper<PartnerArchiveEntity> query = mock(LambdaQueryChainWrapper.class);
        when(partnerArchiveService.lambdaQuery()).thenReturn(query);
        when(query.eq(any(SFunction.class), any())).thenReturn(query);
        when(query.one()).thenReturn(archive);
        when(partnerFactoryDao.selectOne(any())).thenReturn(extension);
        when(partnerFactoryDao.selectOne(any(), anyBoolean())).thenReturn(extension);
        when(partnerArchiveService.allowsIdentityEdit(FACTORY_ID_1)).thenReturn(false, true);
        var grants = List.of(grant("partnerFactory", "code", true, true), grant("partnerFactory", "name", true, true));
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:detail"), grants);
        var readonly = factoryService.queryDetail(FACTORY_ID_1);
        assertNull(readonly.getCodeWritable());
        assertNull(readonly.getNameWritable());
        verify(partnerArchiveService, never()).allowsIdentityEdit(FACTORY_ID_1);

        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:detail", "partner:factory:update", "partner:factory:rename"), grants);
        var linked = factoryService.queryDetail(FACTORY_ID_1);
        assertNull(linked.getAdmitted());
        assertEquals(Boolean.FALSE, linked.getCodeWritable());
        assertEquals(Boolean.TRUE, linked.getNameWritable());
        assertEquals(Boolean.TRUE, factoryService.queryDetail(FACTORY_ID_1).getCodeWritable());
        extension.setCustomerId(1933058779095909041L);
        var bound = factoryService.queryDetail(FACTORY_ID_1);
        assertNull(bound.getCustomerId());
        assertEquals(Boolean.FALSE, bound.getCodeWritable());
        assertEquals(Boolean.FALSE, bound.getNameWritable());
        verify(partnerArchiveService, times(2)).allowsIdentityEdit(FACTORY_ID_1);
        verify(customerArchiveService, never()).queryBasicMapByIds(anyCollection());
    }

    /**
     * 验证加工厂全链路以 {@code partner_factory.customer_id} 为单一事实源派生并判定绑定状态，不信任失配的 {@code isGenCustomer}。
     *
     * <p>执行流程：步骤一 -> 构造故意失配扩展行（isGenCustomer=0 但 customerId=C1） ->
     * 步骤二 -> 验证 queryDetail 与 PartnerArchiveSnapshotProvider 均派生返回 isGenCustomer=1 ->
     * 步骤三 -> 验证 saveImported 导入改名仍按 customerId 非空触发客户名称同步 ->
     * 步骤四 -> 验证表单编辑传 isGenCustomer=0 触发 unbindFromFactory 并原子同步置 is_gen_customer=0、customer_id=null。</p>
     */
    @Test
    @SuppressWarnings("unchecked")
    void b02SingleSourceOfTruthDerivesIsGenCustomerFromCustomerId() {
        long customerId = 1933058779095909041L;
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());

        PartnerArchiveEntity archive = buildArchive(FACTORY_ID_1, "PF_SOT_1", "事实源厂", 1, 2);
        PartnerFactoryEntity mismatchedExt = buildExtension(FACTORY_ID_1, 2, 3);
        mismatchedExt.setIsGenCustomer(0);
        mismatchedExt.setCustomerId(customerId);

        // 1. queryDetail 派生 isGenCustomer = 1
        LambdaQueryChainWrapper<PartnerArchiveEntity> archiveQuery = mock(LambdaQueryChainWrapper.class);
        when(partnerArchiveService.lambdaQuery()).thenReturn(archiveQuery);
        when(archiveQuery.eq(any(SFunction.class), any())).thenReturn(archiveQuery);
        when(archiveQuery.one()).thenReturn(archive);
        when(partnerFactoryDao.selectOne(any())).thenReturn(mismatchedExt);
        when(partnerFactoryDao.selectOne(any(), anyBoolean())).thenReturn(mismatchedExt);
        when(partnerFactoryTypeDao.selectList(any())).thenReturn(List.of());
        when(partnerArchiveService.queryCategoryIdMap(List.of(FACTORY_ID_1))).thenReturn(Map.of());
        CustomerArchiveEntity customerBasic = new CustomerArchiveEntity();
        customerBasic.setId(customerId);
        customerBasic.setCode("CU_SOT_1");
        customerBasic.setName("事实源客户");
        when(customerArchiveService.queryBasicMapByIds(anyCollection())).thenReturn(Map.of(customerId, customerBasic));

        PartnerFactoryVO detailVo = factoryService.queryDetail(FACTORY_ID_1);
        assertEquals(1, detailVo.getIsGenCustomer());
        assertEquals(customerId, detailVo.getCustomerId());
        assertEquals("CU_SOT_1", detailVo.getCustomerCode());

        // 2. PartnerArchiveSnapshotProvider 同样按 customerId 非空派生 isGenCustomer = 1
        PartnerArchiveSnapshotProvider snapshotProvider =
                new PartnerArchiveSnapshotProvider(partnerArchiveDao, partnerFactoryDao);
        when(partnerArchiveDao.selectOne(any())).thenReturn(archive);
        Object snapshot = snapshotProvider.snapshot(FACTORY_ID_1);
        assertNotNull(snapshot);
        assertEquals(1, ReflectionTestUtils.getField(snapshot, "isGenCustomer"));
        assertEquals(customerId, ReflectionTestUtils.getField(snapshot, "customerId"));

        // 3. saveImported 改名不受脏 isGenCustomer=0 影响，按 customerId != null 同步原客户名称
        when(partnerFactoryDao.selectBindingPrecheckByCodes(List.of("PF_SOT_1")))
                .thenReturn(List.of(buildPrecheckVo(FACTORY_ID_1, "PF_SOT_1", "事实源厂", customerId)));
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY)).thenReturn(List.of(archive));
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, null)).thenReturn(archive);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(mismatchedExt);
        when(partnerFactoryDao.update(any(), any())).thenReturn(1);
        when(dictDao.selectOne(any())).thenReturn(null);
        when(customerArchiveService.bindOrGenerateForFactory(FACTORY_ID_1, "PF_SOT_1", "事实源新厂", customerId))
                .thenReturn(customerId);

        PartnerFactoryImportDTO importRow = buildImportRow(2, "事实源新厂", "PF_SOT_1", "外发加工").getData();
        factoryService.saveImported(List.of(importRow));
        verify(customerArchiveService).bindOrGenerateForFactory(FACTORY_ID_1, "PF_SOT_1", "事实源新厂", customerId);

        // 4. update 传 isGenCustomer=0 按 customerId 判定当前为已绑定（1 -> 0），执行解绑并同步清空 customer_id
        when(partnerFactoryDao.selectBindingPrecheckByIds(List.of(FACTORY_ID_1)))
                .thenReturn(List.of(buildPrecheckVo(FACTORY_ID_1, "PF_SOT_1", "事实源厂", customerId)));
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 2)).thenReturn(archive);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(mismatchedExt);
        when(partnerArchiveService.queryCategoryIds(FACTORY_ID_1)).thenReturn(List.of());
        when(partnerFactoryDao.updateCustomerBinding(eq(FACTORY_ID_1), eq(0), isNull(), eq(3), eq(OPERATOR_ID), any()))
                .thenReturn(1);

        PartnerFactoryUpdateDTO unbindDto = new PartnerFactoryUpdateDTO();
        unbindDto.setId(FACTORY_ID_1);
        unbindDto.setVersion(2);
        unbindDto.setExtensionVersion(3);
        unbindDto.setIsGenCustomer(0);
        RequestUtil.recordSubmittedProperties(unbindDto, Set.of("isGenCustomer"));
        factoryService.update(unbindDto);
        verify(customerArchiveService).unbindFromFactory(FACTORY_ID_1, customerId);
        verify(partnerFactoryDao).updateCustomerBinding(eq(FACTORY_ID_1), eq(0), isNull(), eq(3), eq(OPERATOR_ID), any());
    }

    /**
     * 构造无锁预探测返回的单条加工厂客户绑定轻量快照。
     *
     * <p>执行流程：步骤一 -> 填充加工厂主键、编码、名称与当前客户主键并返回。</p>
     *
     * @param id         加工厂主键 ID
     * @param code       加工厂编码
     * @param name       加工厂名称
     * @param customerId 当前绑定客户主键 ID（未绑定传 {@code null}）
     * @return 轻量快照 VO
     */
    private static PartnerFactoryVO buildPrecheckVo(Long id, String code, String name, Long customerId) {
        PartnerFactoryVO vo = new PartnerFactoryVO();
        vo.setId(id);
        vo.setCode(code);
        vo.setName(name);
        vo.setCustomerId(customerId);
        return vo;
    }

    /**
     * 构造一份合法且包含表单 7 项必填字段的新增加工厂请求体。
     *
     * <p>执行流程：步骤一 -> 填充编码、名称、简称、邮箱、联系人、联系电话与联系地址并返回。</p>
     *
     * @return 合法的加工厂新增请求体
     */
    private static PartnerFactoryAddDTO buildValidCreateDTO() {
        PartnerFactoryAddDTO dto = new PartnerFactoryAddDTO();
        dto.setCode("PF_MANUAL_01");
        dto.setName("华南洗水厂");
        dto.setShortName("华南洗水");
        dto.setEmail("factory@example.com");
        dto.setContactName("陈厂长");
        dto.setContactPhone("13800138000");
        dto.setAddress("佛山市顺德区工业大道 88 号");
        return dto;
    }

    /**
     * 构造测试用加工厂主档实体。
     *
     * <p>执行流程：步骤一 -> 填充主键、身份、编码、名称、状态与版本号并返回。</p>
     *
     * @param id      档案主键
     * @param code    档案编码
     * @param name    名称
     * @param status  状态
     * @param version 版本号
     * @return 加工厂主档实体
     */
    private static PartnerArchiveEntity buildArchive(Long id,
                                                     String code,
                                                     String name,
                                                     int status,
                                                     int version) {
        PartnerArchiveEntity entity = new PartnerArchiveEntity();
        entity.setId(id);
        entity.setArchiveType(PartnerArchiveEnum.FACTORY.getValue());
        entity.setCode(code);
        entity.setName(name);
        entity.setShortName(name);
        entity.setEmail("factory@example.com");
        entity.setContactName("陈厂长");
        entity.setContactPhone("13800138000");
        entity.setAddress("佛山市顺德区");
        entity.setStatus(status);
        entity.setVersion(version);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return entity;
    }

    /**
     * 构造测试用加工厂扩展实体。
     *
     * <p>执行流程：步骤一 -> 填充主键、交接点、版本号与默认排产标记并返回。</p>
     *
     * @param id            加工厂主键
     * @param handoverPoint 交接点值
     * @param version       扩展版本号
     * @return 加工厂扩展实体
     */
    private static PartnerFactoryEntity buildExtension(Long id, Integer handoverPoint, int version) {
        PartnerFactoryEntity entity = new PartnerFactoryEntity();
        entity.setId(id);
        entity.setHandoverPoint(handoverPoint);
        entity.setApsIdx(0);
        entity.setIsAutoAps(0);
        entity.setSendRefuse(0);
        entity.setReturnRefuse(0);
        entity.setIsGroupSchedule(0);
        entity.setIsFactorySchedule(0);
        entity.setIsGenCustomer(0);
        entity.setVersion(version);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return entity;
    }

    /**
     * 构造单目标的专用动作请求体。
     *
     * <p>执行流程：步骤一 -> 装配单个 Target 的主键、主档版本与扩展版本并返回。</p>
     *
     * @param id               加工厂主键
     * @param version          主表版本号
     * @param extensionVersion 扩展表版本号
     * @return 专用批量动作请求体
     */
    private static PartnerFactoryActionDTO buildActionTargets(Long id, int version, int extensionVersion) {
        PartnerFactoryActionDTO.Target target = new PartnerFactoryActionDTO.Target();
        target.setId(id);
        target.setVersion(version);
        target.setExtensionVersion(extensionVersion);
        PartnerFactoryActionDTO dto = new PartnerFactoryActionDTO();
        dto.setTargets(List.of(target));
        return dto;
    }

    /**
     * 构造单条加工厂导入行包装对象。
     *
     * <p>执行流程：步骤一 -> 填入行号与名称、编码、交接点文本并返回。</p>
     *
     * @param rowNumber     物理行号
     * @param name          加工厂名称
     * @param code          加工厂编码
     * @param handoverPoint 交接点文字
     * @return 导入行包装对象
     */
    private static ExcelImportRowDTO<PartnerFactoryImportDTO> buildImportRow(int rowNumber,
                                                                             String name,
                                                                             String code,
                                                                             String handoverPoint) {
        PartnerFactoryImportDTO data = new PartnerFactoryImportDTO();
        data.setName(name);
        data.setCode(code);
        data.setHandoverPoint(handoverPoint);
        ExcelImportRowDTO<PartnerFactoryImportDTO> row = new ExcelImportRowDTO<>();
        row.setRowNumber(rowNumber);
        row.setData(data);
        return row;
    }

    /**
     * 为导入预检与落库测试配置加工类型与发票类型只读字典替身。
     *
     * <p>执行流程：步骤一 -> 模拟 dictDao 返回两个字典目录 ->
     * 步骤二 -> 模拟 dictDataDao 返回加工类型“车缝”“洗水”与发票类型“增值税专票”。</p>
     */
    private void stubImportDicts() {
        DictEntity factoryTypeDict = new DictEntity();
        factoryTypeDict.setId(DICT_ID_FACTORY_TYPE);
        factoryTypeDict.setDictCode(PartnerFactoryEnum.DICT_FACTORY_TYPE);

        DictEntity invoiceTypeDict = new DictEntity();
        invoiceTypeDict.setId(DICT_ID_INVOICE_TYPE);
        invoiceTypeDict.setDictCode(PartnerFactoryEnum.DICT_INVOICE_TYPE);

        when(dictDao.selectList(any())).thenReturn(List.of(factoryTypeDict, invoiceTypeDict));
        when(dictDao.selectByCode(PartnerFactoryEnum.DICT_FACTORY_TYPE)).thenReturn(factoryTypeDict);
        when(dictDao.selectByCode(PartnerFactoryEnum.DICT_INVOICE_TYPE)).thenReturn(invoiceTypeDict);
        when(partnerFactoryTypeService.lockAndValidateTypeIds(anyList()))
                .thenAnswer(invocation -> new ArrayList<>(invocation.getArgument(0)));

        DictDataEntity sewingType = new DictDataEntity();
        sewingType.setId(TYPE_ID_1);
        sewingType.setDictId(DICT_ID_FACTORY_TYPE);
        sewingType.setDataLabel("车缝");
        sewingType.setDataValue("SEWING");
        sewingType.setDisabledFlag(false);

        DictDataEntity washType = new DictDataEntity();
        washType.setId(TYPE_ID_2);
        washType.setDictId(DICT_ID_FACTORY_TYPE);
        washType.setDataLabel("洗水");
        washType.setDataValue("WASH");
        washType.setDisabledFlag(false);

        DictDataEntity invoiceData = new DictDataEntity();
        invoiceData.setId(INVOICE_TYPE_ID_1);
        invoiceData.setDictId(DICT_ID_INVOICE_TYPE);
        invoiceData.setDataLabel("增值税专票");
        invoiceData.setDataValue("VAT_SPECIAL");
        invoiceData.setDisabledFlag(false);

        when(dictDataDao.selectList(any())).thenReturn(List.of(sewingType, washType, invoiceData));
    }

    /**
     * 设置当前测试线程的认证用户与权限上下文。
     *
     * <p>执行流程：步骤一 -> 绑定测试用户替身 -> 步骤二 -> 注入操作权与字段授权列表。</p>
     *
     * @param userId      用户主键 ID
     * @param adminFlag   是否超级管理员
     * @param permissions 操作权限码列表
     * @param fieldGrants 字段权限授权列表
     */
    private static void setCurrentUser(long userId,
                                       boolean adminFlag,
                                       List<String> permissions,
                                       List<UserPermission.FieldGrant> fieldGrants) {
        RequestUtil.remove();
        RequestUtil.setRequestUser(new StubRequestUser(userId, adminFlag));
        UserPermission userPermission = new UserPermission();
        userPermission.setPermissionList(permissions);
        userPermission.setFieldPermissions(fieldGrants);
        RequestUtil.setPermissionSource(() -> userPermission);
    }

    /**
     * 构造单条字段权限授权项。
     *
     * <p>执行流程：步骤一 -> 填充资源编码、字段编码及查看/修改开关并返回。</p>
     *
     * @param resource 资源编码
     * @param field    字段编码
     * @param canView  是否可查看
     * @param canEdit  是否可修改
     * @return 字段权限授权项
     */
    private static UserPermission.FieldGrant grant(String resource, String field, boolean canView, boolean canEdit) {
        UserPermission.FieldGrant item = new UserPermission.FieldGrant();
        item.setResourceCode(resource);
        item.setFieldCode(field);
        item.setCanView(canView);
        item.setCanEdit(canEdit);
        return item;
    }

    /**
     * 将 SQL 中连续空白折叠为单空格，便于稳定断言动态 SQL 结构。
     *
     * <p>执行流程：步骤一 -> 拆分空白并重新以单空格拼接。</p>
     *
     * @param sql 原始 SQL 字符串
     * @return 归一化 SQL 字符串
     */
    private static String normalizeSql(String sql) {
        return Arrays.stream(sql.trim().split("\\s+"))
                .reduce((left, right) -> left + " " + right)
                .orElse("");
    }

    /**
     * 供 FieldRequestAdvice 离线单测使用的内存 HTTP 输入消息。
     *
     * @author lzl
     * @since 2026/12/23
     */
    private static final class SimpleHttpInputMessage implements HttpInputMessage {

        /** 请求体 UTF-8 字节数组。 */
        private final byte[] bytes;

        /**
         * 构造内存 HTTP 输入消息。
         *
         * <p>执行流程：步骤一 -> 将 JSON 字符串按 UTF-8 编码存入字节数组。</p>
         *
         * @param json JSON 字符串
         */
        private SimpleHttpInputMessage(String json) {
            this.bytes = json.getBytes(StandardCharsets.UTF_8);
        }

        /**
         * 返回请求体输入流。
         *
         * <p>执行流程：步骤一 -> 将内存字节数组包装为输入流返回。</p>
         *
         * @return 字节输入流
         */
        @Override
        public InputStream getBody() {
            return new ByteArrayInputStream(bytes);
        }

        /**
         * 返回空 HTTP 请求头。
         *
         * <p>执行流程：步骤一 -> 创建并返回空 HttpHeaders。</p>
         *
         * @return HTTP 请求头
         */
        @Override
        public HttpHeaders getHeaders() {
            return new HttpHeaders();
        }
    }

    /**
     * 测试用认证用户替身。
     *
     * @author lzl
     * @since 2026/12/23
     */
    private static final class StubRequestUser implements RequestUser {

        /** 用户主键 ID。 */
        private final long id;

        /** 超级管理员标记。 */
        private final boolean administratorFlag;

        /**
         * 构造测试认证用户替身。
         *
         * <p>执行流程：步骤一 -> 保存用户主键与超级管理员标识。</p>
         *
         * @param id                用户主键
         * @param administratorFlag 是否超管
         */
        private StubRequestUser(long id, boolean administratorFlag) {
            this.id = id;
            this.administratorFlag = administratorFlag;
        }

        @Override
        public Long getId() {
            return id;
        }

        @Override
        public String getUserName() {
            return "测试用户";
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

    /**
     * 验证 B06 加工厂档案外发工序有序去重保存、历史停用回显与保留、跨模块查询权门禁及按 processId 筛选。
     *
     * <p>执行流程：步骤一 -> 新建加工厂传入乱序重复启用外发工序验证按首次选择顺序去重落库，新选停用项被拒绝 ->
     * 步骤二 -> 查询列表验证具备完整权限时按原序返回名称并给停用项追加“（已停用）”，无外发工序查询权时隐藏并拒绝按 processId 筛选 ->
     * 步骤三 -> 编辑加工厂其他字段省略 processIds 时保留历史停用项且无需外发工序查询权；无查询权显式提交空集合或非空列表直接抛 30005。</p>
     */
    @Test
    void b06OutsourceProcessOrderRetentionPermissionAndExportContract() {
        long opEnabled1 = 4933058779095901001L;
        long opEnabled2 = 4933058779095901002L;
        long opDisabled = 4933058779095901003L;

        ProcessOutsourceEntity e1 = new ProcessOutsourceEntity();
        e1.setId(opEnabled1);
        e1.setCode("001");
        e1.setName("烫画加工");
        e1.setStatus(ProcessEnums.EnableStatus.ENABLED.getValue());
        ProcessOutsourceEntity e2 = new ProcessOutsourceEntity();
        e2.setId(opEnabled2);
        e2.setCode("002");
        e2.setName("激光裁剪");
        e2.setStatus(ProcessEnums.EnableStatus.ENABLED.getValue());
        ProcessOutsourceEntity e3 = new ProcessOutsourceEntity();
        e3.setId(opDisabled);
        e3.setCode("cost-01");
        e3.setName("旧绣花加工");
        e3.setStatus(ProcessEnums.EnableStatus.DISABLED.getValue());

        // 1. 新建有序去重保存，新选已停用外发工序直接拒绝
        PartnerFactoryAddDTO createDto = buildValidCreateDTO();
        createDto.setProcessIds(List.of(opEnabled2, opEnabled1, opEnabled2));
        when(processOutsourceDao.selectList(any())).thenReturn(List.of(e1, e2));
        when(partnerArchiveService.generateCode(PartnerArchiveEnum.FACTORY)).thenReturn("PF2612240001");
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY)).thenReturn(List.of());
        when(partnerFactoryTypeService.lockAndValidateTypeIds(any())).thenReturn(List.of());
        when(partnerArchiveService.create(any(PartnerArchiveEntity.class), any())).thenReturn(FACTORY_ID_1);
        when(partnerFactoryDao.insert(any(PartnerFactoryEntity.class))).thenReturn(1);

        factoryService.create(createDto);
        ArgumentCaptor<PartnerFactoryEntity> extCaptor = ArgumentCaptor.forClass(PartnerFactoryEntity.class);
        verify(partnerFactoryDao).insert(extCaptor.capture());
        assertEquals(List.of(opEnabled2, opEnabled1), extCaptor.getValue().getProcessIds());

        PartnerFactoryAddDTO createDisabledDto = buildValidCreateDTO();
        createDisabledDto.setProcessIds(List.of(opDisabled));
        when(processOutsourceDao.selectList(any())).thenReturn(List.of(e3));
        BusinessException disabledAddEx = assertThrows(BusinessException.class,
                () -> factoryService.create(createDisabledDto));
        assertEquals(UserErrorCode.PARAM_ERROR, disabledAddEx.getErrorCode());

        // 2. 列表回显有序名称与停用标注；无外发工序查询权隐藏且拒绝按 processId 筛选
        PartnerFactoryVO pageVo = new PartnerFactoryVO();
        pageVo.setId(FACTORY_ID_1);
        pageVo.setCode("PF2612240001");
        pageVo.setName("顺德厂");
        pageVo.setProcessIds(List.of(opDisabled, opEnabled1));
        when(partnerFactoryDao.queryPage(any(Page.class), any(PartnerFactoryQueryDTO.class)))
                .thenReturn(List.of(pageVo));
        when(processOutsourceDao.selectList(any())).thenReturn(List.of(e1, e3));
        setCurrentUser(OPERATOR_ID, false,
                List.of("partner:factory:query", ProcessEnums.PERM_OUTSOURCE_QUERY),
                List.of(
                        grant("partnerFactory", "processIds", true, false),
                        grant(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "name", true, false)
                ));
        PartnerFactoryQueryDTO pageQuery = new PartnerFactoryQueryDTO();
        pageQuery.setPageNum(1L);
        pageQuery.setPageSize(10L);
        pageQuery.setProcessId(opEnabled1);
        PageResult<PartnerFactoryVO> withPermResult = factoryService.queryPage(pageQuery);
        assertEquals(List.of(opDisabled, opEnabled1), withPermResult.getList().get(0).getProcessIds());
        assertEquals(List.of("旧绣花加工（已停用）", "烫画加工"), withPermResult.getList().get(0).getProcessNames());

        // 无外发工序查询权：筛选 processId 直接报 30005；无筛选分页隐藏 processIds/processNames
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:query"), List.of(
                grant("partnerFactory", "processIds", true, true)
        ));
        BusinessException noFilterPermEx = assertThrows(BusinessException.class, () -> factoryService.queryPage(pageQuery));
        assertEquals(UserErrorCode.NO_PERMISSION, noFilterPermEx.getErrorCode());

        PartnerFactoryVO pageVoNoPerm = new PartnerFactoryVO();
        pageVoNoPerm.setId(FACTORY_ID_1);
        pageVoNoPerm.setProcessIds(List.of(opDisabled, opEnabled1));
        when(partnerFactoryDao.queryPage(any(Page.class), any(PartnerFactoryQueryDTO.class)))
                .thenReturn(List.of(pageVoNoPerm));
        PartnerFactoryQueryDTO plainQuery = new PartnerFactoryQueryDTO();
        plainQuery.setPageNum(1L);
        plainQuery.setPageSize(10L);
        PageResult<PartnerFactoryVO> noPermResult = factoryService.queryPage(plainQuery);
        assertNull(noPermResult.getList().get(0).getProcessIds());
        assertNull(noPermResult.getList().get(0).getProcessNames());

        // 3. 无外发工序查询权时：编辑其他字段省略 processIds 保留历史停用项；显式提交 [] 直接抛 30005
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:update"), List.of(
                grant("partnerFactory", "remark", true, true),
                grant("partnerFactory", "processIds", true, true)
        ));
        PartnerArchiveEntity beforeArchive = buildArchive(FACTORY_ID_1, "PF2612240001", "顺德厂", 1, 1);
        PartnerFactoryEntity beforeExt = buildExtension(FACTORY_ID_1, 2, 1);
        beforeExt.setProcessIds(List.of(opDisabled, opEnabled1));
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 1)).thenReturn(beforeArchive);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(beforeExt);
        when(partnerArchiveService.queryCategoryIds(FACTORY_ID_1)).thenReturn(List.of());
        when(partnerFactoryTypeDao.selectList(any())).thenReturn(List.of());

        PartnerFactoryUpdateDTO omitProcessUpdate = new PartnerFactoryUpdateDTO();
        omitProcessUpdate.setId(FACTORY_ID_1);
        omitProcessUpdate.setVersion(1);
        omitProcessUpdate.setExtensionVersion(1);
        omitProcessUpdate.setRemark("仅改备注");
        RequestUtil.recordSubmittedProperties(omitProcessUpdate, Set.of("id", "version", "extensionVersion", "remark"));
        factoryService.update(omitProcessUpdate);
        verify(partnerFactoryDao, never()).update(any(PartnerFactoryEntity.class), any());

        PartnerFactoryUpdateDTO explicitClearWithoutPerm = new PartnerFactoryUpdateDTO();
        explicitClearWithoutPerm.setId(FACTORY_ID_1);
        explicitClearWithoutPerm.setVersion(1);
        explicitClearWithoutPerm.setExtensionVersion(1);
        explicitClearWithoutPerm.setProcessIds(List.of());
        RequestUtil.recordSubmittedProperties(explicitClearWithoutPerm,
                Set.of("id", "version", "extensionVersion", "processIds"));
        BusinessException clearNoPermEx = assertThrows(BusinessException.class,
                () -> factoryService.update(explicitClearWithoutPerm));
        assertEquals(UserErrorCode.NO_PERMISSION, clearNoPermEx.getErrorCode());
    }

    /**
     * 验证 T3B（B06）加工厂生产节点多选绑定、按增删差异更新、隐藏跨部门节点保护、反查过滤、版本推进及权限撤权契约。
     *
     * <p>执行流程：步骤一 -> 建厂绑定甲乙节点并验证先锁厂后按升序锁节点、按范围校验、预生雪花主键写入 ->
     * 步骤二 -> 反查甲/乙节点验证两厂按可见范围回显，移除甲后仍可按乙查两厂，仅关联变化推进主表版本且不重复发批量审计 ->
     * 步骤三 -> 验证跨部门隐藏节点在只读回显中省略、编辑其他字段或调整可见节点时绝对不清空，尝试直接增删隐藏节点被拒 ->
     * 步骤四 -> 验证增删同键、批内重复键、失效节点、空差异、并发版本冲突、无权访问/反查越界节点及导入保留既有关系。</p>
     */
    @Test
    void t3bFactoryApsNodeRelationDiffRetentionPermissionAndReverseLookupContract() {
        long nodeA = 5933058779095901001L;
        long nodeB = 5933058779095901002L;
        long nodeC = 5933058779095901003L;
        long hiddenNodeD = 5933058779095901004L;

        ApsNodeEntity entityA = buildApsNodeEntity(nodeA, "裁剪");
        ApsNodeEntity entityB = buildApsNodeEntity(nodeB, "车缝");
        ApsNodeEntity entityC = buildApsNodeEntity(nodeC, "整烫");
        ApsNodeEntity entityHiddenD = buildApsNodeEntity(hiddenNodeD, "跨部门洗水");
        ApsNodeVO voA = buildApsNodeVo(nodeA, "裁剪");
        ApsNodeVO voB = buildApsNodeVo(nodeB, "车缝");
        ApsNodeVO voC = buildApsNodeVo(nodeC, "整烫");

        // 1. 新建加工厂 A 绑定 [乙, 甲]，验证按固定锁序（先 partner_archive 后 aps_node 升序）锁检并批量写入
        PartnerFactoryAddDTO createFactoryA = buildValidCreateDTO();
        createFactoryA.setNodeIds(List.of(nodeB, nodeA));
        when(partnerArchiveService.generateCode(PartnerArchiveEnum.FACTORY)).thenReturn("PF2612280001");
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY)).thenReturn(List.of());
        when(partnerFactoryTypeService.lockAndValidateTypeIds(any())).thenReturn(List.of());
        when(apsNodeDao.lockNodes(List.of(nodeA, nodeB))).thenReturn(List.of(entityA, entityB));
        when(apsNodeService.queryReferences(List.of(nodeA, nodeB), null)).thenReturn(List.of(voA, voB));
        when(partnerArchiveService.create(any(PartnerArchiveEntity.class), any())).thenReturn(FACTORY_ID_1);
        when(partnerFactoryDao.insert(any(PartnerFactoryEntity.class))).thenReturn(1);
        when(partnerFactoryDao.insertNodes(eq(FACTORY_ID_1), anyList(), eq(OPERATOR_ID), any())).thenReturn(2);

        Long createdId = factoryService.create(createFactoryA);
        assertEquals(FACTORY_ID_1, createdId);
        InOrder createOrder = inOrder(partnerArchiveService, apsNodeDao, apsNodeService, partnerFactoryDao);
        createOrder.verify(partnerArchiveService).lockIdentityRange(PartnerArchiveEnum.FACTORY);
        createOrder.verify(apsNodeDao).lockNodes(List.of(nodeA, nodeB));
        createOrder.verify(apsNodeService).queryReferences(List.of(nodeA, nodeB), null);
        createOrder.verify(partnerFactoryDao).insertNodes(eq(FACTORY_ID_1), anyList(), eq(OPERATOR_ID), any());

        // 2. 新建重复键拒绝且全部不写
        PartnerFactoryAddDTO dupCreate = buildValidCreateDTO();
        dupCreate.setNodeIds(List.of(nodeA, nodeA));
        BusinessException dupCreateEx = assertThrows(BusinessException.class, () -> factoryService.create(dupCreate));
        assertEquals(UserErrorCode.PARAM_ERROR, dupCreateEx.getErrorCode());

        // 3. 按乙节点反查两家工厂（工厂 A 绑甲+乙+跨部门丁，工厂 B 绑乙），验证只回显可见节点、隐藏跨部门丁
        setCurrentUser(OPERATOR_ID, false,
                List.of("partner:factory:query", "partner:factory:update", ApsNodeEntity.PERM_QUERY),
                List.of(
                        grant("partnerFactory", "nodeIds", true, true),
                        grant("partnerFactory", "remark", true, true),
                        grant(ApsNodeEntity.RESOURCE, "name", true, false)
                ));
        PartnerFactoryVO voFactory1 = new PartnerFactoryVO();
        voFactory1.setId(FACTORY_ID_1);
        voFactory1.setName("顺德一厂");
        PartnerFactoryVO voFactory2 = new PartnerFactoryVO();
        voFactory2.setId(FACTORY_ID_2);
        voFactory2.setName("顺德二厂");

        PartnerFactoryDao.FactoryNodeRow rowF1A = buildFactoryNodeRow(1L, FACTORY_ID_1, nodeA);
        PartnerFactoryDao.FactoryNodeRow rowF1B = buildFactoryNodeRow(2L, FACTORY_ID_1, nodeB);
        PartnerFactoryDao.FactoryNodeRow rowF1Hidden = buildFactoryNodeRow(3L, FACTORY_ID_1, hiddenNodeD);
        PartnerFactoryDao.FactoryNodeRow rowF2B = buildFactoryNodeRow(4L, FACTORY_ID_2, nodeB);

        when(apsNodeService.queryReferences(List.of(nodeB), null)).thenReturn(List.of(voB));
        when(partnerFactoryDao.queryPage(any(Page.class), any(PartnerFactoryQueryDTO.class)))
                .thenReturn(List.of(voFactory1, voFactory2));
        when(partnerFactoryDao.queryNodeIds(List.of(FACTORY_ID_1, FACTORY_ID_2)))
                .thenReturn(List.of(rowF1A, rowF1B, rowF1Hidden, rowF2B));
        when(apsNodeService.queryReferences(List.of(nodeA, nodeB, hiddenNodeD), null))
                .thenReturn(List.of(voA, voB));

        PartnerFactoryQueryDTO lookupByB = new PartnerFactoryQueryDTO();
        lookupByB.setPageNum(1L);
        lookupByB.setPageSize(10L);
        lookupByB.setNodeId(nodeB);
        PageResult<PartnerFactoryVO> lookupRes = factoryService.queryPage(lookupByB);
        assertEquals(2, lookupRes.getList().size());
        assertEquals(List.of(nodeA, nodeB), lookupRes.getList().get(0).getNodeIds());
        assertEquals(List.of("裁剪", "车缝"), lookupRes.getList().get(0).getNodeNames());
        assertEquals(List.of(nodeB), lookupRes.getList().get(1).getNodeIds());
        assertEquals(List.of("车缝"), lookupRes.getList().get(1).getNodeNames());

        // 4. 仅移除甲并新增丙：验证仅删甲、仅插丙、原样保留乙与跨部门隐藏丁，推进主表版本(force=true)且不重复发批量审计
        PartnerArchiveEntity beforeArchive = buildArchive(FACTORY_ID_1, "PF2612280001", "顺德一厂", 1, 2);
        PartnerFactoryEntity beforeExt = buildExtension(FACTORY_ID_1, 2, 3);
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 2)).thenReturn(beforeArchive);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(beforeExt);
        when(partnerArchiveService.queryCategoryIds(FACTORY_ID_1)).thenReturn(List.of());
        when(partnerFactoryTypeDao.selectList(any())).thenReturn(List.of());
        when(apsNodeDao.lockNodes(List.of(nodeA, nodeC))).thenReturn(List.of(entityA, entityC));
        when(apsNodeService.queryReferences(List.of(nodeA, nodeC), null)).thenReturn(List.of(voA, voC));
        when(partnerFactoryDao.queryNodeIds(List.of(FACTORY_ID_1)))
                .thenReturn(List.of(rowF1A, rowF1B, rowF1Hidden));
        when(partnerFactoryDao.deleteNodes(eq(FACTORY_ID_1), eq(List.of(nodeA)), eq(OPERATOR_ID), any())).thenReturn(1);
        when(partnerFactoryDao.insertNodes(eq(FACTORY_ID_1), anyList(), eq(OPERATOR_ID), any())).thenReturn(1);

        PartnerFactoryUpdateDTO diffUpdate = new PartnerFactoryUpdateDTO();
        diffUpdate.setId(FACTORY_ID_1);
        diffUpdate.setVersion(2);
        diffUpdate.setExtensionVersion(3);
        diffUpdate.setAddedNodeIds(List.of(nodeC));
        diffUpdate.setRemovedNodeIds(List.of(nodeA));
        RequestUtil.recordSubmittedProperties(diffUpdate,
                Set.of("id", "version", "extensionVersion", "addedNodeIds", "removedNodeIds"));
        factoryService.update(diffUpdate);

        // 验证仅删甲、第 2 次插节点仅插丙，绝不触碰乙或隐藏节点丁
        verify(partnerFactoryDao).deleteNodes(eq(FACTORY_ID_1), eq(List.of(nodeA)), eq(OPERATOR_ID), any());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PartnerFactoryDao.FactoryNodeRow>> insertCaptor = ArgumentCaptor.forClass(List.class);
        verify(partnerFactoryDao, times(2)).insertNodes(eq(FACTORY_ID_1), insertCaptor.capture(), eq(OPERATOR_ID), any());
        assertEquals(List.of(nodeC), insertCaptor.getValue().stream().map(PartnerFactoryDao.FactoryNodeRow::getNodeId).toList());
        // 仅节点关联变化时强制推进主表版本（由切面记录受控版本快照审计，绝不重复发批量审计）
        verify(partnerArchiveService).update(eq(beforeArchive), any(PartnerArchiveEntity.class), isNull(), eq(true));
        verify(partnerArchiveService, never()).publishBatchAuditEvent(any(), any(), any(), any(), any());

        // 5. 无权看到隐藏丁的人仅改备注，或传空差异 []：保留全部既有关系且不写 partner_factory_node
        PartnerFactoryUpdateDTO remarkOnly = new PartnerFactoryUpdateDTO();
        remarkOnly.setId(FACTORY_ID_1);
        remarkOnly.setVersion(2);
        remarkOnly.setExtensionVersion(3);
        remarkOnly.setRemark("仅修改备注不碰节点");
        RequestUtil.recordSubmittedProperties(remarkOnly, Set.of("id", "version", "extensionVersion", "remark"));
        factoryService.update(remarkOnly);
        verify(partnerFactoryDao, times(1)).deleteNodes(anyLong(), anyList(), anyLong(), any());

        PartnerFactoryUpdateDTO emptyDelta = new PartnerFactoryUpdateDTO();
        emptyDelta.setId(FACTORY_ID_1);
        emptyDelta.setVersion(2);
        emptyDelta.setExtensionVersion(3);
        emptyDelta.setAddedNodeIds(List.of());
        emptyDelta.setRemovedNodeIds(List.of());
        RequestUtil.recordSubmittedProperties(emptyDelta,
                Set.of("id", "version", "extensionVersion", "addedNodeIds", "removedNodeIds"));
        factoryService.update(emptyDelta);
        verify(partnerFactoryDao, times(1)).deleteNodes(anyLong(), anyList(), anyLong(), any());

        // 6. 同键同时增删、重复键、跨部门无权节点、已删除失效节点及版本冲突全部拒绝且不写库
        PartnerFactoryUpdateDTO sameKeyBoth = new PartnerFactoryUpdateDTO();
        sameKeyBoth.setId(FACTORY_ID_1);
        sameKeyBoth.setVersion(2);
        sameKeyBoth.setExtensionVersion(3);
        sameKeyBoth.setAddedNodeIds(List.of(nodeA));
        sameKeyBoth.setRemovedNodeIds(List.of(nodeA));
        RequestUtil.recordSubmittedProperties(sameKeyBoth,
                Set.of("id", "version", "extensionVersion", "addedNodeIds", "removedNodeIds"));
        BusinessException sameKeyEx = assertThrows(BusinessException.class, () -> factoryService.update(sameKeyBoth));
        assertEquals(UserErrorCode.PARAM_ERROR, sameKeyEx.getErrorCode());

        PartnerFactoryUpdateDTO dupRemove = new PartnerFactoryUpdateDTO();
        dupRemove.setId(FACTORY_ID_1);
        dupRemove.setVersion(2);
        dupRemove.setExtensionVersion(3);
        dupRemove.setRemovedNodeIds(List.of(nodeA, nodeA));
        RequestUtil.recordSubmittedProperties(dupRemove,
                Set.of("id", "version", "extensionVersion", "removedNodeIds"));
        BusinessException dupRemoveEx = assertThrows(BusinessException.class, () -> factoryService.update(dupRemove));
        assertEquals(UserErrorCode.PARAM_ERROR, dupRemoveEx.getErrorCode());

        // 尝试删除跨部门隐藏节点丁：lockNodes 命中但 queryReferences 过滤为空 -> 拒绝
        when(apsNodeDao.lockNodes(List.of(hiddenNodeD))).thenReturn(List.of(entityHiddenD));
        when(apsNodeService.queryReferences(List.of(hiddenNodeD), null)).thenReturn(List.of());
        PartnerFactoryUpdateDTO removeHidden = new PartnerFactoryUpdateDTO();
        removeHidden.setId(FACTORY_ID_1);
        removeHidden.setVersion(2);
        removeHidden.setExtensionVersion(3);
        removeHidden.setRemovedNodeIds(List.of(hiddenNodeD));
        RequestUtil.recordSubmittedProperties(removeHidden,
                Set.of("id", "version", "extensionVersion", "removedNodeIds"));
        BusinessException removeHiddenEx = assertThrows(BusinessException.class, () -> factoryService.update(removeHidden));
        assertEquals(UserErrorCode.PARAM_ERROR, removeHiddenEx.getErrorCode());

        // 尝试绑定已删除/失效节点：lockNodes 返回空 -> 拒绝
        long deletedNodeId = 5933058779095901999L;
        when(apsNodeDao.lockNodes(List.of(deletedNodeId))).thenReturn(List.of());
        PartnerFactoryUpdateDTO addDeleted = new PartnerFactoryUpdateDTO();
        addDeleted.setId(FACTORY_ID_1);
        addDeleted.setVersion(2);
        addDeleted.setExtensionVersion(3);
        addDeleted.setAddedNodeIds(List.of(deletedNodeId));
        RequestUtil.recordSubmittedProperties(addDeleted,
                Set.of("id", "version", "extensionVersion", "addedNodeIds"));
        BusinessException addDeletedEx = assertThrows(BusinessException.class, () -> factoryService.update(addDeleted));
        assertEquals(UserErrorCode.PARAM_ERROR, addDeletedEx.getErrorCode());

        // 并发版本冲突：lock 抛 AUTHORIZATION_CONFLICT -> 不写节点关系
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, 99))
                .thenThrow(new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "版本冲突"));
        PartnerFactoryUpdateDTO staleVersion = new PartnerFactoryUpdateDTO();
        staleVersion.setId(FACTORY_ID_1);
        staleVersion.setVersion(99);
        staleVersion.setExtensionVersion(3);
        staleVersion.setAddedNodeIds(List.of(nodeC));
        RequestUtil.recordSubmittedProperties(staleVersion,
                Set.of("id", "version", "extensionVersion", "addedNodeIds"));
        BusinessException staleEx = assertThrows(BusinessException.class, () -> factoryService.update(staleVersion));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, staleEx.getErrorCode());

        // 7. 反查越界/不存在节点返回 DATA_NOT_EXIST；撤权后隐藏 nodeIds/nodeNames 且反查与写节点均报 NO_PERMISSION
        PartnerFactoryQueryDTO lookupHidden = new PartnerFactoryQueryDTO();
        lookupHidden.setPageNum(1L);
        lookupHidden.setPageSize(10L);
        lookupHidden.setNodeId(hiddenNodeD);
        BusinessException hiddenLookupEx = assertThrows(BusinessException.class,
                () -> factoryService.queryPage(lookupHidden));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, hiddenLookupEx.getErrorCode());

        // 撤销 aps:node:query 权限：普通列表省略 nodeIds/nodeNames，按 nodeId 反查报 30005，显式提交节点差异报 30005
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:query", "partner:factory:update"), List.of(
                grant("partnerFactory", "nodeIds", true, true),
                grant(ApsNodeEntity.RESOURCE, "name", true, false)
        ));
        BusinessException noNodePermLookup = assertThrows(BusinessException.class,
                () -> factoryService.queryPage(lookupByB));
        assertEquals(UserErrorCode.NO_PERMISSION, noNodePermLookup.getErrorCode());

        PartnerFactoryVO voNoPerm = new PartnerFactoryVO();
        voNoPerm.setId(FACTORY_ID_1);
        when(partnerFactoryDao.queryPage(any(Page.class), any(PartnerFactoryQueryDTO.class)))
                .thenReturn(List.of(voNoPerm));
        PartnerFactoryQueryDTO plainPage = new PartnerFactoryQueryDTO();
        plainPage.setPageNum(1L);
        plainPage.setPageSize(10L);
        PageResult<PartnerFactoryVO> clippedPage = factoryService.queryPage(plainPage);
        assertNull(clippedPage.getList().get(0).getNodeIds());
        assertNull(clippedPage.getList().get(0).getNodeNames());

        PartnerFactoryUpdateDTO noPermDelta = new PartnerFactoryUpdateDTO();
        noPermDelta.setId(FACTORY_ID_1);
        noPermDelta.setVersion(2);
        noPermDelta.setExtensionVersion(3);
        noPermDelta.setAddedNodeIds(List.of(nodeC));
        RequestUtil.recordSubmittedProperties(noPermDelta,
                Set.of("id", "version", "extensionVersion", "addedNodeIds"));
        BusinessException noPermDeltaEx = assertThrows(BusinessException.class,
                () -> factoryService.update(noPermDelta));
        assertEquals(UserErrorCode.NO_PERMISSION, noPermDeltaEx.getErrorCode());

        // 验证整个测试中未触碰任何多余写入：删节点仅执行了第 4 步 1 次，插节点仅执行了第 1 步与第 4 步共 2 次，且绝不调用 aps_node_ref 写入
        verify(partnerFactoryDao, times(1)).deleteNodes(anyLong(), anyList(), anyLong(), any());
        verify(partnerFactoryDao, times(2)).insertNodes(anyLong(), anyList(), anyLong(), any());
        verify(apsNodeDao, never()).insertRefs(anyList(), anyLong(), any());
        verify(apsNodeDao, never()).softDeleteRefs(anyLong(), anyInt(), any(), anyLong(), any());

        // 8. 导入更新已有加工厂时未传生产节点关系，绝不触发 deleteNodes 或 insertNodes，原样保留既有关系
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        PartnerFactoryImportDTO importRow = new PartnerFactoryImportDTO();
        importRow.setCode("PF2612280001");
        importRow.setName("顺德一厂");
        importRow.setExtendStr1("导入改备注");
        PartnerArchiveEntity importExisting = buildArchive(FACTORY_ID_1, "PF2612280001", "顺德一厂", 1, 2);
        PartnerFactoryEntity importExt = buildExtension(FACTORY_ID_1, 2, 3);
        when(partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY)).thenReturn(List.of(importExisting));
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID_1, null)).thenReturn(importExisting);
        when(partnerFactoryDao.lockExtension(FACTORY_ID_1)).thenReturn(importExt);
        factoryService.saveImported(List.of(importRow));
        verify(partnerFactoryDao, times(1)).deleteNodes(anyLong(), anyList(), anyLong(), any());
        verify(partnerFactoryDao, times(2)).insertNodes(anyLong(), anyList(), anyLong(), any());
    }

    /** 构造生产节点实体测试样本。 */
    private static ApsNodeEntity buildApsNodeEntity(Long id, String name) {
        ApsNodeEntity entity = new ApsNodeEntity();
        entity.setId(id);
        entity.setName(name);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return entity;
    }

    /** 构造生产节点视图测试样本。 */
    private static ApsNodeVO buildApsNodeVo(Long id, String name) {
        ApsNodeVO vo = new ApsNodeVO();
        vo.setId(id);
        vo.setName(name);
        return vo;
    }

    /** 构造加工厂生产节点关联行测试样本。 */
    private static PartnerFactoryDao.FactoryNodeRow buildFactoryNodeRow(Long rowId, Long factoryId, Long nodeId) {
        PartnerFactoryDao.FactoryNodeRow row = new PartnerFactoryDao.FactoryNodeRow();
        row.setId(rowId);
        row.setFactoryId(factoryId);
        row.setNodeId(nodeId);
        return row;
    }

    /** 仅供单元测试隔离注册 processGroup.name 的极简桩模型。 */
    @FieldResource(value = ProcessEnums.RESOURCE_PROCESS_GROUP, name = "工序组档案", purpose = FieldResource.Purpose.OUTPUT)
    private static final class StubProcessGroupVO {

        /** 工序组名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 1)
        private String name;
    }

    /** 仅供单元测试隔离注册 processOperation.code/name 的极简桩模型。 */
    @FieldResource(value = ProcessEnums.RESOURCE_PROCESS_OPERATION, name = "工序档案", purpose = FieldResource.Purpose.OUTPUT)
    private static final class StubProcessOperationVO {

        /** 工序编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true, order = 1)
        private String code;

        /** 工序名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 2)
        private String name;
    }

    /** 仅供单元测试隔离注册 materialCategory.name 的极简桩模型。 */
    @FieldResource(value = "materialCategory", name = "物料分类", purpose = FieldResource.Purpose.OUTPUT)
    private static final class StubMaterialCategoryVO {

        /** 物料分类名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 1)
        private String name;
    }
}
