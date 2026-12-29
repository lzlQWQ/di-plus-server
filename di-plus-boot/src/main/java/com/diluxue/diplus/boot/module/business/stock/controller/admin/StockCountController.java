package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockCountImportDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO.ScanBatch;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockCountImporter;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 盘点专用批次、打印和工作簿入口，审核、过账和冲销仍由库存单据统一处理。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/stock/count")
@Tag(name = "库存盘点单")
@RequiredArgsConstructor
@OperateLog(recordResponseData = false)
public class StockCountController {
    private final StockService service;
    private final ObjectProvider<StockCountImporter> importers;

    /** 仓库不可省略，其他条件只在有对应列和来源权限时使用。 */
    public record Selection(@Positive @NotNull Long warehouseId, @Size(max = 255) String keyword,
                            @Pattern(regexp = "fabric|accessory|finished") String goods,
                            @Size(max = 255) String bin, @Size(max = 255) String color, @Size(max = 255) String po) {}

    /** 按条件取得全部授权批次。 */
    @GetMapping("/collection")
    @Operation(summary = "按条件选择全部盘点批次")
    @SaCheckPermission(value = {"stock:count:query", "stock:count:collect"}, type = "admin")
    public ResponseDTO<List<Map<String, Object>>> queryCollection(@Valid @ModelAttribute Selection selection) {
        return ResponseDTO.ok(service.countCollection(selection));
    }

    /** 识别当前仓库已启用的匹号或入库码。 */
    @GetMapping("/scan")
    @Operation(summary = "扫码盘点卷匹或入库批次")
    @SaCheckPermission(value = {"stock:count:query", "stock:count:scan"}, type = "admin")
    public ResponseDTO<List<Map<String, Object>>> queryBarcode(@RequestParam @Positive Long warehouseId,
            @RequestParam @NotBlank @Size(max = 160) String code) {
        return ResponseDTO.ok(service.countScan(warehouseId, code, false));
    }

    /** 逐批复核整框授权。 */
    @GetMapping("/frame-scan")
    @Operation(summary = "按框码选择整框盘点批次")
    @SaCheckPermission(value = {"stock:count:query", "stock:count:scanFrame", "stock:frame:query"}, type = "admin")
    public ResponseDTO<List<Map<String, Object>>> queryFrame(@RequestParam @Positive Long warehouseId,
            @RequestParam @NotBlank @Size(max = 160) String code) {
        return ResponseDTO.ok(service.countScan(warehouseId, code, true));
    }

    /** 接收扫码清单 -> 生成与输入逐项对应的盘点预览，失效码整批拒绝。 */
    @PostMapping("/scan-previews")
    @Operation(summary = "生成盘点批量条码预览")
    @SaCheckPermission(value = {"stock:count:query", "stock:count:scan"}, type = "admin")
    public ResponseDTO<List<List<StockVO>>> createScanPreview(@Valid @RequestBody ScanBatch input) {
        // 只传查询条件，实盘量在保存草稿时单独校验。
        return ResponseDTO.ok(service.previewScans(StockKind.count, input, false));
    }

    /** 接收多个框码 -> 按框生成盘点批次与流水界标，任一失权整批拒绝。 */
    @PostMapping("/frame-previews")
    @Operation(summary = "生成盘点批量整框预览")
    @SaCheckPermission(value = {"stock:count:query", "stock:count:scanFrame", "stock:frame:query"}, type = "admin")
    public ResponseDTO<List<List<StockVO>>> createFramePreview(@Valid @RequestBody ScanBatch input) {
        // 整框必须覆盖空余额批次，不能套用出库规则。
        return ResponseDTO.ok(service.previewScans(StockKind.count, input, true));
    }

    /** 打印不采用浏览器草稿。 */
    @GetMapping("/{id}/print")
    @Operation(summary = "读取盘点专用打印表")
    @SaCheckPermission(value = {"stock:count:query", "stock:count:print"}, type = "admin")
    public ResponseDTO<StockVO> queryPrint(@PathVariable Long id) {
        return ResponseDTO.ok(service.countSheet(id, false));
    }

    /** 取得已保存的草稿明细并输出可回写工作簿。 */
    @GetMapping("/{id}/workbook/import-template")
    @Operation(summary = "下载盘点实盘工作簿")
    @SaCheckPermission(value = {"stock:count:query", "stock:count:export"}, type = "admin")
    public void downloadTemplate(@PathVariable Long id, HttpServletResponse response) throws IOException {
        var workbook = importers.getObject().template(id);
        ExcelUtil.exportExcelWithDynamicColumns(response, "盘点实盘工作簿.xlsx", null, workbook.rows(), workbook.columns());
    }

    /** 校验工作簿后只回写相同版本盘点单上的实盘数量。 */
    @PostMapping("/{id}/workbook/imports/excel")
    @RepeatSubmit
    @Operation(summary = "回写实盘工作簿")
    @SaCheckPermission(value = {"stock:count:query", "stock:count:import", "stock:count:update", "stock:count:workbook"}, type = "admin")
    public ResponseDTO<ExcelImportResultVO<StockCountImportDTO>> importExcel(@PathVariable Long id,
            @RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(importers.getObject().forDocument(id).importExcel(file));
    }

    /** 重传完整纠错行，重新验证全部条件。 */
    @PostMapping("/{id}/workbook/imports")
    @RepeatSubmit
    @Operation(summary = "提交修正后的实盘工作簿")
    @SaCheckPermission(value = {"stock:count:query", "stock:count:import", "stock:count:update", "stock:count:workbook"}, type = "admin")
    public ResponseDTO<ExcelImportResultVO<StockCountImportDTO>> importRows(@PathVariable Long id,
            @RequestBody ExcelImportRequestDTO<StockCountImportDTO> input) {
        return ResponseDTO.ok(importers.getObject().forDocument(id).importRows(input));
    }
}
