package com.diluxue.diplus.base.module.support.codegenerator.service.variable.front;

import cn.hutool.core.bean.BeanUtil;
import com.google.common.base.CaseFormat;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeFrontComponentEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeQueryFieldQueryTypeEnum;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeInsertAndUpdateField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeQueryField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeTableField;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.CodeGenerateBaseVariableService;

import java.util.*;

/**
 * @author lzl
 * @date 2026-08-19
 */

public class ListVariableService extends CodeGenerateBaseVariableService {

    @Override
    public boolean isSupport(CodeGeneratorConfigDTO form) {
        return true;
    }

    /**
     * 组装前端列表模板的模块类型和查询、展示字段变量。
     *
     * 执行流程：解析 Java 类名用于前端表单组件 -> 遍历查询字段及列表字段 -> 返回列表模板变量。
     *
     * @param form 代码生成配置
     * @return 前端列表模板变量
     */
    @Override
    public Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form) {
        Map<String, Object> variablesMap = new HashMap<>();


        HashSet<String> frontImportSet = new HashSet<>();
        // 关闭新增和修改时不引用表单，避免列表挂载不存在的编辑入口。
        if (Boolean.TRUE.equals(form.getInsertAndUpdate().getIsSupportInsertAndUpdate())) {
            // 表单组件命名沿用业务类名，只在实际需要新增和编辑时导入。
            frontImportSet.add("import " + CaseFormat.LOWER_CAMEL.to(CaseFormat.UPPER_CAMEL, getJavaClassName(form)) + "Form from './form.vue';");
        }

        // 查询参数
        List<Map<String, Object>> queryVariable = new ArrayList<>();
        List<CodeQueryField> queryFields = form.getQueryFields();

        for (CodeQueryField queryField : queryFields) {
            Map<String, Object> objectMap = BeanUtil.beanToMap(queryField);

            CodeField codeField = getCodeFieldByColumnName(queryField.getColumnNameList().get(0), form);

            if (CodeQueryFieldQueryTypeEnum.ENUM.equalsValue(queryField.getQueryTypeEnum()) && StringUtil.isNotBlank(codeField.getEnumName())) {
                String upperUnderscoreEnum = CaseFormat.UPPER_CAMEL.to(CaseFormat.UPPER_UNDERSCORE, codeField.getEnumName());
                objectMap.put("frontEnumName", upperUnderscoreEnum);
                frontImportSet.add("import EnumSelect from '/@/components/framework/enum-select/index.vue';");
            }

            if (CodeQueryFieldQueryTypeEnum.DICT.equalsValue(queryField.getQueryTypeEnum())) {
                objectMap.put("dict", codeField.getDict());
                frontImportSet.add("import DictSelect from '/@/components/support/dict-select/index.vue';");
            }

            if (CodeQueryFieldQueryTypeEnum.DATE_RANGE.equalsValue(queryField.getQueryTypeEnum())) {
                frontImportSet.add("import { defaultTimeRanges } from '/@/lib/default-time-ranges';");
            }
            queryVariable.add(objectMap);
        }

        // 表格列表
        List<Map<String, Object>> listVariable = new ArrayList<>();
        // 过滤掉不显示的字段
        List<CodeTableField> tableFields = form.getTableFields().stream().filter(CodeTableField::getShowFlag).toList();

        for (CodeTableField tableField : tableFields) {
            Map<String, Object> objectMap = BeanUtil.beanToMap(tableField);
            objectMap.put("fieldName", tableField.getFieldName());

            CodeField codeField = getCodeFieldByColumnName(tableField.getColumnName(), form);
            if (codeField == null) {
                continue;
            }

            // 是否存在枚举
            if (StringUtil.isNotBlank(codeField.getEnumName())) {
                String upperUnderscoreEnum = CaseFormat.UPPER_CAMEL.to(CaseFormat.UPPER_UNDERSCORE, codeField.getEnumName());
                objectMap.put("frontEnumPlugin", "$enumPlugin.getDescByValue('" + upperUnderscoreEnum + "', text)");
            }

            // 是否存在字典
            if (StringUtil.isNotBlank(codeField.getDict())) {
                objectMap.put("dict", codeField.getDict());
                frontImportSet.add("import { DICT_CODE_ENUM } from '/@/constants/support/dict-const.js';");
                frontImportSet.add("import DictLabel from '/@/components/support/dict-label/index.vue';");
            }

            CodeInsertAndUpdateField codeInsertAndUpdateField = form.getInsertAndUpdate().getFieldList().stream().filter(e -> StringUtil.equals(tableField.getColumnName(), e.getColumnName())).findFirst().orElse(null);
            if (codeInsertAndUpdateField == null) {
                continue;
            }

            // 文件和图片列复用公共文件预览，展示服务端返回的文件列表。
            if (CodeFrontComponentEnum.isUpload(codeInsertAndUpdateField.getFrontComponent())) {
                objectMap.put("frontComponent", codeInsertAndUpdateField.getFrontComponent());
                frontImportSet.add("import FilePreview from '/@/components/support/file-preview/index.vue';");
            }

            listVariable.add(objectMap);
        }

        variablesMap.put("queryFields", queryVariable);
        variablesMap.put("listFields", listVariable);
        variablesMap.put("frontImportList", new ArrayList<>(frontImportSet));

        return variablesMap;
    }
}
