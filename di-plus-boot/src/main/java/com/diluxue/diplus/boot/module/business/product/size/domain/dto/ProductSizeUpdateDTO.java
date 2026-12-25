package com.diluxue.diplus.boot.module.business.product.size.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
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
 * 尺码档案编辑参数。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@FieldResource(value = "productSize", purpose = FieldResource.Purpose.UPDATE)
public class ProductSizeUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "主键 ID不能为空")
    @Positive(message = "主键 ID必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "乐观锁版本号不能为空")
    @PositiveOrZero(message = "乐观锁版本号不能小于零")
    private Integer version;

    /** 尺码组 ID。 */
    @Schema(description = "尺码组 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "尺码组 ID不能为空", groups = FieldAccess.Update.class)
    @Positive(message = "尺码组 ID必须为正数", groups = FieldAccess.Update.class)
    private Long groupId;

    /** 尺码编码。 */
    @Schema(description = "尺码编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "尺码编码不能为空", groups = FieldAccess.Update.class)
    @Size(max = 64, message = "尺码编码最多 64 字符", groups = FieldAccess.Update.class)
    private String code;

    /** 尺码名称。 */
    @Schema(description = "尺码名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "尺码名称不能为空", groups = FieldAccess.Update.class)
    @Size(max = 160, message = "尺码名称最多 160 字符", groups = FieldAccess.Update.class)
    private String name;

    /** 客户编码。 */
    @Schema(description = "客户编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "客户编码最多 50 字符", groups = FieldAccess.Update.class)
    private String customerCode;

    /** 客户产品名称。 */
    @Schema(description = "客户产品名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "客户产品名称最多 100 字符", groups = FieldAccess.Update.class)
    private String customerProductName;

    /** 尺码别名。 */
    @Schema(description = "尺码别名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "尺码别名最多 100 字符", groups = FieldAccess.Update.class)
    private String aliasName;

    /** 号型。 */
    @Schema(description = "号型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "号型最多 100 字符", groups = FieldAccess.Update.class)
    private String sizeSpec;

    /** 杯型。 */
    @Schema(description = "杯型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 32, message = "杯型最多 32 字符", groups = FieldAccess.Update.class)
    private String cupModel;

    /** 型号 1。 */
    @Schema(description = "型号 1")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "型号 1最多 100 字符", groups = FieldAccess.Update.class)
    private String model1;

    /** 型号 2。 */
    @Schema(description = "型号 2")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "型号 2最多 100 字符", groups = FieldAccess.Update.class)
    private String model2;

    /** 型号 3。 */
    @Schema(description = "型号 3")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "型号 3最多 100 字符", groups = FieldAccess.Update.class)
    private String model3;

    /** 型号 4。 */
    @Schema(description = "型号 4")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "型号 4最多 100 字符", groups = FieldAccess.Update.class)
    private String model4;

    /** 排序号。 */
    @Schema(description = "排序号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "排序号不能为空", groups = FieldAccess.Update.class)
    @PositiveOrZero(message = "排序号不能小于零", groups = FieldAccess.Update.class)
    private Integer sortOrder;

    /**
     * 尺码档案停用状态专用请求，禁止混入普通编辑字段。
     *
     * @author Codex
     * @since 2026/12/22
     */
    @Data
    @Schema(name = "ProductSizeStatus")
    public static class Status {

        /** 主键 ID。 */
        @Schema(description = "主键 ID")
        @SerializeAsString
        @NotNull(message = "主键 ID不能为空")
        @Positive(message = "主键 ID必须为正数")
        private Long id;

        /** 乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "乐观锁版本号不能为空")
        @PositiveOrZero(message = "乐观锁版本号不能小于零")
        private Integer version;

        /** 停用状态。 */
        @Schema(description = "停用状态")
        @NotNull(message = "目标状态不能为空")
        private Boolean disabledFlag;
    }
}
