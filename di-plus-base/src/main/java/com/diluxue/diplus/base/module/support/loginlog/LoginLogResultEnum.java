package com.diluxue.diplus.base.module.support.loginlog;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 登录类型
 *
 * @author lzl
 * @date 2026-08-19
 */
public enum LoginLogResultEnum implements BaseEnum {
    
    LOGIN_SUCCESS(0, "登录成功"),
    LOGIN_FAIL(1, "登录失败"),
    LOGIN_OUT(2, "退出登录"),
    FORCE_OUT(3, "强制下线");

    private Integer type;
    private String desc;

    LoginLogResultEnum(Integer type, String desc) {
        this.type = type;
        this.desc = desc;
    }

    @Override
    public Integer getValue() {
        return type;
    }

    @Override
    public String getDesc() {
        return desc;
    }
}
