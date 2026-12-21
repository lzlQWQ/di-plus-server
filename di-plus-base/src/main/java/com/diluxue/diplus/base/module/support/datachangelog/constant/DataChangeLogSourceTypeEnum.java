package com.diluxue.diplus.base.module.support.datachangelog.constant;

/** 数据变更来源。 */
public enum DataChangeLogSourceTypeEnum {
    /** 人员操作。 */
    HUMAN(1),
    /** 系统任务。 */
    SYSTEM(2),
    /** 第三方调用。 */
    THIRD_PARTY(3);

    private final int value;

    DataChangeLogSourceTypeEnum(int value) {
        this.value = value;
    }

    /** 返回持久化值。 */
    public int getValue() {
        return value;
    }
}
