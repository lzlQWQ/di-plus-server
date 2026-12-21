package com.diluxue.diplus.base.module.support.codegenerator.domain.model;

import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonScalarTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 生成 JSON 对象的一个标量属性。
 *
 * @author Codex
 * @since 2026/09/02
 */
@Data
public class CodeJsonGeneratedProperty {

    /** 生成对象中的 Java 和 TypeScript 属性名称。 */
    @Schema(description = "属性名称")
    private String fieldName;

    /** 生成对象属性在源码和接口文档中的说明。 */
    @Schema(description = "属性名称说明")
    private String label;

    /** 属性使用的 JSON 标量类型，必须位于固定白名单中。 */
    @SchemaEnum(CodeJsonScalarTypeEnum.class)
    @Schema(description = "属性标量类型")
    private String scalarType;
}
