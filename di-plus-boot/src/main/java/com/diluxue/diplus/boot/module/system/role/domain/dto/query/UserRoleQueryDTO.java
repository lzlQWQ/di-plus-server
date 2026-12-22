package com.diluxue.diplus.boot.module.system.role.domain.dto.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.diluxue.diplus.base.common.domain.PageParam;

/**
 * 角色的员工查询
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@PageParam.Headers(resource = "systemUser", value = {"realName", "phone", "username", "departmentName:departmentId", "disabledFlag"})
public class UserRoleQueryDTO extends PageParam {

    @Schema(description = "关键字")
    private String keywords;

    @Schema(description = "角色id")
    private String roleId;
}
