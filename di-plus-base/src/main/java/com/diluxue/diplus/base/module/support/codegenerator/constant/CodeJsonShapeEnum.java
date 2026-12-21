package com.diluxue.diplus.base.module.support.codegenerator.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * JSON 字段的顶层结构形态。
 *
 * @author Codex
 * @since 2026/09/02
 */
public enum CodeJsonShapeEnum implements BaseEnum {

    /** 基础标量数组，例如 List<String>。 */
    BASIC_ARRAY("BASIC_ARRAY", "基础标量数组"),

    /** 单个对象，例如 Address。 */
    OBJECT("OBJECT", "对象"),

    /** 对象数组，例如 List<Address>。 */
    OBJECT_ARRAY("OBJECT_ARRAY", "对象数组");

    /** 对外持久化和传输的枚举值。 */
    private final String value;

    /** 在配置界面展示的结构说明。 */
    private final String desc;

    CodeJsonShapeEnum(String value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    /**
     * 获取 JSON 结构形态的持久化值。
     *
     * 执行流程：读取当前枚举固定值 -> 返回供 JSON 配置序列化使用的字符串。
     *
     * @return JSON 结构形态的固定配置值
     */
    @Override
    public String getValue() {
        return value;
    }

    /**
     * 获取 JSON 结构形态的展示说明。
     *
     * 执行流程：读取当前枚举说明 -> 返回供接口文档和配置界面展示的文本。
     *
     * @return JSON 结构形态的说明
     */
    @Override
    public String getDesc() {
        return desc;
    }

    /**
     * 按持久化值读取 JSON 结构形态。
     *
     * 执行流程：遍历受支持结构 -> 精确比较配置值 -> 命中时返回枚举 -> 未命中时返回空。
     *
     * @param value 待解析的配置值
     * @return 对应枚举；值不受支持时返回空
     */
    public static CodeJsonShapeEnum fromValue(String value) {
        // 逐项比较固定契约值，避免因名称或展示文案变化影响持久化兼容性。
        for (CodeJsonShapeEnum shape : values()) {
            if (shape.getValue().equals(value)) {
                return shape;
            }
        }
        return null;
    }
}
