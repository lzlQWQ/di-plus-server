package com.diluxue.diplus.boot.module.business.product.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductImageTypeEnum;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 款号图片持久化实体。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_item_image")
public class ProductItemImageEntity extends BaseEntity {

    /** 主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 款号 ID。 */
    @SerializeAsString
    private Long itemId;

    /** 图片文件 ID。 */
    @SerializeAsString
    private Long fileId;

    /** 图片用途，见 {@link ProductImageTypeEnum}。 */
    private Integer imageType;

    /** 排序号。 */
    private Integer sortOrder;

    /** 当前款图行审核状态。 */
    private Boolean approvedFlag;

    /** 本次审核人。迁移时无法确定的旧记录保留空值。 */
    private Long approvedBy;

    /** 本次审核时间。 */
    private LocalDateTime approvedTime;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 删除状态。 */
    @TableLogic
    private Boolean deleted;
}
