package com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 校验本地主扩展双版本与来源版本后更新。可选基础字段缺省保留，传空串清除。
 *
 * @author DiPlus
 * @since 2026/12/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@FieldResource(value = "partnerSupplier", purpose = FieldResource.Purpose.UPDATE)
public class PartnerSupplierExternalUpdateDTO extends PartnerSupplierExternalAddDTO {
    /** 供应商档案主键 ID。 */
    @Schema(description = "供应商档案主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "供应商 ID 不能为空")
    @Positive(message = "供应商 ID 必须为正数")
    private Long id;

    /** 主表乐观锁版本号。 */
    @Schema(description = "主表乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "主表版本号不能为空")
    @PositiveOrZero(message = "主表版本号不能小于 0")
    private Integer version;

    /** 供应商扩展表乐观锁版本号。 */
    @Schema(description = "扩展表乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "扩展表版本号不能为空")
    @PositiveOrZero(message = "扩展表版本号不能小于 0")
    private Integer extensionVersion;
}
