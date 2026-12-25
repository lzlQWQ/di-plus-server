package com.diluxue.diplus.boot.module.business.product.route.domain.dto;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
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
import java.util.List;
import java.util.Set;

/**
 * 款工艺路线整款保存中的单行明细提交参数。
 *
 * <p>参照 {@code ProductSizePartBatchRowDTO} 与 {@code ProductItemColorUpdateDTO}，
 * 通过 {@code @JsonIgnore submittedFields} 与 19 个显式 setter 精确跟踪本次请求实际提交的可写字段，
 * 供服务层结合 {@code FieldAccess.canEdit} 严格区分省略、显式清空、有效 {@code 0} 与无权夹带。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductItemRouteRowDTO implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;


    /** 工艺路线主键 ID（留空视为新增行，非空视为修改行且必须携带 version）。 */
    @Schema(description = "路线主键 ID（新增留空，编辑必填）")
    @SerializeAsString
    @Positive(message = "工艺路线 ID 必须为正数")
    private Long id;

    /** 行乐观锁版本号（修改行必填）。 */
    @Schema(description = "行乐观锁版本号（编辑必填）")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /** 记录本行实际提交的可写业务字段集合，不接收客户端传入。 */
    @JsonIgnore
    private final Set<String> submittedFields = new HashSet<>();

    /** 套装子款号 ID（仅套装款允许填写）。 */
    @Schema(description = "套装子款号 ID")
    @SerializeAsString
    @Positive(message = "子款号 ID 必须为正数")
    private Long subItemId;

    /** 款内排序序号（非负整数）。 */
    @Schema(description = "序号")
    @Min(value = 0, message = "序号不能小于 0")
    private Integer sortOrder;

    /** 外发工序 ID（必填）。 */
    @Schema(description = "外发工序 ID")
    @SerializeAsString
    @Positive(message = "外发工序 ID 必须为正数")
    private Long outsourceId;

    /** 加工厂 ID。 */
    @Schema(description = "加工厂 ID")
    @SerializeAsString
    @Positive(message = "加工厂 ID 必须为正数")
    private Long factoryId;

    /** 工序部位 ID。 */
    @Schema(description = "工序部位 ID")
    @SerializeAsString
    @Positive(message = "工序部位 ID 必须为正数")
    private Long partId;

    /** 花型编码（参与同款五元组唯一键）。 */
    @Schema(description = "花型编码")
    @Size(max = 100, message = "花型编码最多 100 字符")
    private String patternCode;

    /** 花型名称。 */
    @Schema(description = "花型名称")
    @Size(max = 200, message = "花型名称最多 200 字符")
    private String patternName;

    /** 币种 ID。 */
    @Schema(description = "币种 ID")
    @SerializeAsString
    @Positive(message = "币种 ID 必须为正数")
    private Long currencyId;

    /** 汇率（非负高精度数值，最多 14 位整数和 10 位小数，对齐 decimal(24,10)）。 */
    @Schema(description = "汇率")
    @DecimalMin(value = "0", message = "汇率不能小于 0")
    @Digits(integer = 14, fraction = 10, message = "汇率最多 14 位整数和 10 位小数")
    private BigDecimal exchangeRate;

    /** 原币单价（非负数值，最多 8 位整数和 4 位小数）。 */
    @Schema(description = "原币单价")
    @DecimalMin(value = "0", message = "原币单价不能小于 0")
    @Digits(integer = 8, fraction = 4, message = "原币单价最多 8 位整数和 4 位小数")
    private BigDecimal originalPrice;

    /** 本币工价（非负数值，最多 8 位整数和 4 位小数）。 */
    @Schema(description = "本币工价")
    @DecimalMin(value = "0", message = "工价不能小于 0")
    @Digits(integer = 8, fraction = 4, message = "工价最多 8 位整数和 4 位小数")
    private BigDecimal price;

    /** 其他费用（非负数值，最多 8 位整数和 4 位小数）。 */
    @Schema(description = "其他费用")
    @DecimalMin(value = "0", message = "其他费用不能小于 0")
    @Digits(integer = 8, fraction = 4, message = "其他费用最多 8 位整数和 4 位小数")
    private BigDecimal otherCost;

    /** 成衣颜色 ID 有序列表（本款 {@code product_item_color.id}）。 */
    @Schema(description = "成衣颜色 ID 列表")
    @SerializeElementsAsString
    private List<Long> colorIds;

    /** 工艺说明。 */
    @Schema(description = "工艺说明")
    @Size(max = 1000, message = "工艺说明最多 1000 字符")
    private String craftRemark;

    /** 备注。 */
    @Schema(description = "备注")
    @Size(max = 500, message = "备注最多 500 字符")
    private String remark;

    /** 受保护工艺图文件 ID 有序列表。 */
    @Schema(description = "工艺图文件 ID 列表")
    @SerializeElementsAsString
    private List<Long> imageFileIds;

    /** 受保护颜色图示文件 ID 有序列表。 */
    @Schema(description = "颜色图示文件 ID 列表")
    @SerializeElementsAsString
    private List<Long> colorImageFileIds;

    /** 受保护位置图文件 ID 有序列表。 */
    @Schema(description = "位置图文件 ID 列表")
    @SerializeElementsAsString
    private List<Long> positionImageFileIds;

    /** 受保护附件文件 ID 有序列表。 */
    @Schema(description = "附件文件 ID 列表")
    @SerializeElementsAsString
    private List<Long> attachmentFileIds;

    /**
     * 设置套装子款号 ID 并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 subItemId 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param subItemId 套装子款号 ID
     */
    public void setSubItemId(Long subItemId) {
        this.submittedFields.add("subItemId");
        this.subItemId = subItemId;
    }

    /**
     * 设置序号并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 sortOrder 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param sortOrder 序号
     */
    public void setSortOrder(Integer sortOrder) {
        this.submittedFields.add("sortOrder");
        this.sortOrder = sortOrder;
    }

    /**
     * 设置外发工序 ID 并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 outsourceId 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param outsourceId 外发工序 ID
     */
    public void setOutsourceId(Long outsourceId) {
        this.submittedFields.add("outsourceId");
        this.outsourceId = outsourceId;
    }

    /**
     * 设置加工厂 ID 并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 factoryId 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param factoryId 加工厂 ID
     */
    public void setFactoryId(Long factoryId) {
        this.submittedFields.add("factoryId");
        this.factoryId = factoryId;
    }

    /**
     * 设置工序部位 ID 并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 partId 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param partId 工序部位 ID
     */
    public void setPartId(Long partId) {
        this.submittedFields.add("partId");
        this.partId = partId;
    }

    /**
     * 设置花型编码并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 patternCode 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param patternCode 花型编码
     */
    public void setPatternCode(String patternCode) {
        this.submittedFields.add("patternCode");
        this.patternCode = patternCode;
    }

    /**
     * 设置花型名称并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 patternName 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param patternName 花型名称
     */
    public void setPatternName(String patternName) {
        this.submittedFields.add("patternName");
        this.patternName = patternName;
    }

    /**
     * 设置币种 ID 并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 currencyId 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param currencyId 币种 ID
     */
    public void setCurrencyId(Long currencyId) {
        this.submittedFields.add("currencyId");
        this.currencyId = currencyId;
    }

    /**
     * 设置汇率并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 exchangeRate 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param exchangeRate 汇率
     */
    public void setExchangeRate(BigDecimal exchangeRate) {
        this.submittedFields.add("exchangeRate");
        this.exchangeRate = exchangeRate;
    }

    /**
     * 设置原币单价并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 originalPrice 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param originalPrice 原币单价
     */
    public void setOriginalPrice(BigDecimal originalPrice) {
        this.submittedFields.add("originalPrice");
        this.originalPrice = originalPrice;
    }

    /**
     * 设置本币工价并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 price 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param price 本币工价
     */
    public void setPrice(BigDecimal price) {
        this.submittedFields.add("price");
        this.price = price;
    }

    /**
     * 设置其他费用并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 otherCost 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param otherCost 其他费用
     */
    public void setOtherCost(BigDecimal otherCost) {
        this.submittedFields.add("otherCost");
        this.otherCost = otherCost;
    }

    /**
     * 设置成衣颜色 ID 列表并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 colorIds 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param colorIds 本款款色 ID 列表
     */
    public void setColorIds(List<Long> colorIds) {
        this.submittedFields.add("colorIds");
        this.colorIds = colorIds;
    }

    /**
     * 设置工艺说明并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 craftRemark 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param craftRemark 工艺说明
     */
    public void setCraftRemark(String craftRemark) {
        this.submittedFields.add("craftRemark");
        this.craftRemark = craftRemark;
    }

    /**
     * 设置备注并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 remark 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param remark 备注
     */
    public void setRemark(String remark) {
        this.submittedFields.add("remark");
        this.remark = remark;
    }

    /**
     * 设置工艺图文件 ID 列表并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 imageFileIds 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param imageFileIds 工艺图文件 ID 列表
     */
    public void setImageFileIds(List<Long> imageFileIds) {
        this.submittedFields.add("imageFileIds");
        this.imageFileIds = imageFileIds;
    }

    /**
     * 设置颜色图示文件 ID 列表并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 colorImageFileIds 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param colorImageFileIds 颜色图示文件 ID 列表
     */
    public void setColorImageFileIds(List<Long> colorImageFileIds) {
        this.submittedFields.add("colorImageFileIds");
        this.colorImageFileIds = colorImageFileIds;
    }

    /**
     * 设置位置图文件 ID 列表并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 positionImageFileIds 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param positionImageFileIds 位置图文件 ID 列表
     */
    public void setPositionImageFileIds(List<Long> positionImageFileIds) {
        this.submittedFields.add("positionImageFileIds");
        this.positionImageFileIds = positionImageFileIds;
    }

    /**
     * 设置附件文件 ID 列表并标记已提交。
     *
     * <p>执行流程：步骤一 -> 记录 attachmentFileIds 提交状态 -> 步骤二 -> 写入字段值。</p>
     *
     * @param attachmentFileIds 附件文件 ID 列表
     */
    public void setAttachmentFileIds(List<Long> attachmentFileIds) {
        this.submittedFields.add("attachmentFileIds");
        this.attachmentFileIds = attachmentFileIds;
    }

    /**
     * 判断指定业务字段是否在本次请求中被显式提交。
     *
     * <p>执行流程：步骤一 -> 检查 submittedFields 集合是否包含目标字段名。</p>
     *
     * @param field 字段属性名
     * @return 已提交返回 {@code true}
     */
    public boolean isSubmitted(String field) {
        return this.submittedFields.contains(field);
    }
}
