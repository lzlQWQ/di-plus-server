package com.diluxue.diplus.boot.module.system.user.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 仅携带员工标识的更新请求。
 *
 * @author lzl
 * @since 2026/08/30
 */
@Data
public class UserIdDTO {

    /** 员工标识，用于状态切换或密码重置目标。 */
    @SerializeAsString
    @Schema(description = "员工id")
    @NotNull(message = "员工id不能为空")
    private Long id;
}
