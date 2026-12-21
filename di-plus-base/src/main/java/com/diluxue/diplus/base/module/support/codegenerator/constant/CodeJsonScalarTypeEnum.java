package com.diluxue.diplus.base.module.support.codegenerator.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * JSON 标量元素的白名单。
 *
 * @author Codex
 * @since 2026/09/02
 */
public enum CodeJsonScalarTypeEnum implements BaseEnum {

    /** Boolean 标量。 */
    BOOLEAN("Boolean", "布尔值"),

    /** Integer 标量。 */
    INTEGER("Integer", "整数"),

    /** Long 标量。 */
    LONG("Long", "长整数"),

    /** Double 标量。 */
    DOUBLE("Double", "双精度数值"),

    /** BigDecimal 标量。 */
    BIG_DECIMAL("BigDecimal", "高精度数值"),

    /** String 标量。 */
    STRING("String", "字符串"),

    /** LocalDate 标量。 */
    LOCAL_DATE("LocalDate", "日期"),

    /** LocalDateTime 标量。 */
    LOCAL_DATE_TIME("LocalDateTime", "日期时间");

    /** 对外持久化和传输的枚举值。 */
    private final String value;

    /** 在配置界面展示的标量说明。 */
    private final String desc;

    CodeJsonScalarTypeEnum(String value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    /**
     * 获取 JSON 标量类型的持久化值。
     *
     * 执行流程：读取当前枚举固定值 -> 返回供 JSON 配置序列化使用的字符串。
     *
     * @return JSON 标量类型的固定配置值
     */
    @Override
    public String getValue() {
        return value;
    }

    /**
     * 获取 JSON 标量类型的展示说明。
     *
     * 执行流程：读取当前枚举说明 -> 返回供接口文档和配置界面展示的文本。
     *
     * @return JSON 标量类型的说明
     */
    @Override
    public String getDesc() {
        return desc;
    }

    /**
     * 按持久化值读取 JSON 标量类型。
     *
     * 执行流程：遍历白名单 -> 精确比较配置值 -> 命中时返回枚举 -> 未命中时返回空。
     *
     * @param value 待解析的配置值
     * @return 对应枚举；值不在白名单中时返回空
     */
    public static CodeJsonScalarTypeEnum fromValue(String value) {
        // 逐项比较白名单值，阻止任意 Java 类型进入 JSON 配置。
        for (CodeJsonScalarTypeEnum scalarType : values()) {
            if (scalarType.getValue().equals(value)) {
                return scalarType;
            }
        }
        return null;
    }
}
