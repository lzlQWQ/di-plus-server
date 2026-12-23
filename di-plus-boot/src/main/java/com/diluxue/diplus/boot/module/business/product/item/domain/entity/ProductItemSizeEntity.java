package com.diluxue.diplus.boot.module.business.product.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 款码持久化实体。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_item_size")
public class ProductItemSizeEntity extends BaseEntity {

    /** 主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 款号 ID。 */
    @SerializeAsString
    private Long itemId;

    /** 来源尺码 ID。 */
    @SerializeAsString
    private Long sizeId;

    /** 本款尺码编码。 */
    private String code;

    /** 本款尺码名称。 */
    private String name;

    /** 客户编码。 */
    private String customerCode;

    /** 客户产品名称。 */
    private String customerProductName;

    /** 单件长。 */
    private BigDecimal pieceLength;

    /** 单件宽。 */
    private BigDecimal pieceWidth;

    /** 单件高。 */
    private BigDecimal pieceHeight;

    /** 单件体积。 */
    private BigDecimal pieceVolume;

    /** 净重。 */
    private BigDecimal netWeight;

    /** 本款号型。 */
    private String sizeSpec;

    /** 本款杯型。 */
    private String cupModel;

    /** 单件重量（克）。 */
    private BigDecimal pieceWeight;

    /** 整箱重量（克）。 */
    private BigDecimal cartonWeight;

    /** 每箱件数。 */
    private Integer piecesPerCarton;

    /** 尺码出货价（元）。 */
    private BigDecimal outPrice;

    /** 排序号。 */
    private Integer sortOrder;

    /** 停用状态。 */
    private Boolean disabledFlag;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 删除状态。 */
    @TableLogic
    private Boolean deleted;
}
