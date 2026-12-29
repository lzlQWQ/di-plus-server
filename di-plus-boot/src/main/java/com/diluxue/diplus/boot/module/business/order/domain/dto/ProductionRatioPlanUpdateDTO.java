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

/** 生产订单配比方案局部编辑。 */
@Data
@EqualsAndHashCode(callSuper = true)
@FieldResource(value = "productionOrderRatioPlan", purpose = FieldResource.Purpose.UPDATE, newRow = ProductionRatioPlanAddDTO.class)
public class ProductionRatioPlanUpdateDTO extends ProductionSnapshotPatch implements DetailColumn {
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

    /** 记录款号显式提交。 */
    public void setItemId(Long input) {
        record("itemId");
        this.itemId = input;
    }

    /** 方案名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 100)
    private String planName;

    /** 记录方案名称显式提交。 */
    public void setPlanName(String input) {
        record("planName");
        this.planName = input;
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

    /** 颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160)
    private String color;

    /** 记录颜色显式提交。 */
    public void setColor(String input) {
        record("color");
        this.color = input;
    }

    /** 尺码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 100)
    private String sizeName;

    /** 记录尺码显式提交。 */
    public void setSizeName(String input) {
        record("sizeName");
        this.sizeName = input;
    }

    /** 配比。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive
    @Digits(integer = 12, fraction = 8)
    private BigDecimal ratio;

    /** 记录配比显式提交。 */
    public void setRatio(BigDecimal input) {
        record("ratio");
        this.ratio = input;
    }

    /** 预下总数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    private Integer plannedQty;

    /** 记录预下总数显式提交。 */
    public void setPlannedQty(Integer input) {
        record("plannedQty");
        this.plannedQty = input;
    }

    /** 包数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    private Integer packCount;

    /** 记录包数显式提交。 */
    public void setPackCount(Integer input) {
        record("packCount");
        this.packCount = input;
    }

    /** 箱数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @jakarta.validation.constraints.PositiveOrZero
    private Integer boxCount;

    /** 跟踪显式变更，未提交保留。 */
    public void setBoxCount(Integer input) {
        record("boxCount");
        this.boxCount = input;
    }

    /** 散件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @jakarta.validation.constraints.PositiveOrZero
    private Integer looseQty;

    /** 跟踪显式变更，未提交保留。 */
    public void setLooseQty(Integer input) {
        record("looseQty");
        this.looseQty = input;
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
