package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityPlanVO;
import com.diluxue.diplus.boot.module.business.quality.service.QualityPlanService;
import com.diluxue.diplus.boot.module.business.supply.dao.InspectionDetailDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.LabTest;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Roll;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionStatisticsVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionWorkbookVO;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.FabricQuality;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 检验方案历史、缸号、理化判定和统计字段授权。 */
class InspectionMeasurementTest {
    private final InspectionDetailDao dao = mock(InspectionDetailDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final InspectionDetailService service = new InspectionDetailService(dao, fields, new ObjectMapper());

    private static SupplyRecord sample(long id) {
        var row = new SupplyRecord();
        row.id = id;
        row.inspectionType = "FULL";
        row.quantity = BigDecimal.TEN;
        row.rejected = BigDecimal.ZERO;
        row.bizDate = LocalDate.of(2026, 12, 28);
        return row;
    }

    /** 换物料或改变批量才重新匹配，等值的小数位变化不影响历史版本。 */
    @Test
    void rematchesMaterialAndEffectiveQuantityOnlyWhenBasisChanges() {
        var supply = mock(SupplyService.class, CALLS_REAL_METHODS);
        var plans = mock(QualityPlanService.class);
        ReflectionTestUtils.setField(supply, "qualityPlans", plans);
        var first = sample(1);
        first.materialId = 51L;
        var next = sample(1);
        next.materialId = 51L;
        next.quantity = new BigDecimal("10.0000");
        supply.configureQualityPlan(FabricQuality, next, first);
        verifyNoInteractions(plans);
        next.quantity = new BigDecimal("10.0100");
        supply.configureQualityPlan(FabricQuality, next, first);
        verify(plans).matchMaterial("FABRIC", null, 51L, next.quantity, next.bizDate);
        next.quantity = BigDecimal.TEN;
        next.materialId = 52L;
        supply.configureQualityPlan(FabricQuality, next, first);
        verify(plans).matchMaterial("FABRIC", null, 52L, BigDecimal.TEN, next.bizDate);
    }

    /** 首次预览 A 后发布 B、预览为空后出现 B，以及换同物料来源，都要按预览结果复核。 */
    @Test
    void rejectsStalePlanForNewOrChangedSourceAndKeepsHistoricalRemarks() {
        var supply = mock(SupplyService.class, CALLS_REAL_METHODS);
        var plans = mock(QualityPlanService.class);
        ReflectionTestUtils.setField(supply, "qualityPlans", plans);
        var first = sample(1);
        first.materialId = 51L;
        first.sourceId = 81L;
        var plan = new QualityPlanVO();
        plan.setId(102L);
        when(plans.matchMaterial("FABRIC", null, 51L, BigDecimal.TEN, first.bizDate)).thenReturn(plan);
        assertThrows(BusinessException.class, () -> supply.lockInspectionPlan(FabricQuality, first, null, 101L));
        assertThrows(BusinessException.class, () -> supply.lockInspectionPlan(FabricQuality, first, null, 0L));
        supply.lockInspectionPlan(FabricQuality, first, null, 102L);
        assertEquals(102L, first.qualityPlanId);
        first.qualityPlanId = 101L;
        var next = sample(1);
        next.materialId = first.materialId;
        next.sourceId = first.sourceId;
        next.sourceType = "RECEIPT";
        next.qualityPlanId = first.qualityPlanId;
        next.remark = "仅备注";
        clearInvocations(plans);
        supply.lockInspectionPlan(FabricQuality, next, first, null);
        assertEquals(101L, next.qualityPlanId);
        assertThrows(BusinessException.class, () -> supply.lockInspectionPlan(FabricQuality, next, first, 101L));
        verifyNoInteractions(plans);
        next.sourceId = 82L;
        supply.lockInspectionPlan(FabricQuality, next, first, 102L);
        assertEquals(102L, next.qualityPlanId);
        next.sourceId = 81L;
        next.sourceType = "PURCHASE";
        assertThrows(BusinessException.class, () -> supply.lockInspectionPlan(FabricQuality, next, first, 101L));
        verify(plans, times(2)).matchMaterial("FABRIC", null, 51L, BigDecimal.TEN, first.bizDate);
        when(plans.matchMaterial("FABRIC", null, 51L, BigDecimal.TEN, first.bizDate)).thenReturn(null);
        supply.lockInspectionPlan(FabricQuality, next, first, 0L);
        assertNull(next.qualityPlanId);
    }

    /** 送检时锁版，撤销原客户访问后禁止换客，单改备注不重取版本。 */
    @Test
    void locksPlanByDateAndCustomer() {
        var supply = new SupplyService(null,null,fields,null,null,null,null,null,null,null,null,null,null,null,null);
        var plans = mock(QualityPlanService.class);
        ReflectionTestUtils.setField(supply, "qualityPlans", plans);
        var first = sample(1);
        first.qualityCustomerId = 12L;
        var plan = new QualityPlanVO();
        plan.setId(45L);
        when(plans.match("FABRIC", 12L, first.bizDate)).thenReturn(plan);
        supply.configureQualityPlan(FabricQuality, first, null);
        assertEquals(45L, first.qualityPlanId);
        var next = sample(1);
        next.qualityCustomerId = 12L;
        next.qualityPlanId = first.qualityPlanId;
        next.remark = "复核";
        supply.configureQualityPlan(FabricQuality, next, first);
        verify(plans).match("FABRIC", 12L, first.bizDate);
        next.bizDate = first.bizDate.plusDays(1);
        when(fields.canView(FabricQuality.resource, "qualityCustomerId")).thenReturn(true);
        assertThrows(BusinessException.class, () -> supply.configureQualityPlan(FabricQuality, next, first));
        when(plans.customerName(12L)).thenReturn("示例客户");
        supply.configureQualityPlan(FabricQuality, next, first);
        verify(plans).match("FABRIC", 12L, next.bizDate);
        assertNull(next.qualityPlanId);
        next.qualityCustomerId = null;
        next.bizDate = first.bizDate;
        supply.configureQualityPlan(FabricQuality, next, first);
        verify(plans).match("FABRIC", null, next.bizDate);
    }

    /** 双侧限值、单侧限值、越界、非法数值与免检。 */
    @Test
    void validatesLimitsAndRejectsInvalidMeasurements() {
        var row = sample(1);
        var detail = new InspectionDetailEntity();
        var edge = new LabTest("缩水率", "%", "-3", "3", "-3.0");
        var failed = new LabTest("强度", "N", "2", null, "1.9999999999");
        detail.setTests(List.of(edge, failed));
        InspectionDetailService.validate(row, detail, null);
        assertTrue(InspectionDetailService.passes(edge));
        assertFalse(InspectionDetailService.passes(failed));
        assertTrue(InspectionDetailService.passes(new LabTest("甲", null, null, "0", "-2")));
        for (var invalid : List.of(new LabTest("", null, "0", null, "1"),
                new LabTest("缩水率 ", null, "-1", null, "1"),
                new LabTest("甲", null, null, null, "1"),
                new LabTest("甲", null, "3", "2", "1"),
                new LabTest("甲", null, "0", null, "1e3"),
                new LabTest("甲", null, "0", null, "0.12345678901"))) {
            detail.setTests(List.of(edge, invalid));
            assertThrows(BusinessException.class, () -> InspectionDetailService.validate(row, detail, null));
        }
        detail.setTests(List.of(edge));
        row.inspectionType = "EXEMPT";
        assertThrows(BusinessException.class, () -> InspectionDetailService.validate(row, detail, null));
    }

    /** 旧卷无缸号可继续读写，色差必须为非负实数且有缸号。 */
    @Test
    void validatesDyeLotAgainstMeasuredRoll() {
        var row = sample(1);
        var detail = new InspectionDetailEntity();
        for (var invalid : List.of(new Roll("R1", "10", "0", "", "A", null),
                new Roll("R1", "10", "0", null, null, "0.8"),
                new Roll("R1", "10", "0", "01", "A", "-0.1"))) {
            detail.setRolls(List.of(invalid));
            assertThrows(BusinessException.class, () -> InspectionDetailService.validate(row, detail, null));
        }
        detail.setRolls(List.of(new Roll("R1", "10", "0", "01", "A", "0")));
        InspectionDetailService.validate(row, detail, "R1");
    }

    /** 隐藏限值时不泄漏判定，不可删除包含隐藏列的记录，也不可从 Webhook 绕开限制。 */
    @Test
    void guardsLimitsAndCalculatedFields() {
        var row = sample(1);
        var detail = new InspectionDetailEntity();
        detail.setTests(List.of(new LabTest("强度", "N", "2", null, "1")));
        when(dao.selectOne(any())).thenReturn(detail);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var projected = new HashMap<String,Object>();
        service.project(FabricQuality, row, projected);
        assertTrue(projected.get("tests").toString().contains("不合格"));
        when(fields.canView(FabricQuality.resource, "testMin")).thenReturn(false);
        service.project(FabricQuality, row, projected);
        assertFalse(projected.get("tests").toString().contains("testMin"));
        assertFalse(projected.get("tests").toString().contains("testResult"));
        assertThrows(BusinessException.class, () -> service.save(FabricQuality, row, Map.of("tests", "[]"), false, () -> null));
        assertThrows(BusinessException.class, () -> service.checkSnapshot(FabricQuality, Set.of("tests")));
        assertThrows(BusinessException.class, () -> service.checkTransfer(row.id, Map.of()));
        assertThrows(BusinessException.class, () -> service.save(FabricQuality, row,
                Map.of("tests", "[{\"testName\":\"甲\",\"testMin\":\"0\",\"testValue\":\"1\",\"testResult\":\"合格\"}]"), true, () -> null));
        row.qualityPlanId = 77L;
        assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(row, Map.of(), Set.of("qualityRequirement")));
    }

    /** 正常维护理化项目必须保留行身份，拒绝跨单主键。动态数据不可落入业务 JSON。 */
    @Test
    void preservesTestKeysButStoresDynamicValuesSeparately() throws Exception {
        var ids = mock(SnowflakeIdGenerator.class);
        var design = mock(PageDesignService.class);
        ReflectionTestUtils.setField(service, "ids", ids);
        ReflectionTestUtils.setField(service, "design", design);
        var record = sample(1);
        var detail = new InspectionDetailEntity();
        detail.setId(42L);
        detail.setUpdateTime(record.bizDate.atStartOfDay());
        when(dao.selectOne(any())).thenReturn(detail);
        when(dao.updateById(any(InspectionDetailEntity.class))).thenReturn(1);
        when(ids.nextLongId()).thenReturn(9007199254740993L);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var raw = """
                [{"testName":"项目","testMin":"1","testValue":"2","rowExtensions":{"k":["样例"]}}]
                """;
        service.save(FabricQuality, record, Map.of("tests", raw), false, () -> null);
        assertNull(detail.getUpdateTime());
        var items = detail.getTests();
        var test = items.getFirst();
        assertEquals(9007199254740993L, test.getId());
        assertEquals(Map.of("k", List.of("样例")), test.getRowExtensions());
        assertFalse(new ObjectMapper().writeValueAsString(test).contains("rowExtensions"));
        verify(design).saveRows(eq(FabricQuality.resource), eq(1L), eq("tests"), eq(items),
                eq(java.util.Collections.singletonList(null)), eq(List.of(test.getId())), eq(false));
        var projected = new HashMap<String,Object>();
        service.project(FabricQuality, record, projected);
        assertTrue(projected.get("tests").toString().contains("\"id\":\"9007199254740993\""));
        service.prepareSnapshot(projected, Set.of("tests.testName"));
        assertTrue(projected.get("tests") instanceof List<?>);
        var forged = raw.replace("{\"testName\"", "{\"id\":\"2\",\"testName\"");
        assertThrows(BusinessException.class, () -> service.save(FabricQuality, record,
                Map.of("tests", forged), false, () -> null));
        verify(dao, times(1)).updateById(any(InspectionDetailEntity.class));
    }

    /** 分组独立授权与稳定行键。卷和疵点不能混用主键，未提交组不清空。 */
    @Test
    void rollsAndFlawsUseSeparateIdentitiesAndWorkbooks() throws Exception {
        var ids = mock(SnowflakeIdGenerator.class);
        var design = mock(PageDesignService.class);
        ReflectionTestUtils.setField(service, "ids", ids);
        ReflectionTestUtils.setField(service, "design", design);
        when(ids.nextLongId()).thenReturn(71L, 72L);
        var detail = new InspectionDetailEntity();
        detail.setId(80L);
        when(dao.selectOne(any())).thenReturn(detail);
        when(dao.updateById(any(InspectionDetailEntity.class))).thenReturn(1);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var rolls = """
                [{"rollNo":"R","rollQuantity":"10","rollRejected":"0","rowExtensions":{"mill":["一厂"]}}]
                """;
        var flaws = """
                [{"flawRollNo":"R","flawName":"疵点","flawQuantity":"1","rowExtensions":{"grade":["轻微"]}}]
                """;
        var record = sample(1);
        service.save(FabricQuality, record, Map.of("rolls", rolls, "flaws", flaws), false, () -> "R");
        var roll = detail.getRolls().getFirst();
        var flaw = detail.getFlaws().getFirst();
        assertEquals(71L, roll.getId());
        assertEquals(72L, flaw.getId());
        assertFalse(new ObjectMapper().writeValueAsString(List.of(roll, flaw)).contains("rowExtensions"));
        verify(design).saveRows(eq(FabricQuality.resource), eq(1L), eq("rolls"), eq(detail.getRolls()),
                eq(java.util.Collections.singletonList(null)), eq(List.of(71L)), eq(false));
        verify(design).saveRows(eq(FabricQuality.resource), eq(1L), eq("flaws"), eq(detail.getFlaws()),
                eq(java.util.Collections.singletonList(null)), eq(List.of(72L)), eq(false));
        var out = new HashMap<String,Object>();
        service.project(FabricQuality, record, out);
        assertTrue(out.get("rolls").toString().contains("一厂"));
        assertTrue(out.get("flaws").toString().contains("轻微"));
        service.prepareSnapshot(out, Set.of("flaws.rowExtensions.grade", "rolls.rollNo"));
        assertInstanceOf(List.class, out.get("flaws"));
        assertInstanceOf(List.class, out.get("rolls"));
        var book = new InspectionWorkbookVO();
        book.setId(1L);
        service.fillWorkbook(FabricQuality, book, "flaws");
        assertEquals(72L, book.getFlaws().getFirst().getId());
        assertNull(book.getRolls());
        assertThrows(BusinessException.class, () -> service.fillWorkbook(SupplyKind.AccessoryQuality, book, "rolls"));
        when(fields.canView(FabricQuality.resource, "flaws")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.fillWorkbook(FabricQuality, book, "flaws"));
        assertThrows(BusinessException.class, () -> service.checkSnapshot(FabricQuality, Set.of("flaws.rowExtensions.grade")));
        when(fields.canView(FabricQuality.resource, "flaws")).thenReturn(true);
        service.save(FabricQuality, record, Map.of("flaws", "[]"), false, () -> "R");
        verify(design).saveRows(FabricQuality.resource, 1L, "flaws", List.of(), List.of(), List.of(), false);
        assertEquals(71L, detail.getRolls().getFirst().getId());
    }

    @Test
    void rejectsForeignOrDuplicateFlawKeys() {
        var detail = new InspectionDetailEntity();
        detail.setId(80L);
        var original = new InspectionDetailEntity.Flaw(null, "疵点", null, null, "1", null);
        original.setId(71L);
        when(dao.selectOne(any())).thenReturn(detail);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var flaw = """
                {"id":"71","flawName":"疵点","flawQuantity":"1"}
                """;
        for (var raw : List.of("[" + flaw + "," + flaw + "]", "[" + flaw.replace("71","72") + "]")) {
            detail.setFlaws(List.of(original));
            assertThrows(BusinessException.class, () -> service.save(SupplyKind.AccessoryQuality, sample(1),
                    Map.of("flaws", raw), false, () -> null));
        }
        verify(dao, never()).updateById(any(InspectionDetailEntity.class));
    }

    /** 同号旧客户端忽略新字段时保留，显式传空时清除。 */
    @Test
    void keepsDyeLotWhenLegacyClientSubmitsOnlyQuantities() {
        var ids = mock(SnowflakeIdGenerator.class);
        when(ids.nextLongId()).thenReturn(71L);
        ReflectionTestUtils.setField(service, "ids", ids);
        ReflectionTestUtils.setField(service, "design", mock(PageDesignService.class));
        var record = sample(1);
        var detail = new InspectionDetailEntity();
        detail.setId(42L);
        detail.setRolls(List.of(new Roll("A", "10", "0", "D1", "红", "0.03")));
        when(dao.selectOne(any())).thenReturn(detail);
        when(dao.updateById(any(InspectionDetailEntity.class))).thenReturn(1);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var raw = """
                [{"rollNo":"A","rollQuantity":"10","rollRejected":"0"}]
                """;
        service.save(FabricQuality, record, Map.of("rolls", raw), false, () -> null);
        assertEquals("D1", detail.getRolls().getFirst().getDyeLot());
        assertEquals("0.03", detail.getRolls().getFirst().getDeltaE());
        var clear = raw.replace("}]", ",\"dyeLot\":null,\"shade\":null,\"deltaE\":null}]");
        service.save(FabricQuality, record, Map.of("rolls", clear), false, () -> null);
        assertNull(detail.getRolls().getFirst().getDyeLot());
        assertNull(detail.getRolls().getFirst().getDeltaE());
        assertEquals(71L, detail.getRolls().getFirst().getId());
        verify(ids, times(1)).nextLongId();
    }

    /** 每日统计分别控制缸号、理化数量和理化超限数量。 */
    @Test
    void countsDistinctLotsWithinEachDocument() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "inspection"), InspectionDetailEntity.class);
        var row = sample(1);
        row.rejected = BigDecimal.ONE;
        var exempt = sample(2);
        exempt.inspectionType = "EXEMPT";
        var yesterday = sample(3);
        yesterday.bizDate = row.bizDate.minusDays(1);
        var detail = new InspectionDetailEntity();
        detail.setInspectionId(row.id);
        detail.setRolls(List.of(new Roll("R1", "5", "0", "A", "01", "0"),
                new Roll("R2", "5", "1", "A", "02", "0.3")));
        detail.setTests(List.of(new LabTest("强度", "N", "2", null, "1")));
        when(dao.selectList(any())).thenReturn(List.of(detail));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var rows = List.of(yesterday, row, exempt);
        var summary = service.statistics(FabricQuality, rows);
        assertEquals(List.of(new InspectionStatisticsVO("2026-12-28", 2, 1, 1, 1, 1, 1),
                new InspectionStatisticsVO("2026-12-27", 1, 0, 0, 0, 0, 0)), summary);
        when(fields.canView(FabricQuality.resource, "testMin")).thenReturn(false);
        when(fields.canView(FabricQuality.resource, "dyeLot")).thenReturn(false);
        assertEquals(new InspectionStatisticsVO("2026-12-28", 2, 1, 1, null, 1, null),
                service.statistics(FabricQuality, rows).getFirst());
    }
}
