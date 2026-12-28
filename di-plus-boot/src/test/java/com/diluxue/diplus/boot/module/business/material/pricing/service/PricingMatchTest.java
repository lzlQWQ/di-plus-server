package com.diluxue.diplus.boot.module.business.material.pricing.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.pricing.dao.MaterialPricingDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.*;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingExcelVO;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingVO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderRules;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import jakarta.validation.Validation;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证授权字段、阶梯边界、单据变更及计划用量，不依赖共享库。
 * @author Codex
 * @since 2026/12/28
 */
class PricingMatchTest {
    private static final LocalDate DAY = LocalDate.of(2026, 1, 1);

    /** 价格档草稿与新增分开授权，历史数量不可编辑。 */
    @Test
    void catalog() {
        var fields = new FieldAccess(MaterialPricingVO.class, MaterialPricingVO.Create.class,
                MaterialPricingAddDTO.class, MaterialPricingUpdateDTO.class, MaterialPricingExcelVO.class);
        assertNotNull(fields.definition("materialPricingCreate", "price"));
        assertNotNull(fields.definition("materialPricing", "lossRate"));
        assertFalse(fields.definition("materialPricing", "quantity").editable());
    }

    /** 导出允许省略分页参数，但无效来源和超长筛选仍要拒绝。 */
    @Test
    void exportValidatesFiltersWithoutPagination() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var query = new MaterialPricingQueryDTO();
            assertTrue(validator.validate(query, PageParam.Filter.class).isEmpty());
            assertFalse(validator.validate(query).isEmpty());
            query.setSupplierId(0L);
            query.setExtensionFilter("x".repeat(6001));
            assertEquals(2, validator.validate(query, PageParam.Filter.class).size());
        }
    }

    /** 确保本人及部门条件参与历史价查询，不能放在 LIMIT 后由网页二次过滤。 */
    @Test
    void historyIsScopedBeforeLimit() throws Exception {
        var config = new Configuration();
        for (String name : List.of("MaterialItemDao", "MaterialPricingDao")) {
            String path = "mapper/business/material/" + name + ".xml";
            try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
                assertNotNull(stream);
                new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
            }
        }
        // 仅解析本用例依赖的历史价映射，不展开物料删除保护引用的所有业务模块。
        var statement = config.getMappedStatement(MaterialPricingDao.class.getName() + ".history", false);
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 2L, List.of(5L));
        var sql = statement.getBoundSql(Map.of("input", request("5"), "scope", scope,
                "kind", "FABRIC_PURCHASE")).getSql();
        assertTrue(sql.contains("t.create_by = ? OR"));
        assertTrue(sql.contains("t.department_id IN"));
        assertTrue(sql.contains("d.price IS NOT NULL"));
        assertTrue(sql.contains("t.currency_id <=> ?"));
        assertTrue(sql.indexOf("t.department_id IN") < sql.indexOf("LIMIT 30"));
    }

    /** 同单位同币种，规格和色号允许通用。 */
    private MaterialPricingEntity tier(String min, String price) {
        var row = new MaterialPricingEntity();
        row.setMaterialId(1L);
        row.setSupplierId(2L);
        row.setUnitName("米");
        row.setValidFrom(DAY);
        row.setStatus("APPROVED");
        row.setPrice(new BigDecimal(price));
        row.setMinQty(new BigDecimal(min));
        MaterialPricingService.normalize(row);
        return row;
    }

    /** 实际采购同规格查询。 */
    private MaterialPricingMatchDTO request(String count) {
        var input = new MaterialPricingMatchDTO();
        input.setMaterialId(1L);
        input.setSupplierId(2L);
        input.setUnitName("米");
        input.setSpec("150cm");
        input.setColorCode("DEMO-02");
        input.setDate(DAY);
        input.setQuantity(new BigDecimal(count));
        return input;
    }

    /** 阶梯下限、零价、生效和截止日均包含边界，未审及停用不得命中。 */
    @Test
    void boundaries() {
        var flat = tier("0", "22");
        var bulk = tier("20", "0");
        bulk.setValidTo(DAY);
        var rules = List.of(bulk, flat);
        assertSame(flat, PricingMatch.choose(rules, request("19.99999999")));
        assertSame(bulk, PricingMatch.choose(rules, request("20")));
        var input = request("20.00000001");
        assertSame(bulk, PricingMatch.choose(rules, input));
        input.setDate(DAY.plusDays(1));
        assertSame(flat, PricingMatch.choose(rules, input));
        input.setDate(DAY.minusDays(1));
        assertNull(PricingMatch.choose(rules, input));
        input.setDate(DAY);
        bulk.setStatus("DISABLED");
        flat.setStatus("DRAFT");
        assertNull(PricingMatch.choose(rules, input));
    }

    /** 单位、币种和供应商不可跨档；同条件使用开单日已生效的新档，精确色号优于通用价。 */
    @Test
    void exactAndGeneric() {
        var generic = tier("20", "20");
        var exact = tier("0", "21");
        exact.setSpec("150cm");
        exact.setColorCode("DEMO-02");
        var revised = tier("0", "19");
        revised.setSpec("150cm");
        revised.setColorCode("DEMO-02");
        revised.setValidFrom(DAY.plusDays(1));
        var rules = List.of(generic, revised, exact);
        var input = request("20");
        assertSame(exact, PricingMatch.choose(rules, input));
        input.setDate(DAY.plusDays(1));
        assertSame(revised, PricingMatch.choose(rules, input));
        input.setColorCode("其他");
        assertSame(generic, PricingMatch.choose(rules, input));
        input.setUnitName("码");
        assertNull(PricingMatch.choose(rules, input));
        input.setUnitName("米");
        input.setCurrencyId(3L);
        assertNull(PricingMatch.choose(rules, input));
        input.setCurrencyId(null);
        input.setSupplierId(4L);
        assertNull(PricingMatch.choose(rules, input));
    }

    /** 试算价相等不要求调价，已有单价不因新档生效被迫调价。 */
    @Test
    void manualOverride() {
        var previous = new OrderLineEntity();
        previous.setPrice(new BigDecimal("22.00000000"));
        var line = new OrderLineEntity();
        var chosen = tier("0", "20.00");
        assertFalse(PricingMatch.manual(null, line, chosen));
        line.setPrice(new BigDecimal("22"));
        assertTrue(PricingMatch.manual(null, line, chosen));
        assertFalse(PricingMatch.manual(previous, line, chosen));
        line.setPrice(BigDecimal.valueOf(20));
        assertTrue(PricingMatch.manual(previous, line, chosen));
        assertFalse(PricingMatch.manual(null, line, chosen));
        line.setPrice(null);
        assertTrue(PricingMatch.manual(previous, line, null));
    }

    /** 修改权限不能替代调价，调价也不能替代单价字段权限。 */
    @Test
    void existingPriceNeedsBothPermissions() {
        var fields = mock(FieldAccess.class);
        var matcher = new PricingMatch(mock(MaterialPricingDao.class), fields, null, null, null);
        var old = new OrderLineEntity();
        old.setId(9L);
        old.setPrice(BigDecimal.ONE);
        var line = new OrderLineEntity();
        line.setId(9L);
        line.setPrice(BigDecimal.TEN);
        var header = new TradeOrderEntity();
        var rights = mock(UserPermission.class);
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(rights.getPermissionList()).thenReturn(List.of("material:pricing:query"));
            when(fields.canView("fabricPurchaseLine", "price")).thenReturn(true);
            when(fields.canEdit("fabricPurchaseLine", "price")).thenReturn(true);
            assertThrows(BusinessException.class, () -> matcher.purchase(header, List.of(line), List.of(old)));
            when(rights.getPermissionList()).thenReturn(List.of("material:pricing:adjust"));
            assertEquals(1, matcher.purchase(header, List.of(line), List.of(old)));
            when(fields.canEdit("fabricPurchaseLine", "price")).thenReturn(false);
            assertThrows(BusinessException.class, () -> matcher.purchase(header, List.of(line), List.of(old)));
            line.setPrice(BigDecimal.ONE);
            assertEquals(0, matcher.purchase(header, List.of(line), List.of(old)));
        }
    }

    /** 未指定单价时复用适用规则，并发停用后拒绝沿用已经失效的匹配结果。 */
    @Test
    void concurrentDisablePreventsStaleMatch() {
        var fields = mock(FieldAccess.class);
        var dao = mock(MaterialPricingDao.class);
        var service = mock(MaterialPricingService.class);
        var matcher = new PricingMatch(dao, fields, service, null, null);
        var header = new TradeOrderEntity();
        header.setPartyId(2L);
        header.setOrderDate(DAY);
        var line = new OrderLineEntity();
        line.setItemId(1L);
        line.setUnitName("米");
        line.setQuantity(BigDecimal.TEN);
        var row = tier("0", "22");
        row.setId(8L);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit("fabricPurchaseLineCreate", "price")).thenReturn(true);
        when(dao.selectList(any())).thenReturn(List.of(row));
        when(service.extensionIds(List.of(8L))).thenReturn(List.of(8L));
        when(dao.lockApproved(Set.of(8L))).thenReturn(List.of(8L));
        assertEquals(0, matcher.purchase(header, List.of(line), List.of()));
        assertEquals(BigDecimal.valueOf(22), line.getPrice());
        when(dao.lockApproved(Set.of(8L))).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> matcher.purchase(header, List.of(line), List.of()));
        verify(service, times(2)).requireMatchFields(true);
    }

    /** 损耗与价格互斥，校验币种、供应商和日期。 */
    @Test
    void ruleValidation() {
        var row = tier("0", "22");
        row.setLossRate(BigDecimal.ZERO);
        assertThrows(BusinessException.class, () -> MaterialPricingService.normalize(row));
        row.setPrice(null);
        assertThrows(BusinessException.class, () -> MaterialPricingService.normalize(row));
        row.setSupplierId(null);
        MaterialPricingService.normalize(row);
        row.setValidTo(DAY.minusDays(1));
        assertThrows(BusinessException.class, () -> MaterialPricingService.normalize(row));
    }

    /** 关联款色和款码、PO、款号共同决定数量，按百分数进入已有计划公式。 */
    @Test
    void productionScope() {
        var bom = new ProductionBomEntity();
        bom.setItemId(9L);
        bom.setStyleColor("焦糖");
        bom.setStyleSize("M");
        bom.setPo("A");
        var first = detail(9, "A", "02", "M");
        var lines = List.of(first, first, detail(9, "B", "02", "M"), detail(9, "A", "02", "S"),
                detail(8, "A", "02", "M"), detail(9, "A", "03", "M"));
        var variants = Map.of("焦糖", Set.of("02"), "02", Set.of("02"));
        var count = PricingMatch.pieces(bom, lines, variants, null);
        assertEquals(BigDecimal.valueOf(20), count);
        assertEquals("DEMO-02", PricingMatch.colorCode("焦糖 (DEMO-02)"));
        assertEquals("DEMO-02", PricingMatch.colorCode("焦糖（DEMO-02）"));
        assertEquals(0, new BigDecimal("26.78").compareTo(OrderRules.plannedQuantity(count,
                new BigDecimal("1.3"), BigDecimal.valueOf(3))));
    }

    /** 每个尺码十件。 */
    private OrderLineEntity detail(long id, String po, String color, String size) {
        var line = new OrderLineEntity();
        line.setItemId(id);
        line.setPo(po);
        line.setColor(color);
        line.setSizeName(size);
        line.setQuantity(BigDecimal.TEN);
        return line;
    }
}
