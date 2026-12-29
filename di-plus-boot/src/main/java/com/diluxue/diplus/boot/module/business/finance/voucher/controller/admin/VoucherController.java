package com.diluxue.diplus.boot.module.business.finance.voucher.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.dto.VoucherQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.dto.VoucherUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.vo.VoucherVO;
import com.diluxue.diplus.boot.module.business.finance.voucher.service.VoucherKind;
import com.diluxue.diplus.boot.module.business.finance.voucher.service.VoucherService;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.io.IOException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;

/** 每个管理端与开放平台操作独立鉴权。 */
@RestController
@RequestMapping("/admin/accounting")
@RequiredArgsConstructor
@Tag(name="账套与记账凭证")
@OperateLog(recordResponseData=false)
public class VoucherController {
    private final PageWorkbook workbook;
    private final VoucherService service;
    private final SupplyService supply;

    /** 查询凭证科目树。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @GetMapping("/subjects")
    @Operation(summary="查询凭证科目树")
    @SaCheckPermission(value = {"supply:subject:query"}, type="admin")
    public ResponseDTO<List<VoucherVO.Subject>> querySubjects() {
        // 交给业务服务统一处理查询凭证科目树。
        return ResponseDTO.ok(service.subjects(false));
    }

    /** 打印凭证科目树。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @GetMapping("/subjects/print")
    @Operation(summary="打印凭证科目树")
    @SaCheckPermission(value = {"supply:subject:query", "supply:subject:print"}, type="admin")
    public ResponseDTO<List<VoucherVO.Subject>> queryPrintableSubjects() {
        // 交给业务服务统一处理打印凭证科目树。
        return ResponseDTO.ok(service.subjects(true));
    }

    /** 调整凭证科目上级。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/subjects/parent")
    @Operation(summary="调整凭证科目上级")
    @SaCheckPermission(value = {"supply:subject:query", "supply:subject:hierarchy", "supply:subject:update"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> updateSubjectParent(@Valid @RequestBody VoucherUpdateDTO.Parent input) {
        // 交给业务服务统一处理调整凭证科目上级。
        return ResponseDTO.ok(supply.moveSubject(input.id(), input.version(), input.parentId()));
    }

    /** 查询记账凭证。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @GetMapping("/voucher/page")
    @Operation(summary="查询记账凭证")
    @SaCheckPermission(value = {"finance:voucher:query"}, type="admin")
    public ResponseDTO<VoucherVO.Listing> queryVoucherPage(@Valid @ModelAttribute VoucherQueryDTO input) {
        // 交给业务服务统一处理查询记账凭证。
        return ResponseDTO.ok(service.page(VoucherKind.voucher, input));
    }

    /** 记账凭证详情。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @GetMapping("/voucher/{id}")
    @Operation(summary="记账凭证详情")
    @SaCheckPermission(value = {"finance:voucher:query"}, type="admin")
    public ResponseDTO<VoucherVO> queryVoucherDetail(@PathVariable @Positive Long id) {
        // 交给业务服务统一处理记账凭证详情。
        return ResponseDTO.ok(service.detail(VoucherKind.voucher, id));
    }

    /** 记账凭证变更记录。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @GetMapping("/voucher/{id}/history")
    @Operation(summary="记账凭证变更记录")
    @SaCheckPermission(value = {"finance:voucher:query", "support:dataChangeLog:query"}, type="admin")
    public ResponseDTO<List<VoucherVO.History>> queryVoucherHistory(@PathVariable @Positive Long id) {
        // 交给业务服务统一处理记账凭证变更记录。
        return ResponseDTO.ok(service.history(VoucherKind.voucher, id));
    }

    /** 新增记账凭证。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PostMapping("/voucher")
    @Operation(summary="新增记账凭证")
    @SaCheckPermission(value = {"finance:voucher:query", "finance:voucher:add"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> addVoucher(@Valid @RequestBody VoucherUpdateDTO input) {
        // 交给业务服务统一处理新增记账凭证。
        return ResponseDTO.ok(service.save(VoucherKind.voucher, "add", input));
    }

    /** 修改记账凭证。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/voucher")
    @Operation(summary="修改记账凭证")
    @SaCheckPermission(value = {"finance:voucher:query", "finance:voucher:update"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> updateVoucher(@Valid @RequestBody VoucherUpdateDTO input) {
        // 交给业务服务统一处理修改记账凭证。
        return ResponseDTO.ok(service.save(VoucherKind.voucher, "update", input));
    }

    /** 审核记账凭证。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/voucher/approve")
    @Operation(summary="审核记账凭证")
    @SaCheckPermission(value = {"finance:voucher:query", "finance:voucher:approve"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> executeApproveVoucher(@Valid @RequestBody VoucherUpdateDTO.Action input) {
        // 交给业务服务统一处理审核记账凭证。
        return ResponseDTO.ok(service.transition(VoucherKind.voucher, "approve", input));
    }

    /** 反审核记账凭证。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/voucher/unapprove")
    @Operation(summary="反审核记账凭证")
    @SaCheckPermission(value = {"finance:voucher:query", "finance:voucher:unapprove"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> executeUnapproveVoucher(@Valid @RequestBody VoucherUpdateDTO.Action input) {
        // 交给业务服务统一处理反审核记账凭证。
        return ResponseDTO.ok(service.transition(VoucherKind.voucher, "unapprove", input));
    }

    /** 批量审核记账凭证。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/voucher/batchApprove")
    @Operation(summary="批量审核记账凭证")
    @SaCheckPermission(value = {"finance:voucher:query", "finance:voucher:batchApprove", "finance:voucher:approve"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<Integer> batchApproveVoucher(@Valid @RequestBody VoucherUpdateDTO.Batch input) {
        // 交给业务服务统一处理批量审核记账凭证。
        return ResponseDTO.ok(service.batch("batchApprove", input));
    }

    /** 批量反审核记账凭证。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/voucher/batchUnapprove")
    @Operation(summary="批量反审核记账凭证")
    @SaCheckPermission(value = {"finance:voucher:query", "finance:voucher:batchUnapprove", "finance:voucher:unapprove"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<Integer> batchUnapproveVoucher(@Valid @RequestBody VoucherUpdateDTO.Batch input) {
        // 交给业务服务统一处理批量反审核记账凭证。
        return ResponseDTO.ok(service.batch("batchUnapprove", input));
    }

    /** 作废记账凭证。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/voucher/void")
    @Operation(summary="作废记账凭证")
    @SaCheckPermission(value = {"finance:voucher:query", "finance:voucher:void"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> executeVoidVoucher(@Valid @RequestBody VoucherUpdateDTO.Action input) {
        // 交给业务服务统一处理作废记账凭证。
        return ResponseDTO.ok(service.transition(VoucherKind.voucher, "void", input));
    }

    /** 模拟上传记账凭证。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/voucher/upload")
    @Operation(summary="模拟上传记账凭证")
    @SaCheckPermission(value = {"finance:voucher:query", "finance:voucher:upload"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> uploadVoucher(@Valid @RequestBody VoucherUpdateDTO.Action input) {
        // 交给业务服务统一处理模拟上传记账凭证。
        return ResponseDTO.ok(service.transition(VoucherKind.voucher, "upload", input));
    }

    /** 重试模拟上传记账凭证。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/voucher/retry")
    @Operation(summary="重试模拟上传记账凭证")
    @SaCheckPermission(value = {"finance:voucher:query", "finance:voucher:retry"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> executeRetryVoucher(@Valid @RequestBody VoucherUpdateDTO.Action input) {
        // 交给业务服务统一处理重试模拟上传记账凭证。
        return ResponseDTO.ok(service.transition(VoucherKind.voucher, "retry", input));
    }

    /** 撤销模拟上传记账凭证。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/voucher/withdraw")
    @Operation(summary="撤销模拟上传记账凭证")
    @SaCheckPermission(value = {"finance:voucher:query", "finance:voucher:withdraw"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> executeWithdrawVoucher(@Valid @RequestBody VoucherUpdateDTO.Action input) {
        // 交给业务服务统一处理撤销模拟上传记账凭证。
        return ResponseDTO.ok(service.transition(VoucherKind.voucher, "withdraw", input));
    }

    /** 生成凭证记账凭证。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PostMapping("/voucher/generate")
    @Operation(summary="生成凭证记账凭证")
    @SaCheckPermission(value = {"finance:voucher:query", "finance:voucher:generate", "finance:voucher:add"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> generateVoucher(@Valid @RequestBody VoucherUpdateDTO input) {
        // 交给业务服务统一处理生成凭证记账凭证。
        return ResponseDTO.ok(service.save(VoucherKind.voucher, "generate", input));
    }

    /** 导入外来凭证记账凭证。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PostMapping("/voucher/external")
    @Operation(summary="导入外来凭证记账凭证")
    @SaCheckPermission(value = {"finance:voucher:query", "finance:voucher:external", "finance:voucher:add"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> createExternalVoucher(@Valid @RequestBody VoucherUpdateDTO input) {
        // 交给业务服务统一处理导入外来凭证记账凭证。
        return ResponseDTO.ok(service.save(VoucherKind.voucher, "external", input));
    }

    /** 查询财务账套。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @GetMapping("/book/page")
    @Operation(summary="查询财务账套")
    @SaCheckPermission(value = {"finance:book:query"}, type="admin")
    public ResponseDTO<VoucherVO.Listing> queryBookPage(@Valid @ModelAttribute VoucherQueryDTO input) {
        // 交给业务服务统一处理查询财务账套。
        return ResponseDTO.ok(service.page(VoucherKind.book, input));
    }

    /** 财务账套详情。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @GetMapping("/book/{id}")
    @Operation(summary="财务账套详情")
    @SaCheckPermission(value = {"finance:book:query"}, type="admin")
    public ResponseDTO<VoucherVO> queryBookDetail(@PathVariable @Positive Long id) {
        // 交给业务服务统一处理财务账套详情。
        return ResponseDTO.ok(service.detail(VoucherKind.book, id));
    }

    /** 财务账套变更记录。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @GetMapping("/book/{id}/history")
    @Operation(summary="财务账套变更记录")
    @SaCheckPermission(value = {"finance:book:query", "support:dataChangeLog:query"}, type="admin")
    public ResponseDTO<List<VoucherVO.History>> queryBookHistory(@PathVariable @Positive Long id) {
        // 交给业务服务统一处理财务账套变更记录。
        return ResponseDTO.ok(service.history(VoucherKind.book, id));
    }

    /** 新增财务账套。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PostMapping("/book")
    @Operation(summary="新增财务账套")
    @SaCheckPermission(value = {"finance:book:query", "finance:book:add"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> addBook(@Valid @RequestBody VoucherUpdateDTO input) {
        // 交给业务服务统一处理新增财务账套。
        return ResponseDTO.ok(service.save(VoucherKind.book, "add", input));
    }

    /** 修改财务账套。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/book")
    @Operation(summary="修改财务账套")
    @SaCheckPermission(value = {"finance:book:query", "finance:book:update"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> updateBook(@Valid @RequestBody VoucherUpdateDTO input) {
        // 交给业务服务统一处理修改财务账套。
        return ResponseDTO.ok(service.save(VoucherKind.book, "update", input));
    }

    /** 启用财务账套。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/book/enable")
    @Operation(summary="启用财务账套")
    @SaCheckPermission(value = {"finance:book:query", "finance:book:enable"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> executeEnableBook(@Valid @RequestBody VoucherUpdateDTO.Action input) {
        // 交给业务服务统一处理启用财务账套。
        return ResponseDTO.ok(service.transition(VoucherKind.book, "enable", input));
    }

    /** 停用财务账套。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/book/disable")
    @Operation(summary="停用财务账套")
    @SaCheckPermission(value = {"finance:book:query", "finance:book:disable"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> executeDisableBook(@Valid @RequestBody VoucherUpdateDTO.Action input) {
        // 交给业务服务统一处理停用财务账套。
        return ResponseDTO.ok(service.transition(VoucherKind.book, "disable", input));
    }

    /** 查询制证模板。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @GetMapping("/template/page")
    @Operation(summary="查询制证模板")
    @SaCheckPermission(value = {"finance:template:query"}, type="admin")
    public ResponseDTO<VoucherVO.Listing> queryTemplatePage(@Valid @ModelAttribute VoucherQueryDTO input) {
        // 交给业务服务统一处理查询制证模板。
        return ResponseDTO.ok(service.page(VoucherKind.template, input));
    }

    /** 制证模板详情。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @GetMapping("/template/{id}")
    @Operation(summary="制证模板详情")
    @SaCheckPermission(value = {"finance:template:query"}, type="admin")
    public ResponseDTO<VoucherVO> queryTemplateDetail(@PathVariable @Positive Long id) {
        // 交给业务服务统一处理制证模板详情。
        return ResponseDTO.ok(service.detail(VoucherKind.template, id));
    }

    /** 制证模板变更记录。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @GetMapping("/template/{id}/history")
    @Operation(summary="制证模板变更记录")
    @SaCheckPermission(value = {"finance:template:query", "support:dataChangeLog:query"}, type="admin")
    public ResponseDTO<List<VoucherVO.History>> queryTemplateHistory(@PathVariable @Positive Long id) {
        // 交给业务服务统一处理制证模板变更记录。
        return ResponseDTO.ok(service.history(VoucherKind.template, id));
    }

    /** 新增制证模板。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PostMapping("/template")
    @Operation(summary="新增制证模板")
    @SaCheckPermission(value = {"finance:template:query", "finance:template:add"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> addTemplate(@Valid @RequestBody VoucherUpdateDTO input) {
        // 交给业务服务统一处理新增制证模板。
        return ResponseDTO.ok(service.save(VoucherKind.template, "add", input));
    }

    /** 修改制证模板。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/template")
    @Operation(summary="修改制证模板")
    @SaCheckPermission(value = {"finance:template:query", "finance:template:update"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> updateTemplate(@Valid @RequestBody VoucherUpdateDTO input) {
        // 交给业务服务统一处理修改制证模板。
        return ResponseDTO.ok(service.save(VoucherKind.template, "update", input));
    }

    /** 启用制证模板。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/template/enable")
    @Operation(summary="启用制证模板")
    @SaCheckPermission(value = {"finance:template:query", "finance:template:enable"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> executeEnableTemplate(@Valid @RequestBody VoucherUpdateDTO.Action input) {
        // 交给业务服务统一处理启用制证模板。
        return ResponseDTO.ok(service.transition(VoucherKind.template, "enable", input));
    }

    /** 停用制证模板。绑定参数 -> 由业务服务复核操作与范围 -> 返回授权结果。 */
    @PutMapping("/template/disable")
    @Operation(summary="停用制证模板")
    @SaCheckPermission(value = {"finance:template:query", "finance:template:disable"}, type="admin")
    @RepeatSubmit
    public ResponseDTO<String> executeDisableTemplate(@Valid @RequestBody VoucherUpdateDTO.Action input) {
        // 交给业务服务统一处理停用制证模板。
        return ResponseDTO.ok(service.transition(VoucherKind.template, "disable", input));
    }

    /** 验证凭证及来源 -> 只导出稳定行对应的授权分录动态列。 */
    @GetMapping("/voucher/{id}/row-fields/export")
    @Operation(summary="导出凭证分录动态列")
    @SaCheckPermission(value={"finance:voucher:query","finance:voucher:export"},type="admin")
    public void exportRows(@PathVariable @Positive Long id, @RequestParam String section, HttpServletResponse response) throws IOException {
        var doc = service.workbook(id,false);
        workbook.exportRows(PageModule.financeVoucher,section,doc,doc.version,response);
    }

    /** 验证来源和版本 -> 预览分录动态值，随原单统一保存。 */
    @PostMapping(value="/voucher/{id}/row-fields/import",consumes="multipart/form-data")
    @Operation(summary="预览凭证分录动态列")
    @RepeatSubmit
    @SaCheckPermission(value={"finance:voucher:query","finance:voucher:import","finance:voucher:update"},type="admin")
    public ResponseDTO<Map<String,Map<String,List<String>>>> previewRows(@PathVariable @Positive Long id,
            @RequestParam String section, @RequestParam("file") MultipartFile file) {
        var doc = service.workbook(id,true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.financeVoucher,section,doc,doc.version,file));
    }
}
