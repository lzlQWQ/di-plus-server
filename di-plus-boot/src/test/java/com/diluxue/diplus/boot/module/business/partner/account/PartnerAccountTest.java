package com.diluxue.diplus.boot.module.business.partner.account;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.serializer.LongJsonSerializer;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldRequestAdvice;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.boot.module.business.partner.account.constant.PartnerAccountEnum;
import com.diluxue.diplus.boot.module.business.partner.account.controller.admin.PartnerAccountController;
import com.diluxue.diplus.boot.module.business.partner.account.dao.PartnerAccountDao;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountAddDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.entity.PartnerAccountEntity;
import com.diluxue.diplus.boot.module.business.partner.account.domain.vo.PartnerAccountVO;
import com.diluxue.diplus.boot.module.business.partner.account.service.PartnerAccountService;
import com.diluxue.diplus.boot.module.business.partner.account.service.impl.PartnerAccountServiceImpl;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.bank.controller.admin.PartnerBankController;
import com.diluxue.diplus.boot.module.business.partner.bank.dao.PartnerBankDao;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.PartnerBankAddDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.PartnerBankUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.query.PartnerBankQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.entity.PartnerBankEntity;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.vo.PartnerBankVO;
import com.diluxue.diplus.boot.module.business.partner.bank.service.PartnerBankService;
import com.diluxue.diplus.boot.module.business.partner.bank.service.impl.PartnerBankServiceImpl;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 往来单位银行目录与收款账户核心业务、字段权限、路由隔离、并发版本、批量回滚及 XML SQL 单元测试。
 *
 * @author lzl
 * @since 2026/12/23
 */
class PartnerAccountTest {

    /** 加工厂测试档案主键（超过 JS 安全整数边界，核对字符串精度无损）。 */
    private static final long FACTORY_ID = 1933058779095904256L;

    /** 供应商测试档案主键。 */
    private static final long SUPPLIER_ID = 1933058779095904257L;

    /** 测试银行目录主键一。 */
    private static final long BANK_ID_1 = 2933058779095904301L;

    /** 测试银行目录主键二。 */
    private static final long BANK_ID_2 = 2933058779095904302L;

    /** 测试收款账户主键一。 */
    private static final long ACCOUNT_ID_1 = 3933058779095904401L;

    /** 测试收款账户主键二。 */
    private static final long ACCOUNT_ID_2 = 3933058779095904402L;

    /** 当前测试操作用户主键。 */
    private static final long OPERATOR_ID = 1001L;

    /** 模拟银行目录 DAO。 */
    private PartnerBankDao partnerBankDao;

    /** 模拟收款账户 DAO。 */
    private PartnerAccountDao partnerAccountDao;

    /** 模拟共用档案服务。 */
    private PartnerArchiveService partnerArchiveService;

    /** 模拟银行目录服务（用于收款账户服务依赖隔离）。 */
    private PartnerBankService mockPartnerBankService;

    /** 真实构造的银行目录与收款账户字段权限注册表。 */
    private FieldAccess fieldAccess;

    /** 被测银行目录服务实现。 */
    private PartnerBankServiceImpl bankService;

    /** 被测收款账户服务实现。 */
    private PartnerAccountServiceImpl accountService;

    /**
     * 初始化 MyBatis-Plus 实体元数据，支持离线单测构造 LambdaWrapper。
     *
     * <p>执行流程：步骤一 -> 注册银行目录、收款账户与主档实体的 TableInfo 元数据。</p>
     */
    @BeforeAll
    static void initEntityMeta() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "partner-account-test");
        TableInfoHelper.initTableInfo(assistant, PartnerBankEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerAccountEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerArchiveEntity.class);
    }

    /**
     * 初始化每个测试用例所需的依赖替身、字段权限注册表及被测服务。
     *
     * <p>执行流程：步骤一 -> 注册银行目录与收款账户全部受控模型 ->
     * 步骤二 -> 构造服务实例并注入父类 baseMapper 与默认管理员上下文。</p>
     */
    @BeforeEach
    void setUp() {
        partnerBankDao = mock(PartnerBankDao.class);
        partnerAccountDao = mock(PartnerAccountDao.class);
        partnerArchiveService = mock(PartnerArchiveService.class);
        mockPartnerBankService = mock(PartnerBankService.class);

        fieldAccess = new FieldAccess(
                PartnerBankVO.class,
                PartnerBankAddDTO.class,
                PartnerBankUpdateDTO.class,
                PartnerAccountVO.class,
                PartnerAccountAddDTO.class,
                PartnerAccountUpdateDTO.class
        );

        bankService = new PartnerBankServiceImpl(fieldAccess, org.mockito.Mockito.mock(com.diluxue.diplus.boot.module.system.user.service.UserService.class));
        ReflectionTestUtils.setField(bankService, "baseMapper", partnerBankDao);
        ReflectionTestUtils.setField(bankService, "entityClass", PartnerBankEntity.class);
        ReflectionTestUtils.setField(bankService, "mapperClass", PartnerBankDao.class);

        accountService = new PartnerAccountServiceImpl(partnerArchiveService, mockPartnerBankService, fieldAccess, org.mockito.Mockito.mock(com.diluxue.diplus.boot.module.system.user.service.UserService.class));
        ReflectionTestUtils.setField(accountService, "baseMapper", partnerAccountDao);
        ReflectionTestUtils.setField(accountService, "entityClass", PartnerAccountEntity.class);
        ReflectionTestUtils.setField(accountService, "mapperClass", PartnerAccountDao.class);

        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
    }

    /**
     * 清理当前线程上下文，避免用例间互相影响。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove() 清理用户与权限上下文。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证银行目录与收款账户全部模型注册、资源定义及字段权限序列化过滤契约。
     *
     * <p>执行流程：步骤一 -> 核对 FieldAccess 目录中已登记 partnerBank 与 partnerAccount 全部定义 ->
     * 步骤二 -> 切换为仅具备部分查看权的普通账号并序列化 PartnerAccountVO ->
     * 步骤三 -> 断言授权字段保留、无权字段省略、长整型 ID 序列化为字符串。</p>
     */
    @Test
    void fieldAccessRegistrationAndViewFilterContract() throws Exception {
        assertNotNull(fieldAccess.definition("partnerBank", "bankName"));
        assertTrue(fieldAccess.definition("partnerBank", "bankName").editable());
        assertFalse(fieldAccess.definition("partnerBank", "createTime").editable());
        assertNotNull(fieldAccess.definition("partnerAccount", "payee"));
        assertTrue(fieldAccess.definition("partnerAccount", "status").editable());
        assertFalse(fieldAccess.definition("partnerAccount", "externalSync").editable());

        // 普通账号仅获授 bankName 查看权，无 bankAccount 与 payee 查看权
        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:accountQuery"), List.of(
                grant("partnerAccount", "bankName", true, false)
        ));

        ObjectMapper mapper = new ObjectMapper();
        SimpleModule longModule = new SimpleModule();
        longModule.addSerializer(Long.class, LongJsonSerializer.INSTANCE);
        mapper.registerModule(longModule);
        mapper.registerModule(FieldAccess.jacksonModule(() -> fieldAccess));

        PartnerAccountVO vo = new PartnerAccountVO();
        vo.setId(ACCOUNT_ID_1);
        vo.setArchiveId(SUPPLIER_ID);
        vo.setVersion(2);
        vo.setPayee("隐藏户名");
        vo.setBankId(BANK_ID_1);
        vo.setBankName("中国工商银行深圳分行");
        vo.setBankAccount("6222021001234567");
        vo.setExternalSync(0);

        JsonNode tree = mapper.readTree(mapper.writeValueAsString(vo));
        assertEquals(String.valueOf(ACCOUNT_ID_1), tree.get("id").asText());
        assertEquals(String.valueOf(SUPPLIER_ID), tree.get("archiveId").asText());
        assertEquals(String.valueOf(BANK_ID_1), tree.get("bankId").asText());
        assertEquals("中国工商银行深圳分行", tree.get("bankName").asText());
        assertFalse(tree.has("payee"));
        assertFalse(tree.has("bankAccount"));
        assertFalse(tree.has("externalSync"));
    }

    /**
     * 验证控制器路由路径与权限码逐字对齐菜单脚本，并确认加工厂与供应商路由严格分离。
     *
     * <p>执行流程：步骤一 -> 反射检查 PartnerBankController 全部路由与权限码 ->
     * 步骤二 -> 反射检查 PartnerAccountController 加工厂与供应商全部 10 个路由与权限码。</p>
     */
    @Test
    void controllerRoutesAndPermissionsStrictlyMatchMenus() throws Exception {
        assertPermission(PartnerBankController.class, "queryPage", new Class<?>[]{PartnerBankQueryDTO.class},
                new String[]{"partner:bank:query"}, SaMode.AND);
        assertPermission(PartnerBankController.class, "create", new Class<?>[]{PartnerBankAddDTO.class},
                new String[]{"partner:bank:create"}, SaMode.AND);
        assertPermission(PartnerBankController.class, "delete", new Class<?>[]{PartnerBankUpdateDTO.class},
                new String[]{"partner:bank:delete"}, SaMode.AND);

        assertPermission(PartnerAccountController.class, "queryFactoryAccounts", new Class<?>[]{Long.class},
                new String[]{"partner:factory:accountQuery"}, SaMode.AND);
        assertPermission(PartnerAccountController.class, "createFactoryAccounts", new Class<?>[]{PartnerAccountAddDTO.class},
                new String[]{"partner:factory:accountCreate"}, SaMode.AND);
        assertPermission(PartnerAccountController.class, "updateFactoryAccounts", new Class<?>[]{PartnerAccountUpdateDTO.class},
                new String[]{"partner:factory:accountUpdate"}, SaMode.AND);
        assertPermission(PartnerAccountController.class, "deleteFactoryAccounts", new Class<?>[]{PartnerAccountUpdateDTO.class},
                new String[]{"partner:factory:accountDelete"}, SaMode.AND);
        assertPermission(PartnerAccountController.class, "updateFactoryAccountsStatus", new Class<?>[]{PartnerAccountUpdateDTO.class},
                new String[]{"partner:factory:accountEnable", "partner:factory:accountDisable"}, SaMode.OR);

        assertPermission(PartnerAccountController.class, "querySupplierAccounts", new Class<?>[]{Long.class},
                new String[]{"partner:supplier:accountQuery"}, SaMode.AND);
        assertPermission(PartnerAccountController.class, "createSupplierAccounts", new Class<?>[]{PartnerAccountAddDTO.class},
                new String[]{"partner:supplier:accountCreate"}, SaMode.AND);
        assertPermission(PartnerAccountController.class, "updateSupplierAccounts", new Class<?>[]{PartnerAccountUpdateDTO.class},
                new String[]{"partner:supplier:accountUpdate"}, SaMode.AND);
        assertPermission(PartnerAccountController.class, "deleteSupplierAccounts", new Class<?>[]{PartnerAccountUpdateDTO.class},
                new String[]{"partner:supplier:accountDelete"}, SaMode.AND);
        assertPermission(PartnerAccountController.class, "updateSupplierAccountsStatus", new Class<?>[]{PartnerAccountUpdateDTO.class},
                new String[]{"partner:supplier:accountEnable", "partner:supplier:accountDisable"}, SaMode.OR);

        assertEquals("/factory/{id}/accounts",
                PartnerAccountController.class.getMethod("queryFactoryAccounts", Long.class).getAnnotation(GetMapping.class).value()[0]);
        assertEquals("/supplier/{id}/accounts",
                PartnerAccountController.class.getMethod("querySupplierAccounts", Long.class).getAnnotation(GetMapping.class).value()[0]);
        assertEquals("/factory/accounts",
                PartnerAccountController.class.getMethod("createFactoryAccounts", PartnerAccountAddDTO.class).getAnnotation(PostMapping.class).value()[0]);
        assertEquals("/supplier/accounts",
                PartnerAccountController.class.getMethod("updateSupplierAccounts", PartnerAccountUpdateDTO.class).getAnnotation(PutMapping.class).value()[0]);
        assertEquals("/supplier/accounts",
                PartnerAccountController.class.getMethod("deleteSupplierAccounts", PartnerAccountUpdateDTO.class).getAnnotation(DeleteMapping.class).value()[0]);
        assertEquals("/factory/accounts/status",
                PartnerAccountController.class.getMethod("updateFactoryAccountsStatus", PartnerAccountUpdateDTO.class).getAnnotation(PutMapping.class).value()[0]);
    }

    /**
     * 验证银行目录查询、新建保留前导零以及引用检查拦截删除。
     *
     * <p>执行流程：步骤一 -> 测试银行新建保留代码与行号前导零及无权字段忽略 ->
     * 步骤二 -> 测试银行删除锁行后命中引用拒绝、版本冲突拒绝与无引用逻辑删除成功 ->
     * 步骤三 -> 测试分页查询正常映射并返回受控视图。</p>
     */
    @Test
    void bankCreatePreservesLeadingZerosAndDeleteChecksReferences() {
        // 仅授予 bankName 与 bankCode 修改权，不授予 bankNumber 修改权
        setCurrentUser(OPERATOR_ID, false, List.of("partner:bank:create", "partner:bank:delete"), List.of(
                grant("partnerBank", "bankName", true, true),
                grant("partnerBank", "bankCode", true, true),
                grant("partnerBank", "bankNumber", true, false)
        ));

        when(partnerBankDao.insert(any(PartnerBankEntity.class))).thenAnswer(invocation -> {
            PartnerBankEntity entity = invocation.getArgument(0);
            entity.setId(BANK_ID_1);
            return 1;
        });

        PartnerBankAddDTO addDTO = new PartnerBankAddDTO();
        addDTO.setBankName("  中国农业银行  ");
        addDTO.setBankCode(" 00103 ");
        addDTO.setBankNumber("0001030099");

        Long createdId = bankService.create(addDTO);
        assertEquals(BANK_ID_1, createdId);

        ArgumentCaptor<PartnerBankEntity> insertCaptor = ArgumentCaptor.forClass(PartnerBankEntity.class);
        verify(partnerBankDao).insert(insertCaptor.capture());
        assertEquals("中国农业银行", insertCaptor.getValue().getBankName());
        assertEquals("00103", insertCaptor.getValue().getBankCode());
        assertNull(insertCaptor.getValue().getBankNumber());

        // 存在有效账户引用（含 bank_id 关联或遗留三项组合）时拒绝删除
        PartnerBankEntity lockedBank = buildBank(BANK_ID_1, "中国农业银行", "00103", "0001030099", 2);
        when(partnerBankDao.lockById(BANK_ID_1)).thenReturn(lockedBank);
        when(partnerBankDao.hasReferences(lockedBank)).thenReturn(true);

        PartnerBankUpdateDTO deleteDTO = new PartnerBankUpdateDTO();
        deleteDTO.setId(BANK_ID_1);
        deleteDTO.setVersion(2);

        BusinessException refError = assertThrows(BusinessException.class, () -> bankService.delete(deleteDTO));
        assertEquals(UserErrorCode.PARAM_ERROR, refError.getErrorCode());
        verify(partnerBankDao, never()).logicDelete(anyLong(), anyInt(), anyLong(), any());

        // 版本过期时拒绝删除
        PartnerBankUpdateDTO staleDelete = new PartnerBankUpdateDTO();
        staleDelete.setId(BANK_ID_1);
        staleDelete.setVersion(1);
        BusinessException versionError = assertThrows(BusinessException.class, () -> bankService.delete(staleDelete));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, versionError.getErrorCode());

        // 无引用且版本匹配时正常逻辑删除
        when(partnerBankDao.hasReferences(lockedBank)).thenReturn(false);
        when(partnerBankDao.logicDelete(eq(BANK_ID_1), eq(2), eq(OPERATOR_ID), any())).thenReturn(1);
        bankService.delete(deleteDTO);
        verify(partnerBankDao).logicDelete(eq(BANK_ID_1), eq(2), eq(OPERATOR_ID), any());

        // 分页查询按名称/代码/行号执行并返回视图
        Page<PartnerBankEntity> pageData = new Page<>(1, 10);
        pageData.setTotal(1);
        pageData.setRecords(List.of(lockedBank));
        when(partnerBankDao.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(pageData);

        PartnerBankQueryDTO query = new PartnerBankQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(10L);
        query.setBankName("农业");
        query.setBankCode("00103");
        PageResult<PartnerBankVO> pageResult = bankService.queryPage(query);
        assertEquals(1L, pageResult.getTotal());
        assertEquals("00103", pageResult.getList().get(0).getBankCode());
    }

    /**
     * 验证新增收款账户默认停用（无启用权允许建停用户）、直接启用须验启用权与状态修改权、账号去空白与连字符。
     *
     * <p>执行流程：步骤一 -> 以仅有新建权无启用权账号创建含空格与连字符账号的新户，验证归一化与默认停用 ->
     * 步骤二 -> 同一账号试图直接设为启用（status=1），验证抛出 30005 NO_PERMISSION ->
     * 步骤三 -> 仅空格和连字符账号验证抛出 30001 PARAM_ERROR。</p>
     */
    @Test
    void createAccountDefaultsDisabledNormalizesAccountAndGuardsDirectEnable() {
        PartnerArchiveEntity factoryArchive = buildArchive(FACTORY_ID, PartnerArchiveEnum.FACTORY, 3, null, null);
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID, 3)).thenReturn(factoryArchive);
        when(partnerAccountDao.insert(any(PartnerAccountEntity.class))).thenAnswer(call -> {
            call.<PartnerAccountEntity>getArgument(0).setId(ACCOUNT_ID_1);
            return 1;
        });

        // 仅授工厂账户新建权与基础可写字段权，不授 accountEnable 与 status 修改权
        setCurrentUser(OPERATOR_ID, false, List.of(PartnerAccountService.PERM_FACTORY_ACCOUNT_CREATE), List.of(
                grant("partnerAccount", "payee", true, true),
                grant("partnerAccount", "bankName", true, true),
                grant("partnerAccount", "bankCode", true, true),
                grant("partnerAccount", "bankNumber", true, true),
                grant("partnerAccount", "bankAccount", true, true),
                grant("partnerAccount", "accountType", true, true)
        ));

        PartnerAccountAddDTO.Row row = new PartnerAccountAddDTO.Row();
        row.setPayee("  示例加工厂户名  ");
        row.setBankName("  招商银行深圳高新园支行 ");
        row.setBankCode("00308");
        row.setBankNumber("0030858401");
        row.setBankAccount(" 6225 - 8801  2345-6789 ");
        row.setAccountType(PartnerAccountEnum.ACCOUNT_TYPE_PUBLIC);
        // 夹带无权修改的 remark 应被安全忽略
        row.setRemark("无权备注");

        PartnerAccountAddDTO addDTO = new PartnerAccountAddDTO();
        addDTO.setArchiveId(FACTORY_ID);
        addDTO.setVersion(3);
        addDTO.setExtensionVersion(2);
        addDTO.setRows(List.of(row));

        var response = new PartnerAccountController(accountService).createFactoryAccounts(addDTO);
        assertTrue(response.getOk());
        assertEquals(List.of(Long.toString(ACCOUNT_ID_1)), response.getData());
        verify(partnerArchiveService).lockExtensionVersion(PartnerArchiveEnum.FACTORY, FACTORY_ID, 2);

        ArgumentCaptor<PartnerAccountEntity> entityCaptor = ArgumentCaptor.forClass(PartnerAccountEntity.class);
        verify(partnerAccountDao).insert(entityCaptor.capture());
        PartnerAccountEntity inserted = entityCaptor.getValue();
        assertEquals(FACTORY_ID, inserted.getArchiveId());
        assertEquals("示例加工厂户名", inserted.getPayee());
        assertEquals("招商银行深圳高新园支行", inserted.getBankName());
        assertEquals("00308", inserted.getBankCode());
        assertEquals("0030858401", inserted.getBankNumber());
        assertEquals("6225880123456789", inserted.getBankAccount());
        assertEquals(PartnerAccountEnum.ACCOUNT_TYPE_PUBLIC, inserted.getAccountType());
        assertEquals(PartnerAccountEnum.STATUS_DISABLED, inserted.getStatus());
        assertNull(inserted.getRemark());
        verify(partnerArchiveService).publishBatchAuditEvent(
                eq(PartnerArchiveEnum.FACTORY), eq(FACTORY_ID), eq(DataChangeLogActionEnum.INSERT), anyString(), eq(List.of()));

        // 无启用权直接传 status=1 必须拒绝 30005
        PartnerAccountAddDTO.Row enableRow = new PartnerAccountAddDTO.Row();
        enableRow.setPayee("示例加工厂户名");
        enableRow.setBankName("招商银行");
        enableRow.setBankAccount("6225-8801-0001");
        enableRow.setAccountType(PartnerAccountEnum.ACCOUNT_TYPE_PRIVATE);
        enableRow.setStatus(PartnerAccountEnum.STATUS_ENABLED);

        PartnerAccountAddDTO directEnableDTO = new PartnerAccountAddDTO();
        directEnableDTO.setArchiveId(FACTORY_ID);
        directEnableDTO.setVersion(3);
        directEnableDTO.setExtensionVersion(2);
        directEnableDTO.setRows(List.of(enableRow));

        BusinessException noEnablePerm = assertThrows(BusinessException.class,
                () -> accountService.create(PartnerArchiveEnum.FACTORY, directEnableDTO));
        assertEquals(UserErrorCode.NO_PERMISSION, noEnablePerm.getErrorCode());

        // 账号仅含空白和连字符时归一化为空，必须抛出 30001 参数错误
        PartnerAccountAddDTO.Row blankAccountRow = new PartnerAccountAddDTO.Row();
        blankAccountRow.setPayee("示例加工厂户名");
        blankAccountRow.setBankName("招商银行");
        blankAccountRow.setBankAccount("  - -  \t - ");
        blankAccountRow.setAccountType(PartnerAccountEnum.ACCOUNT_TYPE_PRIVATE);

        PartnerAccountAddDTO blankAccountDTO = new PartnerAccountAddDTO();
        blankAccountDTO.setArchiveId(FACTORY_ID);
        blankAccountDTO.setVersion(3);
        blankAccountDTO.setExtensionVersion(2);
        blankAccountDTO.setRows(List.of(blankAccountRow));

        BusinessException blankError = assertThrows(BusinessException.class,
                () -> accountService.create(PartnerArchiveEnum.FACTORY, blankAccountDTO));
        assertEquals(UserErrorCode.PARAM_ERROR, blankError.getErrorCode());
    }

    /**
     * 验证嵌套行 JSON 反序列化拦截未知身份切换属性、忽略只读属性，并按实际提交字段合并原行及换选银行目录快照。
     *
     * <p>执行流程：步骤一 -> 验证顶层夹带 archiveType 被 FieldRequestAdvice 报 30001 拦截 ->
     * 步骤二 -> 验证嵌套行夹带 archiveType 经 @JsonAnySetter 触发服务层 30001 拒绝 ->
     * 步骤三 -> 验证嵌套行仅传 bankId 与 remark=null 时重读新银行目录快照、清空 remark 且保留未提交与无权字段。</p>
     */
    @Test
    void nestedRowRejectsIdentityTamperingAndMergesBankSnapshotAndExplicitNull() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        FieldRequestAdvice advice = new FieldRequestAdvice(fieldAccess, mapper);
        Method createMethod = PartnerAccountController.class.getMethod("createFactoryAccounts", PartnerAccountAddDTO.class);
        MethodParameter parameter = new MethodParameter(createMethod, 0);

        // 1. 顶层请求体夹带 archiveType 企图切换身份，必须被 FieldRequestAdvice 返回 30001 拒绝
        String tamperedTopJson = "{\"archiveId\":\"1933058779095904256\",\"version\":1,\"archiveType\":1,\"rows\":[]}";
        HttpInputMessage tamperedMsg = new SimpleHttpInputMessage(tamperedTopJson);
        BusinessException topRejected = assertThrows(BusinessException.class,
                () -> advice.beforeBodyRead(tamperedMsg, parameter, PartnerAccountAddDTO.class, MappingJackson2HttpMessageConverter.class));
        assertEquals(UserErrorCode.PARAM_ERROR, topRejected.getErrorCode());

        // 2. 嵌套行夹带未知键 archiveType，经 Jackson @JsonAnySetter 捕获并被服务层以 30001 拒绝
        String tamperedRowJson = "{\"archiveId\":\"" + FACTORY_ID + "\",\"version\":1,\"rows\":[{\"payee\":\"A\",\"archiveType\":1}]}";
        PartnerAccountAddDTO parsedTampered = mapper.readValue(tamperedRowJson, PartnerAccountAddDTO.class);
        BusinessException rowRejected = assertThrows(BusinessException.class,
                () -> accountService.create(PartnerArchiveEnum.FACTORY, parsedTampered));
        assertEquals(UserErrorCode.PARAM_ERROR, rowRejected.getErrorCode());

        // 3. 嵌套行更新：换选银行目录重读快照、显式清空 remark、忽略同资源只读 externalSync 与无修改权的 payee
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:accountUpdate"), List.of(
                grant("partnerAccount", "payee", true, false),
                grant("partnerAccount", "bankName", true, true),
                grant("partnerAccount", "bankCode", true, true),
                grant("partnerAccount", "bankNumber", true, true),
                grant("partnerAccount", "remark", true, true)
        ));

        PartnerArchiveEntity factoryArchive = buildArchive(FACTORY_ID, PartnerArchiveEnum.FACTORY, 2, null, null);
        PartnerAccountEntity lockedAccount = buildAccount(ACCOUNT_ID_1, FACTORY_ID, "原户名", BANK_ID_1,
                "旧银行", "001", "0001", "62220001", PartnerAccountEnum.ACCOUNT_TYPE_PUBLIC,
                PartnerAccountEnum.STATUS_DISABLED, PartnerAccountEnum.EXTERNAL_SYNC_LOCAL, 5);
        lockedAccount.setRemark("旧备注");
        PartnerBankEntity newBank = buildBank(BANK_ID_2, "中国建设银行总行", "00105", "0001050008", 1);

        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID, 2)).thenReturn(factoryArchive);
        when(partnerAccountDao.lockRows(FACTORY_ID, List.of(ACCOUNT_ID_1))).thenReturn(List.of(lockedAccount));
        when(mockPartnerBankService.lockById(BANK_ID_2)).thenReturn(newBank);
        when(partnerAccountDao.update(any(PartnerAccountEntity.class), any(Wrapper.class))).thenReturn(1);

        String updateJson = "{"
                + "\"archiveId\":\"" + FACTORY_ID + "\","
                + "\"version\":2,"
                + "\"extensionVersion\":1,"
                + "\"rows\":[{"
                + "\"id\":\"" + ACCOUNT_ID_1 + "\","
                + "\"version\":5,"
                + "\"payee\":\"企图越权改户名\","
                + "\"bankId\":\"" + BANK_ID_2 + "\","
                + "\"bankName\":\"客户端伪造银行名\","
                + "\"remark\":null,"
                + "\"externalSync\":1"
                + "}]}";
        PartnerAccountUpdateDTO updateDTO = mapper.readValue(updateJson, PartnerAccountUpdateDTO.class);

        // 普通接口必须拒绝银行修改，只有财务审核服务可提交差异。
        assertThrows(BusinessException.class, () -> accountService.update(PartnerArchiveEnum.FACTORY, updateDTO));
        verify(partnerAccountDao, never()).update(any(PartnerAccountEntity.class), any(Wrapper.class));
        accountService.applyReview(PartnerArchiveEnum.FACTORY, updateDTO, null);
        verify(partnerArchiveService, times(2)).lockExtensionVersion(PartnerArchiveEnum.FACTORY, FACTORY_ID, 1);

        ArgumentCaptor<PartnerAccountEntity> patchCaptor = ArgumentCaptor.forClass(PartnerAccountEntity.class);
        verify(partnerAccountDao).update(patchCaptor.capture(), any(Wrapper.class));
        PartnerAccountEntity patch = patchCaptor.getValue();
        // 无修改权的 payee 不得出现在 patch 中
        assertNull(patch.getPayee());
        // 换选银行按目录快照写回，忽略客户端伪造银行名，保留前导零
        assertEquals(BANK_ID_2, patch.getBankId());
        assertEquals("中国建设银行总行", patch.getBankName());
        assertEquals("00105", patch.getBankCode());
        assertEquals("0001050008", patch.getBankNumber());
        assertEquals(5, patch.getVersion());
    }

    /**
     * 验证批量更新、删除与启停的跨档、应用边界、版本和状态检查，任一行有误均不写入。
     *
     * <p>执行流程：步骤一 -> 批量更新包含一行正常与一行版本过期，验证整批拒绝且无任何写库 ->
     * 步骤二 -> 禁止跨档及开放应用夹带外部账户或外部父档写入 ->
     * 步骤三 -> 启停校验重复同态拒绝、精确权限分离和强制财务复核。</p>
     */
    @Test
    void batchRejectsStaleVersionCrossArchiveExternalSyncAndDuplicateStatusAtomically() {
        PartnerArchiveEntity factoryArchive = buildArchive(FACTORY_ID, PartnerArchiveEnum.FACTORY, 4, null, null);
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID, 4)).thenReturn(factoryArchive);

        PartnerAccountEntity account1 = buildAccount(ACCOUNT_ID_1, FACTORY_ID, "户名1", null,
                "招商银行", null, null, "62220001", PartnerAccountEnum.ACCOUNT_TYPE_PUBLIC,
                PartnerAccountEnum.STATUS_DISABLED, PartnerAccountEnum.EXTERNAL_SYNC_LOCAL, 1);
        PartnerAccountEntity account2 = buildAccount(ACCOUNT_ID_2, FACTORY_ID, "户名2", null,
                "交通银行", null, null, "62220002", PartnerAccountEnum.ACCOUNT_TYPE_PRIVATE,
                PartnerAccountEnum.STATUS_DISABLED, PartnerAccountEnum.EXTERNAL_SYNC_LOCAL, 3);

        // 1. 批内第二行版本号过期（提交 2 实际 3），整批拒绝，第一行不得被修改
        when(partnerAccountDao.lockRows(FACTORY_ID, List.of(ACCOUNT_ID_1, ACCOUNT_ID_2)))
                .thenReturn(List.of(account1, account2));

        PartnerAccountUpdateDTO.Row r1 = new PartnerAccountUpdateDTO.Row();
        r1.setId(ACCOUNT_ID_1);
        r1.setVersion(1);
        r1.setPayee("改户名1");
        PartnerAccountUpdateDTO.Row r2 = new PartnerAccountUpdateDTO.Row();
        r2.setId(ACCOUNT_ID_2);
        r2.setVersion(2);
        r2.setPayee("改户名2");

        PartnerAccountUpdateDTO batchUpdate = new PartnerAccountUpdateDTO();
        batchUpdate.setArchiveId(FACTORY_ID);
        batchUpdate.setVersion(4);
        batchUpdate.setExtensionVersion(2);
        batchUpdate.setRows(List.of(r1, r2));

        BusinessException staleErr = assertThrows(BusinessException.class,
                () -> accountService.update(PartnerArchiveEnum.FACTORY, batchUpdate));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, staleErr.getErrorCode());
        verify(partnerAccountDao, never()).update(any(), any());
        verify(partnerArchiveService, never()).publishBatchAuditEvent(any(), any(), any(), any(), any());

        // 2. 跨档 ID（lockRows 未命中第二条）整批拒绝
        when(partnerAccountDao.lockRows(FACTORY_ID, List.of(ACCOUNT_ID_1, ACCOUNT_ID_2)))
                .thenReturn(List.of(account1));
        PartnerAccountUpdateDTO deleteCross = buildTargetOnlyDTO(FACTORY_ID, 4, null, ACCOUNT_ID_1, 1, ACCOUNT_ID_2, 3);
        BusinessException crossErr = assertThrows(BusinessException.class,
                () -> accountService.delete(PartnerArchiveEnum.FACTORY, deleteCross));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, crossErr.getErrorCode());
        verify(partnerAccountDao, never()).logicDelete(anyLong(), anyLong(), anyInt(), anyLong(), any());

        // 3. 模拟应用代办人有完整权限，仍不得夹带外部账户删除。
        RequestUtil.setOpenAccount(401L);
        PartnerAccountEntity externalAccount = buildAccount(ACCOUNT_ID_2, FACTORY_ID, "外部户", null,
                "中国银行", null, null, "62220009", PartnerAccountEnum.ACCOUNT_TYPE_PUBLIC,
                PartnerAccountEnum.STATUS_DISABLED, PartnerAccountEnum.EXTERNAL_SYNC_REMOTE, 3);
        when(partnerAccountDao.lockRows(FACTORY_ID, List.of(ACCOUNT_ID_1, ACCOUNT_ID_2)))
                .thenReturn(List.of(account1, externalAccount));

        BusinessException externalErr = assertThrows(BusinessException.class,
                () -> accountService.delete(PartnerArchiveEnum.FACTORY, deleteCross));
        assertEquals(UserErrorCode.NO_PERMISSION, externalErr.getErrorCode());
        verify(partnerAccountDao, never()).logicDelete(anyLong(), anyLong(), anyInt(), anyLong(), any());

        // 4. 主档带有外部来源时，应用不得绕过父档限制。
        PartnerArchiveEntity externalSupplier = buildArchive(SUPPLIER_ID, PartnerArchiveEnum.SUPPLIER, 1, "TENANT_A", "SRC_99");
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 1)).thenReturn(externalSupplier);
        PartnerAccountUpdateDTO supplierDelete = buildTargetOnlyDTO(SUPPLIER_ID, 1, null, ACCOUNT_ID_1, 1);
        BusinessException externalSupplierErr = assertThrows(BusinessException.class,
                () -> accountService.delete(PartnerArchiveEnum.SUPPLIER, supplierDelete));
        assertEquals(UserErrorCode.NO_PERMISSION, externalSupplierErr.getErrorCode());

        // 5. 切回普通本地用户，分别验证启停权限、前置状态与财务复核。
        setCurrentUser(OPERATOR_ID, false, List.of(PartnerAccountService.PERM_FACTORY_ACCOUNT_DISABLE), List.of(
                grant("partnerAccount", "status", true, true)
        ));
        PartnerAccountUpdateDTO enableOnlyOne = buildTargetOnlyDTO(FACTORY_ID, 4, PartnerAccountEnum.STATUS_ENABLED, ACCOUNT_ID_1, 1);
        BusinessException wrongStatusPerm = assertThrows(BusinessException.class,
                () -> accountService.changeStatus(PartnerArchiveEnum.FACTORY, enableOnlyOne));
        assertEquals(UserErrorCode.NO_PERMISSION, wrongStatusPerm.getErrorCode());

        // 授予启用权，但批内第二行已经处于启用态，整批拒绝且第一行也不更新
        setCurrentUser(OPERATOR_ID, false, List.of(PartnerAccountService.PERM_FACTORY_ACCOUNT_ENABLE), List.of(
                grant("partnerAccount", "status", true, true)
        ));
        PartnerAccountEntity alreadyEnabled = buildAccount(ACCOUNT_ID_2, FACTORY_ID, "已启用户", null,
                "交通银行", null, null, "62220002", PartnerAccountEnum.ACCOUNT_TYPE_PRIVATE,
                PartnerAccountEnum.STATUS_ENABLED, PartnerAccountEnum.EXTERNAL_SYNC_LOCAL, 3);
        when(partnerAccountDao.lockRows(FACTORY_ID, List.of(ACCOUNT_ID_1, ACCOUNT_ID_2)))
                .thenReturn(List.of(account1, alreadyEnabled));
        PartnerAccountUpdateDTO dupEnable = buildTargetOnlyDTO(FACTORY_ID, 4, PartnerAccountEnum.STATUS_ENABLED, ACCOUNT_ID_1, 1, ACCOUNT_ID_2, 3);
        BusinessException dupStateErr = assertThrows(BusinessException.class,
                () -> accountService.changeStatus(PartnerArchiveEnum.FACTORY, dupEnable));
        assertEquals(UserErrorCode.PARAM_ERROR, dupStateErr.getErrorCode());
        verify(partnerAccountDao, never()).updateStatus(any(), anyInt(), anyInt());

        // 即使全部停用且有批量启用权也不能跳过复核
        when(partnerAccountDao.lockRows(FACTORY_ID, List.of(ACCOUNT_ID_1, ACCOUNT_ID_2)))
                .thenReturn(List.of(account1, account2));
        assertThrows(BusinessException.class, () -> accountService.changeStatus(PartnerArchiveEnum.FACTORY, dupEnable));
        verify(partnerAccountDao, never()).updateStatus(any(), anyInt(), anyInt());
    }

    /**
     * 执行流程：外部父档及外部账户 -> 普通账号只读时无写入 -> 取得备注修改权后可保存且保留来源 -> 敏感项仍拒绝直改。
     */
    @Test
    void importedAccountKeepsSourceAndRespectsLocalWriteGrants() {
        // 外部父档和外部账户各自携带来源，不能只放开父档限制。
        var supplier = buildArchive(SUPPLIER_ID, PartnerArchiveEnum.SUPPLIER, 2, "TENANT_A", "SUP-A");
        // 使用停用测试行，测试时不发生账户启用或付款行为。
        var account = buildAccount(ACCOUNT_ID_1, SUPPLIER_ID, "演练户", null, "示例银行", null, null, "0001",
                PartnerAccountEnum.ACCOUNT_TYPE_PUBLIC, PartnerAccountEnum.STATUS_DISABLED, PartnerAccountEnum.EXTERNAL_SYNC_REMOTE, 5);
        // 同步键只能由持久化行提供。
        account.setSourceId("REMOTE-A");
        // 仅允许访问演示供应商下本条记录。
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 2)).thenReturn(supplier);
        when(partnerAccountDao.lockRows(SUPPLIER_ID, List.of(ACCOUNT_ID_1))).thenReturn(List.of(account));
        // 输入只修改备注。
        var update = buildTargetOnlyDTO(SUPPLIER_ID, 2, null, ACCOUNT_ID_1, 5);
        update.getRows().getFirst().setRemark("同权备注");
        // 只读字段由服务层忽略，不更新时间或发布成功审计。
        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:accountUpdate"),
                List.of(grant("partnerAccount", "remark", true, false)));
        accountService.update(PartnerArchiveEnum.SUPPLIER, update);
        verify(partnerAccountDao, never()).update(any(), any());
        verify(partnerArchiveService, never()).publishBatchAuditEvent(any(), any(), any(), any(), any());
        // 授予同一账号备注修改权后，检查实际持久化条件仍包括待审限制和原始同步标志。
        setCurrentUser(OPERATOR_ID, false, List.of("partner:supplier:accountUpdate"),
                List.of(grant("partnerAccount", "remark", true, true)));
        when(partnerAccountDao.update(any(PartnerAccountEntity.class), any(Wrapper.class))).thenAnswer(call -> {
            // 只允许备注与版本进入补丁，敏感或来源资料不得回写。
            var patch = call.getArgument(0, PartnerAccountEntity.class);
            assertEquals("同权备注", patch.getRemark());
            assertEquals(5, patch.getVersion());
            assertNull(patch.getExternalSync());
            assertNull(patch.getSourceId());
            assertNull(patch.getBankAccount());
            // 先解析表达式再核对占位参数，避免只看方法返回值漏掉固定的本地行筛选。
            var condition = call.getArgument(1, LambdaUpdateWrapper.class);
            var where = condition.getCustomSqlSegment();
            assertTrue(where.contains("external_sync") && where.contains("partner_account_change") && where.contains("approved = 0"), where);
            assertTrue(condition.getParamNameValuePairs().containsValue(PartnerAccountEnum.EXTERNAL_SYNC_REMOTE));
            return 1;
        });
        accountService.update(PartnerArchiveEnum.SUPPLIER, update);
        // 混入敏感字段应整行拒绝，不能复制上次备注更新。
        update.getRows().getFirst().setPayee("待复核户名");
        assertThrows(BusinessException.class, () -> accountService.update(PartnerArchiveEnum.SUPPLIER, update));
        verify(partnerAccountDao).update(any(PartnerAccountEntity.class), any(Wrapper.class));
    }

    /** 执行流程：开放应用仅凭来源键被拦截 -> 本地删除沿用条件写入 -> 冲突时不发布成功事件。 */
    @Test
    void deleteImportedAccountChecksOpenIdentityAndAffectedRows() {
        // 旧行只有来源键，父档为本地加工厂。
        var factory = buildArchive(FACTORY_ID, PartnerArchiveEnum.FACTORY, 2, null, null);
        var account = buildAccount(ACCOUNT_ID_1, FACTORY_ID, "演练户", null, "示例银行", null, null, "0001",
                PartnerAccountEnum.ACCOUNT_TYPE_PUBLIC, PartnerAccountEnum.STATUS_DISABLED, PartnerAccountEnum.EXTERNAL_SYNC_LOCAL, 5);
        account.setSourceId("LEGACY-A");
        // 预设同一档案与账户的行锁结果。
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID, 2)).thenReturn(factory);
        when(partnerAccountDao.lockRows(FACTORY_ID, List.of(ACCOUNT_ID_1))).thenReturn(List.of(account));
        // 先按开放应用调用，拒绝普通删除。
        var input = buildTargetOnlyDTO(FACTORY_ID, 2, null, ACCOUNT_ID_1, 5);
        RequestUtil.setOpenAccount(401L);
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                () -> accountService.delete(PartnerArchiveEnum.FACTORY, input)).getErrorCode());
        verify(partnerAccountDao, never()).logicDelete(anyLong(), anyLong(), anyInt(), anyLong(), any());
        // 本地删除时由数据库检查状态和引用历史，未命中时整批回滚。
        setCurrentUser(OPERATOR_ID, false, List.of("partner:factory:accountDelete"), List.of());
        when(partnerAccountDao.logicDelete(eq(ACCOUNT_ID_1), eq(FACTORY_ID), eq(5), eq(OPERATOR_ID), any())).thenReturn(0, 1);
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, assertThrows(BusinessException.class,
                () -> accountService.delete(PartnerArchiveEnum.FACTORY, input)).getErrorCode());
        verify(partnerArchiveService, never()).publishBatchAuditEvent(any(), any(), any(), any(), any());
        // 在条件命中时，即使同一行另带外部同步标志也允许授权用户删除。
        account.setExternalSync(PartnerAccountEnum.EXTERNAL_SYNC_REMOTE);
        accountService.delete(PartnerArchiveEnum.FACTORY, input);
        verify(partnerArchiveService).publishBatchAuditEvent(eq(PartnerArchiveEnum.FACTORY), eq(FACTORY_ID),
                eq(DataChangeLogActionEnum.DELETE), anyString(), anyList());
    }

    /**
     * 验证查询接口按固定身份校验父档归属，跨身份查询（工厂接口查供应商 ID）被拒绝。
     *
     * <p>执行流程：步骤一 -> 模拟父档身份查询未命中 -> 步骤二 -> 断言 queryList 抛出 DATA_NOT_EXIST 且不查账户表。</p>
     */
    @Test
    void queryListRejectsCrossIdentityArchive() {
        @SuppressWarnings("unchecked")
        LambdaQueryChainWrapper<PartnerArchiveEntity> mockChain = mock(LambdaQueryChainWrapper.class);
        when(partnerArchiveService.lambdaQuery()).thenReturn(mockChain);
        when(mockChain.select(any(SFunction[].class))).thenReturn(mockChain);
        when(mockChain.eq(any(), any())).thenReturn(mockChain);
        when(mockChain.exists()).thenReturn(false);

        BusinessException err = assertThrows(BusinessException.class,
                () -> accountService.queryList(PartnerArchiveEnum.FACTORY, SUPPLIER_ID));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, err.getErrorCode());
        verify(partnerAccountDao, never()).selectList(any());
    }

    /**
     * 验证收款账户全部写入口强校 extensionVersion 非空及父档扩展锁定（过期 30038、缺失 30002 与双重扩展冲突）。
     *
     * <p>执行流程：步骤一 -> 使用 Bean Validation 验证新增与更新 DTO 缺 extensionVersion 均触发 @NotNull 校验失败 ->
     * 步骤二 -> 验证 create/update/delete/changeStatus 缺失 extensionVersion 均在服务层返回 30001 ->
     * 步骤三 -> 验证 lockExtensionVersion 抛出扩展版本过期（30038）、父扩展缺失（30002）与双重扩展冲突时整批拒绝且不写库。</p>
     */
    @Test
    void extensionVersionValidationAndParentExtensionLockGuards() {
        // 1. Bean Validation 契约校验：PartnerAccountAddDTO 与 PartnerAccountUpdateDTO 缺失 extensionVersion 均被拦截
        PartnerAccountAddDTO.Row addRow = new PartnerAccountAddDTO.Row();
        addRow.setPayee("户名");
        addRow.setBankName("招商银行");
        addRow.setBankAccount("622588010001");
        addRow.setAccountType(PartnerAccountEnum.ACCOUNT_TYPE_PUBLIC);

        PartnerAccountAddDTO missingExtAdd = new PartnerAccountAddDTO();
        missingExtAdd.setArchiveId(FACTORY_ID);
        missingExtAdd.setVersion(1);
        missingExtAdd.setRows(List.of(addRow));

        PartnerAccountUpdateDTO missingExtUpdate = buildTargetOnlyDTO(FACTORY_ID, 1, null, ACCOUNT_ID_1, 1);
        missingExtUpdate.setExtensionVersion(null);

        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            Set<ConstraintViolation<PartnerAccountAddDTO>> addViolations = validator.validate(missingExtAdd);
            assertTrue(addViolations.stream().anyMatch(v -> "extensionVersion".equals(v.getPropertyPath().toString())));

            Set<ConstraintViolation<PartnerAccountUpdateDTO>> updateViolations = validator.validate(missingExtUpdate);
            assertTrue(updateViolations.stream().anyMatch(v -> "extensionVersion".equals(v.getPropertyPath().toString())));
        }

        // 2. Service 层直调兜底：新增/更新/删除/启停缺少 extensionVersion 全部返回 30001 且不锁主档、不写库
        BusinessException addMissingErr = assertThrows(BusinessException.class,
                () -> accountService.create(PartnerArchiveEnum.FACTORY, missingExtAdd));
        assertEquals(UserErrorCode.PARAM_ERROR, addMissingErr.getErrorCode());

        BusinessException updateMissingErr = assertThrows(BusinessException.class,
                () -> accountService.update(PartnerArchiveEnum.FACTORY, missingExtUpdate));
        assertEquals(UserErrorCode.PARAM_ERROR, updateMissingErr.getErrorCode());

        BusinessException delMissingErr = assertThrows(BusinessException.class,
                () -> accountService.delete(PartnerArchiveEnum.FACTORY, missingExtUpdate));
        assertEquals(UserErrorCode.PARAM_ERROR, delMissingErr.getErrorCode());

        PartnerAccountUpdateDTO missingExtStatus = buildTargetOnlyDTO(
                FACTORY_ID, 1, PartnerAccountEnum.STATUS_ENABLED, ACCOUNT_ID_1, 1);
        missingExtStatus.setExtensionVersion(null);
        BusinessException statusMissingErr = assertThrows(BusinessException.class,
                () -> accountService.changeStatus(PartnerArchiveEnum.FACTORY, missingExtStatus));
        assertEquals(UserErrorCode.PARAM_ERROR, statusMissingErr.getErrorCode());
        verify(partnerArchiveService, never()).lock(any(), any(), any());

        // 3. 父档扩展版本过期（30038）拒绝写入，不触碰收款账户表
        PartnerArchiveEntity factoryArchive = buildArchive(FACTORY_ID, PartnerArchiveEnum.FACTORY, 2, null, null);
        when(partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, FACTORY_ID, 2)).thenReturn(factoryArchive);
        when(partnerArchiveService.lockExtensionVersion(PartnerArchiveEnum.FACTORY, FACTORY_ID, 1))
                .thenThrow(new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "档案扩展已变更，请刷新后重试"));

        PartnerAccountAddDTO staleExtAdd = new PartnerAccountAddDTO();
        staleExtAdd.setArchiveId(FACTORY_ID);
        staleExtAdd.setVersion(2);
        staleExtAdd.setExtensionVersion(1);
        staleExtAdd.setRows(List.of(addRow));
        BusinessException staleExtErr = assertThrows(BusinessException.class,
                () -> accountService.create(PartnerArchiveEnum.FACTORY, staleExtAdd));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, staleExtErr.getErrorCode());
        verify(partnerAccountDao, never()).insert(any(PartnerAccountEntity.class));

        // 4. 父档扩展记录缺失（30002）拒绝写入
        when(partnerArchiveService.lockExtensionVersion(PartnerArchiveEnum.FACTORY, FACTORY_ID, 2))
                .thenThrow(new BusinessException(UserErrorCode.DATA_NOT_EXIST, "往来单位扩展档案不存在"));
        PartnerAccountUpdateDTO missingExtRowDelete = buildTargetOnlyDTO(FACTORY_ID, 2, null, ACCOUNT_ID_1, 1);
        missingExtRowDelete.setExtensionVersion(2);
        BusinessException notFoundExtErr = assertThrows(BusinessException.class,
                () -> accountService.delete(PartnerArchiveEnum.FACTORY, missingExtRowDelete));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, notFoundExtErr.getErrorCode());
        verify(partnerAccountDao, never()).logicDelete(anyLong(), anyLong(), anyInt(), anyLong(), any());

        // 5. 双重身份扩展冲突拒绝写入
        PartnerArchiveEntity supplierArchive = buildArchive(SUPPLIER_ID, PartnerArchiveEnum.SUPPLIER, 3, null, null);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 3)).thenReturn(supplierArchive);
        when(partnerArchiveService.lockExtensionVersion(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 3))
                .thenThrow(new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "档案存在双重身份扩展"));
        PartnerAccountUpdateDTO dualExtStatus = buildTargetOnlyDTO(
                SUPPLIER_ID, 3, PartnerAccountEnum.STATUS_ENABLED, ACCOUNT_ID_1, 1);
        dualExtStatus.setExtensionVersion(3);
        BusinessException dualExtErr = assertThrows(BusinessException.class,
                () -> accountService.changeStatus(PartnerArchiveEnum.SUPPLIER, dualExtStatus));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, dualExtErr.getErrorCode());
        verify(partnerAccountDao, never()).updateStatus(any(), anyInt(), anyInt());
    }

    /**
     * 加载真实 MyBatis XML 映射文件，核对银行引用 SQL、账户行锁与条件更新 SQL 语义。
     *
     * <p>执行流程：步骤一 -> 解析 PartnerBankDao.xml 与 PartnerAccountDao.xml ->
     * 步骤二 -> 验证 hasReferences 覆盖 bank_id 关联与 bank_id IS NULL 遗留三项 COALESCE 组合 ->
     * 步骤三 -> 验证 lockRows、logicDelete 与 updateStatus 逻辑删除、行锁顺序、external_sync 及版本约束。</p>
     */
    @Test
    void mapperXmlSqlMatchesReferenceLockAndStatusContracts() throws Exception {
        Configuration configuration = new Configuration();
        try (InputStream bankStream = Resources.getResourceAsStream("mapper/business/partner/PartnerBankDao.xml");
             InputStream accountStream = Resources.getResourceAsStream("mapper/business/partner/PartnerAccountDao.xml")) {
            new XMLMapperBuilder(bankStream, configuration, "PartnerBankDao.xml", configuration.getSqlFragments()).parse();
            new XMLMapperBuilder(accountStream, configuration, "PartnerAccountDao.xml", configuration.getSqlFragments()).parse();
        }

        PartnerBankEntity bankParam = buildBank(BANK_ID_1, "中国银行", "00104", "000104", 0);
        BoundSql hasRefSql = configuration
                .getMappedStatement("com.diluxue.diplus.boot.module.business.partner.bank.dao.PartnerBankDao.hasReferences")
                .getBoundSql(Map.of("bank", bankParam));
        String refSqlText = normalizeSql(hasRefSql.getSql());
        assertTrue(refSqlText.contains("a.deleted = 0"));
        assertTrue(refSqlText.contains("a.bank_id = ?"));
        assertTrue(refSqlText.contains("a.bank_id IS NULL"));
        assertTrue(refSqlText.contains("COALESCE(a.bank_code, '') = COALESCE(?, '')"));
        assertTrue(refSqlText.contains("COALESCE(a.bank_number, '') = COALESCE(?, '')"));
        assertFalse(refSqlText.toLowerCase().contains("change"));

        BoundSql lockRowsSql = configuration
                .getMappedStatement("com.diluxue.diplus.boot.module.business.partner.account.dao.PartnerAccountDao.lockRows")
                .getBoundSql(Map.of("archiveId", FACTORY_ID, "ids", List.of(ACCOUNT_ID_1, ACCOUNT_ID_2)));
        String lockSqlText = normalizeSql(lockRowsSql.getSql());
        assertTrue(lockSqlText.contains("archive_id = ?"));
        assertTrue(lockSqlText.contains("deleted = 0"));
        assertTrue(lockSqlText.contains("ORDER BY id ASC"));
        assertTrue(lockSqlText.contains("FOR UPDATE"));
        assertTrue(lockSqlText.contains("external_sync"));

        // 逻辑删除保留归属、停用、乐观锁及全部有效历史的限制，不按来源分类。
        String deleteSqlText = normalizeSql(configuration.getMappedStatement(PartnerAccountDao.class.getName() + ".logicDelete")
                .getBoundSql(Map.of("id", ACCOUNT_ID_1, "archiveId", FACTORY_ID, "expectedVersion", 1)).getSql());
        assertTrue(deleteSqlText.contains("archive_id = ?") && deleteSqlText.contains("deleted = 0"));
        assertTrue(deleteSqlText.contains("status = 0") && deleteSqlText.contains("version = ?"));
        assertTrue(deleteSqlText.contains("NOT EXISTS") && deleteSqlText.contains("partner_account_change") && deleteSqlText.contains("c.deleted = 0"));
        assertFalse(deleteSqlText.contains("external_sync"));

        PartnerAccountEntity statusTarget = buildAccount(ACCOUNT_ID_1, FACTORY_ID, "户名", null, "银行",
                null, null, "6222", 2, 1, 0, 1);
        BoundSql updateStatusSql = configuration
                .getMappedStatement("com.diluxue.diplus.boot.module.business.partner.account.dao.PartnerAccountDao.updateStatus")
                .getBoundSql(Map.of("target", statusTarget, "expectedStatus", 0, "expectedVersion", 1));
        String statusSqlText = normalizeSql(updateStatusSql.getSql());
        assertTrue(statusSqlText.contains("deleted = 0"));
        assertFalse(statusSqlText.contains("external_sync"));
        assertTrue(statusSqlText.contains("status = ?"));
        assertTrue(statusSqlText.contains("version = ?"));
        assertTrue(statusSqlText.contains("version = version + 1"));
    }

    /**
     * 断言指定控制器方法上的 @SaCheckPermission 注解与预期权限码及模式一致。
     *
     * <p>执行流程：步骤一 -> 反射获取方法注解 -> 步骤二 -> 断言权限数组、校验模式与 type="admin"。</p>
     *
     * @param controllerClass 控制器类
     * @param methodName      方法名
     * @param paramTypes      参数类型数组
     * @param expectedPerms   预期权限码数组
     * @param expectedMode    预期 SaMode 模式
     */
    private static void assertPermission(Class<?> controllerClass,
                                         String methodName,
                                         Class<?>[] paramTypes,
                                         String[] expectedPerms,
                                         SaMode expectedMode) throws Exception {
        Method method = controllerClass.getMethod(methodName, paramTypes);
        SaCheckPermission annotation = method.getAnnotation(SaCheckPermission.class);
        assertNotNull(annotation);
        assertArrayEquals(expectedPerms, annotation.value());
        assertEquals(expectedMode, annotation.mode());
        assertEquals("admin", annotation.type());
    }

    /**
     * 构造仅包含主键和版本号定位信息的批量请求 DTO（用于删除和启停测试）。
     *
     * <p>执行流程：步骤一 -> 设置父档 ID、版本与可选目标状态 -> 步骤二 -> 按成对 id/version 参数装配 rows。</p>
     *
     * @param archiveId   所属档案 ID
     * @param version     父档版本
     * @param status      可选目标状态
     * @param idAndVerSeq 成对的 (id, version) 数值序列
     * @return 构造完成的 PartnerAccountUpdateDTO
     */
    private static PartnerAccountUpdateDTO buildTargetOnlyDTO(Long archiveId,
                                                              int version,
                                                              Integer status,
                                                              Number... idAndVerSeq) {
        PartnerAccountUpdateDTO dto = new PartnerAccountUpdateDTO();
        dto.setArchiveId(archiveId);
        dto.setVersion(version);
        dto.setExtensionVersion(1);
        dto.setStatus(status);
        List<PartnerAccountUpdateDTO.Row> rows = new ArrayList<>();
        for (int index = 0; index < idAndVerSeq.length; index += 2) {
            PartnerAccountUpdateDTO.Row row = new PartnerAccountUpdateDTO.Row();
            row.setId(idAndVerSeq[index].longValue());
            row.setVersion(idAndVerSeq[index + 1].intValue());
            rows.add(row);
        }
        dto.setRows(rows);
        return dto;
    }

    /**
     * 构造测试银行目录实体。
     *
     * <p>执行流程：步骤一 -> 填充主键、银行三项、版本与逻辑有效标记后返回。</p>
     *
     * @param id         银行主键 ID
     * @param bankName   开户银行名称
     * @param bankCode   银行代码
     * @param bankNumber 开户行行号
     * @param version    乐观锁版本号
     * @return 银行目录实体
     */
    private static PartnerBankEntity buildBank(Long id, String bankName, String bankCode, String bankNumber, int version) {
        PartnerBankEntity bank = new PartnerBankEntity();
        bank.setId(id);
        bank.setBankName(bankName);
        bank.setBankCode(bankCode);
        bank.setBankNumber(bankNumber);
        bank.setVersion(version);
        bank.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return bank;
    }

    /**
     * 构造测试往来单位档案主表实体。
     *
     * <p>执行流程：步骤一 -> 填充主键、身份、版本与来源标识后返回。</p>
     *
     * @param id             档案主键 ID
     * @param type           档案身份枚举
     * @param version        主表版本号
     * @param sourceTenantId 来源企业标识
     * @param sourceId       来源记录标识
     * @return 往来单位档案实体
     */
    private static PartnerArchiveEntity buildArchive(Long id,
                                                     PartnerArchiveEnum type,
                                                     int version,
                                                     String sourceTenantId,
                                                     String sourceId) {
        PartnerArchiveEntity archive = new PartnerArchiveEntity();
        archive.setId(id);
        archive.setArchiveType(type.getValue());
        archive.setVersion(version);
        archive.setSourceTenantId(sourceTenantId);
        archive.setSourceId(sourceId);
        archive.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return archive;
    }

    /**
     * 构造测试收款账户实体。
     *
     * <p>执行流程：步骤一 -> 填充账户核心字段、银行快照、状态、外部同步标志与版本号后返回。</p>
     *
     * @param id           账户主键
     * @param archiveId    档案主键
     * @param payee        户名
     * @param bankId       银行目录 ID
     * @param bankName     开户银行
     * @param bankCode     银行代码
     * @param bankNumber   开户行行号
     * @param bankAccount  银行账号
     * @param accountType  账户性质
     * @param status       账户状态
     * @param externalSync 外部同步标志
     * @param version      版本号
     * @return 收款账户实体
     */
    private static PartnerAccountEntity buildAccount(Long id,
                                                     Long archiveId,
                                                     String payee,
                                                     Long bankId,
                                                     String bankName,
                                                     String bankCode,
                                                     String bankNumber,
                                                     String bankAccount,
                                                     int accountType,
                                                     int status,
                                                     int externalSync,
                                                     int version) {
        PartnerAccountEntity entity = new PartnerAccountEntity();
        entity.setId(id);
        entity.setArchiveId(archiveId);
        entity.setPayee(payee);
        entity.setBankId(bankId);
        entity.setBankName(bankName);
        entity.setBankCode(bankCode);
        entity.setBankNumber(bankNumber);
        entity.setBankAccount(bankAccount);
        entity.setAccountType(accountType);
        entity.setStatus(status);
        entity.setExternalSync(externalSync);
        entity.setVersion(version);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return entity;
    }

    /**
     * 设置当前测试线程的认证用户与有效操作/字段权限上下文。
     *
     * <p>执行流程：步骤一 -> 绑定用户替身至 RequestUtil -> 步骤二 -> 装配操作与字段授权列表。</p>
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
     * <p>执行流程：步骤一 -> 填充资源、字段与查看/修改布尔标记后返回。</p>
     *
     * @param resource 资源标识
     * @param field    字段标识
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
     * 合并连续空白以便稳定断言 MyBatis 动态 SQL 内容。
     *
     * <p>执行流程：步骤一 -> 将换行与多空格归一为单空格并去除首尾空白。</p>
     *
     * @param sql 原始 SQL 字符串
     * @return 归一化后的 SQL 文本
     */
    private static String normalizeSql(String sql) {
        return Arrays.stream(sql.trim().split("\\s+")).reduce((left, right) -> left + " " + right).orElse("");
    }

    /**
     * 供 FieldRequestAdvice 离线单元测试使用的内存 HTTP 输入消息。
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
         * <p>执行流程：步骤一 -> 将 JSON 文本按 UTF-8 编码保存为字节数组。</p>
         *
         * @param json JSON 字符串
         */
        private SimpleHttpInputMessage(String json) {
            this.bytes = json.getBytes(StandardCharsets.UTF_8);
        }

        /**
         * 返回请求体字节输入流。
         *
         * <p>执行流程：步骤一 -> 包装内部字节数组为 ByteArrayInputStream 返回。</p>
         *
         * @return 输入流
         */
        @Override
        public InputStream getBody() {
            return new ByteArrayInputStream(bytes);
        }

        /**
         * 返回空 HTTP 请求头。
         *
         * <p>执行流程：步骤一 -> 构造并返回空的 HttpHeaders 实例。</p>
         *
         * @return HTTP 请求头
         */
        @Override
        public HttpHeaders getHeaders() {
            return new HttpHeaders();
        }
    }

    /**
     * 测试用认证用户替身实现。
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
         * <p>执行流程：步骤一 -> 保存用户 ID 与超级管理员标识。</p>
         *
         * @param id                用户 ID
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

    /** 构造两个供应商账户，请求顺序与银行目录的加锁顺序相反。 */
    private static PartnerAccountAddDTO supplierBatch() {
        var input = new PartnerAccountAddDTO();
        input.setArchiveId(SUPPLIER_ID);
        input.setVersion(1);
        input.setExtensionVersion(2);
        var first = new PartnerAccountAddDTO.Row();
        first.setPayee("演示户乙");
        first.setBankId(BANK_ID_2);
        first.setBankAccount("000002");
        first.setAccountType(PartnerAccountEnum.ACCOUNT_TYPE_PUBLIC);
        var second = new PartnerAccountAddDTO.Row();
        second.setPayee("演示户甲");
        second.setBankId(BANK_ID_1);
        second.setBankAccount("000001");
        second.setAccountType(PartnerAccountEnum.ACCOUNT_TYPE_PRIVATE);
        input.setRows(List.of(first, second));
        return input;
    }

    /** 模拟已核权的主档和银行目录，保留实际行校验、归一化与事务内的插入流程。 */
    private void prepareSupplierBatch() {
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 1))
                .thenReturn(buildArchive(SUPPLIER_ID, PartnerArchiveEnum.SUPPLIER, 1, null, null));
        when(mockPartnerBankService.lockById(BANK_ID_1)).thenReturn(buildBank(BANK_ID_1, "示例银行甲", "01", "0001", 1));
        when(mockPartnerBankService.lockById(BANK_ID_2)).thenReturn(buildBank(BANK_ID_2, "示例银行乙", "02", "0002", 1));
    }

    /** 执行流程：按相反的主键顺序新增 -> 检查响应只含字符串主键 -> 核对审计只记录数量。 */
    @Test
    void supplierCreateReturnsOnlyAssignedIdsInInputOrder() throws Exception {
        prepareSupplierBatch();
        when(partnerAccountDao.insert(any(PartnerAccountEntity.class))).thenAnswer(call -> {
            var entity = call.<PartnerAccountEntity>getArgument(0);
            assertEquals(SUPPLIER_ID, entity.getArchiveId());
            assertEquals(PartnerAccountEnum.STATUS_DISABLED, entity.getStatus());
            entity.setId(entity.getBankId() == BANK_ID_2 ? ACCOUNT_ID_2 : ACCOUNT_ID_1);
            return 1;
        });
        var response = new PartnerAccountController(accountService).createSupplierAccounts(supplierBatch());
        var ids = List.of(Long.toString(ACCOUNT_ID_2), Long.toString(ACCOUNT_ID_1));
        assertTrue(response.getOk());
        assertEquals(ids, response.getData());
        var mapper = new ObjectMapper();
        var envelope = mapper.valueToTree(response);
        assertEquals(mapper.valueToTree(ids), envelope.get("data"));
        assertFalse(envelope.toString().contains("演示户"));
        assertFalse(envelope.toString().contains("000002"));
        verify(partnerArchiveService).lockExtensionVersion(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 2);
        verify(partnerArchiveService).publishBatchAuditEvent(eq(PartnerArchiveEnum.SUPPLIER), eq(SUPPLIER_ID),
                eq(DataChangeLogActionEnum.INSERT), eq("新增收款账户（2 条）"), eq(List.of()));
    }

    /** 执行流程：第一行正常回填 -> 第二行缺少主键 -> 通过真实事务拦截器确认整批回滚且不登记成功审计。 */
    @Test
    void missingSecondKeyRollsBackBatchWithoutSuccessAudit() {
        prepareSupplierBatch();
        when(partnerAccountDao.insert(any(PartnerAccountEntity.class))).thenAnswer(call -> {
            var entity = call.<PartnerAccountEntity>getArgument(0);
            if (entity.getBankId() == BANK_ID_2) entity.setId(ACCOUNT_ID_2);
            return 1;
        });
        // 使用现有服务方法的事务注解，事务管理器仅记录提交或回滚信号。
        var manager = mock(PlatformTransactionManager.class);
        var status = new SimpleTransactionStatus();
        when(manager.getTransaction(any())).thenReturn(status);
        var transaction = new TransactionInterceptor();
        transaction.setTransactionManager(manager);
        transaction.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
        var proxy = new ProxyFactory(accountService);
        proxy.addAdvice(transaction);
        var controller = new PartnerAccountController((PartnerAccountService) proxy.getProxy());
        var error = assertThrows(BusinessException.class, () -> controller.createSupplierAccounts(supplierBatch()));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, error.getErrorCode());
        verify(partnerAccountDao, times(2)).insert(any(PartnerAccountEntity.class));
        verify(manager).rollback(status);
        verify(manager, never()).commit(any());
        verify(partnerArchiveService, never()).publishBatchAuditEvent(any(), any(), any(), any(), any());
    }

    /** 执行流程：模拟第二条记录重用错误主键 -> 拒绝不完整回执 -> 不得记录整批成功。 */
    @Test
    void duplicateAssignedIdsAreNeverReportedAsSuccess() {
        prepareSupplierBatch();
        when(partnerAccountDao.insert(any(PartnerAccountEntity.class))).thenAnswer(call -> {
            call.<PartnerAccountEntity>getArgument(0).setId(ACCOUNT_ID_1);
            return 1;
        });
        assertThrows(BusinessException.class, () -> accountService.create(PartnerArchiveEnum.SUPPLIER, supplierBatch()));
        verify(partnerArchiveService, never()).publishBatchAuditEvent(any(), any(), any(), any(), any());
    }

    /** 执行流程：跨身份新建权和开放应用外部档案均不能进入插入或回执流程。 */
    @Test
    void supplierCreateChecksIdentityAndExternalArchiveBeforeIssuingIds() {
        setCurrentUser(OPERATOR_ID, false, List.of(PartnerAccountService.PERM_FACTORY_ACCOUNT_CREATE), List.of());
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                () -> accountService.create(PartnerArchiveEnum.SUPPLIER, supplierBatch())).getErrorCode());
        verify(partnerArchiveService, never()).lock(any(), anyLong(), anyInt());
        setCurrentUser(OPERATOR_ID, true, List.of(), List.of());
        RequestUtil.setOpenAccount(401L);
        when(partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, SUPPLIER_ID, 1))
                .thenReturn(buildArchive(SUPPLIER_ID, PartnerArchiveEnum.SUPPLIER, 1, "TENANT_A", "EXT_A"));
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                () -> accountService.create(PartnerArchiveEnum.SUPPLIER, supplierBatch())).getErrorCode());
        verify(partnerAccountDao, never()).insert(any(PartnerAccountEntity.class));
        verify(partnerArchiveService, never()).publishBatchAuditEvent(any(), any(), any(), any(), any());
    }

    /** 旧账号防护 -> 检查短号遮罩和主档覆盖限制。 */
    @Test
    void masksShortValuesAndRejectsLegacyOverwrite() {
        assertNull(PartnerAccountService.masked(null));
        assertEquals("****", PartnerAccountService.masked("0001"));
        assertEquals("****0001", PartnerAccountService.masked("1230001"));
        var archive = new PartnerArchiveEntity();
        archive.setBankAccount1("1230001");
        PartnerAccountService.requireUnchanged(archive, "1230001", null, null);
        assertThrows(BusinessException.class, () -> PartnerAccountService.requireUnchanged(archive, "****0001", null, null));
    }
}
