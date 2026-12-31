package com.diluxue.diplus.boot.module.business.product.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseService;
import com.diluxue.diplus.boot.module.business.product.application.dao.ProductApplicationDao;
import com.diluxue.diplus.boot.module.business.product.application.domain.entity.ProductApplicationEntity;
import com.diluxue.diplus.boot.module.business.product.application.service.impl.ProductApplicationServiceImpl;
import com.diluxue.diplus.boot.module.business.product.category.domain.vo.ProductCategoryVO;
import com.diluxue.diplus.boot.module.business.product.category.service.ProductCategoryService;
import com.diluxue.diplus.boot.module.business.product.label.dao.ProductLabelDao;
import com.diluxue.diplus.boot.module.business.product.label.domain.entity.ProductLabelEntity;
import com.diluxue.diplus.boot.module.business.product.label.service.ProductLabelService;
import com.diluxue.diplus.boot.module.business.product.pattern.dao.ProductPatternDao;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity;
import com.diluxue.diplus.boot.module.business.product.pattern.service.ProductPatternService;
import com.diluxue.diplus.boot.module.business.product.priceratio.dao.ProductPriceRatioDao;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.entity.ProductPriceRatioEntity;
import com.diluxue.diplus.boot.module.business.product.priceratio.service.ProductPriceRatioService;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.dao.ProductSizeTranslateDao;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.entity.ProductSizeTranslateEntity;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.service.ProductSizeTranslateService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 离线核对产品档案扩展引用的真实主键、来源权限和业务范围。
 *
 * @author Codex
 * @since 2026/12/30
 */
class ProductReferenceSourceTest {
    /** 每个例子都含两个候选键，期望一次按原档权限批量过滤。 */
    private static final List<Long> KEYS = List.of(701L, 702L);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final DataScopeOperations scopes = new DataScopeOperations(resolver);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final PageDesignService design = mock(PageDesignService.class);

    /** 初始化真实实体元数据 -> 核对五张原表的逻辑删除过滤。 */
    @BeforeAll
    static void initEntities() {
        for (var type : List.of(ProductApplicationEntity.class, ProductLabelEntity.class, ProductPatternEntity.class,
                ProductPriceRatioEntity.class, ProductSizeTranslateEntity.class)) {
            // Lambda 查询列从生产实体解析，不依赖测试库原表。
            var metadata = TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            assertTrue(metadata.isWithLogicDelete(), type.getName());
        }
    }

    /** 模拟应用会话的有效操作交集 -> 每次替换后强制按新权限读取。 */
    private void permissions(String... keys) {
        var grants = new UserPermission();
        grants.setPermissionList(List.of(keys));
        RequestUtil.setOpenAccount(9L);
        RequestUtil.setPermissionSource(() -> grants);
    }

    /** 清理应用和路由 -> 清理授权快照，防止不同用例的权限串用。 */
    @AfterEach
    void clearContext() {
        RequestUtil.setRequestUser(null);
        RequestUtil.setPermissionSource(null);
    }

    /** 只允许主键投影 -> 检查查询条件实际绑定两个候选及附加范围值。 */
    private static boolean bounded(Wrapper<?> query, Object... required) {
        // 渲染后再检查绑定参数，避免仅凭字符串出现列名而误判。
        var sql = query.getSqlSegment();
        assertEquals("id", query.getSqlSelect());
        assertTrue(sql.contains("id IN") && !sql.contains("FOR UPDATE"), sql);
        var params = ((LambdaQueryWrapper<?>) query).getParamNameValuePairs().values();
        assertTrue(params.containsAll(KEYS) && params.containsAll(List.of(required)), sql);
        return true;
    }

    /** 缺款号入口或字段时即使空键也拒绝 -> 两类共表记录分别限制类别和独立范围。 */
    @Test
    void bankAndPatternUseSeparateKindsAndPermissions() {
        // 复用真实版单筛选，包括款号和可选工艺库的子查询。
        var dao = mock(ProductPatternDao.class);
        var service = new ProductPatternService(dao, fields, design, scopes, resolver, null, null, null, null, null, null);
        assertEquals(Set.of(PageModule.productCraftBank, PageModule.productPattern), service.referenceModules());
        permissions("product:pattern:query");
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.productPattern, List.of()));
        permissions("product:pattern:query", "product:item:query");
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.productPattern, List.of()));
        when(fields.canView("productItem", "code")).thenReturn(true);
        when(fields.canView("productPattern", "itemId")).thenReturn(true);
        assertTrue(service.referenceIds(PageModule.productPattern, List.of()).isEmpty());
        verifyNoInteractions(dao, resolver);
        // 只允许当前用户的款号与版单，没有工艺库操作权时必须排除已关联工艺库的版单。
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_PATTERN))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 21L, List.of()));
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 22L, List.of())
                        .withProductStage(ResolvedDataScope.ProductStage.FORMAL));
        service.referenceIds(PageModule.productPattern, KEYS);
        verify(dao).selectList(argThat(q -> bounded(q, "PATTERN", 21L, 22L)
                && q.getSqlSegment().contains("product_item") && q.getSqlSegment().contains("s.design_flag=0")
                && q.getSqlSegment().contains("bank_id IS NULL")));
        // 旧范围即使覆盖全公司，未解析款类仍不能穿透版单引用。
        clearInvocations(dao);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 22L, List.of()));
        service.referenceIds(PageModule.productPattern, KEYS);
        verify(dao).selectList(argThat(q -> q.getSqlSegment().contains("product_item")
                && q.getSqlSegment().contains("AND 1=0")));
        // 同样的主键只能在授权工艺库范围内命中 BANK。
        clearInvocations(dao);
        permissions("product:craftBank:query");
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_CRAFT_BANK))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 23L, List.of()));
        service.referenceIds(PageModule.productCraftBank, KEYS);
        verify(dao).selectList(argThat(q -> bounded(q, "BANK", 23L) && !q.getSqlSegment().contains("product_item")));
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.productLabel, KEYS));
    }

    /** 款号申请只读本域范围 -> 不依赖目标产品档案的主键或授权。 */
    @Test
    void applicationsKeepTheOriginalReadScope() {
        var dao = mock(ProductApplicationDao.class);
        var service = new ProductApplicationServiceImpl(scopes, resolver, fields, null, null, null, null, design,
                null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        assertTrue(service.referenceIds(PageModule.productApplication, List.of()).isEmpty());
        verifyNoInteractions(dao, resolver);
        when(resolver.read(DataScopeTypeEnum.PRODUCT_APPLICATION))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 31L, List.of()));
        service.referenceIds(PageModule.productApplication, KEYS);
        verify(dao).selectList(argThat(q -> bounded(q, 31L) && q.getSqlSegment().contains("create_by")));
    }

    /** 打印单缺条码权拒绝 -> 补齐后按打印单范围查询，不回填明细或日志。 */
    @Test
    void labelRequiresBothSupportingPermissions() {
        var dao = mock(ProductLabelDao.class);
        var service = new ProductLabelService(null, scopes, resolver, fields, design, null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        permissions("product:item:query");
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.productLabel, List.of()));
        permissions("product:barcode:query");
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.productLabel, KEYS));
        verifyNoInteractions(dao, resolver);
        permissions("product:item:query", "product:barcode:query");
        when(resolver.read(DataScopeTypeEnum.PRODUCT_LABEL))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 31L, List.of(32L)));
        service.referenceIds(PageModule.productLabel, KEYS);
        verify(dao).selectList(argThat(q -> bounded(q, 32L) && q.getSqlSegment().contains("department_id")));
    }

    /** 缺操作、字段或路由依次拒绝 -> 有权时按可见仓库和分类求交。 */
    @Test
    void ratioRequiresWarehouseAndCategoryAndBothOpenRoutes() {
        var dao = mock(ProductPriceRatioDao.class);
        var stores = mock(BasicWarehouseService.class);
        var categories = mock(ProductCategoryService.class);
        var service = new ProductPriceRatioService(dao, design, null, fields, null, null, null, categories, stores, null, null);
        permissions("basic:warehouse:query");
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.productPriceRatio, List.of()));
        permissions("basic:warehouse:query", "product:category:query");
        when(fields.canView("basicWarehouse", "name")).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.productPriceRatio, List.of()));
        when(fields.canView("productCategory", "name")).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.productPriceRatio, List.of()));
        // 两个实际读取路由均需授权，空集合不加载仓库、分类或系数。
        var routes = new ArrayList<String>();
        RequestUtil.setOpenRouteVerifier(routes::add);
        assertTrue(service.referenceIds(PageModule.productPriceRatio, List.of()).isEmpty());
        assertEquals(List.of("GET /openapi/basic/warehouse/tree", "GET /openapi/product/category/list"), routes);
        verifyNoInteractions(stores, categories, dao);
        // 按原档筛选保留唯一已授权的仓库和分类。
        var store = new BasicWarehouseVO();
        store.setId(81L);
        var category = new ProductCategoryVO();
        category.setId(82L);
        when(stores.queryTree(any())).thenReturn(List.of(store));
        when(categories.queryList(any())).thenReturn(List.of(category));
        when(design.restrict(any(), eq("productPriceRatio"), isNull())).thenAnswer(call -> call.getArgument(0));
        service.referenceIds(PageModule.productPriceRatio, KEYS);
        verify(dao).selectList(argThat(q -> bounded(q, 81L, 82L) && q.getSqlSegment().contains("warehouse_id IN")
                && q.getSqlSegment().contains("category_id IN")));
        verify(stores).queryTree(any());
        verify(categories).queryList(any());
    }

    /** 码制翻译拒绝标准尺码模块 -> 查真实翻译行，只返回已命中的键。 */
    @Test
    void translationDoesNotMatchBySizeCode() {
        var dao = mock(ProductSizeTranslateDao.class);
        var service = new ProductSizeTranslateService(dao, design, null, fields, null, null);
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.productSize, KEYS));
        assertTrue(service.referenceIds(PageModule.productSizeTranslate, List.of()).isEmpty());
        verifyNoInteractions(dao, design);
        // 只返回可见翻译记录，不能因为另一码同名就多返回一行。
        var found = new ProductSizeTranslateEntity();
        found.setId(702L);
        when(dao.selectList(any())).thenReturn(List.of(found));
        when(design.restrict(any(), eq("productSizeTranslate"), isNull())).thenAnswer(call -> call.getArgument(0));
        assertEquals(List.of(702L), service.referenceIds(PageModule.productSizeTranslate, KEYS));
        verify(dao).selectList(argThat(q -> bounded(q) && !q.getSqlSegment().contains("size_code")));
    }
}
