package com.diluxue.diplus.boot.module.system.menu.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.diluxue.diplus.boot.constant.AdminSwaggerTagConst;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuAddDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuLayoutDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuUpdateDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuTreeVO;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuVO;
import com.diluxue.diplus.boot.module.system.menu.service.MenuService;
import com.diluxue.diplus.base.common.domain.RequestUrlVO;
import com.diluxue.diplus.base.common.domain.EnableStatusUpdateDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.ValidateList;
import com.diluxue.diplus.base.common.util.RequestUtil;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 菜单
 *
 * @author lzl
 * @date 2026-08-19
 */
@RestController
@Tag(name = AdminSwaggerTagConst.System.SYSTEM_MENU)
@RequestMapping("/admin/menu")
public class MenuController {

    @Resource
    private MenuService menuService;

    @Operation(summary = "添加菜单")
    @PostMapping
    @SaCheckPermission(value = "system:menu:add", type = "admin")
    /**
     * Controller 端点 create 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param menuAddDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> create(@RequestBody @Valid MenuAddDTO menuAddDTO) {
        // 调用 menuService.addMenu 创建或提交 当前端点对应的资源
        return ResponseDTO.ok(menuService.addMenu(menuAddDTO));
    }

    @RepeatSubmit
    @OperateLog
    @Operation(summary = "更新菜单")
    @PutMapping
    @SaCheckPermission(value = "system:menu:update", type = "admin")
    /**
     * Controller 端点 update 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param menuUpdateDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> update(@RequestBody @Valid MenuUpdateDTO menuUpdateDTO) {
        // 调用 menuService.updateMenu 更新 当前端点对应的资源
        return ResponseDTO.ok(menuService.updateMenu(menuUpdateDTO));
    }

    /**
     * 单独修改菜单启用状态。
     * 执行流程：步骤一 -> 校验更新权限和目标状态 -> 步骤二 -> 按主键设置状态 -> 步骤三 -> 返回操作结果。
     *
     * @param dto 记录标识和目标启用状态
     * @return 修改成功返回真，失败由统一异常处理器返回错误
     */
    @PutMapping("/status")
    @RepeatSubmit
    @OperateLog
    @Operation(summary = "修改菜单启用状态")
    @SaCheckPermission(value = "system:menu:update", type = "admin")
    public ResponseDTO<Boolean> updateStatus(@RequestBody @Valid EnableStatusUpdateDTO dto) {
        // 单独写入启用状态，不接受其他业务字段。
        menuService.updateStatus(dto);
        // 服务正常完成后告知客户端刷新列表。
        return ResponseDTO.ok(Boolean.TRUE);
    }

    @RepeatSubmit
    @OperateLog
    @Operation(summary = "批量删除菜单")
    @DeleteMapping
    @SaCheckPermission(value = "system:menu:batchDelete", type = "admin")
    /**
     * Controller 端点 batchDelete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param menuIdList 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> batchDelete(@Valid @RequestBody ValidateList<Long> menuIdList) {
        // 调用 menuService.batchDeleteMenu 处理 当前端点对应的资源；使用 RequestUtil.getRequestUserId 完成当前端点所需的参数解析、数据转换或响应写入
        return ResponseDTO.ok(menuService.batchDeleteMenu(menuIdList, RequestUtil.getRequestUserId()));
    }

    /**
     * 校验位置请求 -> 在同一事务内调整目录和同级顺序 -> 返回成功结果。
     * @param layout 菜单原位置与新位置
     * @return 保存成功，冲突与非法位置由统一异常处理器返回
     */
    @PutMapping("/layout")
    @RepeatSubmit
    @OperateLog
    @Operation(summary = "调整菜单目录与顺序")
    @SaCheckPermission(value = "system:menu:update", type = "admin")
    public ResponseDTO<Boolean> updateLayout(@RequestBody @Valid MenuLayoutDTO layout) {
        // 仅接受位置改动，不复用可写权限串的菜单编辑接口。
        menuService.updateLayout(layout);
        return ResponseDTO.ok(Boolean.TRUE);
    }

    @Operation(summary = "查询菜单列表")
    @GetMapping("/list")
    /**
     * Controller 端点 queryList 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    @SaCheckPermission(value = {"system:menu:query", "system:menu:add", "system:menu:update", "system:menu:batchDelete"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<List<MenuVO>> queryList() {
        // 将当前处理数据封装为统一响应；调用 menuService.queryMenuList 查询 当前端点对应的资源
        return ResponseDTO.ok(menuService.queryMenuList(null));
    }

    @Operation(summary = "查询菜单详情")
    @GetMapping("/{id}")
    /**
     * Controller 端点 queryDetail 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = {"system:menu:query", "system:menu:update"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<MenuVO> queryDetail(@PathVariable Long id) {
        // 调用 menuService.getMenuDetail 查询 当前端点对应的资源
        return ResponseDTO.ok(menuService.getMenuDetail(id));
    }

    @Operation(summary = "查询菜单树")
    @GetMapping("/tree")
    /**
     * Controller 端点 queryTree 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param onlyMenu 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = {"system:menu:query", "system:menu:add", "system:menu:update"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<List<MenuTreeVO>> queryTree(@RequestParam("onlyMenu") Boolean onlyMenu) {
        // 调用 menuService.queryMenuTree 查询 当前端点对应的资源
        return ResponseDTO.ok(menuService.queryMenuTree(onlyMenu));
    }

    @Operation(summary = "获取所有请求路径")
    @GetMapping("/url")
    /**
     * Controller 端点 queryUrl 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    @SaCheckPermission(value = {"system:menu:add", "system:menu:update"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<List<RequestUrlVO>> queryUrl() {
        // 调用 menuService.getAuthUrl 查询 当前端点对应的资源
        return ResponseDTO.ok(menuService.getAuthUrl());
    }
}
