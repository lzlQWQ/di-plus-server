package com.diluxue.diplus.boot.module.system.position.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 职务表 列表VO
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
public class PositionVO {


    @Schema(description = "职务ID")
    @SerializeAsString
    private Long id;

    @Schema(description = "职务名称")
    private String positionName;

    @Schema(description = "职级")
    private String positionLevel;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

}
