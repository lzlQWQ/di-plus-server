package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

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
public class ProductItemSizeUpdateDTO {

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
