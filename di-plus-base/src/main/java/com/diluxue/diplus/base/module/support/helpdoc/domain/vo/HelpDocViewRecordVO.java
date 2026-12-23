package com.diluxue.diplus.base.module.support.helpdoc.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 帮助文档 - 浏览记录 VO
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class HelpDocViewRecordVO {

    @Schema(description = "浏览记录ID")
    @SerializeAsString
    private Long id;

    @Schema(description = "员工ID")
    @SerializeAsString
    @JsonIgnore
    private Long userId;

    @Schema(description = "姓名")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String userName;

    @Schema(description = "查看次数")
    private Integer pageViewCount;

    @Schema(description = "首次ip")
    private String firstIp;

    @Schema(description = "首次用户设备等标识")
    private String firstUserAgent;

    @Schema(description = "首次查看时间")
    private LocalDateTime createTime;

    @Schema(description = "最后一次 ip")
    private String lastIp;

    @Schema(description = "最后一次 用户设备等标识")
    private String lastUserAgent;

    @Schema(description = "最后一次查看时间")
    private LocalDateTime updateTime;
}
