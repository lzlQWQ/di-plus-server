package com.diluxue.diplus.base.module.support.audit.context;

/**
 * 审计客户端类型。
 *
 * @author Codex
 * @since 2026/08/30
 */
public enum AuditClientTypeEnum {

    /** 无法识别的客户端。 */
    UNKNOWN(0),
    /** 电脑端。 */
    PC(1),
    /** 安卓端。 */
    ANDROID(2),
    /** 苹果端。 */
    APPLE(3),
    /** H5。 */
    H5(4),
    /** 微信小程序。 */
    WEIXIN_MP(5);

    private final int value;

    AuditClientTypeEnum(int value) {
        this.value = value;
    }

    /**
     * 返回持久化值。
     *
     * @return 客户端类型数值
     */
    public int getValue() {
        return value;
    }
}
