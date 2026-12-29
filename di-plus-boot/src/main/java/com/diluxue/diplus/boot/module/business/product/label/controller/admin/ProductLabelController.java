package com.diluxue.diplus.boot.module.business.product.label.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.label.domain.dto.ProductLabelAddDTO;
import com.diluxue.diplus.boot.module.business.product.label.domain.dto.ProductLabelUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.label.domain.dto.ProductLabelQueryDTO;
import com.diluxue.diplus.boot.module.business.product.label.domain.vo.ProductLabelVO;
import com.diluxue.diplus.boot.module.business.product.label.service.ProductLabelService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 打印单及无外设副作用的模拟打印。
 *
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/product/label")
@Tag(name = "条码打印单")
public class ProductLabelController {
    private final ProductLabelService service;
    private final PageWorkbook workbook;

    /** 原单范围与来源复核后，仅导出有权查看的明细扩展。 */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {"product:label:query", "product:item:query", "product:barcode:query", "product:label:export"}, type = "admin")
    @Operation(summary = "导出打印明细动态列")
    @OperateLog(recordResponseData = false)
    public void exportRowFields(@PathVariable Long id, @RequestParam String section, HttpServletResponse response) throws IOException {
        // 只从已落库的明细读取列值。
        var row = service.workbook(id, false);
        workbook.exportRows(PageModule.productLabel, section, row, row.getVersion(), response);
    }

    /** 使用通用明细工作簿协议，只生成草稿差异。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"product:label:query", "product:item:query", "product:barcode:query", "product:label:update", "product:label:import"}, type = "admin")
    @Operation(summary = "预览打印明细动态列导入")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(@PathVariable Long id,
            @RequestParam String section, @RequestParam("file") MultipartFile file) {
        // 版本、明细身份和扩展权限在模板中再次验证。
        var row = service.workbook(id, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.productLabel, section, row, row.getVersion(), file));
    }

    /** 查询条码打印单，按单据和来源授权执行。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"product:label:query", "product:item:query", "product:barcode:query"}, type = "admin")
    @Operation(summary = "查询条码打印单")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<PageResult<ProductLabelVO>> queryPage(@Valid @ModelAttribute ProductLabelQueryDTO query) {
        // 交由业务服务统一处理权限、版本和完整性。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 查看条码打印单，按单据和来源授权执行。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"product:label:query", "product:item:query", "product:barcode:query"}, type = "admin")
    @Operation(summary = "查看条码打印单")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductLabelVO> queryDetail(@PathVariable Long id) {
        // 交由业务服务统一处理权限、版本和完整性。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 新增条码打印单，按单据和来源授权执行。 */
    @PostMapping
    @SaCheckPermission(value = {"product:label:query", "product:item:query", "product:barcode:query", "product:label:add"}, type = "admin")
    @Operation(summary = "新增条码打印单")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<String> create(@Valid @RequestBody ProductLabelAddDTO input) {
        // 交由业务服务统一处理权限、版本和完整性。
        return ResponseDTO.ok(service.create(input).toString());
    }

    /** 修改条码打印单，按单据和来源授权执行。 */
    @PutMapping
    @SaCheckPermission(value = {"product:label:query", "product:item:query", "product:barcode:query", "product:label:update"}, type = "admin")
    @Operation(summary = "修改条码打印单")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> update(@Valid @RequestBody ProductLabelUpdateDTO.Edit input) {
        // 交由业务服务统一处理权限、版本和完整性。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 审核条码打印单，按单据和来源授权执行。 */
    @PutMapping("/approval")
    @SaCheckPermission(value = {"product:label:query", "product:item:query", "product:barcode:query", "product:label:approve"}, type = "admin")
    @Operation(summary = "审核条码打印单")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> executeApprove(@Valid @RequestBody ProductLabelUpdateDTO input) {
        // 交由业务服务统一处理权限、版本和完整性。
        service.change(input, ProductLabelService.Action.APPROVE);
        return ResponseDTO.ok();
    }

    /** 撤审条码打印单，按单据和来源授权执行。 */
    @PutMapping("/revocation")
    @SaCheckPermission(value = {"product:label:query", "product:item:query", "product:barcode:query", "product:label:revoke"}, type = "admin")
    @Operation(summary = "撤审条码打印单")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> executeRevoke(@Valid @RequestBody ProductLabelUpdateDTO input) {
        // 交由业务服务统一处理权限、版本和完整性。
        service.change(input, ProductLabelService.Action.REVOKE);
        return ResponseDTO.ok();
    }

    /** 清零打印数量，按单据和来源授权执行。 */
    @PutMapping("/clearance")
    @SaCheckPermission(value = {"product:label:query", "product:item:query", "product:barcode:query", "product:label:clear"}, type = "admin")
    @Operation(summary = "清零打印数量")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> executeClear(@Valid @RequestBody ProductLabelUpdateDTO input) {
        // 交由业务服务统一处理权限、版本和完整性。
        service.change(input, ProductLabelService.Action.CLEAR);
        return ResponseDTO.ok();
    }

    /** 作废条码打印单，按单据和来源授权执行。 */
    @PutMapping("/removal")
    @SaCheckPermission(value = {"product:label:query", "product:item:query", "product:barcode:query", "product:label:remove"}, type = "admin")
    @Operation(summary = "作废条码打印单")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> remove(@Valid @RequestBody ProductLabelUpdateDTO input) {
        // 交由业务服务统一处理权限、版本和完整性。
        service.change(input, ProductLabelService.Action.REMOVE);
        return ResponseDTO.ok();
    }

    /** 模拟打印条码，按单据和来源授权执行。 */
    @PutMapping("/simulation")
    @SaCheckPermission(value = {"product:label:query", "product:item:query", "product:barcode:query", "product:label:print"}, type = "admin")
    @Operation(summary = "模拟打印条码")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<ProductLabelVO> executePrint(@Valid @RequestBody ProductLabelUpdateDTO input) {
        // 交由业务服务统一处理权限、版本和完整性。
        return ResponseDTO.ok(service.change(input, ProductLabelService.Action.PRINT));
    }

    /** 模拟重打条码，按单据和来源授权执行。 */
    @PutMapping("/reprint")
    @SaCheckPermission(value = {"product:label:query", "product:item:query", "product:barcode:query", "product:label:reprint"}, type = "admin")
    @Operation(summary = "模拟重打条码")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<ProductLabelVO> executeReprint(@Valid @RequestBody ProductLabelUpdateDTO input) {
        // 交由业务服务统一处理权限、版本和完整性。
        return ResponseDTO.ok(service.change(input, ProductLabelService.Action.REPRINT));
    }
}
