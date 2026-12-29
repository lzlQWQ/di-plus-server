package com.diluxue.diplus.boot.module.business.cost.share.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/** 成本分摊单，已结转时供凭证模块按本币取数。 */
@Getter
@Setter
@TableName("mps_cost_share")
public class CostShareEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;
    /** 建单部门。 */
    private Long departmentId;
    /** 分摊单号。 */
    private String number;
    /** 归属日期。 */
    private LocalDate date;
    /** 费用归集项目。 */
    private String subject;
    /** 待摊费用。 */
    private BigDecimal expense;
    /** 来源工资单。 */
    private Long wageId;
    /** 建单时工资版本。 */
    private Integer wageVersion;
    /** 建单时工资金额。 */
    private BigDecimal wageAmount;
    /** 有符号调账额。 */
    private BigDecimal adjustment;
    /** 调账原因。 */
    private String reason;
    /** 调整后待摊总额。 */
    private BigDecimal amount;
    /** 按数量分摊。 */
    private Boolean byQuantity;
    /** 分摊状态，见 {@link CostShareEntity.Status}。 */
    private String status;
    /** 备注。 */
    private String remark;
    /** 并发版本。 */
    @Version
    private Integer version;

    /** 写入动作的前置与目标状态。 */
    public enum Status {
        /** 待摊。 */ DRAFT,
        /** 已审核。 */ APPROVED,
        /** 已结转。 */ POSTED,
        /** 已冲销。 */ REVERSED,
        /** 已作废。 */ CANCELLED
    }

}
