package com.diluxue.diplus.base.module.support.codegenerator.service.type;

import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonObjectSourceEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonScalarTypeEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonShapeEnum;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonConfig;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonGeneratedProperty;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonGeneratedType;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonReferencedType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 集中解析代码生成字段的 Java、TypeScript 与 JSON 模板信息。
 *
 * @author Codex
 * @since 2026/09/02
 */
public class CodeFieldTypeResolver {

    /** 数据库 information_schema 中 JSON 列的固定类型名称。 */
    private static final String JSON_DATA_TYPE = "json";

    /** Java 包名和引用类型名允许的单段标识符模式。 */
    private static final String JAVA_IDENTIFIER_PATTERN = "[A-Za-z_][A-Za-z0-9_]*";

    /** 生成对象类型名允许的 PascalCase 模式。 */
    private static final String GENERATED_TYPE_NAME_PATTERN = "[A-Z][A-Za-z0-9]*";

    /** 生成对象属性名允许的 lowerCamelCase 模式。 */
    private static final String GENERATED_PROPERTY_NAME_PATTERN = "[a-z][A-Za-z0-9]*";

    /** 引用 TypeScript 类型名允许的标识符模式。 */
    private static final String TYPESCRIPT_IDENTIFIER_PATTERN = "[A-Za-z_$][A-Za-z0-9_$]*";

    /** 引用 TypeScript 模块路径允许的普通路径字符模式。 */
    private static final String TYPESCRIPT_IMPORT_PATH_PATTERN = "[A-Za-z0-9@._/-]+";

    /**
     * 判断数据库列类型是否为 JSON。
     *
     * 执行流程：处理空类型 -> 忽略大小写比较 JSON 类型名 -> 返回判断结果。
     *
     * @param dataType 数据库元数据返回的列类型
     * @return JSON 列时返回 true
     */
    public boolean isJsonDataType(String dataType) {
        return dataType != null && JSON_DATA_TYPE.equalsIgnoreCase(dataType.trim());
    }

    /**
     * 校验 JSON 字段配置是否完整且只有所属分支的数据。
     *
     * 执行流程：校验顶层形态 -> BASIC_ARRAY 校验标量分支 -> OBJECT 分支校验对象来源及其专属配置 -> 发现错误时抛出参数异常。
     *
     * @param jsonConfig 待校验的 JSON 配置
     * @throws IllegalArgumentException 配置缺失、白名单外类型或分支混用时抛出
     */
    public void validateJsonConfig(CodeJsonConfig jsonConfig) {
        // JSON 列没有配置时无法生成可编译的字段类型，必须在保存边界快速失败。
        if (jsonConfig == null) {
            throw new IllegalArgumentException("缺少 jsonConfig 配置");
        }

        // 顶层结构决定后续只允许进入一个明确配置分支。
        CodeJsonShapeEnum shape = CodeJsonShapeEnum.fromValue(jsonConfig.getShape());
        if (shape == null) {
            throw new IllegalArgumentException("shape 必须是 BASIC_ARRAY、OBJECT 或 OBJECT_ARRAY");
        }

        // 基础数组与对象分支的字段集合不同，分别校验以阻止无意义的混合配置。
        if (CodeJsonShapeEnum.BASIC_ARRAY.equals(shape)) {
            validateBasicArray(jsonConfig);
            return;
        }
        validateObject(jsonConfig);
    }

    /**
     * 判断 JSON 配置是否可用于查询回显的类型派生。
     *
     * 执行流程：执行完整分支校验 -> 校验通过返回 true -> 历史残缺配置返回 false 且保留原始内容。
     *
     * @param jsonConfig 待判断的 JSON 配置
     * @return 可安全派生声明类型时返回 true
     */
    public boolean isJsonConfigValid(CodeJsonConfig jsonConfig) {
        try {
            // 使用保存链路同一套校验规则，确保查询与保存不会派生出不同类型。
            validateJsonConfig(jsonConfig);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    /**
     * 解析 JSON 标量在 Java 与 TypeScript 中的类型及 Java import。
     *
     * 执行流程：校验标量白名单 -> 映射 Java 类型 -> 映射 TypeScript JSON 契约 -> 收集标准库 import 并返回。
     *
     * @param scalarType JSON 配置中的标量类型
     * @return Java、TypeScript 类型及 Java import 的统一结果
     * @throws IllegalArgumentException 标量类型不在白名单中时抛出
     */
    public CodeJsonScalarTypeResolution resolveScalar(String scalarType) {
        // 仅固定白名单中的标量可用于生成对象属性或基础数组元素。
        CodeJsonScalarTypeEnum scalarTypeEnum = CodeJsonScalarTypeEnum.fromValue(scalarType);
        if (scalarTypeEnum == null) {
            throw new IllegalArgumentException("scalarType 必须是受支持标量类型");
        }
        // 使用有序集合收集标准库 import，保证模板输出稳定且不会重复。
        Set<String> javaImports = new LinkedHashSet<>();
        // 将 BigDecimal、日期类等非 java.lang 标量所需 import 写入结果。
        addScalarJavaImport(javaImports, scalarTypeEnum);
        return CodeJsonScalarTypeResolution.builder()
                .javaType(scalarTypeEnum.getValue())
                .typescriptType(resolveTypescriptScalarType(scalarTypeEnum))
                .javaImportList(new ArrayList<>(javaImports))
                .build();
    }

    /**
     * 解析字段的 Java、TypeScript 类型、import 与 JSON 模板标记。
     *
     * 执行流程：处理非 JSON 历史字段 -> 校验 JSON 配置 -> 解析标量或对象元素类型 -> 按顶层形态包装数组声明并返回模板结果。
     *
     * @param codeField 含数据库列类型和 JSON 配置的字段
     * @return 模板可直接使用的统一类型解析结果
     * @throws IllegalArgumentException JSON 配置不合法时抛出
     */
    public CodeFieldTypeResolution resolve(CodeField codeField) {
        // 字段本身缺失时没有可供推导的列类型和配置。
        if (codeField == null) {
            throw new IllegalArgumentException("字段不能为空");
        }

        // 保持历史非 JSON 配置自行填写的 Java/前端类型，避免无关字段被本需求重写。
        if (!isJsonDataType(codeField.getDataType())) {
            return CodeFieldTypeResolution.builder()
                    .javaType(codeField.getJavaType())
                    .typescriptType(normalizeLegacyTypescriptType(codeField.getJsType()))
                    .javaImportList(List.of())
                    .typescriptImportList(List.of())
                    .json(false)
                    .jsonArray(false)
                    .generatedObject(false)
                    .build();
        }

        // 先校验完整分支，再读取分支字段，避免生成不完整类型声明。
        validateJsonConfig(codeField.getJsonConfig());
        // 已完成校验的 JSON 配置是本次类型推导的唯一来源。
        CodeJsonConfig jsonConfig = codeField.getJsonConfig();
        // 顶层形态已由校验保证受支持，可安全用于选择数组包装规则。
        CodeJsonShapeEnum shape = CodeJsonShapeEnum.fromValue(jsonConfig.getShape());
        // 使用有序集合去重并稳定输出 import 顺序，避免模板重复 import。
        Set<String> javaImports = new LinkedHashSet<>();
        // 使用有序集合去重并稳定输出 TypeScript import 顺序。
        Set<String> typescriptImports = new LinkedHashSet<>();

        // 基础数组直接根据标量白名单派生元素类型。
        if (CodeJsonShapeEnum.BASIC_ARRAY.equals(shape)) {
            // 标量类型已校验存在，作为 Java 与 TypeScript 元素类型映射的依据。
            CodeJsonScalarTypeEnum scalarType = CodeJsonScalarTypeEnum.fromValue(jsonConfig.getScalarType());
            // 复用公开标量解析结果，确保模板生成 BO 属性与字段数组使用同一映射。
            CodeJsonScalarTypeResolution scalarResolution = resolveScalar(scalarType.getValue());
            // 标量 Java 类型可能需要标准库 import，例如 BigDecimal 和时间类型。
            String elementJavaType = scalarResolution.getJavaType();
            // 标量 TypeScript 类型按前后端 JSON 契约固定映射。
            String elementTypescriptType = scalarResolution.getTypescriptType();
            // 将标量解析提供的标准库 import 合并到字段 import 集合。
            javaImports.addAll(scalarResolution.getJavaImportList());
            // JSON 基础数组固定使用 List，模板必须同时导入集合类型。
            javaImports.add("import java.util.List;");
            return buildJsonResolution("List<" + elementJavaType + ">", toTypescriptArray(elementTypescriptType),
                    javaImports, typescriptImports, true, false, null, elementJavaType);
        }

        // 对象形态先集中解析对象类型来源，后续仅由顶层是否数组决定包装方式。
        CodeJsonObjectSourceEnum objectSource = CodeJsonObjectSourceEnum.fromValue(jsonConfig.getObjectSource());
        // GENERATED 与 REFERENCED 分支都会返回 Java 元素类型和 TypeScript 对象类型。
        ObjectTypeResolution objectType = resolveObjectType(jsonConfig, objectSource, javaImports, typescriptImports);
        // OBJECT 直接声明对象；OBJECT_ARRAY 包装为 List 与 TypeScript 数组。
        if (CodeJsonShapeEnum.OBJECT.equals(shape)) {
            return buildJsonResolution(objectType.javaType(), objectType.typescriptType(), javaImports, typescriptImports,
                    false, objectType.generatedObject(), objectType.objectTypeName(), objectType.javaType());
        }

        // 对象数组需要 Java List import，并在 TypeScript 联合类型时保留正确优先级。
        javaImports.add("import java.util.List;");
        return buildJsonResolution("List<" + objectType.javaType() + ">", toTypescriptArray(objectType.typescriptType()),
                javaImports, typescriptImports, true, objectType.generatedObject(), objectType.objectTypeName(),
                objectType.javaType());
    }

    /**
     * 将 JSON 解析结果覆盖到字段存储的声明类型。
     *
     * 执行流程：解析统一类型结果 -> 覆盖 Java 类型 -> 覆盖 TypeScript 类型 -> 返回解析结果供调用方继续收集模板变量。
     *
     * @param codeField 待覆盖声明类型的 JSON 字段
     * @return 已应用到字段的解析结果
     */
    public CodeFieldTypeResolution applyJsonTypes(CodeField codeField) {
        // 统一解析一次，避免调用方重复判断 JSON 配置分支。
        CodeFieldTypeResolution resolution = resolve(codeField);
        // JSON 以外的字段不得被本方法重写，调用方误用时快速暴露边界错误。
        if (!resolution.isJson()) {
            throw new IllegalArgumentException("仅 JSON 字段可以覆盖派生类型");
        }
        // 将 Java 声明写回持久化配置，保证后续模板生成不依赖客户端类型输入。
        codeField.setJavaType(resolution.getJavaType());
        // 将 TypeScript 声明写回持久化配置，保证前端模板与 Java 映射一致。
        codeField.setJsType(resolution.getTypescriptType());
        return resolution;
    }

    /**
     * 校验 BASIC_ARRAY 专属配置。
     *
     * 执行流程：校验标量白名单 -> 拒绝对象来源 -> 拒绝生成与引用对象配置。
     *
     * @param jsonConfig 已确定为 BASIC_ARRAY 的配置
     */
    private void validateBasicArray(CodeJsonConfig jsonConfig) {
        // 基础数组必须明确声明受支持的元素标量类型。
        if (CodeJsonScalarTypeEnum.fromValue(jsonConfig.getScalarType()) == null) {
            throw new IllegalArgumentException("BASIC_ARRAY 的 scalarType 必须是受支持标量类型");
        }
        // 对象专属字段出现在基础数组中会导致模板无法确定唯一结构，必须拒绝。
        if (!isBlank(jsonConfig.getObjectSource()) || jsonConfig.getGeneratedType() != null || jsonConfig.getReferencedType() != null) {
            throw new IllegalArgumentException("BASIC_ARRAY 不能配置对象类型来源或对象类型");
        }
    }

    /**
     * 校验 OBJECT 和 OBJECT_ARRAY 共用的对象配置。
     *
     * 执行流程：拒绝标量字段 -> 校验对象来源 -> GENERATED 校验生成对象 -> REFERENCED 校验引用对象。
     *
     * @param jsonConfig 已确定为对象形态的配置
     */
    private void validateObject(CodeJsonConfig jsonConfig) {
        // 对象形态不允许混入基础数组的标量类型。
        if (!isBlank(jsonConfig.getScalarType())) {
            throw new IllegalArgumentException("OBJECT 与 OBJECT_ARRAY 不能配置 scalarType");
        }
        // 对象来源决定只允许一个对象配置分支。
        CodeJsonObjectSourceEnum objectSource = CodeJsonObjectSourceEnum.fromValue(jsonConfig.getObjectSource());
        if (objectSource == null) {
            throw new IllegalArgumentException("OBJECT 与 OBJECT_ARRAY 的 objectSource 必须是 GENERATED 或 REFERENCED");
        }

        // 生成对象必须提供属性定义，引用对象配置不可同时存在。
        if (CodeJsonObjectSourceEnum.GENERATED.equals(objectSource)) {
            if (jsonConfig.getReferencedType() != null) {
                throw new IllegalArgumentException("GENERATED 不能配置 referencedType");
            }
            validateGeneratedType(jsonConfig.getGeneratedType());
            return;
        }

        // 引用对象必须提供跨语言类型信息，生成对象配置不可同时存在。
        if (jsonConfig.getGeneratedType() != null) {
            throw new IllegalArgumentException("REFERENCED 不能配置 generatedType");
        }
        validateReferencedType(jsonConfig.getReferencedType());
    }

    /**
     * 校验生成对象类型与其标量属性。
     *
     * 执行流程：校验类型名 -> 校验属性集合非空 -> 逐项校验字段名、说明及标量白名单 -> 拒绝重复字段名。
     *
     * @param generatedType 待校验的生成对象类型
     */
    private void validateGeneratedType(CodeJsonGeneratedType generatedType) {
        // 生成对象缺失时模板没有可输出的类型定义。
        if (generatedType == null) {
            throw new IllegalArgumentException("GENERATED 必须配置 generatedType");
        }
        // 类型名必须是 PascalCase，避免模板输出不符合 Java 类型命名约定或被配置文本注入。
        if (!isGeneratedTypeName(generatedType.getTypeName())) {
            throw new IllegalArgumentException("generatedType.typeName 必须是 PascalCase 类型名称");
        }
        // 空对象没有可验证的 JSON 契约，当前生成器不支持。
        if (generatedType.getProperties() == null || generatedType.getProperties().isEmpty()) {
            throw new IllegalArgumentException("generatedType.properties 不能为空");
        }

        // 属性名称必须唯一，避免生成 Java 或 TypeScript 的重复成员。
        Set<String> fieldNames = new HashSet<>();
        // 逐项校验属性，确保每个字段都有文档名称和白名单标量类型。
        for (CodeJsonGeneratedProperty property : generatedType.getProperties()) {
            if (property == null || !isGeneratedPropertyName(property.getFieldName())) {
                throw new IllegalArgumentException("generatedType.properties.fieldName 必须是 lowerCamelCase 字段名称");
            }
            if (isBlank(property.getLabel())) {
                throw new IllegalArgumentException("generatedType.properties.label 不能为空");
            }
            if (CodeJsonScalarTypeEnum.fromValue(property.getScalarType()) == null) {
                throw new IllegalArgumentException("generatedType.properties.scalarType 必须是受支持标量类型");
            }
            if (!fieldNames.add(property.getFieldName())) {
                throw new IllegalArgumentException("generatedType.properties.fieldName 不能重复：" + property.getFieldName());
            }
        }
    }

    /**
     * 校验引用对象的 Java 和 TypeScript 类型信息。
     *
     * 执行流程：检查引用配置存在 -> 校验 Java 全限定名 -> 校验 TypeScript 类型名与导入路径。
     *
     * @param referencedType 待校验的引用对象类型
     */
    private void validateReferencedType(CodeJsonReferencedType referencedType) {
        // 引用对象缺失时无法为两端模板提供类型声明。
        if (referencedType == null) {
            throw new IllegalArgumentException("REFERENCED 必须配置 referencedType");
        }
        // Java 名称必须为全限定类型名，保证模板无需猜测 import 包。
        if (!isJavaQualifiedName(referencedType.getJavaQualifiedName())) {
            throw new IllegalArgumentException("referencedType.javaQualifiedName 必须是合法 Java 全限定类型名");
        }
        // TypeScript 名称和路径均由引用分支提供，模板不再自行推断。
        if (!isTypescriptIdentifier(referencedType.getTypescriptTypeName())) {
            throw new IllegalArgumentException("referencedType.typescriptTypeName 必须是合法 TypeScript 类型名称");
        }
        if (!isTypescriptImportPath(referencedType.getTypescriptImportPath())) {
            throw new IllegalArgumentException("referencedType.typescriptImportPath 必须是合法模块路径");
        }
    }

    /**
     * 解析对象来源为跨语言对象类型信息。
     *
     * 执行流程：GENERATED 读取生成类型名 -> REFERENCED 提取简单 Java 类型并收集双端 import -> 返回对象模板信息。
     *
     * @param jsonConfig 已校验的 JSON 对象配置
     * @param objectSource 已校验的对象来源
     * @param javaImports 当前字段的 Java import 收集器
     * @param typescriptImports 当前字段的 TypeScript import 收集器
     * @return 对象元素类型及是否需要生成对象定义
     */
    private ObjectTypeResolution resolveObjectType(CodeJsonConfig jsonConfig, CodeJsonObjectSourceEnum objectSource,
                                                    Set<String> javaImports, Set<String> typescriptImports) {
        // 生成来源直接使用配置中的类型名称，定义由模板在当前生成文件中输出。
        if (CodeJsonObjectSourceEnum.GENERATED.equals(objectSource)) {
            // 生成对象配置已通过统一校验，可安全读取类型名称。
            String typeName = jsonConfig.getGeneratedType().getTypeName();
            return new ObjectTypeResolution(typeName, typeName, true, typeName);
        }

        // 引用来源从全限定名提取 Java 简称并保留全名 import。
        CodeJsonReferencedType referencedType = jsonConfig.getReferencedType();
        // Java import 必须来自配置，避免模板对跨模块依赖作错误推断。
        javaImports.add("import " + referencedType.getJavaQualifiedName() + ";");
        // TypeScript import 使用 type-only 语法，避免将纯类型带入运行时包。
        typescriptImports.add("import type { " + referencedType.getTypescriptTypeName() + " } from '"
                + referencedType.getTypescriptImportPath() + "';");
        // 全限定名末段是 Java 声明中使用的简单类型名称。
        String javaType = simpleJavaName(referencedType.getJavaQualifiedName());
        return new ObjectTypeResolution(javaType, referencedType.getTypescriptTypeName(), false, javaType);
    }

    /**
     * 构造 JSON 模板解析结果。
     *
     * 执行流程：复制有序 Java import -> 复制有序 TypeScript import -> 写入 JSON 标记与对象元数据 -> 构建不可共享的结果对象。
     *
     * @param javaType 最终 Java 声明类型
     * @param typescriptType 最终 TypeScript 声明类型
     * @param javaImports Java import 收集器
     * @param typescriptImports TypeScript import 收集器
     * @param jsonArray 顶层值是否为数组
     * @param generatedObject 对象类型是否由模板生成
     * @param objectTypeName 对象类型名
     * @param elementJavaType 数组元素或对象字段类型
     * @return 完整的字段类型解析结果
     */
    private CodeFieldTypeResolution buildJsonResolution(String javaType, String typescriptType, Set<String> javaImports,
                                                         Set<String> typescriptImports, boolean jsonArray,
                                                         boolean generatedObject, String objectTypeName, String elementJavaType) {
        // 复制集合避免调用方继续收集 import 时修改已返回的解析结果。
        List<String> resolvedJavaImports = new ArrayList<>(javaImports);
        // 复制集合避免调用方继续收集 import 时修改已返回的解析结果。
        List<String> resolvedTypescriptImports = new ArrayList<>(typescriptImports);
        return CodeFieldTypeResolution.builder()
                .javaType(javaType)
                .typescriptType(typescriptType)
                .javaImportList(resolvedJavaImports)
                .typescriptImportList(resolvedTypescriptImports)
                .json(true)
                .jsonArray(jsonArray)
                .generatedObject(generatedObject)
                .objectTypeName(objectTypeName)
                .elementJavaType(elementJavaType)
                .build();
    }

    /**
     * 映射 JSON 标量为固定 TypeScript JSON 契约。
     *
     * 执行流程：按标量枚举选择 TypeScript 基础类型 -> Long 使用 number | string -> 返回类型文本。
     *
     * @param scalarType 已校验的 JSON 标量类型
     * @return TypeScript 声明类型
     */
    private String resolveTypescriptScalarType(CodeJsonScalarTypeEnum scalarType) {
        return switch (scalarType) {
            case BOOLEAN -> "boolean";
            case INTEGER, DOUBLE -> "number";
            case LONG -> "number | string";
            case BIG_DECIMAL, STRING, LOCAL_DATE, LOCAL_DATE_TIME -> "string";
        };
    }

    /**
     * 将历史前端构造器类型转换为可用于 TypeScript 声明的基础类型。
     *
     * 执行流程：识别旧配置中的 Boolean、Number、String、Date -> 转为对应 TypeScript 类型 ->
     * 已是新类型或用户自定义类型时保持原值。
     *
     * @param legacyType 历史字段配置中的前端类型
     * @return 可直接写入 TypeScript 模型的类型文本
     */
    private String normalizeLegacyTypescriptType(String legacyType) {
        if (legacyType == null) {
            return null;
        }
        return switch (legacyType) {
            case "Boolean" -> "boolean";
            case "Number" -> "number";
            case "String", "Date" -> "string";
            default -> legacyType;
        };
    }

    /**
     * 收集 JSON 标量对应的 Java 标准库 import。
     *
     * 执行流程：检查 BigDecimal -> 检查 LocalDate -> 检查 LocalDateTime -> 其他基础类型不添加 import。
     *
     * @param javaImports Java import 收集器
     * @param scalarType 已校验的 JSON 标量类型
     */
    private void addScalarJavaImport(Set<String> javaImports, CodeJsonScalarTypeEnum scalarType) {
        // 高精度数值必须导入 java.math.BigDecimal。
        if (CodeJsonScalarTypeEnum.BIG_DECIMAL.equals(scalarType)) {
            javaImports.add("import java.math.BigDecimal;");
            return;
        }
        // 日期类型必须导入 java.time.LocalDate。
        if (CodeJsonScalarTypeEnum.LOCAL_DATE.equals(scalarType)) {
            javaImports.add("import java.time.LocalDate;");
            return;
        }
        // 日期时间类型必须导入 java.time.LocalDateTime。
        if (CodeJsonScalarTypeEnum.LOCAL_DATE_TIME.equals(scalarType)) {
            javaImports.add("import java.time.LocalDateTime;");
        }
    }

    /**
     * 将 TypeScript 元素类型包装为数组并保留联合类型优先级。
     *
     * 执行流程：检测联合类型分隔符 -> 联合类型添加括号 -> 非联合类型直接追加数组后缀。
     *
     * @param elementType TypeScript 数组元素类型
     * @return TypeScript 数组声明类型
     */
    private String toTypescriptArray(String elementType) {
        // Long 映射为联合类型，必须加括号避免 [] 只绑定到最后一个分支。
        if (elementType.contains(" | ")) {
            return "(" + elementType + ")[]";
        }
        return elementType + "[]";
    }

    /**
     * 判断字符串是否为空白。
     *
     * 执行流程：处理空引用 -> 去除首尾空白 -> 返回是否为空。
     *
     * @param value 待判断的字符串
     * @return 为空或仅空白时返回 true
     */
    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * 判断字符串是否为单个 Java 标识符。
     *
     * 执行流程：处理空值 -> 使用固定标识符模式匹配 -> 返回判断结果。
     *
     * @param value 待校验的名称
     * @return 合法 Java 标识符时返回 true
     */
    private boolean isJavaIdentifier(String value) {
        return !isBlank(value) && value.matches(JAVA_IDENTIFIER_PATTERN);
    }

    /**
     * 判断字符串是否为生成对象允许的 PascalCase 类型名。
     *
     * 执行流程：处理空值 -> 使用 PascalCase 模式匹配 -> 返回判断结果。
     *
     * @param value 待校验的生成类型名
     * @return 合法 PascalCase 类型名时返回 true
     */
    private boolean isGeneratedTypeName(String value) {
        return !isBlank(value) && value.matches(GENERATED_TYPE_NAME_PATTERN);
    }

    /**
     * 判断字符串是否为生成对象允许的 lowerCamelCase 属性名。
     *
     * 执行流程：处理空值 -> 使用 lowerCamelCase 模式匹配 -> 返回判断结果。
     *
     * @param value 待校验的生成属性名
     * @return 合法 lowerCamelCase 属性名时返回 true
     */
    private boolean isGeneratedPropertyName(String value) {
        return !isBlank(value) && value.matches(GENERATED_PROPERTY_NAME_PATTERN);
    }

    /**
     * 判断字符串是否为可安全写入 TypeScript named import 的标识符。
     *
     * 执行流程：处理空值 -> 使用 TypeScript 标识符模式匹配 -> 返回判断结果。
     *
     * @param value 待校验的 TypeScript 类型名
     * @return 合法 TypeScript 标识符时返回 true
     */
    private boolean isTypescriptIdentifier(String value) {
        return !isBlank(value) && value.matches(TYPESCRIPT_IDENTIFIER_PATTERN);
    }

    /**
     * 判断字符串是否为可安全写入 TypeScript import 的模块路径。
     *
     * 执行流程：处理空值 -> 限制为模块路径普通字符 -> 拒绝引号、换行和分号等模板注入字符。
     *
     * @param value 待校验的 TypeScript 导入路径
     * @return 合法模块路径时返回 true
     */
    private boolean isTypescriptImportPath(String value) {
        return !isBlank(value) && value.matches(TYPESCRIPT_IMPORT_PATH_PATTERN);
    }

    /**
     * 判断字符串是否为 Java 全限定类型名。
     *
     * 执行流程：处理空值 -> 按点分段 -> 校验至少两个名称段且每段为合法标识符 -> 返回判断结果。
     *
     * @param value 待校验的全限定名
     * @return 合法全限定类型名时返回 true
     */
    private boolean isJavaQualifiedName(String value) {
        // 全限定名至少有包名与类型名两段。
        if (isBlank(value) || !value.contains(".")) {
            return false;
        }
        // 点分段逐项检查，避免生成非法 import 语句。
        String[] nameParts = value.split("\\.");
        for (String namePart : nameParts) {
            if (!isJavaIdentifier(namePart)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 从 Java 全限定类型名取得简单类型名。
     *
     * 执行流程：定位最后一个点 -> 截取点后类型段 -> 返回 Java 字段声明可用名称。
     *
     * @param javaQualifiedName 已校验的 Java 全限定类型名
     * @return 简单类型名称
     */
    private String simpleJavaName(String javaQualifiedName) {
        // 校验已确保至少存在一个点，最后一段必然是可声明的类型名。
        int separatorIndex = javaQualifiedName.lastIndexOf('.');
        return javaQualifiedName.substring(separatorIndex + 1);
    }

    /**
     * 对象来源解析后的内部类型数据。
     *
     * @param javaType Java 字段中使用的对象类型名
     * @param typescriptType TypeScript 字段中使用的对象类型名
     * @param generatedObject 是否由当前模板生成对象定义
     * @param objectTypeName 对象类型名称
     */
    private record ObjectTypeResolution(String javaType, String typescriptType, boolean generatedObject, String objectTypeName) {
    }
}
