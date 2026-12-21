package com.diluxue.diplus.base.module.support.errorlog;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 错误日志分类。
 *
 * @author Codex
 * @since 2026/08/30
 */
public enum ErrorLogTypeEnum implements BaseEnum {
    /** 参数校验失败。 */
    PARAM_VALIDATION(1, "参数校验失败"),
    /** 认证失败。 */
    AUTHENTICATION(2, "认证失败"),
    /** 权限不足。 */
    AUTHORIZATION(3, "权限不足"),
    /** 正常业务拒绝。 */
    BUSINESS_REJECTION(4, "业务拒绝"),
    /** 服务端未预期异常。 */
    SYSTEM_EXCEPTION(5, "系统异常");

    private final Integer value;
    private final String desc;

    ErrorLogTypeEnum(Integer value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    @Override
    public Integer getValue() {
        return value;
    }

    @Override
    public String getDesc() {
        return desc;
    }
}
