package com.diluxue.diplus.base.module.support.helpdoc.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 帮助文档 关联项目
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class HelpDocRelationVO {

    @Schema(description = "关联名称")
    private String relationName;

    @Schema(description = "关联id")
    @SerializeAsString
    private Long relationId;
}
