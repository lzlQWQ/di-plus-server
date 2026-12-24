package com.diluxue.diplus.boot.module.business.order.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 生产订单四种自有明细共用的行定位和并发控制，权限全部继承单头范围。 */
@Data
@EqualsAndHashCode(callSuper = true)
public abstract class ProductionSnapshotEntity extends BaseEntity {
    /** 快照行主键。 */
    @TableId
    private Long id;
    /** 生产订单主键。 */
    private Long orderId;
    /** 本次提交的显示顺序。 */
    private Integer positionNo;
    /** 行版本。 */
    @Version
    private Integer version;
    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
