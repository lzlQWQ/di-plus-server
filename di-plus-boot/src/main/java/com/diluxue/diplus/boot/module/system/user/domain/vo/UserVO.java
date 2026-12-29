package com.diluxue.diplus.boot.module.system.user.domain.vo;

import com.diluxue.diplus.base.common.enumeration.GenderEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端用户详情展示视图对象，并作为 {@code systemUser} 15 项业务字段的权威定义来源。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Data
@FieldResource(value = "systemUser", name = "用户管理", purpose = FieldResource.Purpose.OUTPUT)
public class UserVO {

    /** 员工主键标识，仅用于定位与关联，不纳入字段授权。 */
    @Schema(description = "主键id")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 员工所属部门主键。 */
    @Schema(description = "所属部门ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属部门", editable = true, order = 3)
    private Long departmentId;

    /** 员工所属部门名称，与所属部门主键共用同一字段权限。 */
    @Schema(description = "所属部门名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "departmentId")
    private String departmentName;

    /** 员工登录账号。 */
    @Schema(description = "登录账号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "登录账号", editable = true, order = 4)
    private String username;

    /** 登录账号是否由开放平台维护，随登录账号查看权返回。 */
    @Schema(description = "登录账号由开放平台维护")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "username")
    private Boolean usernameManaged;

    /** 员工用户昵称，仅可授予查看权限。 */
    @Schema(description = "用户昵称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "昵称", editable = false, order = 11)
    private String nickname;

    /** 员工头像地址，仅可授予查看权限。 */
    @Schema(description = "头像")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "头像", editable = false, order = 12)
    private String avatar;

    /**
     * 员工性别编码。
     *
     * @see GenderEnum
     */
    @SchemaEnum(GenderEnum.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "性别", editable = true, order = 6)
    private Integer gender;

    /** 员工真实姓名。 */
    @Schema(description = "真实姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "姓名", editable = true, order = 1)
    private String realName;

    /** 姓名是否由开放平台维护，随姓名查看权返回。 */
    @Schema(description = "姓名由开放平台维护")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "realName")
    private Boolean realNameManaged;

    /** 员工手机号码。 */
    @Schema(description = "手机号码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "手机号", editable = true, order = 2)
    private String phone;

    /** 员工账号是否禁用状态。 */
    @Schema(description = "是否被禁用")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = true, order = 7)
    private Boolean disabledFlag;

    /** 是否超级管理员标识，仅可授予查看权限。 */
    @Schema(description = "是否超级管理员")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超级管理员标识", editable = false, order = 13)
    private Boolean administratorFlag;

    /** 员工账号创建时间，仅可授予查看权限。 */
    @Schema(description = "创建时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 14)
    private LocalDateTime createTime;

    /** 员工账号主表更新时间，仅可授予查看权限。 */
    @Schema(description = "更新时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 15)
    private LocalDateTime updateTime;

    /** 员工资料备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
    private String remark;

    /** 员工已分配的角色主键集合。 */
    @Schema(description = "角色列表")
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "角色", editable = true, order = 9)
    private List<Long> roleIdList;

    /** 员工已分配的角色名称集合，与角色主键集合共用同一字段权限。 */
    @Schema(description = "角色名称列表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "roleIdList")
    private List<String> roleNameList;

    /** 员工职务主键。 */
    @Schema(description = "职务ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "职务", editable = true, order = 8)
    private Long positionId;

    /** 员工职务名称，与职务主键共用同一字段权限。 */
    @Schema(description = "职务名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "positionId")
    private String positionName;

    /** 员工电子邮箱地址。 */
    @Schema(description = "邮箱")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "邮箱", editable = true, order = 5)
    private String email;
}
