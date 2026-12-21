package com.diluxue.diplus.boot.module.system.menu.constant;


import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 权限类型
 *
 * @author lzl
 * @date 2026-08-19
 */
public enum MenuPermsTypeEnum implements BaseEnum {
    /**
     * sa-token
     */
    SA_TOKEN(1, "Sa-Token模式"),

    ;

    private final Integer value;

    private final String desc;


    MenuPermsTypeEnum(Integer value, String desc) {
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
