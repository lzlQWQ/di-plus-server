package com.diluxue.diplus.boot.module.business.order.custom.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.order.custom.domain.dto.CustomOrderQueryDTO;
import com.diluxue.diplus.boot.module.business.order.custom.domain.dto.CustomOrderUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.custom.domain.vo.CustomOrderVO;
import com.diluxue.diplus.boot.module.business.order.custom.service.CustomOrderService;
import com.diluxue.diplus.boot.module.business.order.custom.service.CustomOrderService.Action;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;

/** 定制单与生产通知，入口固定业务动作，客户端不能直接改状态。 */
@RestController
@RequestMapping("/admin/order/custom")
@RequiredArgsConstructor
@Tag(name = "定制单与生产通知")
@OperateLog(recordResponseData = false)
public class CustomOrderController {
    private final CustomOrderService service;
    private final ResponseUtil responses;
    private final PageWorkbook workbook;

    /** 复核来源 -> 导出含单据与页面版本的明细动态列。 */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {"order:custom:query","order:custom:export"}, type = "admin")
    @Operation(summary = "导出定制与通知明细动态字段")
    public void exportRowFields(@PathVariable Long id,@RequestParam String section,HttpServletResponse response) throws IOException {
        var doc = service.rowWorkbook(id,section,false);
        workbook.exportRows(PageModule.orderCustom,section,doc,doc.getVersion(),response);
    }

    /** 复核草稿 -> 按稳定行键预览补丁，随原单保存。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"order:custom:query","order:custom:update","order:custom:import"}, type = "admin")
    @Operation(summary = "预览定制与通知明细动态字段")
    @RepeatSubmit
    public ResponseDTO<CustomOrderVO.RowPreview> previewRowFields(@PathVariable Long id,@RequestParam String section,
                                                                @RequestParam("file") MultipartFile file) {
        var doc = service.rowWorkbook(id,section,true);
        var patches = workbook.previewRows(PageModule.orderCustom,section,doc,doc.getVersion(),file);
        return ResponseDTO.ok(new CustomOrderVO.RowPreview(patches));
    }

    /** 校验查询条件 -> 按范围分页。 */
    @GetMapping("/page")
    @Operation(summary = "查询定制单与生产通知列表")
    @SaCheckPermission(value = "order:custom:query", type = "admin")
    public ResponseDTO<CustomOrderVO.Listing> queryPage(@Valid @ModelAttribute CustomOrderQueryDTO input) {
        // 返回统一分页响应。
        return ResponseDTO.ok(service.page(input));
    }

    /** 核对来源 -> 返回裁剪后的单头与明细。 */
    @GetMapping("/{id}")
    @Operation(summary = "查询定制单与生产通知详情")
    @SaCheckPermission(value = "order:custom:query", type = "admin")
    public ResponseDTO<CustomOrderVO> queryDetail(@PathVariable Long id) {
        // 明细继承单头范围。
        return ResponseDTO.ok(service.detail(id));
    }

    /** 核对原单范围 -> 仅读时间和操作。 */
    @GetMapping("/{id}/history")
    @Operation(summary = "查询定制单与生产通知变更历史")
    @SaCheckPermission(value = {"order:custom:query","support:dataChangeLog:query"}, type = "admin")
    public ResponseDTO<List<CustomOrderVO.History>> queryHistory(@PathVariable Long id) {
        // 不返回原文或人员主键。
        return ResponseDTO.ok(service.history(id));
    }

    /** 完整查询 -> 空结果提示或授权列导出。 */
    @GetMapping("/exports")
    @Operation(summary = "导出定制单与生产通知")
    @SaCheckPermission(value = {"order:custom:query","order:custom:export"}, type = "admin")
    public void exportExcel(@Valid @ModelAttribute CustomOrderQueryDTO input, HttpServletResponse response) throws IOException {
        // 流输出前校验授权与结果。
        var sheet = service.export(input);
        if (sheet.rows().isEmpty()) {
            // 不生成只有标题的文件。
            responses.write(response, ResponseDTO.userErrorParam("当前筛选条件下没有可导出的单据"));
            return;
        }
        // 列名和值均由服务端提供。
        ExcelUtil.exportExcelWithDynamicColumns(response, "定制单与生产通知.xlsx", null, sheet.rows(), sheet.columns());
    }

    /** 校验参数 -> 新增 -> 返回单据主键。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary = "新增定制单与生产通知")
    @SaCheckPermission(value = {"order:custom:query","order:custom:add"}, type = "admin")
    public ResponseDTO<String> createRecord(@Valid @RequestBody CustomOrderUpdateDTO input) {
        // 单据与跨域操作在同一事务中办理。
        return ResponseDTO.ok(service.save(input, Action.add));
    }

    /** 校验参数 -> 修改 -> 返回单据主键。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "修改定制单与生产通知")
    @SaCheckPermission(value = {"order:custom:query","order:custom:update"}, type = "admin")
    public ResponseDTO<String> updateRecord(@Valid @RequestBody CustomOrderUpdateDTO input) {
        // 单据与跨域操作在同一事务中办理。
        return ResponseDTO.ok(service.save(input, Action.update));
    }

    /**
     * 带入款号技术资料。执行流程：校验单据主键及版本 -> 锁定来源并带入草稿 -> 返回原主键。
     * @param input 已保存草稿和当前版本
     * @return 原单主键，来源失效、无权或非草稿时拒绝整单
     */
    @PutMapping("/technical-snapshot")
    @RepeatSubmit
    @Operation(summary = "带入款号技术资料")
    @SaCheckPermission(value = {"order:custom:query","order:custom:update","order:custom:technical"}, type = "admin")
    public ResponseDTO<String> executeCaptureTechnicalSnapshot(@Valid @RequestBody CustomOrderUpdateDTO.Action input) {
        // 使用原草稿的版本、状态与审计边界，客户端不能直接提交资料。
        return ResponseDTO.ok(service.transition(input, Action.technical));
    }

    /** 校验参数 -> 提交 -> 返回单据主键。 */
    @PutMapping("/submit")
    @RepeatSubmit
    @Operation(summary = "提交定制单与生产通知")
    @SaCheckPermission(value = {"order:custom:query","order:custom:submit"}, type = "admin")
    public ResponseDTO<String> executeSubmit(@Valid @RequestBody CustomOrderUpdateDTO.Action input) {
        // 单据与跨域操作在同一事务中办理。
        return ResponseDTO.ok(service.transition(input, Action.submit));
    }

    /** 校验参数 -> 撤回 -> 返回单据主键。 */
    @PutMapping("/withdraw")
    @RepeatSubmit
    @Operation(summary = "撤回定制单与生产通知")
    @SaCheckPermission(value = {"order:custom:query","order:custom:withdraw"}, type = "admin")
    public ResponseDTO<String> executeWithdraw(@Valid @RequestBody CustomOrderUpdateDTO.Action input) {
        // 单据与跨域操作在同一事务中办理。
        return ResponseDTO.ok(service.transition(input, Action.withdraw));
    }

    /** 校验参数 -> 审核 -> 返回单据主键。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @Operation(summary = "审核定制单与生产通知")
    @SaCheckPermission(value = {"order:custom:query","order:custom:approve"}, type = "admin")
    public ResponseDTO<String> executeApprove(@Valid @RequestBody CustomOrderUpdateDTO.Action input) {
        // 单据与跨域操作在同一事务中办理。
        return ResponseDTO.ok(service.transition(input, Action.approve));
    }

    /** 校验参数 -> 撤审 -> 返回单据主键。 */
    @PutMapping("/unapprove")
    @RepeatSubmit
    @Operation(summary = "撤审定制单与生产通知")
    @SaCheckPermission(value = {"order:custom:query","order:custom:unapprove"}, type = "admin")
    public ResponseDTO<String> executeUnapprove(@Valid @RequestBody CustomOrderUpdateDTO.Action input) {
        // 单据与跨域操作在同一事务中办理。
        return ResponseDTO.ok(service.transition(input, Action.unapprove));
    }

    /** 校验参数 -> 财审 -> 返回单据主键。 */
    @PutMapping("/finance")
    @RepeatSubmit
    @Operation(summary = "财审定制单与生产通知")
    @SaCheckPermission(value = {"order:custom:query","order:custom:finance"}, type = "admin")
    public ResponseDTO<String> executeFinancialReview(@Valid @RequestBody CustomOrderUpdateDTO.Action input) {
        // 单据与跨域操作在同一事务中办理。
        return ResponseDTO.ok(service.transition(input, Action.finance));
    }

    /** 校验参数 -> 撤销财审 -> 返回单据主键。 */
    @PutMapping("/unfinance")
    @RepeatSubmit
    @Operation(summary = "撤销财审定制单与生产通知")
    @SaCheckPermission(value = {"order:custom:query","order:custom:unfinance"}, type = "admin")
    public ResponseDTO<String> executeFinancialReviewReversal(@Valid @RequestBody CustomOrderUpdateDTO.Action input) {
        // 单据与跨域操作在同一事务中办理。
        return ResponseDTO.ok(service.transition(input, Action.unfinance));
    }

    /** 校验参数 -> 确认转生产 -> 返回单据主键。 */
    @PutMapping("/produce")
    @RepeatSubmit
    @Operation(summary = "确认转生产通知")
    @SaCheckPermission(value = {"order:custom:query","order:custom:produce"}, type = "admin")
    public ResponseDTO<String> executeProductionTransfer(@Valid @RequestBody CustomOrderUpdateDTO.ProductionAction input) {
        // 单据与跨域操作在同一事务中办理。
        return ResponseDTO.ok(service.productionAction(input, Action.produce));
    }

    /** 校验参数 -> 撤销转生产 -> 返回单据主键。 */
    @PutMapping("/reverse")
    @RepeatSubmit
    @Operation(summary = "撤销转生产通知")
    @SaCheckPermission(value = {"order:custom:query","order:custom:reverse"}, type = "admin")
    public ResponseDTO<String> executeReverse(@Valid @RequestBody CustomOrderUpdateDTO.ProductionAction input) {
        // 单据与跨域操作在同一事务中办理。
        return ResponseDTO.ok(service.productionAction(input, Action.reverse));
    }

    /** 校验参数 -> 作废 -> 返回单据主键。 */
    @PutMapping("/cancel")
    @RepeatSubmit
    @Operation(summary = "作废定制单与生产通知")
    @SaCheckPermission(value = {"order:custom:query","order:custom:cancel"}, type = "admin")
    public ResponseDTO<String> executeCancel(@Valid @RequestBody CustomOrderUpdateDTO.Action input) {
        // 单据与跨域操作在同一事务中办理。
        return ResponseDTO.ok(service.transition(input, Action.cancel));
    }
}
