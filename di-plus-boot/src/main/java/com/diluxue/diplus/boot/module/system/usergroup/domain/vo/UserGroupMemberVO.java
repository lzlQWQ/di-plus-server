package com.diluxue.diplus.boot.module.system.usergroup.domain.vo;

import com.diluxue.diplus.base.common.enumeration.EnableStatusEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 系统用户分组成员展示视图对象，员工姓名、昵称、手机号和状态与用户管理共用字段查看权限。
 *
 * @author lzl
 * @since 2026/12/09
 */
@Data
@Schema(description = "系统用户分组成员展示视图")
@FieldResource(value = "systemUser", purpose = FieldResource.Purpose.OUTPUT)
public class UserGroupMemberVO {

    /**
     * 分组成员关系主键。
     */
    @Schema(description = "成员关系主键")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /**
     * 所属用户分组主键。
     */
    @Schema(description = "所属用户分组主键")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long userGroupId;

    /**
     * 顾客账号主键。
     */
    @Schema(description = "顾客账号主键")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long userId;

    /**
     * 顾客用户昵称。
     */
    @Schema(description = "用户昵称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nickname")
    private String nickName;

    /**
     * 脱敏后的顾客真实姓名。
     */
    @Schema(description = "真实姓名（脱敏）")
    @AuditField(policy = AuditFieldPolicy.MASK)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "realName")
    private String actualName;

    /**
     * 脱敏后的顾客手机号码。
     */
    @Schema(description = "手机号（脱敏）")
    @AuditField(policy = AuditFieldPolicy.MASK)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "phone")
    private String phone;

    /**
     * 顾客账号当前启用状态：1 启用，0 停用或已删除。
     *
     * @see EnableStatusEnum
     */
    @Schema(description = "账号启用状态：0 停用，1 启用")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private Integer status;

    /**
     * 成员加入分组时间，属于成员关系属性，不作员工资料授权控制。
     */
    @Schema(description = "加入分组时间")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDateTime createTime;
}
