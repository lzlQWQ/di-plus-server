package com.diluxue.diplus.base.module.support.audit.event;

import lombok.Builder;
import lombok.Value;

/**
 * 单个字段的结构化变更结果。
 *
 * @author Codex
 * @since 2026/08/30
 */
@Value
@Builder
public class AuditFieldChange {

    /** 字段标识。 */
    String field;
    /** 面向审计人员的显示名称。 */
    String label;
    /** 变更前文本，新增时为空。 */
    String before;
    /** 变更后文本，删除时为空。 */
    String after;
    /** 是否已执行脱敏。 */
    boolean masked;
}
