package com.diluxue.diplus.base.common.enumeration;

/**
 * 用户类型
 *
 * @author lzl
 * @date 2026-08-19
 */
public enum UserTypeEnum implements BaseEnum {

    /**
     * 管理端 用户
     */
    ADMIN_USER(1, "用户"),

    /** 用户端账号；不改变原管理端类型数值。 */
    USER(2, "用户端");

    private Integer type;

    private String desc;

    UserTypeEnum(Integer type, String desc) {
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
