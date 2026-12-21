package com.diluxue.diplus.boot.module.system.user.domain.vo;

import com.diluxue.diplus.base.common.enumeration.GenderEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 本人基础资料投影，仅返回脱敏实名信息，不返回账号安全字段。
 *
 * @author wwm
 * @date 2026-11-09
 */
@Data
public class UserProfileVO {

    /**
     * 账号主键。
     */
    @SerializeAsString
    @Schema(description = "账号主键")
    private Long id;

    /**
     * 展示昵称。
     */
    @DataChangeLogFieldLabel("昵称")
    @Schema(description = "昵称")
    private String nickname;

    /**
     * 头像地址。
     */
    @DataChangeLogFieldLabel("头像")
    @Schema(description = "头像访问地址")
    private String avatar;

    /**
     * 性别。
     *
     * @see GenderEnum
     */
    @DataChangeLogFieldLabel("性别")
    @SchemaEnum(value = GenderEnum.class, desc = "性别")
    private Integer gender;

    /**
     * 本人手机号。
     */
    @AuditField(policy = AuditFieldPolicy.MASK)
    @DataChangeLogFieldLabel("手机号")
    @Schema(description = "本人绑定手机号")
    private String phone;
    /**
     * 是否已有姓名和证件号码，仅展示已有认证结果。
     */
    @Schema(description = "是否已实名")
    private Boolean verified;

    /**
     * 脱敏后的实名姓名。
     */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Schema(description = "脱敏姓名")
    private String maskedName;

    /**
     * 脱敏后的身份证号码。
     */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Schema(description = "脱敏证件号码")
    private String maskedNumber;
}
