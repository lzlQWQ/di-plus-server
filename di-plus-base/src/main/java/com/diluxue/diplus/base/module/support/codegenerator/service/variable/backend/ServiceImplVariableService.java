package com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend;

import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeDeleteEnum;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeDelete;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeInsertAndUpdate;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.CodeGenerateBaseVariableService;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 代码生成器 ServiceImpl 模板变量服务。
 *
 * @author Codex
 * @since 2026-08-31
 */
public class ServiceImplVariableService extends CodeGenerateBaseVariableService {

    /**
     * ServiceImpl 与标准 Service 接口始终成对生成。
     *
     * @param form 代码生成配置
     * @return 是否支持生成
     */
    @Override
    public boolean isSupport(CodeGeneratorConfigDTO form) {
        return true;
    }

    /**
     * 组装 ServiceImpl 模板所需的包名。
     *
     * 执行流程：收集实体、DTO、查询、VO 与 DAO 类型 -> 加入分页和 MyBatis-Plus 基类依赖 ->
     * 按删除能力补充集合工具 -> 返回稳定排序的导入集合。
     *
     * @param form 代码生成配置
     * @return 模板导入语句集合
     */
    @Override
    public Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form) {
        // 收集并去重 ServiceImpl 模板所需的全部 import 语句。
        Set<String> packageSet = new HashSet<>();
        // 当前业务 Java 包名，作为实体、DAO 和 Service 的共同包名前缀。
        String packageName = getFullJavaPackageName(form);
        // 统一转换为实体、DAO 和 Service 文件使用的 UpperCamel 模块名。
        String moduleName = com.google.common.base.CaseFormat.UPPER_CAMEL.to(
                com.google.common.base.CaseFormat.UPPER_CAMEL, getJavaClassName(form));

        packageSet.add("import " + packageName + ".domain.entity." + moduleName + "Entity;");
        packageSet.add("import " + packageName + ".domain.dto." + moduleName + "AddDTO;");
        packageSet.add("import " + packageName + ".domain.dto." + moduleName + "UpdateDTO;");
        packageSet.add("import " + packageName + ".domain.dto.query." + moduleName + "QueryDTO;");
        packageSet.add("import " + packageName + ".domain.vo." + moduleName + "VO;");
        packageSet.add("import " + packageName + ".dao." + moduleName + "Dao;");
        packageSet.add("import " + packageName + ".service." + moduleName + "Service;");
        packageSet.add("import com.baomidou.mybatisplus.extension.plugins.pagination.Page;");
        packageSet.add("import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;");
        packageSet.add("import com.diluxue.diplus.base.common.domain.PageResult;");
        packageSet.add("import com.diluxue.diplus.base.common.util.BeanUtil;");
        packageSet.add("import com.diluxue.diplus.base.common.util.PageUtil;");
        packageSet.add("import java.util.List;");
        packageSet.add("import org.springframework.stereotype.Service;");

        // 根据配置判断是否需要保留新增、更新 DTO 导入；分页结果复制始终需要 Bean 转换工具。
        CodeInsertAndUpdate insertAndUpdate = form.getInsertAndUpdate();
        if (insertAndUpdate == null || !Boolean.TRUE.equals(insertAndUpdate.getIsSupportInsertAndUpdate())) {
            packageSet.remove("import " + packageName + ".domain.dto." + moduleName + "AddDTO;");
            packageSet.remove("import " + packageName + ".domain.dto." + moduleName + "UpdateDTO;");
        }

        // 根据删除配置决定是否需要集合判空工具和批量删除参数类型。
        CodeDelete deleteInfo = form.getDeleteInfo();
        if (deleteInfo != null && Boolean.TRUE.equals(deleteInfo.getIsSupportDelete())) {
            packageSet.add("import org.apache.commons.collections4.CollectionUtils;");
            if (CodeDeleteEnum.BATCH.getValue().toString().equals(deleteInfo.getDeleteEnum())
                    || CodeDeleteEnum.SINGLE_AND_BATCH.getValue().toString().equals(deleteInfo.getDeleteEnum())) {
                packageSet.add("import java.util.List;");
            }
        }

        // 返回实现类包名与稳定排序后的导入集合，供 ServiceImpl 模板渲染。
        return Map.of("packageName", packageName + ".service.impl", "importPackageList", packageSet.stream().sorted().toList());
    }
}
