package com.diluxue.diplus.boot.module.business.cost.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostClosureBO;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 制单成本归集事件。同一确认修订内只追加，保留原确认及每次解结前的金额依据。
 * @author DiPlus
 * @since 2027/01/01
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "mps_cost_closure", autoResultMap = true)
public class MpsCostClosureEntity extends BaseEntity {
    /** 归集事件主键。 */
    @TableId
    private Long id;
    /** 生产制单主键。 */
    private Long mpsId;
    /** 原已确认核算修订。 */
    private Integer revision;
    /** 同一修订的连续事件序号。 */
    private Integer seq;
    /** 本次操作后的核算状态。 */
    private String state;
    /** 只存结案操作填写的说明。 */
    private String reason;
    /** 当次成本依据，解结原样保留最后一次结案所用值。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private CostClosureBO result;
    /** 复核实际依据是否变化，不能用作授权凭证。 */
    private String fingerprint;
}
