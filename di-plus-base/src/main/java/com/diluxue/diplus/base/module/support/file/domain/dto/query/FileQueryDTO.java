package com.diluxue.diplus.base.module.support.file.domain.dto.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import jakarta.validation.constraints.Positive;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;

import java.time.LocalDate;

/**
 * 文件信息查询
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@PageParam.Headers(value = {"id", "folderType", "businessId", "fileName", "fileSize", "fileType", "createTime", "fileKey"})
public class FileQueryDTO extends PageParam {

    /** 可选文件用途筛选，见 {@link FileFolderTypeEnum}。 */
    @SchemaEnum(value = FileFolderTypeEnum.class, desc = "文件夹类型")
    @CheckEnum(value = FileFolderTypeEnum.class, message = "文件夹类型 错误")
    private Integer folderType;

    /** 按所属业务记录主键精确筛选，未传时不限制业务记录。 */
    @Schema(description = "所属业务记录主键")
    @SerializeAsString
    @Positive(message = "业务记录主键必须大于0")
    private Long businessId;

    @Schema(description = "文件名词")
    private String fileName;

    @Schema(description = "文件Key")
    private String fileKey;

    @Schema(description = "文件类型")
    private String fileType;

    @Schema(description = "创建人")
    private String creatorName;

    @Schema(description = "创建时间")
    private LocalDate createTimeBegin;

    @Schema(description = "创建时间")
    private LocalDate createTimeEnd;

}
