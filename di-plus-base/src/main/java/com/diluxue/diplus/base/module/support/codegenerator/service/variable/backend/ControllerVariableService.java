package com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend;

import com.google.common.base.CaseFormat;
import com.diluxue.diplus.base.common.util.EnumUtil;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeDeleteEnum;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeInsertAndUpdateField;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.CodeGenerateBaseVariableService;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Controller 模板变量服务。
 *
 * @author lzl
 * @date 2026-08-19
 */

public class ControllerVariableService extends CodeGenerateBaseVariableService {

    /** 管理端 Controller 在业务模块包下的固定分包后缀。 */
    private static final String ADMIN_CONTROLLER_PACKAGE_SUFFIX = ".controller.admin";

    @Override
    public boolean isSupport(CodeGeneratorConfigDTO form) {
        return true;
    }

    /**
     * 组装 Controller 模板所需的包名和基础变量。
     *
     * 执行流程：读取插入字段 -> 计算 Controller 包名及导入集合 -> 返回 Velocity 变量。
     *
     * @param form 代码生成配置
     * @return Controller 模板变量
     */
    @Override
    public Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form) {
        // 模板变量集中承载 Controller 包名与导入列表，供 Velocity 一次性渲染。
        Map<String, Object> variablesMap = new HashMap<>();

        // 仅保留支持新增的字段，用于沿用现有 Controller 导入计算规则。
        List<CodeInsertAndUpdateField> updateFieldList = form.getInsertAndUpdate().getFieldList().stream().filter(e -> Boolean.TRUE.equals(e.getInsertFlag())).collect(Collectors.toList());

        // Controller 按“业务模块/controller/admin”分包，与同业务模块的 service 包保持同级。
        variablesMap.put("packageName", getFullJavaPackageName(form) + ADMIN_CONTROLLER_PACKAGE_SUFFIX);

        // 复用既有导入计算逻辑，保证移动 Controller 包后仍引用原业务层类型。
        List<String> packageList = getPackageList(updateFieldList, form);
        // 将排序后的导入列表提供给 Controller 模板循环渲染。
        variablesMap.put("importPackageList", packageList);

        return variablesMap;
    }

    /**
     * 根据增删能力计算 Controller 导入包。
     *
     * 执行流程：收集 DTO 与服务导入 -> 按删除类型补充批删或单删参数导入 -> 排序返回。
     *
     * @param fields 支持插入的字段集合
     * @param form 代码生成配置
     * @return 去重并排序后的导入语句
     */
    public List<String> getPackageList(List<CodeInsertAndUpdateField> fields, CodeGeneratorConfigDTO form) {
        HashSet<String> packageSet = new HashSet<>();

        //1、javabean相关的包
        packageSet.addAll(getJavaBeanImportClass(form).stream().filter(e -> !e.contains("Entity;")).collect(Collectors.toList()));

        //2、其他包
        if (form.getDeleteInfo().getIsSupportDelete()) {

            CodeDeleteEnum codeDeleteEnum = EnumUtil.getEnumByValue(form.getDeleteInfo().getDeleteEnum(), CodeDeleteEnum.class);
            if (codeDeleteEnum == CodeDeleteEnum.BATCH || codeDeleteEnum == CodeDeleteEnum.SINGLE_AND_BATCH) {
                //2、批量删除的话，要导入ValidateList
                packageSet.add("import com.diluxue.diplus.base.common.domain.ValidateList;");
            }

            if (codeDeleteEnum == CodeDeleteEnum.SINGLE || codeDeleteEnum == CodeDeleteEnum.SINGLE_AND_BATCH) {
                //3、单个删除的话，要导入 @PathVariable；DeleteMapping 由 Controller 模板统一导入
                packageSet.add("import org.springframework.web.bind.annotation.PathVariable;");
            }
        }

        packageSet.add("import " + getFullJavaPackageName(form) + ".service." + CaseFormat.LOWER_CAMEL.to(CaseFormat.UPPER_CAMEL, getJavaClassName(form)) + "Service;");

        // 排序一下
        ArrayList<String> packageList = new ArrayList<>(packageSet);
        Collections.sort(packageList);
        return packageList;
    }

}
