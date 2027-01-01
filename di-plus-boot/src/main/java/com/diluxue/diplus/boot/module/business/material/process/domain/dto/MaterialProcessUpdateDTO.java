package com.diluxue.diplus.boot.module.business.material.process.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessInput;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessSource;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 面料工序档案增删改明细和动态字段的同一事务请求。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@FieldResource(value = "materialProcess", purpose = FieldResource.Purpose.UPDATE)
public class MaterialProcessUpdateDTO {
    /** 工序档案主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    @Positive
    private Long id;
    /** 原工序档案版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;
    /** 当前原档版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer ownerVersion;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;
    /** 按发布版本提交的主档扩展。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 仅提交已有加工工序中修改的行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 1000)
    private List<@NotNull @Valid Step> steps;
    /** 新建加工工序，与已有行分开提交。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialProcessCreate", value = "steps")
    @Size(max = 1000)
    private List<MaterialProcessAddDTO.@NotNull @Valid Step> newSteps;
    /** 明确要移除的原加工工序主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "steps")
    @Size(max = 1000)
    private List<@NotNull @Positive Long> deletedSteps;
    /** 仅提交已有加工用料中修改的行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 1000)
    private List<@NotNull @Valid Line> materials;
    /** 新建加工用料，与已有行分开提交。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialProcessCreate", value = "materials")
    @Size(max = 1000)
    private List<MaterialProcessAddDTO.@NotNull @Valid Line> newMaterials;
    /** 明确要移除的原加工用料主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "materials")
    @Size(max = 1000)
    private List<@NotNull @Positive Long> deletedMaterials;
    /** 仅提交已有工艺明细中修改的行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 1000)
    private List<@NotNull @Valid Craft> crafts;
    /** 新建工艺明细，与已有行分开提交。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialProcessCreate", value = "crafts")
    @Size(max = 1000)
    private List<MaterialProcessAddDTO.@NotNull @Valid Craft> newCrafts;
    /** 明确要移除的原工艺明细主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "crafts")
    @Size(max = 1000)
    private List<@NotNull @Positive Long> deletedCrafts;

    /**
     * 加工工序的原有行补丁，原档与分组内主键分别核对。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    @FieldResource(value = "materialProcess", purpose = FieldResource.Purpose.UPDATE)
    public static class Step implements DetailColumn {
        /** 原行主键。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @SerializeAsString
        @NotNull
        @Positive
        private Long id;
        /** 组内显示顺序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "steps")
        @PositiveOrZero(groups = FieldAccess.Update.class)
        private Integer stepSeq;
        /** 外发工序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @NotNull(groups = FieldAccess.Update.class)
        @Positive(groups = FieldAccess.Update.class)
        private Long operationId;
        /** 录入方式，取值见 {@link MaterialProcessInput}。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @NotNull(groups = FieldAccess.Update.class)
        @Min(value = 1, groups = FieldAccess.Update.class)
        @Max(value = 2, groups = FieldAccess.Update.class)
        private Integer inputType;
        /** 加工面料。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Positive(groups = FieldAccess.Update.class)
        private Long processingMaterialId;
        /** 加工方类型，取值见 {@link MaterialProcessSource}。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 12, groups = FieldAccess.Update.class)
        private String recipientKind;
        /** 供应商或加工厂。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Positive(groups = FieldAccess.Update.class)
        private Long recipientId;
        /** 加工单价。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @PositiveOrZero(groups = FieldAccess.Update.class)
        @Digits(integer = 14, fraction = 6, groups = FieldAccess.Update.class)
        private BigDecimal price;
        /** 损耗率。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @PositiveOrZero(groups = FieldAccess.Update.class)
        @Digits(integer = 6, fraction = 6, groups = FieldAccess.Update.class)
        private BigDecimal wasteRate;
        /** 原料配比说明。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 240, groups = FieldAccess.Update.class)
        private String ratioNote;
        /** 工序要求。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 500, groups = FieldAccess.Update.class)
        private String requirement;
        /** 工序备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 500, groups = FieldAccess.Update.class)
        private String stepRemark;
        /** 同一原档和分组内按行授权的扩展值。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /**
     * 加工用料的原有行补丁，原档与分组内主键分别核对。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    @FieldResource(value = "materialProcess", purpose = FieldResource.Purpose.UPDATE)
    public static class Line implements DetailColumn {
        /** 原行主键。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @SerializeAsString
        @NotNull
        @Positive
        private Long id;
        /** 组内显示顺序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "materials")
        @PositiveOrZero(groups = FieldAccess.Update.class)
        private Integer materialSeq;
        /** 原料类别，取值见 {@link MaterialProcessSource}。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @NotBlank(groups = FieldAccess.Update.class)
        @Size(max = 12, groups = FieldAccess.Update.class)
        private String materialKind;
        /** 原料。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @NotNull(groups = FieldAccess.Update.class)
        @Positive(groups = FieldAccess.Update.class)
        private Long materialId;
        /** 款号。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Positive(groups = FieldAccess.Update.class)
        private Long styleId;
        /** 原料供应商。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Positive(groups = FieldAccess.Update.class)
        private Long supplierId;
        /** 原料色号。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 80, groups = FieldAccess.Update.class)
        private String colorCode;
        /** 原料颜色。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 100, groups = FieldAccess.Update.class)
        private String colorName;
        /** 原料比例。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @PositiveOrZero(groups = FieldAccess.Update.class)
        @Digits(integer = 3, fraction = 6, groups = FieldAccess.Update.class)
        private BigDecimal ratio;
        /** 原料用量。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @PositiveOrZero(groups = FieldAccess.Update.class)
        @Digits(integer = 14, fraction = 6, groups = FieldAccess.Update.class)
        private BigDecimal quantity;
        /** 用料单位。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 40, groups = FieldAccess.Update.class)
        private String unit;
        /** 面料配色。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 100, groups = FieldAccess.Update.class)
        private String fabricColorMatch;
        /** 扣具规格。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 100, groups = FieldAccess.Update.class)
        private String buckleSpec;
        /** 扣向。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 100, groups = FieldAccess.Update.class)
        private String orientation;
        /** 原料长度。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 100, groups = FieldAccess.Update.class)
        private String lengthNote;
        /** 复合规格。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 150, groups = FieldAccess.Update.class)
        private String compositeSpec;
        /** 生成采购单标记。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private Boolean generateOrder;
        /** 原料型号。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 100, groups = FieldAccess.Update.class)
        private String model;
        /** 原料重量。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @PositiveOrZero(groups = FieldAccess.Update.class)
        @Digits(integer = 14, fraction = 6, groups = FieldAccess.Update.class)
        private BigDecimal weight;
        /** 用料备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 500, groups = FieldAccess.Update.class)
        private String lineRemark;
        /** 同一原档和分组内按行授权的扩展值。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /**
     * 工艺明细的原有行补丁，原档与分组内主键分别核对。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    @FieldResource(value = "materialProcess", purpose = FieldResource.Purpose.UPDATE)
    public static class Craft implements DetailColumn {
        /** 原行主键。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @SerializeAsString
        @NotNull
        @Positive
        private Long id;
        /** 组内显示顺序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "crafts")
        @PositiveOrZero(groups = FieldAccess.Update.class)
        private Integer craftSeq;
        /** 工艺内容。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @NotBlank(groups = FieldAccess.Update.class)
        @Size(max = 160, groups = FieldAccess.Update.class)
        private String craft;
        /** 工艺备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @Size(max = 500, groups = FieldAccess.Update.class)
        private String craftRemark;
        /** 同一原档和分组内按行授权的扩展值。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }
}
