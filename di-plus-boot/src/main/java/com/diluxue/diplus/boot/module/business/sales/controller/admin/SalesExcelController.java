package com.diluxue.diplus.boot.module.business.sales.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesImportDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesExcelVO;
import com.diluxue.diplus.boot.module.business.sales.service.SalesImporter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 销售订单工作簿。每次调用重新生成可操作列，防止模板下载后撤权仍能导入。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/sales/order")
@SaCheckLogin(type = "admin")
@RequiredArgsConstructor
@Tag(name = "销售订单")
@OperateLog(recordResponseData = false)
public class SalesExcelController {
    private final ObjectProvider<SalesImporter> importers;
    private final ResponseUtil responses;

    /** 执行流程：复核导入和新建权限 -> 返回与本次模板相同的纠错列。 */
    @GetMapping("/import-columns")
    @SaCheckPermission(value = "sales:order:import", type = "admin")
    @Operation(summary = "查询销售订单导入纠错列")
    public ResponseDTO<List<SalesExcelVO.Column>> queryColumns() {
        // 根据当前账号可新增的列构造纠错表格。
        return ResponseDTO.ok(importers.getObject().editableColumns());
    }

    /** 执行流程：重建授权列 -> 下载分组导入模板和填写说明。 */
    @GetMapping("/import-template")
    @SaCheckPermission(value = "sales:order:import", type = "admin")
    @Operation(summary = "下载销售订单导入模板")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        // 统一生成文本列，保留条码和 PO 的前导零。
        importers.getObject().downloadTemplate(response);
    }

    /** 执行流程：解析第一张表 -> 校验所有组 -> 整批建单或按原行号返回错误。 */
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = "sales:order:import", type = "admin")
    @Operation(summary = "导入销售订单草稿")
    @RepeatSubmit
    public ResponseDTO<ExcelImportResultVO<SalesImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        // 公共导入协议返回全部行供整批重传，响应原文不记入操作日志。
        return ResponseDTO.ok(importers.getObject().importExcel(file));
    }

    /** 执行流程：接收原表全部数据 -> 重做权限、来源和分组校验 -> 统一反馈本次结果。 */
    @PostMapping("/imports")
    @SaCheckPermission(value = "sales:order:import", type = "admin")
    @Operation(summary = "提交修正后的销售订单")
    @RepeatSubmit
    public ResponseDTO<ExcelImportResultVO<SalesImportDTO>> importRows(@RequestBody ExcelImportRequestDTO<SalesImportDTO> input) {
        // 不接受浏览器传递任何上次校验结论。
        return ResponseDTO.ok(importers.getObject().importRows(input));
    }

    /** 执行流程：复用列表条件导出 -> 空结果返回业务提示，非空时按可见顺序生成工作表。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = "sales:order:export", type = "admin")
    @Operation(summary = "导出销售订单及明细")
    public void exportExcel(@ModelAttribute @Valid SalesController.Query query, HttpServletResponse response) throws IOException {
        // 完整导出不局限于用户当前所在页。
        var sheet = importers.getObject().export(query);
        if (sheet.rows().isEmpty()) {
            // 不向用户发送仅有标题的空工作簿。
            responses.write(response, ResponseDTO.userErrorParam("当前筛选条件下没有可导出的销售订单"));
            return;
        }
        // 固定列和动态列均通过授权裁剪后才开流。
        ExcelUtil.exportExcelWithDynamicColumns(response, "销售订单.xlsx", null, sheet.rows(), sheet.columns());
    }
}
