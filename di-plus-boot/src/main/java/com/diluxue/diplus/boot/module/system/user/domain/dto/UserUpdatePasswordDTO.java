package com.diluxue.diplus.boot.module.system.user.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 修改密码所需参数
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class UserUpdatePasswordDTO {

    @Schema(hidden = true)
    @SerializeAsString
    private Long id;

    @Schema(description = "原密码")
    @NotBlank(message = "原密码不能为空哦")
    private String oldPassword;

    @Schema(description = "新密码")
    @NotBlank(message = "新密码不能为空哦")
    private String newPassword;
}
