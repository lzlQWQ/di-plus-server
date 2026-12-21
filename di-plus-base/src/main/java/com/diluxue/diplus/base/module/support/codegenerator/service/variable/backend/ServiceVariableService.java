package com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend;

import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.CodeGenerateBaseVariableService;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @author lzl
 * @date 2026-08-19
 */

public class ServiceVariableService extends CodeGenerateBaseVariableService {

    /**
     * Service 接口始终需要生成，用于承载标准 IService 契约。
     *
     * @param form 代码生成配置
     * @return 是否支持生成
     */
    @Override
    public boolean isSupport(CodeGeneratorConfigDTO form) {
        return true;
    }

    /**
     * 组装 Service 接口模板依赖的包名。
     *
     * 执行流程：收集实体、查询对象和返回对象 -> 按增删配置补充 DTO 及集合类型 ->
     * 排序去重后返回，确保接口在不同能力组合下均可独立编译。
     *
     * @param form 代码生成配置
     * @return 模板导入语句集合
     */
    @Override
    public Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form) {
        Map<String, Object> variablesMap = new HashMap<>();

        variablesMap.put("packageName", getFullJavaPackageName(form) + ".service");
        variablesMap.put("importPackageList", getPackageList(form));

        return variablesMap;
    }

    /**
     * 根据 Service 接口公开方法计算导入集合。
     *
     * 执行流程：加入标准 IService、实体、查询和分页返回类型 -> 增改开启时加入 DTO 类型 ->
     * 删除批量开启时加入集合类型 -> 排序返回稳定结果。
     *
     * @param form 代码生成配置
     * @return 排序后的导入语句
     */
    public List<String> getPackageList(CodeGeneratorConfigDTO form) {
        // 收集并去重接口模板引用的类型，避免相同 import 重复输出。
        Set<String> packageSet = new HashSet<>();
        // 当前业务 Java 包名前缀，用于拼接实体、DTO 和返回对象类型。
        String packageName = getFullJavaPackageName(form);
        // 统一转换为接口文件使用的 UpperCamel 模块名。
        String moduleName = getJavaClassName(form);
        // 将基础配置中的模块名转换为实体类和 DTO 的命名形式。
        String upperCamelName = com.google.common.base.CaseFormat.UPPER_CAMEL.to(com.google.common.base.CaseFormat.UPPER_CAMEL, moduleName);

        packageSet.add("import com.baomidou.mybatisplus.extension.service.IService;");
        packageSet.add("import " + packageName + ".domain.entity." + upperCamelName + "Entity;");
        packageSet.add("import " + packageName + ".domain.dto.query." + upperCamelName + "QueryDTO;");
        packageSet.add("import " + packageName + ".domain.vo." + upperCamelName + "VO;");
        packageSet.add("import com.diluxue.diplus.base.common.domain.PageResult;");
        packageSet.add("import java.util.List;");

        if (form.getInsertAndUpdate() != null && Boolean.TRUE.equals(form.getInsertAndUpdate().getIsSupportInsertAndUpdate())) {
            packageSet.add("import " + packageName + ".domain.dto." + upperCamelName + "AddDTO;");
            packageSet.add("import " + packageName + ".domain.dto." + upperCamelName + "UpdateDTO;");
        }

        // 按字典序输出稳定 import 列表，便于生成结果比较和版本管理。
        return packageSet.stream().sorted().toList();
    }

}
