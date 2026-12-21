package com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend.domain;

import cn.hutool.core.bean.BeanUtil;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonGeneratedProperty;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonGeneratedType;
import com.diluxue.diplus.base.module.support.codegenerator.service.type.CodeFieldTypeResolution;
import com.diluxue.diplus.base.module.support.codegenerator.service.type.CodeJsonScalarTypeResolution;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.CodeGenerateBaseVariableService;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * JSON GENERATED 对象 BO 模板变量服务。
 *
 * @author Codex
 * @since 2026/09/02
 */
public class JsonBOVariableService extends CodeGenerateBaseVariableService {

    /**
     * 当前动态预览或下载时需要输出的 GENERATED JSON 对象类型名。
     */
    private final String jsonTypeName;

    /**
     * 创建指定 JSON GENERATED 对象的模板变量服务。
     *
     * 执行流程：保存动态对象类型名 -> 后续按名称在配置字段中定位唯一对象定义。
     *
     * @param jsonTypeName 需要生成的 JSON 对象类型名
     */
    public JsonBOVariableService(String jsonTypeName) {
        // 记录动态路径中的对象名，保证预览与下载定位到同一个 JSON 类型定义。
        this.jsonTypeName = jsonTypeName;
    }

    /**
     * 判断当前配置是否包含目标 GENERATED JSON 对象。
     *
     * 执行流程：遍历字段 -> 解析 JSON 类型 -> 匹配 GENERATED 对象名 -> 返回是否可生成。
     *
     * @param form 代码生成配置
     * @return 存在目标 GENERATED 对象时返回 true
     */
    @Override
    public boolean isSupport(CodeGeneratorConfigDTO form) {
        // 仅配置中已声明的 GENERATED 对象允许出现在动态预览或下载路径中。
        return findField(form) != null;
    }

    /**
     * 组装 JSON GENERATED 对象 BO 模板变量。
     *
     * 执行流程：定位对象配置 -> 逐项调用标量解析器 -> 收集 Java import -> 返回对象及属性变量。
     *
     * @param form 代码生成配置
     * @return BO 模板变量
     */
    @Override
    public Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form) {
        // 读取已由支持判断确认存在的字段，作为 GENERATED 对象配置的唯一来源。
        CodeField codeField = findField(form);
        // 获取经统一解析确认的 GENERATED 类型配置，不自行推导属性类型。
        CodeJsonGeneratedType jsonType = codeField.getJsonConfig().getGeneratedType();
        // 使用有序集合收集标量 import，保证相同配置的输出顺序稳定。
        Set<String> importPackages = new LinkedHashSet<>();
        // 保存为 Velocity 补齐 javaType 与 typescriptType 的属性变量。
        List<Map<String, Object>> properties = new ArrayList<>();

        for (CodeJsonGeneratedProperty property : jsonType.getProperties()) {
            // 通过集中标量解析器派生 Java 和 TypeScript 类型，避免 BO 与前端模型出现不同映射。
            CodeJsonScalarTypeResolution scalarResolution = codeFieldTypeResolver.resolveScalar(property.getScalarType());
            // 复制属性说明和名称，以保留原始 JSON 结构顺序及文档语义。
            Map<String, Object> propertyVariable = BeanUtil.beanToMap(property);
            // 写入 Java 声明类型，供 BO 模板直接输出。
            propertyVariable.put("javaType", scalarResolution.getJavaType());
            // 写入 TypeScript 声明类型，供同一动态配置的模型模板复用。
            propertyVariable.put("typescriptType", scalarResolution.getTypescriptType());
            // JSON 对象新增 Long 字符串序列化，其他标量保持原有行为。
            if ("Long".equals(scalarResolution.getJavaType())) {
                // 同时收集注解和导入，供对象模板输出。
                addSerializeAsStringVariable(propertyVariable, importPackages, form.getTableName(),
                        property.getFieldName(), scalarResolution.getJavaType());
            }
            // 合并 BigDecimal、时间等标量所需的标准库 import。
            importPackages.addAll(scalarResolution.getJavaImportList());
            // 保留属性变量供 Velocity 按配置顺序输出成员字段。
            properties.add(propertyVariable);
        }

        // Lombok 为生成 BO 提供访问器，保持项目内领域对象既有风格。
        importPackages.add("import lombok.Data;");
        // 构造动态 BO 模板使用的全部变量。
        return Map.of(
                "packageName", getFullJavaPackageName(form),
                "importPackageList", importPackages.stream().sorted().toList(),
                "jsonType", jsonType,
                "properties", properties
        );
    }

    /**
     * 按动态类型名定位生成该对象的 JSON 字段。
     *
     * 执行流程：遍历字段 -> 调用统一 JSON 类型解析 -> 过滤 GENERATED 对象 -> 匹配请求类型名 -> 返回字段或 null。
     *
     * @param form 代码生成配置
     * @return 配置了目标对象的字段；不存在时返回 null
     */
    private CodeField findField(CodeGeneratorConfigDTO form) {
        for (CodeField codeField : form.getFields()) {
            // 解析字段 JSON 元数据，统一判断是否应在当前模块生成对象 BO。
            CodeFieldTypeResolution resolution = codeFieldTypeResolver.resolve(codeField);
            if (resolution.isGeneratedObject() && jsonTypeName.equals(resolution.getObjectTypeName())) {
                return codeField;
            }
        }
        return null;
    }

}
