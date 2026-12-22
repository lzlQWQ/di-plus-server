package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductImageTypeEnum;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 款号图片整组保存时的行数据。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
public class ProductItemImageUpdateDTO {

    /** 主键 ID。 */
    @Positive
    @SerializeAsString
    private Long id;

    /** 图片文件 ID。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    @SerializeAsString
    private Long fileId;

    /** 图片用途，见 {@link ProductImageTypeEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @CheckEnum(value = ProductImageTypeEnum.class, message = "类型不合法")
    private Integer imageType;

    /** 排序号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    private Integer sortOrder;

    /** 乐观锁版本号。 */
    @PositiveOrZero
    private Integer version;
}
