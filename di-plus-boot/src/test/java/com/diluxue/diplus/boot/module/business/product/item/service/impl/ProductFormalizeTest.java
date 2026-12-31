package com.diluxue.diplus.boot.module.business.product.item.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.ExtensionSqlFixture;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.process.category.dao.ProcessCategoryDao;
import com.diluxue.diplus.boot.module.business.product.item.audit.ProductItemSnapshotProvider;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemFlowEnum;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetPartDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBatchDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductFormalizeDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductSampleMaterialDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductBarcodePolicies;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicyService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductMaterialService;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteDao;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 使用实际流转和生成路径核对款号身份、版本、来源授权和历史引用。
 *
 * @author Codex
 * @since 2026/12/31
 */
class ProductFormalizeTest {

    /** 同时具备正式与设计款查询范围的当前部门。 */
    private final ResolvedDataScope scope = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 8L, List.of(6L))
            .withProductStage(ResolvedDataScope.ProductStage.BOTH);
    /** 锁内原始档案。 */
    private final ProductItemEntity item = new ProductItemEntity();
    /** 本次独立动作的显式选择。 */
    private final ProductFormalizeDTO input = new ProductFormalizeDTO();
    /** 原款和引用查询，测试不访问数据库。 */
    private final ProductItemDao items = mock(ProductItemDao.class);
    /** 规格业务占用。 */
    private final ProductSkuDao skus = mock(ProductSkuDao.class);
    /** 真实的范围和字段调用由以下替身记录。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final DataScopeOperations scopes = mock(DataScopeOperations.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 发号、条码、设计号规则和动态值。 */
    private final BizNoUtil numbers = mock(BizNoUtil.class);
    private final AutomationService rules = mock(AutomationService.class);
    private final ProductItemPolicyService policy = mock(ProductItemPolicyService.class);
    private final PageDesignService page = mock(PageDesignService.class);
    /** 走完整的批量与逐款入口，仅把数据库、会话和外部依赖替换为受控结果。 */
    private final ProductItemServiceImpl service = new ProductItemServiceImpl(null, null, null, null,
            mock(ProductSetPartDao.class), skus, null, null, null, null, numbers, fields, resolver, scopes,
            mock(ProductItemRouteDao.class));

    /** 为每个用例重新绑定操作集合，不依赖其他测试的账号或权限。 */
    private void permissions(String... granted) {
        RequestUtil.setRequestUser(mock(RequestUser.class));
        UserPermission permission = new UserPermission();
        permission.setPermissionList(List.of(granted));
        RequestUtil.setPermissionSource(() -> permission);
    }

    /** 准备一张尚未转正的独立设计款，真实行锁和版本检查通过服务方法执行。 */
    @BeforeEach
    void prepare() {
        permissions("product:item:query", "product:item:formalize", "product:item:design",
                "product:item:update", "product:item:generate");
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "item-formal"), ProductItemEntity.class);
        ReflectionTestUtils.setField(service, "baseMapper", items);
        ReflectionTestUtils.setField(service, "processCategoryDao", mock(ProcessCategoryDao.class));
        ReflectionTestUtils.setField(service, "barcodeAutomation", rules);
        ReflectionTestUtils.setField(service, "itemPolicy", policy);
        ReflectionTestUtils.setField(service, "pageDesign", page);
        @SuppressWarnings("unchecked")
        ObjectProvider<ProductItemService> audited = mock(ObjectProvider.class);
        when(audited.getObject()).thenReturn(service);
        ReflectionTestUtils.setField(service, "auditedItems", audited);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        when(scopes.update(ArgumentMatchers.<LambdaUpdateWrapper<ProductItemEntity>>any(),
                eq(DataScopeTypeEnum.PRODUCT_ITEM), any())).thenAnswer(call -> call.getArgument(0));
        when(fields.canView(any(), any())).thenReturn(true);
        item.setId(7L);
        item.setCode("SJ-A");
        item.setName("样衣");
        item.setDesignFlag(true);
        item.setDisabledFlag(false);
        item.setApprovedFlag(false);
        item.setSplitBrandFlag(false);
        item.setOrderAllowedFlag(false);
        item.setVersion(3);
        var row = new ProductBatchDTO.Row();
        row.setId(7L);
        row.setVersion(3);
        input.setRows(List.of(row));
        when(items.lockItems(Set.of(7L), scope)).thenReturn(List.of(item));
        when(items.update(any(), any())).thenReturn(1);
    }

    /** 每次执行完清理线程上的用户、开放应用和授权来源。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 验证既有同步仍只传主键、版本，转后不动原号和下单状态，旧版本不允许再次提交。 */
    @Test
    void legacyBatchKeepsCodeAndDoesNotAssumeGenerationRights() {
        permissions("product:item:query", "product:item:formalize");
        item.setOrderAllowedFlag(true);
        var legacy = new ProductBatchDTO();
        legacy.setRows(input.getRows());
        service.applyFlow(legacy, ProductItemFlowEnum.FORMALIZE);
        var changed = ArgumentCaptor.forClass(ProductItemEntity.class);
        verify(items).update(changed.capture(), any());
        assertEquals(3, changed.getValue().getVersion());
        assertFalse(changed.getValue().getDesignFlag());
        assertNotNull(changed.getValue().getFormalTime());
        assertNull(changed.getValue().getCode());
        assertNull(changed.getValue().getDesignNo());
        assertNull(changed.getValue().getOrderAllowedFlag());
        verifyNoInteractions(skus, rules, policy, numbers, page);
        item.setVersion(4);
        var conflict = assertThrows(BusinessException.class, () -> service.applyFlow(legacy, ProductItemFlowEnum.FORMALIZE));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, conflict.getErrorCode());
        verify(items).update(any(), any());
    }

    /** 按真实主键准备当前启用的款色和款码。 */
    private void options() {
        var color = new ProductItemColorEntity();
        color.setId(101L);
        color.setCode("NV");
        color.setDisabledFlag(false);
        var size = new ProductItemSizeEntity();
        size.setId(202L);
        size.setCode("L");
        size.setDisabledFlag(false);
        when(items.readColors(7L, false, scope)).thenReturn(List.of(color));
        when(items.readSizes(7L, false, scope)).thenReturn(List.of(size));
    }

    /** 自动改号与补规格共用一个聚合版本，条码按本次正式号生成，空设计号保存原号。 */
    @Test
    void generatedNumberFeedsNewBarcodeAndUsesOneVersion() {
        options();
        input.setAutoGenerateItemCode(true);
        input.setGenerateSkus(true);
        when(numbers.generateOrderNo(BizOrderTypeEnum.PRODUCT_ITEM)).thenReturn("KH-7");
        when(rules.get(ProductBarcodePolicies.ENABLED)).thenReturn(true);
        when(rules.get(ProductBarcodePolicies.RULE)).thenReturn("1");
        when(rules.get(ProductBarcodePolicies.SEPARATOR)).thenReturn("");
        try (var db = mockStatic(Db.class)) {
            db.when(() -> Db.saveBatch(ArgumentMatchers.<ProductSkuEntity>anyCollection())).thenAnswer(call -> {
                List<ProductSkuEntity> rows = call.getArgument(0);
                assertEquals(1, rows.size());
                ProductSkuEntity saved = rows.getFirst();
                assertEquals(7L, saved.getItemId());
                assertEquals(101L, saved.getItemColorId());
                assertEquals(202L, saved.getItemSizeId());
                assertEquals("KH-7NVL", saved.getBarcode());
                assertTrue(saved.getDisabledFlag());
                assertFalse(saved.getPriceApprovedFlag());
                assertFalse(saved.getBarcodeApprovedFlag());
                saved.setId(33L);
                return true;
            });
            service.applyFlow(input, ProductItemFlowEnum.FORMALIZE);
        }
        var changed = ArgumentCaptor.forClass(ProductItemEntity.class);
        verify(items).update(changed.capture(), any());
        assertEquals("SJ-A", changed.getValue().getDesignNo());
        assertEquals("KH-7", changed.getValue().getCode());
        assertTrue(changed.getValue().getAutoCode());
        assertEquals(3, changed.getValue().getVersion());
        assertEquals("SJ-A", item.getCode());
        verify(fields).requireEdit("productItem", "designNo");
        verify(policy).validate(eq(item), any());
        verify(page).saveRowChanges(eq("productItem"), eq(7L), eq("skus"), any(), any(), eq(List.of(33L)), eq(Set.of()));
    }

    /** 旧设计号非空时不重写，缺改号权限、隐去设计号或仍有引用时不得改号。 */
    @Test
    void explicitCodeKeepsDesignNumberAndRejectsRevokedRightsOrOccupiedStyle() {
        input.setItemCode("  KH-9 ");
        item.setDesignNo("YP-1");
        permissions("product:item:formalize");
        assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE));
        permissions("product:item:formalize", "product:item:update");
        when(fields.canView("productItem", "designNo")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE));
        when(fields.canView("productItem", "designNo")).thenReturn(true);
        item.setOrderAllowedFlag(true);
        assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE));
        item.setOrderAllowedFlag(false);
        when(items.usedByBusiness(7L)).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE));
        when(items.lockSkus(List.of(7L), scope)).thenReturn(List.of(new ProductSkuEntity()), List.of());
        assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE));
        verify(items, never()).update(any(), any());
        service.applyFlow(input, ProductItemFlowEnum.FORMALIZE);
        var changed = ArgumentCaptor.forClass(ProductItemEntity.class);
        verify(items).update(changed.capture(), any());
        assertEquals("KH-9", changed.getValue().getCode());
        assertFalse(changed.getValue().getAutoCode());
        assertNull(changed.getValue().getDesignNo());
        verify(fields, never()).requireEdit("productItem", "designNo");
        verifyNoInteractions(policy, numbers);
    }

    /** 拒绝互斥改号模式、批量复用手工号、夹带资料和重复选款。 */
    @Test
    void ambiguousOrMixedTargetsNeverReachAnUpdate() {
        input.setItemCode("KH-9");
        input.setAutoGenerateItemCode(true);
        assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE));
        input.setAutoGenerateItemCode(false);
        input.setCustomerId(123L);
        assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE));
        input.setCustomerId(null);
        var first = input.getRows().getFirst();
        input.setRows(List.of(first, first));
        assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE));
        var next = new ProductBatchDTO.Row();
        next.setId(8L);
        next.setVersion(1);
        input.setRows(List.of(first, next));
        var second = new ProductItemEntity();
        second.setId(8L);
        when(items.lockItems(Set.of(7L, 8L), scope)).thenReturn(List.of(item, second));
        assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE));
        verify(items, never()).update(any(), any());
        verifyNoInteractions(numbers, page);
    }

    /** 不为资料未齐的设计款创建空规格。提示区分缺色、缺码、分品牌无有效品牌。 */
    @Test
    void generationMustHaveItsOwnGrantAndActualEnabledDimensions() {
        input.setGenerateSkus(true);
        permissions("product:item:formalize");
        var denied = assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE));
        assertEquals(UserErrorCode.NO_PERMISSION, denied.getErrorCode());
        permissions("product:item:formalize", "product:item:generate");
        assertTrue(assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE))
                .getMessage().contains("款色和款码"));
        options();
        var disabled = new ProductItemColorEntity();
        disabled.setDisabledFlag(true);
        when(items.readColors(7L, false, scope)).thenReturn(List.of(disabled));
        assertTrue(assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE))
                .getMessage().contains("启用的款色"));
        options();
        when(items.readSizes(7L, false, scope)).thenReturn(List.of());
        assertTrue(assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE))
                .getMessage().contains("启用的款码"));
        options();
        item.setSplitBrandFlag(true);
        assertTrue(assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE))
                .getMessage().contains("可用品牌"));
        verify(items, never()).update(any(), any());
        verifyNoInteractions(numbers, page);
    }

    /** 原有规格已覆盖全部组合时可保留原号转正，无须再分配条码或写动态值。 */
    @Test
    void existingCombinationsAreNeverReissued() {
        options();
        input.setGenerateSkus(true);
        var existing = new ProductSkuEntity();
        existing.setItemColorId(101L);
        existing.setItemSizeId(202L);
        existing.setSubItemCode("");
        existing.setBarcode("OLD");
        when(items.lockSkus(List.of(7L), scope)).thenReturn(List.of(existing));
        service.applyFlow(input, ProductItemFlowEnum.FORMALIZE);
        verify(items).update(any(), any());
        assertEquals("OLD", existing.getBarcode());
        verifyNoInteractions(numbers, page, rules);
    }

    /** 开放应用单独授予转正时，不能借此越权改码或发规格。 */
    @Test
    void openAccountMustAlsoBeAllowedToUseTheRequestedSuboperation() {
        var routes = new ArrayList<String>();
        RequestUtil.setOpenAccount(41L);
        RequestUtil.setOpenRouteVerifier(path -> {
            routes.add(path);
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        });
        input.setGenerateSkus(true);
        assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE));
        input.setGenerateSkus(false);
        input.setAutoGenerateItemCode(true);
        assertThrows(BusinessException.class, () -> service.applyFlow(input, ProductItemFlowEnum.FORMALIZE));
        assertEquals(List.of("POST /openapi/product/item/sku", "PUT /openapi/product/item"), routes);
        verify(items, never()).update(any(), any());
        verifyNoInteractions(numbers, page);
    }

    /** 退回保留已生成未使用的规格，已投产、制单或客户专价均阻止退回。 */
    @Test
    void reverseChecksBusinessUsageInsteadOfSkuExistence() {
        item.setDesignFlag(false);
        item.setFormalTime(LocalDateTime.of(2026, 12, 31, 10, 0));
        var selection = new ProductBatchDTO();
        selection.setRows(input.getRows());
        when(items.lockSkus(List.of(7L), scope)).thenReturn(List.of(new ProductSkuEntity()));
        when(items.usedByOrder(7L)).thenReturn(true, false);
        when(skus.hasItemReferences(7L)).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> service.applyFlow(selection, ProductItemFlowEnum.DESIGN));
        assertThrows(BusinessException.class, () -> service.applyFlow(selection, ProductItemFlowEnum.DESIGN));
        verify(items, never()).update(any(), any());
        service.applyFlow(selection, ProductItemFlowEnum.DESIGN);
        var changed = ArgumentCaptor.forClass(ProductItemEntity.class);
        verify(items).update(changed.capture(), any());
        assertTrue(changed.getValue().getDesignFlag());
        assertNull(changed.getValue().getCode());
        assertNull(changed.getValue().getFormalTime());
        verifyNoInteractions(numbers, page);
    }

    /** 隐藏设计状态时不能通过时间的空值、排序、筛选或历史差异推断转款经历。 */
    @Test
    void hiddenStageAlsoHidesFormalTimeAndFilters() {
        when(fields.canView("productItem", "designFlag")).thenReturn(false);
        var query = new ProductItemQueryDTO();
        var sort = new PageParam.HeaderSort();
        sort.setField("formalTime");
        sort.setAsc(true);
        query.setHeaderSort(sort);
        assertThrows(BusinessException.class, () -> service.exportDetails(query));
        query.setHeaderSort(null);
        var filter = new PageParam.HeaderFilter();
        filter.setField("formalTime");
        filter.setValue("2026");
        query.setHeaderFilters(List.of(filter));
        assertThrows(BusinessException.class, () -> service.queryPage(query));
        var row = new ProductItemVO();
        row.setFormalTime(LocalDateTime.of(2026, 12, 31, 10, 0));
        ReflectionTestUtils.invokeMethod(service, "maskOrderAllowance", List.of(row));
        assertNull(row.getFormalTime());
        var provider = new ProductItemSnapshotProvider(items, null, resolver, fields, new ObjectMapper());
        assertFalse(Boolean.TRUE.equals(ReflectionTestUtils.invokeMethod(provider, "canViewChange", "formalTime")));
    }

    /** 同款已审核样单的一个用料行。 */
    private ProductSampleMaterialDTO backfill() {
        var copy = new ProductSampleMaterialDTO();
        copy.setId(7L);
        copy.setVersion(3);
        copy.setSampleId(80L);
        copy.setSampleVersion(2);
        copy.setLineIds(List.of(81L));
        return copy;
    }

    /** 不勾转正时保持原有回拷，来源先于目标锁定，只推进正文实际变更的版本。 */
    @Test
    void sampleCopyKeepsLegacyDefaultsAndLocksSourceBeforeItem() {
        var materials = mock(ProductMaterialService.class);
        ReflectionTestUtils.setField(service, "materials", materials);
        var copy = backfill();
        permissions("product:item:update", "product:item:importSample", "product:item:query", "sample:order:query");
        when(materials.copySample(eq(copy), any())).thenReturn(true);
        try (var auth = mockStatic(StpAdminUtil.class)) {
            service.copySampleMaterials(copy);
            auth.verify(() -> StpAdminUtil.checkPermission("product:item:importSample"));
            auth.verify(() -> StpAdminUtil.checkPermission("sample:order:query"));
        }
        var sequence = inOrder(materials, items);
        sequence.verify(materials).lockSampleSource(copy);
        sequence.verify(items).lockItems(Set.of(7L), scope);
        sequence.verify(materials).copySample(eq(copy), any());
        sequence.verify(materials).verifyVariants(7L);
        var changed = ArgumentCaptor.forClass(ProductItemEntity.class);
        sequence.verify(items).update(changed.capture(), any());
        assertNull(changed.getValue().getDesignFlag());
        assertNull(changed.getValue().getFormalTime());
        verifyNoInteractions(numbers, rules, skus);
    }

    /** 同时转正只提交原主键和版本。已回拷时也不改号、不默认补规格，不产生第二次更新。 */
    @Test
    void sampleCopyAndFormalizeUseOneVersionWithoutAutomaticSkuGeneration() {
        var materials = mock(ProductMaterialService.class);
        ReflectionTestUtils.setField(service, "materials", materials);
        var copy = backfill();
        copy.setDesignToItem(true);
        permissions("product:item:formalize");
        when(materials.copySample(eq(copy), any())).thenReturn(true);
        try (var auth = mockStatic(StpAdminUtil.class)) {
            service.copySampleMaterials(copy);
            auth.verify(() -> StpAdminUtil.checkPermission("product:item:update"));
        }
        var changed = ArgumentCaptor.forClass(ProductItemEntity.class);
        verify(items).update(changed.capture(), any());
        assertFalse(changed.getValue().getDesignFlag());
        assertNotNull(changed.getValue().getFormalTime());
        assertNull(changed.getValue().getCode());
        assertNull(changed.getValue().getDesignNo());
        assertEquals(3, changed.getValue().getVersion());
        verify(items, never()).readColors(7L, false, scope);
        verifyNoInteractions(numbers, rules, skus);
    }

    /** 单独勾选补规格、授权撤回、已审款及失效来源均不能推进主档。 */
    @Test
    void sampleCopyRejectsInvalidCombinationApprovalAndRevocation() {
        var materials = mock(ProductMaterialService.class);
        ReflectionTestUtils.setField(service, "materials", materials);
        var copy = backfill();
        try (var auth = mockStatic(StpAdminUtil.class)) {
            copy.setGenerateSkus(true);
            assertThrows(BusinessException.class, () -> service.copySampleMaterials(copy));
            copy.setDesignToItem(true);
            permissions("product:item:formalize");
            assertThrows(BusinessException.class, () -> service.copySampleMaterials(copy));
            permissions("product:item:generate");
            assertThrows(BusinessException.class, () -> service.copySampleMaterials(copy));
            verifyNoInteractions(materials);
            permissions("product:item:generate", "product:item:formalize");
            item.setApprovedFlag(true);
            assertThrows(BusinessException.class, () -> service.copySampleMaterials(copy));
            item.setApprovedFlag(false);
            doThrow(new BusinessException("样单已变更")).when(materials).lockSampleSource(copy);
            assertThrows(BusinessException.class, () -> service.copySampleMaterials(copy));
            auth.verify(() -> StpAdminUtil.checkPermission("sample:order:query"), times(5));
        }
        verify(materials, never()).copySample(any(), any());
        verify(items, never()).update(any(), any());
    }

    /** 同时补规格必须另有生成接口授权；缺少真实配码时整笔业务不能完成。 */
    @Test
    void sampleGenerationChecksBothOpenRoutesAndDoesNotFabricateDimensions() {
        var materials = mock(ProductMaterialService.class);
        ReflectionTestUtils.setField(service, "materials", materials);
        var copy = backfill();
        copy.setDesignToItem(true);
        copy.setGenerateSkus(true);
        var routes = new ArrayList<String>();
        RequestUtil.setOpenAccount(41L);
        RequestUtil.setOpenRouteVerifier(routes::add);
        when(materials.copySample(eq(copy), any())).thenReturn(true);
        try (var auth = mockStatic(StpAdminUtil.class)) {
            var error = assertThrows(BusinessException.class, () -> service.copySampleMaterials(copy));
            assertTrue(error.getMessage().contains("款色和款码"));
            auth.verify(() -> StpAdminUtil.checkPermission("product:item:query"));
        }
        assertEquals(List.of("PUT /openapi/product/item/formalizations", "POST /openapi/product/item/sku"), routes);
        verify(items, never()).update(any(), any());
        verifyNoInteractions(numbers, page);
    }

    /** 真实样单服务在读取物料行之前拒绝未审、过期、异款和失去查看权的来源。 */
    @Test
    void materialSourceRequiresCurrentApprovedMatchingOrderAndFields() {
        var documents = mock(SampleDocumentDao.class);
        var sample = new SampleService(documents, null, fields, page, scopes, resolver, items,
                null, null, null, null, null, null, null);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        var source = new SampleDocument();
        source.styleId = 7L;
        source.status = "DRAFT";
        source.version = 2;
        when(documents.lock(80L)).thenReturn(80L);
        when(documents.selectOne(any())).thenReturn(source);
        assertThrows(BusinessException.class, () -> sample.lockMaterialSource(80L, 2, 7L));
        source.status = "APPROVED";
        assertThrows(BusinessException.class, () -> sample.lockMaterialSource(80L, 1, 7L));
        assertThrows(BusinessException.class, () -> sample.lockMaterialSource(80L, 2, 9L));
        when(fields.canView("productItem", "code")).thenReturn(false);
        assertThrows(BusinessException.class, () -> sample.lockMaterialSource(80L, 2, 7L));
        verify(documents, times(3)).lock(80L);
        verify(items, never()).update(any(), any());
    }

    /** 使用真实映射确认独立制单、销售、库存、标签和客户定价都算占用，改号不受本款正文误拦。 */
    @Test
    void referenceQueriesCoverDocumentsWithoutExposingOtherRecords() throws IOException {
        var config = new MybatisConfiguration();
        ExtensionSqlFixture.register(config);
        for (var xml : List.of("mapper/business/stock/StockLineDao.xml", "mapper/business/product/item/ProductItemDao.xml",
                "mapper/business/product/item/ProductSkuDao.xml")) {
            try (var source = Resources.getResourceAsStream(xml)) {
                new XMLMapperBuilder(source, config, xml, config.getSqlFragments()).parse();
            }
        }
        String itemPrefix = ProductItemDao.class.getName() + ".";
        String rename = config.getMappedStatement(itemPrefix + "usedByBusiness", false)
                .getBoundSql(Map.of("id", 7L)).getSql();
        String reverse = config.getMappedStatement(itemPrefix + "usedByOrder", false)
                .getBoundSql(Map.of("id", 7L)).getSql();
        assertTrue(rename.contains("mps_line") && rename.contains("trade_order_line") && rename.contains("sample_document"));
        assertFalse(rename.contains("product_item_tech_line"));
        assertTrue(reverse.contains("mps_line") && reverse.contains("product_item_tech_line"));
        String occupied = config.getMappedStatement(ProductSkuDao.class.getName() + ".hasItemReferences", false)
                .getBoundSql(Map.of("itemId", 7L)).getSql();
        assertTrue(occupied.contains("sales_order_line") && occupied.contains("stock_line"));
        assertTrue(occupied.contains("product_label_line") && occupied.contains("product_customer_price"));
    }
}
