package com.diluxue.diplus.boot.module.business.product.item.service.impl;

import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemDictionaries;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.product.brand.domain.vo.ProductBrandVO;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemSizeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetPartEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemBrandVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemColorVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemImageVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemSizeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 货品组合、套装拆件、字段注册与记录范围契约。
 *
 * @author Codex
 * @since 2026/12/22
 */
class ProductItemServiceImplTest {
    /** 执行流程：仅授权主题 -> 验证读取范围、停用状态和大整数主键。 */
    @Test
    void optionsOnlyLoadVisibleCategories() {
        ProductItemDao dao = mock(ProductItemDao.class);
        FieldAccess access = mock(FieldAccess.class);
        ProductItemServiceImpl service = mock(ProductItemServiceImpl.class, org.mockito.Mockito.CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ReflectionTestUtils.setField(service, "fields", access);
        assertTrue(service.options().isEmpty());
        when(access.canView("productItem", "theme")).thenReturn(true);
        DictDataVO row = new DictDataVO();
        row.setDictCode("product_theme");
        row.setId(901234567890123456L);
        row.setDataValue("A");
        row.setDataLabel("秋季");
        row.setDisabledFlag(false);
        row.setDictDisabledFlag(true);
        when(dao.optionRows(java.util.Set.of("product_theme"))).thenReturn(java.util.List.of(row));
        var result = service.options().getFirst();
        verify(dao).optionRows(java.util.Set.of("product_theme"));
        assertEquals("theme", result.field());
        assertEquals("901234567890123456", result.id());
        assertTrue(result.disabledFlag());
    }


    /** 规格定价。执行流程：从主档取默认价 -> 指定零价覆盖 -> 未填时退回主档。 */
    @Test
    void zeroPriceWinsAndNewSkuIsDisabled() {
        // 同一款号设置非零默认出货价，验证零价不会被当作缺失
        ProductItemEntity item = new ProductItemEntity();
        item.setId(20L);
        item.setOutPrice(BigDecimal.TEN);
        ProductItemSizeEntity size = new ProductItemSizeEntity();
        size.setOutPrice(BigDecimal.ZERO);
        // 分品牌时使用关系 ID 并保留固定条码
        ProductSkuEntity sku = ReflectionTestUtils.invokeMethod(ProductItemServiceImpl.class, "draft",
                item, new ProductItemColorEntity(), size, 12L, "00023");
        assertEquals(BigDecimal.ZERO, sku.getOutPrice());
        assertTrue(sku.getDisabledFlag());
        assertFalse(sku.getPriceApprovedFlag());
        assertEquals(12L, sku.getItemBrandId());
        assertEquals("00023", sku.getBarcode());
        // 未指定独立价格时才采用款号默认值
        size.setOutPrice(null);
        ProductSkuEntity fallback = ReflectionTestUtils.invokeMethod(ProductItemServiceImpl.class, "draft",
                item, new ProductItemColorEntity(), size, null, null);
        assertEquals(BigDecimal.TEN, fallback.getOutPrice());
    }

    /** 套装对照。执行流程：验证正确拆件 -> 分别验证缺件、越权、停用和无主件。 */
    @Test
    void mappingsRequireExactMembershipAndActiveChild() {
        // 模拟套装、普通独立子款及其启用规格
        ProductItemEntity parent = new ProductItemEntity();
        parent.setId(7L);
        parent.setSetFlag(true);
        ProductItemEntity child = new ProductItemEntity();
        child.setId(12L);
        child.setDisabledFlag(false);
        child.setSetFlag(false);
        ProductSetPartEntity part = new ProductSetPartEntity();
        part.setId(17L);
        part.setSetItemId(7L);
        part.setChildItemId(12L);
        part.setPrimaryFlag(true);
        ProductSkuEntity sku = new ProductSkuEntity();
        sku.setId(47L);
        sku.setItemId(12L);
        sku.setDisabledFlag(false);
        // 用同一条拆件关系单独改变一个约束
        Runnable verify = () -> ReflectionTestUtils.invokeMethod(ProductItemServiceImpl.class, "verifyMappings",
                parent, Map.of(12L, child), List.of(part), List.of(sku), Map.of(17L, 47L));
        assertDoesNotThrow(verify::run);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(ProductItemServiceImpl.class,
                "verifyMappings", parent, Map.of(12L, child), List.of(part), List.of(sku), Map.of()));
        child.setOwnerSetId(8L);
        assertThrows(BusinessException.class, verify::run);
        child.setOwnerSetId(7L);
        sku.setDisabledFlag(true);
        assertThrows(BusinessException.class, verify::run);
        sku.setDisabledFlag(false);
        sku.setItemId(99L);
        assertThrows(BusinessException.class, verify::run);
        sku.setItemId(12L);
        part.setPrimaryFlag(false);
        assertThrows(BusinessException.class, verify::run);
    }

    /** 价格差异提交。执行流程：绑定未传、清空、伪造标记三种输入 -> 核实出现标记。 */
    @Test
    void distinguishesOmittedAndClearedSizePrices() throws IOException {
        // Jackson 只允许通过真实的 outPrice 属性写入标记
        ObjectMapper mapper = new ObjectMapper();
        assertFalse(mapper.readValue("{}", ProductItemSizeUpdateDTO.class).isPriceSubmitted());
        assertTrue(mapper.readValue("{\"outPrice\":null}", ProductItemSizeUpdateDTO.class).isPriceSubmitted());
        assertFalse(mapper.readValue("{\"priceSubmitted\":true}", ProductItemSizeUpdateDTO.class).isPriceSubmitted());
    }

    /** 字段注册。执行流程：注册主从模型 -> 检查价格、审核字段与审计只读边界。 */
    @Test
    void nestedPricesHaveIndependentGrants() {
        // 款价、款码出货价和规格实际发布价绝不可共用一个修改授权
        FieldAccess access = new FieldAccess(ProductBrandVO.class, ProductItemVO.class, ProductItemAddDTO.class,
                ProductItemUpdateDTO.class, ProductItemColorVO.class, ProductItemSizeVO.class, ProductItemBrandVO.class,
                ProductItemImageVO.class, ProductSetPartVO.class, ProductSetSkuVO.class, ProductSkuVO.class);
        assertEquals(8, ProductItemDictionaries.DICTIONARIES.size());
        ProductItemDictionaries.DICTIONARIES.keySet().forEach(key ->
                assertTrue(access.definition("productItem", key).editable()));
        assertTrue(access.definition("productItem", "outPrice").editable());
        assertTrue(access.definition("productItemSize", "outPrice").editable());
        assertTrue(access.definition("productSku", "outPrice").editable());
        assertTrue(access.definition("productSku", "priceApprovedFlag").editable());
        assertFalse(access.definition("productItem", "createBy").editable());
    }

    /** 动态 SQL。执行流程：解析真实 Mapper -> 本人和部门联合范围 -> 缺范围拒绝。 */
    @Test
    void scopeGuardsPageAndDetailUpdates() throws IOException {
        // 不依赖数据库，绑定正式 MyBatis 模板验证产品分支的 SQL
        String xml = "mapper/business/product/item/ProductItemDao.xml";
        MybatisConfiguration configuration = new MybatisConfiguration();
        try (var input = Resources.getResourceAsStream(xml)) {
            new XMLMapperBuilder(input, configuration, xml, configuration.getSqlFragments()).parse();
        }
        // 公共分页隐藏内建子款，部门与本人同时保留
        ResolvedDataScope scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 8L, List.of(6L));
        String namespace = ProductItemDao.class.getName() + ".";
        String page = configuration.getMappedStatement(namespace + "queryPage")
                .getBoundSql(Map.of("scope", scope, "q", new ProductItemQueryDTO())).getSql();
        assertTrue(page.contains("owner_set_id IS NULL"));
        assertTrue(page.contains("p.department_id IN"));
        assertTrue(page.contains("OR p.create_by = ?"));
        // 分页图按当前页主键分组，复用范围和有效文件约束，避免一款多行。
        String covers = configuration.getMappedStatement(namespace + "pageImages")
                .getBoundSql(Map.of("scope", scope, "owners", List.of(1L, 2L))).getSql();
        assertTrue(covers.contains("p.department_id IN"));
        assertTrue(covers.contains("OR p.create_by = ?"));
        assertTrue(covers.contains("PARTITION BY d.item_id ORDER BY d.image_type"));
        assertTrue(covers.contains("WHERE rn = 1"));
        assertTrue(covers.contains("f.deleted = 0"));
        // 关系恢复必须检查预期版本并在范围不存在时拒绝
        String denied = configuration.getMappedStatement(namespace + "changeSizesDeleted")
                .getBoundSql(Map.of()).getSql();
        assertTrue(denied.contains("d.version = ?"));
        assertTrue(denied.contains("AND 1 = 0"));
    }
}
