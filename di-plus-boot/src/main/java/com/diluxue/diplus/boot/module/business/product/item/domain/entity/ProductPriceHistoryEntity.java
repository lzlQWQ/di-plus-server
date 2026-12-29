package com.diluxue.diplus.boot.module.business.product.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 定价变化前保存的只读原值，同一来源版本只写一次，不接收客户端主键或价格历史。
 *
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_price_history")
public class ProductPriceHistoryEntity extends BaseEntity {
    /** 由统一主键策略生成。 */
    @TableId
    private Long id;

    /** 规格原价来源，与客户定价来源互斥。 */
    private Long skuId;

    /** 客户或等级价来源。 */
    private Long customerPriceId;

    /** 变更前版本。 */
    private Integer sourceVersion;

    /** 客户定价原 PO，空为通用价。 */
    private String po;

    /** 客户或等级原价，单位元。 */
    private BigDecimal price;

    /** 原吊牌价，单位元。 */
    private BigDecimal tagPrice;

    /** 原出货价，单位元。 */
    private BigDecimal outPrice;

    /** 原成本价，单位元。 */
    private BigDecimal costPrice;

    /** 原生效日期。 */
    private LocalDate effectiveFrom;

    /** 原失效日期，含当日。 */
    private LocalDate effectiveTo;
}
