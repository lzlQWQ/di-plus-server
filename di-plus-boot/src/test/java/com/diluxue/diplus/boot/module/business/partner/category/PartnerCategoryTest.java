package com.diluxue.diplus.boot.module.business.partner.category;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.category.controller.admin.PartnerFactoryCategoryController;
import com.diluxue.diplus.boot.module.business.partner.category.controller.admin.PartnerSupplierCategoryController;
import com.diluxue.diplus.boot.module.business.partner.category.dao.PartnerCategoryDao;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerFactoryCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerFactoryCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerSupplierCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerSupplierCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.entity.PartnerCategoryEntity;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerFactoryCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerSupplierCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.category.service.PartnerCategoryService;
import com.diluxue.diplus.boot.module.business.partner.category.service.impl.PartnerCategoryServiceImpl;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 往来单位分类树（加工厂分类与供应商分类）核心逻辑、字段权限隔离、三级路径解析及 XML 映射单元测试。
 *
 * @author lzl
 * @since 2026/12/23
 */
class PartnerCategoryTest {

    /** 模拟操作人主键标识。 */
    private static final long OPERATOR_ID = 1001L;

    /** 加工厂分类节点主键（超过 JS 安全整数边界，验证长整型处理）。 */
    private static final long FACTORY_NODE_A = 1933058779095905001L;

    /** 加工厂分类第二个节点主键。 */
    private static final long FACTORY_NODE_B = 1933058779095905002L;

    /** 加工厂分类第三个节点主键。 */
    private static final long FACTORY_NODE_C = 1933058779095905003L;

    /** 供应商分类节点主键。 */
    private static final long SUPPLIER_NODE_A = 1933058779095906001L;

    /** 模拟分类持久化 DAO。 */
    private PartnerCategoryDao partnerCategoryDao;

    /** 模拟共用档案服务（读取多语言配置）。 */
    private PartnerArchiveService partnerArchiveService;

    /** 每个身份单独模拟服务端发号，不依赖 Redis。 */
    private BizNoUtil numbers;

    /** 字段权限注册表，覆盖两棵分类树各自的静态 VO/AddDTO/UpdateDTO。 */
    private FieldAccess fieldAccess;

    /** 被测分类树核心服务实现。 */
    private PartnerCategoryServiceImpl service;

    /**
     * 初始化 MyBatis-Plus 实体元数据，支持离线单测构造 LambdaWrapper。
     *
     * <p>执行流程：步骤一 -> 注册 PartnerCategoryEntity 的 TableInfo。</p>
     */
    @BeforeAll
    static void initEntityMeta() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "partner-category-test");
        TableInfoHelper.initTableInfo(assistant, PartnerCategoryEntity.class);
    }

    /**
     * 初始化各用例依赖替身、两树字段注册表与默认超级管理员上下文。
     *
     * <p>执行流程：步骤一 -> 构造 Mock DAO 与配置服务 ->
     * 步骤二 -> 注册两棵树共 6 个受控类型并装配 PartnerCategoryServiceImpl ->
     * 步骤三 -> 设置默认关闭多语言配置与管理员登录态。</p>
     */
    @BeforeEach
    void setUp() {
        partnerCategoryDao = mock(PartnerCategoryDao.class);
        partnerArchiveService = mock(PartnerArchiveService.class);
        fieldAccess = new FieldAccess(
                PartnerFactoryCategoryVO.class,
                PartnerFactoryCategoryAddDTO.class,
                PartnerFactoryCategoryUpdateDTO.class,
                PartnerSupplierCategoryVO.class,
                PartnerSupplierCategoryAddDTO.class,
                PartnerSupplierCategoryUpdateDTO.class
        );
        numbers = mock(BizNoUtil.class);
        when(numbers.generateOrderNo(BizOrderTypeEnum.PARTNER_FACTORY_CATEGORY)).thenReturn("JC2612291030000001");
        when(numbers.generateOrderNo(BizOrderTypeEnum.PARTNER_SUPPLIER_CATEGORY)).thenReturn("GL2612291030000002");
        service = new PartnerCategoryServiceImpl(partnerArchiveService, fieldAccess, numbers,
                mock(com.diluxue.diplus.boot.module.system.user.service.UserService.class));
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", partnerCategoryDao);
        ReflectionTestUtils.setField(service, "entityClass", PartnerCategoryEntity.class);
        ReflectionTestUtils.setField(service, "mapperClass", PartnerCategoryDao.class);

        setConfiguration(false);
        setUser(true, List.of(), List.of());
    }

    /**
     * 清理线程绑定请求上下文，避免用例间污染。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove() 清理当前线程上下文。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证两棵树使用独立静态 VO/DTO 绑定各自字段资源，互不串权，且控制器不提供分类导入端点。
     *
     * <p>执行流程：步骤一 -> 分别查询两棵树并验证元素运行时类型为各自具体注册子类 ->
     * 步骤二 -> 仅授予加工厂分类 name 查看权，序列化两树节点验证供应商节点 name 被省略 ->
     * 步骤三 -> 反射检查两个分类控制器均无导入相关方法。</p>
     */
    @Test
    void separatesFieldResourcesAcrossTwoTreesAndExcludesImportEndpoints() throws Exception {
        PartnerCategoryEntity factoryRow = entity(FACTORY_NODE_A, PartnerArchiveEnum.FACTORY, null, "001", "针织厂", 0, 1);
        PartnerCategoryEntity supplierRow = entity(SUPPLIER_NODE_A, PartnerArchiveEnum.SUPPLIER, null, "001", "面料商", 0, 1);
        when(partnerCategoryDao.selectList(any())).thenReturn(List.of(factoryRow), List.of(supplierRow));

        List<PartnerCategoryVO> factoryTree = service.queryTree(PartnerArchiveEnum.FACTORY);
        List<PartnerCategoryVO> supplierTree = service.queryTree(PartnerArchiveEnum.SUPPLIER);
        assertInstanceOf(PartnerFactoryCategoryVO.class, factoryTree.get(0));
        assertInstanceOf(PartnerSupplierCategoryVO.class, supplierTree.get(0));

        // 仅授予加工厂分类 name 查看权，不授供应商分类任何字段权
        setUser(false, List.of("partner:factoryCategory:query", "partner:supplierCategory:query"),
                List.of(grant("partnerFactoryCategory", "name", true, false)));
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(fieldAccess.jacksonModule());

        JsonNode factoryJson = mapper.readTree(mapper.writeValueAsString(factoryTree.get(0)));
        JsonNode supplierJson = mapper.readTree(mapper.writeValueAsString(supplierTree.get(0)));
        assertTrue(factoryJson.has("name"));
        assertFalse(factoryJson.has("code"));
        assertFalse(supplierJson.has("name"));
        assertFalse(supplierJson.has("code"));

        // 确认两分类控制器严禁包含导入方法（已定案取消两棵分类树导入）
        for (Class<?> controller : List.of(PartnerFactoryCategoryController.class, PartnerSupplierCategoryController.class)) {
            for (Method method : controller.getDeclaredMethods()) {
                assertFalse(method.getName().toLowerCase().contains("import"),
                        "分类控制器不得提供导入方法：" + controller.getSimpleName() + "#" + method.getName());
            }
        }
    }

    /**
     * 验证分类发号。无编码修改权时分别创建两个身份的空码节点，再核对手填旧码的授权及原文。
     */
    @Test
    void automaticCodesUseTrustedCategoryAndDoNotRequireManualCodePermission() {
        var inserted = new java.util.ArrayList<String>();
        when(partnerCategoryDao.selectCount(any())).thenReturn(0L);
        when(partnerCategoryDao.insert(any(PartnerCategoryEntity.class))).thenAnswer(inv -> {
            PartnerCategoryEntity row = inv.getArgument(0);
            inserted.add(row.getCode());
            row.setId((long) inserted.size());
            return 1;
        });
        setUser(false, List.of("partner:factoryCategory:create", "partner:supplierCategory:create"),
                List.of(grant("partnerFactoryCategory", "name", true, true),
                        grant("partnerSupplierCategory", "name", true, true)));
        var factory = new PartnerFactoryCategoryAddDTO();
        factory.setName("织造");
        factory.setCode("   ");
        service.create(PartnerArchiveEnum.FACTORY, factory);
        var supplier = new PartnerSupplierCategoryAddDTO();
        supplier.setName("里布");
        service.create(PartnerArchiveEnum.SUPPLIER, supplier);
        assertEquals(List.of("JC2612291030000001", "GL2612291030000002"), inserted);

        supplier.setCode("  000a-旧类  ");
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                () -> service.create(PartnerArchiveEnum.SUPPLIER, supplier)).getErrorCode());
        setUser(true, List.of(), List.of());
        service.create(PartnerArchiveEnum.SUPPLIER, supplier);
        assertEquals(List.of("JC2612291030000001", "GL2612291030000002", "000a-旧类"), inserted);
        verify(numbers).generateOrderNo(BizOrderTypeEnum.PARTNER_SUPPLIER_CATEGORY);
        verify(numbers).generateOrderNo(BizOrderTypeEnum.PARTNER_FACTORY_CATEGORY);
    }

    /**
     * 验证同码异树允许新建、同树重复编码拒绝、多语言关闭拒绝译名及跨身份上级拒绝。
     *
     * <p>执行流程：步骤一 -> 加工厂与供应商分别新建同编码 001 均成功 ->
     * 步骤二 -> 同树再次新建 001 抛 ALREADY_EXIST ->
     * 步骤三 -> 关闭多语言时提交英文名报 PARAM_ERROR；指定跨身份/不存在上级报 DATA_NOT_EXIST。</p>
     */
    @Test
    void enforcesTreeScopedUniqueCodeIntlGuardAndParentIdentity() {
        when(partnerCategoryDao.selectCount(any())).thenReturn(0L, 0L, 1L);
        when(partnerCategoryDao.insert(any(PartnerCategoryEntity.class))).thenAnswer(inv -> {
            PartnerCategoryEntity row = inv.getArgument(0);
            row.setId(row.getCategoryType().equals(PartnerArchiveEnum.FACTORY.getValue()) ? FACTORY_NODE_A : SUPPLIER_NODE_A);
            return 1;
        });

        PartnerFactoryCategoryAddDTO factoryAdd = new PartnerFactoryCategoryAddDTO();
        factoryAdd.setCode("001");
        factoryAdd.setName("针织厂");
        assertEquals(FACTORY_NODE_A, service.create(PartnerArchiveEnum.FACTORY, factoryAdd));

        PartnerSupplierCategoryAddDTO supplierAdd = new PartnerSupplierCategoryAddDTO();
        supplierAdd.setCode("001");
        supplierAdd.setName("面料商");
        assertEquals(SUPPLIER_NODE_A, service.create(PartnerArchiveEnum.SUPPLIER, supplierAdd));

        // 同树编码重复直接拒绝
        BusinessException duplicate = assertThrows(BusinessException.class,
                () -> service.create(PartnerArchiveEnum.FACTORY, factoryAdd));
        assertEquals(UserErrorCode.ALREADY_EXIST, duplicate.getErrorCode());

        // 关闭多语言配置时提交译名拒绝
        PartnerFactoryCategoryAddDTO intlAdd = new PartnerFactoryCategoryAddDTO();
        intlAdd.setCode("002");
        intlAdd.setName("梭织厂");
        intlAdd.setNameEn("Woven");
        BusinessException intlError = assertThrows(BusinessException.class,
                () -> service.create(PartnerArchiveEnum.FACTORY, intlAdd));
        assertEquals(UserErrorCode.PARAM_ERROR, intlError.getErrorCode());

        // 混身份父节点在当前树锁不到记录，拒绝新增
        PartnerFactoryCategoryAddDTO crossParentAdd = new PartnerFactoryCategoryAddDTO();
        crossParentAdd.setParentId(SUPPLIER_NODE_A);
        crossParentAdd.setCode("003");
        crossParentAdd.setName("子分类");
        when(partnerCategoryDao.lockNodes(PartnerArchiveEnum.FACTORY.getValue(), List.of(SUPPLIER_NODE_A)))
                .thenReturn(List.of());
        BusinessException parentError = assertThrows(BusinessException.class,
                () -> service.create(PartnerArchiveEnum.FACTORY, crossParentAdd));
        assertEquals(UserErrorCode.DATA_NOT_EXIST, parentError.getErrorCode());
    }

    /**
     * 新建选择有历史环的父级 -> 逐级锁定 -> 拒绝引用，不落库。
     */
    @Test
    void rejectsNewCategoryUnderExistingCycle() {
        // 两个节点均属当前身份，单独验证任一节点都不能发现问题。
        var parent = entity(FACTORY_NODE_A, PartnerArchiveEnum.FACTORY, FACTORY_NODE_B, "A", "大类", 0, 1);
        // 上级反向指回第一个节点。
        var ancestor = entity(FACTORY_NODE_B, PartnerArchiveEnum.FACTORY, FACTORY_NODE_A, "B", "小类", 0, 1);
        // 模拟每次沿父链锁到一个节点。
        when(partnerCategoryDao.lockNodes(PartnerArchiveEnum.FACTORY.getValue(), List.of(FACTORY_NODE_A))).thenReturn(List.of(parent));
        when(partnerCategoryDao.lockNodes(PartnerArchiveEnum.FACTORY.getValue(), List.of(FACTORY_NODE_B))).thenReturn(List.of(ancestor));
        // 直接调用后端创建入口，模拟绕过下拉候选。
        var input = new PartnerFactoryCategoryAddDTO();
        // 分类编码本身合法，唯一异常为所选父链。
        input.setParentId(FACTORY_NODE_A);
        input.setCode("003");
        input.setName("子分类");
        // 须在插入前按参数异常拒绝。
        assertTrue(assertThrows(BusinessException.class, () -> service.create(PartnerArchiveEnum.FACTORY, input)).getMessage().contains("循环"));
    }

    /**
     * 下发分类按本地授权编辑，来源标识不随主档更新。
     * 执行流程：只读用户尝试改名 -> 授予名称修改权并夹带编码 -> 仅修改名称并保留旧版本条件。
     */
    @Test
    void localUserCanEditOnlyGrantedFieldsOnSuppliedCategory() {
        // 同时具有来源企业和分类标识的供应商分类，验证来源键不会进入变更列。
        var row = entity(SUPPLIER_NODE_A, PartnerArchiveEnum.SUPPLIER, null, "EXT1", "原分类", 0, 3);
        // 锁定数据保留两个原始来源标识。
        row.setSourceTenantId("tenant-ext");
        row.setSourceId("upstream");
        // 两次提交读取同一版本，第一次无权输入不得写库。
        when(partnerCategoryDao.lockNodes(PartnerArchiveEnum.SUPPLIER.getValue(), List.of(SUPPLIER_NODE_A)))
                .thenReturn(List.of(row));
        // 本地用户仅能改名，编码变更用于验证合并范围。
        var input = new PartnerSupplierCategoryUpdateDTO();
        // 保留原主键、版本并显式提交两个业务字段。
        input.setId(SUPPLIER_NODE_A);
        input.setVersion(3);
        input.setName("新分类");
        input.setCode("CHANGED");
        // 用户尚无任何字段修改权，验证服务端按权限忽略两项变更。
        setUser(false, List.of("partner:supplierCategory:update"),
                List.of(grant("partnerSupplierCategory", "name", true, false)));
        RequestUtil.recordSubmittedProperties(input, Set.of("id", "version", "name", "code"));
        service.update(PartnerArchiveEnum.SUPPLIER, input);
        verify(partnerCategoryDao, never()).update(any(), any());
        // 仅授予名称修改权，编码与来源均不能回写。
        setUser(false, List.of("partner:supplierCategory:update"),
                List.of(grant("partnerSupplierCategory", "name", true, true)));
        RequestUtil.recordSubmittedProperties(input, Set.of("id", "version", "name", "code"));
        // 验证更新实体仅持有期望版本，差异集合仅包含已授权列。
        when(partnerCategoryDao.update(any(PartnerCategoryEntity.class), any())).thenAnswer(call -> {
            // 实体中的非空值会随差异集合一起写库，因此来源字段必须缺省。
            PartnerCategoryEntity patch = call.getArgument(0);
            // 检查版本和来源列均未被本地客户端篡改。
            assertEquals(3, patch.getVersion());
            assertNull(patch.getSourceTenantId());
            assertNull(patch.getSourceId());
            // 当前已授权的唯一变化是分类名称。
            LambdaUpdateWrapper<?> changes = call.getArgument(1);
            // 来源和编码不得出现在更新列中。
            assertTrue(changes.getSqlSet().startsWith("name="));
            assertFalse(changes.getSqlSet().contains(","));
            assertTrue(changes.getParamNameValuePairs().containsValue("新分类"));
            return 1;
        });
        // 本地用户可正常维护外部下发记录，不依赖其来源字段查看权限。
        service.update(PartnerArchiveEnum.SUPPLIER, input);
        verify(partnerCategoryDao).update(any(PartnerCategoryEntity.class), any());
    }

    /**
     * 验证编辑不改上级、显式清空可空字段、无变化零写库、开放应用来源保护及过期版本冲突。
     *
     * <p>执行流程：步骤一 -> 开放应用改写外部下发分类时拒绝 ->
     * 步骤二 -> 编辑夹带 parentId 拒绝；过期版本报 30038 ->
     * 步骤三 -> 无变化更新零写库；合法修改名称并显式清空 ERP 映射成功更新。</p>
     */
    @Test
    void guardsExternalSourceExplicitClearNoOpAndStaleVersionOnUpdate() {
        // 开放应用不能通过普通编辑接口改写已下发的分类。
        RequestUtil.setOpenAccount(OPERATOR_ID);
        PartnerCategoryEntity external = entity(FACTORY_NODE_A, PartnerArchiveEnum.FACTORY, null, "EXT1", "外来分类", 0, 2);
        external.setSourceTenantId("tenant-ext");
        when(partnerCategoryDao.lockNodes(PartnerArchiveEnum.FACTORY.getValue(), List.of(FACTORY_NODE_A)))
                .thenReturn(List.of(external));

        PartnerFactoryCategoryUpdateDTO extInput = new PartnerFactoryCategoryUpdateDTO();
        extInput.setId(FACTORY_NODE_A);
        extInput.setVersion(2);
        extInput.setName("改名");
        RequestUtil.recordSubmittedProperties(extInput, Set.of("id", "version", "name"));
        BusinessException extError = assertThrows(BusinessException.class,
                () -> service.update(PartnerArchiveEnum.FACTORY, extInput));
        assertEquals(UserErrorCode.NO_PERMISSION, extError.getErrorCode());
        // 以下改为本地权限上下文，继续验证特定操作的字段白名单。
        RequestUtil.setOpenAccount(null);

        // 夹带 parentId 触发动作允许字段拦截
        PartnerFactoryCategoryUpdateDTO badInput = new PartnerFactoryCategoryUpdateDTO();
        badInput.setId(FACTORY_NODE_A);
        badInput.setVersion(2);
        badInput.setParentId(FACTORY_NODE_B);
        RequestUtil.recordSubmittedProperties(badInput, Set.of("id", "version", "parentId"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(PartnerArchiveEnum.FACTORY, badInput)).getErrorCode());

        // 正常本地节点测试版本冲突、无变化与显式清空
        PartnerCategoryEntity local = entity(FACTORY_NODE_B, PartnerArchiveEnum.FACTORY, null, "002", "毛织厂", 1, 3);
        local.setErpMappingId("ERP001");
        when(partnerCategoryDao.lockNodes(PartnerArchiveEnum.FACTORY.getValue(), List.of(FACTORY_NODE_B)))
                .thenReturn(List.of(local));

        PartnerFactoryCategoryUpdateDTO stale = new PartnerFactoryCategoryUpdateDTO();
        stale.setId(FACTORY_NODE_B);
        stale.setVersion(2);
        stale.setName("新名");
        RequestUtil.recordSubmittedProperties(stale, Set.of("id", "version", "name"));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                assertThrows(BusinessException.class, () -> service.update(PartnerArchiveEnum.FACTORY, stale)).getErrorCode());

        PartnerFactoryCategoryUpdateDTO noOp = new PartnerFactoryCategoryUpdateDTO();
        noOp.setId(FACTORY_NODE_B);
        noOp.setVersion(3);
        noOp.setName("毛织厂");
        RequestUtil.recordSubmittedProperties(noOp, Set.of("id", "version", "name"));
        service.update(PartnerArchiveEnum.FACTORY, noOp);
        verify(partnerCategoryDao, never()).update(any(), any());

        PartnerFactoryCategoryUpdateDTO clearErp = new PartnerFactoryCategoryUpdateDTO();
        clearErp.setId(FACTORY_NODE_B);
        clearErp.setVersion(3);
        clearErp.setName("高端毛织厂");
        clearErp.setErpMappingId(null);
        RequestUtil.recordSubmittedProperties(clearErp, Set.of("id", "version", "name", "erpMappingId"));
        when(partnerCategoryDao.update(any(PartnerCategoryEntity.class), any())).thenReturn(1);
        service.update(PartnerArchiveEnum.FACTORY, clearErp);
        verify(partnerCategoryDao, times(1)).update(any(PartnerCategoryEntity.class), any());
    }

    /**
     * 分类编码按当前树的修改权限变更，其他操作不接收改码。
     * 步骤一 -> 使用只读授权尝试改码 -> 步骤二 -> 授权并保存 -> 步骤三 -> 复核重码与非法移动均拒绝。
     */
    @Test
    void updatesCategoryCodeOnlyInAuthorizedEdit() {
        // 锁定本地加工厂分类，已有编码保持原始前导零。
        PartnerCategoryEntity local = entity(FACTORY_NODE_B, PartnerArchiveEnum.FACTORY, null, "002", "毛织厂", 1, 3);
        when(partnerCategoryDao.lockNodes(PartnerArchiveEnum.FACTORY.getValue(), List.of(FACTORY_NODE_B)))
                .thenReturn(List.of(local));
        // 客户端只提交编码、原主键及原版本，不能附带修改分类名称。
        PartnerFactoryCategoryUpdateDTO input = new PartnerFactoryCategoryUpdateDTO();
        input.setId(FACTORY_NODE_B);
        input.setVersion(3);
        input.setCode(" 00-Ab ");
        // 只读字段由 FieldAccess.merge 忽略，必须验证没有发出任何写操作。
        setUser(false, List.of("partner:factoryCategory:update"),
                List.of(grant("partnerFactoryCategory", "code", true, false)));
        RequestUtil.recordSubmittedProperties(input, Set.of("id", "version", "code"));
        service.update(PartnerArchiveEnum.FACTORY, input);
        verify(partnerCategoryDao, never()).update(any(), any());
        // 有修改权时保留原主键和版本。第二次更新模拟并发占码触发的数据库唯一键冲突。
        setUser(true, List.of(), List.of());
        RequestUtil.recordSubmittedProperties(input, Set.of("id", "version", "code"));
        when(partnerCategoryDao.update(any(PartnerCategoryEntity.class), any())).thenReturn(1)
                .thenThrow(new org.springframework.dao.DuplicateKeyException("occupied"));
        service.update(PartnerArchiveEnum.FACTORY, input);
        verify(partnerCategoryDao, times(1)).update(any(PartnerCategoryEntity.class), any());
        assertEquals(UserErrorCode.ALREADY_EXIST,
                assertThrows(BusinessException.class, () -> service.update(PartnerArchiveEnum.FACTORY, input)).getErrorCode());
        // 改码不能借移动权限绕过普通编辑权限。
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.move(PartnerArchiveEnum.FACTORY, input)).getErrorCode());
    }

    /**
     * 验证移动子树防环、移至一级置空 parentId、缺少 parentId 修改权拒绝及跨树目标拒绝。
     *
     * <p>执行流程：步骤一 -> 缺 parentId 修改权报 30005 ->
     * 步骤二 -> 移动到自身或后代节点报 PARAM_ERROR ->
     * 步骤三 -> 合法移至一级（parentId = null）成功执行带版本号更新。</p>
     */
    @Test
    void validatesMovePermissionCycleProtectionAndMoveToRoot() {
        // 缺少 parentId 修改权直接报 30005
        setUser(false, List.of("partner:factoryCategory:move"),
                List.of(grant("partnerFactoryCategory", "parentId", true, false)));
        PartnerFactoryCategoryUpdateDTO noFieldPerm = new PartnerFactoryCategoryUpdateDTO();
        noFieldPerm.setId(FACTORY_NODE_A);
        noFieldPerm.setVersion(1);
        noFieldPerm.setParentId(null);
        RequestUtil.recordSubmittedProperties(noFieldPerm, Set.of("id", "version", "parentId"));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.move(PartnerArchiveEnum.FACTORY, noFieldPerm)).getErrorCode());

        // 切换管理员验证防环与移至一级
        setUser(true, List.of(), List.of());
        PartnerCategoryEntity parent = entity(FACTORY_NODE_A, PartnerArchiveEnum.FACTORY, null, "A", "大类", 0, 1);
        PartnerCategoryEntity child = entity(FACTORY_NODE_B, PartnerArchiveEnum.FACTORY, FACTORY_NODE_A, "B", "小类", 0, 1);
        // 下发节点与本地节点一样可凭移动权限改换上级。
        child.setSourceTenantId("tenant-ext");
        when(partnerCategoryDao.lockNodes(PartnerArchiveEnum.FACTORY.getValue(), List.of(FACTORY_NODE_A, FACTORY_NODE_B)))
                .thenReturn(List.of(parent, child));
        when(partnerCategoryDao.selectDescendantIds(PartnerArchiveEnum.FACTORY.getValue(), FACTORY_NODE_A))
                .thenReturn(List.of(FACTORY_NODE_B));

        // 移动父节点到其下级子节点必须拦截
        PartnerFactoryCategoryUpdateDTO cycleMove = new PartnerFactoryCategoryUpdateDTO();
        cycleMove.setId(FACTORY_NODE_A);
        cycleMove.setVersion(1);
        cycleMove.setParentId(FACTORY_NODE_B);
        RequestUtil.recordSubmittedProperties(cycleMove, Set.of("id", "version", "parentId"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.move(PartnerArchiveEnum.FACTORY, cycleMove)).getErrorCode());

        // 移动子节点至一级根（parentId = null）
        when(partnerCategoryDao.lockNodes(PartnerArchiveEnum.FACTORY.getValue(), List.of(FACTORY_NODE_B)))
                .thenReturn(List.of(child));
        when(partnerCategoryDao.lockSiblings(PartnerArchiveEnum.FACTORY.getValue(), null))
                .thenReturn(List.of(parent));
        when(partnerCategoryDao.update(any(PartnerCategoryEntity.class), any())).thenReturn(1);

        PartnerFactoryCategoryUpdateDTO moveToRoot = new PartnerFactoryCategoryUpdateDTO();
        moveToRoot.setId(FACTORY_NODE_B);
        moveToRoot.setVersion(1);
        moveToRoot.setParentId(null);
        RequestUtil.recordSubmittedProperties(moveToRoot, Set.of("id", "version", "parentId"));
        service.move(PartnerArchiveEnum.FACTORY, moveToRoot);
        verify(partnerCategoryDao, times(1)).update(any(PartnerCategoryEntity.class), any());
    }

    /**
     * 验证同级调序：同序并列排开后仅换相邻项、末项下移边界拒绝及仅授上移权禁止下移。
     *
     * <p>执行流程：步骤一 -> 仅授 up 权提交 down 方向报 30005 ->
     * 步骤二 -> 三条同序 0 的同级记录把中间项 B 上移与 A 交换，验证 A/B/C 均按排开后交换结果持久化 ->
     * 步骤三 -> 末项 C 尝试下移报边界 PARAM_ERROR。</p>
     */
    @Test
    void handlesTiedSiblingOrderSwapBoundaryAndDirectionPermission() {
        // 仅授上移操作权但提交 down 方向必须拒绝
        setUser(false, List.of("partner:factoryCategory:up"),
                List.of(grant("partnerFactoryCategory", "sortOrder", true, true)));
        PartnerFactoryCategoryUpdateDTO wrongDir = new PartnerFactoryCategoryUpdateDTO();
        wrongDir.setId(FACTORY_NODE_A);
        wrongDir.setVersion(1);
        wrongDir.setAdjacentId(FACTORY_NODE_B);
        wrongDir.setAdjacentVersion(1);
        wrongDir.setDirection(PartnerCategoryService.DIRECTION_DOWN);
        RequestUtil.recordSubmittedProperties(wrongDir, Set.of("id", "version", "adjacentId", "adjacentVersion", "direction"));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.changeOrder(PartnerArchiveEnum.FACTORY, wrongDir)).getErrorCode());

        // 三项同序号 0：[A(0), B(0), C(0)]，B 上移与 A 交换 -> 结果 B=0, A=1, C=2（B 原就是 0 不必写库，A 和 C 写库）
        setUser(true, List.of(), List.of());
        PartnerCategoryEntity nodeA = entity(FACTORY_NODE_A, PartnerArchiveEnum.FACTORY, null, "A", "甲", 0, 1);
        PartnerCategoryEntity nodeB = entity(FACTORY_NODE_B, PartnerArchiveEnum.FACTORY, null, "B", "乙", 0, 1);
        PartnerCategoryEntity nodeC = entity(FACTORY_NODE_C, PartnerArchiveEnum.FACTORY, null, "C", "丙", 0, 1);
        // 调序涉及同序号被动移位的第三项，不得借此绕过开放应用的来源限制。
        nodeC.setSourceId("sibling-ext");

        when(partnerCategoryDao.lockNodes(PartnerArchiveEnum.FACTORY.getValue(), List.of(FACTORY_NODE_A, FACTORY_NODE_B)))
                .thenReturn(List.of(nodeA, nodeB));
        when(partnerCategoryDao.lockSiblings(PartnerArchiveEnum.FACTORY.getValue(), null))
                .thenReturn(List.of(nodeA, nodeB, nodeC));
        when(partnerCategoryDao.update(any(PartnerCategoryEntity.class), any())).thenReturn(1);

        PartnerFactoryCategoryUpdateDTO moveUp = new PartnerFactoryCategoryUpdateDTO();
        moveUp.setId(FACTORY_NODE_B);
        moveUp.setVersion(1);
        moveUp.setAdjacentId(FACTORY_NODE_A);
        moveUp.setAdjacentVersion(1);
        moveUp.setDirection(PartnerCategoryService.DIRECTION_UP);
        RequestUtil.recordSubmittedProperties(moveUp, Set.of("id", "version", "adjacentId", "adjacentVersion", "direction"));
        // 应用交换两个本地节点时也须先核验所有受影响项，拒绝后没有部分写入。
        RequestUtil.setOpenAccount(OPERATOR_ID);
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.changeOrder(PartnerArchiveEnum.FACTORY, moveUp)).getErrorCode());
        verify(partnerCategoryDao, never()).update(any(), any());
        // 管理端可以在同级交换下发分类并排开其他同序项。
        RequestUtil.setOpenAccount(null);
        nodeA.setSourceTenantId("tenant-ext");
        service.changeOrder(PartnerArchiveEnum.FACTORY, moveUp);
        // 排开后 [0, 1, 2] 交换 A/B -> B=0(未变), A=1(更新), C=2(更新)，共写库 2 次
        verify(partnerCategoryDao, times(2)).update(any(PartnerCategoryEntity.class), any());

        // 末项 C 尝试下移必须拦截
        when(partnerCategoryDao.lockNodes(PartnerArchiveEnum.FACTORY.getValue(), List.of(FACTORY_NODE_B, FACTORY_NODE_C)))
                .thenReturn(List.of(nodeB, nodeC));
        PartnerFactoryCategoryUpdateDTO moveLastDown = new PartnerFactoryCategoryUpdateDTO();
        moveLastDown.setId(FACTORY_NODE_C);
        moveLastDown.setVersion(1);
        moveLastDown.setAdjacentId(FACTORY_NODE_B);
        moveLastDown.setAdjacentVersion(1);
        moveLastDown.setDirection(PartnerCategoryService.DIRECTION_DOWN);
        RequestUtil.recordSubmittedProperties(moveLastDown, Set.of("id", "version", "adjacentId", "adjacentVersion", "direction"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.changeOrder(PartnerArchiveEnum.FACTORY, moveLastDown)).getErrorCode());
    }

    /**
     * 验证删除前置校验（有下级拒删、有停用档案或非首位引用拒删、无引用正常软删释放编码）。
     *
     * <p>执行流程：步骤一 -> 存在下级拒删 ->
     * 步骤二 -> 存在档案引用拒删 ->
     * 步骤三 -> 无下级无引用按旧版本调用 softDelete 成功。</p>
     */
    @Test
    void blocksDeleteWhenChildrenOrArchiveReferencesExist() {
        PartnerCategoryEntity node = entity(SUPPLIER_NODE_A, PartnerArchiveEnum.SUPPLIER, null, "S1", "面料", 0, 4);
        // 即使只有来源分类标识，删除也须保留引用校验。
        node.setSourceId("upstream");
        when(partnerCategoryDao.lockNodes(PartnerArchiveEnum.SUPPLIER.getValue(), List.of(SUPPLIER_NODE_A)))
                .thenReturn(List.of(node));

        PartnerSupplierCategoryUpdateDTO deleteInput = new PartnerSupplierCategoryUpdateDTO();
        deleteInput.setId(SUPPLIER_NODE_A);
        deleteInput.setVersion(4);
        RequestUtil.recordSubmittedProperties(deleteInput, Set.of("id", "version"));

        // 开放应用仍不能删除其他来源的节点。
        RequestUtil.setOpenAccount(OPERATOR_ID);
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.delete(PartnerArchiveEnum.SUPPLIER, deleteInput)).getErrorCode());
        // 本地删除与来源无关，仍只允许叶子且无引用。
        RequestUtil.setOpenAccount(null);

        // 有下级分类拒删
        when(partnerCategoryDao.hasChildren(PartnerArchiveEnum.SUPPLIER.getValue(), SUPPLIER_NODE_A)).thenReturn(true);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.delete(PartnerArchiveEnum.SUPPLIER, deleteInput)).getErrorCode());

        // 无下级但有有效档案引用（含停用与多选非首位）拒删
        when(partnerCategoryDao.hasChildren(PartnerArchiveEnum.SUPPLIER.getValue(), SUPPLIER_NODE_A)).thenReturn(false);
        when(partnerCategoryDao.hasReferences(SUPPLIER_NODE_A)).thenReturn(true);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.delete(PartnerArchiveEnum.SUPPLIER, deleteInput)).getErrorCode());

        // 无引用时条件软删成功
        when(partnerCategoryDao.hasReferences(SUPPLIER_NODE_A)).thenReturn(false);
        when(partnerCategoryDao.softDelete(eq(PartnerArchiveEnum.SUPPLIER.getValue()), eq(SUPPLIER_NODE_A), eq(4), eq(OPERATOR_ID), any()))
                .thenReturn(1);
        service.delete(PartnerArchiveEnum.SUPPLIER, deleteInput);
        verify(partnerCategoryDao, times(1))
                .softDelete(eq(PartnerArchiveEnum.SUPPLIER.getValue()), eq(SUPPLIER_NODE_A), eq(4), eq(OPERATOR_ID), any());
    }

    /**
     * 验证供应商导入三级路径解析：缺级返回 null、唯一命中复用保留原编码、缺码自动发号、同名歧义与同码异项拦截。
     *
     * <p>执行流程：步骤一 -> 缺二级或三级名称返回 null 且零写库 ->
     * 步骤二 -> 一级复用已有节点保留旧编码、二三级补建且缺编码时使用供应商分类通用单号 ->
     * 步骤三 -> 同级同名歧义报 PARAM_ERROR；新建命中整树已占编码报 ALREADY_EXIST；缺创建权报 NO_PERMISSION。</p>
     */
    @Test
    void resolvesOrCreatesThreeLevelPathForSupplierImport() {
        // 1. 缺级直接返回 null，不建半条路径
        assertNull(service.resolveOrCreatePath(PartnerArchiveEnum.SUPPLIER, List.of("一级", "二级", ""), null));
        verify(partnerCategoryDao, never()).insert(any(PartnerCategoryEntity.class));

        // 2. 一级复用并保留 KEEP-01，二级保留旧码，三级自动发号。
        PartnerCategoryEntity l1Existing = entity(101L, PartnerArchiveEnum.SUPPLIER, null, "KEEP-01", "面料", 0, 0);
        when(partnerCategoryDao.lockSiblings(PartnerArchiveEnum.SUPPLIER.getValue(), null))
                .thenReturn(List.of(l1Existing));
        when(partnerCategoryDao.lockSiblings(PartnerArchiveEnum.SUPPLIER.getValue(), 101L))
                .thenReturn(List.of());
        when(partnerCategoryDao.lockSiblings(PartnerArchiveEnum.SUPPLIER.getValue(), 202L))
                .thenReturn(List.of());
        when(partnerCategoryDao.selectOne(any(), eq(true))).thenReturn(null);
        when(partnerCategoryDao.selectOne(any())).thenReturn(null);

        final long[] nextId = {202L, 303L};
        final int[] seq = {0};
        List<PartnerCategoryEntity> inserted = new java.util.ArrayList<>();
        when(partnerCategoryDao.insert(any(PartnerCategoryEntity.class))).thenAnswer(inv -> {
            PartnerCategoryEntity row = inv.getArgument(0);
            row.setId(nextId[seq[0]++]);
            inserted.add(row);
            return 1;
        });

        Long leafId = service.resolveOrCreatePath(
                PartnerArchiveEnum.SUPPLIER,
                List.of("面料", "针织", "纯棉"),
                List.of("", "KNIT", "")
        );
        assertEquals(303L, leafId);
        assertEquals(2, inserted.size());
        assertEquals("KNIT", inserted.get(0).getCode());
        assertEquals(101L, inserted.get(0).getParentId());
        assertEquals("GL2612291030000002", inserted.get(1).getCode());
        verify(numbers).generateOrderNo(BizOrderTypeEnum.PARTNER_SUPPLIER_CATEGORY);
        assertEquals(202L, inserted.get(1).getParentId());

        // 3. 同级同名歧义报错
        PartnerCategoryEntity dupA = entity(401L, PartnerArchiveEnum.SUPPLIER, null, "C1", "重名分类", 0, 0);
        PartnerCategoryEntity dupB = entity(402L, PartnerArchiveEnum.SUPPLIER, null, "C2", "重名分类", 1, 0);
        when(partnerCategoryDao.lockSiblings(PartnerArchiveEnum.SUPPLIER.getValue(), null))
                .thenReturn(List.of(dupA, dupB));
        assertEquals(UserErrorCode.PARAM_ERROR, assertThrows(BusinessException.class,
                () -> service.resolveOrCreatePath(PartnerArchiveEnum.SUPPLIER, List.of("重名分类", "二", "三"), null)).getErrorCode());

        // 4. 新建撞整树已有编码（同码异项）报错
        when(partnerCategoryDao.lockSiblings(PartnerArchiveEnum.SUPPLIER.getValue(), null))
                .thenReturn(List.of());
        PartnerCategoryEntity occupied = entity(501L, PartnerArchiveEnum.SUPPLIER, 999L, "USED-CODE", "其他位置", 0, 0);
        when(partnerCategoryDao.selectOne(any())).thenReturn(occupied);
        when(partnerCategoryDao.selectOne(any(), eq(true))).thenReturn(occupied);
        assertEquals(UserErrorCode.ALREADY_EXIST, assertThrows(BusinessException.class,
                () -> service.resolveOrCreatePath(PartnerArchiveEnum.SUPPLIER,
                        List.of("新一级", "新二级", "新三级"), List.of("USED-CODE", "C2", "C3"))).getErrorCode());

        // 5. 缺少供应商分类新建操作权时拒绝补建节点
        setUser(false, List.of("partner:supplier:import"),
                List.of(grant("partnerSupplierCategory", "code", true, true),
                        grant("partnerSupplierCategory", "name", true, true)));
        when(partnerCategoryDao.selectOne(any())).thenReturn(null);
        when(partnerCategoryDao.selectOne(any(), eq(true))).thenReturn(null);
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                () -> service.resolveOrCreatePath(PartnerArchiveEnum.SUPPLIER,
                        List.of("无权一级", "无权二级", "无权三级"), null)).getErrorCode());
    }

    /**
     * 验证 PartnerCategoryDao.xml 映射语句可正确解析，且 hasReferences 覆盖停用档案与多选非首位归属。
     *
     * <p>执行流程：步骤一 -> 解析 PartnerCategoryDao.xml ->
     * 步骤二 -> 验证 lockNodes、lockSiblings、hasChildren、hasReferences、selectDescendantIds、softDelete 均已注册且 SQL 条件合规。</p>
     */
    @Test
    void parsesPartnerCategoryMapperXmlAndVerifiesReferenceSql() throws Exception {
        Configuration configuration = new Configuration();
        String resource = "mapper/business/partner/PartnerCategoryDao.xml";
        try (InputStream stream = Resources.getResourceAsStream(resource)) {
            assertNotNull(stream);
            XMLMapperBuilder builder = new XMLMapperBuilder(stream, configuration, resource, configuration.getSqlFragments());
            builder.parse();
        }
        String ns = PartnerCategoryDao.class.getName();
        BoundSql hasRefSql = configuration.getMappedStatement(ns + ".hasReferences").getBoundSql(Map.of("id", FACTORY_NODE_A));
        String refSql = hasRefSql.getSql().toLowerCase();
        assertTrue(refSql.contains("partner_archive_category"));
        assertTrue(refSql.contains("partner_archive"));
        assertTrue(refSql.contains("for update"));
        // 核实不限制 status 与 sort_order，确保停用档案与多选非首位均被拦截
        assertFalse(refSql.contains("status"));
        assertFalse(refSql.contains("sort_order"));

        BoundSql lockNodesSql = configuration.getMappedStatement(ns + ".lockNodes")
                .getBoundSql(Map.of("type", 2, "ids", List.of(FACTORY_NODE_A, FACTORY_NODE_B)));
        assertTrue(lockNodesSql.getSql().toLowerCase().contains("order by id asc"));
        assertTrue(lockNodesSql.getSql().toLowerCase().contains("for update"));

        BoundSql descendantsSql = configuration.getMappedStatement(ns + ".selectDescendantIds")
                .getBoundSql(Map.of("type", 2, "rootId", FACTORY_NODE_A));
        assertTrue(descendantsSql.getSql().toLowerCase().contains("with recursive"));

        BoundSql softDeleteSql = configuration.getMappedStatement(ns + ".softDelete")
                .getBoundSql(Map.of("type", 2, "id", FACTORY_NODE_A, "expectedVersion", 1,
                        "updateBy", OPERATOR_ID, "updateTime", LocalDateTime.now()));
        assertTrue(softDeleteSql.getSql().toLowerCase().contains("deleted = 1"));
        assertTrue(softDeleteSql.getSql().toLowerCase().contains("version = version + 1"));
    }

    /**
     * 构造测试用分类实体。
     */
    private PartnerCategoryEntity entity(Long id, PartnerArchiveEnum type, Long parentId,
                                         String code, String name, int sortOrder, int version) {
        PartnerCategoryEntity row = new PartnerCategoryEntity();
        row.setId(id);
        row.setCategoryType(type.getValue());
        row.setParentId(parentId);
        row.setCode(code);
        row.setName(name);
        row.setSortOrder(sortOrder);
        row.setVersion(version);
        row.setDeleted(0);
        return row;
    }

    /**
     * 配置模拟多语言开关返回。
     */
    private void setConfiguration(boolean useIntl) {
        PartnerConfigurationVO vo = new PartnerConfigurationVO();
        vo.setUseIntl(useIntl);
        vo.setImportEnabled(false);
        when(partnerArchiveService.queryConfiguration(any(), eq(true))).thenReturn(vo);
    }

    /**
     * 绑定当前测试线程的操作人与权限上下文。
     */
    private void setUser(boolean admin, List<String> perms, List<UserPermission.FieldGrant> fieldGrants) {
        RequestUtil.setRequestUser(new StubRequestUser(OPERATOR_ID, admin));
        UserPermission permission = new UserPermission();
        permission.setPermissionList(perms);
        permission.setFieldPermissions(fieldGrants);
        RequestUtil.setPermissionSource(() -> permission);
    }

    /**
     * 构造单条字段授权项。
     */
    private UserPermission.FieldGrant grant(String resource, String field, boolean canView, boolean canEdit) {
        UserPermission.FieldGrant grant = new UserPermission.FieldGrant();
        grant.setResourceCode(resource);
        grant.setFieldCode(field);
        grant.setCanView(canView);
        grant.setCanEdit(canEdit);
        return grant;
    }

    /**
     * 测试用请求用户实现。
     */
    private record StubRequestUser(Long id, boolean admin) implements RequestUser {
        @Override
        public Long getId() {
            return id;
        }

        @Override
        public UserTypeEnum getUserType() {
            return UserTypeEnum.ADMIN_USER;
        }

        @Override
        public String getUserName() {
            return "test-operator";
        }

        @Override
        public String getIp() {
            return "127.0.0.1";
        }

        @Override
        public String getUserAgent() {
            return "junit";
        }

        @Override
        public Boolean getAdministratorFlag() {
            return admin;
        }
    }
}
