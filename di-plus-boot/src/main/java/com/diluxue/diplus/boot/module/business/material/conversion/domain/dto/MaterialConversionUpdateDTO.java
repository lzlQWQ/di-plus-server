package com.diluxue.diplus.boot.module.business.material.conversion.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Data;

/**
 * 单位换算编辑输入。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "materialConversion", purpose = FieldResource.Purpose.UPDATE)
public class MaterialConversionUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查主键")
    @Positive(message = "请检查主键")
    private Long id;

    /** 换算名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查换算名称", groups = FieldAccess.Update.class)
    @Size(max = 100, message = "请检查换算名称", groups = FieldAccess.Update.class)
    private String name;

    /** 采购单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查采购单位", groups = FieldAccess.Update.class)
    @Positive(message = "请检查采购单位", groups = FieldAccess.Update.class)
    private Long purchaseUnitId;

    /** 工艺单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查工艺单位", groups = FieldAccess.Update.class)
    @Positive(message = "请检查工艺单位", groups = FieldAccess.Update.class)
    private Long processUnitId;

    /** 按克重幅宽换算。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查按克重幅宽换算", groups = FieldAccess.Update.class)
    private Boolean byWeight;

    /** 采购数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查采购数量", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, message = "请检查采购数量", groups = FieldAccess.Update.class)
    private BigDecimal purchaseQty;

    /** 工艺数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查工艺数量", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, message = "请检查工艺数量", groups = FieldAccess.Update.class)
    private BigDecimal processQty;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 1000, message = "请检查备注", groups = FieldAccess.Update.class)
    private String remark;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查版本号")
    @PositiveOrZero(message = "请检查版本号")
    private Integer version;

    /** 独立顺序请求，目标行由服务端在完整规则集合中确定。 */
    @Data
    @Schema(name = "MaterialConversionPosition")
    public static class Position {
        /** 选中记录。 */
        @SerializeAsString
        @NotNull @Positive
        private Long id;
        /** 选中行的原版本。 */
        @NotNull @PositiveOrZero
        private Integer version;
        /** 只允许相邻移动。 */
        @NotNull @jakarta.validation.constraints.Pattern(regexp = "up|down")
        private String direction;
    }

    /**
     * 单位换算停用状态专用请求，禁止混入普通编辑字段。
     *
     * @author Codex
     * @since 2026/12/23
     */
    @Data
    @Schema(name = "MaterialConversionStatus")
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
