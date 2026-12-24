package com.diluxue.diplus.boot.module.support.file.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.extra.servlet.JakartaServletUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.diluxue.diplus.base.common.constant.RequestHeaderConst;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileDownloadVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileUploadVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import jakarta.validation.Valid;
import com.diluxue.diplus.base.module.support.file.domain.dto.FileUploadDTO;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

/**
 * 文件服务
 *
 * @author lzl
 * @date 2026-08-19
 */
@OperateLog
@RestController
@Tag(name = SwaggerTagConst.Support.FILE)
@RequestMapping("/admin/support/file")
public class FileController extends SupportBaseController {

    @Resource
    private FileService fileService;

    @Resource
    private ResponseUtil responseUtil;

    @Resource
    private PartnerArchiveService partnerArchiveService;

    @Resource
    private CustomerArchiveService customerArchiveService;


    /**
     * 接收文件上传和可选身份证识别请求。
     *
     * 执行流程：校验上传表单，非法参数由统一校验链拒绝 -> 读取可信用户 -> 历史商品封面分类返回用途错误；其他分类委托文件服务保存并按需识别 -> 返回统一响应。
     *
     * @param uploadDTO 上传表单，包含文件、分类、可选业务主键、子目录及识别类型
     * @return 上传结果及可选识别结果，非预期异常进入统一异常链
     */
    @OperateLog
    @Operation(summary = "文件上传")
    @PostMapping("/upload")
    @SaCheckPermission(value = "support:file:upload", type = "admin")
    public ResponseDTO<FileUploadVO> upload(@ModelAttribute @Valid FileUploadDTO uploadDTO) {
        RequestUser requestUser = RequestUtil.getRequestUser();
        return fileService.upload(uploadDTO, requestUser);
    }

    @Operation(summary = "获取文件URL：根据fileKey")
    @GetMapping("/url/{*fileKey}")
    /**
     * Controller 端点 queryUrl 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收多段路径形式的文件标识并去掉前导斜杠 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param fileKey 请求参数，{*fileKey} 支持包含目录分隔符的对象键
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:file:query", type = "admin")
    public ResponseDTO<String> queryUrl(@PathVariable String fileKey) {
        // {*fileKey} 捕获的多段路径带前导斜杠，剥离后还原真实对象键。
        String normalizedFileKey = fileKey.startsWith("/") ? fileKey.substring(1) : fileKey;
        // 往来单位与客户档案私有目录文件须先核验归属、操作权及对应字段查看权，普通文件保持原契约。
        partnerArchiveService.checkFileAccess(normalizedFileKey);
        customerArchiveService.checkFileAccess(normalizedFileKey);
        return fileService.getUrl(normalizedFileKey);
    }

    @Operation(summary = "下载文件流（根据fileKey）")
    @GetMapping("/{fileKey}/content")
    /**
     * Controller 端点 download 的资源操作入口。
     *
     * 执行流程：步骤一 -> 校验往来单位档案私有文件访问权 -> 步骤二 -> 调用文件服务下载文件流 -> 步骤三 -> 写入响应流或错误结果。
     *
     * @param fileKey 请求参数
     * @param request 请求参数
     * @param response 请求参数
     * @throws IOException 响应处理失败时抛出
     */
    @SaCheckPermission(value = "support:file:query", type = "admin")
    public void download(@PathVariable String fileKey, HttpServletRequest request, HttpServletResponse response) throws IOException {
        // 往来单位与客户档案私有文件下载前核验归属、操作权与字段查看权，无权时直接拒绝而不设置下载头。
        partnerArchiveService.checkFileAccess(fileKey);
        customerArchiveService.checkFileAccess(fileKey);
        String userAgent = JakartaServletUtil.getHeaderIgnoreCase(request, RequestHeaderConst.USER_AGENT);
        ResponseDTO<FileDownloadVO> downloadFileResult = fileService.download(fileKey, userAgent);
        if (!downloadFileResult.getOk()) {
            responseUtil.write(response, downloadFileResult);
            return;
        }
        // 下载文件信息
        FileDownloadVO fileDownloadVO = downloadFileResult.getData();
        // 设置下载消息头
        ResponseUtil.setDownloadFileHeader(response, fileDownloadVO.getMetadata().getFileName(), fileDownloadVO.getMetadata().getFileSize());
        // 下载
        response.getOutputStream().write(fileDownloadVO.getData());
    }
}
