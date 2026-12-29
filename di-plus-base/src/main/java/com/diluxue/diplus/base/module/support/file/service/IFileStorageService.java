package com.diluxue.diplus.base.module.support.file.service;

import java.io.InputStream;
import java.io.IOException;

import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileDownloadVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileUploadVO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 接口
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface IFileStorageService {
    /** 打开已获业务授权的对象内容，由调用方关闭流。
     * @param fileKey 可信存储键
     * @return 原始内容流；读取失败向上抛出
     * @throws BusinessException 已授权对象不存在，尚未写入下载头
     * @throws IOException 本地路径不合法或其他读取失败
     */
    InputStream openStream(String fileKey) throws IOException;


    /**
     * 文件上传
     *
     * @param file
     * @param path
     * @return
     */
    ResponseDTO<FileUploadVO> upload(MultipartFile file, String path);

    /**
     * 获取文件url
     *
     * @param fileKey
     * @return
     */
    ResponseDTO<String> getFileUrl(String fileKey);


    /**
     * 流式下载（名称为原文件）
     *
     * @param key
     * @return
     */
    ResponseDTO<FileDownloadVO> download(String key);

    /**
     * 单个删除文件
     * 根据文件key删除
     *
     * @param fileKey
     * @return
     */
    ResponseDTO<String> delete(String fileKey);


    /**
     * 获取文件类型
     *
     * @param fileExt
     * @return
     */
    default String getContentType(String fileExt) {
        // 文件的后缀名
        if ("bmp".equalsIgnoreCase(fileExt)) {
            return "image/bmp";
        }
        if ("gif".equalsIgnoreCase(fileExt)) {
            return "image/gif";
        }
        if ("jpeg".equalsIgnoreCase(fileExt) || "jpg".equalsIgnoreCase(fileExt)) {
            return "image/jpeg";
        }
        if ("png".equalsIgnoreCase(fileExt)) {
            return "image/png";
        }
        if ("html".equalsIgnoreCase(fileExt)) {
            return "text/html";
        }
        if ("txt".equalsIgnoreCase(fileExt)) {
            return "text/plain";
        }
        if ("vsd".equalsIgnoreCase(fileExt)) {
            return "application/vnd.visio";
        }
        if ("ppt".equalsIgnoreCase(fileExt) || "pptx".equalsIgnoreCase(fileExt)) {
            return "application/vnd.ms-powerpoint";
        }
        if ("doc".equalsIgnoreCase(fileExt) || "docx".equalsIgnoreCase(fileExt)) {
            return "application/msword";
        }
        if ("pdf".equalsIgnoreCase(fileExt)) {
            return "application/pdf";
        }
        if ("xml".equalsIgnoreCase(fileExt)) {
            return "text/xml";
        }
        // 设备原始采集文件只提供二进制下载，不作为可执行内容展示。
        if ("mrs".equalsIgnoreCase(fileExt)) {
            return "application/octet-stream";
        }
        return "";
    }

}
