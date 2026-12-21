package com.diluxue.diplus.boot.module.system.message.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import com.diluxue.diplus.boot.constant.AdminSwaggerTagConst;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.ValidateList;
import com.diluxue.diplus.base.module.support.message.domain.dto.query.BusinessMessageQueryDTO;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import com.diluxue.diplus.base.module.support.message.domain.BusinessMessageVO;
import com.diluxue.diplus.base.module.support.message.service.BusinessMessageService;
import lombok.RequiredArgsConstructor;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import org.springframework.web.bind.annotation.*;


/**
 * 后管 消息路由
 *
 * @author lzl
 * @date 2026-08-19
 */
@Tag(name = AdminSwaggerTagConst.System.SYSTEM_MESSAGE)
@RestController
@RequiredArgsConstructor
@OperateLog
@RequestMapping("/admin/message")
public class BusinessMessageAdminController {

    private final BusinessMessageService businessMessageService;

    @Operation(summary = "通知消息-新建 ")
    @PostMapping
    @SaCheckPermission(value = "system:message:send", type = "admin")
    /**
     * Controller 端点 create 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param messageList 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> create(@RequestBody @Valid ValidateList<BusinessMessageSendDTO> messageList) {
        // 调用 businessMessageService.sendMessage 创建或提交 当前端点对应的资源
        businessMessageService.sendManualMessage(messageList);
        // 将当前处理数据封装为统一响应
        return ResponseDTO.ok();
    }

    @Operation(summary = "通知消息-分页查询  ")
    @GetMapping("/page")
    @SaCheckPermission(value = "system:message:query", type = "admin")
    /**
     * Controller 端点 queryPage 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param queryDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<PageResult<BusinessMessageVO>> queryPage(@ModelAttribute @Valid BusinessMessageQueryDTO queryDTO) {
        // 将当前处理数据封装为统一响应；调用 businessMessageService.queryPage 查询 当前端点对应的资源
        return ResponseDTO.ok(businessMessageService.queryPage(queryDTO));
    }

    @Operation(summary = "通知消息-删除  ")
    @DeleteMapping("/{id}")
    @SaCheckPermission(value = "system:message:delete", type = "admin")
    /**
     * Controller 端点 delete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> delete(@PathVariable Long id) {
        // 调用 businessMessageService.delete 删除 当前端点对应的资源
        return ResponseDTO.ok(businessMessageService.delete(id));
    }

}
