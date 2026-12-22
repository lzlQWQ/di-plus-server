package com.diluxue.diplus.boot.module.system.role.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 员工角色选项视图对象；继承的角色定义属性按普通候选输出，仅已选标记受 {@code systemUser.roleIdList} 控制。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@EqualsAndHashCode(callSuper = true)
@FieldResource(
        value = "systemUser",
        purpose = FieldResource.Purpose.OUTPUT,
        plain = {"id", "roleName", "roleCode", "remark"}
)
public class RoleSelectedVO extends RoleVO {

    /** 目标员工是否已拥有该角色，受员工角色字段查看权限控制。 */
    @Schema(description = "是否已选中")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "roleIdList")
    private Boolean selected;
}
