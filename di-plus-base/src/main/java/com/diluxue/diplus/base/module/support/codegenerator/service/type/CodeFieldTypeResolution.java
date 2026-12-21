package com.diluxue.diplus.base.module.support.codegenerator.service.type;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 字段类型解析后供代码模板直接消费的最小结果。
 *
 * @author Codex
 * @since 2026/09/02
 */
@Data
@Builder
public class CodeFieldTypeResolution {

    /** 最终写入 Java 字段声明的类型文本。 */
    private String javaType;

    /** 最终写入 TypeScript 字段声明的类型文本。 */
    private String typescriptType;

    /** Java 模板必须导入的类型包集合。 */
    private List<String> javaImportList;

    /** TypeScript 模板必须导入的类型声明集合。 */
    private List<String> typescriptImportList;

    /** 当前字段是否为数据库 JSON 列。 */
    private boolean json;

    /** 当前 JSON 字段的顶层值是否为数组。 */
    private boolean jsonArray;

    /** 当前 JSON 对象是否需要由模板输出新的对象类型。 */
    private boolean generatedObject;

    /** JSON 对象类型名称；基础标量数组时为空。 */
    private String objectTypeName;

    /** JSON 数组元素或对象字段的 Java 类型；非 JSON 字段时为空。 */
    private String elementJavaType;

}
