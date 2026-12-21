package com.diluxue.diplus.boot.module.system.user.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;

import jakarta.validation.constraints.NotBlank;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import com.diluxue.diplus.base.common.enumeration.GenderEnum;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.common.util.VerificationUtil;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import org.hibernate.validator.constraints.Length;

/**
 * 更新员工个人中心信息
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class UserUpdateCenterDTO {

    @Schema(hidden = true)
    @SerializeAsString
    private Long id;

    @Schema(description = "姓名")
    @NotNull(message = "姓名不能为空")
    @Length(max = 30, message = "姓名最多30字符")
    private String realName;

    @SchemaEnum(GenderEnum.class)
    @CheckEnum(value = GenderEnum.class, message = "性别错误")
    private Integer gender;

    @Schema(description = "手机号")
    @AuditField(policy = AuditFieldPolicy.MASK)
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = VerificationUtil.PHONE_REGEXP, message = VerificationUtil.PHONE_MESSAGE)
    private String phone;

    @Schema(description = "邮箱账号")
    @NotNull(message = "邮箱账号不能为空")
    @Pattern(regexp = VerificationUtil.EMAIL, message = "邮箱账号格式不正确")
    private String email;

    @Schema(description = "职务级别ID")
    @SerializeAsString
    private Long positionId;

    @Schema(description = "头像")
    private String avatar;

    @Schema(description = "备注")
    @Length(max = 200, message = "备注最多200字符")
    private String remark;
    /**
     * 标准化手机号，确保绑定先于格式校验。
     * 执行流程：收到原始值 -> 公共标准化 -> 保存标准值，格式错误由约束拦截。
     * @param value 原始号码，允许 null 交由必填规则处理
     */
    public void setPhone(String value) {
        // JSON 和内部 setter 调用共享同一首尾空白与大小写语义。
        this.phone = VerificationUtil.normalizePhone(value);
    }
}
