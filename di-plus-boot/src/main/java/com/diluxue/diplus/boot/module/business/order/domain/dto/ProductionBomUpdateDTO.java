package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import lombok.EqualsAndHashCode;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

/** 生产订单物料清单局部编辑。 */
@Data
@EqualsAndHashCode(callSuper = true)
@FieldResource(value = "productionOrderBom", purpose = FieldResource.Purpose.UPDATE, newRow = ProductionBomAddDTO.class)
public class ProductionBomUpdateDTO extends ProductionSnapshotPatch implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;

    /** 款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive
    @SerializeAsString
    private Long itemId;

    /** 用料所属套装子款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive
    @SerializeAsString
    private Long childItemId;

    /** 记录字段提交 → 区分主动清空与未修改。 */
    public void setChildItemId(Long input) {
        record("childItemId");
        this.childItemId = input;
    }

    /** 记录款号显式提交。 */
    public void setItemId(Long input) {
        record("itemId");
        this.itemId = input;
    }

    /** 物料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive
    @SerializeAsString
    private Long materialId;

    /** 记录物料显式提交。 */
    public void setMaterialId(Long input) {
        record("materialId");
        this.materialId = input;
    }

    /** 使用部位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120)
    private String usageName;

    /** 物料来源按生产订单冻结。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Pattern(regexp = "采购|加工|客供|厂供|库存|代购|包料", message = "请选择有效的订单用料来源")
    private String mateSource;

    /** 允许明确取消备料标记。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean spareFlag;

    /** 标记该字段由客户端显式提交。 */
    public void setMateSource(String input) {
        record("mateSource");
        this.mateSource = input;
    }

    /** 区分未提交、清空和取消标记。 */
    public void setSpareFlag(Boolean input) {
        record("spareFlag");
        this.spareFlag = input;
    }

    /** 记录使用部位显式提交。 */
    public void setUsageName(String input) {
        record("usageName");
        this.usageName = input;
    }

    /** 物料规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160)
    private String specName;

    /** 记录物料规格显式提交。 */
    public void setSpecName(String input) {
        record("specName");
        this.specName = input;
    }

    /** 物料色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160)
    private String colorNumber;

    /** 记录物料色号显式提交。 */
    public void setColorNumber(String input) {
        record("colorNumber");
        this.colorNumber = input;
    }

    /** 款色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160)
    private String styleColor;

    /** 记录款色显式提交。 */
    public void setStyleColor(String input) {
        record("styleColor");
        this.styleColor = input;
    }

    /** 款码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String styleSize;

    /** 记录款码显式提交。 */
    public void setStyleSize(String input) {
        record("styleSize");
        this.styleSize = input;
    }

    /** PO。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120)
    private String po;

    /** 记录PO显式提交。 */
    public void setPo(String input) {
        record("po");
        this.po = input;
    }

    /** 用量单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String unitName;

    /** 记录用量单位显式提交。 */
    public void setUnitName(String input) {
        record("unitName");
        this.unitName = input;
    }

    /** 单耗。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive
    @Digits(integer = 12, fraction = 8)
    private BigDecimal quantity;

    /** 记录单耗显式提交。 */
    public void setQuantity(BigDecimal input) {
        record("quantity");
        this.quantity = input;
    }

    /** 损耗率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal lossRate;

    /** 记录损耗率（%）显式提交。 */
    public void setLossRate(BigDecimal input) {
        record("lossRate");
        this.lossRate = input;
    }

    /** 单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal price;

    /** 记录单价显式提交。 */
    public void setPrice(BigDecimal input) {
        record("price");
        this.price = input;
    }

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String remark;

    /** 记录备注显式提交。 */
    public void setRemark(String input) {
        record("remark");
        this.remark = input;
    }
}
