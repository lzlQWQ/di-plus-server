package com.diluxue.diplus.boot.module.system.user.domain.vo;

import com.diluxue.diplus.base.common.enumeration.GenderEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端用户详情展示视图对象。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Data
public class UserVO {

    @Schema(description = "主键id")
    @SerializeAsString
    private Long id;

    @Schema(description = "所属部门ID")
    @SerializeAsString
    private Long departmentId;

    @Schema(description = "所属部门名称")
    private String departmentName;

    @Schema(description = "登录账号")
    private String username;

    @Schema(description = "用户昵称")
    private String nickname;

    @Schema(description = "头像")
    private String avatar;

    @SchemaEnum(GenderEnum.class)
    private Integer gender;

    @Schema(description = "真实姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String realName;

    @Schema(description = "手机号码")
    private String phone;

    @Schema(description = "是否被禁用")
    private Boolean disabledFlag;

    @Schema(description = "是否超级管理员")
    private Boolean administratorFlag;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "角色列表")
    @SerializeElementsAsString
    private List<Long> roleIdList;

    @Schema(description = "角色名称列表")
    private List<String> roleNameList;

    @Schema(description = "职务ID")
    @SerializeAsString
    private Long positionId;

    @Schema(description = "职务名称")
    private String positionName;

    @Schema(description = "邮箱")
    private String email;
}
