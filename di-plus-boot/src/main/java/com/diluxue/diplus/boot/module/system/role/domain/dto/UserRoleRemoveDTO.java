package com.diluxue.diplus.boot.module.system.role.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 移除单个角色成员请求参数。
 *
 * @author lzl
 * @since 2026/08/30
 */
@Data
public class UserRoleRemoveDTO {

    /** 角色标识，用于限定成员关系。 */
    @SerializeAsString
    @Schema(description = "角色id")
    @NotNull(message = "角色id不能为空")
    private Long roleId;

    /** 员工标识，用于指定待移除成员。 */
    @SerializeAsString
    @Schema(description = "员工id")
    @NotNull(message = "员工id不能为空")
    private Long userId;
}
