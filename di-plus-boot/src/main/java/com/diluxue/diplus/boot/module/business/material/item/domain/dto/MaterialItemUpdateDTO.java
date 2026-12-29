package com.diluxue.diplus.boot.module.business.material.item.domain.dto;

import java.util.Map;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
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
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

/**
 * 面辅料档案编辑输入。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "materialItem", purpose = FieldResource.Purpose.UPDATE)
public class MaterialItemUpdateDTO {
    /** 凭证科目。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @SerializeAsString
    @Positive
    private Long voucherSubjectId;

    /** 绑定款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @SerializeAsString
    @Positive
    private Long bindItemId;

    /** 成衣分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @SerializeAsString
    @Positive
    private Long clothingCategoryId;

    /** 适用客户。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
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

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查主键")
    @Positive(message = "请检查主键")
    private Long id;

    /** 仅已获编码修改权的编辑可提交，省略沿用原码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "物料编码不能为空", groups = FieldAccess.Update.class)
    @Size(max = 80, message = "物料编码最多 80 字符", groups = FieldAccess.Update.class)
    private String code;

    /** 物料图片。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 10, message = "请检查物料图片", groups = FieldAccess.Update.class)
    private List<@Pattern(regexp = "[1-9][0-9]{0,18}") @NotNull String> imageIds;

    /** 物料名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查物料名称", groups = FieldAccess.Update.class)
    @Size(max = 160, message = "请检查物料名称", groups = FieldAccess.Update.class)
    private String name;

    /** 物料分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查物料分类", groups = FieldAccess.Update.class)
    @Positive(message = "请检查物料分类", groups = FieldAccess.Update.class)
    private Long categoryId;

    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "请检查规格", groups = FieldAccess.Update.class)
    private List<@NotBlank @Size(max = 100) String> specifications;

    /** 颜色及色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "请检查颜色及色号", groups = FieldAccess.Update.class)
    private List<@NotBlank @Size(max = 100) String> colors;

    /** 成分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "请检查成分", groups = FieldAccess.Update.class)
    private String composition;

    /** 克重（g/㎡）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查克重（g/㎡）", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, message = "请检查克重（g/㎡）", groups = FieldAccess.Update.class)
    private BigDecimal gramWeight;

    /** 幅宽（cm）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查幅宽（cm）", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, message = "请检查幅宽（cm）", groups = FieldAccess.Update.class)
    private BigDecimal fabricWidth;

    /** 经缩率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查经缩率（%）", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, message = "请检查经缩率（%）", groups = FieldAccess.Update.class)
    private BigDecimal shrinkWarp;

    /** 纬缩率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查纬缩率（%）", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, message = "请检查纬缩率（%）", groups = FieldAccess.Update.class)
    private BigDecimal shrinkWeft;

    /** 损耗率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查损耗率（%）", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, message = "请检查损耗率（%）", groups = FieldAccess.Update.class)
    private BigDecimal lossRate;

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

    /** 关联供应商，未关联时保留手填名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierName")
    @SerializeAsString
    private Long supplierId;

    /** 供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查供应商", groups = FieldAccess.Update.class)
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
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String selectionReason;

    /** 核对选择时的供货组合及评分版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "supplierName")
    @Size(max = 1024, groups = FieldAccess.Update.class)
    private String selectionStamp;

    /** 供应商料号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查供应商料号", groups = FieldAccess.Update.class)
    private String supplierCode;

    /** 成本价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查成本价", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, message = "请检查成本价", groups = FieldAccess.Update.class)
    private BigDecimal costPrice;

    /** 含税采购价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查含税采购价", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, message = "请检查含税采购价", groups = FieldAccess.Update.class)
    private BigDecimal purchasePrice;

    /** 未税采购价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查未税采购价", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, message = "请检查未税采购价", groups = FieldAccess.Update.class)
    private BigDecimal netPrice;

    /** 起订量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查起订量", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, message = "请检查起订量", groups = FieldAccess.Update.class)
    private BigDecimal minOrder;

    /** 采购周期（天）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查采购周期（天）", groups = FieldAccess.Update.class)
    private Integer leadDays;

    /** 安全库存。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查安全库存", groups = FieldAccess.Update.class)
    @Digits(integer = 14, fraction = 8, message = "请检查安全库存", groups = FieldAccess.Update.class)
    private BigDecimal safetyStock;

    /** 附件。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 10, message = "请检查附件", groups = FieldAccess.Update.class)
    private List<@Pattern(regexp = "[1-9][0-9]{0,18}") @NotNull String> attachmentIds;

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

    /**
     * 面辅料档案停用状态专用请求，禁止混入普通编辑字段。
     *
     * @author Codex
     * @since 2026/12/23
     */
    @Data
    @Schema(name = "MaterialItemStatus")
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
