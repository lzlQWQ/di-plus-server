package com.diluxue.diplus.boot.module.business.material.gallery.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.dto.FileUploadDTO;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityFileService;
import com.diluxue.diplus.boot.module.business.material.gallery.constant.MaterialGalleryFormat;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.vo.MaterialGalleryPreviewVO;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * 材质分类封面与图册原图。仅复用已有文件和安全服务，不向外传递存储键、通用地址或原件主键。
 * @author Codex
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MaterialGalleryFiles {
    /** 分类和材质分别标记为 c、g，应用与编辑目标为零分别表示管理端、新增。 */
    private static final Pattern KEY = Pattern.compile(Pattern.quote(FileFolderTypeEnum.MATERIAL_GALLERY.getFolder())
            + "([cg])-([0-9]+)-([0-9]+)/[a-zA-Z0-9_-]+\\.(?i:jpe?g|png|xlsx?)");
    private final FileService files;
    private final IFileStorageService storage;
    private final SecurityFileService security;

    /** 统一错误响应，避免暴露其他应用、编辑中记录或已移除原件是否存在。 */
    private static void require(boolean value) {
        if (!value) {
            log.error("图册文件归属校验失败，操作人 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对附件、原档和文件权限");
        }
    }

    /** 仅使用当前真实应用，在缺失应用身份的开放调用中禁止回退至管理端。 */
    private static String account() {
        require(RequestUtil.getInterfaceEntry() != ApiEntryEnum.OPEN_API || RequestUtil.getOpenAccount() != null);
        return Objects.toString(RequestUtil.getOpenAccount(), "0");
    }

    /** 检查目录、扩展名及真实业务归属 -> 写入还要求同一上传人、所属应用和原编辑目标。 */
    public static boolean matches(FileVO file, boolean category, Long id, boolean writing) {
        if (file == null || !FileFolderTypeEnum.MATERIAL_GALLERY.equalsValue(file.getFolderType())
                || file.getFileKey() == null || file.getFileType() == null) return false;
        // 文件表和真实对象键双重约束，原文件名不能决定类型。
        var key = KEY.matcher(file.getFileKey());
        if (!key.matches() || !key.group(1).equals(category ? "c" : "g")
                || !file.getFileKey().toLowerCase(Locale.ROOT).endsWith("." + file.getFileType().toLowerCase(Locale.ROOT))) return false;
        var account = account();
        // 绑定后由当前档案权限控制。开放应用不可借其他应用或管理端的受控文件键。
        if (!writing) return id != null && id.equals(file.getBusinessId())
                && (RequestUtil.getOpenAccount() == null || key.group(2).equals(account));
        // 未绑定文件永远不能转给另一位用户、目标或另一种用途。
        var actor = RequestUtil.getRequestUser();
        return file.getBusinessId() == null && key.group(2).equals(account)
                && key.group(3).equals(Objects.toString(id, "0")) && actor != null && actor.getUserType() != null
                && actor.getUserType().equalsValue(file.getCreatorUserType())
                && file.getCreateBy() != null && file.getCreateBy().equals(RequestUtil.getRequestUserId());
    }

    /** 批量获取原始元数据 -> 仅供领域层校验，不直接作为返回值。 */
    public Map<Long, FileVO> load(List<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        // 先去重，避免同一请求多次查询。
        return files.getFileListByIds(ids.stream().distinct().toList()).stream()
                .collect(Collectors.toMap(FileVO::getId, Function.identity()));
    }

    /** 上传专用目录 -> 复核暂存数据，只返回本人可提交的临时主键。 */
    public String upload(MultipartFile file, boolean category, Long target) {
        String name = file.getOriginalFilename();
        // 限定带标准后缀、无路径的名称，并对实际内容、体积及像素逐一验证。
        if (name == null || !name.matches("(?i)[^\\\\/\\p{Cntrl}]+\\.(jpe?g|png|xlsx?)")) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请上传 JPG、PNG 图片或 XLS、XLSX 工作簿");
        }
        // 先按容器检查内容及大小。后续上传仍经过 FileService 统一安全配置。
        var format = MaterialGalleryFormat.find(name.substring(name.lastIndexOf('.') + 1));
        require(format != null);
        if (format.isWorkbook()) {
            MaterialGalleryWorkbook.validate(file, format);
        } else {
            var validation = security.checkImage(file, category ? "材质分类封面" : "材质图片");
            if (!Boolean.TRUE.equals(validation.getOk())) throw new BusinessException(UserErrorCode.PARAM_ERROR, validation.getMsg());
        }
        var request = new FileUploadDTO();
        request.setFolder(FileFolderTypeEnum.MATERIAL_GALLERY.getValue());
        request.setSubFolder((category ? "c-" : "g-") + account() + "-" + Objects.toString(target, "0"));
        request.setFile(file);
        // 危险内容和撤权会话均不可入库。
        RequestUtil.verifyCurrentSession();
        var response = files.upload(request, RequestUtil.getRequestUser());
        if (!Boolean.TRUE.equals(response.getOk())) throw new BusinessException(UserErrorCode.PARAM_ERROR, "上传材质附件失败");
        var id = response.getData().getId();
        var stored = load(List.of(id)).get(id);
        require(matches(stored, category, target, true));
        return id.toString();
    }

    /** 按暂存状态及上传人构造原子更新条件 -> 绑定和丢弃至多有一个成功。 */
    private LambdaUpdateWrapper<FileEntity> unused(Long id, boolean category, Long source) {
        var file = load(List.of(id)).get(id);
        require(matches(file, category, source, true));
        // 绑定前再次核实登录状态，禁止重放已绑定的主键。
        RequestUtil.verifyCurrentSession();
        return Wrappers.lambdaUpdate(FileEntity.class).eq(FileEntity::getId, id)
                .eq(FileEntity::getFolderType, FileFolderTypeEnum.MATERIAL_GALLERY.getValue())
                .eq(FileEntity::getFileKey, file.getFileKey()).eq(FileEntity::getCreateBy, RequestUtil.getRequestUserId())
                .eq(FileEntity::getCreatorUserType, file.getCreatorUserType())
                .isNull(FileEntity::getBusinessId).eq(FileEntity::getDeleted, 0);
    }

    /** 业务记录入库 -> 同一事务按主键绑定原件。旧件保持占用且不可再读。 */
    public void bind(Long id, boolean category, Long source, Long target) {
        if (id == null) return;
        // 对创建场景仅允许新增暂存件，编辑仅接受本原档的暂存件。
        require(target != null && (source == null || target.equals(source))
                && files.update(new FileEntity(), unused(id, category, source).set(FileEntity::getBusinessId, target)));
    }

    /** 用户放弃未保存图片 -> 仅逻辑删除本人同用途暂存件。 */
    public void discard(Long id, boolean category, Long source) {
        // 正在保存、已归档和他人暂存的文件全部拒绝。
        require(files.remove(unused(id, category, source)));
    }

    /** 受控图片或工作簿只能由原档实际主键和匹配的用途读取。 */
    private FileVO original(Long target, Long id, boolean category) {
        require(target != null && id != null);
        var file = load(List.of(id)).get(id);
        require(matches(file, category, target, false));
        RequestUtil.verifyCurrentSession();
        return file;
    }

    /** 确认原档实际文件后才生成纯文本预览。未绑定文件与其他应用均不可读。 */
    public MaterialGalleryPreviewVO preview(Long target, Long id, boolean category) throws IOException {
        var file = original(target, id, category);
        var format = MaterialGalleryFormat.find(file.getFileType());
        require(format != null && format.isWorkbook());
        try (var input = storage.openStream(file.getFileKey())) {
            return MaterialGalleryWorkbook.preview(input, format);
        }
    }

    /** 原档和字段授权后再输出原件。工作簿始终以附件方式下载，不暴露原名、文件主键和访问地址。 */
    public void download(Long target, Long id, boolean category, HttpServletResponse response) throws IOException {
        var file = original(target, id, category);
        var format = MaterialGalleryFormat.find(file.getFileType());
        require(format != null);
        try (var input = storage.openStream(file.getFileKey())) {
            response.setHeader("Cache-Control", "private, no-store");
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setContentType(format.getMime());
            if (format.isWorkbook()) {
                String prefix = category ? "material-template" : "material-gallery";
                response.setHeader("Content-Disposition", "attachment; filename=" + prefix + "." + format.getValue());
            }
            input.transferTo(response.getOutputStream());
        }
    }
}
