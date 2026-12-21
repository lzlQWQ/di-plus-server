package com.diluxue.diplus.base.module.support.codegenerator.service.type;

import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonObjectSourceEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonScalarTypeEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonShapeEnum;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonConfig;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonGeneratedProperty;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonGeneratedType;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonReferencedType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代码生成 JSON 字段类型解析测试。
 *
 * @author Codex
 * @since 2026-09-02
 */
class CodeFieldTypeResolverTest {

    /** 待验证的 JSON 字段统一类型解析器。 */
    private final CodeFieldTypeResolver resolver = new CodeFieldTypeResolver();

    /**
     * 验证 String 与 Long 基础数组的字段类型及 Long 的 TypeScript 联合数组映射。
     *
     * 执行流程：构造 BASIC_ARRAY String、Long 配置 -> 分别解析字段 -> 校验实体映射所需 Java、TypeScript 类型和联合数组类型。
     */
    @Test
    void resolvesLongBasicArrayWithCorrectUnionArrayPrecedence() {
        // 构造数据库类型为 JSON 的基础数组字段。
        CodeField field = jsonField(basicArrayConfig(CodeJsonScalarTypeEnum.LONG.getValue()));

        // 使用统一解析器派生模板所需声明类型和标记。
        CodeFieldTypeResolution resolution = resolver.resolve(field);

        // Long 数组必须保留 number | string 的联合类型优先级。
        assertEquals("List<Long>", resolution.getJavaType());
        assertEquals("(number | string)[]", resolution.getTypescriptType());
        assertEquals(List.of("import java.util.List;"), resolution.getJavaImportList());
        assertTrue(resolution.isJson());
        assertTrue(resolution.isJsonArray());
        assertFalse(resolution.isGeneratedObject());
        assertEquals("Long", resolution.getElementJavaType());

        // 构造 String 基础数组，验证其保持实体字段所需的泛型声明。
        CodeField stringField = jsonField(basicArrayConfig(CodeJsonScalarTypeEnum.STRING.getValue()));
        // 解析 String 数组的统一类型结果，供实体 TypeHandler 映射使用。
        CodeFieldTypeResolution stringResolution = resolver.resolve(stringField);
        assertEquals("List<String>", stringResolution.getJavaType());
    }

    /**
     * 验证引用对象数组从配置中收集 Java 和 TypeScript import。
     *
     * 执行流程：构造 OBJECT_ARRAY REFERENCED 配置 -> 解析字段 -> 校验双端数组类型、import 和对象来源标记。
     */
    @Test
    void resolvesReferencedObjectArrayWithCrossLanguageImports() {
        // 创建引用对象的 JSON 配置，提供 Java 全限定名和 TypeScript 导入信息。
        CodeJsonConfig jsonConfig = new CodeJsonConfig();
        jsonConfig.setShape(CodeJsonShapeEnum.OBJECT_ARRAY.getValue());
        jsonConfig.setObjectSource(CodeJsonObjectSourceEnum.REFERENCED.getValue());
        // 设置引用对象在两端代码中的类型位置。
        CodeJsonReferencedType referencedType = new CodeJsonReferencedType();
        referencedType.setJavaQualifiedName("com.example.address.Address");
        referencedType.setTypescriptTypeName("Address");
        referencedType.setTypescriptImportPath("@/types/address");
        jsonConfig.setReferencedType(referencedType);
        // 将配置绑定到实时 JSON 列。
        CodeField field = jsonField(jsonConfig);

        // 使用统一解析器派生模板所需声明类型和 import。
        CodeFieldTypeResolution resolution = resolver.resolve(field);

        // 引用对象数组必须使用简单 Java 类型、配置给定的 TypeScript 类型与 type-only import。
        assertEquals("List<Address>", resolution.getJavaType());
        assertEquals("Address[]", resolution.getTypescriptType());
        assertEquals(List.of("import com.example.address.Address;", "import java.util.List;"), resolution.getJavaImportList());
        assertEquals(List.of("import type { Address } from '@/types/address';"), resolution.getTypescriptImportList());
        assertTrue(resolution.isJsonArray());
        assertFalse(resolution.isGeneratedObject());
        assertEquals("Address", resolution.getObjectTypeName());
        assertEquals("Address", resolution.getElementJavaType());
    }

    /**
     * 验证生成对象使用 PascalCase 类型名和 lowerCamelCase 属性名。
     *
     * 执行流程：构造 OBJECT GENERATED 配置 -> 解析字段 -> 校验对象类型标记 -> 将非法属性名改为大写开头并校验拒绝。
     */
    @Test
    void resolvesGeneratedObjectAndRejectsInvalidPropertyName() {
        // 创建生成对象配置并声明一个可输出的 String 标量属性。
        CodeJsonConfig jsonConfig = new CodeJsonConfig();
        jsonConfig.setShape(CodeJsonShapeEnum.OBJECT.getValue());
        jsonConfig.setObjectSource(CodeJsonObjectSourceEnum.GENERATED.getValue());
        // 设置生成对象类型和属性，供解析器同时校验命名约束。
        CodeJsonGeneratedProperty property = new CodeJsonGeneratedProperty();
        property.setFieldName("postalCode");
        property.setLabel("邮政编码");
        property.setScalarType(CodeJsonScalarTypeEnum.STRING.getValue());
        CodeJsonGeneratedType generatedType = new CodeJsonGeneratedType();
        generatedType.setTypeName("Address");
        generatedType.setProperties(List.of(property));
        jsonConfig.setGeneratedType(generatedType);
        // 将对象配置绑定到实时 JSON 列。
        CodeField field = jsonField(jsonConfig);

        // 使用统一解析器派生对象字段的模板标记。
        CodeFieldTypeResolution resolution = resolver.resolve(field);

        // 生成对象不需要外部 import，模板应读取 generatedObject 和对象类型名称。
        assertEquals("Address", resolution.getJavaType());
        assertEquals("Address", resolution.getTypescriptType());
        assertTrue(resolution.isGeneratedObject());
        assertEquals("Address", resolution.getObjectTypeName());
        // 破坏 lowerCamelCase 约束后，解析器必须拒绝模板注入风险配置。
        property.setFieldName("PostalCode");
        assertThrows(IllegalArgumentException.class, () -> resolver.resolve(field));
    }

    /**
     * 验证公开标量解析能力可供生成对象模板重用。
     *
     * 执行流程：解析 BigDecimal 标量 -> 校验 Java、TypeScript 和 Java 标准库 import -> 传入白名单外类型并校验拒绝。
     */
    @Test
    void resolvesScalarForGeneratedObjectTemplates() {
        // 解析 BigDecimal 标量，覆盖 Java 标准库 import 的集中收集逻辑。
        CodeJsonScalarTypeResolution resolution = resolver.resolveScalar(CodeJsonScalarTypeEnum.BIG_DECIMAL.getValue());

        // 高精度数值在 TypeScript JSON 契约中必须传输为字符串。
        assertEquals("BigDecimal", resolution.getJavaType());
        assertEquals("string", resolution.getTypescriptType());
        assertEquals(List.of("import java.math.BigDecimal;"), resolution.getJavaImportList());
        // 白名单外类型不得进入生成对象属性。
        assertThrows(IllegalArgumentException.class, () -> resolver.resolveScalar("UUID"));
    }

    /**
     * 验证历史前端构造器名称不会直接进入 TypeScript 模型。
     *
     * 执行流程：构造非 JSON 历史字段 -> 分别解析 Number 与 Date -> 校验转换为 TypeScript 基础类型。
     */
    @Test
    void normalizesLegacyFrontendConstructorTypesForTypescriptModels() {
        // 历史配置使用 JavaScript 构造器名称，TypeScript interface 不能直接沿用这些值。
        CodeField field = new CodeField();
        field.setDataType("varchar");
        field.setJavaType("String");
        field.setJsType("Number");
        assertEquals("number", resolver.resolve(field).getTypescriptType());

        // API 中的日期值按 JSON 字符串传输，旧 Date 配置必须生成 string。
        field.setJsType("Date");
        assertEquals("string", resolver.resolve(field).getTypescriptType());
    }

    /**
     * 构造数据库类型为 JSON 的代码生成字段。
     *
     * 执行流程：创建字段 -> 写入实时 JSON 数据类型 -> 关联传入 JSON 配置 -> 返回字段。
     *
     * @param jsonConfig JSON 字段配置
     * @return 可供解析的 JSON 字段
     */
    private CodeField jsonField(CodeJsonConfig jsonConfig) {
        // 创建字段并标记数据库 JSON 类型，触发统一解析器的 JSON 分支。
        CodeField field = new CodeField();
        field.setDataType("json");
        field.setJsonConfig(jsonConfig);
        return field;
    }

    /**
     * 构造 BASIC_ARRAY JSON 配置。
     *
     * 执行流程：创建配置 -> 写入 BASIC_ARRAY 形态 -> 写入白名单标量类型 -> 返回配置。
     *
     * @param scalarType 基础数组元素标量类型
     * @return 可供解析的基础数组配置
     */
    private CodeJsonConfig basicArrayConfig(String scalarType) {
        // 创建基础数组配置，供 Long 联合数组等标量映射测试复用。
        CodeJsonConfig jsonConfig = new CodeJsonConfig();
        jsonConfig.setShape(CodeJsonShapeEnum.BASIC_ARRAY.getValue());
        jsonConfig.setScalarType(scalarType);
        return jsonConfig;
    }
}
