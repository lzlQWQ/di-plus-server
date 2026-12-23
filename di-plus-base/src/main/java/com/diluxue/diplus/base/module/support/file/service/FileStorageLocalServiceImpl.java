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
        String filePath = storageRoot(path).resolve(path).toString() + FILE_SEPARATOR;
        File directory = new File(filePath);
        if (!directory.exists()) {
            // 目录不存在，新建
            directory.mkdirs();
        }
        if (!path.endsWith(FILE_SEPARATOR)) {
            path = path + FILE_SEPARATOR;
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
        String fileKey = path + newFileName;
        //创建文件
        File fileTemp = new File(new File(filePath + newFileName).getAbsolutePath());
        try {
            multipartFile.transferTo(fileTemp);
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
        // 专用内容不生成任何可转交的本地地址。
        if (FileFolderTypeEnum.isProtectedKey(filePath)) throw new BusinessException("方案附件请从方案入口读取");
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
        // 普通链接入口不承担会员范围检查。
        if (FileFolderTypeEnum.isProtectedKey(fileKey)) return ResponseDTO.userErrorParam("方案附件请从方案入口读取");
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
        // 通用下载不承担方案授权。
        if (FileFolderTypeEnum.isProtectedKey(fileKey)) return ResponseDTO.userErrorParam("方案附件请从方案入口读取");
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

    @Override
    public ResponseDTO<String> delete(String fileKey) {
        // 已保存的方案文件长期保留，不能通过普通存储删除。
        if (FileFolderTypeEnum.isProtectedKey(fileKey)) return ResponseDTO.userErrorParam("方案附件不允许删除");
        String filePath = uploadPath + fileKey;
        File localFile = new File(filePath);
        try {
            FileUtils.forceDelete(localFile);
        } catch (IOException e) {
            log.error("删除本地文件失败：{}", filePath, e);
        }
        return ResponseDTO.ok();
    }
    /** 选择对象根目录。执行流程：方案使用公开根目录的同级独立目录 -> 普通文件保持原根目录。
     * @param key 存储键
     * @return 内容根目录
     */
    private Path storageRoot(String key) {
        // 独立同级目录不在/upload/**映射范围内，避免静态读取绕过授权。
        Path root = Path.of(uploadPath).toAbsolutePath().normalize();
        return FileFolderTypeEnum.isProtectedKey(key) ? root.resolveSibling(root.getFileName() + "-member-plan-private") : root;
    }

    /** 打开已授权对象。执行流程：选择隔离目录 -> 检查规范路径仍在根目录内 -> 打开流。
     * @param fileKey 业务授权后的存储键
     * @return 内容流
     * @throws IOException 内容不存在或无法读取
     */
    @Override
    public InputStream openStream(String fileKey) throws IOException {
        // 路径仅来自已保存的可信文件记录，仍保证不能逃离配置根目录。
        Path root = storageRoot(fileKey);
        // 规范化后核对真实读取边界。
        Path target = root.resolve(fileKey).normalize();
        if (!target.startsWith(root)) throw new IOException("文件路径不合法");
        // 输出流由HTTP读取方在发送完成后关闭。
        return Files.newInputStream(target);
    }
}
