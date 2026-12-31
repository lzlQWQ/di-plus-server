package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityCriterionEntity;
import com.diluxue.diplus.boot.module.business.quality.service.QualityCriterionService;
import com.diluxue.diplus.boot.module.business.supply.dao.InspectionDetailDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Flaw;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.LabTest;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Roll;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.AqlVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 规则预览、临界值、历史配置与明细授权回归。 */
class InspectionDetailTest {
    private final InspectionDetailDao dao = mock(InspectionDetailDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final InspectionDetailService service = new InspectionDetailService(dao, fields, new ObjectMapper());

    /** 保存数值选用行 -> 校验稳定键和长主键 -> 拒绝重复来源、缺失版本或错用级别。 */
    @Test
    void numericCriterionRetainsSourceAndVersionOnCreate() {
        // 复用真实明细解析和替换逻辑，隔离参数、扩展列和写库。
        var criteria = mock(QualityCriterionService.class);
        var ids = mock(SnowflakeIdGenerator.class);
        ReflectionTestUtils.setField(service, "criteria", criteria);
        ReflectionTestUtils.setField(service, "ids", ids);
        ReflectionTestUtils.setField(service, "design", mock(PageDesignService.class));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(criteria.canSelectItems()).thenReturn(true);
        when(ids.nextLongId()).thenReturn(87L);
        when(dao.insert(any(InspectionDetailEntity.class))).thenReturn(1);
        // 前端内部的 JSON 字符串以原精度传递标识，零版本可正常创建。
        long key = 9007199254740993012L;
        when(criteria.verifyItems(Map.of(key, 0))).thenReturn(Map.of(key, "硬度"));
        when(criteria.verifyLevels(Set.of(key))).thenReturn(Map.of());
        var raw = "{\"criterionId\":\"9007199254740993012\",\"criterionVersion\":\"0\",\"testName\":\"硬度\",\"testMin\":\"1\",\"testValue\":\"2\"}";
        service.save(SupplyKind.FabricQuality, sample(), Map.of("tests", "[" + raw + "]"), true, () -> null);
        // 写入的行键独立于引用主键，按稳定键处理后续动态列更新。
        var stored = ArgumentCaptor.forClass(InspectionDetailEntity.class);
        verify(dao).insert(stored.capture());
        var saved = stored.getValue().getTests().getFirst();
        assertEquals(87L, saved.getId());
        assertEquals(key, saved.getCriterionId());
        assertEquals(0, saved.getCriterionVersion());
        // 重复选用或条件不匹配时不应触发第二次写库。
        for (var invalid : List.of(raw + "," + raw, raw.replace("\"criterionVersion\":\"0\",", ""),
                raw.replace("\"testMin\":\"1\",\"testValue\":\"2\"", "\"levelValues\":\"A\",\"levelAccepted\":\"A\",\"levelActual\":\"A\""))) {
            assertThrows(BusinessException.class, () -> service.save(SupplyKind.FabricQuality, sample(),
                    Map.of("tests", "[" + invalid + "]"), true, () -> null));
        }
        verify(dao, times(1)).insert(any(InspectionDetailEntity.class));
    }

    /** 构造零版本长主键关联 -> 复核双侧授权 -> 覆盖提交时名称、合格等级和来源撤权的变化。 */
    @Test
    void linkedTestRechecksSourceOnApprovalAndPreventsHiddenDeletion() {
        // 来源参数服务不修改业务单据，测试固定一项合格级别。
        var criteria = mock(QualityCriterionService.class);
        ReflectionTestUtils.setField(service, "criteria", criteria);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(criteria.canSelectItems()).thenReturn(true);
        // 长主键与旧单稳定行键分开保存。
        long key = 9007199254740993012L;
        var level = new QualityCriterionEntity();
        level.setName("甲");
        level.setAccepted(true);
        when(criteria.verifyItems(Map.of(key, 0))).thenReturn(Map.of(key, "色牢度"));
        when(criteria.verifyLevels(Set.of(key))).thenReturn(Map.of(key, List.of(level)));
        // 由审核入口重取保存明细，不能使用请求传入的临时判定。
        var detail = new InspectionDetailEntity();
        var test = new LabTest();
        test.setCriterionId(key);
        test.setCriterionVersion(0);
        test.setTestName("色牢度");
        test.setLevelValues("甲");
        test.setLevelAccepted("甲");
        test.setLevelActual("甲");
        detail.setTests(List.of(test));
        when(dao.selectOne(any())).thenReturn(detail);
        // 关联项目在页面展示时保留完整主键和零版本。
        var row = sample();
        row.kind = SupplyKind.AccessoryQuality.name();
        row.aqlSample = 20;
        row.aqlAc = 1;
        row.aqlRe = 2;
        var output = new HashMap<String, Object>();
        service.project(SupplyKind.AccessoryQuality, row, output);
        assertTrue(output.get("tests").toString().contains("\"criterionId\":\"9007199254740993012\""));
        assertTrue(output.get("tests").toString().contains("\"criterionVersion\":\"0\""));
        service.verifySaved(row, () -> null);
        // 参数级别独立变更时，旧项目版本仍相同，也不能按旧标准通过审核。
        level.setAccepted(false);
        assertThrows(BusinessException.class, () -> service.verifySaved(row, () -> null));
        level.setAccepted(true);
        test.setTestName("改写名称");
        assertThrows(BusinessException.class, () -> service.verifySaved(row, () -> null));
        // 参数查询权撤销后，原值不可见、不可删除、不可外发和审核。
        when(criteria.canSelectItems()).thenReturn(false);
        service.project(SupplyKind.AccessoryQuality, row, output);
        assertEquals("[{}]", output.get("tests"));
        assertThrows(BusinessException.class, () -> service.prepareSnapshot(output, Set.of("tests")));
        assertThrows(BusinessException.class, () -> service.verifySaved(row, () -> null));
        assertThrows(BusinessException.class, () -> service.save(SupplyKind.AccessoryQuality, row, Map.of("tests", "[]"), false, () -> null));
        verify(dao, never()).updateById(any(InspectionDetailEntity.class));
    }

    /** 原单重提明细 -> 检查旧客户端省略引用、非法版本和越权换绑 -> 验证未发生写入。 */
    @Test
    void identityCannotBeSilentlyClearedOrReplaced() {
        // 保留绑定行，模拟版本零已被选用。
        var criteria = mock(QualityCriterionService.class);
        ReflectionTestUtils.setField(service, "criteria", criteria);
        when(criteria.canSelectItems()).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(criteria.verifyItems(Map.of(23L, 0))).thenReturn(Map.of(23L, "硬度"));
        var detail = new InspectionDetailEntity();
        var test = new LabTest("硬度", null, "1", null, "2");
        test.setId(81L);
        test.setCriterionId(23L);
        test.setCriterionVersion(0);
        detail.setTests(List.of(test));
        when(dao.selectOne(any())).thenReturn(detail);
        // 省略主键和版本仍按旧项目核验，不能把它改成任意名称。
        for (var source : List.of("", "\"criterionId\":\"23\",", "\"criterionId\":\"25\",\"criterionVersion\":\"0\",",
                "\"criterionId\":\"23\",\"criterionVersion\":\"1\",")) {
            // 每次都按原明细重新送入。
            detail.setTests(List.of(test));
            var raw = "[{\"id\":\"81\"," + source + "\"testName\":\"硬度二\",\"testMin\":\"1\",\"testValue\":\"2\"}]";
            assertThrows(BusinessException.class, () -> service.save(SupplyKind.FabricQuality, sample(), Map.of("tests", raw), false, () -> null));
        }
        // 只有旧客户端省略引用的场景会进入来源批量检查。
        verify(criteria).verifyItems(Map.of(23L, 0));
        verify(dao, never()).updateById(any(InspectionDetailEntity.class));
    }

    private static SupplyRecord sample() {
        var row = new SupplyRecord();
        row.id = 1L;
        row.inspectionType = "SAMPLE";
        row.samplingLevel = "II";
        row.qualityLevel = "2.5";
        row.quantity = new BigDecimal("100.0000000000");
        row.sampleQuantity = new BigDecimal("20");
        row.rejected = BigDecimal.ONE;
        return row;
    }

    @Test
    void rejectUnsupportedQuantitiesAndOverlappingRules() {
        for (String invalid : List.of("1", "3.5", "100000000")) {
            assertThrows(BusinessException.class, () -> service.rule(new BigDecimal(invalid), "II", "2.5"));
        }
        verifyNoInteractions(dao);
        when(dao.matchRule(2, "III", "2.5")).thenReturn(List.of(new AqlVO(3, 0, 1)));
        assertThrows(BusinessException.class, () -> service.rule(BigDecimal.TWO, "III", "2.5"));
        var rule = new AqlVO(20, 1, 2);
        when(dao.matchRule(100, "II", "2.5")).thenReturn(List.of(rule, rule));
        assertThrows(BusinessException.class, () -> service.rule(sample().quantity, "II", "2.5"));
    }

    @Test
    void malformedThresholdsAreBusinessErrorsBeforeUnboxing() {
        for (var rule : List.of(new AqlVO(null, 1, 2), new AqlVO(20, null, 2), new AqlVO(20, 1, null),
                new AqlVO(20, 1, 3), new AqlVO(20, 20, 21), new AqlVO(20, Integer.MAX_VALUE, Integer.MIN_VALUE))) {
            when(dao.matchRule(100, "II", "2.5")).thenReturn(List.of(rule));
            assertThrows(BusinessException.class, () -> service.rule(sample().quantity, "II", "2.5"));
        }
    }

    @Test
    void approvalVerifiesFrozenThresholdsEvenWithoutDetailRowsAndKeepsManualHistory() {
        var row = sample();
        row.kind = SupplyKind.AccessoryQuality.name();
        row.aqlSample = 20;
        row.aqlAc = 1;
        row.aqlRe = 2;
        service.verifySaved(row, () -> null);
        assertEquals("接收", InspectionDetailService.result(row));
        row.rejected = BigDecimal.TWO;
        service.verifySaved(row, () -> null);
        assertEquals("拒收", InspectionDetailService.result(row));
        for (String invalid : List.of("-1", "1.25", "21")) {
            row.rejected = new BigDecimal(invalid);
            assertNull(InspectionDetailService.result(row));
            assertThrows(BusinessException.class, () -> service.verifySaved(row, () -> null));
        }
        row.rejected = BigDecimal.ONE;
        row.aqlRe = 3;
        assertNull(InspectionDetailService.result(row));
        assertThrows(BusinessException.class, () -> service.verifySaved(row, () -> null));
        assertThrows(BusinessException.class, () -> service.configure(SupplyKind.AccessoryQuality, row, sample()));
        row.aqlRe = null;
        assertNull(InspectionDetailService.result(row));
        assertThrows(BusinessException.class, () -> service.verifySaved(row, () -> null));
        row.aqlRe = 2;
        row.sampleQuantity = BigDecimal.TEN;
        assertThrows(BusinessException.class, () -> service.verifySaved(row, () -> null));
        row.samplingLevel = row.qualityLevel = null;
        assertThrows(BusinessException.class, () -> service.verifySaved(row, () -> null));
        row.aqlSample = row.aqlAc = row.aqlRe = null;
        service.verifySaved(row, () -> null);
        assertNull(InspectionDetailService.result(row));
        verify(dao, never()).matchRule(anyInt(), anyString(), anyString());
        verify(dao, never()).versionRule(anyInt(), anyString(), anyString(), any());
    }

    @Test
    void exactThresholdsAndNoReratingAfterEditingAnUnrelatedField() {
        var row = sample();
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(dao.matchRule(100, "II", "2.5")).thenReturn(List.of(new AqlVO(20, 1, 2)));
        service.configure(SupplyKind.AccessoryQuality, row, null);
        assertEquals("接收", InspectionDetailService.result(row));
        row.rejected = BigDecimal.TWO;
        service.configure(SupplyKind.AccessoryQuality, row, sample());
        assertEquals("拒收", InspectionDetailService.result(row));
        verify(dao, times(1)).matchRule(100, "II", "2.5");
        row.sampleQuantity = BigDecimal.TEN;
        assertThrows(BusinessException.class, () -> service.configure(SupplyKind.AccessoryQuality, row, sample()));
        row.samplingLevel = null;
        assertThrows(BusinessException.class, () -> service.configure(SupplyKind.AccessoryQuality, row, sample()));
        row.qualityLevel = null;
        service.configure(SupplyKind.AccessoryQuality, row, sample());
        assertNull(row.aqlRe);
    }

    @Test
    void verifyRollSourceTotalsDuplicatesAndFileMembership() {
        var row = sample();
        var detail = new InspectionDetailEntity();
        row.defectImages = "10,20";
        detail.setRolls(List.of(new Roll("R1", "20", "1")));
        detail.setFlaws(List.of(new Flaw("R1", "破洞", "1米", "2", "1", "10")));
        InspectionDetailService.validate(row, detail, "R1");
        assertThrows(BusinessException.class, () -> InspectionDetailService.validate(row, detail, "R2"));
        row.defectImages = "20";
        assertThrows(BusinessException.class, () -> InspectionDetailService.validate(row, detail, null));
        detail.setFlaws(List.of());
        detail.setRolls(List.of(new Roll("R1", "10", "1"), new Roll("R1", "10", "0")));
        assertThrows(BusinessException.class, () -> InspectionDetailService.validate(row, detail, null));
        detail.setRolls(List.of(new Roll("R1", "10", "1"), new Roll("R2", "10", "0")));
        InspectionDetailService.validate(row, detail, null);
        row.rejected = BigDecimal.ZERO;
        assertThrows(BusinessException.class, () -> InspectionDetailService.validate(row, detail, null));
    }

    @Test
    void savedRollUsesBothRateDirectionsAndRechecksSourceOnApproval() {
        var detail = new InspectionDetailEntity();
        var roll = new Roll("Z1", "20", "1");
        detail.setRolls(List.of(roll));
        when(dao.selectOne(any())).thenReturn(detail);
        roll.setSupplierUnit("公斤");
        roll.setInputUnit("MATERIAL");
        roll.setRateMode("0");
        roll.setRollRate("3");
        roll.setSupplierMeasured("6.6667");
        service.verifySaved(sample(), () -> "Z1");
        assertThrows(BusinessException.class, () -> service.verifySaved(sample(), () -> "Z2"));
        roll.setInputUnit("SUPPLIER");
        assertThrows(BusinessException.class, () -> service.verifySaved(sample(), () -> "Z1"));
        roll.setRateMode("1");
        roll.setSupplierMeasured("60");
        service.verifySaved(sample(), () -> "Z1");
        for (var invalid : List.of("0", "-3", "1E-4", "3.00000000001", "")) {
            roll.setRollRate(invalid);
            assertThrows(BusinessException.class, () -> service.verifySaved(sample(), () -> "Z1"));
        }
        roll.setRollRate("3");
        roll.setColorLight("蓝".repeat(65));
        assertThrows(BusinessException.class, () -> service.verifySaved(sample(), () -> "Z1"));
        var kind = SupplyKind.FabricQuality;
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView(kind.resource, "rollRate")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.checkSnapshot(kind, java.util.Set.of("rolls")));
        assertThrows(BusinessException.class, () -> service.save(kind, sample(), Map.of("rolls", "[]"), false, () -> null));
    }

    @Test
    void levelResultRequiresAuthorizedValuesAndExactMembership() {
        var item = new LabTest();
        item.setTestName("耐水色牢度");
        item.setLevelValues("A,B，C");
        item.setLevelAccepted("A, B");
        item.setLevelActual("B");
        var detail = new InspectionDetailEntity();
        detail.setTests(List.of(item));
        InspectionDetailService.validate(sample(), detail, null);
        assertTrue(InspectionDetailService.passes(item));
        item.setLevelActual("C");
        assertFalse(InspectionDetailService.passes(item));
        when(dao.selectOne(any())).thenReturn(detail);
        var kind = SupplyKind.AccessoryQuality;
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var projected = new HashMap<String,Object>();
        service.project(kind, sample(), projected);
        assertTrue(projected.get("tests").toString().contains("不合格"));
        when(fields.canView(kind.resource, "levelAccepted")).thenReturn(false);
        service.project(kind, sample(), projected);
        assertFalse(projected.get("tests").toString().contains("testResult"));
        assertFalse(projected.get("tests").toString().contains("levelAccepted"));
        assertThrows(BusinessException.class, () -> service.checkSnapshot(kind, java.util.Set.of("tests")));
        for (var invalid : List.of("A,B", "A,,B,C", "A,A,B,C", "A,B,C,", "B,C", "A,B,C," + "x".repeat(33))) {
            item.setLevelValues(invalid);
            assertThrows(BusinessException.class, () -> InspectionDetailService.validate(sample(), detail, null));
        }
        item.setLevelValues("A,B,C");
        item.setTestValue("1");
        assertThrows(BusinessException.class, () -> InspectionDetailService.validate(sample(), detail, null));
    }

    @Test
    void hiddenColumnCannotLeakOrBeErasedByReplacingGroup() {
        var row = sample();
        var detail = new InspectionDetailEntity();
        var kind = SupplyKind.FabricQuality;
        detail.setRolls(List.of(new Roll("Z1", "20", "1")));
        when(dao.selectOne(any())).thenReturn(detail);
        when(fields.canView(kind.resource, "rolls")).thenReturn(true);
        when(fields.canView(kind.resource, "rollNo")).thenReturn(true);
        var projected = new HashMap<String,Object>();
        service.project(kind, row, projected);
        assertEquals("[{\"rollNo\":\"Z1\"}]", projected.get("rolls"));
        assertThrows(BusinessException.class, () -> service.save(kind, row, Map.of("rolls", "[]"), false, () -> null));
        verify(dao, never()).updateById(any(InspectionDetailEntity.class));
    }

    @Test
    void switchingSourceRequiresExplicitRowsAndWebhookRequiresAllColumns() {
        var detail = new InspectionDetailEntity();
        detail.setRolls(List.of(new Roll("Z1", "20", "1")));
        when(dao.selectOne(any())).thenReturn(detail);
        assertThrows(BusinessException.class, () -> service.checkTransfer(1L, Map.of()));
        service.checkTransfer(1L, Map.of("rolls", "[]"));
        var kind = SupplyKind.FabricQuality;
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        service.checkSnapshot(kind, java.util.Set.of("rolls", "flaws"));
        when(fields.canView(kind.resource, "defectImages")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.checkSnapshot(kind, java.util.Set.of("flaws")));
        service.checkSnapshot(kind, java.util.Set.of("rolls"));
    }

    @Test
    void strictValidationRejectsMalformedNestedInput() {
        for (String malformed : List.of("null", "[null]", "[{\"spoofed\":1}]", "[] []", "{}")) {
            assertThrows(BusinessException.class, () -> service.save(SupplyKind.FabricQuality, sample(),
                    Map.of("rolls", malformed), true, () -> null));
        }
    }
}
