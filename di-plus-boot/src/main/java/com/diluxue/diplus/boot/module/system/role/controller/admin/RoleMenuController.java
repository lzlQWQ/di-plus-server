package com.diluxue.diplus.boot.module.system.role.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import jakarta.validation.Valid;
import com.diluxue.diplus.boot.constant.AdminSwaggerTagConst;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleMenuUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleMenuTreeVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleMenuService;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import org.springframework.web.bind.annotation.*;

/**
 * 角色的菜单
 *
 * @author lzl
 * @date 2026-08-19
 */
@OperateLog
@RestController
@Tag(name = AdminSwaggerTagConst.System.SYSTEM_ROLE_MENU)
@RequestMapping("/admin/role/menu")
public class RoleMenuController {
    @Resource
    private DataScopeResolver dataScopeResolver;

    @Resource
    private RoleMenuService roleMenuService;

    @RepeatSubmit
    @Operation(summary = "更新角色权限")
    @PutMapping
    @SaCheckPermission(value = "system:role:menu:update", type = "admin")
    /**
     * Controller 端点 update 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param updateDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> update(@Valid @RequestBody RoleMenuUpdateDTO updateDTO) {
        // 系统授权入口只对可信平台工作人员开放。
        dataScopeResolver.requireAdmin();
        // 调用 roleMenuService.updateRoleMenu 更新 当前端点对应的资源
        return ResponseDTO.ok(roleMenuService.updateRoleMenu(updateDTO));
    }

    @Operation(summary = "获取角色关联菜单权限")
    @GetMapping("/{id}")
    /**
     * Controller 端点 queryTree 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = {"system:role:query", "system:role:menu:update"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<RoleMenuTreeVO> queryTree(@PathVariable Long id) {
        // 系统授权入口只对可信平台工作人员开放。
        dataScopeResolver.requireAdmin();
        // 调用 roleMenuService.getRoleSelectedMenu 查询 当前端点对应的资源
        return ResponseDTO.ok(roleMenuService.getRoleSelectedMenu(id));
    }
}
