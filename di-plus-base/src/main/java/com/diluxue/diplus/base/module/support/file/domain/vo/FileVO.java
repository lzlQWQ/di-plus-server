package com.diluxue.diplus.base.module.support.file.domain.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;

import java.time.LocalDateTime;

/**
 * 文件信息
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class FileVO {

    @Schema(description = "主键")
    @SerializeAsString
    private Long id;

    /** 文件用途与存储目录，见 {@link FileFolderTypeEnum}。 */
    @Schema(description = "存储文件夹类型")
    @SchemaEnum(FileFolderTypeEnum.class)
    private Integer folderType;

    /** 所属业务记录主键，未关联业务时为空。 */
    @Schema(description = "所属业务记录主键")
    @SerializeAsString
    private Long businessId;

    @Schema(description = "文件名称")
    private String fileName;

    @Schema(description = "文件大小")
    private Integer fileSize;

    @Schema(description = "文件类型")
    private String fileType;

    @Schema(description = "文件路径")
    private String fileKey;

    /** 上传人主键，与文件公共审计字段保持一致。 */
    @Schema(description = "上传人主键")
    @SerializeAsString
    @JsonIgnore
    private Long createBy;

    @Schema(description = "上传人")
    private String creatorName;

    @SchemaEnum(value = UserTypeEnum.class, desc = "创建人类型")
    private Integer creatorUserType;

    @Schema(description = "文件展示url")
    private String fileUrl;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
