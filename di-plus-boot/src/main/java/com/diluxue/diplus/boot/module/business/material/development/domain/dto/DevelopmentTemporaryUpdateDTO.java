package com.diluxue.diplus.boot.module.business.material.development.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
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
 * 未转单临时面料修改。未授权或未提交字段按锁定的原值保留。
 * @author Codex
 * @since 2026/12/30
 */
@Data
@FieldResource(value = "materialDevelopment", purpose = FieldResource.Purpose.UPDATE)
public class DevelopmentTemporaryUpdateDTO {
    /** 临时面料主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    @Positive
    private Long id;
    /** 打开资料时的版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;
    /** 临时面料品名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "name")
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 160, groups = FieldAccess.Update.class)
    private String name;
    /** 所选面料分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "categoryId")
    @NotNull(groups = FieldAccess.Update.class)
    @SerializeAsString
    @Positive(groups = FieldAccess.Update.class)
    private Long categoryId;
    /** 采购单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "purchaseUnitId")
    @NotNull(groups = FieldAccess.Update.class)
    @SerializeAsString
    @Positive(groups = FieldAccess.Update.class)
    private Long purchaseUnitId;
    /** 工艺单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "processUnitId")
    @NotNull(groups = FieldAccess.Update.class)
    @SerializeAsString
    @Positive(groups = FieldAccess.Update.class)
    private Long processUnitId;
    /** 试制规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "specifications")
    @Size(max = 100, groups = FieldAccess.Update.class)
    private String spec;
    /** 材质成分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "composition")
    @Size(max = 200, groups = FieldAccess.Update.class)
    private String composition;
    /** 克重，单位 g/㎡。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "gramWeight")
    @PositiveOrZero(groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, groups = FieldAccess.Update.class)
    private BigDecimal gramWeight;
    /** 幅宽，单位 cm。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "fabricWidth")
    @PositiveOrZero(groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, groups = FieldAccess.Update.class)
    private BigDecimal fabricWidth;
    /** 原料自己的颜色组合，按提交顺序保存，不接受外部主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "colors")
    @Size(max = 100, groups = FieldAccess.Update.class)
    private List<@NotNull(groups = FieldAccess.Update.class) Color> colors;
    /** 用于价格审批的成本价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItem", value = "costPrice")
    @PositiveOrZero(groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, groups = FieldAccess.Update.class)
    private BigDecimal costPrice;
}
