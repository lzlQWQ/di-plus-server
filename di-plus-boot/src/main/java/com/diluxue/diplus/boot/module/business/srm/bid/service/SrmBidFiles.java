package com.diluxue.diplus.boot.module.business.srm.bid.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.dto.FileUploadDTO;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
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
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import static com.diluxue.diplus.boot.module.business.srm.bid.service.SrmBidService.*;

/**
 * 询价专用附件。来源由服务端生成，临时记录只能绑定一次，文件对象不向外签发直链。
 * @author DiPlus
 * @since 2026/12/30
 */
@Service
@RequiredArgsConstructor
public class SrmBidFiles {
    /** 图稿限定样单和分类，凭证限定唯一分配。应用账号为零表示管理端上传。 */
    private static final Pattern KEY = Pattern.compile(Pattern.quote(FileFolderTypeEnum.SRM_BID.getFolder())
            + "(a|p)-([0-9]+)-([0-9]+(?:-[0-9]+)?)/[a-zA-Z0-9_-]+\\.[a-zA-Z0-9]+");
    private final FileService files;
    private final IFileStorageService storage;
    private final SecurityFileService security;

    /** 批量查询可用文件 -> 保留内部核验所需的原始属性，不直接作为响应。 */
    Map<Long, FileVO> load(List<Long> ids) {
        // 公共文件服务已过滤逻辑删除记录。
        return files.getFileListByIds(ids).stream().collect(Collectors.toMap(FileVO::getId, Function.identity()));
    }

    /** 主键定位 -> 不区分文件不存在和无权访问。 */
    private FileVO read(Long id) {
        var file = load(List.of(id)).get(id);
        require(file != null);
        return file;
    }

    /** 网关专属账号与应用一一对应，代办时仍独立核对真实执行人。 */
    private static String account() {
        return Objects.toString(RequestUtil.getOpenAccount(), "0");
    }

    /** 仅普通管理端允许原单授权预览，开放调用缺失应用身份时拒绝降级。 */
    private static boolean adminEntry() {
        return RequestUtil.getOpenAccount() == null && RequestUtil.getInterfaceEntry() != ApiEntryEnum.OPEN_API;
    }

    /** 解析服务端生成的用途、应用和来源 -> 禁止跨应用、跨代办人、跨来源重用。 */
    static boolean matches(FileVO file, boolean proof, String source, boolean writing) {
        if (file == null || !FileFolderTypeEnum.SRM_BID.equalsValue(file.getFolderType())
                || file.getFileKey() == null || !validType(file, proof)) return false;
        // 管理端查看已绑定文件时遵从原单权限，其余场景须同时匹配应用和执行人。
        var key = KEY.matcher(file.getFileKey());
        if (!key.matches() || !key.group(1).equals(proof ? "p" : "a")
                || source != null && !key.group(3).equals(source)) return false;
        if (RequestUtil.getOpenAccount() == null && !adminEntry()) return false;
        if (!writing && adminEntry()) return true;
        return key.group(2).equals(account()) && file.getCreateBy() != null
                && file.getCreateBy().equals(RequestUtil.getRequestUserId());
    }

    /** 投影展示元数据 -> 不输出文件路径、上传人、归属记录或签名地址。 */
    static FileVO metadata(FileVO file) {
        var result = new FileVO();
        result.setId(file.getId());
        result.setFileName(file.getFileName());
        result.setFileType(file.getFileType());
        result.setFileSize(file.getFileSize());
        return result;
    }

    /** 仅管理端兼容原通用上传，开放平台不能借用存量通用文件。 */
    private static boolean legacy(FileVO file) {
        return file != null && adminEntry() && FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType())
                && !FileFolderTypeEnum.isProtectedKey(file.getFileKey());
    }

    /** 已授权明细 -> 专用文件须精确匹配当前记录和来源，旧文件只沿用管理端既有展示。 */
    static FileVO preview(FileVO file, boolean proof, String source, Long target) {
        if (legacy(file)) {
            var result = metadata(file);
            result.setFileUrl(file.getFileUrl());
            return result;
        }
        // 主单字段校验通过后仍需校验行主键，防止同单不同供方串用凭证。
        return matches(file, proof, source, false) && target != null && target.equals(file.getBusinessId())
                ? metadata(file) : null;
    }

    /** 校验真实图片或 PDF -> 保存私有文件 -> 回读临时记录及身份。 */
    FileVO upload(MultipartFile file, boolean proof, String source) {
        var name = file.getOriginalFilename();
        check(name != null && name.lastIndexOf('.') > 0 && !name.matches("(?s).*[\\\\/\\p{Cntrl}].*"), "请检查上传文件名");
        // 与现有图片组件一致，凭证另允许经内容识别的 PDF。
        var pdf = proof && name.toLowerCase(Locale.ROOT).endsWith(".pdf");
        check(!pdf || "application/pdf".equalsIgnoreCase(file.getContentType()), "报价凭证的 PDF 类型不匹配");
        var validation = pdf ? security.checkMemberPlan(file) : security.checkImage(file, proof ? "报价凭证" : "绣花图稿");
        check(Boolean.TRUE.equals(validation.getOk()), pdf ? "请上传小于 10 MiB 的有效 PDF 报价凭证" : validation.getMsg());
        // 子目录只包含服务端复核过的数字主键和业务前缀。
        var request = new FileUploadDTO();
        request.setFolder(FileFolderTypeEnum.SRM_BID.getValue());
        request.setSubFolder((proof ? "p-" : "a-") + account() + "-" + source);
        request.setFile(file);
        RequestUtil.verifyCurrentSession();
        var response = files.upload(request, RequestUtil.getRequestUser());
        check(Boolean.TRUE.equals(response.getOk()), "询价附件上传失败，请检查文件名和存储服务");
        var stored = read(response.getData().getId());
        require(matches(stored, proof, source, true) && stored.getBusinessId() == null);
        return metadata(stored);
    }

    /** 创建前核对文件来源及上传身份 -> 禁止通用文件管理权绕过专用目录。 */
    static void validate(FileVO file, boolean proof, String source) {
        require(allowed("support:file:upload"));
        if (legacy(file)) {
            require(Objects.equals(file.getCreateBy(), RequestUtil.getRequestUserId()) || allowed("support:file:query"));
            check(validType(file, proof), proof ? "报价凭证仅支持图片或 PDF" : "绣花图稿仅支持图片");
            return;
        }
        // 必须仍为本应用当前执行人的未绑定附件。
        require(matches(file, proof, source, true) && file.getBusinessId() == null);
    }

    /** 行或报价入库后 -> 同一事务按未占用条件绑定，失败回滚主单、明细与所有关联。 */
    void bind(FileVO file, Long target) {
        if (legacy(file)) return;
        require(target != null && files.update(new FileEntity(), unused(file).set(FileEntity::getBusinessId, target)));
    }

    /** 绑定和回收共享同一组原子条件 -> 并发时最多有一个动作成功。 */
    private static LambdaUpdateWrapper<FileEntity> unused(FileVO file) {
        return Wrappers.lambdaUpdate(FileEntity.class).eq(FileEntity::getId, file.getId())
                .eq(FileEntity::getFolderType, FileFolderTypeEnum.SRM_BID.getValue())
                .eq(FileEntity::getFileKey, file.getFileKey()).eq(FileEntity::getCreateBy, RequestUtil.getRequestUserId())
                .isNull(FileEntity::getBusinessId).eq(FileEntity::getDeleted, 0);
    }

    /** 定位本应用本人上传且未关联的专用文件 -> 返回已验证的临时记录。 */
    FileVO temporary(Long id) {
        var file = read(id);
        require(file.getBusinessId() == null && (matches(file, true, null, true) || matches(file, false, null, true)));
        return file;
    }

    /** 原用途授权通过 -> 逻辑回收未绑定文件，不影响已归档凭证。 */
    void remove(FileVO file) {
        RequestUtil.verifyCurrentSession();
        require(files.remove(unused(file)));
    }

    /** 原单明细已授权 -> 复核实际归属、应用、上传人 -> 只输出已验证的专用文件。 */
    void download(Long fileId, Long target, boolean proof, HttpServletResponse response) throws IOException {
        var file = read(fileId);
        require(target != null && target.equals(file.getBusinessId()) && matches(file, proof, null, false));
        RequestUtil.verifyCurrentSession();
        // 仅按白名单扩展名决定内容类型，原文件名只用于编码后的附件标题。
        var mime = switch (file.getFileType().toLowerCase(Locale.ROOT)) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> "application/pdf";
        };
        var name = URLEncoder.encode(file.getFileName(), StandardCharsets.UTF_8).replace("+", "%20");
        try (var input = storage.openStream(file.getFileKey())) {
            response.setHeader("Cache-Control", "private, no-store");
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + name);
            response.setContentType(mime);
            input.transferTo(response.getOutputStream());
        }
    }
}
