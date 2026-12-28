package com.diluxue.diplus.boot.module.business.workday.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 共享工作日历。日期不可变，周归属实时计算，避免跨年冗余数据漂移。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("basic_workday")
public class WorkdayEntity extends BaseEntity {
    /** 规则记录主键。 */
    @TableId
    @SerializeAsString
    private Long id;
    /** 自然日期。 */
    @TableField("work_date")
    @DataChangeLogFieldLabel("日期")
    private LocalDate day;
    /** 工作、休息、节假日或调班上班。 */
    @DataChangeLogFieldLabel("日期性质")
    private String kind;
    /** 放假或调休说明。 */
    @DataChangeLogFieldLabel("日期说明")
    private String remark;
    /** 批量更新基于客户端读到的同一版本。 */
    @Version
    private Integer version;
}
