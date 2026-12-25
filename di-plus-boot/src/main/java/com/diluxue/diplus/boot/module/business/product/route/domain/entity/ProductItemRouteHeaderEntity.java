package com.diluxue.diplus.boot.module.business.product.route.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 款工艺路线聚合审核头持久化实体，映射 {@code product_item_route_header} 表。
 *
 * <p>以款号主键 {@code item_id} 为 1:1 业务主键（无逻辑删除列），独立承载整款工艺路线的审核状态、
 * 审核人、审核时间与聚合乐观锁版本号，将工艺路线并发锁边界与 {@code product_item} 主档彻底解耦。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_item_route_header")
public class ProductItemRouteHeaderEntity extends BaseEntity {

    /** 所属款号 ID（1:1 关联 {@code product_item.id}，由业务显式传入作为主键）。 */
    @TableId(type = IdType.INPUT)
    @SerializeAsString
    private Long itemId;

    /**
     * 审核状态编码（0 未审核、1 已审核）。
     *
     * @see ProductArchiveEnums.RouteCheckState
     */
    private Integer checkState;

    /** 审核人用户 ID（未审核或撤消审核后为空）。 */
    @SerializeAsString
    private Long checkBy;

    /** 审核时间（未审核或撤消审核后为空）。 */
    private LocalDateTime checkTime;

    /** 聚合头乐观锁版本号（保存、复制、审核与撤审均递增）。 */
    @Version
    private Integer version;
}
