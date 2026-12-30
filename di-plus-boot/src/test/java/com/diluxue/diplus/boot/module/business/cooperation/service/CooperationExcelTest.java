package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.CooperationController.Query;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationImportDTO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import jakarta.validation.Validation;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.buy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证字段裁剪、原文纠错、逐行扩展、跨页导出与同组只开一单。
 * @author Codex
 * @since 2026/12/28
 */
class CooperationExcelTest {
    private final CooperationService service = mock(CooperationService.class);
    private final PageDesignService design = mock(PageDesignService.class);
    private final CooperationExcelService writer = mock(CooperationExcelService.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 独立导入器避免测试之间复用权限或关联结果。 */
    private CooperationImporter importer;

    /** 执行流程：准备授权的款号、供应商 -> 创建真实模板校验器。 */
    @BeforeEach
    void setUp() {
        when(service.authorized(any(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(design.schema(anyString())).thenReturn(new Schema(1, List.of(), List.of(), null));
        when(service.options(buy, "supplierId", "001", null, null, null, null))
                .thenReturn(List.of(Map.of("label", "001 · 甲", "value", "100")));
        when(service.options(buy, "styleId", "K1", null, null, null, null))
                .thenReturn(List.of(Map.of("label", "K1 · 款一", "value", "200")));
        importer = new CooperationImporter(Validation.buildDefaultValidatorFactory().getValidator(),
                service, writer, fields, design).forKind(buy);
    }

    /** 执行流程：生成两条同组明细 -> 保留物理行号和含前导零的档案编码。 */
    private ExcelImportRequestDTO<CooperationImportDTO> request() {
        var input = new ExcelImportRequestDTO<CooperationImportDTO>();
        input.setRows(List.of(2, 9).stream().map(n -> {
            var row = new ExcelImportRowDTO<CooperationImportDTO>();
            row.setRowNumber(n);
            var data = new CooperationImportDTO();
            data.setGroupKey("A");
            data.setDate("2026-12-28");
            data.setDueDate("2027-01-01");
            data.setLineType("产出");
            data.setSupplierId("001");
            data.setStyleId("K1");
            data.setQuantity("0.00000011");
            row.setData(data);
            return row;
        }).toList());
        return input;
    }

    /** 执行流程：准备已选外购来源行 -> 允许原规格名或完整可见标签 -> 拒绝重名的原规格名。 */
    @Test
    void purchasedSkuNamesRequireOneAuthorizedOption() {
        // 入库先绑定仓库和来源，规格必须按已选款号查询。
        var kind = CooperationKind.buyin;
        when(service.options(kind, "sourceId", "WG01", null, null, null, null))
                .thenReturn(List.of(Map.of("label", "WG01", "value", "501")));
        when(service.options(kind, "warehouseId", "WH", null, null, null, null))
                .thenReturn(List.of(Map.of("label", "WH · 主仓", "value", "100")));
        when(service.options(kind, "sourceLineId", "WG01#1", 501L, null, null, null))
                .thenReturn(List.of(Map.of("label", "WG01#1", "value", "601", "styleId", "200", "styleName", "K1 · 款一")));
        when(service.options(kind, "styleId", "K1", null, null, null, null))
                .thenReturn(List.of(Map.of("label", "K1 · 款一", "value", "200")));
        // 旧模板保留原名称，当前模板也可复制带条码的完整可见标签。
        var sku = Map.<String, Object>of("label", "藏青 · S · 00071", "skuName", "藏青 · S", "value", "781");
        when(service.options(kind, "skuId", "藏青 · S", 200L, null, null, null)).thenReturn(List.of(sku));
        when(service.options(kind, "skuId", "藏青 · S · 00071", 200L, null, null, null)).thenReturn(List.of(sku));
        var input = request();
        for (var row : input.getRows()) {
            var data = row.getData();
            data.setDueDate(null);
            data.setSupplierId(null);
            data.setWarehouseId("WH");
            data.setSourceId("WG01");
            data.setSourceLineId("WG01#1");
            data.setSkuId(row.getRowNumber() == 2 ? "藏青 · S" : "藏青 · S · 00071");
        }
        assertEquals(2, importer.forKind(kind).importRows(input).getSavedCount());
        verify(writer).saveAll(eq(kind), argThat(batch -> batch.getFirst().getLines().stream()
                .allMatch(line -> "781".equals(line.getValues().get("skuId")))));
        // 同名无法确认唯一组合时，不得直接选择第一条。
        clearInvocations(writer);
        // 模拟上传新工作簿，使用请求独立的导入实例重新核对候选。
        importer = new CooperationImporter(Validation.buildDefaultValidatorFactory().getValidator(),
                service, writer, fields, design).forKind(kind);
        when(service.options(kind, "skuId", "藏青 · S", 200L, null, null, null)).thenReturn(List.of(sku,
                Map.of("label", "藏青 · S · 00072", "skuName", "藏青 · S", "value", "782")));
        importer.forKind(kind).importRows(input);
        verifyNoInteractions(writer);
    }

    /** 同一套装生产行分两张子件制单导入，不能跨制单命中生产行选项缓存。 */
    @Test
    void importProductionRowsUnderEachMps() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var kind = CooperationKind.process;
            var input = request();
            when(service.options(kind, "factoryId", "F1", null, null, null, null))
                    .thenReturn(List.of(Map.of("label", "F1 · 加工厂", "value", "110")));
            when(service.options(kind, "productionId", "P1", null, null, null, null))
                    .thenReturn(List.of(Map.of("label", "P1", "value", "220")));
            for (var record : input.getRows()) {
                var data = record.getData();
                var number = record.getRowNumber();
                data.setGroupKey("子款" + number);
                data.setSupplierId(null);
                data.setFactoryId("F1");
                data.setProductionId("P1");
                data.setMpsId("M" + number);
                data.setProductionLineId("P1 · 第1行 · 套装");
                data.setStyleId("K" + number);
                when(service.options(kind, "mpsId", data.getMpsId(), 220L, null, null, null))
                        .thenReturn(List.of(Map.of("label", data.getMpsId(), "value", "1" + number)));
                when(service.options(kind, "productionLineId", data.getProductionLineId(), 220L,
                        null, null, null, null, Long.valueOf("1" + number)))
                        .thenReturn(List.of(Map.of("label", data.getProductionLineId(), "value", "330",
                                "styleId", "2" + number, "styleName", data.getStyleId() + " · 套装内建款")));
            }
            assertEquals(2, importer.forKind(kind).importRows(input).getSavedCount());
            verify(service, times(2)).options(eq(kind), eq("productionLineId"), anyString(), eq(220L),
                    isNull(), isNull(), isNull(), isNull(), anyLong());
            verify(service, never()).options(eq(kind), eq("styleId"), anyString(), any(), any(), any(), any());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 执行流程：第一行动态值为零 -> 同一单据逐行保留动态列。 */
    @Test
    void groupRowsWithoutLosingExtensions() {
        var field = new Field("dyn_number", "克重", Kind.NUMBER, null, "rows.lines", true, false, true, true, true);
        when(design.schema(buy.resource)).thenReturn(new Schema(1, List.of(new Visible(field, true, false, List.of())), List.of(), null));
        var input = request();
        input.getRows().getFirst().getData().setRowExtensions("克重|0");
        input.getRows().getLast().getData().setRowExtensions("克重|12.50");
        var result = importer.importRows(input);
        assertEquals(2, result.getSavedCount());
        verify(writer).saveAll(eq(buy), argThat(batch -> batch.size() == 1
                && batch.getFirst().getValues().get("supplierId").equals("100")
                && batch.getFirst().getLines().size() == 2
                && batch.getFirst().getLines().getFirst().getRowExtensions().get("dyn_number").equals(List.of("0"))
                && batch.getFirst().getLines().getLast().getRowExtensions().get("dyn_number").equals(List.of("12.5"))));
    }

    /** 执行流程：核销只填损耗 -> 校验零合计与只读批次 -> 保留逐行原始精度。 */
    @Test
    void consumeAcceptsLossOnlyButNeverImportsLotIdentity() {
        var k = CooperationKind.consume;
        importer = importer.forKind(k);
        when(service.options(k, "sourceId", "LL01", null, null, null, null))
                .thenReturn(List.of(Map.of("label", "LL01", "value", "100")));
        when(service.options(k, "warehouseId", "WH", null, null, null, null))
                .thenReturn(List.of(Map.of("label", "WH · 原料仓", "value", "200")));
        when(service.options(k, "sourceLineId", "LL01 · 第1行", 100L, null, null, null))
                .thenReturn(List.of(Map.of("label", "LL01 · 第1行", "value", "101")));
        when(service.options(k, "materialId", "ML", null, null, null, null))
                .thenReturn(List.of(Map.of("label", "ML · 棉布", "value", "300")));
        var input = request();
        input.setRows(List.of(input.getRows().getFirst()));
        var data = input.getRows().getFirst().getData();
        data.setDueDate(null);
        data.setStyleId(null);
        data.setSupplierId(null);
        data.setSourceId("LL01");
        data.setWarehouseId("WH");
        data.setSourceLineId("LL01 · 第1行");
        data.setMaterialId("ML");
        data.setQuantity("0.00");
        data.setStockId("批次");
        assertThrows(BusinessException.class, () -> importer.importRows(input));
        data.setStockId(null);
        assertEquals(0, importer.importRows(input).getSavedCount());
        verifyNoInteractions(writer);
        data.setLossQuantity("0.00000011");
        assertEquals(1, importer.importRows(input).getSavedCount());
        verify(writer).saveAll(eq(k), argThat(batch -> "0.00000011".equals(
                batch.getFirst().getLines().getFirst().getValues().get("lossQuantity"))));
    }

    /** 执行流程：纠错请求伪造未授权单价 -> 拒绝整个批次。 */
    @Test
    void rejectHiddenCell() {
        when(fields.canEdit(buy.resource + "Create", "price")).thenReturn(false);
        assertFalse(importer.editableColumns().stream().anyMatch(column -> column.field().equals("price")));
        var input = request();
        input.getRows().getFirst().getData().setPrice("0");
        assertThrows(BusinessException.class, () -> importer.importRows(input));
        verifyNoInteractions(writer);
    }

    /** 执行流程：制造重名employee和同组差异 -> 返回全部原文，不写任何一单。 */
    @Test
    void rejectAmbiguousAndConflictingRows() {
        var input = request();
        when(service.options(buy, "employeeId", "同名", null, null, null, null))
                .thenReturn(List.of(Map.of("label", "同名", "value", "1"), Map.of("label", "同名", "value", "2")));
        input.getRows().getLast().getData().setEmployeeId("同名");
        input.getRows().getLast().getData().setRemark("同组差异");
        input.getRows().getLast().getData().setQuantity("-1");
        var result = importer.importRows(input);
        assertEquals(0, result.getSavedCount());
        assertEquals(2, result.getRows().size());
        assertEquals(9, result.getRows().getLast().getRowNumber());
        assertTrue(result.getRows().getLast().getInvalidFields().containsAll(List.of("employeeId", "groupKey", "remark", "quantity")));
        verifyNoInteractions(writer);
    }

    /** 重新分批导出时仍同时保留工序类型和精确工序，避免导出同厂其他加工单。 */
    @Test
    void exportRetainsExactProcessAndType() {
        var kind = CooperationKind.process;
        var input = new Query(3, 20, null, "APPROVED", null, null, null, 19L, null,
                null, null, null, null, null, "ANY", 27L);
        when(service.exportPage(eq(kind), any())).thenReturn(new CooperationVO.Listing(1,
                List.of(new CooperationVO(Map.of("id", "5", "number", "WX-5")))));
        new CooperationExcelService(service, design).export(kind, input);
        verify(service).exportPage(kind, new Query(1, 500, null, "APPROVED", null, null, null, 19L, null,
                null, null, null, null, null, "ANY", 27L));
    }

    /** 执行流程：跨页导出 -> 保留原筛选 -> 禁止隐藏明细及人员主键进入工作簿。 */
    @Test
    void exportAllFilteredPagesWithLabelsOnly() {
        when(service.authorized(buy, "lines")).thenReturn(false);
        var record = new CooperationVO(Map.of("id", "1", "employeeId", "1122334455", "employeeName", "甲",
                "lines", List.of(Map.of("price", "999"), Map.of("price", "111"))));
        when(service.exportPage(eq(buy), any())).thenReturn(new CooperationVO.Listing(2, List.of(record)),
                new CooperationVO.Listing(2, List.of(new CooperationVO(Map.of("id", "2", "employeeId", "99887766")))));
        var sort = new PageParam.HeaderSort();
        sort.setField("employeeName");
        sort.setAsc(false);
        var filter = new PageParam.HeaderFilter();
        filter.setField("status");
        filter.setValue("草稿");
        var query = new Query(4, 20, "K1", "DRAFT", "{}", null, 100L, null, 7L, null, null, null, List.of(filter), sort);
        var result = new CooperationExcelService(service, design).export(buy, query);
        assertEquals(2, result.rows().size());
        assertEquals("甲", result.rows().getFirst().get("employeeId"));
        assertEquals("", result.rows().getLast().get("employeeId"));
        assertFalse(result.rows().getFirst().containsKey("price"));
        verify(service).exportPage(buy, new Query(2, 500, "K1", "DRAFT", "{}", null, 100L, null, 7L, null, null, null,
                List.of(filter), sort));
    }
}
