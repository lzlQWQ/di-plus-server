package com.diluxue.diplus.base.module.support.file.domain.vo;

import lombok.Data;

/**
 * 文件下载
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class FileDownloadVO {

    /**
     * 文件字节数据
     */
    private byte[] data;

    /**
     * 文件元数据
     */
    private FileMetadataVO metadata;


}
