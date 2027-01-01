package com.diluxue.diplus.boot.module.business.material.process.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessInput;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessOwner;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessSource;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 面料工序档案新增字段与新增明细。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@FieldResource(value = "materialProcessCreate", purpose = FieldResource.Purpose.CREATE)
public class MaterialProcessAddDTO {
    /** 当前原档版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer ownerVersion;
    /** 原档类型，取值见 {@link MaterialProcessOwner}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank
    @Size(max = 16)
    private String ownerKind;
    /** 原档。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull
    @Positive
    private Long ownerId;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String remark;
    /** 按发布版本提交的主档扩展。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /**
     * 加工工序的新行，原档与分组内主键分别核对。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    @FieldResource(value = "materialProcessCreate", purpose = FieldResource.Purpose.CREATE)
    public static class Step implements DetailColumn {
        /** 组内显示顺序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "steps")
        @PositiveOrZero
        private Integer stepSeq;
        /** 外发工序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
        @NotNull
        @Positive
        private Long operationId;
        /** 录入方式，取值见 {@link MaterialProcessInput}。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
        @NotNull
        @Min(value = 1)
        @Max(value = 2)
        private Integer inputType;
        /** 加工面料。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Positive
        private Long processingMaterialId;
        /** 加工方类型，取值见 {@link MaterialProcessSource}。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 12)
        private String recipientKind;
        /** 供应商或加工厂。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Positive
        private Long recipientId;
        /** 加工单价。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @PositiveOrZero
        @Digits(integer = 14, fraction = 6)
        private BigDecimal price;
        /** 损耗率。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @PositiveOrZero
        @Digits(integer = 6, fraction = 6)
        private BigDecimal wasteRate;
        /** 原料配比说明。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 240)
        private String ratioNote;
        /** 工序要求。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 500)
        private String requirement;
        /** 工序备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 500)
        private String stepRemark;
        /** 同一原档和分组内按行授权的扩展值。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /**
     * 加工用料的新行，原档与分组内主键分别核对。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    @FieldResource(value = "materialProcessCreate", purpose = FieldResource.Purpose.CREATE)
    public static class Line implements DetailColumn {
        /** 本档案所属工序行。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @SerializeAsString
        @NotNull
        @Positive
        private Long stepId;
        /** 组内显示顺序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "materials")
        @PositiveOrZero
        private Integer materialSeq;
        /** 原料类别，取值见 {@link MaterialProcessSource}。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
        @NotBlank
        @Size(max = 12)
        private String materialKind;
        /** 原料。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
        @NotNull
        @Positive
        private Long materialId;
        /** 款号。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Positive
        private Long styleId;
        /** 原料供应商。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Positive
        private Long supplierId;
        /** 原料色号。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 80)
        private String colorCode;
        /** 原料颜色。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 100)
        private String colorName;
        /** 原料比例。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @PositiveOrZero
        @Digits(integer = 3, fraction = 6)
        private BigDecimal ratio;
        /** 原料用量。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @PositiveOrZero
        @Digits(integer = 14, fraction = 6)
        private BigDecimal quantity;
        /** 用料单位。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 40)
        private String unit;
        /** 面料配色。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 100)
        private String fabricColorMatch;
        /** 扣具规格。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 100)
        private String buckleSpec;
        /** 扣向。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 100)
        private String orientation;
        /** 原料长度。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 100)
        private String lengthNote;
        /** 复合规格。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 150)
        private String compositeSpec;
        /** 生成采购单标记。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private Boolean generateOrder;
        /** 原料型号。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 100)
        private String model;
        /** 原料重量。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @PositiveOrZero
        @Digits(integer = 14, fraction = 6)
        private BigDecimal weight;
        /** 用料备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 500)
        private String lineRemark;
        /** 同一原档和分组内按行授权的扩展值。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /**
     * 工艺明细的新行，原档与分组内主键分别核对。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    @FieldResource(value = "materialProcessCreate", purpose = FieldResource.Purpose.CREATE)
    public static class Craft implements DetailColumn {
        /** 本档案所属工序行。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @SerializeAsString
        @NotNull
        @Positive
        private Long stepId;
        /** 组内显示顺序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "crafts")
        @PositiveOrZero
        private Integer craftSeq;
        /** 工艺内容。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
        @NotBlank
        @Size(max = 160)
        private String craft;
        /** 工艺备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 500)
        private String craftRemark;
        /** 同一原档和分组内按行授权的扩展值。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }
}
