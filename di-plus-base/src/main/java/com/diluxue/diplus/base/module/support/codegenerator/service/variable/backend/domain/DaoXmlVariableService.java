package com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend.domain;

import com.google.common.base.CaseFormat;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.CodeGenerateBaseVariableService;

import java.util.Map;

/**
 * 代码生成器 DAO XML 模板变量服务。
 *
 * @author Codex
 * @since 2026-08-31
 */
public class DaoXmlVariableService extends CodeGenerateBaseVariableService {

    /**
     * DAO XML 模板仅保留 Mapper namespace，供后续确需复杂 SQL 时扩展。
     *
     * @param form 代码生成配置
     * @return 是否支持生成
     */
    @Override
    public boolean isSupport(CodeGeneratorConfigDTO form) {
        return true;
    }

    /**
     * 组装 DAO XML 模板 namespace 变量。
     *
     * 执行流程：解析 Java 类名 -> 拼接完整 DAO 类名 -> 返回 XML namespace 变量。
     *
     * @param form 代码生成配置
     * @return XML 模板变量
     */
    @Override
    public Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form) {
        // DAO namespace 必须使用完整业务包名与 Java 类名，才能与生成的 DAO 文件保持一致。
        // DAO 类名统一转换为 UpperCamel，避免用户输入 goods 时生成不符合 Java 命名约定的 namespace。
        String daoClassName = CaseFormat.LOWER_CAMEL.to(CaseFormat.UPPER_CAMEL, getJavaClassName(form));
        return Map.of("daoClassName", getFullJavaPackageName(form) + ".dao." + daoClassName + "Dao");
    }
}
