package com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend;

import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.CodeGenerateBaseVariableService;

import java.util.List;
import java.util.Map;

/**
 * @author lzl
 * @date 2026-08-19
 */

public class DaoVariableService extends CodeGenerateBaseVariableService {

    @Override
    public boolean isSupport(CodeGeneratorConfigDTO form) {
        return true;
    }

    /**
     * 组装 DAO 模板所需的包名和 import。
     *
     * 执行流程：解析包含模块段的业务包名 -> 生成 DAO 包声明 -> 收集实体 import。
     *
     * @param form 代码生成配置
     * @return DAO 模板变量
     */
    @Override
    public Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form) {
        // 解析 DAO 所在业务包名，供模板生成稳定的 dao 包声明。
        String packageName = getFullJavaPackageName(form);
        // 收集 DAO 唯一需要的实体 import，避免旧分页 SQL 类型残留。
        List<String> packageList = getPackageList(form);
        // 使用不可变模板变量映射，防止后续渲染过程意外改写 DAO 基础信息。
        return Map.of(
                "packageName", packageName + ".dao",
                "importPackageList", packageList
        );
    }

    /**
     * 获取 DAO 模板所需的实体 import。
     *
     * 执行流程：读取通用 JavaBean import 集合 -> 仅保留实体类型 -> 返回不可变列表供 DAO 模板继承 BaseMapper。
     *
     * @param form 完整代码生成配置
     * @return 仅包含当前实体类型的 import 集合
     */
    public List<String> getPackageList(CodeGeneratorConfigDTO form) {
        // 从通用 JavaBean import 中筛选实体，DAO 仅继承 BaseMapper。
        return getJavaBeanImportClass(form).stream()
                .filter(importClass -> importClass.contains("Entity;"))
                .toList();
    }

}
