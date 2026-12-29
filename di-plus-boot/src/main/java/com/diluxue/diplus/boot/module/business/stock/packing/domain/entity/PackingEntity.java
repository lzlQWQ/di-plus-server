package com.diluxue.diplus.boot.module.business.stock.packing.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 成品装箱计划，按来源锁与计划版本串行变更。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("stock_packing")
public class PackingEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    public Long id;
    /** 计划单号。 */
    public String number;
    /** 建档部门。 */
    public Long departmentId;
    /** 库存单类型。 */
    public String kind;
    /** 库存来源单。 */
    public Long documentId;
    /** 来源单号。 */
    public String documentNumber;
    /** 每箱上限件数。 */
    public Integer capacity;
    /** 计划件数。 */
    public Integer quantity;
    /** 唛头。 */
    public String mark;
    /** 装箱状态。 */
    public String status;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
}
