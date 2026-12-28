package com.diluxue.diplus.boot.module.business.cost.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostResultBO;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 制单核算事件，撤销时沿用原结果。只追加，不改动领退料、工价、库存和往来。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "mps_cost", autoResultMap = true)
public class MpsCostEntity extends BaseEntity {
    /** 事件主键。 */
    @TableId
    private Long id;
    /** 来源生产制单。 */
    private Long mpsId;
    /** 当前制单核算事件流水，唯一约束防重。 */
    private Integer revision;
    /** 本次操作后是否有效。 */
    private Boolean confirmed;
    /** 结案归集的未确认版本，有别于手工撤销。 */
    private Boolean collected;
    /** 只保存经服务端核实的核算依据。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private CostResultBO result;
    /** 确认时与当前依据比较，防止误用已变化的试算。 */
    private String fingerprint;
}
