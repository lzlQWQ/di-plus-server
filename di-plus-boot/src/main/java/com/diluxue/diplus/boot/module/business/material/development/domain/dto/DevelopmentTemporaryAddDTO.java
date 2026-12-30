package com.diluxue.diplus.boot.module.business.material.development.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts.Color;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

/**
 * 待开发面料输入，不接收业务编号、审核结论、归属和最终建档主键。
 * @author Codex
 * @since 2026/12/30
 */
@Data
@FieldResource(value = "materialDevelopment", purpose = FieldResource.Purpose.CREATE)
public class DevelopmentTemporaryAddDTO {
    /** 临时面料品名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "name", requiredOnCreate = true)
    @NotBlank
    @Size(max = 160)
    private String name;
    /** 所选面料分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "categoryId", requiredOnCreate = true)
    @NotNull
    @SerializeAsString
    @Positive
    private Long categoryId;
    /** 采购单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "purchaseUnitId", requiredOnCreate = true)
    @NotNull
    @SerializeAsString
    @Positive
    private Long purchaseUnitId;
    /** 工艺单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "processUnitId", requiredOnCreate = true)
    @NotNull
    @SerializeAsString
    @Positive
    private Long processUnitId;
    /** 试制规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "specifications")
    @Size(max = 100)
    private String spec;
    /** 材质成分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "composition")
    @Size(max = 200)
    private String composition;
    /** 克重，单位 g/㎡。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "gramWeight")
    @PositiveOrZero
    @Digits(integer = 14, fraction = 8)
    private BigDecimal gramWeight;
    /** 幅宽，单位 cm。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "fabricWidth")
    @PositiveOrZero
    @Digits(integer = 14, fraction = 8)
    private BigDecimal fabricWidth;
    /** 原料自己的颜色组合，按提交顺序保存，不接受外部主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "colors")
    @Size(max = 100)
    private List<@NotNull Color> colors;
    /** 用于价格审批的成本价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "costPrice")
    @PositiveOrZero
    @Digits(integer = 14, fraction = 8)
    private BigDecimal costPrice;
}
