package com.diluxue.diplus.base.module.support.helpdoc.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.diluxue.diplus.base.common.domain.PageParam;

import java.time.LocalDate;

/**
 * 帮助文档 分页查询
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@PageParam.Headers(value = {"title", "helpDocCatalogName", "author", "sort", "pageViewCount", "userViewCount", "createTime"})
public class HelpDocQueryDTO extends PageParam {

    @Schema(description = "分类")
    @SerializeAsString
    private Long helpDocCatalogId;

    @Schema(description = "标题")
    private String keywords;

    @Schema(description = "创建-开始时间")
    private LocalDate createTimeBegin;

    @Schema(description = "创建-截止时间")
    private LocalDate createTimeEnd;

}
