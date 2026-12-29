package com.diluxue.diplus.boot.module.business.sales.packaging.domain.dto;

import com.diluxue.diplus.boot.module.business.sales.packaging.constant.PackMethodEnum;
import com.diluxue.diplus.boot.module.business.sales.packaging.constant.BoxTypeEnum;
import com.diluxue.diplus.boot.module.business.sales.packaging.constant.BoxUnitEnum;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

/**
 * 客户包装方案修改输入。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "salesPackaging", purpose = FieldResource.Purpose.UPDATE)
public class PackagingUpdateDTO {
    /** 定位原记录。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull @Positive
    private Long id;
    /** 原方案版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull @PositiveOrZero
    private Integer version;
    /** 提交的包装物整组。省略时保留旧行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200)
    private List<@NotNull @Valid Line> lines;
    /** 只允许提交原材料、用量和备注，价格由服务端读取。 */
    @Data
    public static class Line implements DetailColumn {
        /** 已有行必须发送归属键。 */
        @SerializeAsString @Positive
        private Long id;
        /** 仅新行可指定，修改既有行时不能替换来源。 */
        @SerializeAsString @Positive
        private Long materialId;
        /** 单箱用量，零表示暂不消耗。 */
        @PositiveOrZero @Digits(integer = 12, fraction = 6)
        private BigDecimal usageQty;
        /** 空串表示明确清空。 */
        @Size(max = 500)
        private String lineRemark;
        /** 独立行设计值。 */
        private Map<String, List<String>> rowExtensions;
    }

    /** 方案名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查方案名称", groups = FieldAccess.Update.class)
    @Size(max = 100, message = "请检查方案名称", groups = FieldAccess.Update.class)
    private String name;
    /** 客户。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查客户", groups = FieldAccess.Update.class)
    private Long customerId;
    /** 箱材供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查箱材供应商", groups = FieldAccess.Update.class)
    private Long supplierId;
    /** 包装方式，见 {@link PackMethodEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查包装方式", groups = FieldAccess.Update.class)
    @CheckEnum(value = PackMethodEnum.class, message = "请检查包装方式", groups = FieldAccess.Update.class)
    private Integer packMethod;
    /** 起始件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查起始件数", groups = FieldAccess.Update.class)
    @PositiveOrZero(message = "请检查起始件数", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 4, message = "请检查起始件数", groups = FieldAccess.Update.class)
    private BigDecimal qtyStart;
    /** 截止件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查截止件数", groups = FieldAccess.Update.class)
    @Positive(message = "请检查截止件数", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 4, message = "请检查截止件数", groups = FieldAccess.Update.class)
    private BigDecimal qtyEnd;
    /** 短装率百分比。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查短装率百分比", groups = FieldAccess.Update.class)
    @PositiveOrZero(message = "请检查短装率百分比", groups = FieldAccess.Update.class)
    @DecimalMax(value = "100", message = "请检查短装率百分比", groups = FieldAccess.Update.class)
    @Digits(integer = 3, fraction = 4, message = "请检查短装率百分比", groups = FieldAccess.Update.class)
    private BigDecimal lowLimit;
    /** 溢装率百分比。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查溢装率百分比", groups = FieldAccess.Update.class)
    @PositiveOrZero(message = "请检查溢装率百分比", groups = FieldAccess.Update.class)
    @DecimalMax(value = "100", message = "请检查溢装率百分比", groups = FieldAccess.Update.class)
    @Digits(integer = 3, fraction = 4, message = "请检查溢装率百分比", groups = FieldAccess.Update.class)
    private BigDecimal upLimit;
    /** 每箱件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查每箱件数", groups = FieldAccess.Update.class)
    @Positive(message = "请检查每箱件数", groups = FieldAccess.Update.class)
    private Integer capacity;
    /** 包材类型，见 {@link BoxTypeEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查包材类型", groups = FieldAccess.Update.class)
    @CheckEnum(value = BoxTypeEnum.class, message = "请检查包材类型", groups = FieldAccess.Update.class)
    private Integer boxType;
    /** 箱规单位，见 {@link BoxUnitEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查箱规单位", groups = FieldAccess.Update.class)
    @CheckEnum(value = BoxUnitEnum.class, message = "请检查箱规单位", groups = FieldAccess.Update.class)
    private String unit;
    /** 箱长。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查箱长", groups = FieldAccess.Update.class)
    @Positive(message = "请检查箱长", groups = FieldAccess.Update.class)
    @Digits(integer = 10, fraction = 4, message = "请检查箱长", groups = FieldAccess.Update.class)
    private BigDecimal length;
    /** 箱宽。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查箱宽", groups = FieldAccess.Update.class)
    @Positive(message = "请检查箱宽", groups = FieldAccess.Update.class)
    @Digits(integer = 10, fraction = 4, message = "请检查箱宽", groups = FieldAccess.Update.class)
    private BigDecimal width;
    /** 箱高。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查箱高", groups = FieldAccess.Update.class)
    @Positive(message = "请检查箱高", groups = FieldAccess.Update.class)
    @Digits(integer = 10, fraction = 4, message = "请检查箱高", groups = FieldAccess.Update.class)
    private BigDecimal height;
    /** 基准单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查基准单价", groups = FieldAccess.Update.class)
    @PositiveOrZero(message = "请检查基准单价", groups = FieldAccess.Update.class)
    @Digits(integer = 12, fraction = 6, message = "请检查基准单价", groups = FieldAccess.Update.class)
    private BigDecimal basePrice;
    /** 箱价公式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查箱价公式", groups = FieldAccess.Update.class)
    @Size(max = 255, message = "请检查箱价公式", groups = FieldAccess.Update.class)
    private String formula;
    /** 包装说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查包装说明", groups = FieldAccess.Update.class)
    private String remark;
    /** 由页面设计逐键控制。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 专用动作拒绝携带普通表单字段。 */
    public record Key(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version) {}

    /** 启停必须明确目标状态。 */
    public record Status(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                         @NotNull Boolean disabledFlag) {}

    /** 复制只接收来源身份、目标名称和目标客户，重新校验来源而非接受客户端快照。 */
    public record Copy(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                       @NotBlank @Size(max = 100) @AuditField(policy = AuditFieldPolicy.IGNORE) String name,
                       @Positive @SerializeAsString Long customerId,
                       @Positive @SerializeAsString Long targetId, @PositiveOrZero Integer targetVersion) {}
}
