package com.diluxue.diplus.boot.module.business.product.size.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 尺码档案新增参数。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@FieldResource(value = "productSize", purpose = FieldResource.Purpose.CREATE)
public class ProductSizeAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 尺码组 ID。 */
    @Schema(description = "尺码组 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "尺码组 ID不能为空")
    @Positive(message = "尺码组 ID必须为正数")
    private Long groupId;

    /** 尺码编码。 */
    @Schema(description = "尺码编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "尺码编码最多 64 字符")
    private String code;

    /** 尺码名称。 */
    @Schema(description = "尺码名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "尺码名称不能为空")
    @Size(max = 160, message = "尺码名称最多 160 字符")
    private String name;

    /** 客户编码。 */
    @Schema(description = "客户编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "客户编码最多 50 字符")
    private String customerCode;

    /** 客户产品名称。 */
    @Schema(description = "客户产品名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "客户产品名称最多 100 字符")
    private String customerProductName;

    /** 尺码别名。 */
    @Schema(description = "尺码别名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "尺码别名最多 100 字符")
    private String aliasName;

    /** 号型。 */
    @Schema(description = "号型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "号型最多 100 字符")
    private String sizeSpec;

    /** 杯型。 */
    @Schema(description = "杯型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 32, message = "杯型最多 32 字符")
    private String cupModel;

    /** 型号 1。 */
    @Schema(description = "型号 1")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "型号 1最多 100 字符")
    private String model1;

    /** 型号 2。 */
    @Schema(description = "型号 2")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "型号 2最多 100 字符")
    private String model2;

    /** 型号 3。 */
    @Schema(description = "型号 3")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "型号 3最多 100 字符")
    private String model3;

    /** 型号 4。 */
    @Schema(description = "型号 4")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "型号 4最多 100 字符")
    private String model4;

    /** 排序号。 */
    @Schema(description = "排序号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "排序号不能小于零")
    private Integer sortOrder;
}
