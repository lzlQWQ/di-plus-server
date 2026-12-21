package com.diluxue.diplus.base.module.support.dict.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

import lombok.Data;

/**
 * 数据字典 列表VO
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
public class DictVO {

    @Schema(description = "字典id")
    @SerializeAsString
    private Long id;

    @Schema(description = "字典名字")
    private String dictName;

    @Schema(description = "字典编码")
    private String dictCode;

    @Schema(description = "字典备注")
    private String remark;

    @Schema(description = "禁用状态")
    private Boolean disabledFlag;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

}
