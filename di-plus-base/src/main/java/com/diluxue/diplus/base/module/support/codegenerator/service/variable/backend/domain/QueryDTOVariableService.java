package com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend.domain;

import cn.hutool.core.bean.BeanUtil;
import com.google.common.base.CaseFormat;
import com.diluxue.diplus.base.common.util.EnumUtil;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeQueryFieldQueryTypeEnum;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeQueryField;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.CodeGenerateBaseVariableService;
import org.apache.commons.lang3.tuple.ImmutablePair;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author lzl
 * @date 2026-08-19
 */

public class QueryDTOVariableService extends CodeGenerateBaseVariableService {


    @Override
    public boolean isSupport(CodeGeneratorConfigDTO form) {
        return true;
    }

    /**
     * 组装查询 DTO 模板的包名、字段和 import。
     *
     * 执行流程：遍历查询字段 -> 按查询类型推导 Java 类型和校验变量 ->
     * 存在创建时间列时补充实际主键 getter，否则保持原排序行为 -> 返回查询 DTO 模板变量。
     *
     * @param form 代码生成配置
     * @return 查询 DTO 模板变量
     */
    @Override
    public Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form) {
        // 保存 QueryDTO 模板的专属变量，包括包名、import 与已转换查询字段。
        Map<String, Object> variablesMap = new HashMap<>();
        // 一次性解析 import 与字段变量，确保两者共用相同的查询类型和实体属性映射。
        ImmutablePair<List<String>, List<Map<String, Object>>> packageListAndFields = getPackageListAndFields(form);
        // 写入生成 QueryDTO 所属包名，保持与实体和其他 DTO 的业务模块一致。
        variablesMap.put("packageName", getFullJavaPackageName(form) + ".domain.dto.query");
        // 写入模板需要的稳定排序 import 集合。
        variablesMap.put("importPackageList", packageListAndFields.getLeft());
        // 写入包含实体 Lambda 字段元数据的查询字段集合。
        variablesMap.put("fields", packageListAndFields.getRight());
        // 仅真实存在创建时间列的表生成默认排序，避免非标准表引用不存在的数据库列。
        boolean hasCreateTime = form.getFields().stream()
                .anyMatch(field -> "create_time".equalsIgnoreCase(field.getColumnName()));
        // 模板按此标记决定是否使用基类创建时间 getter。
        variablesMap.put("hasCreateTime", hasCreateTime);
        if (hasCreateTime) {
            // 主键来自现有字段元数据，与生成器公共变量保持相同的单主键选择规则。
            CodeField primaryKey = form.getFields().stream()
                    .filter(field -> Boolean.TRUE.equals(field.getPrimaryKeyFlag())).findFirst().orElseThrow();
            // 使用实际 Java 属性名生成 getter，支持 orderId 等非 id 主键。
            variablesMap.put("defaultOrderPrimaryKeyGetter",
                    "get" + CaseFormat.LOWER_CAMEL.to(CaseFormat.UPPER_CAMEL, primaryKey.getFieldName()));
        }
        return variablesMap;
    }

    /**
     * 组装 QueryDTO 的 import 与查询字段模板变量。
     *
     * 执行流程：读取查询字段配置 -> 初始化实体 Wrapper 固定 import -> 逐项解析查询类型和实体属性 ->
     * 补充校验与 JSON 契约变量 -> 对 import 排序并返回模板变量对。
     *
     * @param form 完整代码生成配置
     * @return 左侧为稳定排序的 import 集合，右侧为可供 Velocity 渲染的查询字段变量
     */
    public ImmutablePair<List<String>, List<Map<String, Object>>> getPackageListAndFields(CodeGeneratorConfigDTO form) {
        // 读取当前表配置的全部查询字段，决定 QueryDTO 属性和 Wrapper 条件。
        List<CodeQueryField> fields = form.getQueryFields();
        // 收集并去重 QueryDTO 所需 import，最终按字典序稳定输出。
        HashSet<String> packageList = new HashSet<>();

        // QueryDTO 直接返回实体 Lambda Wrapper，避免生成单表查询专用 DAO 方法与 XML。
        String entityClassName = CaseFormat.UPPER_CAMEL.to(CaseFormat.UPPER_CAMEL, getJavaClassName(form)) + "Entity";
        // 添加 Wrapper 固定依赖，供生成方法创建 Lambda 条件。
        packageList.add("import com.baomidou.mybatisplus.core.conditions.Wrapper;");
        // 添加 MyBatis-Plus Wrapper 工具类依赖，供生成方法创建 Lambda 查询对象。
        packageList.add("import com.baomidou.mybatisplus.core.toolkit.Wrappers;");
        // 添加当前业务实体依赖，供生成方法引用字段 getter。
        packageList.add("import " + getFullJavaPackageName(form) + ".domain.entity." + entityClassName + ";");

        /**
         * 1、LocalDate、LocalDateTime、BigDecimal 类型的包名
         * 2、排序
         */

        // 保存按照配置顺序转换后的查询字段变量，保证 QueryDTO 属性和条件输出稳定。
        List<Map<String, Object>> finalFieldList = new ArrayList<>();

        for (CodeQueryField field : fields) {

            // 复制当前查询字段元数据，避免在持久化配置对象上写入模板派生变量。
            Map<String, Object> finalFieldMap = new HashMap<>(BeanUtil.beanToMap(field));
            // 读取配置中的查询类型文本，作为枚举解析和模板条件分支依据。
            String queryTypeEnumStr = field.getQueryTypeEnum();
            // 将查询类型文本转换为受支持枚举，避免模板为非法配置输出残缺代码。
            CodeQueryFieldQueryTypeEnum queryTypeEnum = EnumUtil.getEnumByValue(queryTypeEnumStr, CodeQueryFieldQueryTypeEnum.class);
            if (queryTypeEnum == null) {
                continue;
            }

            // 查询配置的列名必须能够映射到实体字段，确保生成的 Lambda 方法引用可编译。
            List<Map<String, Object>> entityFields = resolveEntityFields(field, form);
            finalFieldMap.put("entityFields", entityFields);

            // 构造 Swagger 字段说明注解，供非枚举查询条件直接使用。
            String apiModelProperty = "@Schema(description = \"" + field.getLabel() + "\")";
            finalFieldMap.put("apiModelProperty", apiModelProperty);
            // 添加 Swagger 注解依赖，保证生成属性描述可编译。
            packageList.add("import io.swagger.v3.oas.annotations.media.Schema;");

            // 保存当前查询条件首列对应的字段定义，用于推导 Java 类型和枚举信息。
            CodeField codeField = null;

            switch (queryTypeEnum) {
                case EQUAL:
                    // 读取等值查询首列的字段类型，保持 DTO 与实体声明一致。
                    codeField = getRequiredCodeField(field.getColumnNameList().get(0), form);
                    finalFieldMap.put("javaType", codeField.getJavaType());
                    break;
                case DATE_RANGE:
                case DATE:
                    // 日期条件统一以 LocalDate 表达，保持现有查询 DTO 契约。
                    packageList.add("import java.time.LocalDate;");
                    finalFieldMap.put("javaType", "LocalDate");
                    break;
                case ENUM:
                    // 读取枚举查询首列的字段定义，以生成枚举类型和校验注解。
                    codeField = getRequiredCodeField(field.getColumnNameList().get(0), form);

                    // 添加枚举描述、校验与业务枚举类型 import。
                    packageList.add("import com.diluxue.diplus.base.common.swagger.SchemaEnum;");
                    packageList.add("import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;");
                    packageList.add("import " + getFullJavaPackageName(form) + ".constant." + codeField.getEnumName() + ";");

                    // 构造枚举入参校验注解，阻止非法枚举值进入分页查询。
                    String checkEnum = "@CheckEnum(value = " + codeField.getEnumName() + ".class, message = \"" + codeField.getLabel() + " 错误\")";
                    finalFieldMap.put("apiModelProperty", "@SchemaEnum(value = " + codeField.getEnumName() + ".class, desc = \"" + codeField.getLabel() + "\")");
                    finalFieldMap.put("checkEnum", checkEnum);
                    finalFieldMap.put("isEnum", true);

                    finalFieldMap.put("javaType", codeField.getJavaType());
                    break;
                case DICT:
                    // 读取字典查询首列的字段定义，以判定是否生成字典反序列化注解。
                    codeField = getRequiredCodeField(field.getColumnNameList().get(0), form);
                    // 字典编码存在时，补充请求参数反序列化所需的注解和处理器 import。
                    if (StringUtil.isNotEmpty(codeField.getDict())) {
                        finalFieldMap.put("dict", "\n    @JsonDeserialize(using = DictDataDeserializer.class)");
                        packageList.add("import com.fasterxml.jackson.databind.annotation.JsonDeserialize;");
                        packageList.add("import com.diluxue.diplus.base.common.json.deserializer.DictDataDeserializer;");
                    }
                    finalFieldMap.put("javaType", "String");
                    // 字典匹配依赖 Hutool 的非空字符串判断。
                    packageList.add("import cn.hutool.core.util.StrUtil;");
                    break;
                case LIKE:
                    finalFieldMap.put("javaType", "String");
                    // 模糊查询依赖 Hutool 的非空字符串判断。
                    packageList.add("import cn.hutool.core.util.StrUtil;");
                    break;
                default:
                    finalFieldMap.put("javaType", "String");
            }

            // 根据最终字段类型，为 Long 属性及既有标识字段补充字符串 JSON 契约。
            addSerializeAsStringVariable(finalFieldMap, packageList, form.getTableName(), field.getFieldName(),
                    (String) finalFieldMap.get("javaType"));

            finalFieldList.add(finalFieldMap);
        }

        // 添加 QueryDTO 的 Lombok 数据类注解 import。
        packageList.add("import lombok.Data;");
        packageList.add("import lombok.EqualsAndHashCode;");

        // 过滤空 import 并按字典序稳定排序，避免同一配置生成的源码出现无意义 diff。
        List<String> packageNameList = packageList.stream().filter(Objects::nonNull).sorted().collect(Collectors.toList());
        return ImmutablePair.of(packageNameList, finalFieldList);
    }

    /**
     * 将查询列配置转换为实体 Lambda 方法引用需要的字段变量。
     *
     * 执行流程：遍历查询列 -> 查找同名代码生成字段 -> 计算属性 UpperCamel 名称 -> 返回模板变量集合。
     *
     * @param queryField 当前查询字段配置
     * @param form 完整代码生成配置
     * @return 按查询列顺序排列的实体字段模板变量
     */
    private List<Map<String, Object>> resolveEntityFields(CodeQueryField queryField, CodeGeneratorConfigDTO form) {
        // 保存每个查询列对应的实体属性，供 Like 多列分组和其他首列条件共同使用。
        List<Map<String, Object>> entityFields = new ArrayList<>();
        for (String columnName : queryField.getColumnNameList()) {
            // 读取列对应的实体字段，避免模板生成不存在的 getter 方法引用。
            CodeField codeField = getRequiredCodeField(columnName, form);
            // 组装实体字段名称、数据库列名和 Lambda getter 后缀。
            Map<String, Object> entityField = new HashMap<>();
            entityField.put("fieldName", codeField.getFieldName());
            entityField.put("columnName", codeField.getColumnName());
            entityField.put("upperCamel", CaseFormat.LOWER_CAMEL.to(CaseFormat.UPPER_CAMEL, codeField.getFieldName()));
            entityFields.add(entityField);
        }
        return entityFields;
    }

    /**
     * 获取查询列对应的代码生成字段。
     *
     * 执行流程：按列名查找字段 -> 找到时返回 -> 缺失时抛出配置异常阻止生成不可编译的 Lambda 查询代码。
     *
     * @param columnName 查询配置中的数据库列名
     * @param form 完整代码生成配置
     * @return 已存在的代码生成字段
     */
    private CodeField getRequiredCodeField(String columnName, CodeGeneratorConfigDTO form) {
        // 查找当前数据库列对应的实体字段定义。
        CodeField codeField = getCodeFieldByColumnName(columnName, form);
        if (codeField == null) {
            throw new IllegalArgumentException("查询条件未找到对应字段：" + columnName);
        }
        return codeField;
    }

}
