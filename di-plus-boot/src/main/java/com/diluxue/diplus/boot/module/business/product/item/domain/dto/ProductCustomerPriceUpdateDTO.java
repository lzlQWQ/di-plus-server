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
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 客户授权价及等级价修改，按所属规格及客户复核权限。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "productCustomerPrice", purpose = FieldResource.Purpose.UPDATE)
public class ProductCustomerPriceUpdateDTO {

    /** 定价记录。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    @Positive
    private Long id;

    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;

    /** 沿用销售明细 PO 权限，限定客户价适用范围。 */
    @Size(max = 100, groups = FieldAccess.Update.class)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "salesOrder")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String po;

    /** 单价（元）。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull(groups = FieldAccess.Update.class)
    @PositiveOrZero(groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 4, groups = FieldAccess.Update.class)
    private BigDecimal price;

    /** 生效日期。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveFrom;

    /** 截止日期（含）。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveTo;

    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;

    /** 同一价格类别批量改价，禁止更换客户、规格、PO 或有效期间。 */
    @Data
    @Schema(name = "ProductCustomerPriceBatch")
    public static class Batch {
        /** 逐行指定原记录、原版本和新单价，禁止重复指定。 */
        @NotNull
        @Size(min = 1, max = 100)
        @Valid
        private List<@NotNull Change> targets;
    }

    /** 单条批改沿用审撤身份，仅额外允许传金额。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @Schema(name = "ProductCustomerPriceChange")
    public static class Change extends Approval {
        /** 新销售单价，零元有效。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @NotNull
        @PositiveOrZero
        @Digits(integer = 14, fraction = 4)
        private BigDecimal price;
    }

    /** 审核和撤审均只接收目标及版本，不接受状态和金额。 */
    @Data
    @Schema(name = "ProductCustomerPriceApproval")
    public static class Approval {

        /** 定价记录。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long id;

        /** 乐观锁版本。 */
        @NotNull
        @PositiveOrZero
        private Integer version;
    }
}
