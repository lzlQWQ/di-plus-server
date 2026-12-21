package com.diluxue.diplus.boot.module.system.login.domain.dto;

import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.constant.LoginDeviceEnum;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

/**
 * 员工登录
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class LoginDTO {

    /** 图形验证码，开发和测试环境允许省略，预发和生产环境由登录服务校验必填及有效性。 */
    @Schema(description = "图形验证码（预发和生产环境必填）")
    private String captchaCode;

    /** 图形验证码标识，开发和测试环境允许省略，预发和生产环境由登录服务校验。 */
    @Schema(description = "验证码uuid标识（预发和生产环境必填）")
    private String captchaUuid;

    @Schema(description = "登录账号")
    @NotBlank(message = "登录账号不能为空")
    @Length(max = 30, message = "登录账号最多30字符")
    private String username;

    @Schema(description = "密码")
    @NotBlank(message = "密码不能为空")
    private String password;

    @SchemaEnum(desc = "登录终端", value = LoginDeviceEnum.class)
    @CheckEnum(value = LoginDeviceEnum.class, required = true, message = "此终端不允许登录")
    private Integer loginDevice;

    @Schema(description = "邮箱验证码")
    private String emailCode;
}
