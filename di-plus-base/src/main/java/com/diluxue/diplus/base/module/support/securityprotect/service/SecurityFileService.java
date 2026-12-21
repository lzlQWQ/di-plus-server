package com.diluxue.diplus.base.module.support.securityprotect.service;

import lombok.extern.slf4j.Slf4j;
import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import org.apache.commons.io.IOUtils;
import org.apache.tika.config.TikaConfig;
import org.apache.tika.exception.TikaException;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.mime.MediaType;
import org.apache.tika.mime.MimeTypes;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageReadParam;
import javax.imageio.stream.ImageInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 三级等保 文件 相关
 *
 * @author lzl
 * @date 2026-08-19
 */

@Service
@Slf4j
public class SecurityFileService {
    @Resource
    private Level3ProtectConfigService level3ProtectConfigService;

    // 定义白名单MIME类型
    private static final List<String> ALLOWED_MIME_TYPES = Arrays.asList("application/json", "application/zip", "application/x-7z-compressed", "application/pdf", "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.ms-powerpoint", "application/vnd.openxmlformats-officedocument.presentationml.presentation", "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/vnd.ms-works", "text/csv", "audio/*", "video/*",
            // 图片类型 svg有安全隐患，所以不使用"image/*"
            "image/jpeg", "image/png", "image/webp", "image/gif", "image/bmp");

    /** 分类图标严格小于 10 MiB。 */
    public static final long CATEGORY_ICON_MAX_BYTES = 10L * 1024 * 1024;
    /** 解码校验采样边长，限制校验占用内存，不改变保存内容或业务尺寸。 */
    private static final int VALIDATION_EDGE = 2048;
    /** 文件扩展名与允许 MIME 的一致关系。 */
    private static final Map<String, String> CATEGORY_IMAGE_MIME = Map.of(
            "jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png", "webp", "image/webp");

    /** 对新分类图标始终校验真实图片内容，不受通用检测开关影响。
     * 执行流程：步骤一 -> 校验容量、扩展名及声明 MIME -> 步骤二 -> 按内容选择图片解码器 ->
     * 步骤三 -> 校验格式一致并实际解码；损坏或不支持时返回明确错误。
     * @param file 新上传图标
     * @return 校验成功或参数错误 */
    public ResponseDTO<String> checkProductCategoryIcon(MultipartFile file) {
        // 分类用途继续使用原有容量、格式与真实像素校验。
        return checkImage(file, "分类图标");
    }

    /**
     * 校验图片内容。
     *
     * 执行流程：步骤一 -> 校验容量、扩展名与声明MIME，不符合时返回参数错误；
     * 步骤二 -> 选择解码器并校验真实像素，格式不符或内容损坏时返回参数错误；
     * 步骤三 -> 释放解码资源并返回校验成功结果。
     *
     * @param file 图片
     * @param scene 提示场景
     * @return 校验结果
     */
    public ResponseDTO<String> checkImage(MultipartFile file, String scene) {
        if (file == null || file.isEmpty() || file.getSize() >= CATEGORY_ICON_MAX_BYTES) {
            // 严格小于上限，与前端上传组件一致。
            return ResponseDTO.userErrorParam(scene + "不能为空且必须小于10MiB");
        }
        // 扩展名只是允许格式约束，不用来选择解码器。
        String name = file.getOriginalFilename();
        // 统一小写，兼容大写合法扩展名。
        String extension = name == null ? "" : name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        // 声明 MIME 必须与允许扩展名对应。
        String mime = CATEGORY_IMAGE_MIME.get(extension);
        if (mime == null || !mime.equalsIgnoreCase(file.getContentType())) {
            // SVG、GIF、PDF、伪装 MIME 均在存储前拒绝。
            return ResponseDTO.userErrorParam(scene + "仅支持真实的 JPG、JPEG、PNG、WebP 图片");
        }
        try (InputStream input = file.getInputStream(); ImageInputStream image = ImageIO.createImageInputStream(input)) {
            // 真实内容选择解码器，WebP 使用明确登记的 ImageIO 插件。
            Iterator<ImageReader> readers = ImageIO.getImageReaders(image);
            if (!readers.hasNext()) {
                // 无解码器说明不是支持的真实图片。
                return ResponseDTO.userErrorParam(scene + "内容无效或图片已损坏");
            }
            // 每次上传独立使用并释放解码器。
            ImageReader reader = readers.next();
            try {
                // 解码器读取当前图片流，不信任文件名。
                reader.setInput(image, true, true);
                // 编码格式必须与声明 MIME 一致，JPEG 的标准名称是 JPEG。
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!mime.equals(CATEGORY_IMAGE_MIME.get(format))) {
                    // 扩展名伪装为另一种图片也拒绝。
                    return ResponseDTO.userErrorParam(scene + "扩展名与真实图片格式不一致");
                }
                // 保持原文件，校验阶段只用采样限制内存。
                ImageReadParam parameters = reader.getDefaultReadParam();
                // 合法大图不额外增加业务尺寸上限。
                int sampling = (int) Math.max(1L, (Math.max(reader.getWidth(0), reader.getHeight(0)) + (long) VALIDATION_EDGE - 1) / VALIDATION_EDGE);
                // 解码真实像素，避免只有文件头的损坏图片通过。
                parameters.setSourceSubsampling(sampling, sampling, 0, 0);
                if (reader.read(0, parameters) == null) {
                    // 没有真实像素不能视为有效图标。
                    return ResponseDTO.userErrorParam(scene + "内容无效或图片已损坏");
                }
            } finally {
                // 释放图片解码资源。
                reader.dispose();
            }
        } catch (IOException | RuntimeException failure) {
            // 损坏内容只记录安全的文件名，不输出文件内容。
            log.error(scene + " - 解码校验失败, fileName: {}", name, failure);
            return ResponseDTO.userErrorParam(scene + "内容无效或图片已损坏");
        }
        // 内容、声明格式与容量均有效。
        return ResponseDTO.ok();
    }

    /**
     * 方案新上传文件始终校验真实PDF内容与严格小于10MiB边界。
     *
     * 执行流程：步骤一 -> 校验文件非空且字节大小严格小于10MiB，不符合时返回参数错误 ->
     * 步骤二 -> 校验原始文件名以.pdf结尾（忽略大小写），非PDF扩展名直接拒绝 ->
     * 步骤三 -> 不传文件名提示使用Tika检测真实字节内容，仅当MIME为application/pdf时放行，否则返回参数错误。
     *
     * @param file 待上传方案PDF文件
     * @return 内容检查结果
     */
    public ResponseDTO<String> checkMemberPlan(MultipartFile file) {
        // 与前端上传组件保持一致，方案PDF文件不能为空且必须严格小于10MiB
        if (file == null || file.isEmpty() || file.getSize() >= CATEGORY_ICON_MAX_BYTES) {
            return ResponseDTO.userErrorParam("方案附件不能为空且必须小于10MiB");
        }
        // 原始上传文件名，用于限制新上传仅接受PDF扩展名
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            return ResponseDTO.userErrorParam("方案附件仅支持真实的PDF文件");
        }
        // 基于真实字节流检测MIME类型，不依赖扩展名或客户端声明的Content-Type
        try (TikaInputStream input = TikaInputStream.get(file.getInputStream())) {
            // 传入空Metadata避免Tika凭文件名后缀误判非PDF字节流
            MediaType type = TikaConfig.getDefaultConfig().getDetector().detect(input, new Metadata());
            return "application/pdf".equals(type.toString())
                    ? ResponseDTO.ok() : ResponseDTO.userErrorParam("PDF内容与文件类型不一致");
        } catch (IOException error) {
            // 记录真实内容读取失败异常，不输出文件内容或敏感名称
            log.error("#健康方案附件 - #PDF内容检查失败, #fileSize: {}", file.getSize(), error);
            return ResponseDTO.userErrorParam("PDF内容无法读取");
        }
    }

    /**
     * 检测文件安全类型
     */
    public ResponseDTO<String> checkFile(MultipartFile file) {

        // 检验文件大小
        if (level3ProtectConfigService.getMaxUploadFileSizeMb() > 0) {
            long maxSize = level3ProtectConfigService.getMaxUploadFileSizeMb() * 1024 * 1024;
            if (file.getSize() > maxSize) {
                return ResponseDTO.userErrorParam("上传文件最大为:" + level3ProtectConfigService.getMaxUploadFileSizeMb() + " mb");
            }
        }

        // 文件类型安全检测
        if (level3ProtectConfigService.isFileDetectFlag()) {
            String fileType = getFileMimeType(file);
            if (ALLOWED_MIME_TYPES.stream().noneMatch(allowedType -> matchesMimeType(fileType, allowedType))) {
                return ResponseDTO.userErrorParam("禁止上传此文件类型");
            }
        }

        return ResponseDTO.ok();
    }

    /**
     * 获取文件的 MIME 类型
     *
     * @param file 要检查的文件
     * @return 文件的 MIME 类型
     */
    public static String getFileMimeType(MultipartFile file) {
        InputStream inputStream = null;
        try {
            inputStream = file.getInputStream();
            TikaConfig tika = new TikaConfig();
            Metadata metadata = new Metadata();
            metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, file.getOriginalFilename());
            TikaInputStream stream = TikaInputStream.get(inputStream);
            MediaType mimetype = tika.getDetector().detect(stream, metadata);
            return mimetype.toString();
        } catch (IOException | TikaException e) {
            log.error(e.getMessage(), e);
            return MimeTypes.OCTET_STREAM;
        } finally {
            IOUtils.closeQuietly(inputStream);
        }
    }

    /**
     * 检查文件的 MIME 类型是否与指定的MIME 类型匹配（支持通配符）
     *
     * @param fileType 文件的 MIME 类型
     * @param mimetype MIME 类型（支持通配符）
     * @return 是否匹配
     */
    private static boolean matchesMimeType(String fileType, String mimetype) {
        if (mimetype.endsWith("/*")) {
            String prefix = mimetype.substring(0, mimetype.length() - 1);
            return fileType.startsWith(prefix);
        } else {
            return fileType.equalsIgnoreCase(mimetype);
        }
    }
}
