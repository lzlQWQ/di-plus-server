package com.diluxue.diplus.base.module.support.datachangelog.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 结构化数据变更详情，使用强类型 JSON 映射。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataChangeLogDetail {

    /** 实际发生变化的字段列表。 */
    @Builder.Default
    private List<DataChangeLogFieldChange> fields = List.of();
    /** 详情是否被长度限制截断。 */
    private boolean truncated;
}
