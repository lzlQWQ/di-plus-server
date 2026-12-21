package com.diluxue.diplus.base.module.support.helpdoc.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

/**
 * 帮助文档 目录
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class HelpDocCatalogUpdateDTO {

    @Schema(description = "名称")
    @NotBlank(message = "名称不能为空")
    @Length(max = 200, message = "名称最多200字符")
    private String name;

    @Schema(description = "父级")
    @SerializeAsString
    private Long parentId;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "id")
    @NotNull(message = "id")
    @SerializeAsString
    private Long id;
}
