package com.diluxue.diplus.base.module.support.codegenerator.service.variable;

import com.google.common.base.CaseFormat;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeFrontComponentEnum;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeBasic;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeInsertAndUpdate;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeInsertAndUpdateField;
import com.diluxue.diplus.base.module.support.codegenerator.service.type.CodeFieldTypeResolution;
import com.diluxue.diplus.base.module.support.codegenerator.service.type.CodeFieldTypeResolver;
import org.apache.commons.collections4.CollectionUtils;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * @author lzl
 * @date 2026-08-19
 */
public abstract class CodeGenerateBaseVariableService {

    /**
     * 字段跨语言类型解析器，用于让各模板共享 JSON 类型、import 与数组标记的同一派生结果。
     */
    protected final CodeFieldTypeResolver codeFieldTypeResolver = new CodeFieldTypeResolver();

    public abstract Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form);

    /**
     * 是否支持 :
     * 1、增加、修改
     * 2、删除
     *
     * @param form
     * @return
     */
    public abstract boolean isSupport(CodeGeneratorConfigDTO form);

    /**
     * 获取所有 JavaBean 的 import 包名。
     *
     * 执行流程：解析 Java 类名 -> 解析包含模块段的业务包名 -> 拼接实体、DTO 和 VO 的全限定类名并返回。
     *
     * @param form 代码生成配置
     * @return JavaBean import 语句集合
     */
    public List<String> getJavaBeanImportClass(CodeGeneratorConfigDTO form) {
        // 统一使用 Java 类名，兼容新增 javaClassName 与历史 moduleName 两种配置。
        String upperCamelName = CaseFormat.UPPER_CAMEL.to(CaseFormat.UPPER_CAMEL, getJavaClassName(form));
        // 统一使用包含模块段的业务包名，确保所有分层导入指向同一包树。
        String javaPackageName = getFullJavaPackageName(form);
        ArrayList<String> list = new ArrayList<>();

        list.add("import " + javaPackageName + ".domain.entity." + upperCamelName + "Entity;");

        list.add("import " + javaPackageName + ".domain.dto." + upperCamelName + "AddDTO;");
        list.add("import " + javaPackageName + ".domain.dto." + upperCamelName + "UpdateDTO;");
        list.add("import " + javaPackageName + ".domain.dto.query." + upperCamelName + "QueryDTO;");

        list.add("import " + javaPackageName + ".domain.vo." + upperCamelName + "VO;");
        return list;
    }

    /**
     * 获取生成代码使用的完整 Java 包名。
     *
     * 执行流程：读取基础包名 -> 判断是否存在新格式的 Java 类名 -> 新格式将模块名规范化为小写并追加到基础包名，
     * 历史格式则直接返回原包名，从而避免旧配置生成路径发生变化。
     *
     * @param form 代码生成配置
     * @return 包含模块段的完整 Java 包名
     */
    protected String getFullJavaPackageName(CodeGeneratorConfigDTO form) {
        // 读取基础命名配置，作为包名和兼容判断的统一来源。
        CodeBasic basic = form.getBasic();
        // 读取用户填写的基础包名，历史配置必须原样保留。
        String javaPackageName = basic.getJavaPackageName();
        // 只有同时填写 Java 类名时才认定为新配置，避免把旧 moduleName 误当作包模块。
        boolean hasJavaClassName = StringUtil.isNotBlank(basic.getJavaClassName());
        if (!hasJavaClassName || StringUtil.isBlank(basic.getModuleName())) {
            return javaPackageName;
        }
        // 包名段统一转为小写，满足 Java 包名约定并保持 test、Test 两种输入结果一致。
        String modulePackageName = basic.getModuleName().trim().toLowerCase(Locale.ROOT);
        // 模块名作为基础包的直接子段，形成如 com.hy.test 的完整业务包名。
        return javaPackageName + "." + modulePackageName;
    }

    /**
     * 获取生成 Java 类型使用的类名。
     *
     * 执行流程：优先读取新配置的 javaClassName -> 缺失时回退到历史 moduleName，保证存量配置仍能生成原类名。
     *
     * @param form 代码生成配置
     * @return Java 类名原始命名
     */
    protected String getJavaClassName(CodeGeneratorConfigDTO form) {
        // 基础命名配置是类名解析的唯一来源，避免不同模板各自实现兼容分支。
        CodeBasic basic = form.getBasic();
        // 新配置将 moduleName 用于包模块，javaClassName 用于类型命名；缺失时回退历史字段。
        return StringUtil.isNotBlank(basic.getJavaClassName()) ? basic.getJavaClassName() : basic.getModuleName();
    }


    /**
     * 根据列名查找 CodeField
     */
    public CodeField getCodeFieldByColumnName(String columnName, CodeGeneratorConfigDTO form) {
        List<CodeField> fields = form.getFields();
        if (CollectionUtils.isEmpty(fields)) {
            return null;
        }

        return fields.stream().filter(e -> StringUtil.equals(columnName, e.getColumnName())).findFirst().orElse(null);
    }


    /**
     * 判断字段是否使用文件或图片上传的数据转换。
     *
     * 执行流程：读取增改配置 -> 配置或字段列表为空时返回 false ->
     * 按列名查找配置，未命中时返回 false，命中时判断是否为上传组件。
     *
     * @param columnName 需要判断的数据库列名
     * @param form 当前代码生成配置
     * @return 文件或图片上传字段返回 true
     */
    protected boolean isFile(String columnName, CodeGeneratorConfigDTO form) {
        // 上传选择由增改配置维护，未配置增改时不改变字段原有数据类型。
        CodeInsertAndUpdate insertAndUpdate = form.getInsertAndUpdate();
        if (insertAndUpdate == null) {
            return false;
        }

        // 仅读取当前表的增改字段，避免把其他列误判为文件列表。
        List<CodeInsertAndUpdateField> fieldList = insertAndUpdate.getFieldList();
        // 没有字段配置时保留普通属性的生成方式。
        if (CollectionUtils.isEmpty(fieldList)) {
            return false;
        }

        // 按数据库列名定位用户选择的组件配置。
        Optional<CodeInsertAndUpdateField> first = fieldList.stream().filter(e -> columnName.equals(e.getColumnName())).findFirst();
        // 列未配置时不增加文件序列化或反序列化。
        if (!first.isPresent()) {
            return false;
        }

        // 已命中的配置决定前端列表与后端文件标识是否需要互转。
        CodeInsertAndUpdateField field = first.get();
        // 两种上传组件共享转换协议，图片格式限制由前端控件承担。
        return CodeFrontComponentEnum.isUpload(field.getFrontComponent());
    }

    /**
     * 是否为 字典
     */
    protected boolean isDict(String columnName, CodeGeneratorConfigDTO form) {
        CodeField codeField = getCodeField(columnName, form);
        return codeField != null && codeField.getDict() != null;
    }

    /**
     * 是否为 枚举
     */
    protected boolean isEnum(String columnName, CodeGeneratorConfigDTO form) {
        CodeField codeField = getCodeField(columnName, form);
        return codeField != null && codeField.getEnumName() != null;
    }

    private CodeField getCodeField(String columnName, CodeGeneratorConfigDTO form) {
        List<CodeField> fields = form.getFields();
        if (CollectionUtils.isEmpty(fields)) {
            return null;
        }

        return fields.stream().filter(e -> columnName.equals(e.getColumnName())).findFirst().orElse(null);
    }

    /**
     * 获取字段集合
     *
     * @param form
     * @return
     */
    protected Map<String, CodeField> getFieldMap(CodeGeneratorConfigDTO form) {
        List<CodeField> fields = form.getFields();
        if (fields == null) {
            return new HashMap<>();
        }

        return fields.stream().collect(Collectors.toMap(CodeField::getColumnName, Function.identity()));
    }

    /**
     * 获取java类型
     *
     * @return
     */
    protected String getJavaPackageName(String javaType) {
        if ("BigDecimal".equals(javaType)) {
            return "import java.math.BigDecimal;";
        } else if ("LocalDate".equals(javaType)) {
            return "import java.time.LocalDate;";
        } else if ("LocalDateTime".equals(javaType)) {
            return "import java.time.LocalDateTime;";
        } else {
            return null;
        }
    }

    /**
     * 将集中解析的字段 Java 类型和 JSON 元数据写入模板变量。
     *
     * 执行流程：调用字段类型解析器 -> 覆盖模板字段 Java 类型 -> 合并 JSON 所需 import ->
     * GENERATED 对象补充当前模块 BO import -> 返回解析结果供实体和前端模板继续使用。
     *
     * @param fieldVariable 当前字段的模板变量
     * @param codeField 当前代码生成字段
     * @param importPackages 当前模板收集的 Java import
     * @param form 当前代码生成配置
     * @return 字段统一类型解析结果
     */
    protected CodeFieldTypeResolution addResolvedJavaTypeVariables(Map<String, Object> fieldVariable,
                                                                    CodeField codeField,
                                                                    Set<String> importPackages,
                                                                    CodeGeneratorConfigDTO form) {
        // 使用唯一解析入口派生 JSON 与非 JSON 字段的声明类型，禁止模板各自维护映射表。
        CodeFieldTypeResolution resolution = codeFieldTypeResolver.resolve(codeField);
        // 使用解析结果覆盖模板变量中的历史 Java 类型，确保 JSON 分支不再依赖客户端传入的 javaType。
        fieldVariable.put("javaType", resolution.getJavaType());
        // 同步暴露 TypeScript 类型，供前端模型模板与共用变量服务复用。
        fieldVariable.put("typescriptType", resolution.getTypescriptType());

        // 非 JSON 字段保持现有 import 和模板分支，避免无关代码生成行为变化。
        if (!resolution.isJson()) {
            return resolution;
        }

        // 将 JSON 标记和数组标记暴露给实体及前端模板，复用公共 JSON TypeHandler 配置。
        fieldVariable.put("isJson", true);
        fieldVariable.put("isJsonArray", resolution.isJsonArray());
        // 合并解析器已经确定的集合、时间、引用对象等 Java import。
        importPackages.addAll(resolution.getJavaImportList());
        // GENERATED 类型仅在当前模块生成 BO，因此由当前业务包补充确定性 import。
        if (resolution.isGeneratedObject()) {
            importPackages.add("import " + getFullJavaPackageName(form) + ".domain.bo."
                    + resolution.getObjectTypeName() + ";");
        }
        return resolution;
    }

    /**
     * 判断生成字段是否需要使用字符串 JSON 契约。
     *
     * <p>执行流程：Long 字段直接使用字符串契约 -> 其他类型沿用 Integer 标识字段的原有规则。</p>
     *
     * @param tableName 当前生成表的数据库表名
     * @param fieldName 生成后的 Java 字段名称
     * @param javaType 生成后的 Java 字段类型
     * @return 需要按字符串传输时返回 true
     */
    protected boolean isSerializeAsStringField(String tableName, String fieldName, String javaType) {
        // Long 字段统一按字符串传输，避免大整数在前端丢失精度。
        if ("Long".equals(javaType)) {
            return true;
        }
        // Integer 仅保留已有标识字段的字符串契约。
        boolean numericIdType = "Integer".equals(javaType);
        // Integer 类型的 table_column.table_id 是固定表格编号，保持 JSON number。
        boolean tableColumnIdentifier = "table_column".equals(tableName) && "tableId".equals(fieldName);
        // 识别主键、外键和公共审计用户标识，覆盖当前生成器产生的所有业务 ID 字段。
        boolean idName = "id".equals(fieldName) || fieldName.endsWith("Id")
                || "createBy".equals(fieldName) || "updateBy".equals(fieldName);
        return numericIdType && !tableColumnIdentifier && idName;
    }

    /**
     * 解析字段用于前后端长度校验的最大字符数。
     *
     * <p>执行流程：判断字段 Java 类型是否为字符串 -> 排除已由枚举与字典约束的字段 ->
     * 校验数据库列长度是否落在 int 可表达范围 -> 返回最终长度上限或空值。</p>
     *
     * @param codeField 当前代码生成字段
     * @return 字符串字段的有效长度上限；非字符串、枚举、字典或无有效长度时返回 null
     */
    protected Integer resolveEffectiveMaxLength(CodeField codeField) {
        // 仅字符串类型字段才有字符长度上限的概念。
        if (codeField == null || !"String".equals(codeField.getJavaType())) {
            return null;
        }
        // 枚举字段由 @CheckEnum 约束取值，字典字段的值来自字典编码，均不叠加长度校验。
        if (StringUtil.isNotBlank(codeField.getEnumName()) || StringUtil.isNotBlank(codeField.getDict())) {
            return null;
        }
        // 数据库实时字符最大长度，作为后端 @Size 与前端 maxlength/rules max 的统一来源。
        Long maxLength = codeField.getMaxLength();
        // longtext 等大字段长度超出 int 表达范围，生成校验没有实际约束意义，直接跳过。
        if (maxLength == null || maxLength <= 0 || maxLength > Integer.MAX_VALUE) {
            return null;
        }
        return maxLength.intValue();
    }

    /**
     * 向模板变量补充字符串 JSON 注解和对应 import。
     *
     * <p>执行流程：识别ID集合并补充集合注解 -> 其余字段沿用标量规则 ->
     * 收集对应注解import，供各 Java 类模板统一输出。</p>
     *
     * @param fieldVariable 当前字段的模板变量
     * @param importPackages 当前模板需要导入的包集合
     * @param tableName 当前生成表的数据库表名
     * @param fieldName 生成后的 Java 字段名称
     * @param javaType 生成后的 Java 字段类型
     */
    protected void addSerializeAsStringVariable(Map<String, Object> fieldVariable, Set<String> importPackages,
                                               String tableName, String fieldName, String javaType) {
        // ID集合按元素使用字符串契约；普通Long数值集合保持原数值语义。
        boolean idCollection = ("List<Long>".equals(javaType) || "List<Integer>".equals(javaType))
                && fieldName.endsWith("Ids");
        // 复用既有模板插槽，只改变集合字段的注解及对应导入。
        if (idCollection) {
            fieldVariable.put("serializeAsString", "\n    @SerializeElementsAsString");
            importPackages.add("import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;");
            return;
        }
        // 根据最终 Java 类型和既有标识规则决定是否写入注解。
        if (!isSerializeAsStringField(tableName, fieldName, javaType)) {
            return;
        }
        // 向 Velocity 注入当前字段的字符串序列化注解，并同步收集编译所需 import。
        fieldVariable.put("serializeAsString", "\n    @SerializeAsString");
        importPackages.add("import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;");
    }

}
