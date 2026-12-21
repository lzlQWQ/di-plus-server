package com.diluxue.diplus.base.module.support.helpdoc.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 帮助文档 关联项目
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class HelpDocRelationDTO {

    /**
     * 帮助文档关联记录 Snowflake 主键，仅由服务端在写入前生成。
     */
    @Schema(hidden = true)
    @SerializeAsString
    private Long id;

    @Schema(description = "关联名称")
    @NotBlank(message = "关联名称不能为空")
    private String relationName;

    @Schema(description = "关联id")
    @NotNull(message = "关联id不能为空")
    @SerializeAsString
    private Long relationId;
}
