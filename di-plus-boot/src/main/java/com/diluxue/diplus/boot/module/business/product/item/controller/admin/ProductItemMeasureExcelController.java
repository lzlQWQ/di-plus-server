package com.diluxue.diplus.boot.module.business.product.item.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemMeasureImportDTO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemMeasureExcelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** 分码尺寸、定制量体和充绒资料表格交换，导入导出均复用款号原操作授权。 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/product/item/{itemId}/tech/{group}")
@Tag(name = "款号档案")
@OperateLog(recordResponseData = false)
public class ProductItemMeasureExcelController {
    /** 请求独立的分组导入与导出服务。 */
    private final ProductItemMeasureExcelService service;

    /** 已有行下载为带定位列和版本的表格。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:export"}, type = "admin")
    @Operation(summary = "导出款号尺寸、量体、客户尺寸或充绒", description = "group 为 grade、fitting、customer 或 fill。只导出当前可见字段，行主键与分组版本用于原行更新。")
    public void exportExcel(@PathVariable @Positive Long itemId, @PathVariable String group,
                            HttpServletResponse response) throws IOException {
        service.exportExcel(itemId, group, response);
    }

    /** 下载当前用户可用的导入模板。 */
    @GetMapping("/import-template")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:update",
            "product:item:techSave", "product:item:import"}, type = "admin")
    @Operation(summary = "下载款号尺寸、量体、客户尺寸或充绒模板", description = "group 为 grade、fitting、customer 或 fill。新增行留空前四列，维护已有行使用最新导出文件。")
    public void downloadTemplate(@PathVariable @Positive Long itemId, @PathVariable String group,
                                 HttpServletResponse response) throws IOException {
        service.downloadTemplate(itemId, group, response);
    }

    /** 提交一个工作簿，不删除文件未列出的行。 */
    @PostMapping("/imports/excel")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:update",
            "product:item:techSave", "product:item:import"}, type = "admin")
    @Operation(summary = "导入款号尺寸、量体、客户尺寸或充绒", description = "group 为 grade、fitting、customer 或 fill。上传 file 并携带当前分组 version。空白保留，#清空# 删除可选值，整批成功后刷新分组。")
    @RepeatSubmit
    public ResponseDTO<ExcelImportResultVO<ProductItemMeasureImportDTO>> importExcel(
            @PathVariable @Positive Long itemId, @PathVariable String group,
            @RequestParam @PositiveOrZero Integer version, @RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(service.importer(itemId, group, version).importExcel(file));
    }

    /** 纠错后携带原版本重新提交整批。 */
    @PostMapping("/imports")
    @SaCheckPermission(value = {"product:item:query", "product:item:techQuery", "product:item:update",
            "product:item:techSave", "product:item:import"}, type = "admin")
    @Operation(summary = "重提款号尺寸、量体、客户尺寸或充绒", description = "group 为 grade、fitting、customer 或 fill。保留原 version，rows 携带 rowNumber 和 data，行主键留空表示新增。")
    @RepeatSubmit
    public ResponseDTO<ExcelImportResultVO<ProductItemMeasureImportDTO>> importRows(
            @PathVariable @Positive Long itemId, @PathVariable String group,
            @RequestParam @PositiveOrZero Integer version,
            @RequestBody ExcelImportRequestDTO<ProductItemMeasureImportDTO> request) {
        return ResponseDTO.ok(service.importer(itemId, group, version).importRows(request));
    }
}
