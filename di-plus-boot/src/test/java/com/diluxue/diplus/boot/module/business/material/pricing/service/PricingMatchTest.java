package com.diluxue.diplus.boot.module.business.material.pricing.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.dao.PartnerSupplierAddressDao;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.business.material.pricing.dao.MaterialPricingDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.*;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingExcelVO;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingVO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderRules;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingPartEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingPartVO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import jakarta.validation.Validation;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.builder.MapperBuilderAssistant;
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

    /** 不同物料可以分别定价，同一物料的同号异名不能只按色号套价。 */
    @Test
    void pricingChecksTheSelectedMaterialsOwnColors() {
        var white = new MaterialItemParts.Color();
        white.setCode("01");
        white.setName("白色");
        var blue = new MaterialItemParts.Color();
        blue.setCode("01");
        blue.setName("藏青");
        var item = new MaterialItemEntity();
        item.setColors(List.of(white));
        MaterialPricingService.checkColor(item, "01");
        item.setColors(List.of(blue));
        MaterialPricingService.checkColor(item, "01");
        item.setColors(List.of(white, blue));
        assertThrows(BusinessException.class, () -> MaterialPricingService.checkColor(item, "01"));
        MaterialPricingService.checkColor(item, "");
        MaterialPricingService.checkColor(item, "02");
    }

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
        // 只锁本供方、本采购单尚未停用的衍生记录，反向办理不依赖当前开关。
        var linked = config.getMappedStatement(MaterialPricingDao.class.getName() + ".lockPurchasePrices", false);
        var reverse = linked.getBoundSql(Map.of("supplierId", 1L, "purchaseId", 2L)).getSql();
        assertTrue(reverse.contains("supplier_id=? AND purchase_id=? AND status != 'DISABLED'"));
        assertTrue(reverse.contains("ORDER BY id FOR UPDATE"));
        // 两张采购同日引入尚无报价的档位时，首笔也要持有同一把供方排他锁。
        var supplier = config.getMappedStatement(MaterialPricingDao.class.getName() + ".lockImportSupplier", false);
        var supplierLock = supplier.getBoundSql(Map.of("supplierId", 2L)).getSql();
        assertTrue(supplierLock.contains("FROM partner_archive") && supplierLock.contains("id=? AND archive_type=1"));
        assertTrue(supplierLock.contains("deleted=0 AND status=1") && supplierLock.endsWith("FOR UPDATE"));
        var imports = config.getMappedStatement(MaterialPricingDao.class.getName() + ".importSources", false);
        // 预览和保存共用查询范围，但只有保存持有排他锁。
        var preview = config.getMappedStatement(MaterialPricingDao.class.getName() + ".previewSources", false);
        var input = new MaterialPricingImportDTO();
        input.setOrderNos(List.of("QA1", "QA2"));
        for (String kind : List.of("PRODUCTION_ORDER", "FABRIC_REQUISITION", "ACCESSORY_REQUISITION",
                "FABRIC_PURCHASE", "ACCESSORY_PURCHASE")) {
            input.setKind(kind);
            input.setRows(null);
            var query = imports.getBoundSql(Map.of("input", input, "scope", scope)).getSql();
            assertTrue(query.contains("t.department_id IN") && query.contains("t.create_by = ?"));
            assertTrue(query.contains("LIMIT 101 FOR UPDATE"));
            assertEquals(kind.equals("PRODUCTION_ORDER"), query.contains("JOIN trade_order_bom"));
            assertEquals(!kind.equals("PRODUCTION_ORDER"), query.contains("t.party_id=?"));
            assertEquals(kind.endsWith("REQUISITION"), query.contains("OR t.party_id IS NULL"));
            assertFalse(query.contains("(t.id, d.id, t.version)"));
            input.setRows(List.of(selectedLine(101L), selectedLine(102L)));
            for (var mapped : List.of(imports, preview)) {
                // 按完整三元组约束，不能拆成三个独立的 IN 或先限整单一百行。
                var selected = mapped.getBoundSql(Map.of("input", input, "scope", scope)).getSql();
                assertTrue(selected.contains("(t.id, d.id, t.version) IN"));
                assertTrue(selected.indexOf("(t.id, d.id, t.version)") < selected.indexOf("LIMIT 101"));
                assertTrue(selected.contains("t.department_id IN") && selected.contains("t.create_by = ?"));
                assertEquals(mapped == imports, selected.contains("FOR UPDATE"));
            }
        }
    }

    /** 原单详情选择，固定单头版本，禁止将价格作为选择条件。 */
    private MaterialPricingImportDTO.SourceRow selectedLine(long id) {
        var row = new MaterialPricingImportDTO.SourceRow();
        row.setOrderId(91L);
        row.setVersion(2);
        row.setLineId(id);
        return row;
    }

    /** 模拟原单查询返回的行号、物料和单价。 */
    private MaterialPricingVO sourceLine(long id, long material) {
        var row = new MaterialPricingVO();
        row.setId(id);
        row.setOrderNo("QA1");
        row.setMaterialId(material);
        row.setUnitName("米");
        row.setPrice(BigDecimal.TEN);
        return row;
    }

    /** 旧调用可省略 rows，空选择或缺失版本不能自动退回整单。 */
    @Test
    void explicitSelectionIsNeverImplicitWholeOrder() {
        var input = new MaterialPricingImportDTO();
        input.setKind("FABRIC_REQUISITION");
        input.setOrderNos(List.of("QA1"));
        input.setSupplierId(2L);
        input.setValidFrom(DAY);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertTrue(validator.validate(input).isEmpty());
            input.setRows(List.of());
            assertFalse(validator.validate(input).isEmpty());
            var row = selectedLine(101L);
            input.setRows(List.of(row));
            row.setVersion(null);
            assertFalse(validator.validate(input).isEmpty());
            row.setVersion(0);
            assertTrue(validator.validate(input).isEmpty());
            input.setRows(Collections.nCopies(101, row));
            assertFalse(validator.validate(input).isEmpty());
        }
        assertThrows(JsonMappingException.class,
                () -> JsonMapper.builder().build().readValue("{\"rows\":null}", MaterialPricingImportDTO.class));
    }

    /** 来源授权、逐行预览与真正保存之间的撤权或来源变化均不能造成部分写入。 */
    @Test
    void selectedPricesRespectRoutesScopeVersionAndConflicts() {
        // 选中顺序与数据库相反，以免将其他行的冲突或权限提示标错位置。
        var input = new MaterialPricingImportDTO();
        input.setKind("FABRIC_REQUISITION");
        input.setOrderNos(List.of("QA1"));
        input.setSupplierId(2L);
        input.setValidFrom(DAY);
        var rights = mock(UserPermission.class);
        var dao = mock(MaterialPricingDao.class);
        var pricing = mock(MaterialPricingService.class);
        var fields = mock(FieldAccess.class);
        var resolver = mock(DataScopeResolver.class);
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 2L, List.of(5L));
        when(resolver.resolve(any())).thenReturn(scope);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(pricing.readable(MaterialArchive.FABRIC)).thenReturn(true);
        when(rights.getPermissionList()).thenReturn(List.of("order:fabricrequisition:query", "material:pricing:query",
                "material:pricing:add", "material:pricing:importPrice"));
        try (var request = mockStatic(RequestUtil.class); var factory = Validation.buildDefaultValidatorFactory()) {
            var service = new PricingWorkflowService(pricing, dao, resolver, fields, factory.getValidator());
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            assertThrows(BusinessException.class, () -> service.previewImports(input));
            input.setRows(List.of(selectedLine(101L), selectedLine(101L)));
            assertThrows(BusinessException.class, () -> service.importPrices(input));
            input.setRows(List.of(selectedLine(106L), selectedLine(105L), selectedLine(104L),
                    selectedLine(103L), selectedLine(102L), selectedLine(101L)));
            // 切到没有此来源路由的应用，即使执行身份相同，也不能预览或引入。
            var authorized = new AtomicBoolean(false);
            request.when(() -> RequestUtil.requireOpenRoute("GET /openapi/order/fabric-requisition/{id}"))
                    .thenAnswer(call -> {
                        if (!authorized.get()) throw new BusinessException("未授权来源");
                        return null;
                    });
            assertThrows(BusinessException.class, () -> service.previewImports(input));
            assertThrows(BusinessException.class, () -> service.importPrices(input));
            authorized.set(true);
            when(fields.canView("fabricRequisitionLine", "price")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.previewImports(input));
            when(fields.canView("fabricRequisitionLine", "price")).thenReturn(true);
            when(fields.canEdit("materialPricingCreate", "price")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.importPrices(input));
            when(fields.canEdit("materialPricingCreate", "price")).thenReturn(true);
            verifyNoInteractions(dao);
            // 前两条同价，第三条已有同价报价，第四条异价，第五条缺价，第六条档案不可见。
            var missing = sourceLine(105L, 4L);
            missing.setPrice(null);
            var sources = List.of(sourceLine(101L, 1L), sourceLine(102L, 1L), sourceLine(103L, 2L),
                    sourceLine(104L, 3L), missing, sourceLine(106L, 5L));
            var same = tier("0", "10.00");
            same.setMaterialId(2L);
            var different = tier("0", "11");
            different.setMaterialId(3L);
            when(dao.previewSources(input, scope)).thenReturn(sources);
            when(dao.importMaterials(Set.of(1L, 2L, 3L, 4L, 5L), false, scope)).thenReturn(List.of(1L, 2L, 3L, 4L));
            when(dao.previewExisting(input, Set.of(1L, 2L, 3L))).thenReturn(List.of(same, different));
            assertEquals(List.of("UNAVAILABLE", "INVALID", "CONFLICT", "EXISTS", "MERGE", "ADD"), service.previewImports(input));
            request.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/material/pricing/purchase-imports"), atLeastOnce());
            request.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/material/pricing"), atLeastOnce());
            // 预览后部分明细版本变化，查询数量不足时在读取现价前整批失败。
            when(dao.importSources(input, scope)).thenReturn(sources.subList(0, 5));
            assertThrows(BusinessException.class, () -> service.importPrices(input));
            verify(dao, never()).lockImportSupplier(anyLong());
            verify(pricing, never()).create(any());
            // 重新选一行时严格按锁内原价新增，不能使用旧预览或其他行的价格。
            input.setRows(List.of(selectedLine(101L)));
            when(dao.importSources(input, scope)).thenReturn(List.of(sources.getFirst()));
            when(dao.lockImportSupplier(2L)).thenReturn(2L);
            assertEquals(1, service.importPrices(input));
            verify(pricing).create(argThat(row -> row.getMaterialId().equals(1L) && row.getPrice().equals(BigDecimal.TEN)));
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

    /** 补色与自动取价独立。验证审批阶段、通用规格、历史行、手填资料和原单字段授权。 */
    @Test
    void supplierColorsRespectStagesAndSnapshots() {
        // 转入行只有补色开关，没有自动取价开关。
        var fields = mock(FieldAccess.class);
        var dao = mock(MaterialPricingDao.class);
        var service = mock(MaterialPricingService.class);
        var matcher = new PricingMatch(dao, fields, service, null, null);
        var header = new TradeOrderEntity();
        header.setPartyId(2L);
        header.setOrderDate(DAY);
        var line = detail(1, "A", "蓝", "M");
        line.setColorCode("02");
        line.setSpec("150cm");
        line.setUnitName("米");
        line.setRequisitionLineId(4L);
        // 先验证待同步不能提前进入采购行。
        var row = tier("0", "22");
        row.setId(8L);
        row.setVersion(3);
        row.setStatus("FIN_WAIT");
        row.setColorCode("02");
        row.setSupplierColorCode("B01");
        row.setSupplierColor("靛蓝");
        when(dao.selectList(any())).thenReturn(List.of(row));
        when(service.extensionIds(List.of(8L))).thenReturn(List.of(8L));
        when(dao.lockApproved(Map.of(8L, 3))).thenReturn(List.of(8L));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit("fabricPurchaseLineCreate", "supplierColor")).thenReturn(true);
        matcher.purchase(header, List.of(line), List.of());
        verifyNoInteractions(dao);
        when(service.useSupplierColor()).thenReturn(true);
        matcher.purchase(header, List.of(line), List.of());
        assertNull(line.getSupplierColorCode());
        // 中途没有指定规格时，允许取通用价但不能默认同色。
        row.setStatus("FINANCED");
        matcher.purchase(header, List.of(line), List.of());
        assertNull(line.getSupplierColorCode());
        row.setSpec("150cm");
        // 没有目标列新增权、来源查看权时分别拒绝。
        assertThrows(BusinessException.class, () -> matcher.purchase(header, List.of(line), List.of()));
        when(fields.canEdit("fabricPurchaseLineCreate", "supplierColorCode")).thenReturn(true);
        when(fields.canView("materialPricing", "supplierColor")).thenReturn(false);
        assertThrows(BusinessException.class, () -> matcher.purchase(header, List.of(line), List.of()));
        when(fields.canView("materialPricing", "supplierColor")).thenReturn(true);
        // 手填值不一致时禁止拼接，已保存的行不回刷。
        line.setSupplierColorCode("手填");
        matcher.purchase(header, List.of(line), List.of());
        assertNull(line.getSupplierColor());
        assertEquals("手填", line.getSupplierColorCode());
        line.setSupplierColorCode("B01");
        line.setId(99L);
        matcher.purchase(header, List.of(line), List.of(line));
        assertNull(line.getSupplierColor());
        line.setId(null);
        // 仅补空且不取价，核实报价版本锁。
        assertEquals(0, matcher.purchase(header, List.of(line), List.of()));
        assertEquals("靛蓝", line.getSupplierColor());
        assertEquals("B01", line.getSupplierColorCode());
        assertNull(line.getPrice());
        verify(dao).lockApproved(Map.of(8L, 3));
        line.setSupplierColor(null);
        line.setSupplierColorCode(null);
        when(dao.lockApproved(Map.of(8L, 3))).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> matcher.purchase(header, List.of(line), List.of()));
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

    /**
     * 验证列表和详情只展示具备办理字段权限的动作。
     * 执行流程：同页加载单价、普通损耗和固定损耗 -> 逐项撤销查看权并核对受影响的行 ->
     * 恢复授权后重新取得可办动作，撤回操作权时各行均无动作。
     */
    @Test
    void reviewActionsRespectMatchAndConditionalFields() {
        // 供物料查询的 Lambda 列选择器解析字段名，不连接数据库。
        if (TableInfoHelper.getTableInfo(MaterialItemEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "pricing"), MaterialItemEntity.class);
        }
        // 采购草稿和两种损耗规则共享同一面料。
        var price = tier("0", "6");
        // 比例损耗不应要求查看上限和固定损耗量。
        var rate = loss("0", null, null);
        // 固定损耗需要核对本行实际填写的数量上限。
        var fixed = loss("0", "20", null);
        // 模拟已保存的草稿和采购引价来源，确保来源标记独立于审核按钮。
        price.setId(10L);
        price.setPurchaseId(9L);
        rate.setId(11L);
        fixed.setId(12L);
        fixed.setLossRate(null);
        fixed.setFixedLoss(BigDecimal.ONE);
        // 三行均可在默认策略下进入审核。
        var rows = List.of(price, rate, fixed);
        rows.forEach(row -> row.setStatus("DRAFT"));
        // 分页与详情使用相同来源，服务仍走原始记录范围组装路径。
        var rules = mock(MaterialPricingDao.class);
        // 提供面料主档，避免缺少来源阻断授权测试。
        var materials = mock(MaterialItemDao.class);
        // 报价行关联的有效供应商。
        var suppliers = mock(PartnerSupplierAddressDao.class);
        // 开放全部记录范围，仅改变字段权限和操作权限。
        var resolver = mock(DataScopeResolver.class);
        // 当前页不启用扩展字段筛选。
        var design = mock(PageDesignService.class);
        // 随测试用例逐项撤销和恢复字段权限。
        var fields = mock(FieldAccess.class);
        // 测试普通经办人的动作权限。
        var rights = mock(UserPermission.class);
        // 以固定三行响应替代数据库，详情单独读取采购报价。
        var page = new Page<MaterialPricingEntity>(1, 20, rows.size());
        page.setRecords(rows);
        when(rules.selectPage(any(), any())).thenReturn(page);
        when(rules.selectOne(any())).thenReturn(price);
        when(design.<MaterialPricingEntity>restrict(any(), anyString(), isNull())).thenAnswer(call -> call.getArgument(0));
        // 委托真实授权判断，仅用测试数据替换关联查询。
        var item = new MaterialItemEntity();
        item.setId(1L);
        item.setAccessoryFlag(false);
        when(materials.selectList(any())).thenReturn(List.of(item));
        when(suppliers.suppliers(false, false, Set.of(2L))).thenReturn(List.of(new SelectOptionVO(2L, "供方")));
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        // 使用非管理员账号，初始具备全部必需字段的查看权、审核权和独立停用权。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(rights.getPermissionList()).thenReturn(List.of("material:item:query", "partner:supplier:query",
                "basic:currency:query", "material:pricing:query", "material:pricing:approve", "material:pricing:disable"));
        // 默认公司策略允许直接审核草稿。
        var automation = mock(AutomationService.class);
        when(automation.get(PricingPolicies.SUBMIT)).thenReturn(false);
        when(automation.get(PricingPolicies.FINANCE)).thenReturn(false);
        when(automation.get(PricingPolicies.MANUAL)).thenReturn(false);
        // 使用真实分页及详情组装路径，未参与此查询的协作者不触发。
        var pricing = new MaterialPricingService(rules, null, materials, null, automation,
                null, suppliers, null, resolver, fields, design, mock(UserService.class), null);
        // 同页对比三行，防止按第一行权限决定整页可用操作。
        var query = new MaterialPricingQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(20L);
        // 按请求模拟当前账号，避免跨测试共享授权状态。
        try (var request = mockStatic(RequestUtil.class)) {
            // 使用同一账号测试授权变更前后返回的操作。
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            // 状态字段不可见时，审核动作和采购来源均不返回。
            when(fields.canView("materialPricing", "status")).thenReturn(false);
            var hidden = pricing.queryDetail(10L);
            assertNull(hidden.getReviewActions());
            assertNull(hidden.getPurchaseDraft());
            assertNull(hidden.getDisableAllowed());
            when(fields.canView("materialPricing", "status")).thenReturn(true);
            // 缺任一公共匹配条件时，行不可审核，但来源标记仍按原状态查看权返回。
            for (String key : List.of("unitName", "spec", "colorCode", "minQty", "validFrom", "validTo")) {
                when(fields.canView("materialPricing", key)).thenReturn(false);
                // 同一详情中来源独立于可办动作。
                var detail = pricing.queryDetail(10L);
                assertNull(detail.getReviewActions(), key);
                assertTrue(detail.getPurchaseDraft());
                assertFalse(detail.getDisableAllowed(), key);
                when(fields.canView("materialPricing", key)).thenReturn(true);
            }
            // 非空扩展条件只限制使用这些条件的行，其他草稿仍可办理。
            for (String key : List.of("maxQty", "fixedLoss")) {
                when(fields.canView("materialPricing", key)).thenReturn(false);
                // 原行在列表中仍可查，仅收起缺少办理条件的动作。
                var visible = pricing.queryPage(query).getList();
                assertEquals(List.of("approve"), visible.get(0).getReviewActions());
                assertEquals(List.of("approve"), visible.get(1).getReviewActions());
                assertNull(visible.get(2).getReviewActions(), key);
                when(fields.canView("materialPricing", key)).thenReturn(true);
            }
            // 币种权限只约束报价。恢复后所有草稿重新可办。
            when(fields.canView("basicCurrency", "name")).thenReturn(false);
            assertNull(pricing.queryDetail(10L).getReviewActions());
            assertFalse(pricing.queryDetail(10L).getDisableAllowed());
            assertEquals(List.of("approve"), pricing.queryPage(query).getList().get(2).getReviewActions());
            when(fields.canView("basicCurrency", "name")).thenReturn(true);
            pricing.queryPage(query).getList().forEach(row -> assertEquals(List.of("approve"), row.getReviewActions()));
            // 仅带采购审核来源的草稿可停用，普通损耗草稿不可停用。
            assertEquals(List.of(true, false, false), pricing.queryPage(query).getList().stream()
                    .map(MaterialPricingVO::getDisableAllowed).toList());
            // 只有停用权时，开放平台账号仍可读到符合条件的行，不额外要求审核权。
            request.when(RequestUtil::getOpenAccount).thenReturn(8L);
            when(rights.getPermissionList()).thenReturn(List.of("material:item:query", "partner:supplier:query",
                    "basic:currency:query", "material:pricing:query", "material:pricing:disable"));
            pricing.queryPage(query).getList().forEach(row -> assertTrue(row.getReviewActions().isEmpty()));
            // 对当前请求不可见的数量上限只影响使用该条件的已生效规则。
            rate.setStatus("APPROVED");
            fixed.setStatus("APPROVED");
            when(fields.canView("materialPricing", "maxQty")).thenReturn(false);
            assertEquals(List.of(true, true, false), pricing.queryPage(query).getList().stream()
                    .map(MaterialPricingVO::getDisableAllowed).toList());
            // 取消数量限制后，若固定损耗量本身不可见，同一行仍不可停用。
            when(fields.canView("materialPricing", "maxQty")).thenReturn(true);
            when(fields.canView("materialPricing", "fixedLoss")).thenReturn(false);
            assertFalse(pricing.queryPage(query).getList().get(2).getDisableAllowed());
            // 有审核权却没有停用权时，所有来源和状态都不得给出停用许可。
            when(rights.getPermissionList()).thenReturn(List.of("material:item:query", "partner:supplier:query",
                    "basic:currency:query", "material:pricing:query", "material:pricing:approve"));
            pricing.queryPage(query).getList().forEach(row -> assertFalse(row.getDisableAllowed()));
        }
    }

    /**
     * 执行流程：按状态只读权限序列化提示 -> 确认原始条件和价格未输出 -> 撤销状态查看权后提示也不输出。
     */
    @Test
    void disableHintUsesStatusWithoutExposingHiddenValues() {
        // 复用实际字段目录与序列化器，避免用手工移除键模拟响应裁剪。
        var access = new FieldAccess(MaterialPricingVO.class);
        // 仅检查实际 JSON 输出，忽略序列化前的内部值。
        var mapper = JsonMapper.builder().addModule(access.jacksonModule()).build();
        // 故意准备无权读取的业务值，确认提示没有放开其他字段。
        var row = new MaterialPricingVO();
        row.setStatus("APPROVED");
        row.setPrice(BigDecimal.TEN);
        row.setMaxQty(BigDecimal.ONE);
        row.setFixedLoss(BigDecimal.ONE);
        row.setDisableAllowed(false);
        // 仅授予状态查看权，模拟接口字段白名单收窄后的有效授权。
        var rights = new UserPermission();
        rights.setFieldPermissions(List.of(new UserPermission.FieldGrant("materialPricing", "status", true, false)));
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            // 显式 false 不能被丢弃，更不能从提示读取具体的不可见列。
            var visible = mapper.valueToTree(row);
            assertTrue(visible.get("disableAllowed").isBoolean());
            assertFalse(visible.get("disableAllowed").asBoolean());
            assertFalse(visible.has("price") || visible.has("maxQty") || visible.has("fixedLoss"));
            // 撤回查看权时省略提示键，避免状态被反推出。
            rights.setFieldPermissions(List.of());
            assertFalse(mapper.valueToTree(row).has("disableAllowed"));
        }
    }

    /**
     * 校验页面加载后撤销权限的直接请求。
     * 执行流程：准备可审批的损耗行 -> 撤销数量上限查看权，单笔和批次都应在写入前拒绝 ->
     * 恢复权限，批次经原校验与更新路径成功办理。
     */
    @Test
    void reviewRechecksFieldsAfterSelection() {
        // 使用实际含上限的规则，验证提交时判断的是锁定的原行。
        var rate = loss("0", "20", null);
        rate.setId(11L);
        rate.setStatus("DRAFT");
        rate.setVersion(0);
        // 单笔与批次共用同一条已选行及版本。
        var selected = new MaterialPricingActionDTO();
        selected.setId(rate.getId());
        selected.setVersion(rate.getVersion());
        // 同一份选择经批量入口再次核权。
        var batch = new MaterialPricingReviewDTO();
        batch.setRows(List.of(selected));
        // 授予单据查询、面料查询和审核操作，不授予供应商、币种或单价权限。
        var rights = mock(UserPermission.class);
        when(rights.getPermissionList()).thenReturn(List.of("material:item:query", "material:pricing:query", "material:pricing:approve"));
        // 纯损耗不读取采购单价。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("materialPricing", "price")).thenReturn(false);
        // 有效记录范围及可用来源，排除状态、版本和来源导致的拒绝。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        // 保留真实操作流程的锁定与更新调用，记录每次尝试写入的行为。
        var rules = mock(MaterialPricingDao.class);
        when(rules.lock(rate.getId())).thenReturn(rate);
        when(rules.exists(any())).thenReturn(true);
        when(rules.lockSources(eq(rate), any(), eq(false))).thenReturn(new MaterialItemEntity());
        when(rules.updateById(rate)).thenReturn(1);
        // 三项报价开关全开也不应给纯损耗增加审批前置节点。
        var automation = mock(AutomationService.class);
        when(automation.get(PricingPolicies.SUBMIT)).thenReturn(true);
        when(automation.get(PricingPolicies.FINANCE)).thenReturn(true);
        when(automation.get(PricingPolicies.MANUAL)).thenReturn(true);
        // 保留服务实际的字段校验、锁定和状态流转，数据访问交给模拟对象。
        var pricing = new MaterialPricingService(rules, mock(PricingPartService.class), mock(MaterialItemDao.class), null,
                automation, null, null, null, resolver, fields, mock(PageDesignService.class), null, null);
        // 批量入口须把每行交给相同的审批实现。
        var workflow = new PricingWorkflowService(pricing, rules, resolver, fields, null);
        try (var request = mockStatic(RequestUtil.class)) {
            // 撤权后不能用旧列表的动作绕过后端检查。
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView("materialPricing", "maxQty")).thenReturn(false);
            assertThrows(BusinessException.class, () -> pricing.approve(selected));
            assertThrows(BusinessException.class, () -> workflow.review("approve", batch));
            verify(rules, never()).updateById(any(MaterialPricingEntity.class));
            // 只恢复所缺字段即可正常办理，验证该检查未影响合法审批。
            when(fields.canView("materialPricing", "maxQty")).thenReturn(true);
            workflow.review("approve", batch);
            assertEquals("APPROVED", rate.getStatus());
            verify(rules).updateById(rate);
        }
    }

    /**
     * 直接调用停用接口仍以锁定行和本次权限为准。
     * 执行流程：模拟已修改的采购来源草稿 -> 依次撤销操作、范围及匹配条件并改变状态 ->
     * 拒绝旧选择且未写入 -> 恢复有效来源和权限后仅停用本行。
     */
    @Test
    void disableRechecksSourceStateAndCurrentAccess() {
        // 客户端只能传行键和版本。
        var input = new MaterialPricingActionDTO();
        input.setId(10L);
        input.setVersion(1);
        // 先以无采购来源的手工草稿验证不可停用。
        var price = tier("0", "6");
        price.setId(input.getId());
        price.setVersion(input.getVersion());
        price.setStatus("DRAFT");
        // 使用锁内原始记录模拟来源和权限变化。
        var rules = mock(MaterialPricingDao.class);
        when(rules.lock(input.getId())).thenReturn(price);
        when(rules.exists(any())).thenReturn(true);
        when(rules.updateById(price)).thenReturn(1);
        // 核对账号当前可见的物料范围。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        // 先授予办理所需的所有匹配字段。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 停用只依赖当前记录、范围和权限，不复用审批策略。
        var pricing = new MaterialPricingService(rules, null, null, null, null, null, null, null, resolver,
                fields, null, null, null);
        // 开放账号与代办人授权求交后，缺独立操作权时应直接拒绝。
        var rights = mock(UserPermission.class);
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getOpenAccount).thenReturn(8L);
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(rights.getPermissionList()).thenReturn(List.of("material:pricing:query", "material:pricing:approve"));
            assertThrows(BusinessException.class, () -> pricing.disable(input));
            verify(rules, never()).lock(anyLong());
            // 恢复停用权、不授予审核权，仍不能停用普通草稿或处于审批流程中的采购衍生记录。
            when(rights.getPermissionList()).thenReturn(List.of("material:item:query", "partner:supplier:query",
                    "basic:currency:query", "material:pricing:query", "material:pricing:disable"));
            assertThrows(BusinessException.class, () -> pricing.disable(input));
            price.setPurchaseId(9L);
            for (String status : List.of("SUBMITTED", "REVIEWED", "WAIT_SYNC", "FIN_WAIT", "DISABLED")) {
                price.setStatus(status);
                assertThrows(BusinessException.class, () -> pricing.disable(input), status);
            }
            // 来源越界、字段被撤销或版本落后时，不使用页面上原先的可停用提示。
            price.setStatus("FINANCED");
            when(rules.exists(any())).thenReturn(false);
            assertThrows(BusinessException.class, () -> pricing.disable(input));
            when(rules.exists(any())).thenReturn(true);
            when(fields.canView("materialPricing", "spec")).thenReturn(false);
            assertThrows(BusinessException.class, () -> pricing.disable(input));
            when(fields.canView("materialPricing", "spec")).thenReturn(true);
            input.setVersion(0);
            assertThrows(BusinessException.class, () -> pricing.disable(input));
            verify(rules, never()).updateById(any(MaterialPricingEntity.class));
            // 当前版本的采购引价草稿可由经办人主动停用。
            price.setStatus("DRAFT");
            input.setVersion(price.getVersion());
            pricing.disable(input);
            assertEquals("DISABLED", price.getStatus());
            verify(rules).updateById(price);
        }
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
        // 旧草稿与已审核价冲突时，不能仅因为最后一行相同就当作重复引入。
        assertThrows(BusinessException.class, () -> PricingWorkflowService.additions(List.of(first, other), List.of(other)));
        other.setCurrencyId(4L);
        assertEquals(List.of(other), PricingWorkflowService.additions(List.of(first), List.of(other)));
    }

    /** 采购引价先核验来源和报价权限，再检查相同档位，只有可追溯的原单才能生成草稿。 */
    @Test
    void purchaseApprovalGeneratesOneDraftPerTier() {
        // 真实入口为辅料采购，同物料同规格重复两行，按首行绑定。
        var kind = OrderKind.ACCESSORY_PURCHASE;
        var order = new TradeOrderEntity();
        order.setId(21L);
        order.setKind(kind.name());
        order.setStatus("APPROVED");
        order.setPartyId(2L);
        order.setOrderDate(DAY);
        var line = detail(1, "A", "靛蓝", "M");
        line.setOrderId(order.getId());
        line.setId(51L);
        line.setUnitName("米");
        line.setColorCode("02");
        line.setSupplierColorCode("B02");
        line.setPrice(BigDecimal.TEN);
        var second = detail(1, "B", "靛蓝", "S");
        second.setOrderId(order.getId());
        second.setId(52L);
        second.setUnitName("米");
        second.setColorCode("02");
        second.setSupplierColorCode("B02");
        second.setPrice(BigDecimal.TEN);
        // 强制新建、独立引价、历史价和来源权限并存。
        var rights = mock(UserPermission.class);
        var dao = mock(MaterialPricingDao.class);
        var pricing = mock(MaterialPricingService.class);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        try (var request = mockStatic(RequestUtil.class); var factory = Validation.buildDefaultValidatorFactory()) {
            var service = new PricingWorkflowService(pricing, dao, null, fields, factory.getValidator());
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            Runnable submit = () -> kind.withTarget(() -> {
                service.fromPurchase(order, List.of(line, second));
                return true;
            });
            // 未授权时拒绝。已授权但两行同色异价、跨单或供方色号不同也不能新增。
            assertThrows(BusinessException.class, submit::run);
            when(rights.getPermissionList()).thenReturn(List.of("order:accessorypurchase:query", "material:pricing:query",
                    "material:pricing:add", "material:pricing:importPrice", "material:pricing:history"));
            second.setPrice(BigDecimal.ZERO);
            assertThrows(BusinessException.class, submit::run);
            second.setPrice(BigDecimal.TEN);
            second.setOrderId(99L);
            assertThrows(BusinessException.class, submit::run);
            second.setOrderId(21L);
            second.setSupplierColorCode("冲突");
            assertThrows(BusinessException.class, submit::run);
            second.setSupplierColorCode("B02");
            when(fields.canView("accessoryPurchaseLine", "supplierColorCode")).thenReturn(false);
            assertThrows(BusinessException.class, submit::run);
            verifyNoInteractions(dao);
            // 供方停用或已移除时不允许读取同档价格。
            when(fields.canView("accessoryPurchaseLine", "supplierColorCode")).thenReturn(true);
            when(dao.lockImportSupplier(2L)).thenReturn(null, 2L);
            assertThrows(BusinessException.class, submit::run);
            verify(pricing, never()).validateSources(any());
            verify(dao, never()).importExisting(any(), any());
            // 授权恢复后，必须先锁定唯一的供方，再校验来源、查询同档和写入新报价。
            var locks = inOrder(dao, pricing);
            submit.run();
            locks.verify(dao, times(2)).lockImportSupplier(2L);
            locks.verify(pricing).validateSources(any());
            locks.verify(dao).importExisting(any(), any());
            locks.verify(pricing).createPurchaseDraft(any(), eq(21L), eq(51L));
            // 后一张采购持锁重读后跳过同档同价，异价则拒绝该张采购审核。
            order.setId(22L);
            line.setOrderId(22L);
            second.setOrderId(22L);
            var old = tier("0", "10");
            old.setColorCode("02");
            when(dao.importExisting(any(), any())).thenReturn(List.of(old));
            submit.run();
            old.setPrice(BigDecimal.ONE);
            assertThrows(BusinessException.class, submit::run);
            verify(dao, times(4)).lockImportSupplier(2L);
            verify(pricing, times(1)).createPurchaseDraft(any(), any(), any());
            verify(pricing).createPurchaseDraft(argThat(row -> DAY.equals(row.getValidFrom()) && row.getPrice().equals(BigDecimal.TEN)
                    && "B02".equals(row.getSupplierColorCode())), eq(21L), eq(51L));
            verify(pricing, never()).create(any());
        }
    }

    /** 采购反审须看见全部报价，任一有人工变更或已办理都不能部分停用。 */
    @Test
    void purchaseReversalRequiresEveryUnchangedDraft() {
        // 两行均由当前采购审核生成，先准备一行旧版草稿。
        var pricing = mock(MaterialPricingService.class);
        var dao = mock(MaterialPricingDao.class);
        var fields = mock(FieldAccess.class);
        var service = new PricingWorkflowService(pricing, dao, null, fields, null);
        var order = new TradeOrderEntity();
        order.setId(21L);
        order.setPartyId(2L);
        var first = tier("0", "1");
        first.setStatus("DRAFT");
        first.setId(1L);
        first.setVersion(0);
        var second = tier("0", "2");
        second.setId(2L);
        second.setVersion(1);
        // 无来源时不要求报价操作权。
        service.revokePurchase(order);
        when(dao.lockPurchasePrices(2L, 21L)).thenReturn(List.of(first, second));
        var rights = mock(UserPermission.class);
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(rights.getPermissionList()).thenReturn(List.of("material:pricing:query"));
            when(fields.canView("materialPricing", "status")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.revokePurchase(order));
            when(rights.getPermissionList()).thenReturn(List.of("material:pricing:query", "material:pricing:disable"));
            // 缺失任一报价可见范围、已审、已改动草稿均须整批拒绝。
            when(pricing.extensionIds(List.of(1L, 2L))).thenReturn(List.of(1L));
            assertThrows(BusinessException.class, () -> service.revokePurchase(order));
            when(pricing.extensionIds(List.of(1L, 2L))).thenReturn(List.of(1L, 2L));
            assertThrows(BusinessException.class, () -> service.revokePurchase(order));
            second.setStatus("DRAFT");
            assertThrows(BusinessException.class, () -> service.revokePurchase(order));
            verify(pricing, never()).disable(any());
            // 仅原始版本可以自动停用。
            second.setVersion(0);
            service.revokePurchase(order);
            verify(pricing, times(2)).disable(argThat(input -> input.getVersion() == 0));
        }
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
