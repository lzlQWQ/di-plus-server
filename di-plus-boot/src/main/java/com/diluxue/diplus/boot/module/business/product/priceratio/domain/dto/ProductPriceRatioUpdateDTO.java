package com.diluxue.diplus.boot.module.business.product.priceratio.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import jakarta.validation.constraints.*;

/**
 * 价格系数增量编辑。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "productPriceRatio", purpose = FieldResource.Purpose.UPDATE)
public class ProductPriceRatioUpdateDTO {

    /** 参数主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @Positive
    private Long id;

    /** 操作前版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;

    /** 系数编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 32, groups = FieldAccess.Update.class)
    private String code;

    /** 环节。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 20, groups = FieldAccess.Update.class)
    private String link;

    /** 通知类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, groups = FieldAccess.Update.class)
    private String noticeType;

    /** 订单类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, groups = FieldAccess.Update.class)
    private String orderType;

    /** 派工类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 50, groups = FieldAccess.Update.class)
    private String dispatchType;

    /** 适用车间仓库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive
    private Long warehouseId;

    /** 款号分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive
    private Long categoryId;

    /** 价格系数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 4)
    private BigDecimal multiple;

    /** 数量下限（不含）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @PositiveOrZero
    @Digits(integer = 10, fraction = 6)
    private BigDecimal minQty;

    /** 数量上限（含）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive
    @Digits(integer = 10, fraction = 6)
    private BigDecimal maxQty;

    /** 生效日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private LocalDate effectiveDate;

    /** 特殊类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @Min(0)
    @Max(3)
    private Integer specialType;

    /** 按发布版本提交的动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 独立状态操作仅接受主键和操作前版本。 */
    @Data
    public static class Action {
        /** 参数主键。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long id;

        /** 操作前版本。 */
        @NotNull
        @PositiveOrZero
        private Integer version;
    }
}
