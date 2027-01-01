package com.diluxue.diplus.boot.module.support.file.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.servlet.JakartaServletUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.constant.StringConst;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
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
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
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
import java.util.List;

/**
 * 文件服务
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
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
    @Resource
    private ProductItemService productItemService;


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
        // 财务凭据需要原单和图片位授权，禁止通过通用入口自行指定目录、子目录和业务主键。
        if (FileFolderTypeEnum.FINANCE_EXPENSE.equalsValue(uploadDTO.getFolder())) {
            return ResponseDTO.userErrorParam("请从应付异常费用单上传凭据图片");
        }
        // 图稿和报价凭证的应用、来源、用途必须由询价业务服务确定。
        if (FileFolderTypeEnum.SRM_BID.equalsValue(uploadDTO.getFolder())) {
            return ResponseDTO.userErrorParam("请从内部询价上传图稿或报价凭证");
        }
        // 图册与分类使用同一私有目录，但用途、应用和归属由各自原档确定。
        if (FileFolderTypeEnum.MATERIAL_GALLERY.equalsValue(uploadDTO.getFolder())) {
            return ResponseDTO.userErrorParam("请从材质分类或材质图册上传图片");
        }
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
        // {*fileKey} 捕获的多段路径带前导斜杠，剥离后还原真实对象键
        String normalizedFileKey = stripLeadingSlashes(fileKey);
        // 拆分逗号拼接的多对象键并逐个拦截受保护目录及私有档案权限
        validateGeneralAccessKeys(normalizedFileKey);
        return fileService.getUrl(normalizedFileKey);
    }

    @Operation(summary = "下载文件流（根据fileKey）", description = "多级目录使用 /content/ 后接逐段编码的对象键，原单段路径保持可用。")
    @GetMapping({"/{fileKey}/content", "/content/{*fileKey}"})
    /**
     * Controller 端点 download 的资源操作入口。
     *
     * <p>执行流程：步骤一 -> 拆分并校验对象键不包含受保护目录且通过私有档案权限核验 ->
     * 步骤二 -> 调用文件服务下载文件流 -> 步骤三 -> 写入响应流或错误结果。</p>
     *
     * @param fileKey 请求参数
     * @param request 请求参数
     * @param response 请求参数
     * @throws IOException 响应处理失败时抛出
     */
    @SaCheckPermission(value = "support:file:query", type = "admin")
    public void download(@PathVariable String fileKey, HttpServletRequest request, HttpServletResponse response) throws IOException {
        // 多段捕获带前导斜杠。下载只接受单个规范对象键，鉴权、查库和读取使用同一键。
        String key = stripLeadingSlashes(fileKey);
        if (key.isBlank() || key.contains(",")) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "文件路径不合法");
        }
        // 通用下载入口前置拦截受保护目录与无权私有档案，拒绝时绝不设置下载头
        validateGeneralAccessKeys(key);
        String userAgent = JakartaServletUtil.getHeaderIgnoreCase(request, RequestHeaderConst.USER_AGENT);
        ResponseDTO<FileDownloadVO> downloadFileResult = fileService.download(key, userAgent);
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

    /**
     * 对通用文件入口传入的单键或逗号拼接多键逐个校验受保护目录与私有档案访问权限。
     *
     * <p>执行流程：步骤一 -> 按逗号拆分对象键列表 ->
     * 步骤二 -> 逐项剥离空白与前导斜杠，若命中受保护目录立即记录错误并抛出无权异常 ->
     * 步骤三 -> 依次调用往来单位与客户档案文件权限校验服务。</p>
     *
     * @param rawFileKeys 原始单键或逗号拼接多键
     */
    private void validateGeneralAccessKeys(String rawFileKeys) {
        if (rawFileKeys == null) {
            return;
        }
        // 拆分逗号拼接的多对象键，防止借普通键混入受保护键或无权私有键绕过鉴权
        List<String> segments = StrUtil.split(rawFileKeys, StringConst.SEPARATOR);
        for (String segment : segments) {
            // 剥离空白与前导斜杠还原规范对象键
            String candidate = stripLeadingSlashes(segment == null ? "" : segment.trim());
            // 下载和签名均拒绝目录回退、空段、Windows 路径和重复编码。
            if (candidate.contains("\\") || candidate.contains(":") || candidate.contains("%")
                    || candidate.chars().anyMatch(Character::isISOControl)) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "文件路径不合法");
            }
            for (String part : candidate.split("/", -1)) {
                if (part.isBlank() || !part.equals(part.strip()) || part.endsWith(".")) {
                    throw new BusinessException(UserErrorCode.PARAM_ERROR, "文件路径不合法");
                }
            }
            // 受保护目录文件一律禁止经通用文件入口读取或下载，必须走各自业务受控流式接口
            if (FileFolderTypeEnum.isProtectedKey(candidate)) {
                BusinessException exception = new BusinessException(UserErrorCode.NO_PERMISSION, "受保护附件请从对应业务入口读取");
                log.error("通用文件入口 - 拒绝读取受保护目录文件, fileKey: {}", candidate, exception);
                throw exception;
            }
            // 往来单位与客户档案私有目录文件须先核验归属、操作权及对应字段查看权，普通文件保持原契约
            partnerArchiveService.checkFileAccess(candidate);
            customerArchiveService.checkFileAccess(candidate);
            productItemService.checkImageAccess(candidate);
        }
    }

    /**
     * 剥离路径段可能携带的前导斜杠。
     *
     * <p>执行流程：步骤一 -> 空串原样返回 -> 步骤二 -> 循环剥离前导斜杠后返回。</p>
     *
     * @param value 待处理的路径字符串
     * @return 剥离前导斜杠后的对象键
     */
    private String stripLeadingSlashes(String value) {
        if (value == null) {
            return "";
        }
        // 循环剥离多余前导斜杠，避免 //private/... 绕过前缀匹配
        String normalized = value;
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        return normalized;
    }
}
