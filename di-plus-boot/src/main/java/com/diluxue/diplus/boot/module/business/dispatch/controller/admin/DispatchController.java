package com.diluxue.diplus.boot.module.business.dispatch.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.dispatch.domain.dto.*;
import com.diluxue.diplus.boot.module.business.dispatch.domain.vo.DispatchVO;
import com.diluxue.diplus.boot.module.business.dispatch.constant.DispatchAction;
import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 派工单操作按动作分别授权，扫码和数量均不记入原始操作日志。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/dispatch/jobs")
@Tag(name = "工序派工")
@OperateLog(recordResponseData = false)
public class DispatchController {
    private final DispatchService service;

    /** 验证查询条件 -> 仅返回范围内当页派工。 */
    @GetMapping("/page")
    @Operation(summary = "查询工序派工日计划")
    @SaCheckPermission(value = "dispatch:job:query", type = "admin")
    public ResponseDTO<PageResult<DispatchVO>> queryPage(@Valid DispatchQueryDTO query) {
        // 总数和明细共用筛选。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 核对主键 -> 查询授权派工及其动态值。 */
    @GetMapping("/{id}")
    @Operation(summary = "查询工序派工详情")
    @SaCheckPermission(value = "dispatch:job:query", type = "admin")
    public ResponseDTO<DispatchVO> queryDetail(@PathVariable Long id,
            @RequestParam(required = false) Boolean handoverDetails) {
        // 回显已授权记录。
        return ResponseDTO.ok(service.queryDetail(id, Boolean.TRUE.equals(handoverDetails)));
    }

    /**
     * 选定裁剪工票后按制单顺序列出可派工的生产工序，来源或范围失效时拒绝查询。
     * @param id 已扫码的裁剪工票主键
     * @return 获授权的制单工序，无符合条件的工序时为空列表
     */
    @GetMapping("/tickets/{id}/processes")
    @Operation(summary = "查询裁剪工票对应的制单工序")
    @SaCheckPermission(value = "dispatch:job:query", type = "admin")
    public ResponseDTO<List<DispatchVO.TicketProcess>> queryTicketProcesses(@PathVariable @Positive Long id) {
        // 由原票确定制单及其配码，不接受调用方指定其他来源。
        return ResponseDTO.ok(service.ticketProcesses(id));
    }

    /** 接收扫码值 -> 查已签收派工供计件及入库引用。 */
    @GetMapping("/options")
    @Operation(summary = "查询已签收派工选项")
    @SaCheckPermission(value = "dispatch:job:query", type = "admin")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam(required = false) @Size(max = 100) String keyword) {
        // 已签收派工可以转单。
        return ResponseDTO.ok(service.options(keyword, false));
    }

    /** 接收扫码值 -> 查下线待检工票。 */
    @GetMapping("/inspection/options")
    @Operation(summary = "查询下线待检派工选项")
    @SaCheckPermission(value = "dispatch:job:query", type = "admin")
    public ResponseDTO<List<SelectOptionVO>> queryInspectionOptions(@RequestParam(required = false) @Size(max = 100) String keyword) {
        // 质检只允许引用已下线记录。
        return ResponseDTO.ok(service.options(keyword, true));
    }

    /** 校验计划 -> 分配工票并返回派工主键。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary = "新建工序派工")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:add"}, type = "admin")
    public ResponseDTO<String> create(@Valid @RequestBody DispatchAddDTO input) {
        // 仅在事务成功后返回派工单标识。
        return ResponseDTO.ok(service.create(input).toString());
    }

    /** 校验输入 -> 差量保存计划。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "修改工序派工")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:update"}, type = "admin")
    public ResponseDTO<Void> update(@Valid @RequestBody DispatchUpdateDTO input) {
        // 由服务校验版本及最新可用量。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 校验派工审核权限 -> 校验版本并派工审核。 */
    @PutMapping("/approval")
    @RepeatSubmit
    @Operation(summary = "工序派工派工审核")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:approve"}, type = "admin")
    public ResponseDTO<Void> executeApprove(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.APPROVE);
        return ResponseDTO.ok();
    }

    /** 校验撤销审核权限 -> 校验版本并撤销审核。 */
    @PutMapping("/revocation")
    @RepeatSubmit
    @Operation(summary = "工序派工撤销审核")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:revoke"}, type = "admin")
    public ResponseDTO<Void> executeRevoke(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.REVOKE);
        return ResponseDTO.ok();
    }

    /** 校验主管确认权限 -> 校验版本并主管确认。 */
    @PutMapping("/confirmation")
    @RepeatSubmit
    @Operation(summary = "工序派工主管确认")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:confirm"}, type = "admin")
    public ResponseDTO<Void> executeConfirm(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.CONFIRM);
        return ResponseDTO.ok();
    }

    /** 校验撤销主管确认权限 -> 校验版本并撤销主管确认。 */
    @PutMapping("/withdrawal")
    @RepeatSubmit
    @Operation(summary = "工序派工撤销主管确认")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:unconfirm"}, type = "admin")
    public ResponseDTO<Void> executeUnconfirm(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.UNCONFIRM);
        return ResponseDTO.ok();
    }

    /** 校验扫码上线权限 -> 校验版本并扫码上线。 */
    @PutMapping("/start")
    @RepeatSubmit
    @Operation(summary = "工序派工扫码上线")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:online"}, type = "admin")
    public ResponseDTO<Void> executeStart(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.ONLINE);
        return ResponseDTO.ok();
    }

    /** 校验扫码下线权限 -> 校验版本并扫码下线。 */
    @PutMapping("/completion")
    @RepeatSubmit
    @Operation(summary = "工序派工扫码下线")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:offline"}, type = "admin")
    public ResponseDTO<Void> executeCompletion(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.OFFLINE);
        return ResponseDTO.ok();
    }

    /** 校验补录上下线权限 -> 校验版本并补录上下线。 */
    @PutMapping("/supplement")
    @RepeatSubmit
    @Operation(summary = "工序派工补录上下线")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:supplement"}, type = "admin")
    public ResponseDTO<Void> executeSupplement(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.SUPPLEMENT);
        return ResponseDTO.ok();
    }

    /** 校验数量调整权限 -> 校验版本并数量调整。 */
    @PutMapping("/adjustment")
    @RepeatSubmit
    @Operation(summary = "工序派工数量调整")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:adjust"}, type = "admin")
    public ResponseDTO<Void> executeAdjust(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.ADJUST);
        return ResponseDTO.ok();
    }

    /** 校验交接送出权限 -> 校验版本并交接送出。 */
    @PutMapping("/handover")
    @RepeatSubmit
    @Operation(summary = "工序派工交接送出")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:handover"}, type = "admin")
    public ResponseDTO<Void> executeHandover(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.HANDOVER);
        return ResponseDTO.ok();
    }

    /** 校验待收签收权限 -> 校验版本并待收签收。 */
    @PutMapping("/receipt")
    @RepeatSubmit
    @Operation(summary = "工序派工待收签收")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:receive"}, type = "admin")
    public ResponseDTO<Void> receive(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.RECEIVE);
        return ResponseDTO.ok();
    }

    /** 校验发起返工权限 -> 校验版本并发起返工。 */
    @PutMapping("/rework")
    @RepeatSubmit
    @Operation(summary = "工序派工发起返工")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:rework"}, type = "admin")
    public ResponseDTO<Void> executeRework(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.REWORK);
        return ResponseDTO.ok();
    }

    /** 校验完成返工权限 -> 校验版本并完成返工。 */
    @PutMapping("/repair")
    @RepeatSubmit
    @Operation(summary = "工序派工完成返工")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:repair"}, type = "admin")
    public ResponseDTO<Void> executeRepair(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.REPAIR);
        return ResponseDTO.ok();
    }

    /** 校验冲销权限 -> 校验版本并冲销。 */
    @PutMapping("/reversal")
    @RepeatSubmit
    @Operation(summary = "工序派工冲销")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:reverse"}, type = "admin")
    public ResponseDTO<Void> executeReverse(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.REVERSE);
        return ResponseDTO.ok();
    }

    /** 校验取消派工权限 -> 校验版本并取消派工。 */
    @PutMapping("/cancellation")
    @RepeatSubmit
    @Operation(summary = "工序派工取消派工")
    @SaCheckPermission(value = {"dispatch:job:query", "dispatch:job:cancel"}, type = "admin")
    public ResponseDTO<Void> executeCancel(@Valid @RequestBody DispatchActionDTO input) {
        // 由固定入口确定动作，禁止通过请求参数变更授权目标。
        service.transition(input, DispatchAction.CANCEL);
        return ResponseDTO.ok();
    }
}
