package com.diluxue.diplus.boot.module.support.config.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.config.domain.dto.ConfigAddDTO;
import com.diluxue.diplus.base.module.support.config.domain.dto.query.ConfigQueryDTO;
import com.diluxue.diplus.base.module.support.config.domain.dto.ConfigUpdateDTO;
import com.diluxue.diplus.base.module.support.config.domain.ConfigVO;
import org.springframework.web.bind.annotation.*;

/**
 * 配置
 *
 * @author lzl
 * @date 2026-08-19
 */
@Tag(name = SwaggerTagConst.Support.CONFIG)
@OperateLog
@RestController
@RequestMapping("/admin/support/config")
public class AdminConfigController extends SupportBaseController {

    @Resource
    private ConfigService configService;

    @Operation(summary = "分页查询系统配置")
    @GetMapping("/page")
    @SaCheckPermission(value = "support:config:query", type = "admin")
    /**
     * Controller 端点 queryPage 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param queryDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<PageResult<ConfigVO>> queryPage(@ModelAttribute @Valid ConfigQueryDTO queryDTO) {
        return ResponseDTO.ok(configService.queryConfigPage(queryDTO));
    }

    @Operation(summary = "添加配置参数")
    @PostMapping
    @SaCheckPermission(value = "support:config:add", type = "admin")
    /**
     * Controller 端点 create 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param configAddDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> create(@RequestBody @Valid ConfigAddDTO configAddDTO) {
        return ResponseDTO.ok(configService.add(configAddDTO));
    }

    @Operation(summary = "修改配置参数")
    @PutMapping
    @SaCheckPermission(value = "support:config:update", type = "admin")
    /**
     * Controller 端点 update 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param updateDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> update(@RequestBody @Valid ConfigUpdateDTO updateDTO) {
        return ResponseDTO.ok(configService.updateConfig(updateDTO));
    }

}
