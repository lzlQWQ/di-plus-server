package com.diluxue.diplus.boot.module.business.partner.bank.domain.dto;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 往来单位银行目录新增请求参数。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerBank", purpose = FieldResource.Purpose.CREATE)
public class PartnerBankAddDTO {

    /** 开户银行名称，必填且最多 160 个字符。 */
    @Schema(description = "开户银行名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "开户银行名称不能为空")
    @Size(max = 160, message = "开户银行名称最多 160 个字符")
    private String bankName;

    /** 银行代码，选填，按原样文本保留前导零。 */
    @Schema(description = "银行代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "银行代码最多 50 个字符")
    private String bankCode;

    /** 开户行行号，选填，按原样文本保留前导零。 */
    @Schema(description = "开户行行号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "开户行行号最多 50 个字符")
    private String bankNumber;
}
