package com.diluxue.diplus.boot.module.business.product.item.service.impl;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemSizeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemBrandEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetPartEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemSizeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 独立验证款号、子款、外部品牌和规格之间的权限边界。
 *
 * @author Codex
 * @since 2026/12/22
 */
class ProductItemAccessTest {

    /** 当前用户能访问的两个款号部门，品牌范围另行指定。 */
    private final ResolvedDataScope scope = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 8L, List.of(6L, 9L));
    /** 模拟 SQL 对款号、子款及品牌范围的筛选结果。 */
    private final ProductItemDao dao = mock(ProductItemDao.class);
    /** 用于断言被拒绝的请求未执行规格写入。 */
    private final ProductSkuDao skuDao = mock(ProductSkuDao.class);
    /** 模拟独立的产品记录范围。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    /** 按操作启用最小的字段查看权限。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 触发真实的套装归属和启用验证。 */
    private final ProductItemServiceImpl service = new ProductItemServiceImpl(null, null, null, null, null,
            skuDao, null, null, null, null, null, fields, resolver, null);
    /** 测试操作的目标款号。 */
    private final ProductItemEntity item = new ProductItemEntity();
    /** 模拟父子关系在当前部门范围内存在。 */
    private final ProductSetPartEntity part = new ProductSetPartEntity();
    /** 以父款当前版本发起的规格动作。 */
    private final ProductItemActionDTO action = new ProductItemActionDTO();

    /** 构造跨部门的业务主键，授权是否可见由各个测试分别控制。 */
    @BeforeEach
    void setUp() {
        // 使用受控的范围和关系查询结果。
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        when(fields.canView("productItem", "skus")).thenReturn(true);
        // 构造父款、有效组成关系和同版本的操作。
        item.setId(7L);
        item.setSetFlag(true);
        item.setVersion(0);
        part.setId(17L);
        part.setSetItemId(7L);
        part.setChildItemId(12L);
        action.setId(7L);
        action.setVersion(0);
        action.setSkuId(47L);
    }

    /** 清理当前线程的临时授权源。 */
    @AfterEach
    void clearContext() {
        RequestUtil.remove();
    }

    /** 已知父子主键仍须持有组成查看权、完整范围与有效组成关系。 */
    @Test
    void ownerAndChildMustBothBeVisible() {
        // 内建款必须受父款所属关系和自身行范围共同约束。
        ProductItemEntity child = new ProductItemEntity();
        child.setId(12L);
        child.setSetFlag(false);
        child.setOwnerSetId(7L);
        // 固定主键和父子范围，逐项切换字段与关联条件。
        Runnable access = () -> ReflectionTestUtils.invokeMethod(service, "target", Map.of(7L, item, 12L, child), 12L, 7L);
        // 缺少组成查看权或父子关联时不得访问。
        assertThrows(BusinessException.class, access::run);
        verifyNoInteractions(dao);
        // 允许读取组成后继续校验父款和组成关系。
        when(fields.canView("productItem", "parts")).thenReturn(true);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "target", Map.of(12L, child), 12L, 7L));
        // 缺少组成查看权或父子关联时不得访问。
        assertThrows(BusinessException.class, access::run);
        // 设置有效组成，子款是否命中仍由独立范围决定。
        when(dao.readParts(7L, false, scope)).thenReturn(List.of(part));
        assertDoesNotThrow(access::run);
    }

    /** 套装有子款不可见时，启用和映射两条路径均在访问任何规格之前失败。 */
    @Test
    void cannotActivateOrRemapOnlyTheVisiblePartOfASet() {
        // 允许读取组成后继续校验父款和组成关系。
        when(fields.canView("productItem", "parts")).thenReturn(true);
        // 设置有效组成，子款是否命中仍由独立范围决定。
        when(dao.readParts(7L, false, scope)).thenReturn(List.of(part));
        when(dao.lockItems(Set.of(7L, 12L), scope)).thenReturn(List.of(item));
        // 验证两条不同写入路径均拒绝缺失关联的套装。
        action.setDisabledFlag(false);
        action.setMappings(List.of());
        assertThrows(BusinessException.class, () -> service.updateSkuStatus(action));
        assertThrows(BusinessException.class, () -> service.updateMappings(action));
        // 不能继续读取或写入被拒绝套装的子规格。
        verify(dao, never()).lockSkus(any(), eq(scope));
        verifyNoInteractions(skuDao);
    }

    /** 即使套装不在当前范围，反向依赖仍须阻止停用被其引用的子规格。 */
    @Test
    void referencedChildCannotBeDisabled() {
        // 普通款规格已被其他套装使用。
        item.setSetFlag(false);
        // 构造一条当前启用的规格，确保拒绝依据为反向引用。
        ProductSkuEntity sku = new ProductSkuEntity();
        sku.setId(47L);
        sku.setItemId(7L);
        sku.setDisabledFlag(false);
        // 仅在当前范围提供本款，同时让全局引用检查命中。
        when(dao.lockItems(Set.of(7L), scope)).thenReturn(List.of(item));
        when(dao.lockSkus(Set.of(7L), scope)).thenReturn(List.of(sku));
        when(dao.inEnabledSet(47L)).thenReturn(true);
        // 停用不得修改仍有引用的规格。
        action.setDisabledFlag(true);
        assertThrows(BusinessException.class, () -> service.updateSkuStatus(action));
        verify(dao).inEnabledSet(47L);
        verifyNoInteractions(skuDao);
    }

    /** 停用品牌跳过，范围外品牌则阻止部分生成，单条规格启用独立校验。 */
    @Test
    void missingBrandPermissionIsNotADisabledBrand() {
        // 分品牌模式需核对全部候选品牌。
        item.setSplitBrandFlag(true);
        // 第一条关系指向范围内可用品牌。
        ProductItemBrandEntity first = new ProductItemBrandEntity();
        first.setId(4L);
        first.setBrandId(21L);
        // 第二条关系依次模拟范围外和已停用场景。
        ProductItemBrandEntity second = new ProductItemBrandEntity();
        second.setId(5L);
        second.setBrandId(22L);
        // 品牌仅可见一个部门，不能继承款号的两个部门。
        ResolvedDataScope brandScope = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 8L, List.of(9L));
        // 按真实记录类型区分品牌停用和范围外未命中。
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND)).thenReturn(brandScope);
        when(fields.canView("productItem", "brands")).thenReturn(true);
        when(dao.readBrands(7L, false, scope)).thenReturn(List.of(second, first));
        when(dao.lockBrandDisabled(21L, brandScope)).thenReturn(false);
        when(dao.lockBrandDisabled(22L, brandScope)).thenReturn(null, null, true);
        // 区分批量生成与启用单条时需要覆盖的品牌范围。
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "availableBrands", item, true));
        assertEquals(List.of(4L), ReflectionTestUtils.invokeMethod(service, "availableBrands", item, false));
        assertEquals(List.of(4L), ReflectionTestUtils.invokeMethod(service, "availableBrands", item, true));
    }

    /** 即使外层款码允许编辑，伪造的无权价格变更也不会触发明细写入。 */
    @Test
    void cannotOverwriteHiddenSizePrice() {
        // 当前款码有独立出货价，其他业务属性保持原值。
        ProductItemSizeEntity old = new ProductItemSizeEntity();
        old.setId(20L);
        old.setItemId(7L);
        old.setCode("S");
        old.setName("小码");
        old.setSortOrder(0);
        old.setDisabledFlag(false);
        old.setOutPrice(BigDecimal.TEN);
        when(dao.readSizes(7L, false, scope)).thenReturn(List.of(old));
        // 提交相同款码，尝试越权将价格改为零。
        ProductItemSizeUpdateDTO forged = new ProductItemSizeUpdateDTO();
        forged.setId(20L);
        forged.setCode("S");
        forged.setName("小码");
        forged.setOutPrice(BigDecimal.ZERO);
        // 比较同步结果和原价，确保未触发任何价格变更。
        Boolean changed = ReflectionTestUtils.invokeMethod(service, "syncSizes", item, List.of(forged), List.of(), false);
        assertFalse(changed);
        assertEquals(BigDecimal.TEN, old.getOutPrice());
    }

    /** 真实序列化器仅放行已授权的关系和业务字段，标识保留可定位。 */
    @Test
    void visibleRowsDoNotImplyVisibleNestedPricesOrNames() throws IOException {
        // 仅注册本测试涉及的四种输出模型。
        FieldAccess access = new FieldAccess(ProductItemVO.class, ProductItemSizeVO.class, ProductSetPartVO.class, ProductSkuVO.class);
        // 以真实字段过滤模块进行嵌套对象序列化。
        ObjectMapper mapper = new ObjectMapper().registerModule(access.jacksonModule());
        // 只开放三个关系和编码查看权，名称及价格均未授权。
        UserPermission permission = new UserPermission();
        permission.setFieldPermissions(List.of(
                new UserPermission.FieldGrant("productItem", "skus", true, false),
                new UserPermission.FieldGrant("productItem", "sizes", true, false),
                new UserPermission.FieldGrant("productItem", "parts", true, false),
                new UserPermission.FieldGrant("productItem", "code", true, false)));
        RequestUtil.setPermissionSource(() -> permission);
        // 构造同时包含授权和无权字段的嵌套响应。
        ProductItemVO out = new ProductItemVO();
        // 款码中包含独立出货价。
        ProductItemSizeVO size = new ProductItemSizeVO();
        size.setOutPrice(BigDecimal.ONE);
        out.setSizes(List.of(size));
        // 规格中条码可见，成本价未获授权。
        ProductSkuVO sku = new ProductSkuVO();
        sku.setBarcode("00037");
        sku.setCostPrice(BigDecimal.TEN);
        out.setSkus(List.of(sku));
        // 编码和名称分别继承款号字段授权。
        ProductSetPartVO link = new ProductSetPartVO();
        link.setChildCode("A");
        link.setChildName("内建款");
        out.setParts(List.of(link));
        // 按 JSON 路径检查可见字段存在且隐藏字段完全省略。
        var tree = mapper.readTree(mapper.writeValueAsBytes(out));
        assertEquals("00037", tree.at("/skus/0/barcode").asText());
        assertEquals("A", tree.at("/parts/0/childCode").asText());
        assertFalse(tree.at("/parts/0").has("childName"));
        assertFalse(tree.at("/skus/0").has("costPrice"));
        assertFalse(tree.at("/sizes/0").has("outPrice"));
    }
}
