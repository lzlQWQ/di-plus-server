package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.Data;

/**
 * 价格管理局部修改，仅合并实际提交的字段。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "productPrice", purpose = FieldResource.Purpose.UPDATE)
public class ProductPriceUpdateDTO {

    /** 规格主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    @Positive
    private Long id;

    /** 规格版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;

    /** 款号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    @Positive
    private Long itemId;

    /** 吊牌价。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero(groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 4, groups = FieldAccess.Update.class)
    private BigDecimal tagPrice;

    /** 出货价。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero(groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 4, groups = FieldAccess.Update.class)
    private BigDecimal outPrice;

    /** 成本价。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero(groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 4, groups = FieldAccess.Update.class)
    private BigDecimal costPrice;

    /** 生效日期。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveFrom;

    /** 失效日期（含）。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveTo;

    /** 同一款号下统一调价，仅替换非空金额，不支持批量清空和改日期。 */
    @Data
    @Schema(name = "ProductPriceBatch")
    public static class Batch {
        /** 审计和锁定按同一个款号执行。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long itemId;

        /** 复用审价的规格身份，不允许逐行夹带金额。 */
        @NotNull
        @Size(min = 1, max = 100)
        @Valid
        private List<@NotNull Approval> targets;

        /** 统一吊牌价。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @PositiveOrZero
        @Digits(integer = 14, fraction = 4)
        private BigDecimal tagPrice;

        /** 统一出货价。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @PositiveOrZero
        @Digits(integer = 14, fraction = 4)
        private BigDecimal outPrice;

        /** 统一成本价。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @PositiveOrZero
        @Digits(integer = 14, fraction = 4)
        private BigDecimal costPrice;
    }

    /** 审价动作不接收客户端金额或目标状态。 */
    @Data
    @Schema(name = "ProductPriceApproval")
    public static class Approval {
        /** 规格主键。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long id;

        /** 规格版本。 */
        @NotNull
        @PositiveOrZero
        private Integer version;

        /** 款号。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long itemId;
    }
}
