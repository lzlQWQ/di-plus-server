package com.diluxue.diplus.base.module.support.datachangelog.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 结构化数据变更字段。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataChangeLogFieldChange {

    /** 字段标识。 */
    private String field;
    /** 字段显示名称。 */
    private String label;
    /** 变更前值，新增时为空。 */
    private String before;
    /** 变更后值，删除时为空。 */
    private String after;
    /** 是否已脱敏。 */
    private boolean masked;
}
