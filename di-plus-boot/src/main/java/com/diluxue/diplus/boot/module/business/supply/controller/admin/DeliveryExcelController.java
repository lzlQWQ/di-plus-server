package com.diluxue.diplus.boot.module.business.supply.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.DeliveryImportDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.DeliveryExcelVO;
import com.diluxue.diplus.boot.module.business.supply.service.DeliveryImporter;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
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
 * 面辅料送货单共享传输协议。按实际类型在服务层检查导入、导出等独立权限。
 * @author Codex
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/supply/{kind}")
@SaCheckLogin(type = "admin")
@RequiredArgsConstructor
@Tag(name = "供应商送货")
@OperateLog(recordResponseData = false)
public class DeliveryExcelController {
    private final ObjectProvider<DeliveryImporter> importers;
    private final ResponseUtil responses;

    /** 执行流程：检查当前入口授权 -> 仅返回模板允许编辑的列。 */
    @GetMapping("/import-columns")
    @SaCheckPermission(value = {"supply:fabricdelivery:import", "supply:accessorydelivery:import"},
            mode = SaMode.OR, type = "admin")
    @Operation(summary = "查询送货导入纠错列")
    public ResponseDTO<List<DeliveryExcelVO.Column>> queryColumns(@PathVariable SupplyKind kind) {
        // 不把当前无权填写的列显示在纠错表格中。
        return ResponseDTO.ok(importers.getObject().forKind(kind).editableColumns());
    }

    /** 执行流程：为当前请求创建导入器 -> 生成当前用户可填写的模板。 */
    @GetMapping("/import-template")
    @SaCheckPermission(value = {"supply:fabricdelivery:import", "supply:accessorydelivery:import"},
            mode = SaMode.OR, type = "admin")
    @Operation(summary = "下载送货单导入模板")
    public void downloadTemplate(@PathVariable SupplyKind kind, HttpServletResponse response) throws IOException {
        // 模板和两种导入均由同一套列配置决定。
        importers.getObject().forKind(kind).downloadTemplate(response);
    }

    /** 执行流程：接收第一张工作表 -> 校验整批 -> 返回错误行或新增结果。 */
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = {"supply:fabricdelivery:import", "supply:accessorydelivery:import"},
            mode = SaMode.OR, type = "admin")
    @Operation(summary = "导入送货单")
    @RepeatSubmit
    public ResponseDTO<ExcelImportResultVO<DeliveryImportDTO>> importExcel(@PathVariable SupplyKind kind,
            @RequestParam("file") MultipartFile file) {
        // 保留原始物理行号，纠错提交时保留所有原始行。
        return ResponseDTO.ok(importers.getObject().forKind(kind).importExcel(file));
    }

    /** 执行流程：收到全部原始行 -> 重验权限和来源 -> 整批保存或退回纠错。 */
    @PostMapping("/imports")
    @SaCheckPermission(value = {"supply:fabricdelivery:import", "supply:accessorydelivery:import"},
            mode = SaMode.OR, type = "admin")
    @Operation(summary = "提交修正后的送货单")
    @RepeatSubmit
    public ResponseDTO<ExcelImportResultVO<DeliveryImportDTO>> importRows(@PathVariable SupplyKind kind,
            @RequestBody ExcelImportRequestDTO<DeliveryImportDTO> input) {
        // 不信任上轮校验结论，重建本轮导入器。
        return ResponseDTO.ok(importers.getObject().forKind(kind).importRows(input));
    }

    /** 执行流程：按完整筛选导出 -> 空集提示，非空则下载授权列。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"supply:fabricdelivery:export", "supply:accessorydelivery:export"},
            mode = SaMode.OR, type = "admin")
    @Operation(summary = "导出送货单")
    public void exportExcel(@PathVariable SupplyKind kind, @Validated(PageParam.Filter.class) @ModelAttribute SupplyQueryDTO query,
            HttpServletResponse response) throws IOException {
        // 使用业务服务的完整筛选和记录范围。
        var sheet = importers.getObject().forKind(kind).export(query);
        if (sheet.rows().isEmpty()) {
            // 下载封装识别统一错误响应。
            responses.write(response, ResponseDTO.userErrorParam("当前筛选条件下没有可导出的单据"));
            return;
        }
        // 送货单的可见列因用户而异，沿用 PageWorkbook 的动态表头输出。
        ExcelUtil.exportExcelWithDynamicColumns(response, kind.title + ".xlsx", null, sheet.rows(), sheet.columns());
    }
}
