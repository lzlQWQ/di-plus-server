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
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingPartEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingPartVO;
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
        var detail = new FieldAccess(MaterialPricingPartVO.class, MaterialPricingPartVO.Create.class);
        assertNotNull(detail.definition("materialPricingPart", "amount"));
        assertNotNull(detail.definition("materialPricingPartCreate", "factoryId"));
        for (String key : List.of("categoryId", "fixedLoss", "maxQty")) {
            assertNotNull(fields.definition("materialPricingCreate", key));
            assertNotNull(fields.definition("materialPricing", key));
        }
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
        var lock = config.getMappedStatement(MaterialPricingDao.class.getName() + ".lockApproved", false);
        var bound = lock.getBoundSql(Map.of("versions", Map.of(8L, 3, 9L, 4)));
        assertTrue(bound.getSql().contains("(p.id, p.version) IN"));
        assertTrue(bound.getSql().contains("ORDER BY p.id FOR SHARE"));
        assertEquals(4, bound.getParameterMappings().size());
        var imports = config.getMappedStatement(MaterialPricingDao.class.getName() + ".importSources", false);
        var input = new MaterialPricingImportDTO();
        input.setOrderNos(List.of("QA1", "QA2"));
        for (String kind : List.of("PRODUCTION_ORDER", "FABRIC_REQUISITION", "ACCESSORY_REQUISITION",
                "FABRIC_PURCHASE", "ACCESSORY_PURCHASE")) {
            input.setKind(kind);
            var query = imports.getBoundSql(Map.of("input", input, "scope", scope)).getSql();
            assertTrue(query.contains("t.department_id IN") && query.contains("t.create_by = ?"));
            assertTrue(query.contains("LIMIT 101 FOR UPDATE"));
            assertEquals(kind.equals("PRODUCTION_ORDER"), query.contains("JOIN trade_order_bom"));
            assertEquals(!kind.equals("PRODUCTION_ORDER"), query.contains("t.party_id=?"));
            assertEquals(kind.endsWith("REQUISITION"), query.contains("OR t.party_id IS NULL"));
        }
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
        row.setVersion(3);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit("fabricPurchaseLineCreate", "price")).thenReturn(true);
        when(dao.selectList(any())).thenReturn(List.of(row));
        when(service.extensionIds(List.of(8L))).thenReturn(List.of(8L));
        when(dao.lockApproved(Map.of(8L, 3))).thenReturn(List.of(8L));
        assertEquals(0, matcher.purchase(header, List.of(line), List.of()));
        assertEquals(BigDecimal.valueOf(22), line.getPrice());
        // 撤审、改价、再审后即使仍是同一主键，也必须拒绝旧版本匹配。
        when(dao.lockApproved(Map.of(8L, 3))).thenReturn(List.of());
        when(dao.lockApproved(Map.of(8L, 6))).thenReturn(List.of(8L));
        assertThrows(BusinessException.class, () -> matcher.purchase(header, List.of(line), List.of()));
        verify(dao, times(2)).lockApproved(Map.of(8L, 3));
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

    private MaterialPricingEntity loss(String min, String max, Long category) {
        var row = tier(min, "0");
        row.setSupplierId(null);
        row.setPrice(null);
        row.setLossRate(BigDecimal.TEN);
        row.setMaxQty(max == null ? null : new BigDecimal(max));
        row.setCategoryId(category);
        MaterialPricingService.normalize(row);
        return row;
    }

    /** 临界点只进一档，关闭开关时不套用旧区间。 */
    @Test
    void rangeAndDirectBoundaries() {
        var low = loss("0", "20", null);
        var high = loss("20", null, null);
        var input = request("20");
        input.setSupplierId(null);
        var rows = List.of(high, low);
        assertSame(low, PricingMatch.choose(rows, input, true, null));
        assertSame(high, PricingMatch.choose(rows, input));
        input.setQuantity(new BigDecimal("20.00000001"));
        assertSame(high, PricingMatch.choose(rows, input, true, null));
        assertThrows(BusinessException.class, () -> loss("20", "20", null));
        var price = tier("0", "2");
        price.setCategoryId(3L);
        assertThrows(BusinessException.class, () -> MaterialPricingService.normalize(price));
        assertEquals("false", PricingPolicies.RANGE.defaultValue());
        assertEquals("false", PricingPolicies.DEFAULT_PRICE.defaultValue());
    }

    /** 本物料优先，再按分类由近及远回退，失效父级或环不得扩大范围。 */
    @Test
    void hierarchyAndSpec() {
        var item = new MaterialItemEntity();
        item.setId(1L);
        item.setCategoryId(8L);
        var hierarchy = new MaterialPricingService.Hierarchy(Map.of(1L, item), Map.of(8L, 9L, 9L, 8L));
        assertEquals(List.of(8L, 9L), hierarchy.path(1L));
        var parent = loss("0", null, 9L);
        parent.setSpec("150cm");
        var nearest = loss("0", "100", 8L);
        nearest.setMaterialId(3L);
        var direct = loss("10", "20", null);
        var set = new MaterialPricingService.LossTiers(true, Map.of(1L, List.of(direct)),
                Map.of(8L, List.of(nearest), 9L, List.of(parent)), hierarchy);
        var input = request("20");
        input.setSupplierId(null);
        assertSame(direct, set.choose(input));
        input.setQuantity(BigDecimal.TEN);
        assertSame(nearest, set.choose(input));
        input.setQuantity(new BigDecimal("101"));
        assertSame(parent, set.choose(input));
        input.setSpec("160cm");
        assertNull(set.choose(input));
        assertFalse(set.contains(2L));
    }

    /** 每条用料只加一次固定损耗。 */
    @Test
    void fixedQuantitySnapshot() {
        var row = loss("0", null, null);
        row.setFixedLoss(new BigDecimal("1.2"));
        assertThrows(BusinessException.class, () -> MaterialPricingService.normalize(row));
        row.setLossRate(null);
        MaterialPricingService.normalize(row);
        var input = request("20");
        input.setSupplierId(null);
        assertNull(PricingMatch.choose(List.of(row), input));
        assertThrows(BusinessException.class, () -> PricingMatch.rate(row, input));
        input.setSingleQty(new BigDecimal("1.5"));
        assertEquals(new BigDecimal("4.00000000"), PricingMatch.rate(row, input));
        assertEquals(new BigDecimal("31.20000000"), OrderRules.plannedQuantity(input.getQuantity(),
                input.getSingleQty(), PricingMatch.rate(row, input)));
    }

    /** 同物料混合录入时只匹配允许自动取价的新行。 */
    @Test
    void defaultPriceForConversions() {
        var fields = mock(FieldAccess.class);
        var dao = mock(MaterialPricingDao.class);
        var service = mock(MaterialPricingService.class);
        var matcher = new PricingMatch(dao, fields, service, null, null);
        var header = new TradeOrderEntity();
        header.setPartyId(2L);
        header.setOrderDate(DAY);
        var ordinary = detail(1, "A", "02", "M");
        var transfer = detail(1, "A", "02", "M");
        var old = detail(1, "A", "02", "M");
        old.setId(99L);
        old.setPrice(BigDecimal.ONE);
        ordinary.setUnitName("米");
        transfer.setUnitName("米");
        transfer.setRequisitionLineId(4L);
        var row = tier("0", "22");
        row.setId(8L);
        row.setVersion(3);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit("fabricPurchaseLineCreate", "price")).thenReturn(true);
        when(dao.selectList(any())).thenReturn(List.of(row));
        when(service.extensionIds(List.of(8L))).thenReturn(List.of(8L));
        when(dao.lockApproved(Map.of(8L, 3))).thenReturn(List.of(8L));
        assertEquals(0, matcher.purchase(header, List.of(ordinary, transfer, old), List.of(old)));
        assertNull(transfer.getPrice());
        assertEquals(row.getPrice(), ordinary.getPrice());
        when(service.useDefaultPrice()).thenReturn(true);
        assertEquals(0, matcher.purchase(header, List.of(transfer, old), List.of(old)));
        assertEquals(row.getPrice(), transfer.getPrice());
        assertEquals(BigDecimal.ONE, old.getPrice());
        transfer.setRequisitionLineId(null);
        transfer.setSourceBomId(5L);
        transfer.setPrice(BigDecimal.ZERO);
        assertThrows(BusinessException.class, () -> matcher.purchase(header, List.of(transfer), List.of()));
        assertEquals(BigDecimal.ZERO, transfer.getPrice());
    }

    /** 试算和生产保存共用同一规则，拒绝从不可见单耗反推固定损耗。 */
    @Test
    void productionFixedLossAndExistingRow() {
        var fields = mock(FieldAccess.class);
        var dao = mock(MaterialPricingDao.class);
        var service = mock(MaterialPricingService.class);
        var matcher = new PricingMatch(dao, fields, service, null, null);
        var header = new TradeOrderEntity();
        header.setOrderDate(DAY);
        var bom = new ProductionBomEntity();
        bom.setItemId(9L);
        bom.setMaterialId(1L);
        bom.setQuantity(new BigDecimal("1.5"));
        bom.setUnitName("米");
        var existing = new ProductionBomEntity();
        existing.setId(4L);
        existing.setMaterialId(1L);
        existing.setLossRate(BigDecimal.ONE);
        header.setProductionBom(List.of(existing, bom));
        var lines = List.of(detail(9, "A", "02", "M"), detail(9, "B", "03", "L"));
        var row = loss("0", "20", null);
        row.setId(8L);
        row.setVersion(3);
        row.setLossRate(null);
        row.setFixedLoss(new BigDecimal("1.2"));
        var tiers = new MaterialPricingService.LossTiers(true, Map.of(1L, List.of(row)),
                Map.of(), new MaterialPricingService.Hierarchy(Map.of(), Map.of()));
        when(service.lossTiers(Set.of(1L), DAY, true)).thenReturn(tiers);
        when(service.extensionIds(List.of(8L))).thenReturn(List.of(8L));
        when(dao.lockApproved(Map.of(8L, 3))).thenReturn(List.of(8L));
        when(fields.canEdit("productionOrderBomCreate", "lossRate")).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("productionOrderBom", "quantity")).thenReturn(false);
        assertThrows(BusinessException.class, () -> matcher.production(header, lines));
        assertNull(bom.getLossRate());
        when(fields.canView("productionOrderBom", "quantity")).thenReturn(true);
        matcher.production(header, lines);
        assertEquals(new BigDecimal("4.00000000"), bom.getLossRate());
        assertEquals(BigDecimal.ONE, existing.getLossRate());
    }

    /** 可选阶段正逆链与公司改设置后不绕过财审。 */
    @Test
    void separateQuoteStages() {
        var p = new PricingPolicies.Review(true, true, true);
        assertEquals(Map.of("submit","SUBMITTED"), p.transitions("DRAFT", true));
        assertEquals("DRAFT", p.transitions("SUBMITTED", true).get("withdraw"));
        assertEquals("REVIEWED", p.transitions("SUBMITTED", true).get("approve"));
        assertEquals("FIN_WAIT", p.transitions("REVIEWED", true).get("finance"));
        assertEquals("FINANCED", p.transitions("FIN_WAIT", true).get("sync"));
        assertEquals("FIN_WAIT", p.transitions("FINANCED", true).get("unsync"));
        assertEquals("REVIEWED", p.transitions("FIN_WAIT", true).get("unfinance"));
        assertEquals("DRAFT", p.transitions("REVIEWED", true).get("unapprove"));
        assertFalse(p.transitions("FINANCED", true).containsKey("unapprove"));
        assertFalse(p.transitions("WAIT_SYNC", true).containsKey("sync"));
        assertEquals(Map.of("approve","APPROVED"), p.transitions("DRAFT", false));
        assertEquals("APPROVED", new PricingPolicies.Review(false,false,false).transitions("DRAFT",true).get("approve"));
        assertEquals("WAIT_SYNC", new PricingPolicies.Review(false,false,true).transitions("DRAFT",true).get("approve"));
        assertEquals("FINANCED", new PricingPolicies.Review(false,true,false).transitions("REVIEWED",true).get("finance"));
        for (String state : List.of("DRAFT","SUBMITTED","REVIEWED","WAIT_SYNC","FIN_WAIT","APPROVED","FINANCED","DISABLED")) {
            var row = tier("0", "20");
            row.setStatus(state);
            assertEquals(Set.of("FINANCED", "APPROVED").contains(state), PricingMatch.choose(List.of(row), request("15")) != null);
        }
    }

    /** 原单颜色提取、零价、合并及冲突拒绝。 */
    @Test
    void duplicateAndConflictingImports() {
        var input = new MaterialPricingImportDTO();
        input.setSupplierId(1L);
        input.setValidFrom(DAY);
        input.setKind("PRODUCTION_ORDER");
        var item = new MaterialPricingVO();
        item.setMaterialId(123L);
        item.setUnitName("米");
        item.setColorCode("靛青（B2）");
        assertThrows(BusinessException.class, () -> PricingWorkflowService.draft(input, item));
        item.setPrice(BigDecimal.ZERO);
        var first = PricingWorkflowService.draft(input, item);
        assertEquals("B2", first.getColorCode());
        assertEquals(List.of(first), PricingWorkflowService.additions(List.of(), List.of(first, first)));
        assertTrue(PricingWorkflowService.additions(List.of(first), List.of(first)).isEmpty());
        item.setPrice(BigDecimal.ONE);
        var other = PricingWorkflowService.draft(input, item);
        assertThrows(BusinessException.class, () -> PricingWorkflowService.additions(List.of(first), List.of(other)));
        other.setCurrencyId(4L);
        assertEquals(List.of(other), PricingWorkflowService.additions(List.of(first), List.of(other)));
    }

    /** 分项金额、互斥字段与显式清空。 */
    @Test
    void partsByKindAndPatch() {
        var row = new MaterialPricingPartEntity();
        row.setKind("FACE");
        row.setPrice(new BigDecimal("2.5"));
        row.setName("纯棉");
        assertThrows(BusinessException.class, () -> PricingPartService.validate(row));
        row.setQuantity(new BigDecimal("1.25"));
        PricingPartService.validate(row);
        assertEquals(new BigDecimal("3.12500000"), PricingPartService.amount(row));
        row.setKind("WORK");
        assertThrows(BusinessException.class, () -> PricingPartService.validate(row));
        row.setName(null);
        row.setQuantity(null);
        row.setProcessId(1L);
        row.setMaterialCost(BigDecimal.TEN);
        row.setLossRate(new BigDecimal("5"));
        PricingPartService.validate(row);
        assertEquals(new BigDecimal("13.00000000"), PricingPartService.amount(row));
        var patch = new MaterialPricingPartsDTO.Part();
        patch.setFactoryId(null);
        assertEquals(Set.of("factoryId"), patch.getSubmitted());
    }

    /** 调价和行审的旧授权不能隐式取得新动作。重复行不能造成部分提交。 */
    @Test
    void workflowDoesNotBorrowApproval() {
        var pricing = mock(MaterialPricingService.class);
        var service = new PricingWorkflowService(pricing, null, null, null, null);
        var review = new MaterialPricingReviewDTO();
        var row = new MaterialPricingActionDTO();
        row.setId(5L);
        row.setVersion(0);
        review.setRows(List.of(row));
        var rights = mock(UserPermission.class);
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(rights.getPermissionList()).thenReturn(List.of("material:pricing:query",
                    "material:pricing:adjust", "material:pricing:approve"));
            for (String operation : List.of("sync", "finance", "unsync", "unfinance", "unapprove", "submit", "withdraw"))
                assertThrows(BusinessException.class, () -> service.review(operation, review));
            when(rights.getPermissionList()).thenReturn(List.of("material:pricing:query", "material:pricing:finance"));
            review.setRows(List.of(row, row));
            assertThrows(BusinessException.class, () -> service.review("finance", review));
            verifyNoInteractions(pricing);
            review.setRows(List.of(row));
            var policy = new PricingPolicies.Review(true, true, true);
            when(pricing.reviewPolicy()).thenReturn(policy);
            service.review("finance", review);
            verify(pricing).review(row, "finance", policy);
        }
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
