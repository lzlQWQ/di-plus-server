package com.diluxue.diplus.boot.module.business.task.controller.admin;

import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import org.springframework.validation.annotation.Validated;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderTaskActionDTO;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderTaskAddDTO;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderTaskUpdateDTO;
import com.diluxue.diplus.boot.module.business.task.domain.dto.query.OrderTaskQueryDTO;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderTaskExcelVO;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderTaskVO;
import com.diluxue.diplus.boot.module.business.task.service.OrderTaskService;

/**
 * 订单任务与站内提醒。待审批单据由原单据接口处理。
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/order/task")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "订单任务")
@OperateLog(recordResponseData = false)
public class OrderTaskController {
    private final OrderTaskService service;

    /** 校验筛选条件 -> 分页返回可见任务。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "order:task:query", type = "admin")
    @Operation(summary = "查询订单任务")
    public ResponseDTO<PageResult<OrderTaskVO>> queryPage(@Valid @ModelAttribute OrderTaskQueryDTO query) {
        return ResponseDTO.ok(service.page(query));
    }

    /** 核对任务范围或本人责任关系 -> 裁剪来源、人员及扩展字段。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "order:task:query", type = "admin")
    @Operation(summary = "查询订单任务详情")
    public ResponseDTO<OrderTaskVO> queryDetail(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(service.detail(id));
    }

    /** 限定可见且可指派的来源 -> 只返回主键及单号。 */
    @GetMapping("/options")
    @SaCheckPermission(value = {"order:task:query", "order:task:add", "order:task:assign"}, type = "admin")
    @Operation(summary = "选择任务关联的生产订单")
    public ResponseDTO<List<OrderTaskVO.Option>> queryOptions(@RequestParam(required = false) @Size(max = 64) String keyword,
            @RequestParam(required = false) @Positive Long id) {
        return ResponseDTO.ok(service.options(keyword, id));
    }

    /** 复核任务权限 -> 从统一审计提取动作摘要。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"order:task:query", "order:task:history"}, type = "admin")
    @Operation(summary = "查询订单任务历史")
    public ResponseDTO<List<OrderTaskVO.History>> queryHistory(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(service.history(id));
    }

    /** 查询授权行 -> 合并扩展列 -> 在写流前验证字段权限。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"order:task:query", "order:task:export"}, type = "admin")
    @Operation(summary = "导出订单任务")
    public void export(HttpServletResponse response,
            @Validated(PageParam.Filter.class) @ModelAttribute OrderTaskQueryDTO query) throws IOException {
        var data = service.exportRows(query);
        ExcelUtil.exportExcelWithDynamicColumns(response, "订单任务.xlsx", OrderTaskExcelVO.class,
                data.rows(), data.columns());
    }

    /** 验证请求和动作授权 -> 新建并指派订单任务 -> 返回任务主键。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:add", "order:task:assign"}, type = "admin")
    @Operation(summary = "新建并指派订单任务")
    public ResponseDTO<String> create(@Valid @RequestBody OrderTaskAddDTO input) {
        return ResponseDTO.ok(service.create(input).toString());
    }

    /** 验证请求和动作授权 -> 修改订单任务 -> 返回任务主键。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:update"}, type = "admin")
    @Operation(summary = "修改订单任务")
    public ResponseDTO<String> update(@Valid @RequestBody OrderTaskUpdateDTO input) {
        // 无变化返回空，成功通知只对实际保存的任务触发。
        var id = service.update(input);
        return ResponseDTO.ok(id == null ? null : id.toString());
    }

    /** 验证请求和动作授权 -> 改派订单任务 -> 返回任务主键。 */
    @PutMapping("/assignments")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:assign"}, type = "admin")
    @Operation(summary = "改派订单任务")
    public ResponseDTO<String> updateAssign(@Valid @RequestBody OrderTaskActionDTO.Assign input) {
        return ResponseDTO.ok(service.assign(input).toString());
    }

    /** 验证请求和动作授权 -> 接收订单任务 -> 返回任务主键。 */
    @PutMapping("/receipts")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:receive"}, type = "admin")
    @Operation(summary = "接收订单任务")
    public ResponseDTO<String> receive(@Valid @RequestBody OrderTaskActionDTO.Command input) {
        return ResponseDTO.ok(service.receive(input).toString());
    }

    /** 验证请求和动作授权 -> 完成订单任务 -> 返回任务主键。 */
    @PutMapping("/completions")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:complete"}, type = "admin")
    @Operation(summary = "完成订单任务")
    public ResponseDTO<String> updateComplete(@Valid @RequestBody OrderTaskActionDTO.Complete input) {
        return ResponseDTO.ok(service.complete(input).toString());
    }

    /** 验证请求和动作授权 -> 撤销订单任务 -> 返回任务主键。 */
    @PutMapping("/cancellations")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:cancel"}, type = "admin")
    @Operation(summary = "撤销订单任务")
    public ResponseDTO<String> updateCancel(@Valid @RequestBody OrderTaskActionDTO.Cancel input) {
        return ResponseDTO.ok(service.cancel(input).toString());
    }

    /** 验证请求和动作授权 -> 催办订单任务 -> 返回任务主键。 */
    @PutMapping("/reminders")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:remind"}, type = "admin")
    @Operation(summary = "催办订单任务")
    public ResponseDTO<String> sendReminder(@Valid @RequestBody OrderTaskActionDTO.Command input) {
        return ResponseDTO.ok(service.remind(input).toString());
    }

    /** 校验任务版本 -> 返回面料领料通知的来源和仓库。 */
    @GetMapping("/{id}/fabric-issues")
    @SaCheckPermission(value = {"order:task:query", "order:task:issue", "notice:fabric:query", "notice:fabric:add"}, type = "admin")
    @Operation(summary = "从订单任务转面料领料通知")
    public ResponseDTO<OrderTaskVO.Transfer> queryFabricIssue(@PathVariable @Positive Long id,
            @RequestParam @PositiveOrZero Integer version) {
        // 目标类别固定为面料。
        return ResponseDTO.ok(service.issue(id, version, NoticeKind.fabric));
    }

    /** 校验任务版本 -> 返回辅料领料通知的来源和仓库。 */
    @GetMapping("/{id}/accessory-issues")
    @SaCheckPermission(value = {"order:task:query", "order:task:issue", "notice:accessory:query", "notice:accessory:add"}, type = "admin")
    @Operation(summary = "从订单任务转辅料领料通知")
    public ResponseDTO<OrderTaskVO.Transfer> queryAccessoryIssue(@PathVariable @Positive Long id,
            @RequestParam @PositiveOrZero Integer version) {
        // 目标类别固定为辅料。
        return ResponseDTO.ok(service.issue(id, version, NoticeKind.accessory));
    }

    /** 校验任务版本 -> 只取生产单内已审核的可转报工。 */
    @GetMapping("/{id}/receipts")
    @SaCheckPermission(value = {"order:task:query", "order:task:receipt", "stock:selfin:query", "stock:selfin:add", "stock:selfin:transfer"}, type = "admin")
    @Operation(summary = "从订单任务转自制入库")
    public ResponseDTO<OrderTaskVO.Transfer> queryReceipt(@PathVariable @Positive Long id, @RequestParam @PositiveOrZero Integer version,
            @RequestParam(required = false) @Size(max = 100) String keyword) {
        // 关键词只用于缩小当前任务来源范围。
        return ResponseDTO.ok(service.receipt(id, version, keyword));
    }

    /** 复核任务版本 -> 整批设置默认办理仓库 -> 返回任务主键。 */
    @PutMapping("/batch/warehouses")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:warehouse"}, type = "admin")
    @Operation(summary = "批量设置任务办理仓库")
    public ResponseDTO<List<String>> updateWarehouses(@Valid @RequestBody OrderTaskActionDTO.Warehouses input) {
        // 由整批事务统一核验并更新。
        return ResponseDTO.ok(service.warehouses(input));
    }

    /** 验证任务版本 -> 本人整批接收 -> 返回已接收的任务主键。 */
    @PutMapping("/batch/receipts")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:receive"}, type = "admin")
    @Operation(summary = "批量接收订单任务")
    public ResponseDTO<List<String>> batchReceive(@Valid @RequestBody OrderTaskActionDTO.Batch input) {
        return ResponseDTO.ok(service.batchReceive(input));
    }

    /** 验证同节点、本人和完成说明权限 -> 完成整批任务。 */
    @PutMapping("/batch/completions")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:complete"}, type = "admin")
    @Operation(summary = "批量完成订单任务")
    public ResponseDTO<List<String>> batchComplete(@Valid @RequestBody OrderTaskActionDTO.BatchComplete input) {
        return ResponseDTO.ok(service.batchComplete(input));
    }

    /** 逐项复核管理范围 -> 催办当前责任人 -> 返回任务主键。 */
    @PutMapping("/batch/reminders")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:task:query", "order:task:remind"}, type = "admin")
    @Operation(summary = "批量催办订单任务")
    public ResponseDTO<List<String>> batchRemind(@Valid @RequestBody OrderTaskActionDTO.Batch input) {
        return ResponseDTO.ok(service.batchRemind(input));
    }
}
