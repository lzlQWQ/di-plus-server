package com.diluxue.diplus.boot.module.business.supply.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 已生成的送货卷匹条码，一个送货单只能绑定一个条码，撤销后保留原码。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("supply_delivery_barcode")
public class DeliveryBarcodeEntity extends BaseEntity {
    /** 与送货记录共享主键，禁止重复分配。 */
    @TableId(type = IdType.INPUT)
    private Long id;
    /** 由通用编号服务生成的唯一条码。 */
    private String barcode;
}
