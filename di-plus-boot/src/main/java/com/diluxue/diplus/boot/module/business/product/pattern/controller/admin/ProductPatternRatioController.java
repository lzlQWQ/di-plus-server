package com.diluxue.diplus.boot.module.business.product.pattern.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternRatioDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternRatioImportDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductPatternRatioVO;
import com.diluxue.diplus.boot.module.business.product.pattern.service.ProductPatternRatioImporter;
import com.diluxue.diplus.boot.module.business.product.pattern.service.ProductPatternRatioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 一张真实版单的尺码比。读取和手工编辑沿用版单权限，导入三入口另需独立动作。
 * @author Codex
 * @since 2027/01/01
 */
@RestController
@RequestMapping("/admin/product/pattern/{id}/size-ratios")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "版单与版型")
@OperateLog(recordResponseData = false)
public class ProductPatternRatioController {
    private final ProductPatternRatioService service;
    private final ObjectProvider<ProductPatternRatioImporter> importers;

    /** 按真实版单主键读取本款尺码及保存值，不接收外部指定的款号。 */
    @GetMapping
    @Operation(summary = "查询版单尺码比")
    @SaCheckPermission(value = {"product:pattern:query", "product:item:query"}, type = "admin")
    public ResponseDTO<ProductPatternRatioVO> queryDetail(@PathVariable Long id) {
        // 已授权的原单与尺码一并读取，不额外请求成本和工时。
        return ResponseDTO.ok(service.detail(id));
    }

    /** 保存一批明确的尺码变更，成功只返回版单键供回读。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "保存版单尺码比")
    @SaCheckPermission(value = {"product:pattern:query", "product:item:query", "product:pattern:update"}, type = "admin")
    public ResponseDTO<String> update(@PathVariable Long id, @RequestBody @Valid ProductPatternRatioDTO input) {
        // 主键传输统一使用文本，版本由重新打开的版单提供。
        return ResponseDTO.ok(service.save(id, input).toString());
    }

    /** 按本次授权和目标版本生成公共六列模板。 */
    @GetMapping("/import-template")
    @Operation(summary = "下载版单尺码比导入模板")
    @SaCheckPermission(value = {"product:pattern:query", "product:item:query", "product:pattern:update",
            "product:pattern:importSizeRatios"}, type = "admin")
    public void downloadTemplate(@PathVariable Long id, @RequestParam("version") Integer version,
                                 @RequestParam("itemVersion") Integer itemVersion, HttpServletResponse response) throws IOException {
        // 每次取独立原型，模板入口也要执行与上传相同的权限检查。
        importers.getObject().forPattern(id, version, itemVersion).downloadTemplate(response);
    }

    /** 只接收公共 Excel 文件，整批合法后经独立服务提交。 */
    @PostMapping(value = "/imports/excel", consumes = "multipart/form-data")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    @Operation(summary = "导入版单尺码比")
    @SaCheckPermission(value = {"product:pattern:query", "product:item:query", "product:pattern:update",
            "product:pattern:importSizeRatios"}, type = "admin")
    public ResponseDTO<ExcelImportResultVO<ProductPatternRatioImportDTO>> importExcel(
            @PathVariable Long id, @RequestParam("version") Integer version, @RequestParam("itemVersion") Integer itemVersion,
            @RequestParam("file") MultipartFile file) {
        // 通用导入器按工作表物理行号归集失败项，业务服务不会部分保存。
        return ResponseDTO.ok(importers.getObject().forPattern(id, version, itemVersion).importExcel(file));
    }

    /** 重新核对完整输入和当前权限，不信任上一次客户端校验结果。 */
    @PostMapping("/imports")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    @Operation(summary = "提交修正后的版单尺码比")
    @SaCheckPermission(value = {"product:pattern:query", "product:item:query", "product:pattern:update",
            "product:pattern:importSizeRatios"}, type = "admin")
    public ResponseDTO<ExcelImportResultVO<ProductPatternRatioImportDTO>> importRows(
            @PathVariable Long id, @RequestParam("version") Integer version, @RequestParam("itemVersion") Integer itemVersion,
            @RequestBody ExcelImportRequestDTO<ProductPatternRatioImportDTO> request) {
        // 只由导入器统一执行 Jakarta 逐行校验，不能在第一条字段错误时中断整批纠错。
        return ResponseDTO.ok(importers.getObject().forPattern(id, version, itemVersion).importRows(request));
    }
}
