package com.diluxue.diplus.boot.module.system.user.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserDirectPermissionUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserDirectPermissionVO;
import com.diluxue.diplus.boot.module.system.user.service.UserDirectPermissionService;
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
 * 用户个人直接授权管理端控制器，提供管理范围内员工的个人授权查询与按项变更保存接口。
 *
 * @author lzl
 * @since 2026/12/21
 */
@OperateLog
@RestController
@Tag(name = UserDirectPermissionController.SWAGGER_TAG)
@RequestMapping("/admin/user/direct-permissions")
public class UserDirectPermissionController {

    /**
     * 接口文档与操作审计模块名称。
     */
    static final String SWAGGER_TAG = "系统-用户-个人授权";

    @Resource
    private UserDirectPermissionService userDirectPermissionService;

    /**
     * 查询管理范围内目标员工的三类配置目录、个人直接授权及实时计算的有效权限集合。
     *
     * <p>执行流程：步骤一 -> 校验个人授权操作权限 -> 步骤二 -> 调用个人授权服务在员工管理范围内查询并组装结果 ->
     * 步骤三 -> 返回统一成功响应。</p>
     *
     * @param userId 目标员工主键标识
     * @return 个人授权详情与有效权限集合响应
     */
    @Operation(summary = "查询用户个人授权与有效权限")
    @GetMapping
    @SaCheckPermission(value = "system:user:permission:update", type = "admin")
    public ResponseDTO<UserDirectPermissionVO> queryDetail(@RequestParam("userId") @NotNull(message = "用户ID不能为空") Long userId) {
        // 查询管理范围内目标员工的目录、个人直接授权与只读有效权限集合
        return ResponseDTO.ok(userDirectPermissionService.query(userId));
    }

    /**
     * 按项保存管理范围内目标员工的个人直接授权变更，返回重算后的个人与有效权限集合（不含目录）。
     *
     * <p>执行流程：步骤一 -> 校验防重、参数结构与个人授权操作权限 ->
     * 步骤二 -> 调用个人授权服务按锁序校验原值并持久化差异 ->
     * 步骤三 -> 返回重算后的个人与有效权限集合响应。</p>
     *
     * @param body 目标员工主键与个人授权变更项请求体
     * @return 保存后的个人与有效权限集合响应
     */
    @RepeatSubmit
    @Operation(summary = "保存用户个人授权变更")
    @PutMapping
    @SaCheckPermission(value = "system:user:permission:update", type = "admin")
    public ResponseDTO<UserDirectPermissionVO> update(@Valid @RequestBody UserDirectPermissionUpdateDTO body) {
        // 保存目标员工个人授权按项变更并回传重算后的两组权限集合
        return ResponseDTO.ok(userDirectPermissionService.update(body));
    }
}
