package com.diluxue.diplus.boot.module.system.permission.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 字段权限动作类型枚举，供角色字段授权表与用户直接授权表共用，区分查看与修改两种字段操作能力。
 *
 * @author lzl
 * @since 2026/12/21
 */
public enum FieldActionEnum implements BaseEnum {

    /** 字段查看动作。 */
    VIEW(1, "查看"),

    /** 字段修改动作。 */
    EDIT(2, "修改");

    /**
     * 持久化至数据库并用于权限计算匹配的动作编码，取值固定为 1（查看）或 2（修改）。
     */
    private final Integer value;

    /**
     * 用于日志说明与文档展示的字段动作中文描述。
     */
    private final String desc;

    /**
     * 构造字段动作类型枚举常量。
     *
     * 执行流程：步骤一 -> 绑定数据库持久化编码与中文描述名称。
     *
     * @param value 字段动作编码
     * @param desc 字段动作中文描述
     */
    FieldActionEnum(Integer value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    /**
     * 获取字段动作编码值。
     *
     * 执行流程：步骤一 -> 返回当前枚举常量对应的动作编码。
     *
     * @return 字段动作编码值
     */
    @Override
    public Integer getValue() {
        return value;
    }

    /**
     * 获取字段动作中文描述。
     *
     * 执行流程：步骤一 -> 返回当前枚举常量对应的中文描述文本。
     *
     * @return 字段动作中文描述
     */
    @Override
    public String getDesc() {
        return desc;
    }
}
