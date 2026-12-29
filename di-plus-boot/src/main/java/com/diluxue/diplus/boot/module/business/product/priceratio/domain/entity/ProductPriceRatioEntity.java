package com.diluxue.diplus.boot.module.business.product.priceratio.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 价格系数持久化记录。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_price_ratio")
public class ProductPriceRatioEntity extends BaseEntity {

    /** 参数主键。 */
    @TableId
    private Long id;

    /** 系数编码。 */
    @DataChangeLogFieldLabel("系数编码")
    private String code;

    /** 环节。 */
    @DataChangeLogFieldLabel("环节")
    private String link;

    /** 通知类型。 */
    @DataChangeLogFieldLabel("通知类型")
    private String noticeType;

    /** 订单类型。 */
    @DataChangeLogFieldLabel("订单类型")
    private String orderType;

    /** 派工类型。 */
    @DataChangeLogFieldLabel("派工类型")
    private String dispatchType;

    /** 适用车间仓库。 */
    @DataChangeLogFieldLabel("适用车间仓库")
    private Long warehouseId;

    /** 款号分类。 */
    @DataChangeLogFieldLabel("款号分类")
    private Long categoryId;

    /** 价格系数。 */
    @DataChangeLogFieldLabel("价格系数")
    private BigDecimal multiple;

    /** 数量下限（不含）。 */
    @DataChangeLogFieldLabel("数量下限（不含）")
    private BigDecimal minQty;

    /** 数量上限（含）。 */
    @DataChangeLogFieldLabel("数量上限（含）")
    private BigDecimal maxQty;

    /** 生效日期。 */
    @DataChangeLogFieldLabel("生效日期")
    private LocalDate effectiveDate;

    /** 特殊类型。 */
    @DataChangeLogFieldLabel("特殊类型")
    private Integer specialType;

    /** 状态。 */
    @DataChangeLogFieldLabel("状态")
    private Integer state;

    /** 系统发号。 */
    @DataChangeLogFieldLabel("系统发号")
    private Boolean autoCode;

    /** 乐观锁版本号。 */
    @Version
    @DataChangeLogFieldLabel("版本号")
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
