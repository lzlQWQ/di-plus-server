package com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.CodeGenerateBaseVariableService;
import lombok.extern.slf4j.Slf4j;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从已生成的管理端 Controller 提取菜单和前端共用的权限。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
public class MenuVariableService extends CodeGenerateBaseVariableService {

    /** 匹配本项目 Controller 模板的操作说明、权限注解及紧随其后的方法名。 */
    private static final Pattern ENDPOINT_PERMISSION = Pattern.compile(
            "@Operation\\(summary\\s*=\\s*\"([^\"]+)\"\\)\\s*"
                    + "@(?:Get|Post|Put|Delete)Mapping(?:\\([^\\r\\n]*\\))?\\s*"
                    + "@SaCheckPermission\\(value\\s*=\\s*\"([^\"]+)\"\\s*,\\s*type\\s*=\\s*\"admin\"\\)\\s*"
                    + "public\\s+ResponseDTO<[^\\r\\n]+>\\s+(\\w+)\\(");

    /** 统计模板实际输出的接口数，防止权限注解缺失或模板格式变化后继续输出不完整权限。 */
    private static final Pattern ENDPOINT_METHOD = Pattern.compile("public\\s+ResponseDTO<[^\\r\\n]+>\\s+\\w+\\(");

    /**
     * 判断菜单模板是否生成。
     *
     * 执行流程：菜单为每个生成页面提供入口 -> 始终允许生成。
     *
     * @param form 当前代码生成配置
     * @return 始终为 true
     */
    @Override
    public boolean isSupport(CodeGeneratorConfigDTO form) {
        return true;
    }

    /**
     * 保留菜单模板注册入口，权限由通用生成流程统一注入。
     *
     * 执行流程：返回空的专用变量 -> 由生成服务渲染 Controller 后补入权限。
     *
     * @param form 当前代码生成配置
     * @return 空的专用变量
     */
    @Override
    public Map<String, Object> getInjectVariablesMap(CodeGeneratorConfigDTO form) {
        // 不从配置另行拼接权限，确保 Controller 模板是唯一来源。
        return Map.of();
    }

    /**
     * 按后端真实接口生成权限变量及菜单按钮。
     *
     * 执行流程：逐个读取操作名称、完整权限及方法名 -> 按完整权限去重菜单按钮 ->
     * 接口未完整匹配时记录错误并终止生成；全部匹配时返回菜单和前端共用变量。
     *
     * @param controller 已按当前配置裁剪并渲染的 Controller 源码
     * @return permissions 按方法名索引权限，menuButtonList 按完整权限去重
     * @throws BusinessException Controller 缺少权限注解或不符合当前模板约定时抛出
     */
    public Map<String, Object> resolvePermissions(String controller) {
        // 按后端方法名保留单删、批删各自的权限，允许模板以后分别配置权限。
        Map<String, String> permissions = new LinkedHashMap<>();
        // 同一权限只生成一个菜单按钮，单删与批删共用权限时不会重复授权。
        Map<String, Map<String, String>> buttons = new LinkedHashMap<>();
        // 匹配范围限定为本项目控制器模板，不接受任意 Java 源码作为输入。
        Matcher endpoint = ENDPOINT_PERMISSION.matcher(controller);
        while (endpoint.find()) {
            // 操作说明来自后端注解，用作生成菜单的按钮名称。
            String menuName = endpoint.group(1);
            // 保留后端完整权限，不在 SQL 或前端重新拼接前缀及后缀。
            String permission = endpoint.group(2);
            // 方法名将前端动作绑定到对应的后端接口，而不是绑定到权限后缀。
            String methodName = endpoint.group(3);
            // 收集方法对应的权限并按权限去重按钮；同权限按钮保留首次出现顺序。
            permissions.put(methodName, permission);
            buttons.putIfAbsent(permission, Map.of("menuName", menuName, "permission", permission));
        }
        // 用真实方法数检查提取结果，模板调整后应明确失败而不是生成缺失权限的页面。
        long endpointCount = ENDPOINT_METHOD.matcher(controller).results().count();
        if (endpointCount == 0 || endpointCount != permissions.size()) {
            // 记录当前接口数量，错误信息不包含完整代码或业务数据。
            BusinessException exception = new BusinessException("Controller 模板的接口权限提取不完整，请检查权限注解和模板格式");
            // 模板维护者可据接口数定位缺失的注解或发生变化的声明格式。
            log.error("代码生成 - 提取接口权限失败, endpointCount: {}", endpointCount, exception);
            throw exception;
        }
        // 菜单 SQL 与前端模板消费同一份后端权限，避免两套字符串规则逐步分离。
        return Map.of("permissions", permissions, "menuButtonList", buttons.values());
    }
}
