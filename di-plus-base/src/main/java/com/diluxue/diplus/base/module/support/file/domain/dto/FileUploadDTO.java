package com.diluxue.diplus.base.module.support.file.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;



/**
 * 文件上传表单，业务关联与存储子目录分别传递。
 *
 * @author lzl
 * @since 2026/09/15
 */
@Data
public class FileUploadDTO {

    /** 上传文件内容，由服务端继续校验大小及安全性。 */
    @NotNull(message = "上传文件不能为空")
    private MultipartFile file;

    /** 文件用途决定存储目录；分类图标为独立用途。 @see FileFolderTypeEnum */
    @NotNull(message = "文件夹类型不能为空")
    @SchemaEnum(FileFolderTypeEnum.class)
    @CheckEnum(value = FileFolderTypeEnum.class, message = "文件夹类型错误")
    private Integer folder;

    /** 所属业务记录主键，通用附件可选；分类图标由保存分类时绑定，上传时必须省略。 */
    @Schema(description = "所属业务记录主键")
    @SerializeAsString
    @Positive(message = "业务记录主键必须大于0")
    private Long businessId;

    /** 可选存储子目录，由上传服务过滤非法路径字符。 */
    @Schema(description = "存储子目录")
    private String subFolder;

}
