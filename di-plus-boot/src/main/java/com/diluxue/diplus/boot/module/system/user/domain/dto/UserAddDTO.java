package com.diluxue.diplus.boot.module.system.user.domain.dto;

import com.diluxue.diplus.base.common.enumeration.GenderEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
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
 * 新增管理端员工请求对象，声明新增支持的 10 项可写业务字段及 5 项必填填写权限。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Data
@FieldResource(value = "systemUser", purpose = FieldResource.Purpose.CREATE)
public class UserAddDTO {

    /** 姓名与登录账号最大字符长度上限。 */
    public static final int MAX_NAME_LENGTH = 30;

    /** 备注最大字符长度上限。 */
    public static final int MAX_REMARK_LENGTH = 200;

    /** 所属部门主键，新增必填且需具备修改权。 */
    @Schema(description = "所属部门ID")
    @NotNull(message = "所属部门不能为空")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    private Long departmentId;

    /** 员工姓名，新增必填且需具备修改权。 */
    @Schema(description = "姓名")
    @NotBlank(message = "姓名不能为空")
    @Size(max = MAX_NAME_LENGTH, message = "姓名最多30字符")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    private String realName;

    /** 登录账号，新增必填且需具备修改权。 */
    @Schema(description = "登录账号")
    @NotBlank(message = "登录账号不能为空")
    @Size(max = MAX_NAME_LENGTH, message = "登录账号最多30字符")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    private String username;

    /**
     * 性别编码，省略或无权填写时由数据库默认取未知。
     *
     * @see GenderEnum
     */
    @SchemaEnum(GenderEnum.class)
    @CheckEnum(value = GenderEnum.class, message = "性别错误")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer gender;

    /** 启用/禁用状态，新增必填且需具备修改权。 */
    @Schema(description = "是否禁用")
    @NotNull(message = "是否被禁用不能为空")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    private Boolean disabledFlag;

    /** 手机号码，新增必填且需具备修改权。 */
    @Schema(description = "手机号")
    @AuditField(policy = AuditFieldPolicy.MASK)
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = VerificationUtil.PHONE_REGEXP, message = VerificationUtil.PHONE_MESSAGE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    private String phone;

    /** 邮箱账号，可选填写。 */
    @Schema(description = "邮箱账号")
    @Pattern(regexp = VerificationUtil.EMAIL, message = "邮箱账号格式不正确")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String email;

    /** 职务主键，可选填写。 */
    @Schema(description = "职务级别ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Long positionId;

    /** 初始角色主键列表，可选填写。 */
    @Schema(description = "角色列表")
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<Long> roleIdList;

    /** 备注信息，可选填写。 */
    @Schema(description = "备注")
    @Size(max = MAX_REMARK_LENGTH, message = "备注最多200字符")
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
