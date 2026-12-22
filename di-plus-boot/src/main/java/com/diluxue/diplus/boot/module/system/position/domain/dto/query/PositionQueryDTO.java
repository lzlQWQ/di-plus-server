package com.diluxue.diplus.boot.module.system.position.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 职务表 分页查询表单
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
@PageParam.Headers(value = {"positionName", "positionLevel", "sort", "remark", "createTime"})
public class PositionQueryDTO extends PageParam{

    @Schema(description = "关键字查询")
    private String keywords;

    @Schema(hidden = true)
    private Integer deleted;
}