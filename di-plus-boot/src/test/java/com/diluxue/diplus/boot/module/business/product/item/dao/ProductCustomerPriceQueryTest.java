package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductCustomerPriceQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductCustomerPriceEntity;
import com.diluxue.diplus.base.common.domain.PageParam;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import org.mockito.Mockito;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 校验价格的实际 SQL 分支、访问范围及跨规格防护。
 *
 * @author Codex
 * @since 2026/12/28
 */
class ProductCustomerPriceQueryTest {

    /** 与正式服务共享 SQL 映射，不使用数据库连接。 */
    private static final MybatisConfiguration CONFIG = new MybatisConfiguration();

    /** 只能查看本人建档的款号。 */
    private static final ResolvedDataScope OWN = new ResolvedDataScope(Kind.SELF, 9L, List.of())
            .withProductStage(ResolvedDataScope.ProductStage.DESIGN);

    /**
     * 执行流程：绑定款号及品牌共用片段 -> 解析定价语句。
     * @throws IOException 缺失正式配置时失败
     */
    @BeforeAll
    static void load() throws IOException {
        // 先加载正式款号动态条件片段。
        String design = "mapper/system/design/PageRecordDao.xml";
        try (var input = Resources.getResourceAsStream(design)) {
            new XMLMapperBuilder(input, CONFIG, design, CONFIG.getSqlFragments()).parse();
        }
        // 无需注册并未调用的其他业务映射。
        for (String mapper : List.of("ProductItemDao", "ProductSkuDao", "ProductCustomerPriceDao")) {
            String path = "mapper/business/product/item/" + mapper + ".xml";
            try (var input = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(input, CONFIG, path, CONFIG.getSqlFragments()).parse();
            }
        }
    }

    /**
     * 执行流程：使用真实参数名解析指定查询的 SQL -> 标准化空白。
     * @param method 定价 DAO 方法
     * @param params 绑定参数
     * @return 预编译 SQL
     */
    private String sql(String method, Map<String, Object> params) {
        // 仅绑定所需查询，避免测试引入无关页面依赖。
        return CONFIG.getMappedStatement(ProductCustomerPriceDao.class.getName() + "." + method, false)
                .getBoundSql(params).getSql().replaceAll("\\s+", " ");
    }

    /** 授权筛选绑定款号主键，避免用价格主键匹配另一款的扩展值。 */
    @Test
    void filtersPublishedFieldsBySourceItem() {
        var design = Mockito.mock(PageDesignService.class);
        Mockito.when(design.filters("productItem", "raw")).thenReturn(
                List.of(new PageDesignService.Filter("ext_serial", List.of("A002"), true)));
        var query = new ProductCustomerPriceQueryDTO();
        query.setKind("tier");
        query.prepareFilters(design, "productItem", "raw");
        var statement = sql("queryPrices", Map.of("scope", OWN, "visibility", new Visibility(OWN, true, true, null), "query", query));
        assertTrue(statement.contains("ev.resource_code='productItem' AND ev.record_id=p.id AND ev.field_code=?"));
        assertTrue(statement.contains("LOCATE(?, ev.stored_value)"));
    }

    /** 执行流程：无子款号权时依次验证列表、候选、写前校验和销售取价。 */
    @Test
    void hiddenSubItemsCannotBeSelectedById() {
        // 模拟直接指定有子款的规格主键。
        var query = new ProductCustomerPriceQueryDTO();
        query.setSkuId(20L);
        query.setKind("customer");
        // 品牌在范围内，但用户无子款查看权。
        Map<String, Object> params = Map.of("scope", OWN, "visibility", new Visibility(OWN, false),
                "query", query, "active", true, "skuId", 20L, "customerId", 3L, "date", LocalDate.of(2026, 12, 28));
        for (String method : List.of("querySkus", "queryPrices", "queryQuote")) {
            // 过滤在 SQL 内发生，避免通过分页总数、审核和取价间接访问。
            var statement = sql(method, params);
            if ("queryPrices".equals(method)) assertTrue(statement.contains("cp.po IS NULL"));
            assertTrue(statement.contains("s.sub_item_code = ''"));
            assertTrue(statement.contains("p.create_by = ?"));
            assertTrue(statement.contains("p.design_flag = 1") && !statement.contains("b.design_flag"), statement);
            assertTrue(statement.contains("b.create_by = ?"));
            assertTrue(statement.contains("s.id = ?"));
        }
    }

    /** 候选与主列表共用规格表头，筛选值通过绑定参数传入；等级目标按显示名，价格按数值排序。 */
    @Test
    void filtersAndOrdersBeforePagination() {
        var query = new ProductCustomerPriceQueryDTO.Sku();
        query.setSkuId(33L);
        var filter = new PageParam.HeaderFilter();
        filter.setField("subItemCode");
        filter.setValue("示例子款");
        query.setHeaderFilters(List.of(filter));
        var sort = new PageParam.HeaderSort();
        sort.setField("brandName");
        sort.setAsc(true);
        query.setHeaderSort(sort);
        Map<String,Object> params = Map.of("scope",OWN,"visibility",new Visibility(OWN,true,true,null),"query",query,"active",true);
        String candidates = sql("querySkus",params);
        assertTrue(candidates.contains("s.id = ?") && candidates.contains("s.sub_item_code AS CHAR"));
        assertTrue(candidates.contains("ORDER BY b.name ASC, p.code") && !candidates.contains("示例子款"),candidates);
        var prices = new ProductCustomerPriceQueryDTO();
        prices.setKind("tier");
        filter.setField("priceType");
        sort.setField("price");
        prices.setHeaderFilters(List.of(filter));
        prices.setHeaderSort(sort);
        String list = sql("queryPrices",Map.of("scope",OWN,"visibility",new Visibility(OWN,true,true,null),"query",prices));
        assertTrue(list.contains("d.data_label") && list.contains("customer_price_type"));
        assertTrue(list.contains("ORDER BY cp.price ASC, cp.create_time DESC, cp.id DESC"),list);
    }

    /** 锁前锁后均核定同一写范围、PO 和子款权限；批改只允许原本未审核价格。 */
    @Test
    void batchLimitsRowsBeforeAndAfterOwnerLock() {
        var params = Map.<String, Object>of("ids", List.of(1L, 2L), "owners", List.of(3L), "scope", OWN,
                "visibility", new Visibility(OWN, false, false, null));
        for (String method : List.of("batchOwners", "lockPrices")) {
            // 真实 MyBatis 映射同时包含客户限制和原规格范围。
            var statement = sql(method, params);
            assertTrue(statement.contains("p.create_by = ?"));
            assertTrue(statement.contains("p.design_flag = 1") && !statement.contains("b.design_flag"), statement);
            assertTrue(statement.contains("cp.po IS NULL"));
            assertTrue(statement.contains("s.sub_item_code = ''"));
            assertTrue(statement.contains("cp.approved_flag = 0"));
        }
        assertTrue(sql("lockPrices", params).contains("FOR UPDATE OF cp"));
    }

    /** 执行流程：检查客户、价格类型与常规出货价的匹配优先级和生效边界。 */
    @Test
    void quoteUsesApprovedPricesInPriorityOrder() {
        // 无品牌授权不能命中分品牌规格，但有子款权限时允许具体子款。
        var quote = sql("queryQuote", Map.of("scope", OWN, "visibility", new Visibility(null, true, false, null),
                "skuId", 20L, "customerId", 3L, "date", LocalDate.of(2026, 12, 28)));
        assertFalse(quote.contains("s.sub_item_code = ''"));
        assertTrue(quote.contains("AND 1 = 0"));
        assertTrue(quote.contains("cp.approved_flag = 1"));
        assertTrue(quote.contains("cp.price_type = a.price_type"));
        assertTrue(quote.contains("cp.effective_to >= ?"));
        assertTrue(quote.contains("s.price_approved_flag = 1"));
        assertTrue(quote.contains("COALESCE(cp.price, s.out_price)"));
        assertTrue(quote.contains("ORDER BY cp.customer_id IS NULL, cp.po IS NULL"));
        assertTrue(quote.contains("cp.po IS NULL"));
        assertFalse(quote.contains("cp.po = ?"));
        // 有权且明确指定 PO 时同时保留客户通用价与等级价候选，优先命中专价。
        var specific = sql("queryQuote", Map.of("scope", OWN, "visibility", new Visibility(null, true, true, "001"),
                "skuId", 20L, "customerId", 3L, "date", LocalDate.of(2026, 12, 28)));
        assertTrue(specific.contains("cp.customer_id = a.id AND cp.po = ?"));
    }

    /** 执行流程：验证客户与等级价的重叠检查分别限定各自的目标和完整期间。 */
    @Test
    void approvalRejectsOverlapsForSameTargetOnly() {
        // 首尾日均算作重叠。
        var row = new ProductCustomerPriceEntity();
        row.setCustomerId(30L);
        row.setEffectiveFrom(LocalDate.of(2026, 12, 28));
        row.setEffectiveTo(row.getEffectiveFrom());
        var customer = sql("overlaps", Map.of("row", row));
        assertTrue(customer.contains("customer_id = ?"));
        assertTrue(customer.contains("po <=> ?"));
        assertTrue(customer.contains("effective_from <= ?"));
        assertTrue(customer.contains("effective_to >= ?"));
        // 等级价与具体客户定价可以共存。
        row.setCustomerId(null);
        row.setPriceType("A");
        var tier = sql("overlaps", Map.of("row", row));
        assertTrue(tier.contains("price_type = ?"));
        assertFalse(tier.contains("customer_id = ?"));
    }
}
