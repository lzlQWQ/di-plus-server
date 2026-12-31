package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.business.ExtensionSqlFixture;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductSkuQueryDTO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 绑定正式规格 Mapper，验证两种页面的记录范围、筛选和候选差集。
 *
 * @author Codex
 * @since 2026/12/28
 */
class ProductSkuQueryTest {

    /** 离线注册共享片段及两份产品映射，测试不依赖业务库。 */
    private static final MybatisConfiguration CONFIG = new MybatisConfiguration();

    /** 同一账号的款号范围同时包含本人和授权部门。 */
    private static final ResolvedDataScope ITEM_SCOPE = new ResolvedDataScope(Kind.SELF_OR_DEPARTMENTS, 9L, List.of(8L));

    /** 品牌只允许本人创建，以便区分两个主体的授权。 */
    private static final ResolvedDataScope BRAND_SCOPE = new ResolvedDataScope(Kind.SELF, 9L, List.of());

    /**
     * 执行流程：加载公共片段 -> 加载款号范围 -> 解析正式规格映射。
     *
     * @throws IOException 类路径缺少所需映射时终止测试
     */
    @BeforeAll
    static void loadMappers() throws IOException {
        // 注册页面设计和反向引用所需的跨模块片段。
        ExtensionSqlFixture.register(CONFIG);
        // 按真实命名空间绑定库存引用和款号范围，防止仅测试复制的 SQL。
        for (String mapper : List.of("stock/StockLineDao", "product/item/ProductItemDao", "product/item/ProductSkuDao")) {
            // 库存片段限定成品单据引用。
            String path = "mapper/business/" + mapper + ".xml";
            // 加载测试与服务运行时共用的 XML。
            try (var input = Resources.getResourceAsStream(path)) {
                // 提前暴露片段缺失或 DTO/VO 命名冲突。
                new XMLMapperBuilder(input, CONFIG, path, CONFIG.getSqlFragments()).parse();
            }
        }
    }

    /**
     * 执行流程：按方法定位正式映射 -> 用实际 DAO 参数名绑定 -> 折叠排版空白。
     *
     * @param method 规格 DAO 的查询方法
     * @param arguments 对应的 MyBatis 参数
     * @return 已完成动态分支和占位符替换的 SQL
     */
    private static String sql(String method, Map<String, Object> arguments) {
        // 不实际连接数据库，检查解析完成的 SQL 和占位符。
        return CONFIG.getMappedStatement(ProductSkuDao.class.getName() + "." + method)
                .getBoundSql(arguments).getSql().replaceAll("\\s+", " ").trim();
    }

    /** 执行流程：比对条码详情与提交的引用条件 -> 检查列表不做逐行的改配判断。 */
    @Test
    void documentReferencesProtectTheSameSkuOnReadAndUpdate() {
        // 两个入口都要识别所有未删除的单据，作废不解除历史引用。
        var query = new ProductSkuQueryDTO();
        query.setId(90L);
        String detail = sql("queryBarcodes", Map.of("query", query, "candidates", false, "scope", ITEM_SCOPE));
        String update = sql("hasDocumentReferences", Map.of("id", 90L));
        for (String statement : List.of(detail, update)) {
            // 历史未分规格的批次不能仅因款号相同就锁定其他规格。
            assertTrue(statement.contains("sales_order_line l JOIN sales_order h ON h.id = l.order_id"));
            assertTrue(statement.contains("stock_line l JOIN stock_document h ON h.id = l.document_id"));
            assertTrue(statement.contains("cooperation_line l JOIN cooperation_document h ON h.id = l.document_id"));
            assertTrue(statement.contains("product_label_line print_line JOIN product_label print_doc ON print_doc.id = print_line.label_id"));
            assertTrue(statement.contains("print_line.sku_id = s.id AND print_doc.deleted = 0"));
            assertEquals(3, StringUtils.countMatches(statement, "l.sku_id = s.id AND l.deleted = 0 AND h.deleted = 0"));
            assertFalse(statement.contains("h.status"));
        }
        assertTrue(detail.contains("AND NOT ( EXISTS(SELECT 1 FROM sales_order_line"));
        assertTrue(detail.contains("AS combination_editable"));
        assertTrue(update.contains("FROM product_sku s WHERE s.id = ?"));
        // 分页和导出不展示组合编辑状态。
        String page = sql("queryBarcodes", Map.of("query", query, "candidates", false, "scope", ITEM_SCOPE, "page", true));
        assertFalse(page.contains("sales_order_line"));
    }

    /** 执行流程：限定同款候选 -> 检查组合唯一键和品牌范围 -> 确认未泄露价格。 */
    @Test
    void barcodeCandidatesExcludeAllAssignedCombinations() {
        // 同款内更换规格时不能混入其他款号的组合。
        ProductSkuQueryDTO query = new ProductSkuQueryDTO();
        // 使用款号主键和前导零关键字构造联合筛选。
        query.setItemId(71L);
        query.setKeyword("001%");
        // 分品牌选择必须同时满足款号与品牌的授权。
        String result = sql("queryBarcodes", Map.of("query", query, "scope", ITEM_SCOPE,
                "brandScope", BRAND_SCOPE, "candidates", true));
        // 以持久化的组合唯一键判断占用，不通过停用标志释放条码。
        assertTrue(result.contains("s.brand_scope = COALESCE(r.id, 0)"));
        assertTrue(result.contains("s.id IS NULL"));
        assertFalse(result.contains("s.disabled_flag"));
        // 款色、尺码、品牌必须有效，并保留两个独立范围。
        assertTrue(result.contains("c.disabled_flag = 0 AND z.disabled_flag = 0"));
        assertTrue(result.contains("b.disabled_flag = 0"));
        assertTrue(result.contains("b.create_by = ?"));
        assertTrue(result.contains("p.department_id IN"));
        assertTrue(result.contains("OR p.create_by = ?"));
        // 仅按款号匹配关键字，保留 SQL 绑定，条码入口不读取成本。
        assertTrue(result.contains("p.id = ? AND INSTR(p.code, ?) > 0"));
        assertFalse(result.contains("001%"));
        assertFalse(result.contains("s.cost_price"));
    }

    /** 执行流程：绑定无范围详情 -> 核对品牌裁剪 -> 核对主款拒绝和主键限定。 */
    @Test
    void missingScopesFailClosed() {
        // 即使传入已知规格主键，也必须核实范围。
        ProductSkuQueryDTO query = new ProductSkuQueryDTO();
        // 详情复用列表 SQL，不传分页对象。
        query.setId(90L);
        // 两个页面分别检查缺少品牌范围和款号范围的分支。
        for (String method : List.of("queryBarcodes", "queryPrices")) {
            // 缺失的授权条件必须分别作用于关联与主记录。
            String result = sql(method, Map.of("query", query, "candidates", false));
            // 品牌关联不可见时也不得返回品牌关系主键。
            assertTrue(result.contains("b.deleted = 0 AND 1 = 0"));
            assertTrue(result.contains("CASE WHEN b.id IS NOT NULL THEN r.id END AS item_brand_id"));
            // 独立入口只显示非内建款，主范围缺失不能查询。
            // 款号归属与款类阶段均缺失时，两道校验分别拒绝查询。
            assertTrue(result.contains("p.owner_set_id IS NULL AND 1 = 0 AND 1 = 0 AND s.id = ?"));
            assertTrue(result.endsWith("s.create_time DESC, s.id DESC"));
        }
    }

    /** 执行流程：绑定价格候选和列表 -> 对比零元与未定价边界 -> 验证日期闭区间。 */
    @Test
    void priceCandidatesAndPricedRowsAreDisjoint() {
        // 价格筛选使用单独声明的表头白名单。
        ProductSkuQueryDTO.Price query = new ProductSkuQueryDTO.Price();
        // 候选允许停用规格首次定价，仅限未审核且三价均空。
        String pending = sql("queryPrices", Map.of("query", query, "scope", ITEM_SCOPE,
                "brandScope", BRAND_SCOPE, "candidates", true));
        // 零元也应计入正式价格，不能使用大于零规则。
        assertTrue(pending.contains("s.tag_price IS NULL AND s.out_price IS NULL AND s.cost_price IS NULL AND s.price_approved_flag = 0"));
        // 生效日和失效日均允许命中，缺失边界表示该侧无限制。
        query.setEffectiveDate(LocalDate.of(2026, 12, 28));
        // 正式价格复用同一款号范围。
        String priced = sql("queryPrices", Map.of("query", query, "scope", ITEM_SCOPE,
                "brandScope", BRAND_SCOPE, "candidates", false));
        // 已审核历史行不能再次成为候选。
        assertTrue(priced.contains("s.tag_price IS NOT NULL OR s.out_price IS NOT NULL OR s.cost_price IS NOT NULL OR s.price_approved_flag = 1"));
        // 上下界各使用独立的绑定值。
        assertTrue(priced.contains("s.effective_from IS NULL OR s.effective_from <= ?"));
        assertTrue(priced.contains("s.effective_to IS NULL OR s.effective_to >= ?"));
    }

    /** 执行流程：模拟已授权的款号条件 -> 绑定价格排序 -> 检查动态值归属和条码表头隔离。 */
    @Test
    void filtersUseParentIdentityAndSeparateHeaderResources() {
        // 真实解析结果分别代表内置人员与自定义文本字段。
        PageDesignService design = mock(PageDesignService.class);
        // 服务层已先校验动态值权限，DAO 只取得授权后的过滤器。
        when(design.filters("productItem", "conditions")).thenReturn(List.of(
                new PageDesignService.Filter("person_technologistId", List.of("91"), false),
                new PageDesignService.Filter("styleHint", List.of("A%_"), true)));
        // 价格入口动态值应回溯所属款号。
        ProductSkuQueryDTO.Price query = new ProductSkuQueryDTO.Price();
        // 保留内置人员与自定义条件的交集。
        query.prepareFilters(design, "productItem", "conditions");
        // 价格表头主排序相同时需保留原有规格排序。
        PageParam.HeaderSort sort = new PageParam.HeaderSort();
        // 同一排序字段不属于条码页面。
        sort.setField("costPrice");
        sort.setAsc(true);
        query.setHeaderSort(sort);
        // 使用主键作为记录归属，表头排序不能改变筛选条件。
        String result = sql("queryPrices", Map.of("query", query, "scope", ITEM_SCOPE,
                "brandScope", BRAND_SCOPE, "candidates", false));
        // 内置人员使用实际关联列，自定义字段使用款号主键。
        assertTrue(result.contains("p.technologist_id IN"));
        assertTrue(result.contains("ev.resource_code='productItem' AND ev.record_id=p.id"));
        assertTrue(result.contains("LOCATE(?, ev.stored_value)"));
        assertTrue(result.endsWith("s.cost_price ASC, s.create_time DESC, s.id DESC"));
        // 条码入口须在执行查询前拒绝价格专属表头。
        ProductSkuQueryDTO barcode = new ProductSkuQueryDTO();
        // 复用同一排序请求验证跨入口访问被拒绝。
        barcode.setHeaderSort(sort);
        // 未登记字段不进入后续 SQL。
        assertThrows(BusinessException.class, () -> PageUtil.validateHeaders(barcode));
    }

    /** 执行流程：绑定子款号和独立审码条件，候选按完整组合排除，存量使用字面筛选。 */
    @Test
    void subItemCandidatesAndExistingBarcodeFiltersAreDistinct() {
        // 未发号候选判断唯一约束，不能通过模糊匹配排除其他子款。
        var query = new ProductSkuQueryDTO();
        query.setSubItemCode("001%_");
        String pending = sql("queryBarcodes", Map.of("query", query, "scope", ITEM_SCOPE,
                "brandScope", BRAND_SCOPE, "candidates", true));
        assertTrue(pending.contains("s.sub_item_code = COALESCE(?, '')"));
        assertFalse(pending.contains("INSTR(s.sub_item_code"));
        query.setId(9L);
        query.setOldBarcode("0001");
        query.setExternalBarcode("007");
        query.setBarcodeApprovedFlag(false);
        String existing = sql("queryBarcodes", Map.of("query", query, "scope", ITEM_SCOPE,
                "brandScope", BRAND_SCOPE, "candidates", false));
        assertTrue(existing.contains("INSTR(s.sub_item_code, ?)"));
        assertTrue(existing.contains("INSTR(s.old_barcode, ?)"));
        assertTrue(existing.contains("INSTR(s.external_barcode, ?)"));
        assertTrue(existing.contains("s.barcode_approved_flag = ?"));
        assertTrue(existing.contains("product_customer_price cp WHERE cp.sku_id = s.id AND cp.deleted = 0"));
        assertFalse(existing.contains("001%_"));
    }
}
