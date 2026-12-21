package com.diluxue.diplus.boot.module.system.datascope.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 数据范围 类型
 *
 * @author lzl
 * @date 2026-08-19
 */
public enum DataScopeTypeEnum implements BaseEnum {
    /** 用户管理数据。 */
    USER(1, 1, "用户管理", "用户管理数据");

    private final Integer value;

    private final Integer sort;

    private final String name;

    private final String desc;

    DataScopeTypeEnum(Integer value, Integer sort, String name, String desc) {
        this.value = value;
        this.sort = sort;
        this.name = name;
        this.desc = desc;
    }

    @Override
    public Integer getValue() {
        return value;
    }

    public Integer getSort() {
        return sort;
    }

    @Override
    public String getDesc() {
        return desc;
    }

    public String getName() {
        return name;
    }


}
