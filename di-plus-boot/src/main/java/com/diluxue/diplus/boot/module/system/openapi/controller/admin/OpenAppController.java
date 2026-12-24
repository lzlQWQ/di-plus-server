package com.diluxue.diplus.boot.module.system.openapi.controller.admin;

import com.diluxue.diplus.boot.module.system.openapi.OpenSpecification;

import com.diluxue.diplus.boot.module.system.openapi.OpenAppService;
import com.diluxue.diplus.boot.module.system.openapi.OpenRoutes;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.system.openapi.OpenAppService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@Tag(name="开放平台")
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/open-platform")
@OperateLog(recordResponseData=false)
public class OpenAppController {
    private final OpenAppService service;
    private final OpenRoutes routes;
    private final OpenSpecification docs;

    @Operation(summary="查看应用")
    @GetMapping("/apps")
    @SaCheckPermission(value="open:app:query",type="admin")
    public ResponseDTO<List<Map<String,Object>>> queryList() {
        return ResponseDTO.ok(service.list());
    }

    @Operation(summary="查看接口文档")
    @GetMapping("/catalog")
    @SaCheckPermission(value="open:app:catalog",type="admin")
    public ResponseDTO<List<OpenRoutes.Group>> queryCatalog(@RequestParam(defaultValue="") String keyword,
            @RequestParam(defaultValue="") String verb) {
        return ResponseDTO.ok(routes.groups(keyword,verb));
    }

    @Operation(summary="查询单个模块的接口")
    @GetMapping("/catalog/routes")
    @SaCheckPermission(value="open:app:catalog",type="admin")
    public ResponseDTO<List<OpenRoutes.Route>> queryRoutes(@RequestParam String group,
            @RequestParam(defaultValue="") String keyword,@RequestParam(defaultValue="") String verb) {
        return ResponseDTO.ok(routes.module(group,keyword,verb));
    }

    @Operation(summary="读取单个接口的 OpenAPI 文档和示例")
    @GetMapping("/catalog/document")
    @SaCheckPermission(value="open:app:catalog",type="admin")
    public ResponseDTO<Map<String,Object>> queryDocument(@RequestParam String key) {
        return ResponseDTO.ok(docs.document(key));
    }

    @Operation(summary="查看调用日志")
    @GetMapping("/calls")
    @SaCheckPermission(value="open:app:logs",type="admin")
    public ResponseDTO<Map<String,Object>> queryLogs(@RequestParam(required=false) Long app, @RequestParam(required=false) String requestId, @RequestParam(required=false) Boolean success, @RequestParam int pageNum, @RequestParam int pageSize) {
        return ResponseDTO.ok(service.logs(app,requestId,success,pageNum,pageSize));
    }

    @Operation(summary="新建应用")
    @PostMapping("/apps")
    @SaCheckPermission(value="open:app:add",type="admin")
    @RepeatSubmit
    public ResponseDTO<String> create(@RequestBody Config input) {
        return ResponseDTO.ok(service.create(input));
    }

    @Operation(summary="修改配置")
    @PutMapping("/apps/{id}")
    @SaCheckPermission(value="open:app:update",type="admin")
    @RepeatSubmit
    public ResponseDTO<Void> update(@PathVariable long id, @RequestBody Config input) {
        service.update(id,input);
        return ResponseDTO.ok();
    }

    @Operation(summary="配置接口授权")
    @GetMapping("/apps/{id}/grants")
    @SaCheckPermission(value="open:app:grant",type="admin")
    public ResponseDTO<Map<String,Object>> queryGrants(@PathVariable long id) {
        return ResponseDTO.ok(service.grants(id));
    }

    @Operation(summary="配置接口授权")
    @PutMapping("/apps/{id}/grants")
    @SaCheckPermission(value="open:app:grant",type="admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeAssign(@PathVariable long id, @RequestBody Grant input) {
        service.assign(id,input);
        return ResponseDTO.ok();
    }

    @Operation(summary="启用应用")
    @PostMapping("/apps/{id}/enable")
    @SaCheckPermission(value="open:app:enable",type="admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeEnable(@PathVariable long id, @RequestBody Version input) {
        service.state(id,input,true);
        return ResponseDTO.ok();
    }

    @Operation(summary="停用应用")
    @PostMapping("/apps/{id}/disable")
    @SaCheckPermission(value="open:app:disable",type="admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeDisable(@PathVariable long id, @RequestBody Version input) {
        service.state(id,input,false);
        return ResponseDTO.ok();
    }

    @Operation(summary="轮换密钥")
    @PostMapping("/apps/{id}/rotate")
    @SaCheckPermission(value="open:app:rotate",type="admin")
    @RepeatSubmit
    public ResponseDTO<String> executeRotate(@PathVariable long id, @RequestBody Version input, HttpServletResponse response) {
        response.setHeader("Cache-Control","no-store");
        return ResponseDTO.ok(service.key(id,input,true));
    }

    @Operation(summary="签发密钥")
    @PostMapping("/apps/{id}/issue")
    @SaCheckPermission(value="open:app:issue",type="admin")
    @RepeatSubmit
    public ResponseDTO<String> executeIssue(@PathVariable long id, @RequestBody Version input, HttpServletResponse response) {
        response.setHeader("Cache-Control","no-store");
        return ResponseDTO.ok(service.key(id,input,false));
    }
}