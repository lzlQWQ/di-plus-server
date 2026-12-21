package com.diluxue.diplus.boot.module.system.user.domain.dto;

import com.diluxue.diplus.base.common.enumeration.GenderEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.common.util.VerificationUtil;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;

import java.util.List;

/**
 * 更新管理端员工请求对象。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Data
public class UserUpdateDTO {

    public static final int MAX_NAME_LENGTH = 30;
    public static final int MAX_REMARK_LENGTH = 200;

    @Schema(description = "员工id")
    @NotNull(message = "员工id不能为空")
    @SerializeAsString
    private Long id;

    @Schema(description = "所属部门ID")
    @NotNull(message = "所属部门不能为空")
    @SerializeAsString
    private Long departmentId;

    @Schema(description = "姓名")
    @NotBlank(message = "姓名不能为空")
    @Size(max = MAX_NAME_LENGTH, message = "姓名最多30字符")
    private String realName;

    @Schema(description = "登录账号")
    @NotBlank(message = "登录账号不能为空")
    @Size(max = MAX_NAME_LENGTH, message = "登录账号最多30字符")
    private String username;

    @SchemaEnum(GenderEnum.class)
    @CheckEnum(value = GenderEnum.class, message = "性别错误")
    private Integer gender;

    @Schema(description = "是否禁用")
    @NotNull(message = "是否被禁用不能为空")
    private Boolean disabledFlag;

    @Schema(description = "手机号")
    @AuditField(policy = AuditFieldPolicy.MASK)
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = VerificationUtil.PHONE_REGEXP, message = VerificationUtil.PHONE_MESSAGE)
    private String phone;

    @Schema(description = "邮箱账号")
    @Pattern(regexp = VerificationUtil.EMAIL, message = "邮箱账号格式不正确")
    private String email;

    @Schema(description = "职务级别ID")
    @SerializeAsString
    private Long positionId;

    @Schema(description = "角色列表")
    @SerializeElementsAsString
    private List<Long> roleIdList;

    @Schema(description = "备注")
    @Size(max = MAX_REMARK_LENGTH, message = "备注最多200字符")
    private String remark;

    public void setPhone(String value) {
        this.phone = VerificationUtil.normalizePhone(value);
    }

    public void setEmail(String value) {
        this.email = StringUtils.isBlank(value) ? null : value.trim();
    }
}
