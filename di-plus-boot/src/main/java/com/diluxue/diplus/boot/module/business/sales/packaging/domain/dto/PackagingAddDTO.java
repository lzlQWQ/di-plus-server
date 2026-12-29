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
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

/**
 * 客户包装方案新增输入。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "salesPackagingCreate", purpose = FieldResource.Purpose.CREATE)
public class PackagingAddDTO {
    /** 提交的包装物整组。省略时保留旧行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200)
    private List<PackagingUpdateDTO.@NotNull @Valid Line> lines;
    /** 方案名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "请检查方案名称")
    @Size(max = 100, message = "请检查方案名称")
    private String name;
    /** 客户。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查客户")
    private Long customerId;
    /** 箱材供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查箱材供应商")
    private Long supplierId;
    /** 包装方式，见 {@link PackMethodEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查包装方式")
    @CheckEnum(value = PackMethodEnum.class, message = "请检查包装方式")
    private Integer packMethod;
    /** 起始件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查起始件数")
    @PositiveOrZero(message = "请检查起始件数")
    @Digits(integer = 14, fraction = 4, message = "请检查起始件数")
    private BigDecimal qtyStart;
    /** 截止件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查截止件数")
    @Positive(message = "请检查截止件数")
    @Digits(integer = 14, fraction = 4, message = "请检查截止件数")
    private BigDecimal qtyEnd;
    /** 短装率百分比。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查短装率百分比")
    @PositiveOrZero(message = "请检查短装率百分比")
    @DecimalMax(value = "100", message = "请检查短装率百分比")
    @Digits(integer = 3, fraction = 4, message = "请检查短装率百分比")
    private BigDecimal lowLimit;
    /** 溢装率百分比。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查溢装率百分比")
    @PositiveOrZero(message = "请检查溢装率百分比")
    @DecimalMax(value = "100", message = "请检查溢装率百分比")
    @Digits(integer = 3, fraction = 4, message = "请检查溢装率百分比")
    private BigDecimal upLimit;
    /** 每箱件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查每箱件数")
    @Positive(message = "请检查每箱件数")
    private Integer capacity;
    /** 包材类型，见 {@link BoxTypeEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查包材类型")
    @CheckEnum(value = BoxTypeEnum.class, message = "请检查包材类型")
    private Integer boxType;
    /** 箱规单位，见 {@link BoxUnitEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "请检查箱规单位")
    @CheckEnum(value = BoxUnitEnum.class, message = "请检查箱规单位")
    private String unit;
    /** 箱长。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查箱长")
    @Positive(message = "请检查箱长")
    @Digits(integer = 10, fraction = 4, message = "请检查箱长")
    private BigDecimal length;
    /** 箱宽。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查箱宽")
    @Positive(message = "请检查箱宽")
    @Digits(integer = 10, fraction = 4, message = "请检查箱宽")
    private BigDecimal width;
    /** 箱高。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查箱高")
    @Positive(message = "请检查箱高")
    @Digits(integer = 10, fraction = 4, message = "请检查箱高")
    private BigDecimal height;
    /** 基准单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查基准单价")
    @PositiveOrZero(message = "请检查基准单价")
    @Digits(integer = 12, fraction = 6, message = "请检查基准单价")
    private BigDecimal basePrice;
    /** 箱价公式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "请检查箱价公式")
    @Size(max = 255, message = "请检查箱价公式")
    private String formula;
    /** 包装说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查包装说明")
    private String remark;
    /** 由页面设计逐键控制。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
}
