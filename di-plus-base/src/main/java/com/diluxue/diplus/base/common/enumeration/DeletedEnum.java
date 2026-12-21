package com.diluxue.diplus.base.common.enumeration;

/**
 * 逻辑删除状态枚举。
 *
 * @author Codex
 * @since 2026/09/02
 */
public enum DeletedEnum implements BaseEnum {

    /** 数据未删除。 */
    NOT_DELETED(0, "未删除"),

    /** 数据已删除。 */
    DELETED(1, "已删除");

    /** 逻辑删除状态值，用于数据库字段存储。 */
    private final Integer value;

    /** 逻辑删除状态说明。 */
    private final String desc;

    /**
     * 创建逻辑删除状态枚举项。
     *
     * 执行流程：接收状态值和说明 -> 保存为枚举项的不可变属性。
     *
     * @param value 逻辑删除状态值
     * @param desc 逻辑删除状态说明
     */
    DeletedEnum(Integer value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    /**
     * 获取数据库存储的逻辑删除状态值。
     *
     * 执行流程：读取当前枚举项的状态值 -> 返回状态值。
     *
     * @return 0 表示未删除，1 表示已删除
     */
    @Override
    public Integer getValue() {
        return value;
    }

    /**
     * 获取逻辑删除状态说明。
     *
     * 执行流程：读取当前枚举项的状态说明 -> 返回状态说明。
     *
     * @return 逻辑删除状态说明
     */
    @Override
    public String getDesc() {
        return desc;
    }

    /**
     * 判断当前枚举项是否表示已删除，用于适配 Boolean 类型实体属性。
     *
     * 执行流程：将当前枚举项与已删除枚举项比较 -> 返回是否已删除。
     *
     * @return true 表示已删除，false 表示未删除
     */
    public boolean isDeleted() {
        return this == DELETED;
    }
}
