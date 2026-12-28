package com.diluxue.diplus.boot.module.business.product.item.service.impl;

import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductCustomerPriceAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductCustomerPriceUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductCustomerPriceQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductCustomerPriceEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.time.LocalDate;
import com.diluxue.diplus.base.common.domain.PageParam;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 客户定价的权限、状态、版本和目标隔离测试。
 *
 * @author Codex
 * @since 2026/12/28
 */
class ProductCustomerPriceTest {

    /** 验证价格读取和写入边界。 */
    private final ProductCustomerPriceDao prices = mock(ProductCustomerPriceDao.class);

    /** 款号与货品规格锁。 */
    private final ProductItemDao items = mock(ProductItemDao.class);

    /** 记录级授权。 */
    private final DataScopeResolver scopes = mock(DataScopeResolver.class);

    /** 调整单个字段授权来验证拒绝路径。 */
    private final FieldAccess fields = mock(FieldAccess.class);

    /** 被测真实服务。 */
    private final ProductCustomerPriceServiceImpl service = new ProductCustomerPriceServiceImpl(prices, items, scopes, fields);

    /** 执行流程：加载实际登记类型 -> 验证首次定价、修改和审核分离。 */
    @Test
    void registersDistinctCreateAndUpdateFields() {
        // 输出、导出和输入模型必须能够一起登记。
        var catalog = new FieldAccess(ProductCustomerPriceVO.class, ProductCustomerPriceVO.Create.class,
                ProductCustomerPriceExcelVO.class, ProductCustomerPriceAddDTO.class, ProductCustomerPriceUpdateDTO.class);
        assertTrue(catalog.definition("productCustomerPriceCreate", "customerId").editable());
        assertTrue(catalog.definition("productCustomerPriceCreate", "priceType").editable());
        assertFalse(catalog.definition("productCustomerPrice", "skuId").editable());
        assertFalse(catalog.definition("productCustomerPrice", "approvedFlag").editable());
        assertTrue(catalog.definition("productCustomerPrice", "price").editable());
    }

    /** 执行流程：测试目标互斥、零价及含首尾的期间检查。 */
    @Test
    void validatesTargetAndPeriod() {
        // 零元有效，无目标、双目标和空类型均拒绝。
        var row = new ProductCustomerPriceEntity();
        row.setPrice(BigDecimal.ZERO);
        assertThrows(BusinessException.class, () -> ProductCustomerPriceServiceImpl.validate(row));
        row.setPriceType(" ");
        assertThrows(BusinessException.class, () -> ProductCustomerPriceServiceImpl.validate(row));
        row.setPriceType("A");
        ProductCustomerPriceServiceImpl.validate(row);
        row.setCustomerId(1L);
        assertThrows(BusinessException.class, () -> ProductCustomerPriceServiceImpl.validate(row));
        row.setPriceType(null);
        // 允许仅一天，不能倒置。
        row.setEffectiveFrom(LocalDate.of(2026, 12, 28));
        row.setEffectiveTo(row.getEffectiveFrom());
        ProductCustomerPriceServiceImpl.validate(row);
        row.setEffectiveTo(row.getEffectiveFrom().minusDays(1));
        assertThrows(BusinessException.class, () -> ProductCustomerPriceServiceImpl.validate(row));
    }

    /** 来源任一权限失效后，候选表头和排序均不能绕过授权反查记录数量。 */
    @Test
    void deniesHiddenSkuHeadersBeforeReading() {
        try (var permissions = mockStatic(StpAdminUtil.class)) {
            when(fields.canView(anyString(),anyString())).thenReturn(true);
            when(fields.canView("productItem","name")).thenReturn(false);
            var candidates = new ProductCustomerPriceQueryDTO.Sku();
            candidates.setPageNum(1L);
            candidates.setPageSize(20L);
            var sort = new PageParam.HeaderSort();
            sort.setAsc(false);
            candidates.setHeaderSort(sort);
            for (String key:List.of("brandName","subItemCode","barcode","itemName","price","customerName")) {
                sort.setField(key);
                assertThrows(BusinessException.class,()->service.queryPrices(candidates,true),key);
            }
            var query = new ProductCustomerPriceQueryDTO();
            query.setKind("tier");
            query.setPageNum(1L);
            query.setPageSize(20L);
            query.setHeaderSort(sort);
            assertThrows(BusinessException.class,()->service.queryPrices(query,false));
            sort.setField("itemName");
            assertThrows(BusinessException.class,()->service.exportPrices(query));
            verifyNoInteractions(prices);
        }
    }

    /** 执行流程：关闭客户的价格类型查看权 -> 拒绝等级筛选及自动匹配。 */
    @Test
    void rejectsHiddenSourceBeforeReadingPrices() {
        // 操作权不代替来源字段授权。
        try (var permissions = mockStatic(StpAdminUtil.class)) {
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canView("customer", "priceType")).thenReturn(false);
            // 无权筛选不能通过导出或取价绕过。
            var query = new ProductCustomerPriceQueryDTO();
            query.setKind("tier");
            assertThrows(BusinessException.class, () -> service.exportPrices(query));
            assertThrows(BusinessException.class, () -> service.queryQuote(20L, 2, 3L, LocalDate.of(2026, 12, 28)));
            verifyNoInteractions(prices);
            permissions.verify(() -> StpAdminUtil.checkPermission("product:customerPrice:quote"));
        }
    }

    /** 执行流程：禁止常规价格回退读取未授权的出货价，保留合法的客户零价。 */
    @Test
    void quoteChecksActualSource() {
        try (var permissions = mockStatic(StpAdminUtil.class)) {
            // 只有常规出货价不可读。
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canView("productPrice", "outPrice")).thenReturn(false);
            var day = LocalDate.of(2026, 12, 28);
            // 匹配同一规格与客户的两种查询结果。
            var row = new ProductCustomerPriceVO();
            row.setPrice(BigDecimal.ZERO);
            when(prices.queryQuote(eq(20L), eq(3L), eq(day), isNull(), any())).thenReturn(row);
            row.setSkuVersion(2);
            row.setSource("regular");
            assertThrows(BusinessException.class, () -> service.queryQuote(20L, 2, 3L, day));
            row.setSource("customer");
            assertThrows(BusinessException.class, () -> service.queryQuote(20L, 1, 3L, day));
            assertEquals(BigDecimal.ZERO, service.queryQuote(20L, 2, 3L, day).getPrice());
        }
    }

    /** 执行流程：模拟先后两次审核 -> 拒绝版本不符和已审期间重叠 -> 允许不冲突的审核。 */
    @Test
    void validatesVersionAndApprovalUnderOwnerLock() {
        try (var permissions = mockStatic(StpAdminUtil.class); var request = mockStatic(RequestUtil.class)) {
            // 只给出原始写范围，不提供本人关联读范围。
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            request.when(RequestUtil::getRequestUserId).thenReturn(9L);
            var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 9L, List.of());
            when(scopes.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
            // 授权父款、规格和目标客户，模拟实际加锁顺序。
            var view = new ProductCustomerPriceVO();
            view.setSkuId(20L);
            view.setCustomerId(30L);
            view.setItemId(10L);
            when(prices.queryPrices(isNull(), any(), eq(scope), any(), eq(40L))).thenReturn(List.of(view));
            when(prices.querySkus(isNull(), any(), eq(scope), any(), eq(true))).thenReturn(List.of(view));
            when(items.lockItems(List.of(10L), scope)).thenReturn(List.of(new ProductItemEntity()));
            var sku = new ProductSkuEntity();
            sku.setId(20L);
            when(items.lockSkus(List.of(10L), scope)).thenReturn(List.of(sku));
            // 当前版本为 2，先传入失效版本。
            var row = new ProductCustomerPriceEntity();
            row.setSkuId(20L);
            row.setCustomerId(30L);
            row.setApprovedFlag(false);
            row.setPrice(BigDecimal.ZERO);
            row.setVersion(2);
            when(prices.selectById(40L)).thenReturn(row);
            when(prices.validTarget(row)).thenReturn(true);
            var action = new ProductCustomerPriceUpdateDTO.Approval();
            action.setId(40L);
            action.setVersion(1);
            assertThrows(BusinessException.class, () -> service.reviewPrice(action, true));
            // 重叠时不能更新，即使版本正确。
            action.setVersion(2);
            when(prices.overlaps(row)).thenReturn(true, false);
            assertThrows(BusinessException.class, () -> service.reviewPrice(action, true));
            verify(prices, never()).updateById(row);
            // 冲突解除后才能写入，签审取请求身份。
            when(prices.updateById(row)).thenReturn(1);
            service.reviewPrice(action, true);
            assertTrue(row.getApprovedFlag());
            assertEquals(9L, row.getApproverId());
            permissions.verify(() -> StpAdminUtil.checkPermission("product:customerPrice:approve"), times(3));
        }
    }

    /** 执行流程：候选已变更 -> 加锁后仍需核对版本 -> 不能以相同主键在另一规格上定价。 */
    @Test
    void creationRejectsChangedSkuVersionAndChecksSubItemAccess() {
        // 查询用户可读到规格，但无子款号的本页查看授权。
        try (var permissions = mockStatic(StpAdminUtil.class); var request = mockStatic(RequestUtil.class)) {
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canView("productCustomerPrice", "subItemCode")).thenReturn(false);
            permissions.when(() -> StpAdminUtil.hasPermission("product:barcode:query")).thenReturn(true);
            // 同一个规格主键在用户选择时版本为 0，锁定时已变更为 1。
            var candidate = new ProductCustomerPriceVO();
            candidate.setItemId(10L);
            candidate.setSkuId(20L);
            candidate.setSkuVersion(0);
            var locked = new ProductCustomerPriceVO();
            locked.setItemId(10L);
            locked.setSkuId(20L);
            locked.setSkuVersion(1);
            // 子款号无权时不能查询非空子款。
            var visibility = new ProductCustomerPriceDao.Visibility(null, false);
            when(prices.querySkus(isNull(), any(), isNull(), eq(visibility), eq(true)))
                    .thenReturn(List.of(candidate)).thenReturn(List.of(locked));
            when(items.lockItems(List.of(10L), null)).thenReturn(List.of(new ProductItemEntity()));
            var sku = new ProductSkuEntity();
            sku.setId(20L);
            when(items.lockSkus(List.of(10L), null)).thenReturn(List.of(sku));
            // 传入旧版本时必须在校验定价目标及写入之前失败。
            var input = new ProductCustomerPriceAddDTO();
            input.setSkuId(20L);
            input.setSkuVersion(0);
            input.setCustomerId(30L);
            input.setPrice(BigDecimal.ONE);
            var error = assertThrows(BusinessException.class, () -> service.createPrice(input));
            assertTrue(error.getMessage().contains("规格已变化"));
            verify(prices, never()).validTarget(any());
            verify(prices, never()).insert(any(ProductCustomerPriceEntity.class));
        }
    }
}
