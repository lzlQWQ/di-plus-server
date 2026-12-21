package com.diluxue.diplus.boot.module.system.role.domain.dto.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.diluxue.diplus.base.common.domain.PageParam;

/**
 * 角色 查询
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class RoleQueryDTO extends PageParam {

    @Schema(description = "角色名称")
    private String roleName;

    @Schema(description = "角色id")
    private String roleId;
}
