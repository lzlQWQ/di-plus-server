package com.diluxue.diplus.boot.module.support.cache.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.cache.CacheService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 缓存
 *
 * @author lzl
 * @date 2026-08-19
 */
@OperateLog
@RestController
@Tag(name = SwaggerTagConst.Support.CACHE)
@RequestMapping("/admin/support/cache")
public class AdminCacheController extends SupportBaseController {

    @Resource
    private CacheService cacheService;

    @Operation(summary = "获取所有缓存")
    @GetMapping("/names")
    @SaCheckPermission(value = "support:cache:keys", type = "admin")
    /**
     * Controller 端点 queryNames 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    public ResponseDTO<List<String>> queryNames() {
        return ResponseDTO.ok(cacheService.cacheNames());
    }

    @Operation(summary = "移除某个缓存")
    @DeleteMapping("/{cacheName}")
    @SaCheckPermission(value = "support:cache:delete", type = "admin")
    /**
     * Controller 端点 delete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param cacheName 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> delete(@PathVariable String cacheName) {
        cacheService.removeCache(cacheName);
        return ResponseDTO.ok();
    }

    @Operation(summary = "获取某个缓存的所有key")
    @GetMapping("/keys/{cacheName}")
    @SaCheckPermission(value = "support:cache:keys", type = "admin")
    /**
     * Controller 端点 queryKeys 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param cacheName 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<List<String>> queryKeys(@PathVariable String cacheName) {
        return ResponseDTO.ok(cacheService.cacheKey(cacheName));
    }

}
