package com.diluxue.diplus.boot.module.business.product.item.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 每条价格关联一个确定规格，客户与价格类型只选其一。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_customer_price")
public class ProductCustomerPriceEntity extends BaseEntity {

    /** 定价记录。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 货品规格。 */
    @SerializeAsString
    private Long skuId;

    /** 授权客户。 */
    @SerializeAsString
    private Long customerId;

    /** 客户档案的价格类型。 */
    private String priceType;

    /** 已指定的销售订单 PO，空表示客户通用价。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String po;

    /** 销售单价（元）。 */
    private BigDecimal price;

    /** 生效日期，空为不限。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate effectiveFrom;

    /** 截止日期，空为不限。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate effectiveTo;

    /** 备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;

    /** 审核状态。 */
    private Boolean approvedFlag;

    /** 审核人。 */
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long approverId;

    /** 审核时间。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime approveTime;

    /** 乐观锁版本。 */
    @Version
    private Integer version;

    /** 删除状态。 */
    @TableLogic
    private Boolean deleted;
}
