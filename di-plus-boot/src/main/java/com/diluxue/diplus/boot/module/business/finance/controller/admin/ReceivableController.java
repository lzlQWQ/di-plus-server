package com.diluxue.diplus.boot.module.business.finance.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.ReceivableUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.ReceivableVO;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceExpenseFiles;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceService;
import com.diluxue.diplus.boot.module.business.finance.service.ReceivableService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 按单据和动作独立授权，开放平台可逐条授予。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/finance")
@Tag(name = "应收复核与待预收")
@OperateLog(recordResponseData = false)
@RequiredArgsConstructor
public class ReceivableController {
    private final ReceivableService service;
    private final FinanceService finance;
    private final FinanceExpenseFiles files;

    /** 按来源逐行新建独立应收对账单。 */
    @PostMapping("/receivablestatement/reviews/group")
    @SaCheckPermission(value = {"finance:receivablestatement:query", "finance:receivablestatement:group",
            "finance:receivablestatement:add", "finance:receivablestatement:source"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "按来源批量生成应收对账单")
    public ResponseDTO<List<String>> generateStatements(@Valid @RequestBody FinanceUpdateDTO input) {
        return ResponseDTO.ok(finance.group(FinanceKind.receivablestatement, "group", input));
    }

    /** 应收异常费用单财务驳回。 */
    @PutMapping("/receivableexpense/reject")
    @Operation(summary = "应收异常费用单财务驳回")
    @SaCheckPermission(value = {"finance:receivableexpense:query", "finance:receivableexpense:reject"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeRejectReceivableExpense(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.receivableexpense, "reject", input));
    }

    /** 应收异常费用单批量财审。 */
    @PutMapping("/receivableexpense/financeApprove")
    @Operation(summary = "应收异常费用单批量财审")
    @SaCheckPermission(value = {"finance:receivableexpense:query", "finance:receivableexpense:financeApprove"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeFinancialApproveReceivableExpense(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.receivableexpense, "financeApprove", input));
    }

    /** 应收异常费用单撤销财审。 */
    @PutMapping("/receivableexpense/financeRevoke")
    @Operation(summary = "应收异常费用单撤销财审")
    @SaCheckPermission(value = {"finance:receivableexpense:query", "finance:receivableexpense:financeRevoke"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeFinancialRevokeReceivableExpense(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.receivableexpense, "financeRevoke", input));
    }

    /** 应收对账单财务驳回。 */
    @PutMapping("/receivablestatement/reject")
    @Operation(summary = "应收对账单财务驳回")
    @SaCheckPermission(value = {"finance:receivablestatement:query", "finance:receivablestatement:reject"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeRejectReceivableStatement(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.receivablestatement, "reject", input));
    }

    /** 应收对账单批量财审。 */
    @PutMapping("/receivablestatement/financeApprove")
    @Operation(summary = "应收对账单批量财审")
    @SaCheckPermission(value = {"finance:receivablestatement:query", "finance:receivablestatement:financeApprove"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeFinancialApproveReceivableStatement(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.receivablestatement, "financeApprove", input));
    }

    /** 应收对账单撤销财审。 */
    @PutMapping("/receivablestatement/financeRevoke")
    @Operation(summary = "应收对账单撤销财审")
    @SaCheckPermission(value = {"finance:receivablestatement:query", "finance:receivablestatement:financeRevoke"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeFinancialRevokeReceivableStatement(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.receivablestatement, "financeRevoke", input));
    }

    /** 应收对账单批量开票登记。 */
    @PutMapping("/receivablestatement/invoice")
    @Operation(summary = "应收对账单批量开票登记")
    @SaCheckPermission(value = {"finance:receivablestatement:query", "finance:receivablestatement:invoice"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeInvoiceReceivableStatement(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.receivablestatement, "invoice", input));
    }

    /** 应收对账单发票审核。 */
    @PutMapping("/receivablestatement/invoiceApprove")
    @Operation(summary = "应收对账单发票审核")
    @SaCheckPermission(value = {"finance:receivablestatement:query", "finance:receivablestatement:invoiceApprove"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeInvoiceApproveReceivableStatement(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.receivablestatement, "invoiceApprove", input));
    }

    /** 应收对账单撤销发票审核。 */
    @PutMapping("/receivablestatement/invoiceRevoke")
    @Operation(summary = "应收对账单撤销发票审核")
    @SaCheckPermission(value = {"finance:receivablestatement:query", "finance:receivablestatement:invoiceRevoke"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeInvoiceRevokeReceivableStatement(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.receivablestatement, "invoiceRevoke", input));
    }

    /** 应收对账单撤销开票登记。 */
    @PutMapping("/receivablestatement/invoiceClear")
    @Operation(summary = "应收对账单撤销开票登记")
    @SaCheckPermission(value = {"finance:receivablestatement:query", "finance:receivablestatement:invoiceClear"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeInvoiceClearReceivableStatement(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.receivablestatement, "invoiceClear", input));
    }

    /** 收款单财务驳回。 */
    @PutMapping("/receipt/reject")
    @Operation(summary = "收款单财务驳回")
    @SaCheckPermission(value = {"finance:receipt:query", "finance:receipt:reject"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeRejectReceipt(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.receipt, "reject", input));
    }

    /** 收款单批量财审。 */
    @PutMapping("/receipt/financeApprove")
    @Operation(summary = "收款单批量财审")
    @SaCheckPermission(value = {"finance:receipt:query", "finance:receipt:financeApprove"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeFinancialApproveReceipt(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.receipt, "financeApprove", input));
    }

    /** 收款单撤销财审。 */
    @PutMapping("/receipt/financeRevoke")
    @Operation(summary = "收款单撤销财审")
    @SaCheckPermission(value = {"finance:receipt:query", "finance:receipt:financeRevoke"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeFinancialRevokeReceipt(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.receipt, "financeRevoke", input));
    }

    /** 预收款单财务驳回。 */
    @PutMapping("/advance/reject")
    @Operation(summary = "预收款单财务驳回")
    @SaCheckPermission(value = {"finance:advance:query", "finance:advance:reject"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeRejectAdvance(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.advance, "reject", input));
    }

    /** 预收款单批量财审。 */
    @PutMapping("/advance/financeApprove")
    @Operation(summary = "预收款单批量财审")
    @SaCheckPermission(value = {"finance:advance:query", "finance:advance:financeApprove"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeFinancialApproveAdvance(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.advance, "financeApprove", input));
    }

    /** 预收款单撤销财审。 */
    @PutMapping("/advance/financeRevoke")
    @Operation(summary = "预收款单撤销财审")
    @SaCheckPermission(value = {"finance:advance:query", "finance:advance:financeRevoke"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeFinancialRevokeAdvance(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.advance, "financeRevoke", input));
    }

    /** 预收款单批量开票登记。 */
    @PutMapping("/advance/invoice")
    @Operation(summary = "预收款单批量开票登记")
    @SaCheckPermission(value = {"finance:advance:query", "finance:advance:invoice"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeInvoiceAdvance(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.advance, "invoice", input));
    }

    /** 预收款单发票审核。 */
    @PutMapping("/advance/invoiceApprove")
    @Operation(summary = "预收款单发票审核")
    @SaCheckPermission(value = {"finance:advance:query", "finance:advance:invoiceApprove"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeInvoiceApproveAdvance(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.advance, "invoiceApprove", input));
    }

    /** 预收款单撤销发票审核。 */
    @PutMapping("/advance/invoiceRevoke")
    @Operation(summary = "预收款单撤销发票审核")
    @SaCheckPermission(value = {"finance:advance:query", "finance:advance:invoiceRevoke"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeInvoiceRevokeAdvance(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.advance, "invoiceRevoke", input));
    }

    /** 预收款单撤销开票登记。 */
    @PutMapping("/advance/invoiceClear")
    @Operation(summary = "预收款单撤销开票登记")
    @SaCheckPermission(value = {"finance:advance:query", "finance:advance:invoiceClear"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeInvoiceClearAdvance(@Valid @RequestBody ReceivableUpdateDTO input) {
        return ResponseDTO.ok(service.review(FinanceKind.advance, "invoiceClear", input));
    }

    /** 预收款单待预收查询。 */
    @GetMapping("/advance/pool")
    @Operation(summary = "预收款单待预收查询")
    @SaCheckPermission(value = {"finance:advance:query", "finance:advance:pool"}, type = "admin")
    public ResponseDTO<List<ReceivableVO>> queryPool(@RequestParam(required = false) @Size(max = 100) String keyword) {
        return ResponseDTO.ok(service.pool(keyword));
    }

    /** 预收款单关闭待预收。 */
    @PutMapping("/advance/closePool")
    @Operation(summary = "预收款单关闭待预收")
    @SaCheckPermission(value = {"finance:advance:query", "finance:advance:closePool"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeClosePoolAdvance(@Valid @RequestBody ReceivableUpdateDTO.Pool input) {
        return ResponseDTO.ok(service.changePool(input, true));
    }

    /** 预收款单恢复待预收。 */
    @PutMapping("/advance/reopenPool")
    @Operation(summary = "预收款单恢复待预收")
    @SaCheckPermission(value = {"finance:advance:query", "finance:advance:reopenPool"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<ReceivableVO.Result> executeReopenPoolAdvance(@Valid @RequestBody ReceivableUpdateDTO.Pool input) {
        return ResponseDTO.ok(service.changePool(input, false));
    }

    /** 上传凭据 -> 验证草稿权限 -> 原单保存时认领。 */
    @PostMapping(value = "/receipt/imageFileId1/uploads", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"finance:receipt:query", "support:file:upload"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "上传收款单凭据图片一")
    public ResponseDTO<FileVO> uploadReceipt1(@RequestParam(required = false) @Positive Long documentId,
                                                      @RequestParam("file") MultipartFile file) {
        // 受保护图片槽位不能由客户端覆盖。
        return ResponseDTO.ok(files.upload(FinanceKind.receipt, "imageFileId1", documentId, file));
    }

    /** 复核原单及文件所属 -> 通过受控文件流读取图片。 */
    @GetMapping("/receipt/imageFileId1/files/{fileId}")
    @SaCheckPermission(value = "finance:receipt:query", type = "admin")
    @Operation(summary = "读取收款单凭据图片一")
    public void downloadReceiptImage1(@PathVariable @Positive Long fileId, @RequestParam(required = false) @Positive Long documentId,
                                     @RequestParam(defaultValue = "false") boolean download, HttpServletResponse response) throws IOException {
        // 流式读取，不生成可外发的直链。
        files.stream(FinanceKind.receipt, "imageFileId1", documentId, fileId, download, response);
    }

    /** 上传凭据 -> 验证草稿权限 -> 原单保存时认领。 */
    @PostMapping(value = "/receipt/imageFileId2/uploads", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"finance:receipt:query", "support:file:upload"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "上传收款单凭据图片二")
    public ResponseDTO<FileVO> uploadReceipt2(@RequestParam(required = false) @Positive Long documentId,
                                                      @RequestParam("file") MultipartFile file) {
        // 受保护图片槽位不能由客户端覆盖。
        return ResponseDTO.ok(files.upload(FinanceKind.receipt, "imageFileId2", documentId, file));
    }

    /** 复核原单及文件所属 -> 通过受控文件流读取图片。 */
    @GetMapping("/receipt/imageFileId2/files/{fileId}")
    @SaCheckPermission(value = "finance:receipt:query", type = "admin")
    @Operation(summary = "读取收款单凭据图片二")
    public void downloadReceiptImage2(@PathVariable @Positive Long fileId, @RequestParam(required = false) @Positive Long documentId,
                                     @RequestParam(defaultValue = "false") boolean download, HttpServletResponse response) throws IOException {
        // 流式读取，不生成可外发的直链。
        files.stream(FinanceKind.receipt, "imageFileId2", documentId, fileId, download, response);
    }

    /** 上传凭据 -> 验证草稿权限 -> 原单保存时认领。 */
    @PostMapping(value = "/receivableexpense/imageFileId1/uploads", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"finance:receivableexpense:query", "support:file:upload"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "上传应收异常费用凭据图片一")
    public ResponseDTO<FileVO> uploadReceivableexpense1(@RequestParam(required = false) @Positive Long documentId,
                                                      @RequestParam("file") MultipartFile file) {
        // 受保护图片槽位不能由客户端覆盖。
        return ResponseDTO.ok(files.upload(FinanceKind.receivableexpense, "imageFileId1", documentId, file));
    }

    /** 复核原单及文件所属 -> 通过受控文件流读取图片。 */
    @GetMapping("/receivableexpense/imageFileId1/files/{fileId}")
    @SaCheckPermission(value = "finance:receivableexpense:query", type = "admin")
    @Operation(summary = "读取应收异常费用凭据图片一")
    public void downloadReceivableExpenseImage1(@PathVariable @Positive Long fileId, @RequestParam(required = false) @Positive Long documentId,
                                     @RequestParam(defaultValue = "false") boolean download, HttpServletResponse response) throws IOException {
        // 流式读取，不生成可外发的直链。
        files.stream(FinanceKind.receivableexpense, "imageFileId1", documentId, fileId, download, response);
    }

    /** 上传凭据 -> 验证草稿权限 -> 原单保存时认领。 */
    @PostMapping(value = "/receivableexpense/imageFileId2/uploads", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"finance:receivableexpense:query", "support:file:upload"}, type = "admin")
    @RepeatSubmit
    @Operation(summary = "上传应收异常费用凭据图片二")
    public ResponseDTO<FileVO> uploadReceivableexpense2(@RequestParam(required = false) @Positive Long documentId,
                                                      @RequestParam("file") MultipartFile file) {
        // 受保护图片槽位不能由客户端覆盖。
        return ResponseDTO.ok(files.upload(FinanceKind.receivableexpense, "imageFileId2", documentId, file));
    }

    /** 复核原单及文件所属 -> 通过受控文件流读取图片。 */
    @GetMapping("/receivableexpense/imageFileId2/files/{fileId}")
    @SaCheckPermission(value = "finance:receivableexpense:query", type = "admin")
    @Operation(summary = "读取应收异常费用凭据图片二")
    public void downloadReceivableExpenseImage2(@PathVariable @Positive Long fileId, @RequestParam(required = false) @Positive Long documentId,
                                     @RequestParam(defaultValue = "false") boolean download, HttpServletResponse response) throws IOException {
        // 流式读取，不生成可外发的直链。
        files.stream(FinanceKind.receivableexpense, "imageFileId2", documentId, fileId, download, response);
    }
}
