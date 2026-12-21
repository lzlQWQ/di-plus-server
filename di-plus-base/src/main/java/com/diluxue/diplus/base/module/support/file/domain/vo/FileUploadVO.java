package com.diluxue.diplus.base.module.support.file.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 文件信息
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class FileUploadVO {

    @Schema(description = "文件id")
    @SerializeAsString
    private Long id;

    /** 所属业务记录主键，通用上传时为空。 */
    @Schema(description = "所属业务记录主键")
    @SerializeAsString
    private Long businessId;

    @Schema(description = "文件名称")
    private String fileName;

    @Schema(description = "fileUrl")
    private String fileUrl;

    @Schema(description = "fileKey")
    private String fileKey;

    @Schema(description = "文件大小")
    private Long fileSize;

    @Schema(description = "文件类型")
    private String fileType;
}
