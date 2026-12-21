package com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend.domain;

import cn.hutool.core.bean.BeanUtil;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeFrontComponentEnum;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeInsertAndUpdate;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeInsertAndUpdateField;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.CodeGenerateBaseVariableService;
import com.diluxue.diplus.base.module.support.codegenerator.service.type.CodeFieldTypeResolution;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.tuple.ImmutablePair;

import java.util.*;
import java.util.stream.Collectors;

/**
 * @author lzl
 * @date 2026-08-19
 */

public class UpdateDTOVariableService extends CodeGenerateBaseVariableService {


    @Override
    public boolean isSupport(CodeGeneratorConfigDTO form) {
        CodeInsertAndUpdate insertAndUpdate = form.getInsertAndUpdate();
        return insertAndUpdate != null && insertAndUpdate.getIsSupportInsertAndUpdate() != null && insertAndUpdate.getIsSupportInsertAndUpdate();
    }

    /**
     * 组装更新 DTO 模板的包名、字段和 import。
     *
     * 执行流程：筛选更新字段并补入主键 -> 合并字段元数据和校验变量 -> 返回更新 DTO 模板变量。
     *
     * @param form 代码生成配置
     * @return 更新 DTO 模板变量
     */
    @Override
    public Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form) {
        Map<String, Object> variablesMap = new HashMap<>();

        Map<String, CodeField> fieldMap = getFieldMap(form);
        List<CodeInsertAndUpdateField> updateFieldList = form.getInsertAndUpdate().getFieldList().stream().filter(e -> {
                    boolean isUpdate = Boolean.TRUE.equals(e.getUpdateFlag());
                    CodeField codeField = fieldMap.get(e.getColumnName());
                    if (codeField == null) {
                        return false;
                    }

                    if (Boolean.TRUE.equals(codeField.getPrimaryKeyFlag())) {
                        e.setRequiredFlag(true);
                    }

                    return isUpdate || Boolean.TRUE.equals(codeField.getPrimaryKeyFlag());
                }

        ).collect(Collectors.toList());

        // 更新 DTO 必须携带主键，避免仅配置业务字段时无法定位待更新记录
        CodeField primaryKeyField = form.getFields().stream()
                .filter(e -> Boolean.TRUE.equals(e.getPrimaryKeyFlag()))
                .findFirst()
                .orElse(null);
        // 检查筛选结果是否已经包含主键，避免重复输出 ID 属性
        boolean primaryKeyIncluded = primaryKeyField != null && updateFieldList.stream()
                .anyMatch(e -> StringUtil.equals(e.getColumnName(), primaryKeyField.getColumnName()));
        if (primaryKeyField != null && !primaryKeyIncluded) {
            // 构造仅用于更新定位的主键字段，不改变用户配置的插入字段标识
            CodeInsertAndUpdateField primaryKeyUpdateField = new CodeInsertAndUpdateField();
            primaryKeyUpdateField.setColumnName(primaryKeyField.getColumnName());
            primaryKeyUpdateField.setRequiredFlag(true);
            primaryKeyUpdateField.setInsertFlag(false);
            primaryKeyUpdateField.setUpdateFlag(true);
            updateFieldList.add(primaryKeyUpdateField);
        }

        ImmutablePair<List<String>, List<Map<String, Object>>> packageListAndFields = getPackageListAndFields(updateFieldList, form);

        variablesMap.put("packageName", getFullJavaPackageName(form) + ".domain.dto");
        variablesMap.put("importPackageList", packageListAndFields.getLeft());
        variablesMap.put("fields", packageListAndFields.getRight());

        return variablesMap;
    }

    public ImmutablePair<List<String>, List<Map<String, Object>>> getPackageListAndFields(List<CodeInsertAndUpdateField> fields, CodeGeneratorConfigDTO form) {
        if (CollectionUtils.isEmpty(fields)) {
            return ImmutablePair.of(new ArrayList<>(), new ArrayList<>());
        }

        Map<String, CodeField> fieldMap = getFieldMap(form);
        HashSet<String> packageList = new HashSet<>();


        /**
         * 1、LocalDate、LocalDateTime、BigDecimal 类型的包名
         * 2、排序
         */

        List<Map<String, Object>> finalFieldList = new ArrayList<>();

        for (CodeInsertAndUpdateField field : fields) {
            CodeField codeField = fieldMap.get(field.getColumnName());
            if (codeField == null) {
                continue;
            }

            // CodeField 和 InsertAndUpdateField 合并
            Map<String, Object> finalFieldMap = BeanUtil.beanToMap(field);
            finalFieldMap.putAll(BeanUtil.beanToMap(codeField));

            // 使用集中解析结果覆盖 JSON 字段类型并收集对象、集合及跨模块类型 import。
            CodeFieldTypeResolution typeResolution = addResolvedJavaTypeVariables(finalFieldMap, codeField, packageList, form);

            // 判断当前字段是否为文件或图片上传控件，上传控件使用专用文件列表反序列化而非标量字符串 ID 契约
            boolean uploadField = CodeFrontComponentEnum.isUpload(field.getFrontComponent());
            if (!uploadField) {
                // 为非上传的 Long 属性及既有标识字段补充字符串 JSON 契约。
                addSerializeAsStringVariable(finalFieldMap, packageList, form.getTableName(),
                        codeField.getFieldName(), typeResolution.getJavaType());
            }

            // 枚举
            if (StringUtil.isNotEmpty(codeField.getEnumName())) {
                packageList.add("import com.diluxue.diplus.base.common.swagger.SchemaEnum;");
                packageList.add("import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;");
                packageList.add("import " + getFullJavaPackageName(form) + ".constant." + codeField.getEnumName() + ";");

                //enum check
                String checkEnumPrefix = "@CheckEnum(value = " + codeField.getEnumName() + ".class, message = \"" + codeField.getLabel() + " 错误\"";
                String checkEnum = checkEnumPrefix + (field.getRequiredFlag() ? ", required = true)" : ")");

                finalFieldMap.put("apiModelProperty", "@SchemaEnum(value = " + codeField.getEnumName() + ".class, desc = \"" + codeField.getLabel() + "\")");
                finalFieldMap.put("checkEnum", checkEnum);
                finalFieldMap.put("isEnum", true);

            } else {
                String prefix = "@Schema(description = \"" + codeField.getLabel() + "\"";
                String apiModelProperty = prefix + (field.getRequiredFlag() ? ", requiredMode = Schema.RequiredMode.REQUIRED)" : ")");
                finalFieldMap.put("apiModelProperty", apiModelProperty);

                packageList.add("import io.swagger.v3.oas.annotations.media.Schema;");

                if (Boolean.TRUE.equals(field.getRequiredFlag())) {
                    String notEmptyPrefix = "String".equals(codeField.getJavaType()) ? "@NotBlank" : "@NotNull";
                    finalFieldMap.put("notEmpty", "\n    " + notEmptyPrefix + "(message = \"" + codeField.getLabel() + " 不能为空\")");
                    packageList.add("String".equals(codeField.getJavaType()) ? "import jakarta.validation.constraints.NotBlank;" : "import jakarta.validation.constraints.NotNull;");
                }

                // 普通字符串字段按数据库列长度生成 jakarta @Size 校验，与前端 maxlength 和 rules max 保持一致。
                Integer effectiveMaxLength = resolveEffectiveMaxLength(codeField);
                if (effectiveMaxLength != null) {
                    finalFieldMap.put("lengthLimit", "\n    @Size(max = " + effectiveMaxLength + ", message = \"" + codeField.getLabel() + "最多" + effectiveMaxLength + "字符\")");
                    packageList.add("import jakarta.validation.constraints.Size;");
                }
            }


            //字典
            if (StringUtil.isNotEmpty(codeField.getDict())) {
                finalFieldMap.put("dict", "\n    @JsonDeserialize(using = DictDataDeserializer.class)");
                packageList.add("import com.fasterxml.jackson.databind.annotation.JsonDeserialize;");
                packageList.add("import com.diluxue.diplus.base.common.json.deserializer.DictDataDeserializer;");
            }

            // 文件和图片上传字段按持久化 Java 类型选择对应的文件主键或文件存储键反序列化器。
            if (uploadField) {
                // 添加 Jackson 反序列化注解包导入
                packageList.add("import com.fasterxml.jackson.databind.annotation.JsonDeserialize;");
                if ("Long".equals(typeResolution.getJavaType())) {
                    // Long 类型上传字段将前端文件列表反序列化为单文件主键 file.id
                    finalFieldMap.put("file", "\n    @JsonDeserialize(using = FileIdVoDeserializer.class)");
                    // 添加文件主键反序列化器包导入
                    packageList.add("import com.diluxue.diplus.base.common.json.deserializer.FileIdVoDeserializer;");
                } else {
                    // 字符串类型上传字段将前端文件列表反序列化为逗号分隔的 file_key
                    finalFieldMap.put("file", "\n    @JsonDeserialize(using = FileKeyVoDeserializer.class)");
                    // 添加文件存储键反序列化器包导入
                    packageList.add("import com.diluxue.diplus.base.common.json.deserializer.FileKeyVoDeserializer;");
                }
            }

            // 非 JSON 字段沿用历史标准库 import 推导；JSON 字段 import 已由集中解析器提供。
            if (!typeResolution.isJson()) {
                packageList.add(getJavaPackageName(typeResolution.getJavaType()));
            }
            finalFieldList.add(finalFieldMap);
        }


        // lombok
        packageList.add("import lombok.Data;");

        List<String> packageNameList = packageList.stream().filter(Objects::nonNull).collect(Collectors.toList());
        Collections.sort(packageNameList);
        return ImmutablePair.of(packageNameList, finalFieldList);
    }

}
