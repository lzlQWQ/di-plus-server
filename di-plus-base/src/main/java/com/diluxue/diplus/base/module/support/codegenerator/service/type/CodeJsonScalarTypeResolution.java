package com.diluxue.diplus.base.module.support.codegenerator.service.type;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * JSON 标量在 Java 与 TypeScript 中的统一类型映射。
 *
 * @author Codex
 * @since 2026/09/02
 */
@Data
@Builder
public class CodeJsonScalarTypeResolution {

    /** Java 字段或生成对象属性使用的标量类型。 */
    private String javaType;

    /** TypeScript 字段或生成对象属性使用的标量类型。 */
    private String typescriptType;

    /** Java 声明该标量类型所需的标准库 import 集合。 */
    private List<String> javaImportList;
}
