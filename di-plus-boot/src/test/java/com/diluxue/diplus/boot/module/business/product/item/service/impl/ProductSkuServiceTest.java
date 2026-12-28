package com.diluxue.diplus.boot.module.business.product.item.service.impl;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.controller.admin.ProductItemController;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductPriceAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductPriceUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductSkuQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemBrandEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 条码和价格页面的权限、金额、来源和并发校验。
 *
 * @author Codex
 * @since 2026/12/28
 */
class ProductSkuServiceTest {

    /** 以真实登记规则核对同名字段的授权隔离。 */
    private final FieldAccess fields = new FieldAccess(ProductBarcodeVO.class, ProductBarcodeVO.Create.class,
            ProductBarcodeAddDTO.class, ProductBarcodeUpdateDTO.class, ProductBarcodeExcelVO.class,
            ProductSkuVO.class, ProductPriceVO.class, ProductPriceVO.Create.class, ProductPriceAddDTO.class,
            ProductPriceUpdateDTO.class, ProductPriceExcelVO.class);

    /** 关联权限和版本均通过父档复核。 */
    private final ProductItemDao items = mock(ProductItemDao.class);

    /** 所有拒绝路径必须不触发规格写入。 */
    private final ProductSkuDao skus = mock(ProductSkuDao.class);

    /** 构造范围内一款两种规格。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);

    /** 强制执行真实的服务层权限和状态校验。 */
    private final ProductItemServiceImpl service = new ProductItemServiceImpl(null, null, null, null, null,
            skus, null, null, null, null, null, fields, resolver, null, null);

    /** 零价与未定价需要区分。 */
    private final ProductSkuEntity first = new ProductSkuEntity();

    /** 执行流程：绑定最小身份 -> 创建可用父款与两个同款规格。 */
    @BeforeEach
    void setUp() {
        // 只提供调用链必需的身份和授权，避免依赖真实登录环境。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        ReflectionTestUtils.setField(service, "baseMapper", items);
        // 使用同一个范围对象约束两次锁定读取。
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 9L, List.of());
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        var item = new ProductItemEntity();
        item.setId(10L);
        item.setDisabledFlag(false);
        when(items.lockItems(List.of(10L), scope)).thenReturn(List.of(item));
        // 同款不同规格，不可将同款下第一条记录当作目标行。
        first.setId(20L);
        first.setItemId(10L);
        first.setVersion(3);
        first.setPriceApprovedFlag(false);
        first.setOutPrice(BigDecimal.ZERO);
        var other = new ProductSkuEntity();
        other.setId(21L);
        other.setItemId(10L);
        other.setVersion(4);
        other.setPriceApprovedFlag(true);
        when(items.lockSkus(List.of(10L), scope)).thenReturn(List.of(first, other));
    }

    /** 执行流程：移除本次测试的请求身份和字段提交记录。 */
    @AfterEach
    void clear() {
        // 避免线程复用污染后续权限场景。
        RequestUtil.remove();
    }

    /** 执行流程：核实可写目录 -> 验证主键和计算字段不提供修改授权。 */
    @Test
    void catalogSeparatesCreateEditAndReadOnly() {
        // 关联字段、价格、日期分别授权，计算列与定位主键只用于读取。
        assertTrue(fields.canEdit("productBarcodeCreate", "itemId"));
        assertFalse(fields.canEdit("productBarcode", "itemId"));
        assertTrue(fields.canEdit("productBarcode", "barcode"));
        assertFalse(fields.canEdit("productBarcode", "combinationEditable"));
        assertTrue(fields.canEdit("productPrice", "effectiveTo"));
        assertTrue(fields.canEdit("productPriceCreate", "costPrice"));
        assertFalse(fields.canEdit("productPriceCreate", "priceApprovedFlag"));
        assertNull(fields.definition("productPrice", "id"));
    }

    /** 执行流程：按提交集合合并原价 -> 验证只清空明确提交的日期且保留零价。 */
    @Test
    void mergeDistinguishesAbsentNullAndZero() {
        // 未提交的成本价及零元出货价需要保持原值。
        var old = new ProductPriceUpdateDTO();
        old.setCostPrice(BigDecimal.ONE);
        old.setOutPrice(BigDecimal.ZERO);
        old.setEffectiveTo(LocalDate.of(2026, 12, 31));
        var patch = new ProductPriceUpdateDTO();
        RequestUtil.recordSubmittedProperties(patch, Set.of("effectiveTo"));
        var result = fields.merge(old, patch);
        assertNull(result.getEffectiveTo());
        assertEquals(BigDecimal.ONE, result.getCostPrice());
        assertEquals(BigDecimal.ZERO, result.getOutPrice());
    }

    /** 执行流程：同一款下拒绝错版本、错规格、已审核记录 -> 核实不产生规格变更。 */
    @Test
    void editsRequireExactIdVersionAndPendingState() {
        // 假定首行版本与目标行不同，错误目标及审核行必须各自拒绝。
        var input = new ProductPriceUpdateDTO();
        input.setItemId(10L);
        input.setId(20L);
        input.setVersion(4);
        assertThrows(BusinessException.class, () -> service.updatePrice(input));
        input.setId(21L);
        assertThrows(BusinessException.class, () -> service.updatePrice(input));
        input.setId(22L);
        assertThrows(BusinessException.class, () -> service.updatePrice(input));
        verifyNoInteractions(skus);
    }

    /** 执行流程：验证零价有效 -> 拒绝全部清空及反向生效区间。 */
    @Test
    void validatesZeroAndInclusiveDates() {
        // 已有零价不能当作未定价，也不能只保存失效期。
        assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(ProductItemServiceImpl.class, "priced", first));
        var row = new ProductSkuEntity();
        assertThrows(BusinessException.class, () ->
                ReflectionTestUtils.invokeMethod(service, "persistPrice", null, first, row));
        row.setOutPrice(BigDecimal.ZERO);
        row.setEffectiveFrom(LocalDate.of(2026, 12, 31));
        row.setEffectiveTo(LocalDate.of(2026, 12, 30));
        assertThrows(BusinessException.class, () ->
                ReflectionTestUtils.invokeMethod(service, "persistPrice", null, first, row));
        verifyNoInteractions(skus);
    }

    /** 执行流程：给足字段权限 -> 锁定停用款 -> 三种旧入口均必须在读取规格前拒绝。 */
    @Test
    void disabledItemRejectsLegacySkuGenerationPricingAndStatusChanges() {
        // 只改变所属款号状态，排除版本和字段权限影响。
        var allFields = mock(FieldAccess.class);
        when(allFields.canView(anyString(), anyString())).thenReturn(true);
        var legacy = new ProductItemServiceImpl(null, null, null, null, null,
                skus, null, null, null, null, null, allFields, resolver, null, null);
        ReflectionTestUtils.setField(legacy, "baseMapper", items);
        var item = new ProductItemEntity();
        item.setId(10L);
        item.setVersion(8);
        item.setDisabledFlag(true);
        when(items.lockItems(Set.of(10L), resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM))).thenReturn(List.of(item));
        // 合法主键、版本和目标状态不能绕过父档停用条件。
        var input = new ProductItemActionDTO();
        input.setId(10L);
        input.setVersion(8);
        input.setSkuId(20L);
        input.setDisabledFlag(true);
        assertTrue(assertThrows(BusinessException.class, () -> legacy.generateSkus(input)).getMessage().contains("停用"));
        assertTrue(assertThrows(BusinessException.class, () -> legacy.updatePrices(input)).getMessage().contains("停用"));
        assertTrue(assertThrows(BusinessException.class, () -> legacy.updateSkuStatus(input)).getMessage().contains("停用"));
        // 拒绝后不发号、不读取规格、不发生版本写入。
        verify(items, never()).lockSkus(any(), any());
        verifyNoInteractions(skus);
    }

    /** 执行流程：读取旧款号规格启停路由 -> 断言独立条码操作与原有操作必须同时授权。 */
    @Test
    void legacyStatusRequiresBothActions() throws ReflectiveOperationException {
        // 不能把条码启停授权误加到父款号本身的状态按钮上。
        var grant = ProductItemController.class.getMethod("updateSkuStatus", ProductItemActionDTO.class)
                .getAnnotation(SaCheckPermission.class);
        assertEquals(SaMode.AND, grant.mode());
        assertEquals(Set.of("product:item:status", "product:barcode:status"), Set.of(grant.value()));
    }

    /** 执行流程：分别只开放开始、结束日期 -> 用真实字段序列化器验证款内规格仅显示已授权的那一端。 */
    @Test
    void embeddedSkuUsesIndependentPriceDates() {
        // 款内规格与价格管理必须共用同一日期授权。
        var sku = new ProductSkuVO();
        sku.setEffectiveFrom(LocalDate.of(2026, 12, 1));
        sku.setEffectiveTo(LocalDate.of(2026, 12, 31));
        var mapper = new ObjectMapper().registerModule(new JavaTimeModule()).registerModule(fields.jacksonModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        for (String key : List.of("effectiveFrom", "effectiveTo")) {
            // 每轮撤掉另一项授权，同一序列化器不能复用上一次权限。
            var permission = new UserPermission();
            permission.setFieldPermissions(List.of(new UserPermission.FieldGrant("productPrice", key, true, false)));
            RequestUtil.setPermissionSource(() -> permission);
            var json = mapper.valueToTree(sku);
            assertEquals(key.equals("effectiveFrom") ? "2026-12-01" : "2026-12-31", json.path(key).asText());
            assertFalse(json.has(key.equals("effectiveFrom") ? "effectiveTo" : "effectiveFrom"));
        }
    }

    /** 执行流程：限定原品牌不可见、新品牌可见 -> 尝试按合法品牌改配 -> 在合并新关系前拒绝。 */
    @Test
    void cannotReassignHiddenBrandToAnAllowedBrand() {
        // 排除页面、字段及版本限制，单独验证旧品牌范围。
        var allFields = mock(FieldAccess.class);
        when(allFields.canView(anyString(), anyString())).thenReturn(true);
        var entry = new ProductItemServiceImpl(null, null, null, null, null,
                skus, null, null, null, null, null, allFields, resolver, null, null);
        ReflectionTestUtils.setField(entry, "baseMapper", items);
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        var item = new ProductItemEntity();
        item.setId(10L);
        item.setDisabledFlag(false);
        item.setSplitBrandFlag(true);
        when(items.lockItems(List.of(10L), scope)).thenReturn(List.of(item));
        // 旧品牌关系 41 不在本次品牌范围内，关系 42 可用。
        var prior = new ProductItemBrandEntity();
        prior.setId(41L);
        prior.setBrandId(81L);
        var allowed = new ProductItemBrandEntity();
        allowed.setId(42L);
        allowed.setBrandId(82L);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND)).thenReturn(scope);
        when(items.readBrands(10L, false, scope)).thenReturn(List.of(prior, allowed));
        when(items.lockBrandDisabled(81L, scope)).thenReturn(null);
        when(items.lockBrandDisabled(82L, scope)).thenReturn(false);
        first.setDisabledFlag(true);
        first.setOutPrice(null);
        first.setItemBrandId(41L);
        // 即使目标合法，也不能带走无权访问的旧关系。
        var input = new ProductBarcodeUpdateDTO();
        input.setItemId(10L);
        input.setId(20L);
        input.setVersion(3);
        input.setItemBrandId(42L);
        try (var grants = mockStatic(StpAdminUtil.class)) {
            grants.when(() -> StpAdminUtil.hasPermission("product:brand:query")).thenReturn(true);
            assertTrue(assertThrows(BusinessException.class, () -> entry.updateBarcode(input))
                    .getMessage().contains("原规格品牌"));
        }
        verifyNoInteractions(skus);
    }

    /** 执行流程：仅授权价格页条码 -> 缺来源码值权时拒绝按条码筛选。 */
    @Test
    void cannotFilterHiddenSourceBarcode() {
        // 价格页查看权不能替代条码页授权。
        var permission = new UserPermission();
        permission.setFieldPermissions(List.of(new UserPermission.FieldGrant("productPrice", "barcode", true, false)));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permission);
        assertTrue(fields.canView("productPrice", "barcode"));
        assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "readableSku", "productPrice", "barcode"));
        verifyNoInteractions(skus);
    }
}
