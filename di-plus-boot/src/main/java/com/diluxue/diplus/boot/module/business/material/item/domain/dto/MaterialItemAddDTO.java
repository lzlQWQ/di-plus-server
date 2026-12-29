package com.diluxue.diplus.boot.module.business.material.item.domain.dto;

import java.util.Map;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

/**
 * 面辅料档案新增输入。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "materialItem", purpose = FieldResource.Purpose.CREATE)
public class MaterialItemAddDTO {
    /** 凭证科目。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItemCreate")
    @SerializeAsString
    @Positive
    private Long voucherSubjectId;

    /** 绑定款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItemCreate")
    @SerializeAsString
    @Positive
    private Long bindItemId;

    /** 成衣分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItemCreate")
    @SerializeAsString
    @Positive
    private Long clothingCategoryId;

    /** 适用客户。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "materialItemCreate")
    @Size(max = 200, message = "适用客户最多 200 个")
    private List<String> customerIds;

    /** 扩展容器由页面服务按动态定义逐键裁剪与校验，禁止记录原值。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;


    /** 省略货位不改，空数组只移除可维护的行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private List<MaterialItemParts.Location> locations;

    /** 规格明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "specifications")
    private List<MaterialItemParts.Spec> specs;

    /** 多单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<MaterialItemParts.Unit> units;

    /** 适用年份季节。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<MaterialItemParts.Season> seasons;

    /** 成分明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "composition")
    private List<MaterialItemParts.Element> elements;

    /** 扩展属性。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<MaterialItemParts.Attribute> attributes;

    /** 风险评估。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<MaterialItemParts.Risk> risks;

    /** 图档说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageIds")
    private List<MaterialItemParts.FileNote> imageNotes;

    /** 图档说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachmentIds")
    private List<MaterialItemParts.FileNote> attachmentNotes;

    /** 旧物料编码，留空由通用单号发放。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 80, message = "物料编码最多 80 字符")
    private String code;

    /** 物料图片。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 10, message = "请检查物料图片")
    private List<@Pattern(regexp = "[1-9][0-9]{0,18}") @NotNull String> imageIds;

    /** 物料名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "请检查物料名称")
    @Size(max = 160, message = "请检查物料名称")
    private String name;

    /** 物料分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查物料分类")
    @Positive(message = "请检查物料分类")
    private Long categoryId;

    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "请检查规格")
    private List<@NotBlank @Size(max = 100) String> specifications;

    /** 颜色及色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "请检查颜色及色号")
    private List<@NotBlank @Size(max = 100) String> colors;

    /** 成分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "请检查成分")
    private String composition;

    /** 克重（g/㎡）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查克重（g/㎡）")
    @Digits(integer = 14, fraction = 8, message = "请检查克重（g/㎡）")
    private BigDecimal gramWeight;

    /** 幅宽（cm）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查幅宽（cm）")
    @Digits(integer = 14, fraction = 8, message = "请检查幅宽（cm）")
    private BigDecimal fabricWidth;

    /** 经缩率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查经缩率（%）")
    @Digits(integer = 14, fraction = 8, message = "请检查经缩率（%）")
    private BigDecimal shrinkWarp;

    /** 纬缩率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查纬缩率（%）")
    @Digits(integer = 14, fraction = 8, message = "请检查纬缩率（%）")
    private BigDecimal shrinkWeft;

    /** 损耗率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查损耗率（%）")
    @Digits(integer = 14, fraction = 8, message = "请检查损耗率（%）")
    private BigDecimal lossRate;

    /** 采购单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查采购单位")
    @Positive(message = "请检查采购单位")
    private Long purchaseUnitId;

    /** 工艺单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查工艺单位")
    @Positive(message = "请检查工艺单位")
    private Long processUnitId;

    /** 关联供应商，未关联时保留手填名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierName")
    @SerializeAsString
    private Long supplierId;

    /** 供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查供应商")
    private String supplierName;

    /** 核对选择时的规范二级，物料仍保存原分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "categoryId")
    @SerializeAsString
    private Long srmCategoryId;

    /** 本次选商低等级确认。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "supplierName")
    private Boolean selectionConfirmed;

    /** 本次限制供方选用原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "supplierName")
    @Size(max = 500)
    private String selectionReason;

    /** 核对选择时的供货组合及评分版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "supplierName")
    @Size(max = 1024)
    private String selectionStamp;

    /** 供应商料号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查供应商料号")
    private String supplierCode;

    /** 成本价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查成本价")
    @Digits(integer = 14, fraction = 8, message = "请检查成本价")
    private BigDecimal costPrice;

    /** 含税采购价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查含税采购价")
    @Digits(integer = 14, fraction = 8, message = "请检查含税采购价")
    private BigDecimal purchasePrice;

    /** 未税采购价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查未税采购价")
    @Digits(integer = 14, fraction = 8, message = "请检查未税采购价")
    private BigDecimal netPrice;

    /** 起订量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查起订量")
    @Digits(integer = 14, fraction = 8, message = "请检查起订量")
    private BigDecimal minOrder;

    /** 采购周期（天）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查采购周期（天）")
    private Integer leadDays;

    /** 安全库存。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查安全库存")
    @Digits(integer = 14, fraction = 8, message = "请检查安全库存")
    private BigDecimal safetyStock;

    /** 附件。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 10, message = "请检查附件")
    private List<@Pattern(regexp = "[1-9][0-9]{0,18}") @NotNull String> attachmentIds;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 1000, message = "请检查备注")
    private String remark;
}
