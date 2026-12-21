package com.diluxue.diplus.boot.module.system.datascope.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.constant.AdminSwaggerTagConst;
import com.diluxue.diplus.boot.module.system.datascope.domain.DataScopeAndViewTypeVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeService;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 查询支持的数据范围类型
 *
 * @author lzl
 * @date 2026-08-19
 */
@RestController
@Tag(name = AdminSwaggerTagConst.System.SYSTEM_DATA_SCOPE)
@RequestMapping("/admin/dataScope")
public class DataScopeController {

    @Resource
    private DataScopeService dataScopeService;

    @Operation(summary = "获取当前系统所配置的所有数据范围")
    @GetMapping("/list")
    /**
     * Controller 端点 queryList 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    // 数据范围编辑需要读取可选范围，沿用原查询权限并允许菜单中已有的数据范围编辑权限。
    @SaCheckPermission(value = {"system:role:query", "system:role:dataScope:update"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<List<DataScopeAndViewTypeVO>> queryList() {
        // 调用 dataScopeService.dataScopeList 处理 当前端点对应的资源
        return ResponseDTO.ok(dataScopeService.dataScopeList());
    }


}
