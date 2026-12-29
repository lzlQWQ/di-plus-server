package com.diluxue.diplus.boot.module.business.task.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.task.constant.OrderApprovalAction;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderApprovalUpdateDTO;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderApprovalVO;
import com.diluxue.diplus.boot.module.business.task.service.OrderApprovalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 生产订单、采购和申购的审批待办。原单操作仍由原单服务复核。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/order/task/approvals")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "订单审批待办")
@OperateLog(recordResponseData = false)
@Validated
public class OrderApprovalController {
    private final OrderApprovalService service;

    /** 校验原单范围 -> 仅返回有权查看的时间线。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"order:task:query", "order:task:approval"}, type = "admin")
    @Operation(summary = "查看订单审批记录")
    public ResponseDTO<OrderApprovalVO.History> queryDetail(@PathVariable @Positive Long id) {
        // 不在操作日志保留时间线正文。
        return ResponseDTO.ok(service.history(id));
    }

    /** 校验动作和版本 -> 同意订单审批 -> 返回原单主键。 */
    @PutMapping("/agreements")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:approval", "order:task:approve"}, type = "admin")
    @Operation(summary = "同意订单审批")
    public ResponseDTO<String> executeApprove(@Valid @RequestBody OrderApprovalUpdateDTO.Decision input) {
        // 动作只由命中的路由确定。
        return ResponseDTO.ok(service.apply(input, OrderApprovalAction.APPROVE));
    }

    /** 校验动作和版本 -> 驳回订单审批 -> 返回原单主键。 */
    @PutMapping("/rejections")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:approval", "order:task:reject"}, type = "admin")
    @Operation(summary = "驳回订单审批")
    public ResponseDTO<String> executeReject(@Valid @RequestBody OrderApprovalUpdateDTO.Decision input) {
        // 动作只由命中的路由确定。
        return ResponseDTO.ok(service.apply(input, OrderApprovalAction.REJECT));
    }

    /** 校验动作和版本 -> 重启订单审批 -> 返回原单主键。 */
    @PutMapping("/restarts")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:approval", "order:task:restart"}, type = "admin")
    @Operation(summary = "重启订单审批")
    public ResponseDTO<String> executeRestart(@Valid @RequestBody OrderApprovalUpdateDTO input) {
        // 动作只由命中的路由确定。
        return ResponseDTO.ok(service.apply(input, OrderApprovalAction.RESTART));
    }

    /** 校验动作和版本 -> 重试订单审核写回 -> 返回原单主键。 */
    @PutMapping("/retries")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:approval", "order:task:retry"}, type = "admin")
    @Operation(summary = "重试订单审核写回")
    public ResponseDTO<String> executeRetry(@Valid @RequestBody OrderApprovalUpdateDTO input) {
        // 动作只由命中的路由确定。
        return ResponseDTO.ok(service.apply(input, OrderApprovalAction.RETRY));
    }

    /** 校验动作和版本 -> 抄送订单审批 -> 返回原单主键。 */
    @PutMapping("/copies")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:approval", "order:task:copy"}, type = "admin")
    @Operation(summary = "抄送订单审批")
    public ResponseDTO<String> sendApprovalCopy(@Valid @RequestBody OrderApprovalUpdateDTO.Copy input) {
        // 动作只由命中的路由确定。
        return ResponseDTO.ok(service.apply(input, OrderApprovalAction.COPY));
    }
}
