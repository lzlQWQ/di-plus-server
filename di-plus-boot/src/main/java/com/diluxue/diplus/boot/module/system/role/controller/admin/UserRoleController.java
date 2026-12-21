package com.diluxue.diplus.boot.module.system.role.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import jakarta.validation.Valid;
import com.diluxue.diplus.boot.constant.AdminSwaggerTagConst;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.query.UserRoleQueryDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.UserRoleUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.UserRoleRemoveDTO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleSelectedVO;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 角色的员工
 *
 * @author lzl
 * @date 2026-08-19
 */
@RestController
@Tag(name = AdminSwaggerTagConst.System.SYSTEM_ROLE_USER)
@RequestMapping("/admin/role/user")
public class UserRoleController {
    @Resource
    private DataScopeResolver dataScopeResolver;

    @Resource
    private UserRoleService userRoleService;

    @Operation(summary = "查询某个角色下的员工列表 ")
    @GetMapping("/page")
    /**
     * Controller 端点 queryPage 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param userRoleQueryDTO 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = {"system:role:query", "system:role:user:add", "system:role:user:delete", "system:role:user:batch:delete"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<PageResult<UserVO>> queryPage(@Valid @ModelAttribute UserRoleQueryDTO userRoleQueryDTO) {
        // 系统授权入口只对可信平台工作人员开放。
        dataScopeResolver.requireAdmin();
        // 调用 userRoleService.queryPage 查询 当前端点对应的资源
        return ResponseDTO.ok(userRoleService.queryPage(userRoleQueryDTO));
    }

    @Operation(summary = "获取某个角色下的所有员工列表(无分页) ")
    @GetMapping("/list/{id}")
    /**
     * Controller 端点 queryList 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = {"system:role:query", "system:role:user:add", "system:role:user:delete", "system:role:user:batch:delete"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<List<UserVO>> queryList(@PathVariable Long id) {
        // 系统授权入口只对可信平台工作人员开放。
        dataScopeResolver.requireAdmin();
        // 将当前处理数据封装为统一响应；调用 userRoleService.getAllUserByRoleId 查询 当前端点对应的资源
        return ResponseDTO.ok(userRoleService.getAllUserByRoleId(id));
    }

    @Operation(summary = "从角色成员列表中移除员工")
    @DeleteMapping
    @SaCheckPermission(value = "system:role:user:delete", type = "admin")
    /**
     * Controller 端点 delete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param removeForm 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> delete(@Valid @RequestBody UserRoleRemoveDTO removeForm) {
        // 系统授权入口只对可信平台工作人员开放。
        dataScopeResolver.requireAdmin();
        // 调用 userRoleService.removeUserRole 删除 当前端点对应的资源
        return ResponseDTO.ok(userRoleService.removeUserRole(removeForm.getUserId(), removeForm.getRoleId()));
    }

    @Operation(summary = "从角色成员列表中批量移除员工")
    @DeleteMapping("/batch")
    @SaCheckPermission(value = "system:role:user:batch:delete", type = "admin")
    /**
     * Controller 端点 batchDelete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param updateDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> batchDelete(@Valid @RequestBody UserRoleUpdateDTO updateDTO) {
        // 系统授权入口只对可信平台工作人员开放。
        dataScopeResolver.requireAdmin();
        // 调用 userRoleService.batchRemoveUserRole 处理 当前端点对应的资源
        return ResponseDTO.ok(userRoleService.batchRemoveUserRole(updateDTO));
    }

    @Operation(summary = "角色成员列表中批量添加员工")
    @PostMapping("/batch")
    @SaCheckPermission(value = "system:role:user:add", type = "admin")
    /**
     * Controller 端点 create 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param addDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> create(@Valid @RequestBody UserRoleUpdateDTO addDTO) {
        // 系统授权入口只对可信平台工作人员开放。
        dataScopeResolver.requireAdmin();
        // 调用 userRoleService.batchAddUserRole 处理 当前端点对应的资源
        return ResponseDTO.ok(userRoleService.batchAddUserRole(addDTO));
    }

    @Operation(summary = "获取员工所有选中的角色和所有角色")
    @GetMapping("/roles/{id}")
    /**
     * Controller 端点 querySelection 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = {"system:role:query", "system:user:add", "system:user:update"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<List<RoleSelectedVO>> querySelection(@PathVariable Long id) {
        // 系统授权入口只对可信平台工作人员开放。
        dataScopeResolver.requireAdmin();
        // 将当前处理数据封装为统一响应；调用 userRoleService.getRoleInfoListByUserId 查询 当前端点对应的资源
        return ResponseDTO.ok(userRoleService.getRoleInfoListByUserId(id));
    }
}
