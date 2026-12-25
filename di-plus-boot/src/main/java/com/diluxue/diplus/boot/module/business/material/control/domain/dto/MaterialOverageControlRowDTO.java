package com.diluxue.diplus.boot.module.business.material.control.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/**
 * 物料超数控制批量保存（仅增改）中的单行明细 DTO。
 *
 * <p>通过 {@code @JsonIgnore submittedFields} 与显式 setter 精确跟踪本行实际提交的业务字段，
 * 供服务层在事务锁内结合 {@code FieldAccess.canEdit} 严格区分省略（保留原值）、显式清空、
 * 有效 {@code 0} 值与无权夹带。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class MaterialOverageControlRowDTO {
    /** 随行保存，按新增或编辑动作逐项校验动态字段权限。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 规则主键 ID（留空视为新增行，非空视为修改行且必须携带 version）。 */
    @Schema(description = "规则主键 ID（新增留空，编辑必填）")
    @SerializeAsString
    @Positive(message = "规则 ID 必须为正数")
    private Long id;

    /** 期望乐观锁版本号（修改行必填）。 */
    @Schema(description = "乐观锁版本号（编辑必填）")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /** 记录本行本次请求实际提交的可写业务字段集合，不接收客户端传入。 */
    @JsonIgnore
    private final Set<String> submittedFields = new HashSet<>();

    /**
     * 控制主体编码：1 供应商、2 物料。
     *
     * @see MaterialOverageControlEnums.BillType
     */
    @Schema(description = "控制主体：1供应商、2物料")
    @CheckEnum(value = MaterialOverageControlEnums.BillType.class, message = "控制主体取值不合法")
    private Integer billType;

    /** 供应商 ID（0 表示不按供应商）。 */
    @Schema(description = "供应商 ID")
    @SerializeAsString
    @PositiveOrZero(message = "供应商 ID 不能为负数")
    private Long providerId;

    /**
     * 物料维度编码：1 按物料、2 按物料分类。
     *
     * @see MaterialOverageControlEnums.MateType
     */
    @Schema(description = "物料维度：1按物料、2按物料分类")
    @CheckEnum(value = MaterialOverageControlEnums.MateType.class, message = "物料维度取值不合法")
    private Integer mateType;

    /** 物料 ID（0 表示全物料兜底或按分类）。 */
    @Schema(description = "物料 ID")
    @SerializeAsString
    @PositiveOrZero(message = "物料 ID 不能为负数")
    private Long materialId;

    /** 物料分类 ID（0 表示按物料或全物料兜底）。 */
    @Schema(description = "物料分类 ID")
    @SerializeAsString
    @PositiveOrZero(message = "物料分类 ID 不能为负数")
    private Long categoryId;

    /**
     * 单据类别编码（1–12）。
     *
     * @see MaterialOverageControlEnums.DataType
     */
    @Schema(description = "单据类别：1–12")
    @CheckEnum(value = MaterialOverageControlEnums.DataType.class, message = "单据类别取值不合法")
    private Integer dataType;

    /**
     * 超数类型编码：1 按明细数量、2 按分类合计、3 按明细汇总。
     *
     * @see MaterialOverageControlEnums.SuperNumberType
     */
    @Schema(description = "超数类型：1按明细数量、2按分类合计、3按明细汇总")
    @CheckEnum(value = MaterialOverageControlEnums.SuperNumberType.class, message = "超数类型取值不合法")
    private Integer superNumberType;

    /** 展示排序序号（非负整数）。 */
    @Schema(description = "序号")
    @Min(value = 0, message = "序号不能小于 0")
    private Integer sortOrder;

    /** 最小数量（不包含，非负且最多 4 位小数，可空）。 */
    @Schema(description = "最小数量（不包含）")
    @DecimalMin(value = "0", message = "最小数量不能为负数")
    @Digits(integer = 10, fraction = 4, message = "最小数量最多 10 位整数和 4 位小数")
    private BigDecimal minQty;

    /** 最大数量（包含，非负且最多 4 位小数，可空，服务层复核严格大于 0）。 */
    @Schema(description = "最大数量（包含）")
    @DecimalMin(value = "0", message = "最大数量不能为负数")
    @Digits(integer = 10, fraction = 4, message = "最大数量最多 10 位整数和 4 位小数")
    private BigDecimal maxQty;

    /**
     * 控制方式编码：1 物料数量、2 比例、3 订单数量。
     *
     * @see MaterialOverageControlEnums.ControlType
     */
    @Schema(description = "控制方式：1物料数量、2比例、3订单数量")
    @CheckEnum(value = MaterialOverageControlEnums.ControlType.class, message = "控制方式取值不合法")
    private Integer controlType;

    /** 超数率（%，非负且最多 4 位小数）。 */
    @Schema(description = "超数率(%)")
    @DecimalMin(value = "0", message = "超数率不能为负数")
    @Digits(integer = 6, fraction = 4, message = "超数率最多 6 位整数和 4 位小数")
    private BigDecimal overRate;

    /** 超数值（非负且最多 4 位小数）。 */
    @Schema(description = "超数值")
    @DecimalMin(value = "0", message = "超数值不能为负数")
    @Digits(integer = 10, fraction = 4, message = "超数值最多 10 位整数和 4 位小数")
    private BigDecimal overQty;

    /** 超数上限（可空表示不封顶，非空必须严格大于 0 且最多 4 位小数）。 */
    @Schema(description = "超数上限")
    @Digits(integer = 10, fraction = 4, message = "超数上限最多 10 位整数和 4 位小数")
    private BigDecimal overLimit;

    /** 备注。 */
    @Schema(description = "备注")
    @Size(max = 500, message = "备注最多 500 字符")
    private String remark;

    /** 记录 billType 字段已提交。 */
    public void setBillType(Integer billType) {
        this.submittedFields.add("billType");
        this.billType = billType;
    }

    /** 记录 providerId 字段已提交。 */
    public void setProviderId(Long providerId) {
        this.submittedFields.add("providerId");
        this.providerId = providerId;
    }

    /** 记录 mateType 字段已提交。 */
    public void setMateType(Integer mateType) {
        this.submittedFields.add("mateType");
        this.mateType = mateType;
    }

    /** 记录 materialId 字段已提交。 */
    public void setMaterialId(Long materialId) {
        this.submittedFields.add("materialId");
        this.materialId = materialId;
    }

    /** 记录 categoryId 字段已提交。 */
    public void setCategoryId(Long categoryId) {
        this.submittedFields.add("categoryId");
        this.categoryId = categoryId;
    }

    /** 记录 dataType 字段已提交。 */
    public void setDataType(Integer dataType) {
        this.submittedFields.add("dataType");
        this.dataType = dataType;
    }

    /** 记录 superNumberType 字段已提交。 */
    public void setSuperNumberType(Integer superNumberType) {
        this.submittedFields.add("superNumberType");
        this.superNumberType = superNumberType;
    }

    /** 记录 sortOrder 字段已提交。 */
    public void setSortOrder(Integer sortOrder) {
        this.submittedFields.add("sortOrder");
        this.sortOrder = sortOrder;
    }

    /** 记录 minQty 字段已提交。 */
    public void setMinQty(BigDecimal minQty) {
        this.submittedFields.add("minQty");
        this.minQty = minQty;
    }

    /** 记录 maxQty 字段已提交。 */
    public void setMaxQty(BigDecimal maxQty) {
        this.submittedFields.add("maxQty");
        this.maxQty = maxQty;
    }

    /** 记录 controlType 字段已提交。 */
    public void setControlType(Integer controlType) {
        this.submittedFields.add("controlType");
        this.controlType = controlType;
    }

    /** 记录 overRate 字段已提交。 */
    public void setOverRate(BigDecimal overRate) {
        this.submittedFields.add("overRate");
        this.overRate = overRate;
    }

    /** 记录 overQty 字段已提交。 */
    public void setOverQty(BigDecimal overQty) {
        this.submittedFields.add("overQty");
        this.overQty = overQty;
    }

    /** 记录 overLimit 字段已提交。 */
    public void setOverLimit(BigDecimal overLimit) {
        this.submittedFields.add("overLimit");
        this.overLimit = overLimit;
    }

    /** 记录 remark 字段已提交。 */
    public void setRemark(String remark) {
        this.submittedFields.add("remark");
        this.remark = remark;
    }

    /**
     * 判断指定业务字段是否在本次请求中被显式提交。
     *
     * <p>执行流程：步骤一 -> 查询 submittedFields 集合判断是否包含目标字段名。</p>
     *
     * @param field 业务字段名
     * @return 已提交返回 {@code true}
     */
    public boolean isSubmitted(String field) {
        return this.submittedFields.contains(field);
    }
}
