package com.diluxue.diplus.boot.module.system.role.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 角色
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class RoleVO {

    @Schema(description = "角色ID")
    @SerializeAsString
    private Long id;

    @Schema(description = "角色名称")
    private String roleName;

    @Schema(description = "角色编码")
    private String roleCode;

    @Schema(description = "角色备注")
    private String remark;
}
