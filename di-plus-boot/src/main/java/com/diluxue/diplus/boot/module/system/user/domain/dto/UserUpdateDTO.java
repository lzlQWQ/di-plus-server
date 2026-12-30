package com.diluxue.diplus.boot.module.system.user.domain.dto;

import com.diluxue.diplus.base.common.enumeration.GenderEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.json.deserializer.LongJsonDeserializer;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.common.util.VerificationUtil;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;

import java.util.List;

/**
 * 单个员工修改使用同一主键做防连点和事务内定位。仅主键保留在默认校验组，其余 10 项业务字段约束移入更新校验组。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Data
@FieldResource(value = "systemUser", purpose = FieldResource.Purpose.UPDATE)
public class UserUpdateDTO implements RepeatSubmit.SingleRecord {

    /** 姓名与登录账号最大字符长度上限。 */
    public static final int MAX_NAME_LENGTH = 30;

    /** 备注最大字符长度上限。 */
    public static final int MAX_REMARK_LENGTH = 200;

    /** 仅接受数字或字符串形式的正整数主键，防止小数截断后定位到错误员工。 */
    @Schema(description = "员工id")
    @JsonDeserialize(using = LongJsonDeserializer.class)
    @NotNull(message = "员工标识不能为空且必须是正整数")
    @Positive(message = "员工标识必须是正整数")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 所属部门主键，提交时不可清空。 */
    @Schema(description = "所属部门ID")
    @NotNull(message = "所属部门不能为空", groups = FieldAccess.Update.class)
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Long departmentId;

    /** 员工姓名，提交时不可清空且不超过 30 字符。 */
    @Schema(description = "姓名")
    @NotBlank(message = "姓名不能为空", groups = FieldAccess.Update.class)
    @Size(max = MAX_NAME_LENGTH, message = "姓名最多30字符", groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String realName;

    /** 登录账号，提交时不可清空且不超过 30 字符。 */
    @Schema(description = "登录账号")
    @NotBlank(message = "登录账号不能为空", groups = FieldAccess.Update.class)
    @Size(max = MAX_NAME_LENGTH, message = "登录账号最多30字符", groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String username;

    /**
     * 性别编码，提交时明确禁止清空为 null，且须符合性别枚举取值。
     *
     * @see GenderEnum
     */
    @SchemaEnum(GenderEnum.class)
    @NotNull(message = "性别不能为空", groups = FieldAccess.Update.class)
    @CheckEnum(value = GenderEnum.class, message = "性别错误", groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer gender;

    /** 启用/禁用状态，提交时不可清空。 */
    @Schema(description = "是否禁用")
    @NotNull(message = "是否被禁用不能为空", groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean disabledFlag;

    /** 手机号码，提交时不可清空并须符合 11 位手机号规则。 */
    @Schema(description = "手机号")
    @AuditField(policy = AuditFieldPolicy.MASK)
    @NotBlank(message = "手机号不能为空", groups = FieldAccess.Update.class)
    @Pattern(regexp = VerificationUtil.PHONE_REGEXP, message = VerificationUtil.PHONE_MESSAGE, groups = FieldAccess.Update.class)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String phone;

    /** 邮箱账号，允许主动清空为 null，非空时校验邮箱格式。 */
    @Schema(description = "邮箱账号")
    @Pattern(regexp = VerificationUtil.EMAIL, message = "邮箱账号格式不正确", groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String email;

    /** 职务主键，允许主动清空为 null。 */
    @Schema(description = "职务级别ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Long positionId;

    /** 角色主键列表，未提交或传 null 不改角色，显式空列表清空全部角色。 */
    @Schema(description = "角色列表")
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<Long> roleIdList;

    /** 备注信息，允许主动清空为 null，非空时不超过 200 字符。 */
    @Schema(description = "备注")
    @Size(max = MAX_REMARK_LENGTH, message = "备注最多200字符", groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;

    public void setPhone(String value) {
        this.phone = VerificationUtil.normalizePhone(value);
    }

    public void setEmail(String value) {
        this.email = StringUtils.isBlank(value) ? null : value.trim();
    }
}
