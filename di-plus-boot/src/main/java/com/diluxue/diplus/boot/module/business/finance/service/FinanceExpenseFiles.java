package com.diluxue.diplus.boot.module.business.finance.service;

import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.dto.FileUploadDTO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityFileService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;


import static com.diluxue.diplus.boot.module.business.finance.service.FinanceService.*;

/**
 * 财务凭据受控读写，前端无权指定存储键或生成直链。
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
public class FinanceExpenseFiles {
    private final FinanceService finance;
    private final FieldAccess fields;
    private final FileService files;
    private final IFileStorageService storage;
    private final SecurityFileService security;

    /** 绑定前必须有对应新增或修改权限，关联人员额外只读范围不能用于上传。 */
    private void writable(FinanceKind kind, String field, Long documentId) {
        boolean add = documentId == null;
        finance.require(kind, add ? "add" : "update");
        permit(granted("support:file:upload") && FinanceExpenseSources.IMAGES.contains(field)
                && finance.authorized(kind, field) && finance.authorized(kind, "status")
                && fields.canEdit(kind.resource + (add ? "Create" : ""), field));
        if (!add) {
            var doc = finance.read(kind, documentId, false, false);
            check(FinanceKind.Status.DRAFT.name().equals(doc.status) && doc.submitTime == null, "仅可为草稿上传凭据");
        }
    }

    /** 财务原单权限 -> 真实图片与字节上限 -> 专用私有目录 -> 返回裁剪后的展示元数据。 */
    public FileVO upload(FinanceKind kind, String field, Long documentId, MultipartFile file) {
        writable(kind, field, documentId);
        var validation = security.checkImage(file, "财务凭据");
        check(Boolean.TRUE.equals(validation.getOk()), validation.getMsg());
        var request = new FileUploadDTO();
        request.setFolder(FileFolderTypeEnum.FINANCE_EXPENSE.getValue());
        request.setSubFolder(FinanceExpenseSources.slot(field, documentId));
        request.setFile(file);
        RequestUtil.verifyCurrentSession();
        var result = files.upload(request, RequestUtil.getRequestUser());
        check(Boolean.TRUE.equals(result.getOk()), "凭据上传失败，请检查文件名和存储服务");
        var stored = files.getFileListByIds(List.of(result.getData().getId()));
        permit(stored.size() == 1 && FinanceExpenseSources.image(stored.getFirst(), field, documentId));
        return FinanceExpenseSources.metadata(stored.getFirst());
    }

    /** 原异常费入口 -> 仍只允许该类别下的图片。 */
    FileVO authorize(String field, Long documentId, Long fileId) {
        return authorize(FinanceKind.payableexpense, field, documentId, fileId);
    }

    /** 对应字段可见且主单当前仍绑定该文件才允许读取。未绑定文件仅原用户有权继续编辑时可访问。 */
    FileVO authorize(FinanceKind kind, String field, Long documentId, Long fileId) {
        finance.require(kind, "query");
        permit(FinanceExpenseSources.IMAGES.contains(field) && finance.authorized(kind, field));
        var data = files.getFileListByIds(List.of(fileId));
        permit(data.size() == 1 && FinanceExpenseSources.image(data.getFirst(), field, documentId));
        var file = data.getFirst();
        if (file.getBusinessId() == null) {
            writable(kind, field, documentId);
            permit(RequestUtil.getRequestUserId() != null && RequestUtil.getRequestUserId().equals(file.getCreateBy()));
        } else {
            permit(file.getBusinessId().equals(documentId));
            var doc = finance.read(kind, documentId, false, true);
            permit(fileId.equals(new BeanWrapperImpl(doc).getPropertyValue(field)));
        }
        return file;
    }

    /** 每次预览和下载重新核对身份，不签发一次性地址或把路径返回客户端。 */
    public void stream(FinanceKind kind, String field, Long documentId, Long fileId, boolean download, HttpServletResponse response) throws IOException {
        RequestUtil.verifyCurrentSession();
        streamAuthorized(authorize(kind, field, documentId, fileId), download, response);
    }

    /** 财务业务服务核实所属单据与图片权限后，共用私有目录的流式输出。 */
    public void streamAuthorized(FileVO file, boolean download, HttpServletResponse response) throws IOException {
        permit(FileFolderTypeEnum.isFinanceExpenseKey(file.getFileKey()));
        String ext = file.getFileType().toLowerCase(Locale.ROOT);
        var name = URLEncoder.encode(file.getFileName(), StandardCharsets.UTF_8).replace("+", "%20");
        try (var input = storage.openStream(file.getFileKey())) {
            response.setHeader("Cache-Control", "private, no-store");
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("Content-Disposition", (download ? "attachment" : "inline") + "; filename*=UTF-8''" + name);
            response.setContentType(download ? "application/octet-stream" : "image/" + ("jpg".equals(ext) ? "jpeg" : ext));
            response.setContentLength(file.getFileSize());
            input.transferTo(response.getOutputStream());
        }
    }
}
