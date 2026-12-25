package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.HashSet;
import java.util.Set;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Data;

/**
 * 款码整组保存时的行数据。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
public class ProductItemSizeUpdateDTO implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;


    /** 主键 ID。 */
    @Positive
    @SerializeAsString
    private Long id;

    /** 来源尺码 ID。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long sizeId;

    /** 本款尺码编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank
    @Size(max = 64)
    private String code;

    /** 本款尺码名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank
    @Size(max = 160)
    private String name;

    /** 记录可选列的存在性，区分省略与显式清空，不接收客户端提供的字段标记。 */
    @JsonIgnore
    private final Set<String> submittedExtras = new HashSet<>();

    /** 客户编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 50)
    private String customerCode;

    /** 记录客户编码提交，包括显式清空。 */
    public void setCustomerCode(String value) {
        submittedExtras.add("customerCode");
        this.customerCode = value;
    }

    /** 客户产品名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String customerProductName;

    /** 记录客户产品名称提交，包括显式清空。 */
    public void setCustomerProductName(String value) {
        submittedExtras.add("customerProductName");
        this.customerProductName = value;
    }

    /** 单件长。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 6, fraction = 4)
    private BigDecimal pieceLength;

    /** 记录单件长提交，包括显式清空。 */
    public void setPieceLength(BigDecimal value) {
        submittedExtras.add("pieceLength");
        this.pieceLength = value;
    }

    /** 单件宽。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 6, fraction = 4)
    private BigDecimal pieceWidth;

    /** 记录单件宽提交，包括显式清空。 */
    public void setPieceWidth(BigDecimal value) {
        submittedExtras.add("pieceWidth");
        this.pieceWidth = value;
    }

    /** 单件高。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 6, fraction = 4)
    private BigDecimal pieceHeight;

    /** 记录单件高提交，包括显式清空。 */
    public void setPieceHeight(BigDecimal value) {
        submittedExtras.add("pieceHeight");
        this.pieceHeight = value;
    }

    /** 单件体积。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 8, fraction = 4)
    private BigDecimal pieceVolume;

    /** 记录单件体积提交，包括显式清空。 */
    public void setPieceVolume(BigDecimal value) {
        submittedExtras.add("pieceVolume");
        this.pieceVolume = value;
    }

    /** 净重。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 10, fraction = 6)
    private BigDecimal netWeight;

    /** 记录净重提交，包括显式清空。 */
    public void setNetWeight(BigDecimal value) {
        submittedExtras.add("netWeight");
        this.netWeight = value;
    }

    /** 本款号型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String sizeSpec;

    /** 本款杯型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 32)
    private String cupModel;

    /** 单件重量（克）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal pieceWeight;

    /** 整箱重量（克）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal cartonWeight;

    /** 每箱件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    private Integer piecesPerCarton;

    /** 尺码出货价（元）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 14, fraction = 4)
    private BigDecimal outPrice;

    /** 尺码行内的价格缺失应保留，显式提交空值才允许清空。 */
    @JsonIgnore
    private boolean priceSubmitted;

    /** 标记款码价格输入。执行流程：记录属性出现 -> 保存可空金额。 */
    public void setOutPrice(BigDecimal outPrice) {
        // 必须独立记下 null，不能只靠绑定后的值判断是否写入
        this.priceSubmitted = true;
        this.outPrice = outPrice;
    }

    /** 排序号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    private Integer sortOrder;

    /** 停用状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean disabledFlag;

    /** 乐观锁版本号。 */
    @PositiveOrZero
    private Integer version;
}
