package com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend.domain;

import cn.hutool.core.bean.BeanUtil;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeTableField;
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

public class VOVariableService extends CodeGenerateBaseVariableService {

    @Override
    public boolean isSupport(CodeGeneratorConfigDTO form) {
        return true;
    }

    /**
     * 组装 VO 模板的包名、字段和 import。
     *
     * 执行流程：筛选列表展示字段 -> 合并字段元数据并构造枚举、文件和 JSON 标识变量 -> 返回 VO 模板变量。
     *
     * @param form 代码生成配置
     * @return VO 模板变量
     */
    @Override
    public Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form) {
        Map<String, Object> variablesMap = new HashMap<>();

        Map<String, CodeField> fieldMap = getFieldMap(form);
        List<CodeTableField> updateFieldList = form.getTableFields().stream().filter(e -> Boolean.TRUE.equals(e.getShowFlag())).collect(Collectors.toList());

        ImmutablePair<List<String>, List<Map<String, Object>>> packageListAndFields = getPackageListAndFields(updateFieldList, form);

        variablesMap.put("packageName", getFullJavaPackageName(form) + ".domain.vo");
        variablesMap.put("importPackageList", packageListAndFields.getLeft());
        variablesMap.put("fields", packageListAndFields.getRight());

        return variablesMap;
    }

    public ImmutablePair<List<String>, List<Map<String, Object>>> getPackageListAndFields(List<CodeTableField> fields, CodeGeneratorConfigDTO form) {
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

        for (CodeTableField field : fields) {
            CodeField codeField = fieldMap.get(field.getColumnName());
            if (codeField == null) {
                continue;
            }

            // CodeField 和 CodeTableField 合并
            Map<String, Object> finalFieldMap = BeanUtil.beanToMap(field);
            finalFieldMap.putAll(BeanUtil.beanToMap(codeField));

            // 使用集中解析结果覆盖 JSON 字段类型并收集对象、集合及跨模块类型 import。
            CodeFieldTypeResolution typeResolution = addResolvedJavaTypeVariables(finalFieldMap, codeField, packageList, form);

            // 判断当前列表字段是否关联文件或图片上传组件
            boolean uploadField = isFile(field.getColumnName(), form);
            if (!uploadField) {
                // 为非上传的 Long 属性及既有标识字段补充字符串 JSON 契约。
                addSerializeAsStringVariable(finalFieldMap, packageList, form.getTableName(),
                        codeField.getFieldName(), typeResolution.getJavaType());
            }

            // 枚举
            if (StringUtil.isNotEmpty(codeField.getEnumName())) {
                packageList.add("import com.diluxue.diplus.base.common.swagger.SchemaEnum;");
                packageList.add("import " + getFullJavaPackageName(form) + ".constant." + codeField.getEnumName() + ";");

                finalFieldMap.put("apiModelProperty", "@SchemaEnum(value = " + codeField.getEnumName() + ".class, desc = \"" + codeField.getLabel() + "\")");
                finalFieldMap.put("isEnum", true);

            } else {
                String apiModelProperty = "@Schema(description = \"" + codeField.getLabel() + "\")";
                finalFieldMap.put("apiModelProperty", apiModelProperty);

                packageList.add("import io.swagger.v3.oas.annotations.media.Schema;");
            }

            // 文件上传字段按持久化 Java 类型选择对应的文件主键或文件存储键序列化器
            if (uploadField) {
                // 添加 Jackson 序列化注解包导入
                packageList.add("import com.fasterxml.jackson.databind.annotation.JsonSerialize;");
                if ("Long".equals(typeResolution.getJavaType())) {
                    // Long 类型上传字段按文件主键序列化为文件展示列表
                    finalFieldMap.put("file", "\n    @JsonSerialize(using = FileIdVoSerializer.class)");
                    // 添加文件主键序列化器包导入
                    packageList.add("import com.diluxue.diplus.base.common.json.serializer.FileIdVoSerializer;");
                } else {
                    // 字符串类型上传字段按文件存储键序列化为文件展示列表
                    finalFieldMap.put("file", "\n    @JsonSerialize(using = FileKeyVoSerializer.class)");
                    // 添加文件存储键序列化器包导入
                    packageList.add("import com.diluxue.diplus.base.common.json.serializer.FileKeyVoSerializer;");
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
