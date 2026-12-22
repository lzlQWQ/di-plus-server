package com.diluxue.diplus.boot.module.system.role.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.constant.AdminSwaggerTagConst;
import com.diluxue.diplus.boot.module.system.role.domain.dto.UserRoleRemoveDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.UserRoleUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.dto.query.UserRoleQueryDTO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleSelectedVO;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色成员关系管理控制器。
 *
 * @author lzl
 * @date 2026-08-19
 */
@RestController
@OperateLog
@Tag(name = AdminSwaggerTagConst.System.SYSTEM_ROLE_USER)
@RequestMapping("/admin/role/user")
public class UserRoleController {

    @Resource
    private UserRoleService userRoleService;

    /**
     * 按角色标识与关键字分页查询当前范围内可见的角色成员列表。
     *
     * 执行流程：步骤一 -> 校验分页筛选参数 -> 步骤二 -> 调用角色成员服务按范围查询 -> 步骤三 -> 封装统一响应返回。
     *
     * @param userRoleQueryDTO 角色成员查询筛选条件
     * @return 成员分页响应结果
     */
    @Operation(summary = "查询某个角色下的员工列表 ")
    @GetMapping("/page")
    @SaCheckPermission(value = {"system:role:query", "system:role:user:add", "system:role:user:delete", "system:role:user:batch:delete"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<PageResult<UserVO>> queryPage(@Valid @ModelAttribute UserRoleQueryDTO userRoleQueryDTO) {
        // 委托角色成员服务解析员工数据范围并返回分页结果
        return ResponseDTO.ok(userRoleService.queryPage(userRoleQueryDTO));
    }

    /**
     * 查询指定角色下当前范围内可见的全部成员列表。
     *
     * 执行流程：步骤一 -> 接收角色主键 -> 步骤二 -> 调用角色成员服务按范围查询 -> 步骤三 -> 封装统一响应返回。
     *
     * @param id 目标角色主键标识
     * @return 范围内成员列表响应
     */
    @Operation(summary = "获取某个角色下的所有员工列表(无分页) ")
    @GetMapping("/list/{id}")
    @SaCheckPermission(value = {"system:role:query", "system:role:user:add", "system:role:user:delete", "system:role:user:batch:delete"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<List<UserVO>> queryList(@PathVariable Long id) {
        // 委托角色成员服务按员工数据范围返回可见成员列表
        return ResponseDTO.ok(userRoleService.getAllUserByRoleId(id));
    }

    /**
     * 从角色成员列表中移除单个范围内员工，配置防重复提交并由统一审计记录前后差异。
     *
     * 执行流程：步骤一 -> 校验请求体参数 -> 步骤二 -> 调用角色成员服务执行事务性移除 -> 步骤三 -> 封装统一响应返回。
     *
     * @param removeForm 待移除的角色与员工标识
     * @return 统一响应结果
     */
    @Operation(summary = "从角色成员列表中移除员工")
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "system:role:user:delete", type = "admin")
    public ResponseDTO<String> delete(@Valid @RequestBody UserRoleRemoveDTO removeForm) {
        // 委托角色成员服务按锁顺序执行单条移除与提交后权限刷新
        return ResponseDTO.ok(userRoleService.removeUserRole(removeForm.getUserId(), removeForm.getRoleId()));
    }

    /**
     * 从角色成员列表中批量移除范围内员工，配置防重复提交并由统一审计记录前后差异。
     *
     * 执行流程：步骤一 -> 校验请求体参数 -> 步骤二 -> 调用角色成员服务执行批量移除 -> 步骤三 -> 封装统一响应返回。
     *
     * @param updateDTO 角色主键与待移除员工集合
     * @return 统一响应结果
     */
    @Operation(summary = "从角色成员列表中批量移除员工")
    @DeleteMapping("/batch")
    @RepeatSubmit
    @SaCheckPermission(value = "system:role:user:batch:delete", type = "admin")
    public ResponseDTO<String> batchDelete(@Valid @RequestBody UserRoleUpdateDTO updateDTO) {
        // 委托角色成员服务按锁顺序执行批量移除与提交后权限刷新
        return ResponseDTO.ok(userRoleService.batchRemoveUserRole(updateDTO));
    }

    /**
     * 向角色成员列表批量添加范围内员工，配置防重复提交并由统一审计记录前后差异。
     *
     * 执行流程：步骤一 -> 校验请求体参数 -> 步骤二 -> 调用角色成员服务执行批量添加 -> 步骤三 -> 封装统一响应返回。
     *
     * @param addDTO 角色主键与待添加员工集合
     * @return 统一响应结果
     */
    @Operation(summary = "角色成员列表中批量添加员工")
    @PostMapping("/batch")
    @RepeatSubmit
    @SaCheckPermission(value = "system:role:user:add", type = "admin")
    public ResponseDTO<String> create(@Valid @RequestBody UserRoleUpdateDTO addDTO) {
        // 委托角色成员服务按锁顺序补齐缺失成员关系，提交后刷新实际新增员工的权限
        return ResponseDTO.ok(userRoleService.batchAddUserRole(addDTO));
    }

    /**
     * 查询全部有效角色定义及指定范围内员工的已选状态。
     *
     * 执行流程：步骤一 -> 接收员工主键 -> 步骤二 -> 调用角色成员服务核实员工范围并组装角色选项 -> 步骤三 -> 封装统一响应返回。
     *
     * @param id 目标员工主键标识
     * @return 角色选项及选中状态列表响应
     */
    @Operation(summary = "获取员工所有选中的角色和所有角色")
    @GetMapping("/roles/{id}")
    @SaCheckPermission(value = {"system:role:query", "system:user:add", "system:user:update"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<List<RoleSelectedVO>> querySelection(@PathVariable Long id) {
        // 委托角色成员服务先核实目标员工在当前范围内再返回角色选项
        return ResponseDTO.ok(userRoleService.getRoleInfoListByUserId(id));
    }
}
