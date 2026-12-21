package com.diluxue.diplus.base.module.support.errorlog;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 错误日志级别。
 *
 * @author Codex
 * @since 2026/08/30
 */
public enum ErrorLogLevelEnum implements BaseEnum {
    /** 业务类警告。 */
    WARN(1, "WARN"),
    /** 服务端系统错误。 */
    ERROR(2, "ERROR");

    private final Integer value;
    private final String desc;

    ErrorLogLevelEnum(Integer value, String desc) {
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
