package com.diluxue.diplus.boot.module.business.personnel.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 班组日人力持久记录。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("personnel_capacity")
public class CapacityEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    private Long id;

    /** 建档部门。 */
    private Long departmentId;

    /** 班组。 */
    private Long teamId;

    /** 工作日期。 */
    private LocalDate workDate;

    /** 基础人数。 */
    private Integer people;

    /** 每人工时。 */
    private BigDecimal hours;

    /** 工时来源，只在建档、显式编辑每人工时或重新继承时改变。 */
    private Boolean inheritHours;

    /** 增员人数。 */
    private Integer extraPeople;

    /** 每人加时。 */
    private BigDecimal extraHours;

    /** 目标产量。 */
    private Integer targetQty;

    /** 合计人时。 */
    private BigDecimal personHours;

    /** 备注。 */
    private String remark;

    /** 版本。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
