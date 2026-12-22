package com.diluxue.diplus.boot.module.system.role.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import jakarta.validation.Valid;
import com.diluxue.diplus.boot.constant.AdminSwaggerTagConst;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleAddDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleService;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 角色
 *
 * @author lzl
 * @date 2026-08-19
 */
@RestController
@Tag(name = AdminSwaggerTagConst.System.SYSTEM_ROLE)
@RequestMapping("/admin/role")
public class RoleController {
    @Resource
    private DataScopeResolver dataScopeResolver;

    @Resource
    private RoleService roleService;

    @Operation(summary = "添加角色")
    @PostMapping
    @SaCheckPermission(value = "system:role:add", type = "admin")
    /**
     * Controller 端点 create 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param roleAddDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> create(@Valid @RequestBody RoleAddDTO roleAddDTO) {
        // 系统授权入口只对可信平台工作人员开放。
        dataScopeResolver.requireAdmin();
        // 调用 roleService.addRole 创建或提交 当前端点对应的资源
        return ResponseDTO.ok(roleService.addRole(roleAddDTO));
    }

    @RepeatSubmit
    @OperateLog
    @Operation(summary = "删除角色")
    @DeleteMapping("/{id}")
    @SaCheckPermission(value = "system:role:delete", type = "admin")
    /**
     * Controller 端点 delete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> delete(@PathVariable Long id) {
        // 系统授权入口只对可信平台工作人员开放。
        dataScopeResolver.requireAdmin();
        // 调用 roleService.deleteRole 删除 当前端点对应的资源
        return ResponseDTO.ok(roleService.deleteRole(id));
    }

    @Operation(summary = "更新角色")
    @PutMapping
    @SaCheckPermission(value = "system:role:update", type = "admin")
    /**
     * Controller 端点 update 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param roleUpdateDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> update(@Valid @RequestBody RoleUpdateDTO roleUpdateDTO) {
        // 系统授权入口只对可信平台工作人员开放。
        dataScopeResolver.requireAdmin();
        // 调用 roleService.updateRole 更新 当前端点对应的资源
        return ResponseDTO.ok(roleService.updateRole(roleUpdateDTO));
    }

    @Operation(summary = "获取角色数据")
    @GetMapping("/{id}")
    /**
     * Controller 端点 queryDetail 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = {"system:role:query", "system:role:update"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<RoleVO> queryDetail(@PathVariable Long id) {
        // 系统授权入口只对可信平台工作人员开放。
        dataScopeResolver.requireAdmin();
        // 调用 roleService.getRoleById 查询 当前端点对应的资源
        return ResponseDTO.ok(roleService.getRoleById(id));
    }

    @Operation(summary = "获取所有角色")
    @GetMapping("/list")
    /**
     * Controller 端点 queryList 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    @SaCheckPermission(value = {"system:role:query", "system:role:add", "system:role:update", "system:role:delete", "system:role:menu:update", "system:role:dataScope:update", "system:role:field:update", "system:role:user:add", "system:role:user:delete", "system:role:user:batch:delete", "system:user:add", "system:user:update"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<List<RoleVO>> queryList() {
        // 系统授权入口只对可信平台工作人员开放。
        dataScopeResolver.requireAdmin();
        // 调用 roleService.getAllRole 查询 当前端点对应的资源
        return ResponseDTO.ok(roleService.getAllRole());
    }

}
