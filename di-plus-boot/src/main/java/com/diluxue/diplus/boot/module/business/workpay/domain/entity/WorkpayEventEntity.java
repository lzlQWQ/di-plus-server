package com.diluxue.diplus.boot.module.business.workpay.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;

import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 调价与月结冲销流水，仅用于事务处理，日志和响应走独立投影。 */
@Data
@EqualsAndHashCode(callSuper=true)
@TableName("workpay_event")
public class WorkpayEventEntity extends BaseEntity {
    /** 内部持久化主键。 */
    @TableId
    public Long id;
    /** 所属工资单。 */
    public Long sheetId;
    /** 变更后工资单版本。 */
    public Integer sheetVersion;
    /** 工资动作，见 {@link com.diluxue.diplus.boot.module.business.workpay.service.WorkpayAction}。 */
    public String action;
    /** 目标工票。 */
    public Long itemId;
    /** 调价前原价。 */
    public BigDecimal previousPrice;
    /** 核准单价。 */
    public BigDecimal price;
    /** 应结金额。 */
    public BigDecimal amount;
    /** 调价说明。 */
    public String reason;
    /** 同一单据内所有修改服从原版本。 */
    @Version
    public Integer version;
    /** 原单作废后仍供历史查询。 */
    @TableLogic
    public Boolean deleted;

}
