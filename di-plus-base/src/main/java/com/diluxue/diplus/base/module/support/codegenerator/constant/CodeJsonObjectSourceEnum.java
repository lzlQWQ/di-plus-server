package com.diluxue.diplus.base.module.support.codegenerator.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * JSON 对象类型的来源。
 *
 * @author Codex
 * @since 2026/09/02
 */
public enum CodeJsonObjectSourceEnum implements BaseEnum {

    /** 根据生成器配置输出对象类型。 */
    GENERATED("GENERATED", "生成类型"),

    /** 引用项目中已存在的对象类型。 */
    REFERENCED("REFERENCED", "引用类型");

    /** 对外持久化和传输的枚举值。 */
    private final String value;

    /** 在配置界面展示的来源说明。 */
    private final String desc;

    CodeJsonObjectSourceEnum(String value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    /**
     * 获取对象类型来源的持久化值。
     *
     * 执行流程：读取当前枚举固定值 -> 返回供 JSON 配置序列化使用的字符串。
     *
     * @return 对象类型来源的固定配置值
     */
    @Override
    public String getValue() {
        return value;
    }

    /**
     * 获取对象类型来源的展示说明。
     *
     * 执行流程：读取当前枚举说明 -> 返回供接口文档和配置界面展示的文本。
     *
     * @return 对象类型来源的说明
     */
    @Override
    public String getDesc() {
        return desc;
    }

    /**
     * 按持久化值读取对象类型来源。
     *
     * 执行流程：遍历受支持来源 -> 精确比较配置值 -> 命中时返回枚举 -> 未命中时返回空。
     *
     * @param value 待解析的配置值
     * @return 对应枚举；值不受支持时返回空
     */
    public static CodeJsonObjectSourceEnum fromValue(String value) {
        // 逐项比较固定契约值，避免因名称或展示文案变化影响持久化兼容性。
        for (CodeJsonObjectSourceEnum source : values()) {
            if (source.getValue().equals(value)) {
                return source;
            }
        }
        return null;
    }
}
