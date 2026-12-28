package com.diluxue.diplus.boot.module.business.product.item.domain.entity;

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
 * 货品规格持久化实体。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_sku")
public class ProductSkuEntity extends BaseEntity {

    /** 主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 款号 ID。 */
    @SerializeAsString
    private Long itemId;

    /** 款色 ID。 */
    @SerializeAsString
    private Long itemColorId;

    /** 款码 ID。 */
    @SerializeAsString
    private Long itemSizeId;

    /** 款号品牌关系 ID，分品牌时填写。 */
    @SerializeAsString
    private Long itemBrandId;

    /** 条码。 */
    private String barcode;

    /** 子款号。 */
    private String subItemCode;

    /** 子款名。 */
    private String subItemName;

    /** 品牌款号。 */
    private String brandItemCode;

    /** 原条码。 */
    private String oldBarcode;

    /** 外部码。 */
    private String externalBarcode;

    /** 条码审核。 */
    private Boolean barcodeApprovedFlag;

    /** 条码审核人。 */
    @SerializeAsString
    private Long barcodeApproverId;

    /** 条码审核时间。 */
    private LocalDateTime barcodeApproveTime;

    /** 吊牌价（元）。 */
    private BigDecimal tagPrice;

    /** 出货价（元）。 */
    private BigDecimal outPrice;

    /** 成本价（元）。 */
    private BigDecimal costPrice;

    /** 价格开始日期，空值表示不限起始日。 */
    private LocalDate effectiveFrom;

    /** 价格结束日期，当日仍有效，空值表示不限截止日。 */
    private LocalDate effectiveTo;

    /** 规格价格审核状态。 */
    private Boolean priceApprovedFlag;

    /** 停用状态。 */
    private Boolean disabledFlag;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 删除状态。 */
    @TableLogic
    private Boolean deleted;
}
