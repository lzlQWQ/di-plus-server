package com.diluxue.diplus.base.module.support.codegenerator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 引用已有 JSON 对象类型所需的跨语言类型信息。
 *
 * @author Codex
 * @since 2026/09/02
 */
@Data
public class CodeJsonReferencedType {

    /** Java 源码中待 import 的全限定类型名。 */
    @Schema(description = "Java全限定类型名")
    private String javaQualifiedName;

    /** TypeScript 声明中使用的导出类型名称。 */
    @Schema(description = "TypeScript类型名")
    private String typescriptTypeName;

    /** TypeScript 类型导入使用的模块路径。 */
    @Schema(description = "TypeScript导入路径")
    private String typescriptImportPath;
}
