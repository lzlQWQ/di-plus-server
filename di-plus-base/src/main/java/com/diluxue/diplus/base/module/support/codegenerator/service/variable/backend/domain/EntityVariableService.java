package com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend.domain;

import cn.hutool.core.bean.BeanUtil;
import com.google.common.collect.Lists;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.CodeGenerateBaseVariableService;
import com.diluxue.diplus.base.module.support.codegenerator.service.type.CodeFieldTypeResolution;
import org.apache.commons.collections4.CollectionUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 为实体模板提供字段信息和所需类型导入。
 *
 * @author lzl
 * @date 2026-08-19
 */

public class EntityVariableService extends CodeGenerateBaseVariableService {

    /**
     * 由 {@code BaseEntity} 统一承载、不得在生成实体中重复声明的数据库列。
     */
    private static final Set<String> BASE_ENTITY_COLUMN_NAMES = Set.of(
            "create_by", "create_time", "update_by", "update_time");

    @Override
    public boolean isSupport(CodeGeneratorConfigDTO form) {
        return true;
    }

    /**
     * 组装实体模板的包名和 import。
     *
     * 执行流程：解析包含模块段的实体包名 -> 根据字段类型和主键元数据收集 import -> 返回模板变量。
     *
     * @param form 代码生成配置
     * @return 实体模板变量
     */
    @Override
    public Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form) {
        Map<String, Object> variablesMap = new HashMap<>();


        // 收集实体字段模板变量和编译所需 import，JSON 字段类型只取自集中解析器。
        Set<String> importPackages = new HashSet<>();
        // 保存覆盖了 JSON 类型与 TypeHandler 元数据的字段变量，供实体模板显式映射。
        List<Map<String, Object>> fieldVariables = new ArrayList<>();
        // 标记是否至少存在一个 JSON 字段，决定 @TableName 是否必须启用 autoResultMap。
        boolean hasJsonField = false;

        for (CodeField field : form.getFields()) {
            // 先复制完整字段元数据，使实体模板能够自行识别并排除 BaseEntity 公共属性。
            Map<String, Object> fieldVariable = BeanUtil.beanToMap(field);
            // 公共审计字段仍传给模板表达继承边界，但不解析类型或增加无用 import。
            if (BASE_ENTITY_COLUMN_NAMES.contains(field.getColumnName())) {
                fieldVariables.add(fieldVariable);
                continue;
            }
            // 集中解析当前字段类型并向变量写入 JSON 结构标记与 Java 类型。
            CodeFieldTypeResolution typeResolution = addResolvedJavaTypeVariables(fieldVariable, field, importPackages, form);
            if (typeResolution.isJson()) {
                // 任意 JSON 列均需 MyBatis-Plus 构造显式结果映射，避免查询时跳过 TypeHandler。
                hasJsonField = true;
                // 实体映射能够从 Field 保留全部泛型信息，所有 JSON 字段统一复用 MyBatis-Plus JacksonTypeHandler。
                fieldVariable.put("jsonTypeHandlerName", "JacksonTypeHandler");
                importPackages.add("import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;");
            } else {
                // 非 JSON 字段沿用既有标准库 import 推导，保持历史模板输出稳定。
                importPackages.add(getJavaPackageName(typeResolution.getJavaType()));
            }
            // 将已补齐类型和处理器变量的字段加入模板输出顺序。
            fieldVariables.add(fieldVariable);
        }

        // Lombok 和 MyBatis-Plus 注解为所有实体的固定依赖。
        importPackages.add("import lombok.Data;");
        importPackages.add("import lombok.EqualsAndHashCode;");
        importPackages.add("import lombok.NoArgsConstructor;");
        importPackages.add("import lombok.experimental.SuperBuilder;");
        importPackages.add("import com.baomidou.mybatisplus.annotation.TableName;");
        importPackages.add("import com.diluxue.diplus.base.common.domain.BaseEntity;");

        // JSON 字段同样需要 @TableField，即使表中没有审计时间字段。
        if (hasJsonField) {
            importPackages.add("import com.baomidou.mybatisplus.annotation.TableField;");
        }

        // 主键字段使用 @TableId 跟随全局配置的主键生成策略。
        boolean isExistPrimaryKey = form.getFields().stream()
                .anyMatch(field -> Boolean.TRUE.equals(field.getPrimaryKeyFlag()));
        if (isExistPrimaryKey) {
            importPackages.add("import com.baomidou.mybatisplus.annotation.TableId;");
        }

        variablesMap.put("packageName", getFullJavaPackageName(form) + ".domain.entity");
        variablesMap.put("importPackageList", importPackages.stream().filter(Objects::nonNull).sorted().toList());
        variablesMap.put("fields", fieldVariables);
        variablesMap.put("baseEntityColumnNames", BASE_ENTITY_COLUMN_NAMES);
        variablesMap.put("hasJsonField", hasJsonField);


        return variablesMap;
    }


    /**
     * 按实体字段收集类型导入，主键注解跟随全局策略。
     *
     * 执行流程：字段列表为空时返回空列表；否则收集字段类型、Lombok 与 MyBatis-Plus 注解导入 ->
     * 有主键时添加 TableId 导入 -> 排序后返回导入列表。
     *
     * @param fields 实体字段配置
     * @return 按名称排序的类型导入，字段列表为空时返回空列表
     */
    public List<String> getImportPackageList(List<CodeField> fields) {
        if (CollectionUtils.isEmpty(fields)) {
            return Lists.newArrayList();
        }

        /**
         * 1、LocalDate、LocalDateTime、BigDecimal 类型的包名
         * 2、排序
         */
        List<String> result = fields.stream().map(e -> getJavaPackageName(e.getJavaType())).filter(Objects::nonNull).distinct().collect(Collectors.toList());

        // lombok
        result.add("import lombok.Data;");

        // mybatis plus
        result.add("import com.baomidou.mybatisplus.annotation.TableName;");

        // 自动填充注解
        boolean existCreateAndUpdate = fields.stream().anyMatch(e -> "create_time".equals(e.getColumnName()) || "update_time".equals(e.getColumnName()));
        if (existCreateAndUpdate) {
            result.add("import com.baomidou.mybatisplus.annotation.FieldFill;");
            result.add("import com.baomidou.mybatisplus.annotation.TableField;");
        }

        // 主键字段使用 @TableId 跟随全局配置的主键生成策略。
        boolean isExistPrimaryKey = fields.stream().anyMatch(e -> e.getPrimaryKeyFlag() != null && e.getPrimaryKeyFlag());
        if (isExistPrimaryKey) {
            result.add("import com.baomidou.mybatisplus.annotation.TableId;");
        }

        Collections.sort(result);
        return result;
    }

}
