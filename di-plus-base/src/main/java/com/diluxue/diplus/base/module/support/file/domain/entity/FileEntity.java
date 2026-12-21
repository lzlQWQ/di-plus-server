package com.diluxue.diplus.base.module.support.file.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;

import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件服务
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@NoArgsConstructor
@SuperBuilder
@TableName(value = "file")
public class FileEntity extends BaseEntity {

    /**
     * 主键id
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 文件用途与存储目录，分类图标为独立用途。
     * @see FileFolderTypeEnum
     */
    private Integer folderType;

    /**
     * 所属业务记录主键，未关联业务时为空，不参与存储路径生成。
     */
    @SerializeAsString
    private Long businessId;

    /**
     * 文件名称
     */
    private String fileName;

    /**
     * 文件大小
     */
    private Long fileSize;

    /**
     * 文件key，用于文件下载
     */
    private String fileKey;

    /**
     * 文件类型
     */
    private String fileType;

    /**
     * 用户类型
     */
    private Integer creatorUserType;

    /**
     * 创建人 姓名
     */
    private String creatorName;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;


}

