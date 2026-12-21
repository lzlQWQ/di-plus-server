package com.diluxue.diplus.base.module.support.audit.context;

/**
 * 审计事件来源应用。
 *
 * @author Codex
 * @since 2026/08/30
 */
public enum AuditSourceAppEnum {

    /** 管理端请求。 */
    ADMIN(1),
    /** 用户端请求。 */
    USER(2),
    /** 开放接口请求。 */
    OPEN_API(3),
    /** 系统任务。 */
    SYSTEM_JOB(4),
    /** 工作人员端请求。 */
    WORKER(5);

    /**
     * 持久化来源应用编码。
     */
    private final int value;

    AuditSourceAppEnum(int value) {
        this.value = value;
    }

    /**
     * 返回持久化值。
     *
     * <p>执行流程：步骤一 -> 返回当前来源应用枚举对应的整数持久化值。</p>
     *
     * @return 来源应用数值
     */
    public int getValue() {
        return value;
    }

    /**
     * 按持久化整数值解析来源应用枚举。
     *
     * <p>执行流程：步骤一 -> 判空校验入参数值 ->
     * 步骤二 -> 遍历枚举项比对持久化编码 ->
     * 步骤三 -> 命中时返回对应枚举，未命中返回 {@code null}。</p>
     *
     * @param value 持久化来源应用编码
     * @return 匹配的来源应用枚举；空值或未知编码返回 {@code null}
     */
    public static AuditSourceAppEnum fromValue(Integer value) {
        if (value == null) {
            return null;
        }
        for (AuditSourceAppEnum item : values()) {
            // 逐项匹配持久化编码并返回对应来源应用枚举
            if (item.value == value) {
                return item;
            }
        }
        return null;
    }
}
