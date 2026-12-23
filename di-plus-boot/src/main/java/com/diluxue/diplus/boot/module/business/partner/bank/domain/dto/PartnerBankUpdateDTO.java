package com.diluxue.diplus.boot.module.business.partner.bank.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 往来单位银行目录删除定位请求参数，仅接收目标主键与乐观锁版本号。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerBank", purpose = FieldResource.Purpose.UPDATE)
public class PartnerBankUpdateDTO {

    /** 银行目录主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "银行目录主键 ID 不能为空")
    @Positive(message = "银行目录主键 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "乐观锁版本号不能为空")
    @PositiveOrZero(message = "乐观锁版本号不能小于零")
    private Integer version;
}
