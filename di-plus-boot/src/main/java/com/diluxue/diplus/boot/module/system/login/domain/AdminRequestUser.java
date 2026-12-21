package com.diluxue.diplus.boot.module.system.login.domain;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.enumeration.GenderEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 请求员工与登录身份上下文信息。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Data
public class AdminRequestUser implements RequestUser, Serializable {

    @Schema(description = "所属部门ID")
    @SerializeAsString
    private Long departmentId;

    @Schema(description = "所属部门名称")
    private String departmentName;

    @Schema(description = "用户昵称")
    private String nickname;

    @Schema(description = "员工id")
    @SerializeAsString
    private Long id;

    @SchemaEnum(UserTypeEnum.class)
    private UserTypeEnum userType;

    @Schema(description = "登录账号")
    private String username;

    @Schema(description = "员工名称")
    private String realName;

    @Schema(description = "头像")
    private String avatar;

    @SchemaEnum(GenderEnum.class)
    private Integer gender;

    @Schema(description = "手机号码")
    private String phone;

    @Schema(description = "职务级别ID")
    @SerializeAsString
    private Long positionId;

    @Schema(description = "邮箱")
    private String email;

    @Schema(description = "是否禁用")
    private Boolean disabledFlag;

    @Schema(description = "是否为超管")
    private Boolean administratorFlag;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "请求ip")
    private String ip;

    @Schema(description = "请求user-agent")
    private String userAgent;

    @Override
    @JsonIgnore
    public Long getUserId() {
        return this.getId();
    }

    @Override
    public String getUserName() {
        return realName;
    }
}
