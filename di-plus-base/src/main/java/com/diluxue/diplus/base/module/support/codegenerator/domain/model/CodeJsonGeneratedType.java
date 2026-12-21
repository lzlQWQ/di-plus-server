package com.diluxue.diplus.base.module.support.codegenerator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.Data;

import java.util.List;

/**
 * 由代码生成器输出的 JSON 对象类型配置。
 *
 * @author Codex
 * @since 2026/09/02
 */
@Data
public class CodeJsonGeneratedType {

    /** 生成到 Java 和 TypeScript 的对象类型名称。 */
    @Schema(description = "对象类型名称")
    private String typeName;

    /** 生成对象中按声明顺序输出的标量属性。 */
    @Valid
    @Schema(description = "对象属性")
    private List<CodeJsonGeneratedProperty> properties;
}
