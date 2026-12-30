package com.diluxue.diplus.boot.module.business.product.item.service.impl;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.controller.admin.ProductBarcodeController;
import com.diluxue.diplus.boot.module.business.product.item.controller.admin.ProductItemController;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductPriceHistoryDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductPriceHistoryEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductPriceAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductPriceUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductSkuAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductSkuQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemBrandEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentMatchers;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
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
            ProductSkuVO.class, ProductPriceVO.class, ProductPriceVO.Previous.class, ProductPriceVO.Create.class, ProductPriceAddDTO.class,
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
        item.setSplitBrandFlag(false);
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

    /** 执行流程：核对新增、查看、编辑、审码分别授权，价格只展示子款。 */
    @Test
    void variantCatalogAndReviewActionsAreIndependent() throws ReflectiveOperationException {
        // 价格页面不得通过投影获得改码能力。
        for (var key : List.of("subItemCode", "subItemName", "brandItemCode", "oldBarcode", "externalBarcode")) {
            assertTrue(fields.canEdit("productBarcodeCreate", key));
            assertTrue(fields.canEdit("productBarcode", key));
            assertFalse(fields.canEdit("productPrice", key));
        }
        assertTrue(fields.canEdit("productBarcode", "barcodeApprovedFlag"));
        assertFalse(fields.canEdit("productBarcodeCreate", "barcodeApprovedFlag"));
        assertFalse(fields.canEdit("productBarcode", "barcodeApproverName"));
        assertFalse(fields.canEdit("productBarcode", "barcodeApproveTime"));
        // 两个审批动作不共用价格审核、启停或普通编辑权限。
        for (var operation : List.of("approve", "revoke")) {
            String method = "approve".equals(operation) ? "updateApproval" : "updateRevocation";
            var grant = ProductBarcodeController.class.getMethod(method, ProductBarcodeUpdateDTO.Review.class)
                    .getAnnotation(SaCheckPermission.class);
            assertEquals(SaMode.AND, grant.mode());
            assertEquals(Set.of("product:item:query", "product:barcode:query", "product:barcode:" + operation),
                    Set.of(grant.value()));
        }
    }

    /** 执行流程：局部编辑外部码，保留其余旧值，检查空子款号及子款名约束。 */
    @Test
    void normalizesSubmittedFieldsOnly() {
        // 不清洗未提交的历史值，前导零为编码的一部分。
        first.setSubItemCode("001 ");
        first.setOldBarcode(" 009 ");
        first.setExternalBarcode(" 007 ");
        ReflectionTestUtils.invokeMethod(ProductItemServiceImpl.class, "normalizeVariant", first, Set.of("externalBarcode"));
        assertEquals("007", first.getExternalBarcode());
        assertEquals(" 009 ", first.getOldBarcode());
        assertEquals("001 ", first.getSubItemCode());
        first.setSubItemCode(null);
        first.setSubItemName("子款");
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(ProductItemServiceImpl.class,
                "normalizeVariant", first, Set.of("subItemCode")));
        first.setSubItemName(null);
        ReflectionTestUtils.invokeMethod(ProductItemServiceImpl.class, "normalizeVariant", first, Set.of("subItemCode"));
        assertEquals("", first.getSubItemCode());
    }

    /** 执行流程：构造具有相同款色码的原款与两个子款，批量发号和调价均不得覆盖子款。 */
    @Test
    void originalBatchActionsDoNotOverwriteVariants() {
        // 原款及两个子款的款色、款码、品牌完全相同，仅子款号不同。
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        var item = new ProductItemEntity();
        item.setId(10L);
        item.setVersion(6);
        item.setSplitBrandFlag(false);
        item.setDisabledFlag(false);
        item.setOutPrice(BigDecimal.ZERO);
        when(items.lockItems(Set.of(10L), scope)).thenReturn(List.of(item));
        var color = new ProductItemColorEntity();
        color.setId(51L);
        color.setDisabledFlag(false);
        var size = new ProductItemSizeEntity();
        size.setId(52L);
        size.setDisabledFlag(false);
        when(items.readColors(10L, false, scope)).thenReturn(List.of(color));
        when(items.readSizes(10L, false, scope)).thenReturn(List.of(size));
        var rows = List.of(first, new ProductSkuEntity(), new ProductSkuEntity());
        for (int index = 0; index < rows.size(); index++) {
            ProductSkuEntity row = rows.get(index);
            row.setId(20L + index);
            row.setItemId(10L);
            row.setItemColorId(51L);
            row.setItemSizeId(52L);
            row.setPriceApprovedFlag(false);
            row.setSubItemCode(index == 0 ? "" : "0" + index);
            row.setOutPrice(BigDecimal.valueOf(index));
        }
        when(items.lockSkus(List.of(10L), scope)).thenReturn(rows);
        var access = mock(FieldAccess.class);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        var entry = new ProductItemServiceImpl(null, null, null, null, null,
                skus, null, null, null, null, null, access, resolver, null, null);
        ReflectionTestUtils.setField(entry, "baseMapper", items);
        var action = new ProductItemActionDTO();
        action.setId(10L);
        action.setVersion(6);
        assertEquals(0, entry.generateSkus(action));
        assertEquals(0, entry.updatePrices(action));
        verifyNoInteractions(skus);
    }

    /** 执行流程：核实归属和原价 -> 拒绝越权列、精度损失、已审和过期值 -> 仅写变动列并归档旧价。 */
    @Test
    void sourcePriceChecksOldValueAndRetainsOtherAmounts() {
        // 构造版本已生效的未审规格，分别保留价格与有效期。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "source-prices");
        TableInfoHelper.initTableInfo(assistant, ProductSkuEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductItemEntity.class);
        first.setOutPrice(new BigDecimal("80.0000"));
        first.setCostPrice(new BigDecimal("43.2"));
        first.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        // 使用原款号范围和真实价格合并逻辑，替代实际数据库。
        var access = mock(FieldAccess.class);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        var scopes = mock(DataScopeOperations.class);
        when(scopes.update(ArgumentMatchers.<LambdaUpdateWrapper<ProductItemEntity>>any(), any(), any()))
                .thenAnswer(call -> call.getArgument(0));
        var entry = new ProductItemServiceImpl(null, null, null, null, null,
                skus, null, null, null, null, null, access, resolver, scopes, null);
        ReflectionTestUtils.setField(entry, "baseMapper", items);
        var history = mock(ProductPriceHistoryDao.class);
        ReflectionTestUtils.setField(entry, "priceHistory", history);
        // 来源主键已换成本地编号，但仍必须按归属、权限及原金额核对。
        var before = Map.of("out_price", "80");
        var after = Map.of("out_price", "90.0123");
        try (var grants = mockStatic(StpAdminUtil.class)) {
            assertThrows(BusinessException.class, () -> entry.applySourcePrice(10L, 21L, before, after));
            assertThrows(BusinessException.class, () -> entry.applySourcePrice(10L, 20L, after, before));
            assertThrows(BusinessException.class, () -> entry.applySourcePrice(10L, 20L, before, Map.of("out_price", "90.01234")));
            assertThrows(BusinessException.class, () -> entry.applySourcePrice(10L, 20L, Map.of("stock_qty", "1"), Map.of("stock_qty", "2")));
            verifyNoInteractions(history, skus);
            // 失败请求也须做字段鉴权。仅核对后面这笔成功请求实际用到的授权。
            clearInvocations(access);
            // 保留旧价和期限，不得额外更新成本价。
            when(history.insert(any(ProductPriceHistoryEntity.class))).thenAnswer(call -> {
                ProductPriceHistoryEntity previous = call.getArgument(0);
                assertEquals(first.getOutPrice(), previous.getOutPrice());
                assertEquals(first.getCostPrice(), previous.getCostPrice());
                assertEquals(first.getEffectiveFrom(), previous.getEffectiveFrom());
                return 1;
            });
            when(skus.update(any(), any())).thenAnswer(call -> {
                LambdaUpdateWrapper<ProductSkuEntity> update = call.getArgument(1);
                assertTrue(update.getSqlSet().contains("out_price"));
                assertFalse(update.getSqlSet().contains("cost_price"));
                assertTrue(update.getParamNameValuePairs().containsValue(new BigDecimal("90.0123")));
                return 1;
            });
            when(items.update(any(), any())).thenReturn(1);
            entry.applySourcePrice(10L, 20L, before, after);
            verify(history).insert(any(ProductPriceHistoryEntity.class));
            verify(skus).update(any(), any());
            verify(access).requireEdit("productPrice", "outPrice");
        }
    }

    /** 执行流程：绑定各类单行动作 -> 传入两个批量入口 -> 断言不会回退成无范围整款操作。 */
    @Test
    void incompatibleActionFieldsCannotTriggerWholeItemWrites() throws Exception {
        // 使用正常可操作的款号，防止因停用或资料不可访问掩盖串用字段的错误。
        var access = mock(FieldAccess.class);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        var entry = new ProductItemServiceImpl(null, null, null, null, null,
                skus, null, null, null, null, null, access, resolver, null, null);
        ReflectionTestUtils.setField(entry, "baseMapper", items);
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        var parent = new ProductItemEntity();
        parent.setId(10L);
        parent.setVersion(6);
        parent.setDisabledFlag(false);
        parent.setSplitBrandFlag(false);
        when(items.lockItems(Set.of(10L), scope)).thenReturn(List.of(parent));
        // 真实 JSON 绑定保留显式 false 和空列表，它们都不能表示“没有提交”。
        var mapper = new ObjectMapper();
        var body = "{\"id\":\"10\",\"version\":6,%s}";
        for (var field : List.of("\"skuId\":\"20\"", "\"disabledFlag\":false", "\"disabledFlag\":true",
                "\"priceApprovedFlag\":false", "\"priceApprovedFlag\":true", "\"mappings\":[]",
                "\"mappings\":[{\"partId\":\"1\",\"childSkuId\":\"20\"}]")) {
            var request = mapper.readValue(body.formatted(field), ProductItemActionDTO.class);
            assertTrue(assertThrows(BusinessException.class, () -> entry.generateSkus(request))
                    .getMessage().contains("不能同时指定"), field);
            assertTrue(assertThrows(BusinessException.class, () -> entry.updatePrices(request))
                    .getMessage().contains("不能同时指定"), field);
        }
        // 即使本身带了合法范围，另一动作的有效载荷也不能被忽略。
        var mixed = mapper.readValue(body.formatted("\"priceTargets\":[{\"id\":\"20\",\"version\":3}],"
                + "\"skuCombinations\":[{\"itemColorId\":\"51\",\"itemSizeId\":\"52\"}]"), ProductItemActionDTO.class);
        assertThrows(BusinessException.class, () -> entry.generateSkus(mixed));
        assertThrows(BusinessException.class, () -> entry.updatePrices(mixed));
        for (var field : List.of("\"rowExtensions\":{}", "\"rowExtensions\":{\"ext_note\":[\"A\"]}",
                "\"itemBrandIds\":[\"12\"]", "\"barcodes\":[]",
                "\"barcodes\":[{\"itemColorId\":\"51\",\"itemSizeId\":\"52\",\"barcode\":\"0005\"}]",
                "\"skuCombinations\":[{\"itemColorId\":\"51\",\"itemSizeId\":\"52\"}]")) {
            var request = mapper.readValue(body.formatted(field), ProductItemActionDTO.class);
            assertTrue(assertThrows(BusinessException.class, () -> entry.updatePrices(request))
                    .getMessage().contains("更新价格不能提交"), field);
        }
        verify(items, never()).readColors(10L, false, scope);
        verify(items, never()).readSizes(10L, false, scope);
        verify(items, never()).update(any(), any());
        verifyNoInteractions(skus);
    }

    /** 执行流程：模拟无变化和实际有变化两次请求 -> 对照返回数量与两种页面通知。 */
    @Test
    void skuBatchCallbacksRequireActualChanges() {
        // 保留老调用的零结果和成功响应，仅对真实变更各推一次页面动作。
        var actions = mock(ProductItemService.class);
        var design = mock(PageDesignService.class);
        var controller = new ProductItemController(actions, null);
        ReflectionTestUtils.setField(controller, "pageDesign", design);
        var input = new ProductItemActionDTO();
        input.setId(10L);
        input.setVersion(6);
        when(actions.generateSkus(input)).thenReturn(0, 2);
        when(actions.updatePrices(input)).thenReturn(0, 3);
        assertEquals(0, controller.generateSkus(input).getData());
        assertEquals(0, controller.updatePrices(input).getData());
        verifyNoInteractions(design);
        assertEquals(2, controller.generateSkus(input).getData());
        assertEquals(3, controller.updatePrices(input).getData());
        verify(design).notifySuccess("productItem", "generateSkus", List.of(10L));
        verify(design).notifySuccess("productItem", "updatePrices", List.of(10L));
        verifyNoMoreInteractions(design);
    }

    /** 执行流程：核对管理端详情开关 -> 隐藏无规格权限、开放平台及后台跨入口应用的兼容标记。 */
    @Test
    void scopeCapabilityIsOnlyReturnedForAuthorizedAdminDetail() throws ReflectiveOperationException {
        // 空明细与无明细查看权必须分开，开放请求不受管理端版本控制影响。
        var reader = mock(ProductItemService.class);
        var controller = new ProductItemController(reader, null);
        when(reader.queryDetail(10L, null)).thenAnswer(call -> {
            var item = new ProductItemVO();
            item.setSkus(List.of());
            return item;
        });
        when(reader.queryDetail(11L, null)).thenReturn(new ProductItemVO());
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        assertTrue(controller.queryDetail(10L, null).getData().getSkuScopeSupported());
        assertNull(controller.queryDetail(11L, null).getData().getSkuScopeSupported());
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        var external = controller.queryDetail(10L, null).getData();
        assertFalse(new ObjectMapper().valueToTree(external).has("skuScopeSupported"));
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        RequestUtil.setOpenAccount(15L);
        assertNull(controller.queryDetail(10L, null).getData().getSkuScopeSupported());
        assertTrue(ProductItemVO.class.getDeclaredField("skuScopeSupported")
                .getAnnotation(io.swagger.v3.oas.annotations.media.Schema.class).hidden());
    }

    /** 执行流程：反序列化旧版省略范围与新版显式空范围，后者不能回退为整款处理。 */
    @Test
    void explicitNullScopeCannotRevertToAll() throws Exception {
        // 使用真实 Jackson 绑定区分没有发送的字段、空值及空行。
        var mapper = new ObjectMapper();
        var legacy = mapper.readValue("{\"id\":\"10\",\"version\":6}", ProductItemActionDTO.class);
        assertNull(legacy.getSkuCombinations());
        assertNull(legacy.getPriceTargets());
        for (String field : List.of("itemBrandIds", "skuCombinations", "priceTargets")) {
            assertThrows(JsonMappingException.class,
                    () -> mapper.readValue("{\"" + field + "\":null}", ProductItemActionDTO.class));
            assertThrows(JsonMappingException.class,
                    () -> mapper.readValue("{\"" + field + "\":[null]}", ProductItemActionDTO.class));
        }
    }

    /** 执行流程：建立两种有效款色与一个历史子款 -> 拒绝越界和重复 -> 仅生成指定原款。 */
    @Test
    void scopedGenerationChecksEveryCombinationBeforeAssigningBarcodes() {
        // 一条子款使用本次待生成的相同组合，另一个未选款色不可自动补发。
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        var parent = new ProductItemEntity();
        parent.setId(10L);
        parent.setDisabledFlag(false);
        parent.setVersion(6);
        parent.setSplitBrandFlag(false);
        when(items.lockItems(Set.of(10L), scope)).thenReturn(List.of(parent));
        var color = new ProductItemColorEntity();
        color.setId(51L);
        color.setDisabledFlag(false);
        var second = new ProductItemColorEntity();
        second.setId(53L);
        second.setDisabledFlag(false);
        var size = new ProductItemSizeEntity();
        size.setId(52L);
        size.setDisabledFlag(false);
        when(items.readColors(10L, false, scope)).thenReturn(List.of(color, second));
        when(items.readSizes(10L, false, scope)).thenReturn(List.of(size));
        first.setItemColorId(51L);
        first.setItemSizeId(52L);
        first.setSubItemCode("01");
        when(items.lockSkus(List.of(10L), scope)).thenReturn(List.of(first));
        // 初始化真实的款号局部更新条件，检查只推进一次主档。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "scoped-generation");
        TableInfoHelper.initTableInfo(assistant, ProductItemEntity.class);
        var access = mock(FieldAccess.class);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        var scopes = mock(DataScopeOperations.class);
        when(scopes.update(ArgumentMatchers.<LambdaUpdateWrapper<ProductItemEntity>>any(), any(), any()))
                .thenAnswer(call -> call.getArgument(0));
        var entry = new ProductItemServiceImpl(null, null, null, null, null,
                skus, null, null, null, null, null, access, resolver, scopes, null);
        ReflectionTestUtils.setField(entry, "baseMapper", items);
        var design = mock(PageDesignService.class);
        ReflectionTestUtils.setField(entry, "pageDesign", design);
        var action = new ProductItemActionDTO();
        action.setId(10L);
        action.setVersion(6);
        var target = new ProductItemActionDTO.SkuCombination(51L, 52L, null);
        var barcode = new ProductSkuAddDTO();
        barcode.setItemColorId(53L);
        barcode.setItemSizeId(52L);
        barcode.setBarcode("0008");
        action.setBarcodes(List.of(barcode));
        try (var grants = mockStatic(StpAdminUtil.class); var db = mockStatic(Db.class)) {
            // 空列表、重复、外款、错品牌、错外码、已有原款和撤权均不写入。
            action.setSkuCombinations(List.of());
            assertThrows(BusinessException.class, () -> entry.generateSkus(action));
            for (var invalid : List.of(target, new ProductItemActionDTO.SkuCombination(54L, 52L, null),
                    new ProductItemActionDTO.SkuCombination(51L, 52L, 1L))) {
                action.setSkuCombinations(List.of(target, invalid));
                assertThrows(BusinessException.class, () -> entry.generateSkus(action));
            }
            action.setSkuCombinations(List.of(target));
            assertThrows(BusinessException.class, () -> entry.generateSkus(action));
            barcode.setItemColorId(51L);
            first.setSubItemCode("");
            assertThrows(BusinessException.class, () -> entry.generateSkus(action));
            first.setSubItemCode("01");
            when(access.canView("productBarcode", "subItemCode")).thenReturn(false);
            assertThrows(BusinessException.class, () -> entry.generateSkus(action));
            when(access.canView("productBarcode", "subItemCode")).thenReturn(true);
            db.verifyNoInteractions();
            verifyNoInteractions(design);
            // 仅指定的一条原款使用本次外码，未选组合不会触发自动发号。
            db.when(() -> Db.saveBatch(ArgumentMatchers.<ProductSkuEntity>anyCollection())).thenAnswer(call -> {
                List<ProductSkuEntity> rows = call.getArgument(0);
                assertEquals(1, rows.size());
                var saved = rows.getFirst();
                assertEquals(51L, saved.getItemColorId());
                assertEquals(52L, saved.getItemSizeId());
                assertEquals("0008", saved.getBarcode());
                assertTrue(saved.getDisabledFlag());
                saved.setId(88L);
                return true;
            });
            when(items.update(any(), any())).thenReturn(1);
            assertEquals(1, entry.generateSkus(action));
            verify(items).update(any(), any());
            verify(design).saveRowChanges("productItem", 10L, "skus", List.of(action),
                    java.util.Collections.singletonList(null), List.of(88L), Set.of());
        }
    }

    /** 执行流程：先验证全批版本与状态 -> 刷新所选行 -> 检查缺值保留、分码零价和历史。 */
    @Test
    void scopedRefreshPreflightsWholeBatchAndNeverClearsMissingPrices() {
        // 两条待审原款共享价格来源，只有第一条应更新。
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        var parent = new ProductItemEntity();
        parent.setId(10L);
        parent.setDisabledFlag(false);
        parent.setVersion(6);
        parent.setSplitBrandFlag(false);
        parent.setOutPrice(BigDecimal.TEN);
        when(items.lockItems(Set.of(10L), scope)).thenReturn(List.of(parent));
        var size = new ProductItemSizeEntity();
        size.setId(52L);
        size.setOutPrice(BigDecimal.ZERO);
        when(items.readSizes(10L, false, scope)).thenReturn(List.of(size));
        first.setItemSizeId(52L);
        first.setTagPrice(BigDecimal.TEN);
        first.setOutPrice(BigDecimal.ONE);
        first.setCostPrice(BigDecimal.ONE);
        var second = new ProductSkuEntity();
        second.setId(21L);
        second.setItemId(10L);
        second.setItemSizeId(52L);
        second.setVersion(4);
        second.setOutPrice(BigDecimal.TEN);
        second.setPriceApprovedFlag(true);
        when(items.lockSkus(List.of(10L), scope)).thenReturn(List.of(first, second));
        // 校验真实更新条件与历史快照，不仅检查响应数量。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "scoped-prices");
        TableInfoHelper.initTableInfo(assistant, ProductSkuEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductItemEntity.class);
        var access = mock(FieldAccess.class);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        var scopes = mock(DataScopeOperations.class);
        when(scopes.update(ArgumentMatchers.<LambdaUpdateWrapper<ProductItemEntity>>any(), any(), any()))
                .thenAnswer(call -> call.getArgument(0));
        var entry = new ProductItemServiceImpl(null, null, null, null, null,
                skus, null, null, null, null, null, access, resolver, scopes, null);
        ReflectionTestUtils.setField(entry, "baseMapper", items);
        var history = mock(ProductPriceHistoryDao.class);
        ReflectionTestUtils.setField(entry, "priceHistory", history);
        var action = new ProductItemActionDTO();
        action.setId(10L);
        action.setVersion(6);
        var selected = new ProductItemActionDTO.PriceTarget(20L, 3);
        var other = new ProductItemActionDTO.PriceTarget(21L, 4);
        try (var grants = mockStatic(StpAdminUtil.class)) {
            // 即使第一行可改，第二行不符合要求也不会写入第一行。
            action.setPriceTargets(List.of());
            assertThrows(BusinessException.class, () -> entry.updatePrices(action));
            for (var invalid : List.of(selected, other, new ProductItemActionDTO.PriceTarget(22L, 1),
                    new ProductItemActionDTO.PriceTarget(21L, 2))) {
                action.setPriceTargets(List.of(selected, invalid));
                assertThrows(BusinessException.class, () -> entry.updatePrices(action));
            }
            second.setPriceApprovedFlag(false);
            second.setSubItemCode("01");
            action.setPriceTargets(List.of(selected, other));
            assertThrows(BusinessException.class, () -> entry.updatePrices(action));
            second.setSubItemCode("");
            action.setPriceTargets(List.of(selected));
            action.setSkuId(20L);
            assertThrows(BusinessException.class, () -> entry.updatePrices(action));
            action.setSkuId(null);
            when(access.canView("productPrice", "costPrice")).thenReturn(false);
            assertThrows(BusinessException.class, () -> entry.updatePrices(action));
            when(access.canView("productPrice", "costPrice")).thenReturn(true);
            verifyNoInteractions(history, skus);
            when(history.insert(any(ProductPriceHistoryEntity.class))).thenAnswer(call -> {
                ProductPriceHistoryEntity previous = call.getArgument(0);
                assertEquals(20L, previous.getSkuId());
                assertEquals(BigDecimal.TEN, previous.getTagPrice());
                assertEquals(BigDecimal.ONE, previous.getOutPrice());
                assertEquals(BigDecimal.ONE, previous.getCostPrice());
                return 1;
            });
            when(skus.update(any(), any())).thenAnswer(call -> {
                LambdaUpdateWrapper<ProductSkuEntity> update = call.getArgument(1);
                assertTrue(update.getSqlSet().contains("out_price"));
                assertFalse(update.getSqlSet().contains("tag_price"));
                assertFalse(update.getSqlSet().contains("cost_price"));
                assertTrue(update.getParamNameValuePairs().containsValue(BigDecimal.ZERO));
                return 1;
            });
            when(items.update(any(), any())).thenReturn(1);
            assertEquals(1, entry.updatePrices(action));
            verify(skus).update(any(), any());
            verify(history).insert(any(ProductPriceHistoryEntity.class));
            verify(items).update(any(), any());
        }
    }

    /** 批量改价先校验整批 -> 拒绝跨款、重复、过期和已审行 -> 零价可写，等值不改版。 */
    @Test
    void batchPriceRevalidatesEveryTargetBeforeUpdates() {
        // 初始化主从表元数据，走与普通规格编辑一致的条件更新。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "batch-prices");
        TableInfoHelper.initTableInfo(assistant, ProductSkuEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductItemEntity.class);
        var access = mock(FieldAccess.class);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        var scopes = mock(DataScopeOperations.class);
        when(scopes.update(ArgumentMatchers.<LambdaUpdateWrapper<ProductItemEntity>>any(), any(), any()))
                .thenAnswer(call -> call.getArgument(0));
        var entry = new ProductItemServiceImpl(null, null, null, null, null,
                skus, null, null, null, null, null, access, resolver, scopes, null);
        ReflectionTestUtils.setField(entry, "baseMapper", items);
        var history = mock(ProductPriceHistoryDao.class);
        ReflectionTestUtils.setField(entry, "priceHistory", history);
        // 第二条是已审核行，任何错误都不能提前写入第一条。
        var batch = new ProductPriceUpdateDTO.Batch();
        batch.setItemId(10L);
        var selected = new ProductPriceUpdateDTO.Approval();
        selected.setItemId(10L);
        selected.setId(20L);
        selected.setVersion(3);
        var other = new ProductPriceUpdateDTO.Approval();
        other.setId(21L);
        other.setVersion(4);
        other.setItemId(11L);
        batch.setTargets(List.of(selected, other));
        try (var grants = mockStatic(StpAdminUtil.class)) {
            // 禁止空改、跨款、已审、重复及过期版本。
            assertThrows(BusinessException.class, () -> entry.updateBatchPrices(batch));
            batch.setOutPrice(BigDecimal.ZERO);
            assertThrows(BusinessException.class, () -> entry.updateBatchPrices(batch));
            other.setItemId(10L);
            assertThrows(BusinessException.class, () -> entry.updateBatchPrices(batch));
            batch.setTargets(List.of(selected, selected));
            assertThrows(BusinessException.class, () -> entry.updateBatchPrices(batch));
            batch.setTargets(List.of(selected));
            selected.setVersion(2);
            assertThrows(BusinessException.class, () -> entry.updateBatchPrices(batch));
            selected.setVersion(3);
            // 当前零价等于输入，不更新数据库。
            entry.updateBatchPrices(batch);
            verifyNoInteractions(skus);
            verifyNoInteractions(history);
            when(history.insert(any(ProductPriceHistoryEntity.class))).thenAnswer(call -> {
                ProductPriceHistoryEntity previous = call.getArgument(0);
                assertEquals(20L, previous.getSkuId());
                assertEquals(BigDecimal.ONE, previous.getOutPrice());
                assertEquals(3, previous.getSourceVersion());
                return 1;
            });
            // 从正单价改为零元，与未填写价格区分。
            first.setOutPrice(BigDecimal.ONE);
            when(skus.update(any(), any())).thenReturn(1);
            when(items.update(any(), any())).thenReturn(1);
            entry.updateBatchPrices(batch);
            verify(skus).update(any(), any());
            verify(history).insert(any(ProductPriceHistoryEntity.class));
            verify(items).update(any(), any());
        }
    }

    /** 执行流程：已停用的未定价规格被单据引用 -> 拒绝换子款 -> 仍可修正旧条码。 */
    @Test
    void documentReferencesBlockReassignmentButAllowMetadataUpdates() {
        // 通过真实局部更新路径构造变更，初始化 Lambda 属性所用的表元数据。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "barcode-references");
        TableInfoHelper.initTableInfo(assistant, ProductSkuEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductItemEntity.class);
        var access = mock(FieldAccess.class);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        when(access.merge(any(ProductBarcodeUpdateDTO.class), any(ProductBarcodeUpdateDTO.class)))
                .thenAnswer(call -> fields.merge(call.getArgument(0), call.getArgument(1)));
        var scopes = mock(DataScopeOperations.class);
        when(scopes.update(ArgumentMatchers.<LambdaUpdateWrapper<ProductItemEntity>>any(), any(), any()))
                .thenAnswer(call -> call.getArgument(0));
        var entry = new ProductItemServiceImpl(null, null, null, null, null,
                skus, mock(ProductSetSkuDao.class), null, null, null, null, access, resolver, scopes, null);
        ReflectionTestUtils.setField(entry, "baseMapper", items);
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        // 同款色码通过来源检查，只有下游单据阻止改配。
        var color = new ProductItemColorEntity();
        color.setId(51L);
        color.setDisabledFlag(false);
        var size = new ProductItemSizeEntity();
        size.setId(52L);
        size.setDisabledFlag(false);
        when(items.readColors(10L, false, scope)).thenReturn(List.of(color));
        when(items.readSizes(10L, false, scope)).thenReturn(List.of(size));
        first.setItemColorId(51L);
        first.setItemSizeId(52L);
        first.setBarcode("0001");
        first.setSubItemCode("");
        first.setOutPrice(null);
        first.setDisabledFlag(true);
        first.setBarcodeApprovedFlag(false);
        when(skus.hasDocumentReferences(20L)).thenReturn(true);
        var patch = new ProductBarcodeUpdateDTO();
        patch.setItemId(10L);
        patch.setId(20L);
        patch.setVersion(3);
        patch.setSubItemCode("NEW");
        RequestUtil.recordSubmittedProperties(patch, Set.of("subItemCode"));
        assertEquals("已有单据引用该规格，不可更换款色、尺码、品牌或子款号",
                assertThrows(BusinessException.class, () -> entry.updateBarcode(patch)).getMessage());
        verify(skus, never()).update(any(), any());
        // 修改旧条码不改变规格归属，不能连带锁死所有信息。
        patch.setOldBarcode("LEGACY");
        RequestUtil.recordSubmittedProperties(patch, Set.of("oldBarcode"));
        when(skus.update(any(), any())).thenReturn(1);
        when(items.update(any(), any())).thenReturn(1);
        entry.updateBarcode(patch);
        verify(skus).update(any(), any());
        verify(skus).hasDocumentReferences(20L);
    }

    /** 执行流程：校验审码防重、错版本、已审修改及无权查看的子款。 */
    @Test
    void reviewedAndHiddenBarcodesCannotBeChanged() {
        // 审码只看本条规格的版本及审核状态，不用价格审核代替。
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        var item = new ProductItemEntity();
        item.setId(10L);
        item.setDisabledFlag(false);
        item.setSplitBrandFlag(false);
        when(items.lockItems(List.of(10L), scope)).thenReturn(List.of(item));
        var access = mock(FieldAccess.class);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        var entry = new ProductItemServiceImpl(null, null, null, null, null,
                skus, null, null, null, null, null, access, resolver, null, null);
        ReflectionTestUtils.setField(entry, "baseMapper", items);
        first.setBarcodeApprovedFlag(true);
        var review = new ProductBarcodeUpdateDTO.Review();
        review.setItemId(10L);
        review.setId(20L);
        review.setVersion(4);
        assertThrows(BusinessException.class, () -> entry.reviewBarcode(review, false));
        review.setVersion(3);
        assertTrue(assertThrows(BusinessException.class, () -> entry.reviewBarcode(review, true))
                .getMessage().contains("条码审核状态"));
        var patch = new ProductBarcodeUpdateDTO();
        patch.setItemId(10L);
        patch.setId(20L);
        patch.setVersion(3);
        assertTrue(assertThrows(BusinessException.class, () -> entry.updateBarcode(patch))
                .getMessage().contains("撤销条码审核"));
        first.setSubItemCode("0001");
        when(access.canView("productBarcode", "subItemCode")).thenReturn(false);
        assertTrue(assertThrows(BusinessException.class, () -> entry.reviewBarcode(review, false))
                .getMessage().contains("字段查看权限"));
        verifyNoInteractions(skus);
    }

    /** 绑定非管理员的应用身份，保留两项规格查询和来源查询，字段授权分别控制。 */
    private ProductItemServiceImpl skuReader(FieldAccess access, PageDesignService design) {
        RequestUtil.setOpenAccount(17L);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        var grants = new UserPermission();
        grants.setPermissionList(List.of("product:item:query", "product:barcode:query", "product:price:query"));
        RequestUtil.setPermissionSource(() -> grants);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        // 此组仅测试现行价格，排除历史明细读取。
        when(access.canView("productPrice", "updateTime")).thenReturn(false);
        var entry = new ProductItemServiceImpl(null, null, null, null, null,
                skus, null, null, null, null, null, access, resolver, null, null);
        ReflectionTestUtils.setField(entry, "pageDesign", design);
        return entry;
    }

    /** 两个入口分别撤销目标关联或原档编码，基本列仍可查，禁止按来源动态值或人员筛选、计数和导出。 */
    @ParameterizedTest
    @CsvSource({"productBarcode,productBarcode,itemId", "productBarcode,productItem,code",
            "productPrice,productPrice,itemId", "productPrice,productItem,code"})
    void skuOwnerFieldsProtectBothPagesAndExports(String target, String hidden, String key) {
        var access = mock(FieldAccess.class);
        var design = mock(PageDesignService.class);
        var entry = skuReader(access, design);
        when(access.canView(hidden, key)).thenReturn(false);
        boolean price = target.equals("productPrice");
        var query = price ? new ProductSkuQueryDTO.Price() : new ProductSkuQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(20L);
        for (String filter : List.of("{\"ext_001\":[\"资料\"]}", "{\"person_technologistId\":[\"17\"]}")) {
            query.setExtensionFilter(filter);
            if (query instanceof ProductSkuQueryDTO.Price prices) {
                assertThrows(BusinessException.class, () -> entry.queryPrices(prices, false));
                assertThrows(BusinessException.class, () -> entry.exportPrices(prices));
            } else {
                assertThrows(BusinessException.class, () -> entry.queryBarcodes(query, false));
                assertThrows(BusinessException.class, () -> entry.exportBarcodes(query));
            }
        }
        verifyNoInteractions(design, skus);
        // 清除筛选后，原款名可见。即使源行预先带有旧扩展，列表和详情也要裁掉。
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 17L, List.of());
        when(resolver.read(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        query.setExtensionFilter(" { } ");
        if (query instanceof ProductSkuQueryDTO.Price prices) {
            when(skus.queryPrices(any(), any(), eq(scope), eq(false), isNull())).thenAnswer(call -> {
                var row = new ProductPriceVO();
                row.setId(20L);
                row.setItemId(10L);
                row.setItemName("款名");
                row.setItemCode("K10");
                row.setItemVersion(3);
                row.setExtensions(Map.of("ext_001", List.of("旧值")));
                row.setDisabledFlag(false);
                row.setPriceApprovedFlag(false);
                return List.of(row);
            });
            for (var row : List.of(entry.queryPrices(prices, false).getList().getFirst(), entry.queryPrice(20L))) {
                assertEquals("款名", row.getItemName());
                assertNull(row.getItemId());
                assertNull(row.getItemCode());
                assertNull(row.getItemVersion());
                assertNull(row.getExtensions());
            }
            var excel = entry.exportPrices(prices).getFirst();
            assertNull(excel.getItemCode());
            assertEquals("款名", excel.getItemName());
        } else {
            when(skus.queryBarcodes(any(), any(), eq(scope), eq(false), isNull())).thenAnswer(call -> {
                var row = new ProductBarcodeVO();
                row.setId(20L);
                row.setItemId(10L);
                row.setItemName("款名");
                row.setItemCode("K10");
                row.setItemVersion(3);
                row.setExtensions(Map.of("ext_001", List.of("旧值")));
                row.setDisabledFlag(false);
                row.setPriceApprovedFlag(false);
                return List.of(row);
            });
            for (var row : List.of(entry.queryBarcodes(query, false).getList().getFirst(), entry.queryBarcode(20L))) {
                assertEquals("款名", row.getItemName());
                assertNull(row.getItemId());
                assertNull(row.getItemCode());
                assertNull(row.getItemVersion());
                assertNull(row.getExtensions());
            }
            var excel = entry.exportBarcodes(query).getFirst();
            assertNull(excel.getItemCode());
            assertEquals("款名", excel.getItemName());
        }
        verify(design, never()).fill(anyString(), anyList());
    }

    /** 授权时只读已查得的真实款号，重复主键只查一次，缺少父键不得回退到规格主键。 */
    @Test
    void skuReadsDistinctOwnersOnlyFromTheScopedResult() {
        var access = mock(FieldAccess.class);
        var design = mock(PageDesignService.class);
        var entry = skuReader(access, design);
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 17L, List.of(6L));
        when(resolver.read(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        var firstRow = new ProductBarcodeVO();
        firstRow.setId(11L);
        firstRow.setItemId(10L);
        var secondRow = new ProductBarcodeVO();
        secondRow.setId(12L);
        secondRow.setItemId(10L);
        var orphan = new ProductBarcodeVO();
        orphan.setId(10L);
        when(skus.queryBarcodes(any(), any(), eq(scope), eq(false), isNull()))
                .thenReturn(List.of(firstRow, secondRow, orphan));
        var values = Map.of("ext_001", List.of("款号资料"));
        doAnswer(call -> {
            List<PageRecords.Entry> owners = call.getArgument(1);
            assertEquals(List.of(10L), owners.stream().map(PageRecords.Entry::getId).toList());
            owners.getFirst().setExtensions(values);
            return null;
        }).when(design).fill(eq("productItem"), anyList());
        var query = new ProductSkuQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(20L);
        var result = entry.queryBarcodes(query, false).getList();
        assertEquals(values, result.get(0).getExtensions());
        assertEquals(values, result.get(1).getExtensions());
        assertNull(result.get(2).getExtensions());
        verify(design).fill(eq("productItem"), anyList());
    }

    /** 执行流程：价格页获同名列，撤销条码查询后不允许按子款过滤或导出数据。 */
    @Test
    void variantReadRequiresBarcodeQuery() {
        // 价格自身与来源字段都可读，但缺少来源查询。
        var row = new ProductPriceVO();
        row.setSubItemCode("001");
        row.setBarcodeApprovedFlag(true);
        try (var actions = mockStatic(StpAdminUtil.class)) {
            assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "readableSku", "productPrice", "barcode"));
            assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "readableSku", "productPrice", "subItemCode"));
            ReflectionTestUtils.invokeMethod(service, "protectSkuRows", List.of(row), "productPrice", false);
            assertNull(row.getSubItemCode());
            assertNull(row.getBarcodeApprovedFlag());
            actions.when(() -> StpAdminUtil.hasPermission("product:barcode:query")).thenReturn(true);
            assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "readableSku", "productPrice", "subItemCode"));
        }
    }

    /** 执行流程：授予部分品牌，使用另一个品牌的已知规格主键尝试改价、审价、撤审及停用。 */
    @Test
    void hiddenBrandRejectedByPriceAndLegacyActions() {
        // 款号本身可见且有一个可选品牌，但待修改的规格属于另一个品牌。
        var access = mock(FieldAccess.class);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        var entry = new ProductItemServiceImpl(null, null, null, null, null,
                skus, null, null, null, null, null, access, resolver, null, null);
        ReflectionTestUtils.setField(entry, "baseMapper", items);
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        var item = new ProductItemEntity();
        item.setId(10L);
        item.setVersion(5);
        item.setDisabledFlag(false);
        item.setSplitBrandFlag(true);
        when(items.lockItems(List.of(10L), scope)).thenReturn(List.of(item));
        when(items.lockItems(Set.of(10L), scope)).thenReturn(List.of(item));
        when(items.lockSkus(Set.of(10L), scope)).thenReturn(List.of(first));
        var allowed = new ProductItemBrandEntity();
        allowed.setId(42L);
        allowed.setBrandId(82L);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND)).thenReturn(scope);
        when(items.readBrands(10L, false, scope)).thenReturn(List.of(allowed));
        when(items.lockBrandDisabled(82L, scope)).thenReturn(false);
        first.setItemBrandId(41L);
        first.setDisabledFlag(false);
        var legacy = new ProductItemActionDTO();
        legacy.setId(10L);
        legacy.setVersion(5);
        legacy.setSkuId(20L);
        legacy.setPriceApprovedFlag(true);
        legacy.setDisabledFlag(true);
        var edit = new ProductPriceUpdateDTO();
        edit.setId(20L);
        edit.setItemId(10L);
        edit.setVersion(3);
        var review = new ProductPriceUpdateDTO.Approval();
        review.setId(20L);
        review.setItemId(10L);
        review.setVersion(3);
        try (var grants = mockStatic(StpAdminUtil.class)) {
            grants.when(() -> StpAdminUtil.hasPermission("product:brand:query")).thenReturn(true);
            assertTrue(assertThrows(BusinessException.class, () -> entry.updatePrice(edit)).getMessage().contains("原规格品牌"));
            assertTrue(assertThrows(BusinessException.class, () -> entry.reviewPrice(review, true)).getMessage().contains("原规格品牌"));
            assertTrue(assertThrows(BusinessException.class, () -> entry.reviewPrice(review, false)).getMessage().contains("原规格品牌"));
            assertTrue(assertThrows(BusinessException.class, () -> entry.updatePrices(legacy)).getMessage().contains("原规格品牌"));
            assertTrue(assertThrows(BusinessException.class, () -> entry.approvePrice(legacy)).getMessage().contains("原规格品牌"));
            assertTrue(assertThrows(BusinessException.class, () -> entry.updateSkuStatus(legacy)).getMessage().contains("原规格品牌"));
        }
        verifyNoInteractions(skus);
    }

    /** 执行流程：单独撤销来源查询、来源子款查看和价格子款查看，任一缺失都应拒绝。 */
    @Test
    void variantPriceRequiresBothSubItemFieldsAndSourceAction() {
        var access = mock(FieldAccess.class);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        var entry = new ProductItemServiceImpl(null, null, null, null, null,
                skus, null, null, null, null, null, access, resolver, null, null);
        ReflectionTestUtils.setField(entry, "baseMapper", items);
        first.setSubItemCode("01");
        var edit = new ProductPriceUpdateDTO();
        edit.setId(20L);
        edit.setItemId(10L);
        edit.setVersion(3);
        try (var grants = mockStatic(StpAdminUtil.class)) {
            assertTrue(assertThrows(BusinessException.class, () -> entry.updatePrice(edit)).getMessage().contains("子款号"));
            grants.when(() -> StpAdminUtil.hasPermission("product:barcode:query")).thenReturn(true);
            when(access.canView("productBarcode", "subItemCode")).thenReturn(false);
            assertTrue(assertThrows(BusinessException.class, () -> entry.updatePrice(edit)).getMessage().contains("子款号"));
            when(access.canView("productBarcode", "subItemCode")).thenReturn(true);
            when(access.canView("productPrice", "subItemCode")).thenReturn(false);
            assertTrue(assertThrows(BusinessException.class, () -> entry.updatePrice(edit)).getMessage().contains("子款号"));
        }
        verifyNoInteractions(skus);
    }

    /** 执行流程：对比关联本人可读的范围与可操作范围，候选不得扩大。 */
    @Test
    void candidateScopeDoesNotWidenWithReadScope() {
        // 模拟按部门和创建人扩大的只读结果，写入仍保持配置的本人范围。
        var display = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 9L, List.of(11L));
        when(resolver.read(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(display);
        assertEquals(display, ReflectionTestUtils.invokeMethod(service, "skuReadScope", false));
        assertEquals(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM), ReflectionTestUtils.invokeMethod(service, "skuReadScope", true));
    }
}
