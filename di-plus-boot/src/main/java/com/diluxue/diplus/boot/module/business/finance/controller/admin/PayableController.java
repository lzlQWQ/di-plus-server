package com.diluxue.diplus.boot.module.business.finance.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceExpenseFiles;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.finance.service.PayableService;
import com.diluxue.diplus.boot.module.business.finance.service.PayableService.Action;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 应付操作按入口和动作分别授权，不开放可写入任意类型或状态的通用参数。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/finance")
@SaCheckLogin(type = "admin")
@RequiredArgsConstructor
@Tag(name = "应付审批与发票")
@OperateLog(recordResponseData = false)
public class PayableController {
    private final PayableService service;
    private final FinanceExpenseFiles files;

    /** 应付调账提交。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payableadjust/reviews/submit")
    @SaCheckPermission(value = {"finance:payableadjust:query", "finance:payableadjust:submit"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付调账提交")
    public ResponseDTO<List<String>> executeSubmitPayableAdjustment(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payableadjust, Action.submit, input));
    }

    /** 应付调账撤回提交。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payableadjust/reviews/withdraw")
    @SaCheckPermission(value = {"finance:payableadjust:query", "finance:payableadjust:withdraw"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付调账撤回提交")
    public ResponseDTO<List<String>> executeWithdrawPayableAdjustment(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payableadjust, Action.withdraw, input));
    }

    /** 应付异常费用提交。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payableexpense/reviews/submit")
    @SaCheckPermission(value = {"finance:payableexpense:query", "finance:payableexpense:submit"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付异常费用提交")
    public ResponseDTO<List<String>> executeSubmitPayableExpense(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payableexpense, Action.submit, input));
    }

    /** 应付异常费用撤回提交。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payableexpense/reviews/withdraw")
    @SaCheckPermission(value = {"finance:payableexpense:query", "finance:payableexpense:withdraw"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付异常费用撤回提交")
    public ResponseDTO<List<String>> executeWithdrawPayableExpense(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payableexpense, Action.withdraw, input));
    }

    /** 应付异常费用财审。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payableexpense/reviews/financeCheck")
    @SaCheckPermission(value = {"finance:payableexpense:query", "finance:payableexpense:financeCheck"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付异常费用财审")
    public ResponseDTO<List<String>> executeFinancialCheckPayableExpense(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payableexpense, Action.financeCheck, input));
    }

    /** 应付异常费用撤销财审。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payableexpense/reviews/financeUndo")
    @SaCheckPermission(value = {"finance:payableexpense:query", "finance:payableexpense:financeUndo"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付异常费用撤销财审")
    public ResponseDTO<List<String>> executeFinancialUndoPayableExpense(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payableexpense, Action.financeUndo, input));
    }

    /** 应付对账提交。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payablestatement/reviews/submit")
    @SaCheckPermission(value = {"finance:payablestatement:query", "finance:payablestatement:submit", "finance:payablestatement:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付对账提交")
    public ResponseDTO<List<String>> executeSubmitPayableStatement(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payablestatement, Action.submit, input));
    }

    /** 应付对账撤回提交。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payablestatement/reviews/withdraw")
    @SaCheckPermission(value = {"finance:payablestatement:query", "finance:payablestatement:withdraw", "finance:payablestatement:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付对账撤回提交")
    public ResponseDTO<List<String>> executeWithdrawPayableStatement(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payablestatement, Action.withdraw, input));
    }

    /** 应付对账财审。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payablestatement/reviews/financeCheck")
    @SaCheckPermission(value = {"finance:payablestatement:query", "finance:payablestatement:financeCheck", "finance:payablestatement:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付对账财审")
    public ResponseDTO<List<String>> executeFinancialCheckPayableStatement(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payablestatement, Action.financeCheck, input));
    }

    /** 应付对账撤销财审。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payablestatement/reviews/financeUndo")
    @SaCheckPermission(value = {"finance:payablestatement:query", "finance:payablestatement:financeUndo", "finance:payablestatement:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付对账撤销财审")
    public ResponseDTO<List<String>> executeFinancialUndoPayableStatement(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payablestatement, Action.financeUndo, input));
    }

    /** 应付对账主管审批。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payablestatement/reviews/managerCheck")
    @SaCheckPermission(value = {"finance:payablestatement:query", "finance:payablestatement:managerCheck", "finance:payablestatement:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付对账主管审批")
    public ResponseDTO<List<String>> executeManagerCheckPayableStatement(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payablestatement, Action.managerCheck, input));
    }

    /** 应付对账撤销主管审批。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payablestatement/reviews/managerUndo")
    @SaCheckPermission(value = {"finance:payablestatement:query", "finance:payablestatement:managerUndo", "finance:payablestatement:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付对账撤销主管审批")
    public ResponseDTO<List<String>> executeManagerUndoPayableStatement(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payablestatement, Action.managerUndo, input));
    }

    /** 应付对账登记发票。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payablestatement/reviews/invoice")
    @SaCheckPermission(value = {"finance:payablestatement:query", "finance:payablestatement:invoice", "finance:payablestatement:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付对账登记发票")
    public ResponseDTO<List<String>> executeInvoicePayableStatement(@RequestBody @Valid FinanceUpdateDTO.Invoice input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.invoice(FinanceKind.payablestatement, input));
    }

    /** 应付对账发票审核。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payablestatement/reviews/invoiceCheck")
    @SaCheckPermission(value = {"finance:payablestatement:query", "finance:payablestatement:invoiceCheck", "finance:payablestatement:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付对账发票审核")
    public ResponseDTO<List<String>> executeInvoiceCheckPayableStatement(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payablestatement, Action.invoiceCheck, input));
    }

    /** 应付对账撤销发票审核。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payablestatement/reviews/invoiceUndo")
    @SaCheckPermission(value = {"finance:payablestatement:query", "finance:payablestatement:invoiceUndo", "finance:payablestatement:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付对账撤销发票审核")
    public ResponseDTO<List<String>> executeInvoiceUndoPayableStatement(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payablestatement, Action.invoiceUndo, input));
    }

    /** 应付对账确认明细。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payablestatement/reviews/confirmLines")
    @SaCheckPermission(value = {"finance:payablestatement:query", "finance:payablestatement:confirmLines", "finance:payablestatement:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付对账确认明细")
    public ResponseDTO<List<String>> executeConfirmPayableStatementLines(@RequestBody @Valid FinanceUpdateDTO.Details input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.details(FinanceKind.payablestatement, Action.confirmLines, input));
    }

    /** 应付对账撤销明细确认。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payablestatement/reviews/resetLines")
    @SaCheckPermission(value = {"finance:payablestatement:query", "finance:payablestatement:resetLines", "finance:payablestatement:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付对账撤销明细确认")
    public ResponseDTO<List<String>> resetLinesPayablestatement(@RequestBody @Valid FinanceUpdateDTO.Details input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.details(FinanceKind.payablestatement, Action.resetLines, input));
    }

    /** 应付对账批量调价。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payablestatement/reviews/price")
    @SaCheckPermission(value = {"finance:payablestatement:query", "finance:payablestatement:price", "finance:payablestatement:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付对账批量调价")
    public ResponseDTO<List<String>> updatePayableStatementPrice(@RequestBody @Valid FinanceUpdateDTO.Details input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.details(FinanceKind.payablestatement, Action.price, input));
    }

    /** 应付对账批量组单。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PostMapping("/payablestatement/reviews/group")
    @SaCheckPermission(value = {"finance:payablestatement:query", "finance:payablestatement:group", "finance:payablestatement:source", "finance:payablestatement:add"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "应付对账批量组单")
    public ResponseDTO<List<String>> generatePayableStatements(@RequestBody @Valid FinanceUpdateDTO input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.group(FinanceKind.payablestatement, Action.group, input));
    }

    /** 上传凭据 -> 验证草稿权限 -> 原单保存时认领。 */
    @PostMapping(value = "/payablestatement/imageFileId1/uploads", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"finance:payablestatement:query", "support:file:upload"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "上传应付对账凭据图片一")
    public ResponseDTO<FileVO> uploadPayablestatement1(@RequestParam(required = false) @Positive Long documentId,
                                                      @RequestParam("file") MultipartFile file) {
        // 受保护图片槽位不能由客户端覆盖。
        return ResponseDTO.ok(files.upload(FinanceKind.payablestatement, "imageFileId1", documentId, file));
    }

    /** 复核原单及文件所属 -> 通过受控文件流读取图片。 */
    @GetMapping("/payablestatement/imageFileId1/files/{fileId}")
    @SaCheckPermission(value = "finance:payablestatement:query", type = "admin")
    @Operation(summary = "读取应付对账凭据图片一")
    public void downloadPayableStatementImage1(@PathVariable @Positive Long fileId, @RequestParam(required = false) @Positive Long documentId,
                                     @RequestParam(defaultValue = "false") boolean download, HttpServletResponse response) throws IOException {
        // 流式读取，不生成可外发的直链。
        files.stream(FinanceKind.payablestatement, "imageFileId1", documentId, fileId, download, response);
    }

    /** 上传凭据 -> 验证草稿权限 -> 原单保存时认领。 */
    @PostMapping(value = "/payablestatement/imageFileId2/uploads", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"finance:payablestatement:query", "support:file:upload"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "上传应付对账凭据图片二")
    public ResponseDTO<FileVO> uploadPayablestatement2(@RequestParam(required = false) @Positive Long documentId,
                                                      @RequestParam("file") MultipartFile file) {
        // 受保护图片槽位不能由客户端覆盖。
        return ResponseDTO.ok(files.upload(FinanceKind.payablestatement, "imageFileId2", documentId, file));
    }

    /** 复核原单及文件所属 -> 通过受控文件流读取图片。 */
    @GetMapping("/payablestatement/imageFileId2/files/{fileId}")
    @SaCheckPermission(value = "finance:payablestatement:query", type = "admin")
    @Operation(summary = "读取应付对账凭据图片二")
    public void downloadPayableStatementImage2(@PathVariable @Positive Long fileId, @RequestParam(required = false) @Positive Long documentId,
                                     @RequestParam(defaultValue = "false") boolean download, HttpServletResponse response) throws IOException {
        // 流式读取，不生成可外发的直链。
        files.stream(FinanceKind.payablestatement, "imageFileId2", documentId, fileId, download, response);
    }

    /** 预付款提交。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/prepayment/reviews/submit")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:submit", "finance:prepayment:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款提交")
    public ResponseDTO<List<String>> executeSubmitPrepayment(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.prepayment, Action.submit, input));
    }

    /** 预付款撤回提交。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/prepayment/reviews/withdraw")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:withdraw", "finance:prepayment:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款撤回提交")
    public ResponseDTO<List<String>> executeWithdrawPrepayment(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.prepayment, Action.withdraw, input));
    }

    /** 预付款财审。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/prepayment/reviews/financeCheck")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:financeCheck", "finance:prepayment:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款财审")
    public ResponseDTO<List<String>> executeFinancialCheckPrepayment(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.prepayment, Action.financeCheck, input));
    }

    /** 预付款撤销财审。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/prepayment/reviews/financeUndo")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:financeUndo", "finance:prepayment:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款撤销财审")
    public ResponseDTO<List<String>> executeFinancialUndoPrepayment(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.prepayment, Action.financeUndo, input));
    }

    /** 预付款主管审批。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/prepayment/reviews/managerCheck")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:managerCheck", "finance:prepayment:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款主管审批")
    public ResponseDTO<List<String>> executeManagerCheckPrepayment(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.prepayment, Action.managerCheck, input));
    }

    /** 预付款撤销主管审批。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/prepayment/reviews/managerUndo")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:managerUndo", "finance:prepayment:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款撤销主管审批")
    public ResponseDTO<List<String>> executeManagerUndoPrepayment(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.prepayment, Action.managerUndo, input));
    }

    /** 预付款出纳复核。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/prepayment/reviews/cashierCheck")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:cashierCheck", "finance:prepayment:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款出纳复核")
    public ResponseDTO<List<String>> executeCashierCheckPrepayment(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.prepayment, Action.cashierCheck, input));
    }

    /** 预付款撤销出纳复核。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/prepayment/reviews/cashierUndo")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:cashierUndo", "finance:prepayment:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款撤销出纳复核")
    public ResponseDTO<List<String>> executeCashierUndoPrepayment(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.prepayment, Action.cashierUndo, input));
    }

    /** 预付款登记发票。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/prepayment/reviews/invoice")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:invoice", "finance:prepayment:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款登记发票")
    public ResponseDTO<List<String>> executeInvoicePrepayment(@RequestBody @Valid FinanceUpdateDTO.Invoice input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.invoice(FinanceKind.prepayment, input));
    }

    /** 预付款发票审核。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/prepayment/reviews/invoiceCheck")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:invoiceCheck", "finance:prepayment:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款发票审核")
    public ResponseDTO<List<String>> executeInvoiceCheckPrepayment(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.prepayment, Action.invoiceCheck, input));
    }

    /** 预付款撤销发票审核。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/prepayment/reviews/invoiceUndo")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:invoiceUndo", "finance:prepayment:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款撤销发票审核")
    public ResponseDTO<List<String>> executeInvoiceUndoPrepayment(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.prepayment, Action.invoiceUndo, input));
    }

    /** 预付款工厂批量预付。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PostMapping("/prepayment/reviews/factoryBatch")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:factoryBatch", "finance:prepayment:source", "finance:prepayment:add"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款工厂批量预付")
    public ResponseDTO<List<String>> batchCreateFactoryPrepayments(@RequestBody @Valid FinanceUpdateDTO input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.group(FinanceKind.prepayment, Action.factoryBatch, input));
    }

    /** 预付款关单。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/prepayment/reviews/close")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:close", "finance:prepayment:void"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款关单")
    public ResponseDTO<List<String>> executeClosePrepayment(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.prepayment, Action.close, input));
    }

    /** 预付款采购付款申请。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/prepayment/reviews/purchaseRequest")
    @SaCheckPermission(value = {"finance:prepayment:query", "finance:prepayment:purchaseRequest", "finance:prepayment:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "预付款采购付款申请")
    public ResponseDTO<List<String>> executePurchasePaymentRequest(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.prepayment, Action.purchaseRequest, input));
    }

    /** 上传凭据 -> 验证草稿权限 -> 原单保存时认领。 */
    @PostMapping(value = "/prepayment/imageFileId1/uploads", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"finance:prepayment:query", "support:file:upload"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "上传预付款凭据图片一")
    public ResponseDTO<FileVO> uploadPrepayment1(@RequestParam(required = false) @Positive Long documentId,
                                                      @RequestParam("file") MultipartFile file) {
        // 受保护图片槽位不能由客户端覆盖。
        return ResponseDTO.ok(files.upload(FinanceKind.prepayment, "imageFileId1", documentId, file));
    }

    /** 复核原单及文件所属 -> 通过受控文件流读取图片。 */
    @GetMapping("/prepayment/imageFileId1/files/{fileId}")
    @SaCheckPermission(value = "finance:prepayment:query", type = "admin")
    @Operation(summary = "读取预付款凭据图片一")
    public void downloadPrepaymentImage1(@PathVariable @Positive Long fileId, @RequestParam(required = false) @Positive Long documentId,
                                     @RequestParam(defaultValue = "false") boolean download, HttpServletResponse response) throws IOException {
        // 流式读取，不生成可外发的直链。
        files.stream(FinanceKind.prepayment, "imageFileId1", documentId, fileId, download, response);
    }

    /** 上传凭据 -> 验证草稿权限 -> 原单保存时认领。 */
    @PostMapping(value = "/prepayment/imageFileId2/uploads", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"finance:prepayment:query", "support:file:upload"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "上传预付款凭据图片二")
    public ResponseDTO<FileVO> uploadPrepayment2(@RequestParam(required = false) @Positive Long documentId,
                                                      @RequestParam("file") MultipartFile file) {
        // 受保护图片槽位不能由客户端覆盖。
        return ResponseDTO.ok(files.upload(FinanceKind.prepayment, "imageFileId2", documentId, file));
    }

    /** 复核原单及文件所属 -> 通过受控文件流读取图片。 */
    @GetMapping("/prepayment/imageFileId2/files/{fileId}")
    @SaCheckPermission(value = "finance:prepayment:query", type = "admin")
    @Operation(summary = "读取预付款凭据图片二")
    public void downloadPrepaymentImage2(@PathVariable @Positive Long fileId, @RequestParam(required = false) @Positive Long documentId,
                                     @RequestParam(defaultValue = "false") boolean download, HttpServletResponse response) throws IOException {
        // 流式读取，不生成可外发的直链。
        files.stream(FinanceKind.prepayment, "imageFileId2", documentId, fileId, download, response);
    }

    /** 付款单提交。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payout/reviews/submit")
    @SaCheckPermission(value = {"finance:payout:query", "finance:payout:submit", "finance:payout:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "付款单提交")
    public ResponseDTO<List<String>> executeSubmitPayout(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payout, Action.submit, input));
    }

    /** 付款单撤回提交。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payout/reviews/withdraw")
    @SaCheckPermission(value = {"finance:payout:query", "finance:payout:withdraw", "finance:payout:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "付款单撤回提交")
    public ResponseDTO<List<String>> executeWithdrawPayout(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payout, Action.withdraw, input));
    }

    /** 付款单财审。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payout/reviews/financeCheck")
    @SaCheckPermission(value = {"finance:payout:query", "finance:payout:financeCheck", "finance:payout:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "付款单财审")
    public ResponseDTO<List<String>> executeFinancialCheckPayout(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payout, Action.financeCheck, input));
    }

    /** 付款单撤销财审。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payout/reviews/financeUndo")
    @SaCheckPermission(value = {"finance:payout:query", "finance:payout:financeUndo", "finance:payout:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "付款单撤销财审")
    public ResponseDTO<List<String>> executeFinancialUndoPayout(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payout, Action.financeUndo, input));
    }

    /** 付款单出纳复核。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payout/reviews/cashierCheck")
    @SaCheckPermission(value = {"finance:payout:query", "finance:payout:cashierCheck", "finance:payout:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "付款单出纳复核")
    public ResponseDTO<List<String>> executeCashierCheckPayout(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payout, Action.cashierCheck, input));
    }

    /** 付款单撤销出纳复核。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payout/reviews/cashierUndo")
    @SaCheckPermission(value = {"finance:payout:query", "finance:payout:cashierUndo", "finance:payout:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "付款单撤销出纳复核")
    public ResponseDTO<List<String>> executeCashierUndoPayout(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payout, Action.cashierUndo, input));
    }

    /** 付款单登记发票。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payout/reviews/invoice")
    @SaCheckPermission(value = {"finance:payout:query", "finance:payout:invoice", "finance:payout:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "付款单登记发票")
    public ResponseDTO<List<String>> executeInvoicePayout(@RequestBody @Valid FinanceUpdateDTO.Invoice input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.invoice(FinanceKind.payout, input));
    }

    /** 付款单发票审核。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payout/reviews/invoiceCheck")
    @SaCheckPermission(value = {"finance:payout:query", "finance:payout:invoiceCheck", "finance:payout:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "付款单发票审核")
    public ResponseDTO<List<String>> executeInvoiceCheckPayout(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payout, Action.invoiceCheck, input));
    }

    /** 付款单撤销发票审核。校验请求 -> 核验原单和版本 -> 返回已处理单据主键。 */
    @PutMapping("/payout/reviews/invoiceUndo")
    @SaCheckPermission(value = {"finance:payout:query", "finance:payout:invoiceUndo", "finance:payout:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "付款单撤销发票审核")
    public ResponseDTO<List<String>> executeInvoiceUndoPayout(@RequestBody @Valid FinanceUpdateDTO.Review input) {
        // 入口类型由服务端固定，授权或版本冲突时整批回滚。
        return ResponseDTO.ok(service.review(FinanceKind.payout, Action.invoiceUndo, input));
    }
}
