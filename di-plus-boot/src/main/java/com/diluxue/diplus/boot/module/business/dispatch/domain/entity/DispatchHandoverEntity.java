package com.diluxue.diplus.boot.module.business.dispatch.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 本轮交接可选来源，使用原派工主键和版本。冲销送出时释放本轮关联。
 * @author DiPlus
 * @since 2027/01/01
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("dispatch_handover")
public class DispatchHandoverEntity extends BaseEntity {
    /** 所属派工，派工行锁串行控制同一轮的送出、分批签收和冲销。 */
    @TableId(type = IdType.INPUT)
    private Long dispatchId;
    /** 送出时核准的派工员工所属生产班组。 */
    private Long sendTeamId;
    /** 送出时核准的接收员工所属生产班组。 */
    private Long receiveTeamId;
    /** 送出或首次签收登记的交接地点，不生成库存流水。 */
    private Long warehouseId;
    /** 选填的直属库位，不能独立于仓库登记。 */
    private Long locationId;
}
