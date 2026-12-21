package com.diluxue.diplus.boot.module.support.reload.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.reload.ReloadService;
import com.diluxue.diplus.base.module.support.reload.domain.dto.ReloadDTO;
import com.diluxue.diplus.base.module.support.reload.domain.ReloadItemVO;
import com.diluxue.diplus.base.module.support.reload.domain.ReloadResultVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * reload (内存热加载、钩子等)
 *
 * @author lzl
 * @date 2026-08-19
 */
@OperateLog
@RestController
@Tag(name = SwaggerTagConst.Support.RELOAD)
@RequestMapping("/admin/support/reload")
public class AdminReloadController extends SupportBaseController {

    @Resource
    private ReloadService reloadService;

    @Operation(summary = "查询reload列表")
    @GetMapping
    /**
     * Controller 端点 queryList 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:reload:query", type = "admin")
    public ResponseDTO<List<ReloadItemVO>> queryList() {
        return ResponseDTO.ok(reloadService.query());
    }

    @Operation(summary = "获取reload result")
    @GetMapping("/result/{tag}")
    @SaCheckPermission(value = "support:reload:result", type = "admin")
    /**
     * Controller 端点 queryResult 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param tag 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<List<ReloadResultVO>> queryResult(@PathVariable("tag") String tag) {
        return ResponseDTO.ok(reloadService.queryReloadItemResult(tag));
    }

    @Operation(summary = "通过tag更新标识")
    @PutMapping
    @SaCheckPermission(value = "support:reload:update", type = "admin")
    /**
     * Controller 端点 update 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param reloadDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> update(@RequestBody @Valid ReloadDTO reloadDTO) {
        return ResponseDTO.ok(reloadService.updateByTag(reloadDTO));
    }
}
