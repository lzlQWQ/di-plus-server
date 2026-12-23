package com.diluxue.diplus.boot.module.business.partner.bank.domain.vo;

import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 往来单位银行目录展示视图对象，统一定义 {@code partnerBank} 字段权限目录。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerBank", name = "银行目录", purpose = FieldResource.Purpose.OUTPUT)
public class PartnerBankVO implements UserService.AuditRow {

    /** 主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 开户银行名称。 */
    @Schema(description = "开户银行名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户银行", editable = true, order = 1)
    private String bankName;

    /** 银行代码，按文本保留前导零。 */
    @Schema(description = "银行代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行代码", editable = true, order = 2)
    private String bankCode;

    /** 开户行行号，按文本保留前导零。 */
    @Schema(description = "开户行行号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户行行号", editable = true, order = 3)
    private String bankNumber;

    /** 创建人用户 ID。 */
    @Schema(description = "创建人")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 4)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间。 */
    @Schema(description = "创建时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 5)
    private LocalDateTime createTime;

    /** 更新人用户 ID。 */
    @Schema(description = "更新人")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 6)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间。 */
    @Schema(description = "更新时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 7)
    private LocalDateTime updateTime;
}
