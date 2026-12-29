package com.diluxue.diplus.boot.module.business.product.pattern.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternQueryDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.service.ProductPatternService;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductCraftBankVO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductCraftBankExcelVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 工艺库管理及受控开放入口。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/product/craft-bank")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "工艺库")
@OperateLog(recordResponseData = false)
public class ProductCraftBankController {
    private final ProductPatternService service;
    private final PageWorkbook workbook;

    /** 绑定筛选条件 -> 返回授权分页。 */
    @GetMapping("/page")
    @Operation(summary = "查询工艺库")
    @SaCheckPermission(value = "product:craftBank:query", type = "admin")
    public ResponseDTO<PageResult<ProductCraftBankVO>> queryPage(@Valid @ModelAttribute ProductPatternQueryDTO query) {
        return ResponseDTO.ok(service.pageCraftBank(query));
    }

    /** 按主键复核范围 -> 返回已裁剪的原单明细。 */
    @GetMapping("/{id}")
    @Operation(summary = "查看工艺库详情")
    @SaCheckPermission(value = "product:craftBank:query", type = "admin")
    public ResponseDTO<ProductCraftBankVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(service.detailCraftBank(id));
    }

    /** 复核原单 -> 返回时间和中文操作。 */
    @GetMapping("/{id}/history")
    @Operation(summary = "查看工艺库变更记录")
    @SaCheckPermission(value = {"product:craftBank:query", "product:craftBank:history"}, type = "admin")
    public ResponseDTO<List<ProductCraftBankVO.History>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.historyCraftBank(id));
    }

    /** 按完整筛选取数 -> 由统一工具裁剪表头和内容。 */
    @GetMapping("/exports")
    @Operation(summary = "导出工艺库")
    @SaCheckPermission(value = {"product:craftBank:query", "product:craftBank:export"}, type = "admin")
    public void export(@Validated(PageParam.Filter.class) @ModelAttribute ProductPatternQueryDTO input,
                       HttpServletResponse response) throws IOException {
        var rows = service.exportCraftBank(input);
        ExcelUtil.exportExcelWithDynamicColumns(response, "工艺库.xlsx", ProductCraftBankExcelVO.class, rows.rows(), rows.columns());
    }

    /** 核验原单和分组 -> 导出稳定行键及动态列。 */
    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出工艺库明细动态列")
    @SaCheckPermission(value = {"product:craftBank:query", "product:craftBank:export"}, type = "admin")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section, HttpServletResponse response) throws IOException {
        service.checkSheet("productCraftBank", section, id, false);
        var row = service.detailCraftBank(id);
        workbook.exportRows(PageModule.productCraftBank, section, row, row.getVersion(), response);
    }

    /** 复核编辑权及分组 -> 预览草稿补丁，保存时重新核验版本。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @RepeatSubmit
    @Operation(summary = "预览工艺库明细动态列")
    @SaCheckPermission(value = {"product:craftBank:query", "product:craftBank:import", "product:craftBank:update"}, type = "admin")
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(
            @PathVariable Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        service.checkSheet("productCraftBank", section, id, true);
        var row = service.detailCraftBank(id);
        return ResponseDTO.ok(workbook.previewRows(PageModule.productCraftBank, section, row, row.getVersion(), file));
    }

    /** 校验新增参数 -> 事务成功后返回原单主键。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary = "新增工艺库")
    @SaCheckPermission(value = {"product:craftBank:query", "product:craftBank:add"}, type = "admin")
    public ResponseDTO<String> create(@Valid @RequestBody ProductPatternDTO input) {
        return ResponseDTO.ok(service.createCraftBank(input).toString());
    }

    /** 校验修改参数 -> 事务成功后返回原单主键。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "修改工艺库")
    @SaCheckPermission(value = {"product:craftBank:query", "product:craftBank:update"}, type = "admin")
    public ResponseDTO<String> update(@Valid @RequestBody ProductPatternDTO input) {
        return ResponseDTO.ok(service.updateCraftBank(input).toString());
    }

    /** 校验复制参数 -> 事务成功后返回原单主键。 */
    @PostMapping("/copies")
    @RepeatSubmit
    @Operation(summary = "复制工艺库")
    @SaCheckPermission(value = {"product:craftBank:query", "product:craftBank:copy", "product:craftBank:add"}, type = "admin")
    public ResponseDTO<String> createCopy(@Valid @RequestBody ProductPatternDTO.Copy input) {
        return ResponseDTO.ok(service.copyCraftBank(input).toString());
    }

    /** 校验审核参数 -> 事务成功后返回原单主键。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @Operation(summary = "审核工艺库")
    @SaCheckPermission(value = {"product:craftBank:query", "product:craftBank:approve"}, type = "admin")
    public ResponseDTO<String> executeApprove(@Valid @RequestBody ProductPatternDTO.Action input) {
        return ResponseDTO.ok(service.approveCraftBank(input).toString());
    }

    /** 校验撤审参数 -> 事务成功后返回原单主键。 */
    @PutMapping("/unapprove")
    @RepeatSubmit
    @Operation(summary = "撤审工艺库")
    @SaCheckPermission(value = {"product:craftBank:query", "product:craftBank:unapprove"}, type = "admin")
    public ResponseDTO<String> executeUnapprove(@Valid @RequestBody ProductPatternDTO.Action input) {
        return ResponseDTO.ok(service.unapproveCraftBank(input).toString());
    }

    /** 校验动作行及原版号 -> 审核该节点全部动作 -> 返回原单主键。 */
    @PutMapping("/approveNode")
    @RepeatSubmit
    @Operation(summary = "审核工艺库节点组")
    @SaCheckPermission(value = {"product:craftBank:query", "product:craftBank:approveNode"}, type = "admin")
    public ResponseDTO<String> executeApproveNode(@Valid @RequestBody ProductPatternDTO.NodeAction input) {
        // 节点组由服务端按原单行定位，不接受客户端替换组内明细。
        return ResponseDTO.ok(service.approveCraftBankNode(input).toString());
    }

    /** 校验动作行及原版号 -> 撤审该节点全部动作 -> 返回原单主键。 */
    @PutMapping("/unapproveNode")
    @RepeatSubmit
    @Operation(summary = "撤审工艺库节点组")
    @SaCheckPermission(value = {"product:craftBank:query", "product:craftBank:unapproveNode"}, type = "admin")
    public ResponseDTO<String> executeUnapproveNode(@Valid @RequestBody ProductPatternDTO.NodeAction input) {
        // 节点组由服务端按原单行定位，不接受客户端替换组内明细。
        return ResponseDTO.ok(service.unapproveCraftBankNode(input).toString());
    }
}
