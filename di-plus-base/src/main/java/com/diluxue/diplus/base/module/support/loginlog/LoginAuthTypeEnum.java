package com.diluxue.diplus.base.module.support.loginlog;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/** 登录认证方式。 */
public enum LoginAuthTypeEnum implements BaseEnum {
    /** 账号密码。 */
    PASSWORD(1, "密码"),
    /** 微信手机号。 */
    WEIXIN_PHONE(2, "微信手机号"),
    /** 万能密码。 */
    SUPER_PASSWORD(3, "万能密码"),
    /** 其他方式。 */
    OTHER(9, "其他");

    private final Integer value;
    private final String desc;

    LoginAuthTypeEnum(Integer value, String desc) {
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
