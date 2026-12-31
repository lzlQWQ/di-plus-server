package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.util.RequestUtil;
import java.util.LinkedHashSet;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

/** 采购单明细，仅合并已提交的可编辑字段。 */
@Data
@FieldResource(value = "fabricPurchaseLine", purpose = FieldResource.Purpose.UPDATE, newRow = OrderLineAddDTO.class)
public class OrderLineUpdateDTO implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;


    /** 来源申购行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    @Positive
    private Long requisitionLineId;

    /** 仅申购可设置的行建议供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    @Positive
    private Long suggestedSupplierId;

    /** 仅新建补料申购行时指定，和来源版本一起校验。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString @Positive
    private Long cuttingPlanId;

    /** 裁剪计划原版本，与超裁来源同权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "cuttingPlanId")
    @PositiveOrZero
    private Integer cuttingPlanVersion;

    public void setCuttingPlanId(Long value) {
        record("cuttingPlanId");
        this.cuttingPlanId = value;
    }

    public void setCuttingPlanVersion(Integer value) {
        record("cuttingPlanVersion");
        this.cuttingPlanVersion = value;
    }

    public void setSuggestedSupplierId(Long value) {
        record("suggestedSupplierId");
        this.suggestedSupplierId = value;
    }

    public void setRequisitionLineId(Long value) {
        record("requisitionLineId");
        this.requisitionLineId = value;
    }

    /** 成衣色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String orderColorCode;

    /** 成衣颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 180)
    private String orderColor;

    /** 成衣尺码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String orderSize;

    /** 订单数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal orderQty;

    /** 单耗。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal singleQty;

    /** 用量单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50)
    private String usageUnit;

    /** 季节。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String lineSeason;

    /** 波段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String lineWave;

    /** 供应商颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 180)
    private String supplierColor;

    /** 用途。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160)
    private String purpose;

    /** 起订量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal minQty;

    /** 价格类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String priceType;

    /** 物料来源。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String mateSource;

    /** 来源生产订单内部主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionNo")
    @SerializeAsString
    @Positive
    private Long sourceOrderId;

    /** 取用时的生产订单版本，随生产单号权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionNo")
    @PositiveOrZero
    private Integer sourceOrderVersion;

    /** 来源生产订单用料行，随生产单号权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionNo")
    @SerializeAsString
    @Positive
    private Long sourceBomId;

    /** 本行引用的生产明细主键，随生产单号权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionNo")
    @Size(max = 500)
    private List<@NotNull @Pattern(regexp = "[1-9][0-9]{0,18}") String> sourceLineIds;

    /** 显式提交取用时的生产订单版本时才覆盖旧快照。 */
    public void setSourceOrderVersion(Integer value) {
        record("sourceOrderVersion");
        this.sourceOrderVersion = value;
    }

    /** 显式提交来源生产订单用料行时才覆盖旧快照。 */
    public void setSourceBomId(Long value) {
        record("sourceBomId");
        this.sourceBomId = value;
    }

    /** 显式提交本行引用的生产明细主键时才覆盖旧快照。 */
    public void setSourceLineIds(List<String> value) {
        record("sourceLineIds");
        this.sourceLineIds = value;
    }

    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 物料或款号。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive
    private Long itemId;

    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 180)
    private String spec;

    /** 颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 180)
    private String color;

    /** 尺码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String sizeName;

    /** 仅手工生产订单可显式指定的规格主键，必须匹配本行款色码。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive
    private Long skuId;

    /** 选规格时的版本，随规格主键一起提交。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "skuId")
    @PositiveOrZero
    private Integer skuVersion;

    /** 单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50)
    private String unitName;

    /** 数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive
    @Digits(integer = 12, fraction = 8)
    private BigDecimal quantity;

    /** 单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal price;

    /** 匹数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    private Integer rolls;

    /** 明细交期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate dueDate;

    /** 明细备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String note;


    /** 色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String colorCode;

    /** 供应商色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String supplierColorCode;

    /** 供应商料号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160)
    private String supplierItemCode;

    /** 批号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120)
    private String batchNo;

    /** 克重。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal weight;

    /** 幅宽。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal width;

    /** 损耗率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal lossRate;

    /** 超交比例（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal overRate;

    /** 供应商单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50)
    private String supplierUnit;

    /** 换算率。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal unitRate;

    /** 供应商数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal supplierQty;

    /** 供应商单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal supplierPrice;

    /** 计划交期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate plannedDueDate;

    /** 使用部位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160)
    private String part;

    /** 纸筒。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal paperWeight;

    /** 空差。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal tareWeight;

    /** 整布重量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal rollWeight;

    /** 每公斤米数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal metersPerKg;

    /** 净价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal netPrice;

    /** 生产单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String productionNo;

    /** 款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160)
    private String styleCode;

    /** PO。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String po;

    /** 客户色号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    private String customerColorCode;

    /** 客户颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 180)
    private String customerColor;

    /** 生产订单英文颜色，与客户颜色、色号分开授权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 180)
    private String colorNameEn;

    /** 国家地区。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160)
    private String countryName;

    /** 装运港。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160)
    private String loadPort;

    /** 目的港。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160)
    private String arrivalPort;

    /** 运输方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160)
    private String transportName;

    /** 原交期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate originalDueDate;

    /** 工厂交期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate factoryDueDate;

    /** 渠道。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120)
    private String channel;

    /** 正唛。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String mainMark;

    /** 侧唛。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String sideMark;

    /** 成本价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal costPrice;

    /** 加工单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal processingPrice;

    /** 报关单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal customsPrice;

    /** 配比。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal ratio;

    /** 配比数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero
    private Integer ratioQty;

    /** 入口建议仅跟踪单头，明细独立记录出现过的键，区分省略和显式清空。 */
    private void record(String key) {
        var previous = RequestUtil.getSubmittedProperties(this);
        var submitted = previous == null ? new LinkedHashSet<String>() : new LinkedHashSet<>(previous);
        submitted.add(key);
        RequestUtil.recordSubmittedProperties(this, submitted);
    }

    /** 记录明细已提交的 itemId。 */
    public void setItemId(Long value) {
        record("itemId");
        this.itemId = value;
    }

    /** 记录明细已提交的 spec。 */
    public void setSpec(String value) {
        record("spec");
        this.spec = value;
    }

    /** 记录明细已提交的 color。 */
    public void setColor(String value) {
        record("color");
        this.color = value;
    }

    /** 记录明细已提交的 sizeName。 */
    public void setSizeName(String value) {
        record("sizeName");
        this.sizeName = value;
    }

    /** 区分未改选和主动清空规格。 */
    public void setSkuId(Long value) {
        record("skuId");
        this.skuId = value;
    }

    /** 规格版本须与本次提交的规格主键同时出现。 */
    public void setSkuVersion(Integer value) {
        record("skuVersion");
        this.skuVersion = value;
    }

    /** 记录明细已提交的 unitName。 */
    public void setUnitName(String value) {
        record("unitName");
        this.unitName = value;
    }

    /** 记录明细已提交的 quantity。 */
    public void setQuantity(BigDecimal value) {
        record("quantity");
        this.quantity = value;
    }

    /** 记录明细已提交的 price。 */
    public void setPrice(BigDecimal value) {
        record("price");
        this.price = value;
    }

    /** 记录明细已提交的 rolls。 */
    public void setRolls(Integer value) {
        record("rolls");
        this.rolls = value;
    }

    /** 记录明细已提交的 dueDate。 */
    public void setDueDate(LocalDate value) {
        record("dueDate");
        this.dueDate = value;
    }

    /** 记录明细已提交的 note。 */
    public void setNote(String value) {
        record("note");
        this.note = value;
    }

    /** 色号可清空，显式提交与遗留客户端省略分开处理。 */
    public void setColorCode(String value) {
        record("colorCode");
        this.colorCode = value;
    }

    /** 供应商色号可清空，显式提交与遗留客户端省略分开处理。 */
    public void setSupplierColorCode(String value) {
        record("supplierColorCode");
        this.supplierColorCode = value;
    }

    /** 供应商料号可清空，显式提交与遗留客户端省略分开处理。 */
    public void setSupplierItemCode(String value) {
        record("supplierItemCode");
        this.supplierItemCode = value;
    }

    /** 批号可清空，显式提交与遗留客户端省略分开处理。 */
    public void setBatchNo(String value) {
        record("batchNo");
        this.batchNo = value;
    }

    /** 克重可清空，显式提交与遗留客户端省略分开处理。 */
    public void setWeight(BigDecimal value) {
        record("weight");
        this.weight = value;
    }

    /** 幅宽可清空，显式提交与遗留客户端省略分开处理。 */
    public void setWidth(BigDecimal value) {
        record("width");
        this.width = value;
    }

    /** 损耗率（%）可清空，显式提交与遗留客户端省略分开处理。 */
    public void setLossRate(BigDecimal value) {
        record("lossRate");
        this.lossRate = value;
    }

    /** 超交比例（%）可清空，显式提交与遗留客户端省略分开处理。 */
    public void setOverRate(BigDecimal value) {
        record("overRate");
        this.overRate = value;
    }

    /** 供应商单位可清空，显式提交与遗留客户端省略分开处理。 */
    public void setSupplierUnit(String value) {
        record("supplierUnit");
        this.supplierUnit = value;
    }

    /** 换算率可清空，显式提交与遗留客户端省略分开处理。 */
    public void setUnitRate(BigDecimal value) {
        record("unitRate");
        this.unitRate = value;
    }

    /** 供应商数量可清空，显式提交与遗留客户端省略分开处理。 */
    public void setSupplierQty(BigDecimal value) {
        record("supplierQty");
        this.supplierQty = value;
    }

    /** 供应商单价可清空，显式提交与遗留客户端省略分开处理。 */
    public void setSupplierPrice(BigDecimal value) {
        record("supplierPrice");
        this.supplierPrice = value;
    }

    /** 计划交期可清空，显式提交与遗留客户端省略分开处理。 */
    public void setPlannedDueDate(LocalDate value) {
        record("plannedDueDate");
        this.plannedDueDate = value;
    }

    /** 使用部位可清空，显式提交与遗留客户端省略分开处理。 */
    public void setPart(String value) {
        record("part");
        this.part = value;
    }

    /** 纸筒可清空，显式提交与遗留客户端省略分开处理。 */
    public void setPaperWeight(BigDecimal value) {
        record("paperWeight");
        this.paperWeight = value;
    }

    /** 空差可清空，显式提交与遗留客户端省略分开处理。 */
    public void setTareWeight(BigDecimal value) {
        record("tareWeight");
        this.tareWeight = value;
    }

    /** 整布重量可清空，显式提交与遗留客户端省略分开处理。 */
    public void setRollWeight(BigDecimal value) {
        record("rollWeight");
        this.rollWeight = value;
    }

    /** 每公斤米数可清空，显式提交与遗留客户端省略分开处理。 */
    public void setMetersPerKg(BigDecimal value) {
        record("metersPerKg");
        this.metersPerKg = value;
    }

    /** 净价可清空，显式提交与遗留客户端省略分开处理。 */
    public void setNetPrice(BigDecimal value) {
        record("netPrice");
        this.netPrice = value;
    }

    /** 生产单号可清空，显式提交与遗留客户端省略分开处理。 */
    public void setProductionNo(String value) {
        record("productionNo");
        this.productionNo = value;
    }

    /** 款号可清空，显式提交与遗留客户端省略分开处理。 */
    public void setStyleCode(String value) {
        record("styleCode");
        this.styleCode = value;
    }

    /** PO可清空，显式提交与遗留客户端省略分开处理。 */
    public void setPo(String value) {
        record("po");
        this.po = value;
    }

    /** 客户色号可清空，显式提交与遗留客户端省略分开处理。 */
    public void setCustomerColorCode(String value) {
        record("customerColorCode");
        this.customerColorCode = value;
    }

    /** 客户颜色可清空，显式提交与遗留客户端省略分开处理。 */
    public void setCustomerColor(String value) {
        record("customerColor");
        this.customerColor = value;
    }

    /**
     * 标记本次实际提交的英文颜色，保证旧客户端省略该键时保留历史值。
     * 执行流程：登记提交键 -> 写入值，传入空值时由授权合并决定能否清空。
     * @param value 本次填写的英文颜色或显式清空值
     */
    public void setColorNameEn(String value) {
        // 使用明细已有的字段跟踪机制区分未提交和主动置空。
        record("colorNameEn");
        this.colorNameEn = value;
    }

    /** 国家地区可清空，显式提交与遗留客户端省略分开处理。 */
    public void setCountryName(String value) {
        record("countryName");
        this.countryName = value;
    }

    /** 装运港可清空，显式提交与遗留客户端省略分开处理。 */
    public void setLoadPort(String value) {
        record("loadPort");
        this.loadPort = value;
    }

    /** 目的港可清空，显式提交与遗留客户端省略分开处理。 */
    public void setArrivalPort(String value) {
        record("arrivalPort");
        this.arrivalPort = value;
    }

    /** 运输方式可清空，显式提交与遗留客户端省略分开处理。 */
    public void setTransportName(String value) {
        record("transportName");
        this.transportName = value;
    }

    /** 原交期可清空，显式提交与遗留客户端省略分开处理。 */
    public void setOriginalDueDate(LocalDate value) {
        record("originalDueDate");
        this.originalDueDate = value;
    }

    /** 工厂交期可清空，显式提交与遗留客户端省略分开处理。 */
    public void setFactoryDueDate(LocalDate value) {
        record("factoryDueDate");
        this.factoryDueDate = value;
    }

    /** 渠道可清空，显式提交与遗留客户端省略分开处理。 */
    public void setChannel(String value) {
        record("channel");
        this.channel = value;
    }

    /** 正唛可清空，显式提交与遗留客户端省略分开处理。 */
    public void setMainMark(String value) {
        record("mainMark");
        this.mainMark = value;
    }

    /** 侧唛可清空，显式提交与遗留客户端省略分开处理。 */
    public void setSideMark(String value) {
        record("sideMark");
        this.sideMark = value;
    }

    /** 成本价可清空，显式提交与遗留客户端省略分开处理。 */
    public void setCostPrice(BigDecimal value) {
        record("costPrice");
        this.costPrice = value;
    }

    /** 加工单价可清空，显式提交与遗留客户端省略分开处理。 */
    public void setProcessingPrice(BigDecimal value) {
        record("processingPrice");
        this.processingPrice = value;
    }

    /** 报关单价可清空，显式提交与遗留客户端省略分开处理。 */
    public void setCustomsPrice(BigDecimal value) {
        record("customsPrice");
        this.customsPrice = value;
    }

    /** 配比可清空，显式提交与遗留客户端省略分开处理。 */
    public void setRatio(BigDecimal value) {
        record("ratio");
        this.ratio = value;
    }

    /** 配比数量可清空，显式提交与遗留客户端省略分开处理。 */
    public void setRatioQty(Integer value) {
        record("ratioQty");
        this.ratioQty = value;
    }

    /** 明确记录成衣色号是否提交，支持清空可选值。 */
    public void setOrderColorCode(String value) {
        record("orderColorCode");
        this.orderColorCode = value;
    }

    /** 明确记录成衣颜色是否提交，支持清空可选值。 */
    public void setOrderColor(String value) {
        record("orderColor");
        this.orderColor = value;
    }

    /** 明确记录成衣尺码是否提交，支持清空可选值。 */
    public void setOrderSize(String value) {
        record("orderSize");
        this.orderSize = value;
    }

    /** 明确记录订单数是否提交，支持清空可选值。 */
    public void setOrderQty(BigDecimal value) {
        record("orderQty");
        this.orderQty = value;
    }

    /** 明确记录单耗是否提交，支持清空可选值。 */
    public void setSingleQty(BigDecimal value) {
        record("singleQty");
        this.singleQty = value;
    }

    /** 明确记录用量单位是否提交，支持清空可选值。 */
    public void setUsageUnit(String value) {
        record("usageUnit");
        this.usageUnit = value;
    }

    /** 明确记录季节是否提交，支持清空可选值。 */
    public void setLineSeason(String value) {
        record("lineSeason");
        this.lineSeason = value;
    }

    /** 明确记录波段是否提交，支持清空可选值。 */
    public void setLineWave(String value) {
        record("lineWave");
        this.lineWave = value;
    }

    /** 明确记录供应商颜色是否提交，支持清空可选值。 */
    public void setSupplierColor(String value) {
        record("supplierColor");
        this.supplierColor = value;
    }

    /** 明确记录用途是否提交，支持清空可选值。 */
    public void setPurpose(String value) {
        record("purpose");
        this.purpose = value;
    }

    /** 明确记录起订量是否提交，支持清空可选值。 */
    public void setMinQty(BigDecimal value) {
        record("minQty");
        this.minQty = value;
    }

    /** 明确记录价格类型是否提交，支持清空可选值。 */
    public void setPriceType(String value) {
        record("priceType");
        this.priceType = value;
    }

    /** 明确记录物料来源是否提交，支持清空可选值。 */
    public void setMateSource(String value) {
        record("mateSource");
        this.mateSource = value;
    }

    /** 切换为历史文字时支持显式解绑。 */
    public void setSourceOrderId(Long value) {
        record("sourceOrderId");
        this.sourceOrderId = value;
    }
}
