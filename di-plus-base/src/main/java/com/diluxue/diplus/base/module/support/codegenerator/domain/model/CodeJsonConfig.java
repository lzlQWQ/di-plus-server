package com.diluxue.diplus.base.module.support.codegenerator.domain.model;

import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonObjectSourceEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonScalarTypeEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonShapeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.Data;

/**
 * JSON 字段的强类型配置。
 *
 * @author Codex
 * @since 2026/09/02
 */
@Data
public class CodeJsonConfig {

    /** JSON 的顶层结构，决定标量或对象分支。 */
    @SchemaEnum(CodeJsonShapeEnum.class)
    @Schema(description = "JSON结构形态")
    private String shape;

    /** BASIC_ARRAY 分支中数组元素使用的标量类型。 */
    @SchemaEnum(CodeJsonScalarTypeEnum.class)
    @Schema(description = "标量元素类型")
    private String scalarType;

    /** OBJECT 与 OBJECT_ARRAY 分支中对象类型的来源。 */
    @SchemaEnum(CodeJsonObjectSourceEnum.class)
    @Schema(description = "对象类型来源")
    private String objectSource;

    /** GENERATED 对象来源所需的生成类型配置。 */
    @Valid
    @Schema(description = "生成对象类型配置")
    private CodeJsonGeneratedType generatedType;

    /** REFERENCED 对象来源所需的既有类型配置。 */
    @Valid
    @Schema(description = "引用对象类型配置")
    private CodeJsonReferencedType referencedType;
}
