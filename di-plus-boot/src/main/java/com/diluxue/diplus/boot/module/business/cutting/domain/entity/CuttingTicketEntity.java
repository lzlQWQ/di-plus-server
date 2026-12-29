package com.diluxue.diplus.boot.module.business.cutting.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.cutting.constant.CuttingState;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * 裁剪工票。通过主单锁串行处理工票状态变化。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("cutting_ticket")
public class CuttingTicketEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;
    /** 裁剪计划。 */
    @DataChangeLogFieldLabel("裁剪计划")
    @SerializeAsString
    private Long planId;
    /** 工票号。 */
    @DataChangeLogFieldLabel("工票号")
    private String ticketNo;
    /** 扎序。 */
    @DataChangeLogFieldLabel("扎序")
    private Integer seq;
    /** 本扎件数。 */
    @DataChangeLogFieldLabel("本扎件数")
    private Integer ticketQty;
    /** 工票状态，见 {@link CuttingState}。 */
    @DataChangeLogFieldLabel("工票状态")
    private String ticketStatus;
    /** 原扎工票号。 */
    @DataChangeLogFieldLabel("原扎工票号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String parentNo;
    /** 异常原因。 */
    @DataChangeLogFieldLabel("异常原因")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String reason;
    /** 扫码时间。 */
    @DataChangeLogFieldLabel("扫码时间")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime scanTime;
    /** 并发版本。 */
    @Version
    private Integer version;
}
