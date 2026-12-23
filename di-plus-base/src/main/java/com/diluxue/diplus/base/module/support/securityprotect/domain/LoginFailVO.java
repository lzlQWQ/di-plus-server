package com.diluxue.diplus.base.module.support.securityprotect.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 登录失败 列表VO
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
public class LoginFailVO {

    @SerializeAsString

    private Long id;


    @Schema(description = "用户id")
    @SerializeAsString
    @JsonIgnore
    private Long userId;

    @Schema(description = "用户类型")
    private Integer userType;

    @Schema(description = "登录名")
    private String username;

    @Schema(description = "连续登录失败次数")
    private Integer loginFailCount;

    @Schema(description = "锁定状态:1锁定，0未锁定")
    private Integer lockFlag;

    @Schema(description = "连续登录失败锁定开始时间")
    private LocalDateTime loginLockBeginTime;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

}
