package com.diluxue.diplus.base.module.support.helpdoc.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 帮助文档的 目录
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class HelpDocCatalogVO {

    @Schema(description = "帮助文档目录id")
    @SerializeAsString
    private Long id;

    @Schema(description = "帮助文档目录-名称")
    private String name;

    @Schema(description = "帮助文档目录-父级id")
    @SerializeAsString
    private Long parentId;

    @Schema(description = "帮助文档目录-排序")
    private Integer sort;

}
