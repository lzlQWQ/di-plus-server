package com.diluxue.diplus.base.module.support.securityprotect.domain.dto.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.diluxue.diplus.base.common.domain.PageParam;

import java.time.LocalDate;

/**
 * 登录失败 分页查询表单
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
@PageParam.Headers(value = {"username", "userType", "loginFailCount", "lockFlag", "loginLockBeginTime", "createTime", "updateTime"})
public class LoginFailQueryDTO extends PageParam {

    @Schema(description = "登录名")
    private String username;

    @Schema(description = "锁定状态")
    private Boolean lockFlag;

    @Schema(description = "登录失败锁定时间")
    private LocalDate loginLockBeginTimeBegin;

    @Schema(description = "登录失败锁定时间")
    private LocalDate loginLockBeginTimeEnd;

}