package com.diluxue.diplus.base.module.support.file.service;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.net.NetUtil;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.code.SystemErrorCode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileDownloadVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileMetadataVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileUploadVO;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.util.FileCopyUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 本地存储 实现
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
public class FileStorageLocalServiceImpl implements IFileStorageService {

    private static final String FILE_SEPARATOR = "/";

    public static final String UPLOAD_MAPPING = "/upload";

    /** 本地受保护产品技术档案同级隔离目录后缀，位于 /upload/** 静态映射之外。 */
    private static final String PRODUCT_TECH_PRIVATE_SUFFIX = "-product-tech-private";

    /** 未配置端口时，沿用内嵌服务器默认的 HTTP 端口。 */
    private static final int DEFAULT_SERVER_PORT = 8080;

    /** 已绑定的本地上传根目录。 */
    private final String uploadPath;

    /** 文件访问前缀，为空时在初始化阶段自动生成。 */
    private String urlPrefix;

    /** 服务器上下文路径，未配置时采用根路径。 */
    private final String contextPath;

    /** 生成本地文件访问地址所用的服务器端口。 */
    private final int port;

    /**
     * 接收已绑定的文件和服务器配置。
     * 执行流程：保存上传目录和访问前缀 -> 读取上下文路径与端口，缺省时采用服务器默认值。
     * @param uploadPath 本地上传根目录
     * @param urlPrefix 文件访问前缀，空字符串表示自动生成
     * @param serverProperties 容器提供的服务器配置，不允许为空
     */
    public FileStorageLocalServiceImpl(String uploadPath, String urlPrefix, ServerProperties serverProperties) {
        this.uploadPath = uploadPath;
        this.urlPrefix = urlPrefix;
        // 未指定上下文路径时使用根路径，确保地址拼接不会出现空指针。
        this.contextPath = StringUtils.defaultString(serverProperties.getServlet().getContextPath());
        // 未配置端口时与内嵌服务器的默认监听端口保持一致。
        this.port = serverProperties.getPort() == null ? DEFAULT_SERVER_PORT : serverProperties.getPort();
    }

    @PostConstruct
    public void initUrlPrefix() {
        if (StringUtil.isNotEmpty(urlPrefix)) {
            return;
        }

        String localhostIp = NetUtil.getLocalhostStr();
        String finalContextPath = contextPath.startsWith("/") ? contextPath : "/" + contextPath;
        if (finalContextPath.endsWith("/")) {
            finalContextPath = finalContextPath.substring(0, finalContextPath.length() - 1);
        }
        urlPrefix = "http://" + localhostIp + ":" + port + finalContextPath + UPLOAD_MAPPING;
        urlPrefix = urlPrefix.endsWith("/") ? urlPrefix : urlPrefix + "/";
    }

    @Override
    public ResponseDTO<FileUploadVO> upload(MultipartFile multipartFile, String path) {
        if (null == multipartFile) {
            return ResponseDTO.userErrorParam("上传文件不能为空");
        }
        // 规范化上传子目录路径，确保末尾带分隔符后再解析隔离存储根目录
        String normalizedPath = path.endsWith(FILE_SEPARATOR) ? path : path + FILE_SEPARATOR;
        // 按对象路径选择普通目录或受保护隔离目录，并拦截越界路径
        Path root = storageRoot(normalizedPath);
        Path targetDirectory = root.resolve(normalizeRelativeKey(normalizedPath)).normalize();
        if (!targetDirectory.startsWith(root)) {
            return ResponseDTO.userErrorParam("上传路径不合法");
        }
        File directory = targetDirectory.toFile();
        if (!directory.exists()) {
            // 目录不存在，新建
            directory.mkdirs();
        }
        FileUploadVO fileUploadVO = new FileUploadVO();
        //原文件名
        String originalFileName = multipartFile.getOriginalFilename();
        //新文件名
        String uuid = UUID.randomUUID().toString().replaceAll("-", "");
        String time = LocalDateTimeUtil.format(LocalDateTime.now(), DatePattern.PURE_DATETIME_FORMATTER);
        String newFileName = uuid + "_" + time;
        String fileType = FilenameUtils.getExtension(originalFileName);
        if (StringUtil.isNotEmpty(fileType)) {
            newFileName = newFileName + "." + fileType;
        }
        //生成文件key
        String fileKey = normalizedPath + newFileName;
        //创建文件
        File fileTemp = targetDirectory.resolve(newFileName).toAbsolutePath().toFile();
        try {
            multipartFile.transferTo(fileTemp);
            // 受保护文件不签发本地静态直读 URL，统一经业务受控流式接口读取
            fileUploadVO.setFileUrl(FileFolderTypeEnum.isProtectedKey(fileKey) ? null : this.generateFileUrl(fileKey));
            fileUploadVO.setFileName(newFileName);
            fileUploadVO.setFileKey(fileKey);
            fileUploadVO.setFileSize(multipartFile.getSize());
            fileUploadVO.setFileType(FilenameUtils.getExtension(originalFileName));
        } catch (IOException e) {
            if (fileTemp.exists() && fileTemp.isFile()) {
                fileTemp.delete();
            }
            log.error("", e);
            return ResponseDTO.error(SystemErrorCode.SYSTEM_ERROR, "上传失败");
        }
        return ResponseDTO.ok(fileUploadVO);
    }

    /**
     * 生成fileUrl地址
     *
     * @param filePath
     * @return
     */
    public String generateFileUrl(String filePath) {
        // 受保护私有目录不生成任何可绕过鉴权的本地静态直链
        if (FileFolderTypeEnum.isProtectedKey(filePath)) {
            BusinessException exception = new BusinessException("请从对应业务入口读取受保护附件");
            log.error("本地文件存储 - 拒绝为受保护对象生成直链, fileKey: {}", filePath, exception);
            throw exception;
        }
        return urlPrefix + filePath;
    }

    /**
     * 获取文件Url
     *
     * @param fileKey
     * @return
     */
    @Override
    public ResponseDTO<String> getFileUrl(String fileKey) {
        // 受保护私有目录不经通用链接入口返回本地直读 URL
        if (FileFolderTypeEnum.isProtectedKey(fileKey)) {
            return ResponseDTO.userErrorParam("请从对应业务入口读取受保护附件");
        }
        if (StringUtils.isBlank(fileKey)) {
            return ResponseDTO.userErrorParam("文件不存在，key为空");
        }

        String fileUrl = this.generateFileUrl(fileKey);
        return ResponseDTO.ok(fileUrl);
    }

    /**
     * 文件下载
     *
     * @param fileKey
     * @return
     */
    @Override
    public ResponseDTO<FileDownloadVO> download(String fileKey) {
        // 受保护私有目录禁止经通用下载入口读取
        if (FileFolderTypeEnum.isProtectedKey(fileKey)) {
            return ResponseDTO.userErrorParam("请从对应业务入口读取受保护附件");
        }
        String filePath = uploadPath + fileKey;
        File localFile = new File(filePath);
        InputStream in = null;
        try {
            // 演示文件与真实附件共用文件记录和下载接口，仅在本地存储中提供固定样本。
            if (!localFile.exists() && fileKey.matches("private/common/di-plus-demo/([1-6]\\.png|care\\.txt)")) {
                in = new org.springframework.core.io.ClassPathResource("demo-files/" + fileKey).getInputStream();
            } else {
                in = Files.newInputStream(localFile.toPath());
            }
            // 输入流转换为字节流
            byte[] buffer = FileCopyUtils.copyToByteArray(in);
            FileDownloadVO fileDownloadVO = new FileDownloadVO();
            fileDownloadVO.setData(buffer);

            FileMetadataVO fileMetadataDTO = new FileMetadataVO();
            fileMetadataDTO.setFileName(localFile.getName());
            fileMetadataDTO.setFileSize((long) buffer.length);
            fileMetadataDTO.setFileFormat(FilenameUtils.getExtension(localFile.getName()));
            fileDownloadVO.setMetadata(fileMetadataDTO);

            return ResponseDTO.ok(fileDownloadVO);
        } catch (IOException e) {
            log.error("文件下载-发生异常：", e);
            return ResponseDTO.error(SystemErrorCode.SYSTEM_ERROR, "文件下载失败");
        } finally {
            try {
                // 关闭输入流
                if (in != null) {
                    in.close();
                }
            } catch (IOException e) {
                log.error("文件下载-发生异常：", e);
            }
        }
    }

    /**
     * 删除本地存储中的指定对象文件（包含受保护隔离目录的上传失败回滚清理）。
     *
     * <p>执行流程：步骤一 -> 校验对象键非空并定位所属存储根目录 ->
     * 步骤二 -> 规范化路径并验证仍在存储根目录边界内 ->
     * 步骤三 -> 目标文件存在时执行删除，失败仅记录错误日志并返回成功。</p>
     *
     * @param fileKey 存储对象键
     * @return 删除处理响应
     */
    @Override
    public ResponseDTO<String> delete(String fileKey) {
        if (StringUtils.isBlank(fileKey)) {
            return ResponseDTO.userErrorParam("文件不存在，key为空");
        }
        // 按对象键解析对应存储根目录（普通目录或产品技术档案隔离目录）
        Path root = storageRoot(fileKey);
        // 规范化目标路径并校验不能逃离对应根目录
        Path target = root.resolve(normalizeRelativeKey(fileKey)).normalize();
        if (!target.startsWith(root)) {
            return ResponseDTO.userErrorParam("文件路径不合法");
        }
        File localFile = target.toFile();
        if (!localFile.exists()) {
            return ResponseDTO.ok();
        }
        try {
            // 物理删除目标文件，用于上传入库失败等孤儿文件清理
            FileUtils.forceDelete(localFile);
        } catch (IOException e) {
            log.error("本地文件存储 - 删除本地文件失败, filePath: {}", target, e);
        }
        return ResponseDTO.ok();
    }

    /**
     * 选择对象根目录：产品技术档案受保护键落入 /upload/** 映射之外的同级隔离目录，普通文件保持原根目录。
     *
     * <p>执行流程：步骤一 -> 规范化本地上传根目录 ->
     * 步骤二 -> 若对象键命中受保护目录则返回同级隔离目录，否则返回原根目录。</p>
     *
     * @param key 存储键
     * @return 内容根目录
     */
    private Path storageRoot(String key) {
        // 独立同级隔离目录不在 /upload/** 静态资源映射范围内，彻底阻断静态直读绕过鉴权
        Path root = Path.of(uploadPath).toAbsolutePath().normalize();
        if (FileFolderTypeEnum.isFinanceExpenseKey(key)) {
            return root.resolveSibling(root.getFileName() + "-finance-expense-private");
        }
        if (FileFolderTypeEnum.isProductTechArchiveKey(key)) {
            return root.resolveSibling(root.getFileName() + PRODUCT_TECH_PRIVATE_SUFFIX);
        }
        return root;
    }

    /**
     * 打开已授权对象内容流，统一从对应普通目录或隔离目录读取。
     *
     * <p>执行流程：步骤一 -> 校验对象键非空并选择对应存储根目录 ->
     * 步骤二 -> 规范化相对路径并校验未逃离根目录 -> 步骤三 -> 打开只读输入流返回。</p>
     *
     * @param fileKey 业务授权后的存储键
     * @return 内容流
     * @throws IOException 内容不存在或路径不合法时抛出
     */
    @Override
    public InputStream openStream(String fileKey) throws IOException {
        if (StringUtils.isBlank(fileKey)) {
            throw new IOException("文件路径不能为空");
        }
        // 路径仅来自已保存的可信文件记录，仍保证不能逃离配置根目录
        Path root = storageRoot(fileKey);
        // 统一剥离前导斜杠并规范化，核对真实读取边界
        Path target = root.resolve(normalizeRelativeKey(fileKey)).normalize();
        if (!target.startsWith(root)) {
            throw new IOException("文件路径不合法");
        }
        // 输出流由 HTTP 读取方在发送完成后关闭
        return Files.newInputStream(target);
    }

    /**
     * 将对象键规范化为无前导斜杠的相对路径片段。
     *
     * <p>执行流程：步骤一 -> 去除首尾空白并统一分隔符为正斜杠 -> 步骤二 -> 剥离全部前导斜杠返回。</p>
     *
     * @param fileKey 原始对象键
     * @return 规范化后的相对路径字符串
     */
    private String normalizeRelativeKey(String fileKey) {
        // 统一分隔符并剥离前导斜杠，防止 Path.resolve 将前导斜杠解释为磁盘根路径
        String normalized = fileKey.trim().replace('\\', '/');
        while (normalized.startsWith(FILE_SEPARATOR)) {
            normalized = normalized.substring(1);
        }
        return normalized;
    }
}
