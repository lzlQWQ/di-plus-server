package com.diluxue.diplus.boot.module.system.design.controller.admin;

import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.system.design.WebhookService;
import com.diluxue.diplus.boot.module.system.design.WebhookDao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckPermission;
import java.util.List;

/** 管理端配置入口。页面绑定和成功业务操作各自校验，均不接受即时指定的投递地址。 */
@RestController
@Tag(name="Webhook 管理")
@RequestMapping("/admin/system/webhooks")
@RequiredArgsConstructor
@OperateLog(recordResponseData=false)
public class WebhookController {
    private final WebhookService service;

    /**
     * 从正式业务目录筛选可订阅动作，列表初始化仅取已配置部分。
     * @param configured 是否只返回已有订阅
     * @return 当前账号的动作目录和绑定能力，权限不足时由服务拒绝
     */
    @GetMapping("/operations")
    @SaCheckPermission(value="system:webhook:query",type="admin")
    @Operation(summary="查询 Webhook 业务写入订阅目录")
    public ResponseDTO<List<WebhookService.Subscription>> queryOperations(
            @RequestParam(defaultValue="false") boolean configured) {
        // 沿用配置查询权限及统一响应。
        return ResponseDTO.ok(service.operations(configured));
    }

    @GetMapping
    @SaCheckPermission(value="system:webhook:query",type="admin")
    @Operation(summary="查询 Webhook 分类、配置和可映射字段")
    public ResponseDTO<WebhookService.Options> queryList(@RequestParam(required=false) String resource){
        return ResponseDTO.ok(service.list(resource));
    }

    @GetMapping("/{id}")
    @SaCheckPermission(value="system:webhook:query",type="admin")
    @Operation(summary="查看 Webhook 脱敏配置")
    public ResponseDTO<WebhookService.View> queryDetail(@PathVariable long id){
        return ResponseDTO.ok(service.detail(id));
    }

    @PostMapping
    @SaCheckPermission(value="system:webhook:add",type="admin")
    @Operation(summary="新增 Webhook")
    @RepeatSubmit
    public ResponseDTO<String> add(@RequestBody WebhookService.Input input){
        return ResponseDTO.ok(service.save(null,input));
    }

    @PutMapping("/{id}")
    @SaCheckPermission(value="system:webhook:update",type="admin")
    @Operation(summary="修改 Webhook")
    @RepeatSubmit
    public ResponseDTO<Void> update(@PathVariable long id,@RequestBody WebhookService.Input input){
        service.save(id,input);
        return ResponseDTO.ok();
    }

    @PutMapping("/{id}/status")
    @SaCheckPermission(value="system:webhook:status",type="admin")
    @Operation(summary="启停 Webhook")
    @RepeatSubmit
    public ResponseDTO<Void> updateStatus(@PathVariable long id,@RequestBody WebhookService.Status input){
        service.status(id,input);
        return ResponseDTO.ok();
    }

    @GetMapping("/logs")
    @SaCheckPermission(value="system:webhook:logs",type="admin")
    @Operation(summary="查询最近 200 条投递摘要")
    public ResponseDTO<List<WebhookDao.Summary>> queryLogs(@RequestParam(required=false) Long id,@RequestParam(required=false) String resource){
        return ResponseDTO.ok(service.logs(id,resource));
    }
}
