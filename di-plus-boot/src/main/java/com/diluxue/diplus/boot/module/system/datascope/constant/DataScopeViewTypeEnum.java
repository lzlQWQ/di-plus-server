package com.diluxue.diplus.boot.module.system.datascope.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 数据可见范围类型枚举，定义部门类与仓库类业务各自允许的范围。
 *
 * @author lzl
 * @date 2026-08-19
 */
public enum DataScopeViewTypeEnum implements BaseEnum {

    /** 仅本人创建或负责的数据。 */
    ME(0, 0, "仅本人"),

    /** 本部门数据。 */
    DEPARTMENT(1, 10, "本部门"),

    /** 本部门及以下子部门数据。 */
    DEPARTMENT_AND_SUB(2, 20, "本部门及以下"),

    /** 指定部门集合数据。 */
    CUSTOM_DEPARTMENTS(3, 30, "指定部门"),

    /** 仅在仓库查询、仓库操作两类业务中使用。 */
    CUSTOM_WAREHOUSES(4, 40, "指定仓库"),

    /** 全部数据。 */
    ALL(10, 100, "全部");

    /**
     * 数据库持久化与接口传输使用的可见范围编码值。
     */
    private final Integer value;

    /**
     * 可见范围等级权重，数值越大代表覆盖范围越广，用于选项排序与最大范围比较。
     */
    private final Integer level;

    /**
     * 可见范围中文描述名称。
     */
    private final String desc;

    /**
     * 构造数据可见范围枚举常量。
     *
     * 执行流程：步骤一 -> 绑定持久化编码、范围等级权重与中文描述名称。
     *
     * @param value 可见范围编码值
     * @param level 可见范围等级权重
     * @param desc 可见范围中文描述
     */
    DataScopeViewTypeEnum(Integer value, Integer level, String desc) {
        this.value = value;
        this.level = level;
        this.desc = desc;
    }

    /**
     * 获取可见范围编码值。
     *
     * 执行流程：步骤一 -> 返回枚举绑定的编码整数。
     *
     * @return 可见范围编码值
     */
    @Override
    public Integer getValue() {
        return value;
    }

    /**
     * 获取可见范围等级权重。
     *
     * 执行流程：步骤一 -> 返回枚举绑定的范围等级权重。
     *
     * @return 可见范围等级权重
     */
    public Integer getLevel() {
        return level;
    }

    /**
     * 获取可见范围中文描述。
     *
     * 执行流程：步骤一 -> 返回枚举绑定的中文描述文本。
     *
     * @return 可见范围中文描述
     */
    @Override
    public String getDesc() {
        return desc;
    }
}
