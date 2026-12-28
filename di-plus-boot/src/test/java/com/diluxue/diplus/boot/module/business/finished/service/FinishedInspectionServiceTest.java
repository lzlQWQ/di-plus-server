package com.diluxue.diplus.boot.module.business.finished.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.finished.dao.FinishedInspectionDao;
import com.diluxue.diplus.boot.module.business.finished.domain.dto.FinishedInspectionDTO;
import com.diluxue.diplus.boot.module.business.finished.domain.entity.FinishedInspection;
import com.diluxue.diplus.boot.module.business.finished.domain.entity.FinishedInspectionLine;
import com.diluxue.diplus.boot.module.business.finished.domain.vo.FinishedInspectionExcelVO;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsData;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityPlanVO;
import com.diluxue.diplus.boot.module.business.quality.service.QualityPlanService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static com.diluxue.diplus.boot.module.business.finished.service.FinishedInspectionService.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 成品检验边界，不依赖共享数据库。 */
@ExtendWith(MockitoExtension.class)
class FinishedInspectionServiceTest {
    @Mock FieldAccess fields;
    @Mock MpsService mps;
    @Mock MpsLineDao mpsLines;
    @Mock TradeOrderDao production;
    @Mock QualityPlanService plans;
    @Mock FinishedInspectionDao inspections;
    @InjectMocks FinishedInspectionService service;

    /** 初始化实体元数据供受控查询解析列名，不连接数据库。 */
    @BeforeAll
    static void metadata() {
        for (var type : List.of(MpsLine.class, FinishedInspection.class, TradeOrderEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            }
        }
    }

    @Test
    void derivedValuesRequireBothOwnAndUnderlyingPermissions() {
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(mps.authorized("quantity")).thenReturn(true);
        assertTrue(service.authorized("passed"));
        assertTrue(service.authorized("goodQty"));
        assertTrue(service.authorized("availableQty"));
        when(fields.canView("finishedInspection", "badQty")).thenReturn(false);
        when(fields.canView("finishedInspection", "batchQty")).thenReturn(false);
        assertFalse(service.authorized("passed"));
        assertFalse(service.authorized("goodQty"));
        assertFalse(service.authorized("availableQty"));
        when(fields.canView("finishedInspection", "lines")).thenReturn(false);
        assertFalse(service.authorized("qualified"));
        assertFalse(service.authorized("note"));
    }

    @Test
    void readOnlyGrantsDoNotProvidePreviewOrApprovalRights() {
        var rights = mock(UserPermission.class);
        when(rights.getPermissionList()).thenReturn(List.of("quality:finished:query", "mps:order:query"));
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            var input = new FinishedInspectionDTO.Transition(1L, 0);
            for (var op : List.of("approve", "unapprove", "void")) {
                assertThrows(BusinessException.class, () -> service.transition(input, op));
            }
            assertThrows(BusinessException.class, () -> service.preview(1L, 2L, null, inspection().date));
            assertThrows(BusinessException.class, () -> service.preview(null, null, 1L, inspection().date));
            verifyNoInteractions(mps, mpsLines, inspections);
        }
    }

    @Test
    void previewUsesOrderCustomerAndHidesRemainingWhenRevoked() {
        var rights = mock(UserPermission.class);
        when(rights.getPermissionList()).thenReturn(List.of("quality:finished:query", "quality:finished:add",
                "mps:order:query", "quality:plan:query"));
        var mpsOrder = new MpsOrder();
        mpsOrder.id = 1L;
        mpsOrder.productionId = 100L;
        mpsOrder.version = 2;
        var line = new MpsLine();
        line.id = 2L;
        line.quantity = BigDecimal.TEN;
        var order = new TradeOrderEntity();
        order.setPartyId(9L);
        var plan = new QualityPlanVO();
        plan.setId(77L);
        plan.setName("客户方案");
        var date = inspection().date;
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(mps.authorized(anyString())).thenReturn(true);
            when(mps.get(1L, false)).thenReturn(mpsOrder);
            when(mps.execution(1L, 100L, false)).thenReturn(List.of(line));
            when(mpsLines.selectOne(any())).thenReturn(line);
            when(production.selectOne(any())).thenReturn(order);
            when(plans.match("FINISHED", 9L, date)).thenReturn(plan);
            when(plans.history(77L)).thenReturn(plan);
            when(inspections.selectList(any())).thenReturn(List.of(inspection()));
            var result = service.preview(1L, 2L, null, date);
            assertEquals("77", result.get("planId"));
            assertEquals("客户方案", result.get("planName"));
            assertEquals(2, result.get("mpsVersion"));
            assertEquals(4, result.get("availableQty"));
            assertEquals(4, result.get("batchQty"));
            when(fields.canView("finishedInspection", "availableQty")).thenReturn(false);
            var filtered = service.preview(1L, 2L, null, date);
            assertFalse(filtered.containsKey("availableQty"));
            assertFalse(filtered.containsKey("batchQty"));
        }
    }

    /** 10 件配码，送检 6 件，抽查 4 件。 */
    private static FinishedInspection inspection() {
        var doc = new FinishedInspection();
        doc.date = LocalDate.of(2026, 12, 28);
        doc.lineQuantity = BigDecimal.TEN;
        doc.batchQty = 6;
        doc.inspectionQty = 4;
        doc.badQty = 0;
        doc.lines = List.of();
        return doc;
    }

    @Test
    void coverageAndActualInspectionAreIndependent() {
        var doc = inspection();
        calculate(doc);
        assertEquals(4, doc.goodQty);
        assertTrue(doc.passed);
        doc.badQty = 1;
        assertThrows(BusinessException.class, () -> calculate(doc));
        doc.defect = "跳线";
        calculate(doc);
        assertEquals(3, doc.goodQty);
        assertFalse(doc.passed);
        assertEquals(6, doc.batchQty);
        assertEquals(BigDecimal.TEN, doc.lineQuantity);
    }

    @Test
    void countsCannotExceedTheirOwnParentQuantity() {
        var doc = inspection();
        doc.defect = "超限测试";
        for (int value : List.of(0, 11)) {
            doc.batchQty = value;
            assertThrows(BusinessException.class, () -> calculate(doc));
        }
        doc.batchQty = 6;
        for (int value : List.of(0, 7)) {
            doc.inspectionQty = value;
            assertThrows(BusinessException.class, () -> calculate(doc));
        }
        doc.inspectionQty = 4;
        for (int value : List.of(-1, 5)) {
            doc.badQty = value;
            assertThrows(BusinessException.class, () -> calculate(doc));
        }
    }

    @Test
    void balanceUsesBatchNotSamplesAndNeverReturnsNegativeHistory() {
        var doc = inspection();
        assertEquals(BigDecimal.valueOf(4), balance(BigDecimal.TEN, List.of(doc)));
        assertEquals(BigDecimal.ZERO, balance(BigDecimal.TEN, List.of(doc, inspection())));
        assertEquals(BigDecimal.TEN, balance(BigDecimal.TEN, List.of()));
    }

    @Test
    void technicalFailureRequiresExplanationEvenWithNoDefectivePieces() {
        var doc = inspection();
        var row = new FinishedInspectionLine();
        row.qualified = false;
        doc.lines = List.of(row);
        assertThrows(BusinessException.class, () -> calculate(doc));
        doc.defect = "工艺偏差";
        calculate(doc);
        assertFalse(doc.passed);
        doc.status = "APPROVED";
        assertEquals(4, limit(doc, doc.date));
    }

    @Test
    void reinspectionRequiresApprovedFailedParentAndValidDate() {
        var doc = inspection();
        doc.status = "APPROVED";
        doc.passed = true;
        assertThrows(BusinessException.class, () -> limit(doc, doc.date));
        doc.passed = false;
        doc.badQty = 2;
        assertThrows(BusinessException.class, () -> limit(doc, doc.date.minusDays(1)));
        assertEquals(2, limit(doc, doc.date.plusDays(1)));
        for (String status : List.of("DRAFT", "VOID")) {
            doc.status = status;
            assertThrows(BusinessException.class, () -> limit(doc, doc.date));
        }
    }

    @Test
    void reinspectionRetainsOnlyTrustedStandards() {
        var row = new FinishedInspectionLine();
        row.id = 121L;
        row.inspectionId = 9L;
        row.kind = "SIZE";
        row.sourceKey = "SIZE-1";
        row.standard = "40";
        row.tolerance = BigDecimal.ONE;
        row.note = "上轮说明";
        row.actual = BigDecimal.valueOf(55);
        row.qualified = false;
        row.rowExtensions = Map.of("X", List.of("旧"));
        var next = repeat(List.of(row)).getFirst();
        assertEquals("SIZE-1", next.sourceKey);
        assertEquals("40", next.standard);
        assertEquals(BigDecimal.ONE, next.tolerance);
        assertNull(next.id);
        assertNull(next.inspectionId);
        assertNull(next.note);
        assertNull(next.actual);
        assertNull(next.qualified);
        assertNull(next.rowExtensions);
        assertFalse(row.qualified);
    }

    @Test
    void measurementIncludesBoundaryOnBothSides() {
        var row = new FinishedInspectionLine();
        row.standard = "40";
        row.tolerance = BigDecimal.ONE;
        assertThrows(BusinessException.class, () -> measured(row));
        for (String value : List.of("39", "40.00", "41")) {
            row.actual = new BigDecimal(value);
            assertTrue(measured(row));
        }
        for (String value : List.of("38.99999999", "41.00000001")) {
            row.actual = new BigDecimal(value);
            assertFalse(measured(row));
        }
    }

    @Test
    void technicalRowsAreSelectedBySizeAndProductionLine() {
        var row = new MpsLine();
        row.productionLineId = 20L;
        row.quantity = BigDecimal.TEN;
        var sizes = List.of(new MpsData.Measurement("胸围", "平量", "M", BigDecimal.TEN, BigDecimal.ONE),
                new MpsData.Measurement("腰围", "平量", "L", BigDecimal.TEN, null));
        var materials = List.of(material(20L), material(21L));
        var data = new MpsData(materials, sizes, List.of(new MpsData.Craft("前片", "平整")), null, null);
        var result = capture(data, row, Set.of("M"));
        assertEquals(List.of("SIZE-1", "MATERIAL-2", "CRAFT-3"), result.stream().map(i -> i.sourceKey).toList());
        assertTrue(result.getFirst().label.contains("胸围"));
        assertEquals(20L, result.get(1).materialId);
        assertEquals("平整", result.getLast().standard);
        assertTrue(capture(null, row, Set.of()).isEmpty());
    }

    @Test
    void childSizeUsesSourceProductionLineEvenWhenSkuChangesSize() {
        var row = new MpsLine();
        row.productionLineId = 20L;
        row.setItemId = 10L;
        row.sizeName = "L";
        var requirements = List.of(
                new MpsData.Measurement("胸围", "平量", "M", BigDecimal.TEN, BigDecimal.ONE, List.of(20L)),
                new MpsData.Measurement("腰围", "平量", "L", BigDecimal.ONE, null, List.of(21L)));
        var data = new MpsData(List.of(), requirements, List.of(), null, null);
        var result = capture(data, row, Set.of("L"));
        assertEquals(1, result.size());
        assertTrue(result.getFirst().label.contains("胸围"));
    }

    private static MpsData.Material material(long key) {
        return new MpsData.Material(key, key, false, "ML-01", "面料", null, null, "大身",
                null, null, null, null, BigDecimal.ONE, BigDecimal.ZERO, List.of(key));
    }

    @Test
    void imageReferencesMustBeDistinctPositiveLongs() {
        assertEquals(List.of(12L, 13L), imageIds("12,13"));
        assertTrue(imageIds("").isEmpty());
        for (String values : List.of("0", "1,1", "1,", "-2", "9223372036854775808", "1,2,3,4,5,6,7,8,9,10")) {
            assertThrows(BusinessException.class, () -> imageIds(values));
        }
    }

    @Test
    void sameValuesDoNotTriggerUpdatesButExplicitClearDoes() {
        var before = inspection();
        var after = inspection();
        after.remark = "";
        assertFalse(headerChanged(before, after));
        before.remark = "待确认";
        assertTrue(headerChanged(before, after));
        var oldLine = new FinishedInspectionLine();
        oldLine.actual = new BigDecimal("40.00000000");
        var newLine = new FinishedInspectionLine();
        newLine.actual = new BigDecimal("40");
        assertFalse(lineChanged(oldLine, newLine));
        newLine.actual = new BigDecimal("40.1");
        assertTrue(lineChanged(oldLine, newLine));
    }

    @Test
    void draftOnlyTransitionsAndVoidIsTerminal() {
        assertEquals("APPROVED", next("DRAFT", "approve"));
        assertEquals("DRAFT", next("APPROVED", "unapprove"));
        assertEquals("VOID", next("DRAFT", "void"));
        assertThrows(BusinessException.class, () -> next("APPROVED", "void"));
        assertThrows(BusinessException.class, () -> next("APPROVED", "approve"));
        assertThrows(BusinessException.class, () -> next("VOID", "unapprove"));
    }

    @Test
    void exportUsesDistinctLabelsAndDoesNotMultiplyCoverageOrExposeImages() {
        Map<String, Object> doc = Map.of("number", "QC1", "mpsNo", "M1", "lineQuantity", "10",
                "batchQty", 6, "inspectionQty", 4, "defectImages", "999", "defect", "受限",
                "lines", List.of(Map.of("kind", "SIZE"), Map.of("kind", "CRAFT")));
        var result = FinishedInspectionExcelVO.assemble(List.of(doc), List.of(), key -> !"defect".equals(key));
        var titles = result.columns().stream().map(column -> column.title()).toList();
        assertTrue(titles.containsAll(List.of("检验单号", "制单号", "配码件数", "送检件数", "实检件数")));
        assertEquals(2, result.rows().size());
        assertEquals("6", result.rows().getFirst().get("batchQty"));
        assertFalse(result.rows().getLast().containsKey("batchQty"));
        assertEquals("工艺", result.rows().getLast().get("kind"));
        assertTrue(result.rows().stream().noneMatch(row -> row.containsKey("defectImages") || row.containsKey("defect")));
    }
}
