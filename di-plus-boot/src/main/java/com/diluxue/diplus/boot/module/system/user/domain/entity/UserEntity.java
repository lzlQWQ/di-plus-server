package com.diluxue.diplus.boot.module.system.user.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 用户账号持久化实体。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Data
@NoArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@TableName("`user`")
public class UserEntity extends BaseEntity {

    /** 账号主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属部门主键。 */
    @SerializeAsString
    private Long departmentId;

    /** 所属部门名称，联表展示字段不落库。 */
    @TableField(exist = false)
    private String departmentName;

    /** 用户展示昵称。 */
    private String nickname;

    /** 当前手机号唯一占用值，逻辑删除时置空。 */
    private String activePhone;

    /** 当前用户名唯一占用值，逻辑删除时置空。 */
    private String activeUsername;

    /** 密码加盐唯一标识。 */
    private String userUid;

    /** 登录账号。 */
    private String username;

    /** 加密后的登录密码。 */
    private String password;

    /** 员工姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String realName;

    /** 头像存储键。 */
    private String avatar;

    /** 性别编码。 */
    private Integer gender;

    /** 手机号码。 */
    private String phone;

    /** 电子邮箱。 */
    private String email;

    /** 职务级别主键。 */
    @SerializeAsString
    private Long positionId;

    /** 是否为超级管理员标识。 */
    private Boolean administratorFlag;

    /** 是否禁用标识。 */
    private Boolean disabledFlag;

    /** 逻辑删除标识，0 表示未删除，1 表示已删除。 */
    private Integer deleted;

    /** 账号备注。 */
    private String remark;
}
