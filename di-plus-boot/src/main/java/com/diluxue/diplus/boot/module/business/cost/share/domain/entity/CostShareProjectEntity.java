package com.diluxue.diplus.boot.module.business.cost.share.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/** 独立项目或制单分摊结果，随主单锁定。 */
@Getter
@Setter
@TableName("mps_cost_share_project")
public class CostShareProjectEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;
    /** 分摊单主键。 */
    private Long shareId;
    /** 制单主键。 */
    private Long mpsId;
    /** 制单核算修订。 */
    private Integer revision;
    /** 独立制造项目。 */
    private String project;
    /** 制造数量。 */
    private BigDecimal quantity;
    /** 分摊前成本。 */
    private BigDecimal cost;
    /** 本币对比报价单价。 */
    private BigDecimal quote;
    /** 分摊额。 */
    private BigDecimal allocated;
    /** 并发版本。 */
    @Version
    private Integer version;

}
