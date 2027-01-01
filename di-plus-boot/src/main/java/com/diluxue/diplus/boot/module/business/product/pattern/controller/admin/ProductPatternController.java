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
import com.diluxue.diplus.boot.module.business.product.pattern.service.ProductPatternRatioService;
import com.diluxue.diplus.boot.module.business.product.pattern.service.ProductPatternService;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductPatternVO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductPatternExcelVO;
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
 * 版单与版型管理及受控开放入口。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/product/pattern")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "版单与版型")
@OperateLog(recordResponseData = false)
public class ProductPatternController {
    private final ProductPatternService service;
    private final ProductPatternRatioService ratios;
    private final PageWorkbook workbook;

    /** 绑定筛选条件 -> 返回授权分页。 */
    @GetMapping("/page")
    @Operation(summary = "查询版单与版型")
    @SaCheckPermission(value = "product:pattern:query", type = "admin")
    public ResponseDTO<PageResult<ProductPatternVO>> queryPage(@Valid @ModelAttribute ProductPatternQueryDTO query) {
        return ResponseDTO.ok(service.pagePattern(query));
    }

    /** 按主键复核范围 -> 返回已裁剪的原单明细。 */
    @GetMapping("/{id}")
    @Operation(summary = "查看版单与版型详情")
    @SaCheckPermission(value = "product:pattern:query", type = "admin")
    public ResponseDTO<ProductPatternVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(service.detailPattern(id));
    }

    /** 复核原单 -> 返回时间和中文操作。 */
    @GetMapping("/{id}/history")
    @Operation(summary = "查看版单与版型变更记录")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:history"}, type = "admin")
    public ResponseDTO<List<ProductPatternVO.History>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.historyPattern(id));
    }

    /** 按完整筛选取数 -> 由统一工具裁剪表头和内容。 */
    @GetMapping("/exports")
    @Operation(summary = "导出版单与版型")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:export"}, type = "admin")
    public void export(@Validated(PageParam.Filter.class) @ModelAttribute ProductPatternQueryDTO input,
                       HttpServletResponse response) throws IOException {
        var rows = service.exportPattern(input);
        ExcelUtil.exportExcelWithDynamicColumns(response, "版单与版型.xlsx", ProductPatternExcelVO.class, rows.rows(), rows.columns());
    }

    /** 核验原单和分组 -> 导出稳定行键及动态列。 */
    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出版单与版型明细动态列")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:export"}, type = "admin")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section, HttpServletResponse response) throws IOException {
        // 尺码比独立保存，工作簿仅能使用已经登记的真实系数行，不能导出空白候选的虚拟行键。
        var row = sheetSource(id, section, false);
        workbook.exportRows(PageModule.productPattern, section, row, row.getVersion(), response);
    }

    /** 复核编辑权及分组 -> 预览草稿补丁，保存时重新核验版本。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @RepeatSubmit
    @Operation(summary = "预览版单与版型明细动态列")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:import", "product:pattern:update"}, type = "admin")
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(
            @PathVariable Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        // 尺码比独立保存，工作簿仅能使用已经登记的真实系数行，不能导出空白候选的虚拟行键。
        var row = sheetSource(id, section, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.productPattern, section, row, row.getVersion(), file));
    }

    /** 按明细分组选择原单来源，权限和工作簿身份仍由原版核准。 */
    private ProductPatternVO sheetSource(Long id, String section, boolean edit) {
        // 单独复核真实尺码来源和版本，其他分组维持原有权限。
        if ("sizeRatios".equals(section)) return ratios.sheet(id, edit);
        service.checkSheet("productPattern", section, id, edit);
        return service.detailPattern(id);
    }

    /** 校验新增参数 -> 事务成功后返回原单主键。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary = "新增版单与版型")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:add"}, type = "admin")
    public ResponseDTO<String> create(@Valid @RequestBody ProductPatternDTO input) {
        return ResponseDTO.ok(service.createPattern(input).toString());
    }

    /** 校验修改参数 -> 事务成功后返回原单主键。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "修改版单与版型")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:update"}, type = "admin")
    public ResponseDTO<String> update(@Valid @RequestBody ProductPatternDTO input) {
        return ResponseDTO.ok(service.updatePattern(input).toString());
    }

    /** 校验复制参数 -> 事务成功后返回原单主键。 */
    @PostMapping("/copies")
    @RepeatSubmit
    @Operation(summary = "复制版单与版型")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:copy", "product:pattern:add"}, type = "admin")
    public ResponseDTO<String> createCopy(@Valid @RequestBody ProductPatternDTO.Copy input) {
        return ResponseDTO.ok(service.copyPattern(input).toString());
    }

    /** 核验来源与目标原版 -> 在目标草稿按原行序追加或明确替换工时。 */
    @PostMapping("/ie-copies")
    @RepeatSubmit
    @Operation(summary = "复制版单工时")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:copy", "product:pattern:update",
            "product:pattern:copyIe", "product:item:query"}, type = "admin")
    public ResponseDTO<String> createIeCopy(@Valid @RequestBody ProductPatternDTO.IeCopy input) {
        // 仅返回既有目标主键，不回传来源或目标的工时、工价及人员。
        return ResponseDTO.ok(service.copyIePattern(input).toString());
    }

    /** 校验审核参数 -> 事务成功后返回原单主键。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @Operation(summary = "审核版单与版型")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:approve"}, type = "admin")
    public ResponseDTO<String> executeApprove(@Valid @RequestBody ProductPatternDTO.Action input) {
        return ResponseDTO.ok(service.approvePattern(input).toString());
    }

    /** 校验撤审参数 -> 事务成功后返回原单主键。 */
    @PutMapping("/unapprove")
    @RepeatSubmit
    @Operation(summary = "撤审版单与版型")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:unapprove"}, type = "admin")
    public ResponseDTO<String> executeUnapprove(@Valid @RequestBody ProductPatternDTO.Action input) {
        return ResponseDTO.ok(service.unapprovePattern(input).toString());
    }

    /** 校验动作行及原版号 -> 审核该节点全部动作 -> 返回原单主键。 */
    @PutMapping("/approveNode")
    @RepeatSubmit
    @Operation(summary = "审核版单节点组")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:approveNode"}, type = "admin")
    public ResponseDTO<String> executeApproveNode(@Valid @RequestBody ProductPatternDTO.NodeAction input) {
        // 节点组由服务端按原单行定位，不接受客户端替换组内明细。
        return ResponseDTO.ok(service.approvePatternNode(input).toString());
    }

    /** 校验动作行及原版号 -> 撤审该节点全部动作 -> 返回原单主键。 */
    @PutMapping("/unapproveNode")
    @RepeatSubmit
    @Operation(summary = "撤审版单节点组")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:unapproveNode"}, type = "admin")
    public ResponseDTO<String> executeUnapproveNode(@Valid @RequestBody ProductPatternDTO.NodeAction input) {
        // 节点组由服务端按原单行定位，不接受客户端替换组内明细。
        return ResponseDTO.ok(service.unapprovePatternNode(input).toString());
    }

    /** 校验审核工时参数 -> 事务成功后返回原单主键。 */
    @PutMapping("/approveIe")
    @RepeatSubmit
    @Operation(summary = "审核工时版单与版型")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:approveIe"}, type = "admin")
    public ResponseDTO<String> executeApproveIe(@Valid @RequestBody ProductPatternDTO.Action input) {
        return ResponseDTO.ok(service.approveIePattern(input).toString());
    }

    /** 校验撤审工时参数 -> 事务成功后返回原单主键。 */
    @PutMapping("/unapproveIe")
    @RepeatSubmit
    @Operation(summary = "撤审工时版单与版型")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:unapproveIe"}, type = "admin")
    public ResponseDTO<String> executeUnapproveIe(@Valid @RequestBody ProductPatternDTO.Action input) {
        return ResponseDTO.ok(service.unapproveIePattern(input).toString());
    }

    /** 校验引用工艺库参数 -> 事务成功后返回原单主键。 */
    @PutMapping("/applyBank")
    @RepeatSubmit
    @Operation(summary = "引用工艺库版单与版型")
    @SaCheckPermission(value = {"product:pattern:query", "product:pattern:applyBank", "product:craftBank:query"}, type = "admin")
    public ResponseDTO<String> executeApplyBank(@Valid @RequestBody ProductPatternDTO.Apply input) {
        return ResponseDTO.ok(service.applyBankPattern(input).toString());
    }
}
