package com.diluxue.diplus.boot.module.business.finance.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceMatchService;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceImportDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceExcelVO;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceImporter;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 财务各单据共享传输协议。按实际类型在服务层检查导入、导出等独立权限。
 * @author Codex
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/finance/{kind}")
@SaCheckLogin(type = "admin")
@RequiredArgsConstructor
@Tag(name = "往来财务管理")
@OperateLog(recordResponseData = false)
public class FinanceExcelController {
    private final ObjectProvider<FinanceImporter> importers;
    private final ResponseUtil responses;
    private final FinanceMatchService matching;

    /** 复核双方单据导出权限与范围 -> 有结果才生成工作簿。 */
    @GetMapping("/{id}/matches/exports")
    @SaCheckPermission(value = {"finance:receivablestatement:export", "finance:payablestatement:export",
            "finance:receipt:export", "finance:payout:export", "finance:advance:export", "finance:prepayment:export", "finance:receivableopening:export", "finance:receivableadjust:export", "finance:receivableexpense:export",
            "finance:payableexpense:export", "finance:payableopening:export", "finance:payableadjust:export"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "导出本单核销关联明细")
    public void exportMatches(@PathVariable FinanceKind kind, @PathVariable Long id, HttpServletResponse response) throws IOException {
        // 共享路径的静态注解只做初筛，服务端逐侧校验当前真实单据的完整权限。
        var sheet = matching.export(kind, id);
        if (sheet.rows().isEmpty()) {
            responses.write(response, ResponseDTO.userErrorParam("当前单据没有可导出的核销明细"));
            return;
        }
        ExcelUtil.exportExcelWithDynamicColumns(response, kind.title + "核销明细.xlsx", null, sheet.rows(), sheet.columns());
    }

    /** 执行流程：检查当前入口授权 -> 仅返回模板允许编辑的列。 */
    @GetMapping("/import-columns")
    @Operation(summary = "查询财务导入纠错列")
    public ResponseDTO<List<FinanceExcelVO.Column>> queryColumns(@PathVariable FinanceKind kind) {
        // 不把当前无权填写的列显示在纠错表格中。
        return ResponseDTO.ok(importers.getObject().forKind(kind).editableColumns());
    }

    /** 执行流程：为当前请求创建导入器 -> 生成当前用户可填写的模板。 */
    @GetMapping("/import-template")
    @Operation(summary = "下载财务单据导入模板")
    public void downloadTemplate(@PathVariable FinanceKind kind, HttpServletResponse response) throws IOException {
        // 模板和两种导入均由同一套列配置决定。
        importers.getObject().forKind(kind).downloadTemplate(response);
    }

    /** 执行流程：接收第一张工作表 -> 校验整批 -> 返回错误行或新增结果。 */
    @PostMapping("/imports/excel")
    @Operation(summary = "导入财务单据")
    @RepeatSubmit
    public ResponseDTO<ExcelImportResultVO<FinanceImportDTO>> importExcel(@PathVariable FinanceKind kind,
            @RequestParam("file") MultipartFile file) {
        // 保留原始物理行号，纠错提交时保留所有原始行。
        return ResponseDTO.ok(importers.getObject().forKind(kind).importExcel(file));
    }

    /** 执行流程：收到全部原始行 -> 重验权限和分组 -> 整批保存或退回纠错。 */
    @PostMapping("/imports")
    @Operation(summary = "提交修正后的财务单据")
    @RepeatSubmit
    public ResponseDTO<ExcelImportResultVO<FinanceImportDTO>> importRows(@PathVariable FinanceKind kind,
            @RequestBody ExcelImportRequestDTO<FinanceImportDTO> input) {
        // 不信任上轮校验结论，重建本轮导入器。
        return ResponseDTO.ok(importers.getObject().forKind(kind).importRows(input));
    }

    /** 执行流程：按完整筛选导出 -> 空集提示，非空则下载授权列。 */
    @GetMapping("/exports")
    @Operation(summary = "导出财务单据及明细")
    public void exportExcel(@PathVariable FinanceKind kind, @Validated(PageParam.Filter.class) @ModelAttribute FinanceQueryDTO query,
            HttpServletResponse response) throws IOException {
        // 复用业务服务完整筛选，同一单据的明细保持顺序。
        var sheet = importers.getObject().forKind(kind).export(query);
        if (sheet.rows().isEmpty()) {
            // 下载封装识别统一错误响应。
            responses.write(response, ResponseDTO.userErrorParam("当前筛选条件下没有可导出的单据"));
            return;
        }
        // 各单据的可见列不同，沿用 PageWorkbook 的动态表头输出。
        ExcelUtil.exportExcelWithDynamicColumns(response, kind.title + ".xlsx", null, sheet.rows(), sheet.columns());
    }
}
