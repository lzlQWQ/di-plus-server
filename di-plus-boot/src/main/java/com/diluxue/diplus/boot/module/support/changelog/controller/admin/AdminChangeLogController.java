package com.diluxue.diplus.boot.module.support.changelog.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.ValidateList;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.changelog.domain.dto.ChangeLogAddDTO;
import com.diluxue.diplus.base.module.support.changelog.domain.dto.ChangeLogUpdateDTO;
import com.diluxue.diplus.base.module.support.changelog.service.ChangeLogService;
import org.springframework.web.bind.annotation.*;

/**
 * 系统更新日志 Controller
 *
 * @author lzl
 * @date 2026-08-19
 */

@OperateLog
@RestController
@Tag(name = SwaggerTagConst.Support.CHANGE_LOG)
@RequestMapping("/admin/support/changeLog")
public class AdminChangeLogController extends SupportBaseController {

    @Resource
    private ChangeLogService changeLogService;

    @Operation(summary = "添加")
    @PostMapping
    @SaCheckPermission(value = "support:changeLog:add", type = "admin")
    /**
     * Controller 端点 add 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param addDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> add(@RequestBody @Valid ChangeLogAddDTO addDTO) {
        return ResponseDTO.ok(changeLogService.add(addDTO));
    }

    @Operation(summary = "更新")
    @PutMapping
    @SaCheckPermission(value = "support:changeLog:update", type = "admin")
    /**
     * Controller 端点 update 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param updateDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> update(@RequestBody @Valid ChangeLogUpdateDTO updateDTO) {
        return ResponseDTO.ok(changeLogService.update(updateDTO));
    }

    @Operation(summary = "批量删除")
    @DeleteMapping
    @SaCheckPermission(value = "support:changeLog:batchDelete", type = "admin")
    /**
     * Controller 端点 batchDelete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param idList 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> batchDelete(@RequestBody ValidateList<Long> idList) {
        return ResponseDTO.ok(changeLogService.batchDelete(idList));
    }

    @Operation(summary = "单个删除")
    @DeleteMapping("/{id}")
    @SaCheckPermission(value = "support:changeLog:delete", type = "admin")
    /**
     * Controller 端点 batchDelete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> batchDelete(@PathVariable Long id) {
        return ResponseDTO.ok(changeLogService.delete(id));
    }
}
