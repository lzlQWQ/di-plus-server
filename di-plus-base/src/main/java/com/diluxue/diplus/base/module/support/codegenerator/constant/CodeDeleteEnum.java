package com.diluxue.diplus.base.module.support.codegenerator.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 删除类型
 *
 * @author lzl
 * @date 2026-08-19
 */
public enum CodeDeleteEnum implements BaseEnum {

    SINGLE("Single", "单个删除"),
    BATCH("Batch", "批量删除"),
    SINGLE_AND_BATCH("SingleAndBatch", "单个和批量删除");

    private String value;

    private String desc;

    CodeDeleteEnum(String value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    @Override
    public Object getValue() {
        return value;
    }

    @Override
    public String getDesc() {
        return desc;
    }
}
