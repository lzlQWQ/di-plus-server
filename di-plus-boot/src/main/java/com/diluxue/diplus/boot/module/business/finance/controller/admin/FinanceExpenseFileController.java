package com.diluxue.diplus.boot.module.business.finance.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceExpenseFiles;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.Positive;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 应付异常费用图片独立受控入口。
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/finance/payableexpense")
@SaCheckLogin(type="admin")
@RequiredArgsConstructor
@Tag(name="异常费用凭据")
@OperateLog(recordResponseData=false)
public class FinanceExpenseFileController {
    private final FinanceExpenseFiles files;

    /** 上传草稿图片，保存单据时认领文件。 */
    @PostMapping(value="/{field}/uploads", consumes="multipart/form-data")
    @SaCheckPermission(value={"finance:payableexpense:query", "support:file:upload"}, type="admin")
    @RepeatSubmit
    @Operation(summary="上传异常费用凭据图片")
    public ResponseDTO<FileVO> upload(@PathVariable String field, @RequestParam(required=false) @Positive Long documentId,
                                       @RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(files.upload(FinanceKind.payableexpense, field, documentId, file));
    }

    /** 读取单张已授权图片，预览和下载使用同一套校验。 */
    @GetMapping("/{field}/files/{fileId}")
    @SaCheckPermission(value="finance:payableexpense:query", type="admin")
    @Operation(summary="预览或下载异常费用凭据图片")
    public void downloadEvidence(@PathVariable String field, @PathVariable @Positive Long fileId, @RequestParam(required=false) @Positive Long documentId,
                     @RequestParam(defaultValue="false") boolean download, HttpServletResponse response) throws IOException {
        files.stream(FinanceKind.payableexpense, field, documentId, fileId, download, response);
    }
}
