package com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 尺寸部位整分类原子保存中的单行明细 DTO。
 *
 * <p>参照 {@code ProductItemColorUpdateDTO} 通过 {@code @JsonIgnore submittedFields} + 显式 setter 跟踪每个可写业务字段的提交状态，
 * 供服务层结合 {@code FieldAccess.canEdit} 严格区分省略、显式清空、{@code 0}/{@code false} 与无权夹带。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductSizePartBatchRowDTO {
    /** 随行保存，按新增或编辑动作逐项校验动态字段权限。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 尺寸部位主键 ID（留空视为新增行，非空视为修改行且必须携带 version）。 */
    @Schema(description = "主键 ID（新增留空，编辑必填）")
    @SerializeAsString
    @Positive(message = "尺寸部位 ID 必须为正数")
    private Long id;

    /** 期望乐观锁版本号（修改行必填）。 */
    @Schema(description = "乐观锁版本号（编辑必填）")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /** 记录本行实际提交的可写业务字段集合，不接收客户端传入。 */
    @JsonIgnore
    private final Set<String> submittedFields = new HashSet<>();

    /** 尺寸部位编码（新增留空自动发 ZP 码，手填去首尾空白按原文保存）。 */
    @Schema(description = "编码")
    @Size(max = 50, message = "尺寸部位编码最多 50 字符")
    private String code;

    /** 尺寸部位名称（必填）。 */
    @Schema(description = "名称")
    @Size(max = 100, message = "尺寸部位名称最多 100 字符")
    private String name;

    /** 计量单位（新增留空默认 cm）。 */
    @Schema(description = "单位")
    @Size(max = 50, message = "单位最多 50 字符")
    private String unit;

    /** 测量方法。 */
    @Schema(description = "测量方法")
    @Size(max = 200, message = "测量方法最多 200 字符")
    private String measureMethod;

    /** 正误差（允许负值，最多 4 位小数）。 */
    @Schema(description = "正误差")
    @Digits(integer = 6, fraction = 4, message = "正误差最多 6 位整数和 4 位小数")
    private BigDecimal positiveError;

    /** 负误差（允许负值，最多 4 位小数）。 */
    @Schema(description = "负误差")
    @Digits(integer = 6, fraction = 4, message = "负误差最多 6 位整数和 4 位小数")
    private BigDecimal negativeError;

    /** 误差文本。 */
    @Schema(description = "误差文本")
    @Size(max = 100, message = "误差文本最多 100 字符")
    private String errorText;

    /** 允许公差。 */
    @Schema(description = "允许公差")
    @Size(max = 100, message = "允许公差最多 100 字符")
    private String permissibleTolerance;

    /** 前跳规则（允许负值，最多 4 位小数）。 */
    @Schema(description = "前跳规则")
    @Digits(integer = 6, fraction = 4, message = "前跳规则最多 6 位整数和 4 位小数")
    private BigDecimal preSkipRule;

    /** 后跳规则（允许负值，最多 4 位小数）。 */
    @Schema(description = "后跳规则")
    @Digits(integer = 6, fraction = 4, message = "后跳规则最多 6 位整数和 4 位小数")
    private BigDecimal nextSkipRule;

    /** 位置备注。 */
    @Schema(description = "位置备注")
    @Size(max = 500, message = "位置备注最多 500 字符")
    private String locationRemark;

    /** 测量图受保护文件 ID。 */
    @Schema(description = "测量图文件 ID")
    @SerializeAsString
    @Positive(message = "测量图文件 ID 必须为正数")
    private Long measureImageFileId;

    /**
     * 启用状态（0 停用、1 启用）。
     *
     * @see ProductArchiveEnums.EnableStatus
     */
    @Schema(description = "启用状态：0停用、1启用")
    @CheckEnum(value = ProductArchiveEnums.EnableStatus.class, message = "启用状态取值不合法")
    private Integer status;

    /** 分类内排序号（非负整数）。 */
    @Schema(description = "排序号")
    @Min(value = 0, message = "排序号不能小于 0")
    private Integer sortOrder;

    /** 尺码尺寸值与明细跳码值列表。 */
    @Schema(description = "尺码明细列表")
    @Valid
    private List<SizeValueInput> sizeValues;

    /** 记录 code 字段已提交。 */
    public void setCode(String code) {
        this.submittedFields.add("code");
        this.code = code;
    }

    /** 记录 name 字段已提交。 */
    public void setName(String name) {
        this.submittedFields.add("name");
        this.name = name;
    }

    /** 记录 unit 字段已提交。 */
    public void setUnit(String unit) {
        this.submittedFields.add("unit");
        this.unit = unit;
    }

    /** 记录 measureMethod 字段已提交。 */
    public void setMeasureMethod(String measureMethod) {
        this.submittedFields.add("measureMethod");
        this.measureMethod = measureMethod;
    }

    /** 记录 positiveError 字段已提交。 */
    public void setPositiveError(BigDecimal positiveError) {
        this.submittedFields.add("positiveError");
        this.positiveError = positiveError;
    }

    /** 记录 negativeError 字段已提交。 */
    public void setNegativeError(BigDecimal negativeError) {
        this.submittedFields.add("negativeError");
        this.negativeError = negativeError;
    }

    /** 记录 errorText 字段已提交。 */
    public void setErrorText(String errorText) {
        this.submittedFields.add("errorText");
        this.errorText = errorText;
    }

    /** 记录 permissibleTolerance 字段已提交。 */
    public void setPermissibleTolerance(String permissibleTolerance) {
        this.submittedFields.add("permissibleTolerance");
        this.permissibleTolerance = permissibleTolerance;
    }

    /** 记录 preSkipRule 字段已提交。 */
    public void setPreSkipRule(BigDecimal preSkipRule) {
        this.submittedFields.add("preSkipRule");
        this.preSkipRule = preSkipRule;
    }

    /** 记录 nextSkipRule 字段已提交。 */
    public void setNextSkipRule(BigDecimal nextSkipRule) {
        this.submittedFields.add("nextSkipRule");
        this.nextSkipRule = nextSkipRule;
    }

    /** 记录 locationRemark 字段已提交。 */
    public void setLocationRemark(String locationRemark) {
        this.submittedFields.add("locationRemark");
        this.locationRemark = locationRemark;
    }

    /** 记录 measureImageFileId 字段已提交。 */
    public void setMeasureImageFileId(Long measureImageFileId) {
        this.submittedFields.add("measureImageFileId");
        this.measureImageFileId = measureImageFileId;
    }

    /** 记录 status 字段已提交。 */
    public void setStatus(Integer status) {
        this.submittedFields.add("status");
        this.status = status;
    }

    /** 记录 sortOrder 字段已提交。 */
    public void setSortOrder(Integer sortOrder) {
        this.submittedFields.add("sortOrder");
        this.sortOrder = sortOrder;
    }

    /** 记录 sizeValues 字段已提交。 */
    public void setSizeValues(List<SizeValueInput> sizeValues) {
        this.submittedFields.add("sizeValues");
        this.sizeValues = sizeValues;
    }

    /**
     * 判断指定行属性是否在本次请求中被显式提交。
     *
     * <p>执行流程：步骤一 -> 核对字段名是否存在于 submittedFields 集合。</p>
     *
     * @param field 字段属性名
     * @return 已提交返回 {@code true}
     */
    public boolean isSubmitted(String field) {
        return this.submittedFields.contains(field);
    }

    /**
     * 单尺码尺寸值与明细跳码输入项。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class SizeValueInput {

        /** 关联尺码 ID（必填，须归属当前分类所绑尺码组）。 */
        @Schema(description = "尺码 ID")
        @SerializeAsString
        @NotNull(message = "尺码 ID 不能为空")
        @Positive(message = "尺码 ID 必须为正数")
        private Long sizeId;

        /** 尺寸值（非负，最多 4 位小数，可空）。 */
        @Schema(description = "尺寸值")
        @DecimalMin(value = "0", message = "尺寸值不能小于 0")
        @Digits(integer = 6, fraction = 4, message = "尺寸值最多 6 位整数和 4 位小数")
        private BigDecimal sizeValue;

        /** 明细跳码值（允许负档差，最多 4 位小数，可空）。 */
        @Schema(description = "明细跳码值")
        @Digits(integer = 6, fraction = 4, message = "明细跳码值最多 6 位整数和 4 位小数")
        private BigDecimal skipValue;
    }
}
