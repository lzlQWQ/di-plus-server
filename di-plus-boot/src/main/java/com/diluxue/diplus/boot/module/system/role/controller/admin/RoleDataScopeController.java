package com.diluxue.diplus.boot.module.system.role.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.constant.AdminSwaggerTagConst;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleDataScopeUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleDataScopeVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleDataScopeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色的数据权限配置管理端控制器。
 *
 * @author lzl
 * @date 2026-08-19
 */
@OperateLog
@RestController
@Tag(name = AdminSwaggerTagConst.System.SYSTEM_ROLE_DATA_SCOPE)
@RequestMapping("/admin/role/dataScope")
public class RoleDataScopeController {

    @Resource
    private DataScopeResolver dataScopeResolver;

    @Resource
    private RoleDataScopeService roleDataScopeService;

    /**
     * 获取指定角色已设置的经营数据范围列表。
     *
     * 执行流程：步骤一 -> 校验当前操作人为平台工作人员 -> 步骤二 -> 调用角色数据范围服务查询配置列表 ->
     * 步骤三 -> 返回统一响应结果。
     *
     * @param id 目标角色主键标识
     * @return 角色数据范围展示集合响应
     */
    @Operation(summary = "获取某角色所设置的数据范围")
    @GetMapping("/list/{id}")
    @SaCheckPermission(value = {"system:role:query", "system:role:dataScope:update"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<List<RoleDataScopeVO>> queryList(@PathVariable Long id) {
        // 系统授权读取入口仅对可信平台工作人员开放
        dataScopeResolver.requireAdmin();
        // 查询目标角色的经营数据范围配置并封装统一成功响应
        return ResponseDTO.ok(roleDataScopeService.getRoleDataScopeList(id));
    }

    /**
     * 批量设置指定角色的数据范围配置。
     *
     * 执行流程：步骤一 -> 校验当前操作人为平台工作人员 -> 步骤二 -> 调用角色数据范围服务整批替换配置 ->
     * 步骤三 -> 返回统一响应结果。
     *
     * @param roleDataScopeUpdateDTO 角色标识与经营数据范围配置集合
     * @return 更新处理结果响应
     */
    @RepeatSubmit
    @Operation(summary = "批量设置某角色数据范围")
    @PutMapping
    @SaCheckPermission(value = "system:role:dataScope:update", type = "admin")
    public ResponseDTO<String> update(@RequestBody @Valid RoleDataScopeUpdateDTO roleDataScopeUpdateDTO) {
        // 系统授权写入入口仅对可信平台工作人员开放
        dataScopeResolver.requireAdmin();
        // 整批更新角色经营数据范围配置并返回统一响应
        return ResponseDTO.ok(roleDataScopeService.updateRoleDataScopeList(roleDataScopeUpdateDTO));
    }
}
