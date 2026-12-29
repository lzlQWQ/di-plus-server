package com.diluxue.diplus.boot.module.business.stock.incoming.controller.admin;

import com.diluxue.diplus.boot.module.business.stock.incoming.domain.dto.*;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.vo.*;
import com.diluxue.diplus.boot.module.business.stock.incoming.service.IncomingService;
import com.diluxue.diplus.boot.module.business.stock.incoming.constant.*;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.*;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import java.util.List;
import java.io.IOException;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 客供来料加工，操作独立授权及防重复提交。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "客供来料加工")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/stock/incoming")
public class IncomingController {
    private final IncomingService service;

    /** 校验独立操作权 -> 查询 -> 按原单授权返回，失败由全局异常链处理。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"stock:incoming:query"}, type = "admin")
    @Operation(summary = "来料加工·查询")
    public ResponseDTO<PageResult<IncomingVO>> queryPage(@Valid @ModelAttribute IncomingQueryDTO query) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 校验独立操作权 -> 详情 -> 按原单授权返回，失败由全局异常链处理。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"stock:incoming:query"}, type = "admin")
    @Operation(summary = "来料加工·详情")
    public ResponseDTO<IncomingVO> queryDetail(@PathVariable Long id) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 校验独立操作权 -> 可操作仓库 -> 按原单授权返回，失败由全局异常链处理。 */
    @GetMapping("/options")
    @SaCheckPermission(value = {"stock:incoming:query"}, type = "admin")
    @Operation(summary = "来料加工·可操作仓库")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam(required = false) String keyword) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.queryOptions(keyword));
    }

    /** 校验独立操作权 -> 做板 -> 按原单授权返回，失败由全局异常链处理。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:incoming:query", "stock:incoming:add"}, type = "admin")
    @Operation(summary = "来料加工·做板")
    public ResponseDTO<String> create(@Valid @RequestBody IncomingAddDTO input) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.create(input));
    }

    /** 无做板时直接创建客供收货草稿，单独授权，禁止传入做板来源。 */
    @PostMapping("/direct-receipts")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:incoming:query", "stock:incoming:directReceive"}, type = "admin")
    @Operation(summary = "来料加工·直接收货")
    public ResponseDTO<String> createDirectReceipt(@Valid @RequestBody IncomingAddDTO.DirectReceipt input) {
        // 交易失败由全局异常链处理，成功返回收货单主键。
        return ResponseDTO.ok(service.createDirectReceipt(input));
    }

    /** 校验独立操作权 -> 修改草稿 -> 按原单授权返回，失败由全局异常链处理。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:incoming:query", "stock:incoming:update"}, type = "admin")
    @Operation(summary = "来料加工·修改草稿")
    public ResponseDTO<String> update(@Valid @RequestBody IncomingUpdateDTO input) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.updateDraft(input));
    }

    /** 校验独立操作权 -> 收货 -> 按原单授权返回，失败由全局异常链处理。 */
    @PostMapping("/receipts")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:incoming:query", "stock:incoming:receive"}, type = "admin")
    @Operation(summary = "来料加工·收货")
    public ResponseDTO<String> receive(@Valid @RequestBody IncomingAddDTO.Transfer input) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.transfer(input, IncomingKind.RECEIPT));
    }

    /** 校验独立操作权 -> 发货 -> 按原单授权返回，失败由全局异常链处理。 */
    @PostMapping("/shipments")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:incoming:query", "stock:incoming:ship"}, type = "admin")
    @Operation(summary = "来料加工·发货")
    public ResponseDTO<String> executeShip(@Valid @RequestBody IncomingAddDTO.Transfer input) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.transfer(input, IncomingKind.SHIPMENT));
    }

    /** 校验独立操作权 -> 退货 -> 按原单授权返回，失败由全局异常链处理。 */
    @PostMapping("/returns")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:incoming:query", "stock:incoming:return"}, type = "admin")
    @Operation(summary = "来料加工·退货")
    public ResponseDTO<String> executeReturnGoods(@Valid @RequestBody IncomingAddDTO.Transfer input) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.transfer(input, IncomingKind.RETURN));
    }

    /** 校验独立操作权 -> 结算 -> 按原单授权返回，失败由全局异常链处理。 */
    @PostMapping("/settlements")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:incoming:query", "stock:incoming:settle"}, type = "admin")
    @Operation(summary = "来料加工·结算")
    public ResponseDTO<String> executeSettle(@Valid @RequestBody IncomingAddDTO.Transfer input) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.transfer(input, IncomingKind.SETTLEMENT));
    }

    /** 校验独立操作权 -> 审核 -> 按原单授权返回，失败由全局异常链处理。 */
    @PutMapping("/approval")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:incoming:query", "stock:incoming:approve"}, type = "admin")
    @Operation(summary = "来料加工·审核")
    public ResponseDTO<String> executeApprove(@Valid @RequestBody IncomingUpdateDTO.Transition input) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.transition(input, IncomingAction.APPROVE));
    }

    /** 校验独立操作权 -> 撤审 -> 按原单授权返回，失败由全局异常链处理。 */
    @PutMapping("/withdrawal")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:incoming:query", "stock:incoming:unapprove"}, type = "admin")
    @Operation(summary = "来料加工·撤审")
    public ResponseDTO<String> executeUnapprove(@Valid @RequestBody IncomingUpdateDTO.Transition input) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.transition(input, IncomingAction.UNAPPROVE));
    }

    /** 校验独立操作权 -> 过账 -> 按原单授权返回，失败由全局异常链处理。 */
    @PutMapping("/posting")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:incoming:query", "stock:incoming:post"}, type = "admin")
    @Operation(summary = "来料加工·过账")
    public ResponseDTO<String> executePost(@Valid @RequestBody IncomingUpdateDTO.Transition input) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.transition(input, IncomingAction.POST));
    }

    /** 校验独立操作权 -> 冲销 -> 按原单授权返回，失败由全局异常链处理。 */
    @PutMapping("/reversal")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:incoming:query", "stock:incoming:reverse"}, type = "admin")
    @Operation(summary = "来料加工·冲销")
    public ResponseDTO<String> executeReverse(@Valid @RequestBody IncomingUpdateDTO.Transition input) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.transition(input, IncomingAction.REVERSE));
    }

    /** 校验独立操作权 -> 作废 -> 按原单授权返回，失败由全局异常链处理。 */
    @PutMapping("/cancellation")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:incoming:query", "stock:incoming:cancel"}, type = "admin")
    @Operation(summary = "来料加工·作废")
    public ResponseDTO<String> executeCancel(@Valid @RequestBody IncomingUpdateDTO.Transition input) {
        // 服务层复核做板范围和仓库权限。
        return ResponseDTO.ok(service.transition(input, IncomingAction.CANCEL));
    }

    /** 校验独立操作权 -> 导出 -> 按原单授权返回，失败由全局异常链处理。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"stock:incoming:query", "stock:incoming:export"}, type = "admin")
    @Operation(summary = "来料加工·导出")
    public void exportExcel(@Valid @ModelAttribute IncomingQueryDTO query, HttpServletResponse response) throws IOException {
        // 固定字段由统一导出工具再次验权，授权主表动态列按相同的记录顺序追加。
        var sheet = service.exportRows(query);
        ExcelUtil.exportExcelWithDynamicColumns(response, "客供来料加工.xlsx", IncomingExcelVO.class, sheet.rows(), sheet.columns());
    }
}
