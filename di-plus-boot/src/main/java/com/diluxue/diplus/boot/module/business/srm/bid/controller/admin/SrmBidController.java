package com.diluxue.diplus.boot.module.business.srm.bid.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.dto.*;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.vo.SrmBidVO;
import com.diluxue.diplus.boot.module.business.srm.bid.service.SrmBidService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 仅接受内部账号的询价及审批操作，逐动作独立授权。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/srm/bid")
@Tag(name = "内部询价")
@OperateLog(recordResponseData = false)
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
public class SrmBidController {
    private final SrmBidService service;

    /** 校验条件 -> 分页列出可见的内部询价。 */
    @GetMapping("/page")
    @Operation(summary = "分页查询内部询价")
    @SaCheckPermission(value = "srm:bid:query", type = "admin")
    public ResponseDTO<PageResult<SrmBidVO>> queryPage(@Valid @ModelAttribute SrmBidQueryDTO input) {
        // 按建档范围及动态条件筛选。
        return ResponseDTO.ok(service.queryPage(input));
    }

    /** 读取主键 -> 仅返回可见的审批和报价记录。 */
    @GetMapping("/{id}")
    @Operation(summary = "查看询价、报价版本及定标历史")
    @SaCheckPermission(value = "srm:bid:query", type = "admin")
    public ResponseDTO<SrmBidVO> queryDetail(@PathVariable Long id) {
        // 价格和凭证在业务层按来源及代录人裁剪。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 已审样单和启用分类 -> 上传绣花图稿 -> 仅返回待绑定的展示信息。 */
    @PostMapping(value = "/artworks", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "上传询价绣花图稿")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "srm:bid:add", "support:file:upload"}, type = "admin")
    public ResponseDTO<FileVO> uploadArtwork(@RequestParam @Positive Long sampleId, @RequestParam @Positive Long categoryId,
                                              @RequestParam MultipartFile file) {
        // 样单和分类都由服务端复核，调用方不传目录。
        return ResponseDTO.ok(service.uploadArtwork(sampleId, categoryId, file));
    }

    /** 未截止的有效分配 -> 上传报价凭证 -> 等待本轮报价绑定。 */
    @PostMapping(value = "/proofs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "上传询价报价凭证")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "srm:bid:quote", "support:file:upload"}, type = "admin")
    public ResponseDTO<FileVO> uploadProof(@RequestParam @Positive Long id, @RequestParam @Positive Long assignmentId,
                                            @RequestParam MultipartFile file) {
        // 原单决定需求行、轮次及供方。
        return ResponseDTO.ok(service.uploadProof(id, assignmentId, file));
    }

    /** 核对询价明细和执行身份 -> 下载本单已绑定的专用文件。 */
    @GetMapping("/{id}/files/{fileId}")
    @Operation(summary = "下载询价图稿或报价凭证")
    @SaCheckPermission(value = "srm:bid:query", type = "admin")
    public void downloadFile(@PathVariable @Positive Long id, @PathVariable @Positive Long fileId,
                             HttpServletResponse response) throws IOException {
        // 文件内容不进入响应日志。
        service.downloadFile(id, fileId, response);
    }

    /** 原上传身份和用途 -> 仅回收未绑定的专用文件。 */
    @DeleteMapping("/files/{fileId}")
    @Operation(summary = "回收未绑定的询价附件")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "support:file:upload"}, type = "admin")
    public ResponseDTO<Void> removeFile(@PathVariable @Positive Long fileId) {
        // 服务层按上传用途复核对应操作权限。
        service.removeFile(fileId);
        return ResponseDTO.ok();
    }

    /** 校验操作和提交内容 -> 新增内部询价需求 -> 返回关联主键。 */
    @PostMapping
    @Operation(summary = "新增内部询价需求")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "srm:bid:add"}, type = "admin")
    public ResponseDTO<Long> create(@Valid @RequestBody SrmBidAddDTO input) {
        // 仅将已校验参数交给询价服务，事务失败由统一异常链处理。
        return ResponseDTO.ok(service.create(input));
    }

    /** 校验操作和提交内容 -> 分配需求行 -> 返回关联主键。 */
    @PostMapping("/assign")
    @Operation(summary = "分配需求行")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "srm:bid:assign"}, type = "admin")
    public ResponseDTO<Long> createAssignment(@Valid @RequestBody SrmBidAssignmentAddDTO input) {
        // 仅将已校验参数交给询价服务，事务失败由统一异常链处理。
        return ResponseDTO.ok(service.createAssignment(input));
    }

    /** 校验操作和提交内容 -> 撤回分配 -> 返回关联主键。 */
    @PostMapping("/withdraw")
    @Operation(summary = "撤回分配")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "srm:bid:withdraw"}, type = "admin")
    public ResponseDTO<Long> removeAssignment(@Valid @RequestBody SrmBidWithdrawalDTO input) {
        // 仅将已校验参数交给询价服务，事务失败由统一异常链处理。
        return ResponseDTO.ok(service.withdrawAssignment(input));
    }

    /** 校验操作和提交内容 -> 内部代录报价 -> 返回关联主键。 */
    @PostMapping("/quote")
    @Operation(summary = "内部代录报价")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "srm:bid:quote"}, type = "admin")
    public ResponseDTO<Long> createQuote(@Valid @RequestBody SrmBidQuoteAddDTO input) {
        // 仅将已校验参数交给询价服务，事务失败由统一异常链处理。
        return ResponseDTO.ok(service.createQuote(input));
    }

    /** 校验操作和提交内容 -> 申请定标 -> 返回关联主键。 */
    @PostMapping("/award")
    @Operation(summary = "申请定标")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "srm:bid:award"}, type = "admin")
    public ResponseDTO<Long> createAwardRequest(@Valid @RequestBody SrmBidRequestDTO input) {
        // 仅将已校验参数交给询价服务，事务失败由统一异常链处理。
        return ResponseDTO.ok(service.requestAward(input, false));
    }

    /** 校验操作和提交内容 -> 申请换标 -> 返回关联主键。 */
    @PostMapping("/change")
    @Operation(summary = "申请换标")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "srm:bid:change"}, type = "admin")
    public ResponseDTO<Long> createChangeRequest(@Valid @RequestBody SrmBidRequestDTO input) {
        // 仅将已校验参数交给询价服务，事务失败由统一异常链处理。
        return ResponseDTO.ok(service.requestAward(input, true));
    }

    /** 校验操作和提交内容 -> 申请重报 -> 返回关联主键。 */
    @PostMapping("/reopen")
    @Operation(summary = "申请重报")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "srm:bid:reopen"}, type = "admin")
    public ResponseDTO<Long> createReopeningRequest(@Valid @RequestBody SrmBidReopenDTO input) {
        // 仅将已校验参数交给询价服务，事务失败由统一异常链处理。
        return ResponseDTO.ok(service.requestReopening(input));
    }

    /** 校验操作和提交内容 -> 审批询价申请 -> 返回关联主键。 */
    @PostMapping("/approve")
    @Operation(summary = "审批询价申请")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "srm:bid:approve"}, type = "admin")
    public ResponseDTO<Long> updateRequestDecision(@Valid @RequestBody SrmBidDecisionDTO input) {
        // 仅将已校验参数交给询价服务，事务失败由统一异常链处理。
        return ResponseDTO.ok(service.decideRequest(input));
    }

    /** 校验操作和提交内容 -> 转采购价草稿或关联外协 -> 返回关联主键。 */
    @PostMapping("/transfer")
    @Operation(summary = "转采购价草稿或关联外协")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "srm:bid:transfer"}, type = "admin")
    public ResponseDTO<Long> createTransfer(@Valid @RequestBody SrmBidTransferDTO input) {
        // 仅将已校验参数交给询价服务，事务失败由统一异常链处理。
        return ResponseDTO.ok(service.createTransfer(input));
    }

    /** 校验操作和提交内容 -> 强制结束询价 -> 返回关联主键。 */
    @PostMapping("/close")
    @Operation(summary = "强制结束询价")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "srm:bid:close"}, type = "admin")
    public ResponseDTO<Long> markClosed(@Valid @RequestBody SrmBidClosureDTO input) {
        // 仅将已校验参数交给询价服务，事务失败由统一异常链处理。
        return ResponseDTO.ok(service.terminate(input, false));
    }

    /** 校验操作和提交内容 -> 作废询价 -> 返回关联主键。 */
    @PostMapping("/void")
    @Operation(summary = "作废询价")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:bid:query", "srm:bid:void"}, type = "admin")
    public ResponseDTO<Long> markVoid(@Valid @RequestBody SrmBidClosureDTO input) {
        // 仅将已校验参数交给询价服务，事务失败由统一异常链处理。
        return ResponseDTO.ok(service.terminate(input, true));
    }
}
