package com.diluxue.diplus.base.module.support.dict.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 数据字典 分页查询表单
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
@EqualsAndHashCode(callSuper = false)
@PageParam.Headers(value = {"id", "dictCode", "dictName", "remark", "disabledFlag", "updateTime"})
public class DictQueryDTO extends PageParam {

    @Schema(description = "关键字")
    private String keywords;

    @Schema(description = "禁用状态")
    private Boolean disabledFlag;

}
