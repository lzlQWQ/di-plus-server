package com.diluxue.diplus.boot.module.system.role.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 员工与角色关联及归属摘要视图对象。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class UserRoleVO {

    @Schema(description = "角色ID")
    @SerializeAsString
    private Long roleId;

    @Schema(description = "员工用户ID")
    @SerializeAsString
    private Long userId;

    @Schema(description = "角色名称")
    private String roleName;

    @Schema(description = "所属部门ID")
    @SerializeAsString
    private Long departmentId;

    @Schema(description = "所属部门名称")
    private String departmentName;
}
