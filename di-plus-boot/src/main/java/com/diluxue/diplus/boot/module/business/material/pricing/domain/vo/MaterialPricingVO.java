package com.diluxue.diplus.boot.module.business.material.pricing.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 阶梯损耗与采购价视图。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "materialPricing", name = "阶梯损耗与采购价", purpose = FieldResource.Purpose.OUTPUT)
public class MaterialPricingVO implements UserService.AuditRow, PageDesignService.Row {
    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 动态字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;
    /** 物料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = true, order = 1)
    private Long materialId;
    /** 供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商", editable = true, order = 2)
    private Long supplierId;
    /** 币种。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 3)
    private Long currencyId;
    /** 计量单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计量单位", editable = true, order = 4)
    private String unitName;
    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 5)
    private String spec;
    /** 色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色号", editable = true, order = 6)
    private String colorCode;
    /** 供应商色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商色号", editable = true, order = 24)
    private String supplierColorCode;
    /** 供应商颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商颜色", editable = true, order = 25)
    private String supplierColor;
    /** 最小适用量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最小适用量", editable = true, order = 7)
    private BigDecimal minQty;
    /** 适用分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用分类", editable = true, order = 21)
    @SerializeAsString
    private Long categoryId;
    /** 最大适用量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最大适用量", editable = true, order = 22)
    private BigDecimal maxQty;
    /** 固定损耗量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "固定损耗量", editable = true, order = 23)
    private BigDecimal fixedLoss;
    /** 适用分类名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    private String categoryName;
    /** 损耗率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率（%）", editable = true, order = 8)
    private BigDecimal lossRate;
    /** 采购单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购单价", editable = true, order = 9)
    private BigDecimal price;
    /** 生效日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = true, order = 10)
    private LocalDate validFrom;
    /** 截止日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止日期", editable = true, order = 11)
    private LocalDate validTo;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 12)
    private String remark;
    /** 状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 13)
    private String status;
    /** 根据当前公司流程、单价和操作权限计算的可用动作。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<String> reviewActions;
    /** 仅提示当前行是否符合停用条件，随状态查看权返回，办理时重新核验。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean disableAllowed;
    /** 仅标识是否由采购审核生成，随状态查看权返回，不披露原单编号及主键。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean purchaseDraft;
    /** 报价分项通过独立明细入口维护并继承规则授权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价分项", editable = true, order = 26)
    private List<MaterialPricingPartVO> parts;
    /** 历史采购单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "历史采购单号", editable = false, order = 14)
    private String orderNo;
    /** 历史开单日。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "历史开单日", editable = false, order = 15)
    private LocalDate orderDate;
    /** 历史采购数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "历史采购数量", editable = false, order = 16)
    private BigDecimal quantity;
    /** 创建人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 17)
    private Long createBy;
    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 18)
    private LocalDateTime createTime;
    /** 更新人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 19)
    private Long updateBy;
    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 20)
    private LocalDateTime updateTime;
    /** 物料编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    private String materialCode;
    /** 物料名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    private String materialName;
    /** 是否辅料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    private Boolean accessoryFlag;
    /** 供应商名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierId")
    private String supplierName;
    /** 币种名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    private String currencyName;
    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 独立维护新增字段权限。 */
    @FieldResource(value = "materialPricingCreate", name = "阶梯损耗与采购价·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 物料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = true, order = 1)
        private Boolean materialId;
        /** 供应商。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商", editable = true, order = 2)
        private Boolean supplierId;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 3)
        private Boolean currencyId;
        /** 计量单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计量单位", editable = true, order = 4)
        private Boolean unitName;
        /** 规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 5)
        private Boolean spec;
        /** 色号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色号", editable = true, order = 6)
        private Boolean colorCode;
        /** 供应商色号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商色号", editable = true, order = 16)
        private Boolean supplierColorCode;
        /** 供应商颜色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商颜色", editable = true, order = 17)
        private Boolean supplierColor;
        /** 最小适用量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最小适用量", editable = true, order = 7)
        private Boolean minQty;
        /** 适用分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用分类", editable = true, order = 13)
        private Boolean categoryId;
        /** 最大适用量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最大适用量", editable = true, order = 14)
        private Boolean maxQty;
        /** 固定损耗量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "固定损耗量", editable = true, order = 15)
        private Boolean fixedLoss;
        /** 损耗率（%）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率（%）", editable = true, order = 8)
        private Boolean lossRate;
        /** 采购单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购单价", editable = true, order = 9)
        private Boolean price;
        /** 生效日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = true, order = 10)
        private Boolean validFrom;
        /** 截止日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止日期", editable = true, order = 11)
        private Boolean validTo;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 12)
        private Boolean remark;
    }
}
