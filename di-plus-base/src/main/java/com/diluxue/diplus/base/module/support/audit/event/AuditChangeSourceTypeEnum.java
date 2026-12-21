package com.diluxue.diplus.base.module.support.audit.event;

/**
 * 数据变更操作者来源。
 *
 * @author Codex
 * @since 2026/08/30
 */
public enum AuditChangeSourceTypeEnum {
    /** 人员操作。 */
    HUMAN(1),
    /** 系统任务。 */
    SYSTEM(2),
    /** 第三方调用。 */
    THIRD_PARTY(3);

    private final int value;

    AuditChangeSourceTypeEnum(int value) {
        this.value = value;
    }

    /**
     * 返回持久化值。
     *
     * @return 来源数值
     */
    public int getValue() {
        return value;
    }
}
