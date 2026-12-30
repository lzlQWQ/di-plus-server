package com.diluxue.diplus.boot.module.business.finance.tradefee.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto.TradeFeeQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto.TradeFeeUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.vo.TradeFeeVO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.service.TradeFeeService;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import org.springframework.web.multipart.MultipartFile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 进出口与申请业务入口，各审核层次独立授权。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/finance/tradefee")
@Tag(name="进出口发票与费用申请")
@OperateLog(recordResponseData=false)
@RequiredArgsConstructor
public class TradeFeeController {
    private final TradeFeeService service;
    private final ResponseUtil responses;

    /** 上传到财务保护目录，业务保存时才绑定。 */
    @PostMapping(value = "/attachments/uploads", consumes = "multipart/form-data")
    @RepeatSubmit
    @Operation(summary = "上传进出口费用凭据")
    @SaCheckPermission(value = {"finance:tradefee:query", "support:file:upload"}, type = "admin")
    public ResponseDTO<FileVO> upload(@RequestParam(required = false) @Positive Long documentId,
                                       @RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(service.upload(documentId, file));
    }

    /** 按原单关联和字段权限预览或下载单个凭据。 */
    @GetMapping("/attachments/files/{fileId}")
    @Operation(summary = "预览或下载进出口费用凭据")
    @SaCheckPermission(value = "finance:tradefee:query", type = "admin")
    public void downloadEvidence(@PathVariable @Positive Long fileId, @RequestParam(required = false) @Positive Long documentId,
                                 @RequestParam(defaultValue = "false") boolean download, HttpServletResponse response) throws IOException {
        service.stream(documentId, fileId, download, response);
    }

    /** 授权分页 -> 返回可见字段和动态列。 */
    @GetMapping("/page")
    @Operation(summary="查询进出口发票与费用申请")
    @SaCheckPermission(value="finance:tradefee:query", type="admin")
    public ResponseDTO<PageResult<TradeFeeVO>> queryPage(@Valid @ModelAttribute TradeFeeQueryDTO query) {
        // 列表授权与导出共享筛选约束。
        return ResponseDTO.ok(service.page(query));
    }

    /** 选取已过账原单 -> 按货品行或入库批次投影。 */
    @GetMapping("/sources")
    @Operation(summary="查询待开票货品及进口费用来源")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:source"}, type="admin")
    public ResponseDTO<List<TradeFeeVO.Source>> querySources(@RequestParam @NotBlank @Size(max=10) String kind,
            @RequestParam(required=false) @Size(max=100) String keyword,
            @RequestParam(defaultValue="false") boolean itemized,
            @RequestParam(required=false) @Size(min=1, max=50) List<@NotNull @Positive Long> sourceLineIds) {
        // 已选分行可按键复核，仍需与常规候选相同的查看权和占用检查。
        return ResponseDTO.ok(service.sources(kind, keyword, itemized, sourceLineIds));
    }

    /** 读取财务单 -> 复核来源后显示详情。 */
    @GetMapping("/{id}")
    @Operation(summary="进出口发票与费用申请详情")
    @SaCheckPermission(value="finance:tradefee:query", type="admin")
    public ResponseDTO<TradeFeeVO> queryDetail(@PathVariable @Positive Long id) {
        // 保留单据原版本。
        return ResponseDTO.ok(service.detail(id));
    }

    /** 复核当前单据 -> 返回操作摘要。 */
    @GetMapping("/{id}/history")
    @Operation(summary="查询进出口费用变更")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:history"}, type="admin")
    public ResponseDTO<List<TradeFeeVO.History>> queryHistory(@PathVariable @Positive Long id) {
        // 详细变更值不通过历史入口输出。
        return ResponseDTO.ok(service.history(id));
    }

    /** 使用相同筛选条件 -> 输出授权工作簿。 */
    @GetMapping("/exports")
    @Operation(summary="导出进出口发票与费用申请")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:export"}, type="admin")
    public void exportExcel(@Valid @ModelAttribute TradeFeeQueryDTO query, HttpServletResponse response) throws IOException {
        // 先检查结果再打开流。
        var sheet = service.export(query);
        if (sheet.rows().isEmpty()) {
            responses.write(response, ResponseDTO.userErrorParam("当前筛选无可导出记录"));
            return;
        }
        // 所有可见列已按当前用户构造。
        ExcelUtil.exportExcelWithDynamicColumns(response, "进出口发票与费用申请.xlsx", null, sheet.rows(), sheet.columns());
    }

    /** 校验新增参数 -> 事务保存并返回主键。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary="新增进出口发票与费用申请")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:add"}, type="admin")
    public ResponseDTO<String> create(@Valid @RequestBody TradeFeeUpdateDTO input) {
        // 不由客户端决定操作种类。
        return ResponseDTO.ok(service.save(input, true));
    }

    /** 校验修改参数 -> 事务保存并返回主键。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary="修改进出口发票与费用申请")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:update"}, type="admin")
    public ResponseDTO<String> update(@Valid @RequestBody TradeFeeUpdateDTO input) {
        // 不由客户端决定操作种类。
        return ResponseDTO.ok(service.save(input, false));
    }

    /** 检查提交权 -> 复核并变更当前版本。 */
    @PutMapping("/reviews/submit")
    @RepeatSubmit
    @Operation(summary="提交进出口财务单据")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:submit"}, type="admin")
    public ResponseDTO<String> executeSubmit(@Valid @RequestBody TradeFeeUpdateDTO.Review input) {
        // 固定提交路径，不接受请求指定状态。
        return ResponseDTO.ok(service.review(input, "submit"));
    }

    /** 检查撤回权 -> 复核并变更当前版本。 */
    @PutMapping("/reviews/withdraw")
    @RepeatSubmit
    @Operation(summary="撤回进出口财务单据")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:withdraw"}, type="admin")
    public ResponseDTO<String> executeWithdraw(@Valid @RequestBody TradeFeeUpdateDTO.Review input) {
        // 固定撤回路径，不接受请求指定状态。
        return ResponseDTO.ok(service.review(input, "withdraw"));
    }

    /** 检查审核权 -> 复核并变更当前版本。 */
    @PutMapping("/reviews/approve")
    @RepeatSubmit
    @Operation(summary="审核进出口财务单据")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:approve"}, type="admin")
    public ResponseDTO<String> executeApprove(@Valid @RequestBody TradeFeeUpdateDTO.Review input) {
        // 固定审核路径，不接受请求指定状态。
        return ResponseDTO.ok(service.review(input, "approve"));
    }

    /** 检查撤审权 -> 复核并变更当前版本。 */
    @PutMapping("/reviews/unapprove")
    @RepeatSubmit
    @Operation(summary="撤审进出口财务单据")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:unapprove"}, type="admin")
    public ResponseDTO<String> executeUnapprove(@Valid @RequestBody TradeFeeUpdateDTO.Review input) {
        // 固定撤审路径，不接受请求指定状态。
        return ResponseDTO.ok(service.review(input, "unapprove"));
    }

    /** 检查确认申请权 -> 复核并变更当前版本。 */
    @PutMapping("/reviews/confirm")
    @RepeatSubmit
    @Operation(summary="确认申请进出口财务单据")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:confirm"}, type="admin")
    public ResponseDTO<String> executeConfirm(@Valid @RequestBody TradeFeeUpdateDTO.Review input) {
        // 固定确认申请路径，不接受请求指定状态。
        return ResponseDTO.ok(service.review(input, "confirm"));
    }

    /** 检查取消确认权 -> 复核并变更当前版本。 */
    @PutMapping("/reviews/unconfirm")
    @RepeatSubmit
    @Operation(summary="取消确认进出口财务单据")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:unconfirm"}, type="admin")
    public ResponseDTO<String> executeUnconfirm(@Valid @RequestBody TradeFeeUpdateDTO.Review input) {
        // 固定取消确认路径，不接受请求指定状态。
        return ResponseDTO.ok(service.review(input, "unconfirm"));
    }

    /** 检查退回权 -> 复核并变更当前版本。 */
    @PutMapping("/reviews/reject")
    @RepeatSubmit
    @Operation(summary="退回进出口财务单据")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:reject"}, type="admin")
    public ResponseDTO<String> executeReject(@Valid @RequestBody TradeFeeUpdateDTO.Review input) {
        // 固定退回路径，不接受请求指定状态。
        return ResponseDTO.ok(service.review(input, "reject"));
    }

    /** 检查财审权 -> 复核并变更当前版本。 */
    @PutMapping("/reviews/finance")
    @RepeatSubmit
    @Operation(summary="财审进出口财务单据")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:finance"}, type="admin")
    public ResponseDTO<String> executeFinancialReview(@Valid @RequestBody TradeFeeUpdateDTO.Review input) {
        // 固定财审路径，不接受请求指定状态。
        return ResponseDTO.ok(service.review(input, "finance"));
    }

    /** 检查取消财审权 -> 复核并变更当前版本。 */
    @PutMapping("/reviews/unfinance")
    @RepeatSubmit
    @Operation(summary="取消财审进出口财务单据")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:unfinance"}, type="admin")
    public ResponseDTO<String> executeFinancialReviewReversal(@Valid @RequestBody TradeFeeUpdateDTO.Review input) {
        // 固定取消财审路径，不接受请求指定状态。
        return ResponseDTO.ok(service.review(input, "unfinance"));
    }

    /** 检查刷新申报价权 -> 复核并变更当前版本。 */
    @PutMapping("/reviews/refresh")
    @RepeatSubmit
    @Operation(summary="刷新申报价进出口财务单据")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:refresh"}, type="admin")
    public ResponseDTO<String> executeRefresh(@Valid @RequestBody TradeFeeUpdateDTO.Review input) {
        // 固定刷新申报价路径，不接受请求指定状态。
        return ResponseDTO.ok(service.review(input, "refresh"));
    }

    /** 检查核价权 -> 复核并变更当前版本。 */
    @PutMapping("/reviews/verify")
    @RepeatSubmit
    @Operation(summary="核价进出口财务单据")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:verify"}, type="admin")
    public ResponseDTO<String> executeVerify(@Valid @RequestBody TradeFeeUpdateDTO.Review input) {
        // 固定核价路径，不接受请求指定状态。
        return ResponseDTO.ok(service.review(input, "verify"));
    }

    /** 检查转异常费用权 -> 复核并变更当前版本。 */
    @PutMapping("/reviews/convert")
    @RepeatSubmit
    @Operation(summary="转异常费用进出口财务单据")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:convert"}, type="admin")
    public ResponseDTO<String> executeConvert(@Valid @RequestBody TradeFeeUpdateDTO.Review input) {
        // 固定转异常费用路径，不接受请求指定状态。
        return ResponseDTO.ok(service.review(input, "convert"));
    }

    /** 检查作废权 -> 复核并变更当前版本。 */
    @PutMapping("/reviews/void")
    @RepeatSubmit
    @Operation(summary="作废进出口财务单据")
    @SaCheckPermission(value={"finance:tradefee:query","finance:tradefee:void"}, type="admin")
    public ResponseDTO<String> executeVoidDocument(@Valid @RequestBody TradeFeeUpdateDTO.Review input) {
        // 固定作废路径，不接受请求指定状态。
        return ResponseDTO.ok(service.review(input, "void"));
    }
}
