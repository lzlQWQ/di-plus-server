package com.diluxue.diplus.boot.module.system.role.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleFieldPermissionUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleFieldPermissionVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleFieldPermissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 角色字段权限管理端控制器，提供角色字段权限目录查询与按项变更保存接口。
 *
 * @author lzl
 * @since 2026/12/21
 */
@OperateLog
@RestController
@Tag(name = RoleFieldPermissionController.SWAGGER_TAG)
@RequestMapping("/admin/role/field-permissions")
public class RoleFieldPermissionController {

    /**
     * 接口文档与操作审计模块名称。
     */
    static final String SWAGGER_TAG = "系统-角色-字段权限";

    @Resource
    private DataScopeResolver dataScopeResolver;

    @Resource
    private RoleFieldPermissionService roleFieldPermissionService;

    /**
     * 查询指定角色的字段权限目录与本角色勾选状态。
     *
     * <p>执行流程：步骤一 -> 核实操作者为平台管理员 -> 步骤二 -> 调用角色字段权限服务组装目录与勾选值 ->
     * 步骤三 -> 返回统一成功响应。</p>
     *
     * @param roleId 目标角色主键标识
     * @return 角色字段权限配置响应
     */
    @Operation(summary = "查询角色字段权限配置")
    @GetMapping
    @SaCheckPermission(value = {"system:role:query", "system:role:field:update"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<RoleFieldPermissionVO> queryDetail(@RequestParam("roleId") @NotNull(message = "角色ID不能为空") Long roleId) {
        // 核实当前请求操作者为启用且未删除的平台管理员
        dataScopeResolver.requireAdmin();
        // 查询角色字段目录与本角色勾选状态并封装统一响应
        return ResponseDTO.ok(roleFieldPermissionService.query(roleId));
    }

    /**
     * 按项保存指定角色的字段权限变更，并返回保存后从数据库重读的最新配置。
     *
     * <p>执行流程：步骤一 -> 通过防重切面拦截同路径在途连点并校验参数 ->
     * 步骤二 -> 核实操作者为平台管理员 -> 步骤三 -> 调用服务执行锁后保存并返回最新配置响应。</p>
     *
     * @param body 角色标识与字段权限变更项请求体
     * @return 保存后的最新角色字段权限配置响应
     */
    @RepeatSubmit
    @Operation(summary = "保存角色字段权限变更")
    @PutMapping
    @SaCheckPermission(value = "system:role:field:update", type = "admin")
    public ResponseDTO<RoleFieldPermissionVO> update(@Valid @RequestBody RoleFieldPermissionUpdateDTO body) {
        // 核实当前请求操作者为启用且未删除的平台管理员
        dataScopeResolver.requireAdmin();
        // 保存角色字段权限变更并返回保存后重读的最新配置
        return ResponseDTO.ok(roleFieldPermissionService.update(body));
    }
}
