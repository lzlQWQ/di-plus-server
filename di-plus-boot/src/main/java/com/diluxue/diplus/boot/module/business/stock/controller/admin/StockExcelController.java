package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockImportDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockExcelVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockExcelService;
import com.diluxue.diplus.boot.module.business.stock.service.StockImporter;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 库存各单据共享传输协议。按实际类型在服务层检查导入、导出等独立权限。
 * @author Codex
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/stock/{kind:toolin|toolout|tooltransfer|toolcount|consumein|consumeout|consumetransfer|consumecount|transfer|count|adjust|otherin|otherout|sale|frame|roll|safety|selfin|factoryreject|allocate|salereturn}")
@SaCheckLogin(type = "admin")
@RequiredArgsConstructor
@Tag(name = "库存管理")
@OperateLog(recordResponseData = false)
public class StockExcelController {
    private final ObjectProvider<StockImporter> importers;
    private final StockExcelService excel;
    private final ResponseUtil responses;

    /** 执行流程：检查当前入口授权 -> 仅返回模板允许编辑的列。 */
    @GetMapping("/import-columns")
    @Operation(summary = "查询库存导入纠错列")
    public ResponseDTO<List<StockExcelVO.Column>> queryColumns(@PathVariable StockKind kind) {
        // 不把当前无权填写的列显示在纠错表格中。
        return ResponseDTO.ok(importers.getObject().forKind(kind).editableColumns());
    }

    /** 执行流程：为当前请求创建导入器 -> 生成当前用户可填写的模板。 */
    @GetMapping("/import-template")
    @Operation(summary = "下载库存单据导入模板")
    public void downloadTemplate(@PathVariable StockKind kind, HttpServletResponse response) throws IOException {
        // 模板和两种导入均由同一套列配置决定。
        importers.getObject().forKind(kind).downloadTemplate(response);
    }

    /** 执行流程：接收第一张工作表 -> 校验整批 -> 返回错误行或新增结果。 */
    @PostMapping("/imports/excel")
    @Operation(summary = "导入库存单据")
    @RepeatSubmit
    public ResponseDTO<ExcelImportResultVO<StockImportDTO>> importExcel(@PathVariable StockKind kind,
            @RequestParam("file") MultipartFile file) {
        // 保留原始物理行号，纠错提交不另发请求号。
        return ResponseDTO.ok(importers.getObject().forKind(kind).importExcel(file));
    }

    /** 执行流程：收到全部原始行 -> 重验权限和分组 -> 整批保存或退回纠错。 */
    @PostMapping("/imports")
    @Operation(summary = "提交修正后的库存单据")
    @RepeatSubmit
    public ResponseDTO<ExcelImportResultVO<StockImportDTO>> importRows(@PathVariable StockKind kind,
            @RequestBody ExcelImportRequestDTO<StockImportDTO> input) {
        // 不信任上轮校验结论，重建本轮导入器。
        return ResponseDTO.ok(importers.getObject().forKind(kind).importRows(input));
    }

    /** 执行流程：按完整筛选导出 -> 空集提示，非空则下载授权列。 */
    @GetMapping("/exports")
    @Operation(summary = "导出库存单据及明细")
    public void exportExcel(@PathVariable StockKind kind, @ModelAttribute @Valid StockController.Query query,
            HttpServletResponse response) throws IOException {
        // 服务端分页汇总，同一记录的明细保持顺序。
        var sheet = excel.export(kind, query);
        if (sheet.rows().isEmpty()) {
            // 下载封装识别统一错误响应。
            responses.write(response, ResponseDTO.userErrorParam("当前筛选条件下没有可导出的单据"));
            return;
        }
        // 各单据的可见列不同，沿用 PageWorkbook 的动态表头输出。
        ExcelUtil.exportExcelWithDynamicColumns(response, kind.title + ".xlsx", null, sheet.rows(), sheet.columns());
    }
}
