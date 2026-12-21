package com.diluxue.diplus.base.module.support.codegenerator.service.variable.front;

import cn.hutool.core.bean.BeanUtil;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeQueryFieldQueryTypeEnum;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeInsertAndUpdateField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonGeneratedProperty;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonGeneratedType;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeQueryField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeTableField;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonScalarTypeEnum;
import com.diluxue.diplus.base.module.support.codegenerator.service.type.CodeFieldTypeResolution;
import com.diluxue.diplus.base.module.support.codegenerator.service.type.CodeJsonScalarTypeResolution;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.CodeGenerateBaseVariableService;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * TypeScript 模型模板变量服务。
 *
 * @author Codex
 * @since 2026/09/02
 */
public class ModelVariableService extends CodeGenerateBaseVariableService {

    /**
     * TypeScript 模型始终生成，用于为 API、列表和表单提供同一模块类型声明。
     *
     * @param form 代码生成配置
     * @return 始终返回 true
     */
    @Override
    public boolean isSupport(CodeGeneratorConfigDTO form) {
        return true;
    }

    /**
     * 组装 TypeScript 模型模板变量。
     *
     * 执行流程：收集 GENERATED JSON interface 与引用类型 import -> 构建 VO、增改和查询字段 -> 返回 model.ts 模板变量。
     *
     * @param form 代码生成配置
     * @return TypeScript 模型模板变量
     */
    @Override
    public Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form) {
        // 收集所有 JSON 字段跨模块引用的 type-only import，并按首次出现顺序保持稳定。
        Set<String> typescriptImports = new LinkedHashSet<>();
        // 保存以对象类型名为键的 GENERATED 类型，避免多个字段使用同一结构时重复声明 interface。
        Map<String, Map<String, Object>> jsonTypes = collectGeneratedJsonTypes(form, typescriptImports);
        // 构建列表展示字段的 TypeScript 类型变量。
        List<Map<String, Object>> voFields = collectVoFields(form, typescriptImports);
        // 构建新增 DTO 字段，requiredFlag 决定 interface 属性是否可选。
        List<Map<String, Object>> addDTOFields = collectFormFields(form, true, typescriptImports);
        // 构建更新 DTO 字段，并始终包含主键以与后端 UpdateDTO 契约一致。
        List<Map<String, Object>> updateDTOFields = collectFormFields(form, false, typescriptImports);
        // 构建查询页面实际绑定的字段，覆盖日期范围的本地数组及其起止参数。
        List<Map<String, Object>> queryDTOFields = collectQueryFields(form, typescriptImports);

        // 返回 model.ts 所需变量；import 排序保证预览、下载及测试结果可重复。
        return Map.of(
                "typescriptImportList", typescriptImports.stream().sorted().toList(),
                "jsonTypes", new ArrayList<>(jsonTypes.values()),
                "voFields", voFields,
                "addDTOFields", addDTOFields,
                "updateDTOFields", updateDTOFields,
                "queryDTOFields", queryDTOFields
        );
    }

    /**
     * 收集当前模块需要生成的 JSON interface 及引用对象 import。
     *
     * 执行流程：遍历字段 -> 调用集中解析器 -> 合并引用 import -> GENERATED 类型转为属性变量 -> 按类型名去重。
     *
     * @param form 代码生成配置
     * @param typescriptImports TypeScript type-only import 收集器
     * @return 以对象类型名去重后的 JSON interface 模板变量
     */
    private Map<String, Map<String, Object>> collectGeneratedJsonTypes(CodeGeneratorConfigDTO form,
                                                                         Set<String> typescriptImports) {
        // 使用有序 Map 保留首次配置的 GENERATED 类型顺序。
        Map<String, Map<String, Object>> jsonTypes = new LinkedHashMap<>();
        for (CodeField codeField : form.getFields()) {
            // 使用集中解析结果识别需要在当前模型文件内生成的对象类型。
            CodeFieldTypeResolution resolution = codeFieldTypeResolver.resolve(codeField);
            if (!resolution.isGeneratedObject()) {
                continue;
            }

            // GENERATED 分支已由解析器验证，可安全读取对象类型及属性配置。
            CodeJsonGeneratedType generatedType = codeField.getJsonConfig().getGeneratedType();
            // 同名对象只生成一次 interface，避免多 JSON 字段复用一个结构时出现重复声明。
            jsonTypes.putIfAbsent(resolution.getObjectTypeName(), createGeneratedTypeVariable(generatedType));
        }
        return jsonTypes;
    }

    /**
     * 构造单个 GENERATED JSON interface 的模板变量。
     *
     * 执行流程：复制对象名称 -> 遍历属性 -> 调用集中标量解析器 -> 写入 TypeScript 属性类型 -> 返回 interface 变量。
     *
     * @param generatedType 已验证的 GENERATED 对象配置
     * @return 包含 typeName 与属性类型的模板变量
     */
    private Map<String, Object> createGeneratedTypeVariable(CodeJsonGeneratedType generatedType) {
        // 保存按配置顺序生成的 interface 属性变量。
        List<Map<String, Object>> properties = new ArrayList<>();
        for (CodeJsonGeneratedProperty property : generatedType.getProperties()) {
            // 标量类型统一由共享解析器映射，确保 Java BO 与 TypeScript interface 使用同一 JSON 契约。
            CodeJsonScalarTypeResolution scalarResolution = codeFieldTypeResolver.resolveScalar(property.getScalarType());
            // 复制属性名和说明，以供 model.ts 模板输出文档及字段声明。
            Map<String, Object> propertyVariable = BeanUtil.beanToMap(property);
            // 写入集中解析得到的 TypeScript 类型。
            propertyVariable.put("typescriptType", scalarResolution.getTypescriptType());
            // 保留属性变量顺序，保证预览和压缩包内容稳定。
            properties.add(propertyVariable);
        }

        // 复制对象配置后附加已解析属性变量，避免修改持久化 JSON 模型。
        Map<String, Object> generatedTypeVariable = BeanUtil.beanToMap(generatedType);
        generatedTypeVariable.put("properties", properties);
        return generatedTypeVariable;
    }

    /**
     * 收集 VO 显示字段的 TypeScript 类型变量。
     *
     * 执行流程：遍历显示列表配置 -> 定位字段元数据 -> 调用集中类型解析 -> 生成非可选 VO 属性变量。
     *
     * @param form 代码生成配置
     * @param typescriptImports TypeScript type-only import 收集器
     * @return VO 字段模板变量
     */
    private List<Map<String, Object>> collectVoFields(CodeGeneratorConfigDTO form, Set<String> typescriptImports) {
        // 保存按列表配置顺序输出的 VO 属性变量。
        List<Map<String, Object>> voFields = new ArrayList<>();
        for (CodeTableField tableField : form.getTableFields()) {
            if (!Boolean.TRUE.equals(tableField.getShowFlag())) {
                continue;
            }
            // 根据列表列名定位代码字段，确保 TypeScript 类型与 Java VO 使用相同字段来源。
            CodeField codeField = getCodeFieldByColumnName(tableField.getColumnName(), form);
            if (codeField == null) {
                continue;
            }
            // 生成 VO 非可选属性，并合并 REFERENCED JSON 类型 import。
            Map<String, Object> fieldVariable = createTypescriptFieldVariable(codeField, tableField.getLabel(), false,
                    typescriptImports, super.isFile(codeField.getColumnName(), form));
            // 普通BigDecimal响应由JsonConfig写为字符串，未赋值时仍保留JSON null。
            if ("BigDecimal".equals(codeField.getJavaType()) && !codeFieldTypeResolver.isJsonDataType(codeField.getDataType())) {
                fieldVariable.put("typescriptType", "string | null");
            }
            // 仅调整响应模型，不改变共用JSON结构或查询输入类型。
            voFields.add(fieldVariable);
        }
        return voFields;
    }

    /**
     * 收集新增或更新表单字段的 TypeScript 类型变量。
     *
     * 执行流程：遍历字段配置 -> 按新增/更新标记筛选 -> 更新模式补齐主键 -> 调用集中解析器 -> 输出可选性变量。
     *
     * @param form 代码生成配置
     * @param insertMode true 时生成新增字段，false 时生成更新字段
     * @param typescriptImports TypeScript type-only import 收集器
     * @return 表单字段模板变量
     */
    private List<Map<String, Object>> collectFormFields(CodeGeneratorConfigDTO form, boolean insertMode,
                                                         Set<String> typescriptImports) {
        // 保存每个字段对应的增改配置，供 requiredFlag 与操作标记判断。
        Map<String, CodeInsertAndUpdateField> formFieldMap = new LinkedHashMap<>();
        for (CodeInsertAndUpdateField formField : form.getInsertAndUpdate().getFieldList()) {
            // 以数据库列名保存配置，保证后续与 CodeField 一一对应。
            formFieldMap.put(formField.getColumnName(), formField);
        }

        // 保存按 CodeField 顺序输出的表单属性变量，稳定生成结果。
        List<Map<String, Object>> formFields = new ArrayList<>();
        for (CodeField codeField : form.getFields()) {
            // 读取字段对应的增改配置；主键可能未在用户配置中勾选更新，因此允许为空。
            CodeInsertAndUpdateField formField = formFieldMap.get(codeField.getColumnName());
            // 新增仅输出 insertFlag 字段，更新输出 updateFlag 字段及必须存在的主键。
            boolean selected = insertMode
                    ? formField != null && Boolean.TRUE.equals(formField.getInsertFlag())
                    : (formField != null && Boolean.TRUE.equals(formField.getUpdateFlag()))
                    || Boolean.TRUE.equals(codeField.getPrimaryKeyFlag());
            if (!selected) {
                continue;
            }

            // 更新主键和显式必填表单字段均声明为必填，其余字段按可选属性输出。
            boolean required = Boolean.TRUE.equals(codeField.getPrimaryKeyFlag())
                    || formField != null && Boolean.TRUE.equals(formField.getRequiredFlag());
            // 写入集中解析的 TypeScript 类型并合并跨模块类型 import。
            Map<String, Object> fieldVariable = createTypescriptFieldVariable(codeField, codeField.getLabel(), !required,
                    typescriptImports, super.isFile(codeField.getColumnName(), form));
            // 输入产生number，回填保留HTTP字符串，清空为null；必填仍由原校验规则约束。
            if ("BigDecimal".equals(codeField.getJavaType()) && !codeFieldTypeResolver.isJsonDataType(codeField.getDataType())) {
                fieldVariable.put("typescriptType", "number | string | null");
            }
            // 不做Number强转，避免回填时损失小数精度。
            formFields.add(fieldVariable);
        }
        return formFields;
    }

    /**
     * 收集查询页面绑定的 TypeScript 类型变量。
     *
     * 执行流程：遍历查询配置 -> 日期范围生成本地数组与起止参数 -> 其他类型读取字段解析结果 -> 输出可选查询属性。
     *
     * @param form 代码生成配置
     * @param typescriptImports TypeScript type-only import 收集器
     * @return 查询字段模板变量
     */
    private List<Map<String, Object>> collectQueryFields(CodeGeneratorConfigDTO form, Set<String> typescriptImports) {
        // 保存按查询配置顺序输出的页面查询属性变量。
        List<Map<String, Object>> queryFields = new ArrayList<>();
        for (CodeQueryField queryField : form.getQueryFields()) {
            // 日期范围在页面上同时保存范围数组和提交给后端的起止日期参数。
            if (CodeQueryFieldQueryTypeEnum.DATE_RANGE.equalsValue(queryField.getQueryTypeEnum())) {
                // 生成日期选择器本地值数组，供 v-model 双向绑定。
                queryFields.add(createPlainTypescriptFieldVariable(queryField.getFieldName(), queryField.getLabel(), "string[]"));
                // 生成后端查询条件需要的开始日期参数。
                queryFields.add(createPlainTypescriptFieldVariable(queryField.getFieldName() + "Begin",
                        queryField.getLabel() + "开始", resolveLocalDateTypescriptType()));
                // 生成后端查询条件需要的结束日期参数。
                queryFields.add(createPlainTypescriptFieldVariable(queryField.getFieldName() + "End",
                        queryField.getLabel() + "结束", resolveLocalDateTypescriptType()));
                continue;
            }

            // 单日查询字段由统一标量解析器给出日期 JSON 字符串类型。
            if (CodeQueryFieldQueryTypeEnum.DATE.equalsValue(queryField.getQueryTypeEnum())) {
                queryFields.add(createPlainTypescriptFieldVariable(queryField.getFieldName(), queryField.getLabel(),
                        resolveLocalDateTypescriptType()));
                continue;
            }

            // 非日期查询按第一个关联列定位类型；历史残缺配置保持 String 以兼容已有模板回显。
            CodeField codeField = queryField.getColumnNameList().isEmpty() ? null
                    : getCodeFieldByColumnName(queryField.getColumnNameList().get(0), form);
            if (codeField == null) {
                queryFields.add(createPlainTypescriptFieldVariable(queryField.getFieldName(), queryField.getLabel(), "string"));
                continue;
            }
            // 使用集中解析结果输出 JSON 或非 JSON 字段类型，并合并 REFERENCED 类型 import。
            queryFields.add(createTypescriptFieldVariable(codeField, queryField.getLabel(), true, typescriptImports, false));
        }
        return queryFields;
    }

    /**
     * 构造由 CodeField 驱动的 TypeScript 属性变量。
     *
     * 执行流程：调用集中解析器 -> 合并 TypeScript import -> 复制字段元数据 ->
     * 上传字段改用公共文件列表类型，其他字段保留解析结果 -> 写入类型和可选标记 -> 返回变量。
     *
     * @param codeField 当前代码生成字段
     * @param label 属性说明
     * @param optional 是否输出可选属性标记
     * @param typescriptImports TypeScript type-only import 收集器
     * @param uploadField 是否使用文件或图片上传的文件列表协议；查询条件仍使用原始字段类型
     * @return 单个 TypeScript 属性模板变量
     */
    private Map<String, Object> createTypescriptFieldVariable(CodeField codeField, String label, boolean optional,
                                                                Set<String> typescriptImports, boolean uploadField) {
        // 使用唯一类型解析入口获取 JSON 结构、跨模块引用与 TypeScript 声明类型。
        CodeFieldTypeResolution resolution = codeFieldTypeResolver.resolve(codeField);
        // 合并 REFERENCED 对象等类型 import，GENERATED 对象定义在当前 model.ts 内无需额外 import。
        typescriptImports.addAll(resolution.getTypescriptImportList());
        // 复制字段元数据，供模板使用字段名与说明。
        Map<String, Object> fieldVariable = BeanUtil.beanToMap(codeField);
        // Long 属性输出为字符串，同时允许原有数字输入，避免前端模型与后端返回类型不一致。
        String typescriptType = "Long".equals(resolution.getJavaType())
                && "number".equals(resolution.getTypescriptType())
                ? "number | string" : resolution.getTypescriptType();
        // 上传控件接收文件数组，服务端负责与存储标识互转；复用预览组件的公开类型。
        if (uploadField) {
            typescriptType = "UploadPreviewFile[]";
            // 类型导入由集合去重，多个图片或文件字段只生成一条 import。
            typescriptImports.add("import type { UploadPreviewFile } from '/@/components/support/file-upload/file-preview';");
        }
        // 将前后端共用的属性类型交给模型模板。
        fieldVariable.put("typescriptType", typescriptType);
        // 将可选性转换为模板可直接拼接的 TypeScript 标记。
        fieldVariable.put("optionalMarker", optional ? "?" : "");
        // 查询与列表可以覆盖标签，因此以调用方传入的语义说明为准。
        fieldVariable.put("label", label);
        return fieldVariable;
    }

    /**
     * 构造不关联数据库字段的 TypeScript 属性变量。
     *
     * 执行流程：写入字段名、说明、固定类型与可选标记 -> 返回查询页面本地状态变量。
     *
     * @param fieldName TypeScript 属性名
     * @param label 属性说明
     * @param typescriptType 已由调用方或集中标量解析器确定的 TypeScript 类型
     * @return 单个本地查询状态属性模板变量
     */
    private Map<String, Object> createPlainTypescriptFieldVariable(String fieldName, String label, String typescriptType) {
        // 返回日期范围本地状态等非数据库字段所需的最小模板变量。
        return Map.of(
                "fieldName", fieldName,
                "label", label,
                "typescriptType", typescriptType,
                "optionalMarker", "?"
        );
    }

    /**
     * 读取 LocalDate 在 TypeScript 中的统一 JSON 类型。
     *
     * 执行流程：调用集中标量解析器 -> 返回 LocalDate 的 TypeScript 声明类型。
     *
     * @return LocalDate 对应的 TypeScript 类型
     */
    private String resolveLocalDateTypescriptType() {
        // 日期类型映射由共享解析器维护，查询模板不直接硬编码日期跨语言类型规则。
        return codeFieldTypeResolver.resolveScalar(CodeJsonScalarTypeEnum.LOCAL_DATE.getValue()).getTypescriptType();
    }

}
