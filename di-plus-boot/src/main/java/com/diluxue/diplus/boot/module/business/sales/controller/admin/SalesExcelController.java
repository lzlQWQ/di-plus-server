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
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesQueryDTO;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesExcelVO;
import com.diluxue.diplus.boot.module.business.sales.service.SalesImporter;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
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
import org.springframework.web.bind.annotation.PathVariable;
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
    private final SalesService service;
    private final PageWorkbook workbook;

    /**
     * 执行流程：按销售权限读取原单明细 -> 按当前页面版本生成可见动态列工作簿。
     *
     * @param id 已保存销售单主键
     * @param section 销售明细分组 lines
     * @param response 下载响应
     * @throws IOException 工作簿输出失败
     */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = "sales:order:export", type = "admin")
    @Operation(summary = "导出销售订单明细动态列")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section, HttpServletResponse response)
            throws IOException {
        // 使用原单与来源均在授权范围内的行集合。
        var document = service.rowWorkbook(id, section, false);
        // 由公共组件生成含页面版本、订单版本及稳定明细键的工作簿。
        workbook.exportRows(PageModule.salesOrder, section, document, document.getVersion(), response);
    }

    /**
     * 执行流程：复核草稿及修改权 -> 验证工作簿与可编辑列 -> 仅返回预览，保存由原单完成。
     *
     * @param id 目标销售单主键
     * @param section 销售明细分组 lines
     * @param file 本单导出的 xlsx 文件
     * @return 按原行键定位的字段补丁，任一行无效则整批拒绝
     */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(value = "sales:order:import", type = "admin")
    @Operation(summary = "预览销售订单明细动态列，随原单保存生效")
    @RepeatSubmit
    public ResponseDTO<SalesExcelVO.RowPreview> previewRowFields(
            @PathVariable Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        // 复核当前用户有权修改本单明细及所有来源可用。
        var document = service.rowWorkbook(id, section, true);
        // 校验原始行归属、版本、可写列、字典及人员，预览不写入业务数据。
        var patches = workbook.previewRows(PageModule.salesOrder, section, document, document.getVersion(), file);
        // 以明细键为索引，保持与公共明细编辑器的返回契约一致。
        return ResponseDTO.ok(new SalesExcelVO.RowPreview(patches));
    }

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
    public void exportExcel(@ModelAttribute @Valid SalesQueryDTO query, HttpServletResponse response) throws IOException {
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
