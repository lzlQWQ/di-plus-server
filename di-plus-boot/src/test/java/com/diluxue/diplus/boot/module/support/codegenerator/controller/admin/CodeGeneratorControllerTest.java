package com.diluxue.diplus.boot.module.support.codegenerator.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 代码生成器仅供获授权的管理员使用，配置保存和只读预览采用不同的并发策略。
 *
 * @author Codex
 * @since 2026/12/29
 */
class CodeGeneratorControllerTest {

    /**
     * 逐一检查全部管理端入口，防止只读预览切换标签时误触防重。
     *
     * 执行流程：读取映射方法 -> 核对入口清单及登录类型、权限 -> 仅要求配置写入防重，其他只读入口保持并发可用。
     */
    @Test
    void guardsManagementActionsAndLocksOnlyConfigWrites() {
        // 只核对本控制器声明的端点，不包含继承的公共方法。
        Set<Method> actions = Stream.of(CodeGeneratorController.class.getDeclaredMethods())
                .filter(method -> AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class))
                .collect(Collectors.toSet());
        // 新增映射时必须同步检查用途，不能静默增加未覆盖的读写入口。
        assertEquals(6, actions.size());
        assertEquals(Set.of("queryColumns", "queryPage", "queryConfig", "updateConfig", "preview", "download"),
                actions.stream().map(Method::getName).collect(Collectors.toSet()));
        // 每个映射独立检查，避免遗漏下载等非 JSON 响应。
        for (Method action : actions) {
            // 读写均使用既有管理权限，预览和下载不能例外。
            SaCheckPermission permission = action.getAnnotation(SaCheckPermission.class);
            assertNotNull(permission, action.getName());
            assertEquals("admin", permission.type());
            assertArrayEquals(new String[]{"support:codeGenerator:manage"}, permission.value());
            // 预览虽然使用 POST，但不写入配置，仍应能连续切换文件。
            assertEquals(action.getName().equals("updateConfig"), action.isAnnotationPresent(RepeatSubmit.class));
        }
    }
}
