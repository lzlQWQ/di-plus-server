package com.diluxue.diplus.base.module.support.datachangelog.constant;

/** 数据变更动作。 */
public enum DataChangeLogActionEnum {
    /** 新增。 */
    INSERT(1),
    /** 修改。 */
    UPDATE(2),
    /** 删除。 */
    DELETE(3);

    private final int value;

    DataChangeLogActionEnum(int value) {
        this.value = value;
    }

    /** 返回持久化值。 */
    public int getValue() {
        return value;
    }
}
