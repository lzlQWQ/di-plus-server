package com.diluxue.diplus.base.module.support.excelimport.domain.bo;

import java.util.List;
import lombok.Builder;
import lombok.Getter;

/**
 * 导入模板单列规则，由业务服务提供，公共工具负责呈现。
 * @author Codex
 * @since 2026/09/17
 */
@Getter
@Builder
public class ExcelImportTemplateColumnBO {
    /** 与导入 DTO 对应的字段名。 */
    private final String fieldName;
    /** 必须与导入器严格匹配的固定表头。 */
    private final String title;
    /** 改名列的旧表头，仅接受同一位置的精确匹配，不用于生成新模板。 */
    private final String legacyTitle;
    /** 是否要求有效数据行填写本列。 */
    private final boolean required;
    /** 文本最大字符数；空表示无长度约束。 */
    private final Integer maxLength;
    /** 业务格式说明，不承载完整枚举列表。 */
    private final String formatDescription;
    /** 由业务枚举生成的可选文本；空集合表示普通文本列。 */
    private final List<String> options;

    /**
     * 构造统一填写提示。执行流程：标明必填性 -> 存在长度时追加上限 -> 追加业务格式。
     * @return 表头批注、输入提示及填写说明共用的规则文本
     */
    public String description() {
        // 同一规则文本用于三种展示位置，避免固定约束分别维护。
        return (required ? "必填" : "选填")
                + (maxLength == null ? "" : "；最多" + maxLength + "字符")
                + (formatDescription == null || formatDescription.isBlank() ? "" : "；" + formatDescription);
    }
}
