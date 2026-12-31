package com.diluxue.diplus.boot.module.business.product.item.service.impl;

import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicyService;

import com.diluxue.diplus.boot.module.business.ExtensionSqlFixture;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemDictionaries;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemCustomerDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemCustomerUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemCustomerEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemCustomerVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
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
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemFileReviewDTO;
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
import java.util.ArrayList;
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
        ReflectionTestUtils.setField(service, "pageDesign",
                org.mockito.Mockito.mock(com.diluxue.diplus.boot.module.system.design.PageDesignService.class));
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
        // 款价、款码出货价和规格实际发布价绝不可共用一个修改授权，直接核验生产 FieldAccess 注册表
        FieldAccess access = MvcConfig.fieldAccess();
        assertEquals(8, ProductItemDictionaries.DICTIONARIES.size());
        ProductItemDictionaries.DICTIONARIES.keySet().forEach(key ->
                assertTrue(access.definition("productItem", key).editable()));
        assertTrue(access.definition("productItem", "customers").editable());
        assertTrue(access.definition("productItemCustomer", "customerId").editable());
        assertTrue(access.definition("productItemCustomer", "customerItemCode").editable());
        assertTrue(access.definition("productItemCustomer", "customerItemName").editable());
        assertTrue(access.definition("productItemCustomer", "primaryFlag").editable());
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
        // ProductItemDao 的删除检查包含共享外协反向引用，独立测试也需注册该片段。
        ExtensionSqlFixture.register(configuration);
        try (var input = Resources.getResourceAsStream(xml)) {
            new XMLMapperBuilder(input, configuration, xml, configuration.getSqlFragments()).parse();
        }
        // 公共分页隐藏内建子款，部门与本人同时保留
        ResolvedDataScope scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 8L, List.of(6L))
                .withProductStage(ResolvedDataScope.ProductStage.FORMAL);
        String namespace = ProductItemDao.class.getName() + ".";
        // 销售单保存规格主键，删除款号前按规格所属款号追溯到未删除的单头和行。
        String references = configuration.getMappedStatement(namespace + "usedByOrder")
                .getBoundSql(Map.of("id", 1L)).getSql().replaceAll("\\s+", " ");
        assertTrue(references.contains("FROM product_sku s WHERE s.item_id = ?"));
        assertTrue(references.contains("sales_order_line l JOIN sales_order h ON h.id = l.order_id"
                + " WHERE l.sku_id = s.id AND l.deleted = 0 AND h.deleted = 0"));
        String page = configuration.getMappedStatement(namespace + "queryPage")
                .getBoundSql(Map.of("scope", scope, "q", new ProductItemQueryDTO(), "filters", List.of())).getSql();
        assertTrue(page.contains("owner_set_id IS NULL"));
        assertTrue(page.contains("p.design_flag = 0"));
        // 归属 ALL 同样收窄。旧构造没有款类信息，锁定和恢复都不能当作双权。
        var full = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of());
        for (String name : List.of("lockItems", "restore", "retireItem", "lockSkus")) {
            var statement = configuration.getMappedStatement(namespace + name);
            for (var stage : ResolvedDataScope.ProductStage.values()) {
                var sql = statement.getBoundSql(Map.of("scope", full.withProductStage(stage), "ids", List.of(1L))).getSql();
                switch (stage) {
                    case UNRESOLVED, NONE -> assertTrue(sql.contains("AND 1 = 0"), name);
                    case DESIGN -> assertTrue(sql.contains("p.design_flag = 1"), name);
                    case FORMAL -> assertTrue(sql.contains("p.design_flag = 0"), name);
                    case BOTH -> assertTrue(sql.contains("p.design_flag IN (0, 1)"), name);
                }
            }
        }
        assertTrue(page.contains("p.department_id IN"));
        assertTrue(page.contains("OR p.create_by = ?"));
        assertFalse(page.contains("p.volume IS"));
        for (boolean present : List.of(true, false)) {
            var query = new ProductItemQueryDTO();
            query.setHasVolume(present);
            String filtered = configuration.getMappedStatement(namespace + "queryPage")
                    .getBoundSql(Map.of("scope", scope, "q", query, "filters", List.of())).getSql().replaceAll("\\s+", " ");
            assertTrue(filtered.contains(present ? "p.volume IS NOT NULL" : "p.volume IS NULL"));
        }
        // 套装组成和对照的动态条件必须命中有权子款，同一父款的其他行不能替代来源检查。
        for (String section : List.of("parts","mappings")) {
            var filter = new PageDesignService.Filter("ext_12",List.of("A"),true,List.of(),section);
            var constrained = configuration.getMappedStatement(namespace + "queryPage")
                    .getBoundSql(Map.of("scope",scope,"q",new ProductItemQueryDTO(),"filters",List.of(filter))).getSql();
            assertTrue(constrained.contains("child.department_id IN"));
            assertTrue(constrained.contains("OR child.create_by=?"));
            assertTrue(constrained.contains("parts".equals(section) ? "sp.id=ev.row_id" : "sm.id=ev.row_id"));
        }
        var images = configuration.getMappedStatement(namespace+"imageAccess")
                .getBoundSql(Map.of("scope",scope,"images",true,"parts",true,"colors",false,"attachments",true,"fileKey","demo.png")).getSql();
        assertTrue(images.contains("product_item_attachment"));
        assertTrue(images.contains("owner.design_flag = 0"));
        assertTrue(images.indexOf("p.design_flag = 0") > images.indexOf("LEFT JOIN product_item p"));
        // 读取正式行审核 SQL，验证款图/附件的身份键、版本、数据范围和撤审清空分支各自独立。
        for (boolean image : List.of(true, false)) {
            var relation = new ProductItemFileReviewDTO.FileReviewRow(image ? 11L : null, 31L, 2);
            var review = configuration.getMappedStatement(namespace + "changeFileReviews")
                    .getBoundSql(Map.of("scope", scope, "images", image, "rows", List.of(relation), "item", new ProductItemEntity(),
                            "approve", true, "whole", false, "actor", 8L, "time", "2026-12-31 09:00:00")).getSql();
            assertTrue(review.contains(image ? "product_item_image" : "product_item_attachment"));
            assertTrue(review.contains(image ? "(d.id,d.file_id,d.version)" : "(d.file_id,d.version)"));
            assertTrue(review.contains(image ? "p.images_approved_flag=?" : "p.attachments_approved_flag=?"));
            assertTrue(review.contains("d.item_id=?") && review.contains("d.deleted=0") && review.contains("p.version=?"));
            assertTrue(review.contains("d.approved_flag != ?") && review.contains("p.department_id IN"));
            assertTrue(review.contains("d.approved_by=?") && review.contains("d.approved_time=?"));
            var undo = configuration.getMappedStatement(namespace + "changeFileReviews")
                    .getBoundSql(Map.of("scope", scope, "images", image, "rows", List.of(relation), "item", new ProductItemEntity(),
                            "approve", false, "whole", true, "actor", 8L, "time", "2026-12-31 09:00:00")).getSql();
            assertTrue(undo.contains("d.approved_by=NULL") && undo.contains("d.approved_time=NULL"));
            assertFalse(undo.contains("d.approved_flag != ?"));
        }
        var retired = configuration.getMappedStatement(namespace + "retireAttachments")
                .getBoundSql(Map.of("scope", scope, "itemId", 7L, "ids", List.of(31L))).getSql();
        assertTrue(retired.contains("a.approved_flag=0") && retired.contains("a.file_id IN") && retired.contains("p.department_id IN"));
        var sources = configuration.getMappedStatement(namespace + "materialSources")
                .getBoundSql(Map.of("ids", List.of(3L, 4L), "scope", scope, "accessory", true, "active", true, "lock", true)).getSql();
        assertTrue(sources.contains("p.department_id IN") && sources.contains("p.disabled_flag=0") && sources.contains("FOR UPDATE"));
        var partVersions = configuration.getMappedStatement(namespace + "partRevisions")
                .getBoundSql(Map.of("id", 1L, "scope", scope)).getSql();
        assertFalse(sources.contains("design_flag"), sources);
        assertTrue(partVersions.contains("child.design_flag = 0") && partVersions.contains("p.design_flag = 0"));
        assertTrue(partVersions.contains("child.department_id IN") && partVersions.contains("child.version"));
        assertTrue(images.contains("owner.department_id IN"));
        assertTrue(images.contains("p.department_id IN"));
        assertTrue(images.contains("c.garment_file_id"));
        assertTrue(images.contains("c.image_file_id"));
        assertTrue(images.contains("r.readable = 1 AND r.deleted = 0"));
        var revisions = configuration.getMappedStatement(namespace+"mappingRevisions")
                .getBoundSql(Map.of("scope",scope,"id",1L)).getSql();
        assertTrue(revisions.contains("SELECT m.id, m.version FROM product_set_sku"));
        assertTrue(revisions.contains("child.department_id IN"));
        assertTrue(revisions.contains("child.design_flag = 0") && revisions.contains("p.design_flag = 0"));
        assertFalse(revisions.contains("child_sku_id"));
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
        // 客户筛选必须校验客户关系和客户主档均未逻辑删除
        ProductItemQueryDTO customerQuery = new ProductItemQueryDTO();
        customerQuery.setCustomerId(88L);
        String customerFilteredPage = configuration.getMappedStatement(namespace + "queryPage")
                .getBoundSql(Map.of("scope", scope, "q", customerQuery, "filters", List.of())).getSql();
        assertTrue(customerFilteredPage.contains("product_item_customer"));
        assertTrue(customerFilteredPage.contains("c.deleted = 0"));
        assertTrue(customerFilteredPage.contains("ca.deleted = 0"));
        // 客户关系软删/恢复与条件更新均须限定 item_id、行版本和款号范围
        String customerUpdateSql = configuration.getMappedStatement(namespace + "updateCustomerRow")
                .getBoundSql(Map.of("scope", scope, "row", new ProductItemCustomerEntity())).getSql();
        assertTrue(customerUpdateSql.contains("d.item_id = ?"));
        assertTrue(customerUpdateSql.contains("d.version = ?"));
        assertTrue(customerUpdateSql.contains("d.deleted = 0"));
        String customerDeleteDenied = configuration.getMappedStatement(namespace + "changeCustomersDeleted")
                .getBoundSql(Map.of()).getSql();
        assertTrue(customerDeleteDenied.contains("d.primary_flag = 0"));
        assertTrue(customerDeleteDenied.contains("d.version = ?"));
        assertTrue(customerDeleteDenied.contains("AND 1 = 0"));
    }

    /** 嵌套客户行提交标记：区分省略、显式 null 清空与伪造 submittedFields。 */
    @Test
    void distinguishesOmittedAndClearedCustomerFields() throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        ProductItemCustomerUpdateDTO empty = mapper.readValue("{}", ProductItemCustomerUpdateDTO.class);
        assertTrue(empty.getSubmittedFields().isEmpty());
        ProductItemCustomerUpdateDTO cleared = mapper.readValue(
                "{\"customerItemCode\":null,\"customerItemName\":null,\"primaryFlag\":false}",
                ProductItemCustomerUpdateDTO.class);
        assertTrue(cleared.getSubmittedFields().contains("customerItemCode"));
        assertTrue(cleared.getSubmittedFields().contains("customerItemName"));
        assertTrue(cleared.getSubmittedFields().contains("primaryFlag"));
        assertFalse(cleared.getSubmittedFields().contains("customerId"));
        // 客户端伪造 submittedFields 不生效
        ProductItemCustomerUpdateDTO forged = mapper.readValue(
                "{\"submittedFields\":[\"customerId\",\"primaryFlag\"]}",
                ProductItemCustomerUpdateDTO.class);
        assertTrue(forged.getSubmittedFields().isEmpty());
    }

    /** 四步法零冲突写入：覆盖主从互换、旧主删后重选历史行、全新新增主客户、全部清空与并发切主冲突。 */
    @Test
    void syncCustomersFourStepPrimarySwapRestoreClearAndConflict() {
        ResolvedDataScope scope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
        ProductItemDao dao = mock(ProductItemDao.class);
        ProductItemCustomerDao customerDao = mock(ProductItemCustomerDao.class);
        CustomerArchiveService customerArchives = mock(CustomerArchiveService.class);
        FieldAccess access = mock(FieldAccess.class);
        DataScopeResolver resolver = mock(DataScopeResolver.class);
        ProductItemServiceImpl service = mock(ProductItemServiceImpl.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ReflectionTestUtils.setField(service, "customerDao", customerDao);
        ReflectionTestUtils.setField(service, "itemPolicy", mock(ProductItemPolicyService.class));
        ReflectionTestUtils.setField(service, "customerArchives", customerArchives);
        ReflectionTestUtils.setField(service, "pageDesign",
                org.mockito.Mockito.mock(com.diluxue.diplus.boot.module.system.design.PageDesignService.class));
        ReflectionTestUtils.setField(service, "fields", access);
        ReflectionTestUtils.setField(service, "resolver", resolver);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        when(access.canEdit("productItemCustomer", "customerId")).thenReturn(true);
        when(access.canEdit("productItemCustomer", "customerItemCode")).thenReturn(true);
        when(access.canEdit("productItemCustomer", "customerItemName")).thenReturn(true);
        when(access.canEdit("productItemCustomer", "primaryFlag")).thenReturn(true);
        UserPermission permission = new UserPermission();
        permission.setPermissionList(List.of(CustomerStatusEnum.PERM_QUERY));
        RequestUtil.setRequestUser(requestUser(1L, false));
        RequestUtil.setPermissionSource(() -> permission);
        try {
            ProductItemEntity item = new ProductItemEntity();
            item.setId(7L);

            // 1. 主从互换：旧主 A(v1) 必须先降为 primary_flag=0，再将从行 B(v2) 升为 primary_flag=1
            ProductItemCustomerEntity rowA = new ProductItemCustomerEntity();
            rowA.setId(10L);
            rowA.setItemId(7L);
            rowA.setCustomerId(101L);
            rowA.setCustomerItemCode("C-A");
            rowA.setPrimaryFlag(true);
            rowA.setVersion(1);
            rowA.setDeleted(false);
            ProductItemCustomerEntity rowB = new ProductItemCustomerEntity();
            rowB.setId(11L);
            rowB.setItemId(7L);
            rowB.setCustomerId(102L);
            rowB.setCustomerItemCode("C-B");
            rowB.setPrimaryFlag(false);
            rowB.setVersion(2);
            rowB.setDeleted(false);
            when(dao.readCustomers(7L, false, scope)).thenReturn(List.of(rowA, rowB));
            when(dao.readCustomers(7L, true, scope)).thenReturn(List.of());
            when(customerArchives.lockByIds(any())).thenReturn(List.of(enabledCustomer(101L), enabledCustomer(102L)));
            when(dao.updateCustomerRow(any(), eq(scope))).thenReturn(1);

            ProductItemCustomerUpdateDTO dtoA = new ProductItemCustomerUpdateDTO();
            dtoA.setId(10L);
            dtoA.setVersion(1);
            dtoA.setPrimaryFlag(false);
            ProductItemCustomerUpdateDTO dtoB = new ProductItemCustomerUpdateDTO();
            dtoB.setId(11L);
            dtoB.setVersion(2);
            dtoB.setPrimaryFlag(true);

            Boolean swapped = ReflectionTestUtils.invokeMethod(service, "syncCustomers", item, List.of(dtoA, dtoB));
            assertTrue(swapped);
            ArgumentCaptor<ProductItemCustomerEntity> swapCaptor = ArgumentCaptor.forClass(ProductItemCustomerEntity.class);
            verify(dao, times(2)).updateCustomerRow(swapCaptor.capture(), eq(scope));
            List<ProductItemCustomerEntity> swapUpdates = swapCaptor.getAllValues();
            assertEquals(10L, swapUpdates.get(0).getId());
            assertFalse(swapUpdates.get(0).getPrimaryFlag());
            assertEquals(1, swapUpdates.get(0).getVersion());
            assertEquals(11L, swapUpdates.get(1).getId());
            assertTrue(swapUpdates.get(1).getPrimaryFlag());
            assertEquals(2, swapUpdates.get(1).getVersion());

            // 2. 旧主删后重选历史软删客户为新主 + 首次新增行先以 primary_flag=0 插入再升主
            reset(dao, customerDao, customerArchives);
            ProductItemCustomerEntity oldPrimary = new ProductItemCustomerEntity();
            oldPrimary.setId(20L);
            oldPrimary.setItemId(7L);
            oldPrimary.setCustomerId(201L);
            oldPrimary.setPrimaryFlag(true);
            oldPrimary.setVersion(3);
            oldPrimary.setDeleted(false);
            ProductItemCustomerEntity historic = new ProductItemCustomerEntity();
            historic.setId(21L);
            historic.setItemId(7L);
            historic.setCustomerId(202L);
            historic.setPrimaryFlag(false);
            historic.setVersion(5);
            historic.setDeleted(true);
            List<String> stepTrace = new ArrayList<>();
            when(dao.readCustomers(7L, false, scope)).thenReturn(List.of(oldPrimary));
            when(dao.readCustomers(7L, true, scope)).thenReturn(List.of(historic));
            when(customerArchives.lockByIds(any())).thenReturn(List.of(enabledCustomer(202L), enabledCustomer(203L)));
            when(dao.updateCustomerRow(any(), eq(scope))).thenAnswer(inv -> {
                ProductItemCustomerEntity r = inv.getArgument(0);
                stepTrace.add("update:" + r.getId() + ":p=" + r.getPrimaryFlag() + ":v=" + r.getVersion() + ":code=" + r.getCustomerItemCode());
                return 1;
            });
            when(dao.changeCustomersDeleted(any(), anyBoolean(), eq(scope))).thenAnswer(inv -> {
                ProductItemCustomerEntity r = inv.getArgument(0);
                boolean del = inv.getArgument(1);
                stepTrace.add("del(" + del + "):" + r.getId() + ":v=" + r.getVersion());
                return 1;
            });
            when(customerDao.insert(any(ProductItemCustomerEntity.class))).thenAnswer(inv -> {
                ProductItemCustomerEntity inserted = inv.getArgument(0);
                stepTrace.add("insert:c=" + inserted.getCustomerId() + ":p=" + inserted.getPrimaryFlag() + ":v=" + inserted.getVersion());
                inserted.setId(22L);
                return 1;
            });

            ProductItemCustomerUpdateDTO restoreDto = new ProductItemCustomerUpdateDTO();
            restoreDto.setCustomerId(202L);
            restoreDto.setCustomerItemCode("HIST-1");
            restoreDto.setPrimaryFlag(false);
            ProductItemCustomerUpdateDTO newPrimaryDto = new ProductItemCustomerUpdateDTO();
            newPrimaryDto.setCustomerId(203L);
            newPrimaryDto.setCustomerItemCode("NEW-1");
            newPrimaryDto.setPrimaryFlag(true);

            Boolean restoredAndAdded = ReflectionTestUtils.invokeMethod(
                    service, "syncCustomers", item, List.of(restoreDto, newPrimaryDto));
            assertTrue(restoredAndAdded);
            // 精确验证四步法调用瞬间的顺序与版本号（步骤一降旧主 -> 步骤二软删旧主 -> 步骤三恢复历史行并以 primary_flag=0 插入新行 -> 步骤四升新主）
            assertEquals(List.of(
                    "update:20:p=false:v=3:code=null",
                    "del(true):20:v=4",
                    "del(false):21:v=5",
                    "update:21:p=false:v=6:code=HIST-1",
                    "insert:c=203:p=false:v=0",
                    "update:22:p=true:v=0:code=NEW-1"
            ), stepTrace);

            // 3. 全部清空（[]）：先降旧主再软删
            reset(dao, customerDao, customerArchives);
            ProductItemCustomerEntity toClear = new ProductItemCustomerEntity();
            toClear.setId(30L);
            toClear.setItemId(7L);
            toClear.setCustomerId(301L);
            toClear.setPrimaryFlag(true);
            toClear.setVersion(1);
            toClear.setDeleted(false);
            List<String> clearTrace = new ArrayList<>();
            when(dao.readCustomers(7L, false, scope)).thenReturn(List.of(toClear));
            when(dao.readCustomers(7L, true, scope)).thenReturn(List.of());
            when(dao.updateCustomerRow(any(), eq(scope))).thenAnswer(inv -> {
                ProductItemCustomerEntity r = inv.getArgument(0);
                clearTrace.add("update:" + r.getId() + ":p=" + r.getPrimaryFlag() + ":v=" + r.getVersion());
                return 1;
            });
            when(dao.changeCustomersDeleted(any(), eq(true), eq(scope))).thenAnswer(inv -> {
                ProductItemCustomerEntity r = inv.getArgument(0);
                clearTrace.add("del(true):" + r.getId() + ":v=" + r.getVersion());
                return 1;
            });

            Boolean cleared = ReflectionTestUtils.invokeMethod(service, "syncCustomers", item, List.of());
            assertTrue(cleared);
            assertEquals(List.of(
                    "update:30:p=false:v=1",
                    "del(true):30:v=2"
            ), clearTrace);

            // 4. 并发切主冲突：行版本不匹配或条件更新影响行数为 0 抛出 AUTHORIZATION_CONFLICT
            reset(dao, customerDao, customerArchives);
            ProductItemCustomerEntity staleRow = new ProductItemCustomerEntity();
            staleRow.setId(40L);
            staleRow.setItemId(7L);
            staleRow.setCustomerId(401L);
            staleRow.setPrimaryFlag(true);
            staleRow.setVersion(5);
            staleRow.setDeleted(false);
            when(dao.readCustomers(7L, false, scope)).thenReturn(List.of(staleRow));
            when(dao.readCustomers(7L, true, scope)).thenReturn(List.of());

            ProductItemCustomerUpdateDTO staleDto = new ProductItemCustomerUpdateDTO();
            staleDto.setId(40L);
            staleDto.setVersion(4);
            staleDto.setCustomerItemCode("CONFLICT");
            BusinessException versionConflict = assertThrows(BusinessException.class,
                    () -> ReflectionTestUtils.invokeMethod(service, "syncCustomers", item, List.of(staleDto)));
            assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, versionConflict.getErrorCode());
        } finally {
            RequestUtil.remove();
        }
    }

    /**
     * 已有关系行版本强校验：缺失 version 或过期 version 均按并发冲突拒绝，新增与历史软删恢复行不要求客户端传版本。
     *
     * <p>执行流程：步骤一 -> 校验已有行省略 version 抛出 AUTHORIZATION_CONFLICT 且无写入 ->
     * 步骤二 -> 校验已有行过期 version 抛出 AUTHORIZATION_CONFLICT 且无写入 ->
     * 步骤三 -> 校验新增行省略 version 正常插入并升主 ->
     * 步骤四 -> 校验历史软删恢复行省略 version 按历史版本恢复并升主。</p>
     */
    @Test
    void existingCustomerRowRequiresNonNullMatchingVersion() {
        // 构造款号全量范围与协作依赖 mock
        ResolvedDataScope scope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
        ProductItemDao dao = mock(ProductItemDao.class);
        ProductItemCustomerDao customerDao = mock(ProductItemCustomerDao.class);
        CustomerArchiveService customerArchives = mock(CustomerArchiveService.class);
        FieldAccess access = mock(FieldAccess.class);
        DataScopeResolver resolver = mock(DataScopeResolver.class);
        ProductItemServiceImpl service = mock(ProductItemServiceImpl.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ReflectionTestUtils.setField(service, "customerDao", customerDao);
        ReflectionTestUtils.setField(service, "itemPolicy", mock(ProductItemPolicyService.class));
        ReflectionTestUtils.setField(service, "customerArchives", customerArchives);
        ReflectionTestUtils.setField(service, "pageDesign",
                org.mockito.Mockito.mock(com.diluxue.diplus.boot.module.system.design.PageDesignService.class));
        ReflectionTestUtils.setField(service, "fields", access);
        ReflectionTestUtils.setField(service, "resolver", resolver);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        when(access.canEdit("productItemCustomer", "customerId")).thenReturn(true);
        when(access.canEdit("productItemCustomer", "customerItemCode")).thenReturn(true);
        when(access.canEdit("productItemCustomer", "customerItemName")).thenReturn(true);
        when(access.canEdit("productItemCustomer", "primaryFlag")).thenReturn(true);
        UserPermission permission = new UserPermission();
        permission.setPermissionList(List.of(CustomerStatusEnum.PERM_QUERY));
        RequestUtil.setRequestUser(requestUser(1L, false));
        RequestUtil.setPermissionSource(() -> permission);
        try {
            // 构造所属款号主档
            ProductItemEntity item = new ProductItemEntity();
            item.setId(7L);

            // 1. 已有关系行缺失 version（version == null）必须拒绝，且不得产生任何写入或客户加锁
            ProductItemCustomerEntity existingMissing = new ProductItemCustomerEntity();
            existingMissing.setId(100L);
            existingMissing.setItemId(7L);
            existingMissing.setCustomerId(501L);
            existingMissing.setCustomerItemCode("OLD-A");
            existingMissing.setPrimaryFlag(true);
            existingMissing.setVersion(2);
            existingMissing.setDeleted(false);
            when(dao.readCustomers(7L, false, scope)).thenReturn(List.of(existingMissing));
            when(dao.readCustomers(7L, true, scope)).thenReturn(List.of());

            ProductItemCustomerUpdateDTO missingVersionDto = new ProductItemCustomerUpdateDTO();
            missingVersionDto.setId(100L);
            missingVersionDto.setCustomerItemCode("NEW-A");
            BusinessException missingVersionError = assertThrows(BusinessException.class,
                    () -> ReflectionTestUtils.invokeMethod(service, "syncCustomers", item, List.of(missingVersionDto)));
            assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, missingVersionError.getErrorCode());
            verify(dao, never()).updateCustomerRow(any(), eq(scope));
            verify(dao, never()).changeCustomersDeleted(any(), anyBoolean(), eq(scope));
            verifyNoInteractions(customerDao, customerArchives);

            // 2. 已有关系行传入过期 version 必须拒绝，且不得产生任何写入或客户加锁
            reset(dao, customerDao, customerArchives);
            ProductItemCustomerEntity existingStale = new ProductItemCustomerEntity();
            existingStale.setId(101L);
            existingStale.setItemId(7L);
            existingStale.setCustomerId(502L);
            existingStale.setCustomerItemCode("OLD-B");
            existingStale.setPrimaryFlag(true);
            existingStale.setVersion(4);
            existingStale.setDeleted(false);
            when(dao.readCustomers(7L, false, scope)).thenReturn(List.of(existingStale));
            when(dao.readCustomers(7L, true, scope)).thenReturn(List.of());

            ProductItemCustomerUpdateDTO staleVersionDto = new ProductItemCustomerUpdateDTO();
            staleVersionDto.setId(101L);
            staleVersionDto.setVersion(3);
            staleVersionDto.setCustomerItemCode("STALE-B");
            BusinessException staleVersionError = assertThrows(BusinessException.class,
                    () -> ReflectionTestUtils.invokeMethod(service, "syncCustomers", item, List.of(staleVersionDto)));
            assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, staleVersionError.getErrorCode());
            verify(dao, never()).updateCustomerRow(any(), eq(scope));
            verify(dao, never()).changeCustomersDeleted(any(), anyBoolean(), eq(scope));
            verifyNoInteractions(customerDao, customerArchives);

            // 3. 新增行（id == null）不传 version 正常成功（先以 primary_flag=false 插入再升主）
            reset(dao, customerDao, customerArchives);
            List<String> addTrace = new ArrayList<>();
            when(dao.readCustomers(7L, false, scope)).thenReturn(List.of());
            when(dao.readCustomers(7L, true, scope)).thenReturn(List.of());
            when(customerArchives.lockByIds(any())).thenReturn(List.of(enabledCustomer(503L)));
            when(customerDao.insert(any(ProductItemCustomerEntity.class))).thenAnswer(inv -> {
                ProductItemCustomerEntity inserted = inv.getArgument(0);
                addTrace.add("insert:c=" + inserted.getCustomerId() + ":p=" + inserted.getPrimaryFlag() + ":v=" + inserted.getVersion());
                inserted.setId(102L);
                return 1;
            });
            when(dao.updateCustomerRow(any(), eq(scope))).thenAnswer(inv -> {
                ProductItemCustomerEntity row = inv.getArgument(0);
                addTrace.add("update:" + row.getId() + ":p=" + row.getPrimaryFlag() + ":v=" + row.getVersion());
                return 1;
            });

            ProductItemCustomerUpdateDTO newRowWithoutVersion = new ProductItemCustomerUpdateDTO();
            newRowWithoutVersion.setCustomerId(503L);
            newRowWithoutVersion.setCustomerItemCode("ADD-C");
            newRowWithoutVersion.setPrimaryFlag(true);
            Boolean added = ReflectionTestUtils.invokeMethod(service, "syncCustomers", item, List.of(newRowWithoutVersion));
            assertTrue(added);
            assertEquals(List.of(
                    "insert:c=503:p=false:v=0",
                    "update:102:p=true:v=0"
            ), addTrace);

            // 4. 历史软删恢复行（id == null）不传 version 正常按库内历史版本恢复并升主
            reset(dao, customerDao, customerArchives);
            ProductItemCustomerEntity deletedHistoric = new ProductItemCustomerEntity();
            deletedHistoric.setId(103L);
            deletedHistoric.setItemId(7L);
            deletedHistoric.setCustomerId(504L);
            deletedHistoric.setCustomerItemCode("OLD-HIST");
            deletedHistoric.setPrimaryFlag(false);
            deletedHistoric.setVersion(6);
            deletedHistoric.setDeleted(true);
            List<String> restoreTrace = new ArrayList<>();
            when(dao.readCustomers(7L, false, scope)).thenReturn(List.of());
            when(dao.readCustomers(7L, true, scope)).thenReturn(List.of(deletedHistoric));
            when(customerArchives.lockByIds(any())).thenReturn(List.of(enabledCustomer(504L)));
            when(dao.changeCustomersDeleted(any(), eq(false), eq(scope))).thenAnswer(inv -> {
                ProductItemCustomerEntity row = inv.getArgument(0);
                restoreTrace.add("restore:" + row.getId() + ":v=" + row.getVersion());
                return 1;
            });
            when(dao.updateCustomerRow(any(), eq(scope))).thenAnswer(inv -> {
                ProductItemCustomerEntity row = inv.getArgument(0);
                restoreTrace.add("update:" + row.getId() + ":p=" + row.getPrimaryFlag() + ":v=" + row.getVersion() + ":code=" + row.getCustomerItemCode());
                return 1;
            });

            ProductItemCustomerUpdateDTO restoreWithoutVersion = new ProductItemCustomerUpdateDTO();
            restoreWithoutVersion.setCustomerId(504L);
            restoreWithoutVersion.setCustomerItemCode("RESTORED-D");
            restoreWithoutVersion.setPrimaryFlag(true);
            Boolean restored = ReflectionTestUtils.invokeMethod(service, "syncCustomers", item, List.of(restoreWithoutVersion));
            assertTrue(restored);
            assertEquals(List.of(
                    "restore:103:v=6",
                    "update:103:p=false:v=7:code=RESTORED-D",
                    "update:103:p=true:v=8:code=RESTORED-D"
            ), restoreTrace);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 构造测试用请求身份。 */
    private static RequestUser requestUser(long userId, boolean administrator) {
        return new RequestUser() {
            @Override
            public Long getId() {
                return userId;
            }

            @Override
            public String getUserName() {
                return "tester";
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
                return "junit";
            }

            @Override
            public Boolean getAdministratorFlag() {
                return administrator;
            }
        };
    }

    /** 构造启用态客户测试样本。 */
    private static CustomerArchiveEntity enabledCustomer(Long id) {
        CustomerArchiveEntity customer = new CustomerArchiveEntity();
        customer.setId(id);
        customer.setStatus(CustomerStatusEnum.ENABLED.getValue());
        return customer;
    }
}
