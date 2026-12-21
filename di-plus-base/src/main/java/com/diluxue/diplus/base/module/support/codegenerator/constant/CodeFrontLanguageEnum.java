package com.diluxue.diplus.base.module.support.codegenerator.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 代码生成器前端语言类型。
 *
 * @author Codex
 * @date 2026-09-02
 */
public enum CodeFrontLanguageEnum implements BaseEnum {

    JS("js", "JavaScript"),
    TS("ts", "TypeScript");

    /** 前端配置 JSON 对外暴露的小写语言值。 */
    private final String value;

    /** 前端语言的展示说明，用于接口枚举展示。 */
    private final String desc;

    /**
     * 创建前端语言枚举项。
     *
     * 执行流程：接收公开语言值与展示说明 -> 保存为不可变枚举属性 -> 供参数校验和模板筛选共同使用。
     *
     * @param value 前端配置 JSON 的公开小写语言值
     * @param desc 前端语言的展示说明
     */
    CodeFrontLanguageEnum(String value, String desc) {
        // 保存接口与持久化 JSON 使用的固定语言标识，禁止模板流程自行拼接其他值。
        this.value = value;
        // 保存用于 Swagger 枚举说明的可读名称。
        this.desc = desc;
    }

    /**
     * 获取前端配置 JSON 的公开语言值。
     *
     * 执行流程：读取枚举项固定值 -> 返回给参数校验、下载筛选和预览冲突判断。
     *
     * @return 小写 js 或 ts
     */
    @Override
    public String getValue() {
        return value;
    }

    /**
     * 获取前端语言展示说明。
     *
     * 执行流程：读取枚举项固定说明 -> 返回给 Swagger 与通用枚举展示能力。
     *
     * @return 前端语言说明
     */
    @Override
    public String getDesc() {
        return desc;
    }
}
