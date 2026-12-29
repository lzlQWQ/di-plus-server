package com.diluxue.diplus.boot.module.business.quality.workshop.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.dto.WorkshopDTO;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.dto.WorkshopQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.vo.WorkshopVO;
import com.diluxue.diplus.boot.module.business.quality.workshop.service.WorkshopService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 车间质检统一入口。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/quality/workshop")
@SaCheckLogin(type = "admin")
@Tag(name = "车间质检任务")
@OperateLog(recordResponseData = false)
@RequiredArgsConstructor
public class WorkshopController {
    private final WorkshopService service;

    /** 查询车间质检任务。校验入口权限和参数 -> 调用业务服务 -> 返回授权结果，异常由统一处理器响应。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"quality:workshop:query"}, type = "admin")
    @Operation(summary = "查询车间质检任务")
    public ResponseDTO<PageResult<WorkshopVO>> queryPage(@ModelAttribute @Valid WorkshopQueryDTO input) {
        // 由业务服务复核来源和本次操作。
        return ResponseDTO.ok(service.page(input));
    }

    /** 查看车间质检详情。校验入口权限和参数 -> 调用业务服务 -> 返回授权结果，异常由统一处理器响应。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"quality:workshop:query"}, type = "admin")
    @Operation(summary = "查看车间质检详情")
    public ResponseDTO<WorkshopVO> queryDetail(@PathVariable @Positive Long id) {
        // 由业务服务复核来源和本次操作。
        return ResponseDTO.ok(service.detail(id));
    }

    /** 查看车间质检变更记录。校验入口权限和参数 -> 调用业务服务 -> 返回授权结果，异常由统一处理器响应。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"quality:workshop:query", "quality:workshop:history"}, type = "admin")
    @Operation(summary = "查看车间质检变更记录")
    public ResponseDTO<List<WorkshopVO.History>> queryHistory(@PathVariable @Positive Long id) {
        // 由业务服务复核来源和本次操作。
        return ResponseDTO.ok(service.history(id));
    }

    /** 车间质检制单、款色及尺码汇总。校验入口权限和参数 -> 调用业务服务 -> 返回授权结果，异常由统一处理器响应。 */
    @GetMapping("/summary")
    @SaCheckPermission(value = {"quality:workshop:query", "quality:workshop:summary"}, type = "admin")
    @Operation(summary = "车间质检制单、款色及尺码汇总")
    public ResponseDTO<List<WorkshopVO>> querySummary(@ModelAttribute @Valid WorkshopQueryDTO input) {
        // 由业务服务复核来源和本次操作。
        return ResponseDTO.ok(service.summary(input));
    }

    /** 导出车间质检任务或汇总。校验入口权限和参数 -> 调用业务服务 -> 返回授权结果，异常由统一处理器响应。 */
    @GetMapping("/export")
    @SaCheckPermission(value = {"quality:workshop:query", "quality:workshop:export"}, type = "admin")
    @Operation(summary = "导出车间质检任务或汇总")
    public void exportExcel(@ModelAttribute @Valid WorkshopQueryDTO input, HttpServletResponse response) throws IOException {
        // 导出整组授权数据，拒绝截断。
        var sheet = service.workbook(input);
        // 同一报表可切换列表与分组视图。
        ExcelUtil.exportExcelWithDynamicColumns(response, "车间质检.xlsx", null, sheet.rows(), sheet.columns());
    }

    /** 车间质检扫码建单。校验入口权限和参数 -> 调用业务服务 -> 返回授权结果，异常由统一处理器响应。 */
    @PostMapping
    @SaCheckPermission(value = {"quality:workshop:query", "quality:workshop:add"}, type = "admin")
    @Operation(summary = "车间质检扫码建单")
    @RepeatSubmit
    public ResponseDTO<String> create(@RequestBody @Valid WorkshopDTO input) {
        // 由业务服务复核来源和本次操作。
        return ResponseDTO.ok(service.save(input, true));
    }

    /** 车间质检修改。校验入口权限和参数 -> 调用业务服务 -> 返回授权结果，异常由统一处理器响应。 */
    @PutMapping
    @SaCheckPermission(value = {"quality:workshop:query", "quality:workshop:update"}, type = "admin")
    @Operation(summary = "车间质检修改")
    @RepeatSubmit
    public ResponseDTO<String> update(@RequestBody @Valid WorkshopDTO input) {
        // 由业务服务复核来源和本次操作。
        return ResponseDTO.ok(service.save(input, false));
    }

    /** 车间质检委派。校验入口权限和参数 -> 调用业务服务 -> 返回授权结果，异常由统一处理器响应。 */
    @PutMapping("/assign")
    @SaCheckPermission(value = {"quality:workshop:query", "quality:workshop:assign"}, type = "admin")
    @Operation(summary = "车间质检委派")
    @RepeatSubmit
    public ResponseDTO<String> updateAssign(@RequestBody @Valid WorkshopDTO.Transition input) {
        // 由业务服务复核来源和本次操作。
        return ResponseDTO.ok(service.transition(input, WorkshopService.Action.assign));
    }

    /** 车间质检确认。校验入口权限和参数 -> 调用业务服务 -> 返回授权结果，异常由统一处理器响应。 */
    @PutMapping("/confirm")
    @SaCheckPermission(value = {"quality:workshop:query", "quality:workshop:confirm"}, type = "admin")
    @Operation(summary = "车间质检确认")
    @RepeatSubmit
    public ResponseDTO<String> updateConfirm(@RequestBody @Valid WorkshopDTO.Transition input) {
        // 由业务服务复核来源和本次操作。
        return ResponseDTO.ok(service.transition(input, WorkshopService.Action.confirm));
    }

    /** 车间质检生成结果。校验入口权限和参数 -> 调用业务服务 -> 返回授权结果，异常由统一处理器响应。 */
    @PutMapping("/result")
    @SaCheckPermission(value = {"quality:workshop:query", "quality:workshop:result"}, type = "admin")
    @Operation(summary = "车间质检生成结果")
    @RepeatSubmit
    public ResponseDTO<String> updateResult(@RequestBody @Valid WorkshopDTO.Transition input) {
        // 由业务服务复核来源和本次操作。
        return ResponseDTO.ok(service.transition(input, WorkshopService.Action.result));
    }

    /** 车间质检撤回上一步。校验入口权限和参数 -> 调用业务服务 -> 返回授权结果，异常由统一处理器响应。 */
    @PutMapping("/reverse")
    @SaCheckPermission(value = {"quality:workshop:query", "quality:workshop:reverse"}, type = "admin")
    @Operation(summary = "车间质检撤回上一步")
    @RepeatSubmit
    public ResponseDTO<String> updateReverse(@RequestBody @Valid WorkshopDTO.Transition input) {
        // 由业务服务复核来源和本次操作。
        return ResponseDTO.ok(service.transition(input, WorkshopService.Action.reverse));
    }

    /** 车间质检作废。校验入口权限和参数 -> 调用业务服务 -> 返回授权结果，异常由统一处理器响应。 */
    @PutMapping("/void")
    @SaCheckPermission(value = {"quality:workshop:query", "quality:workshop:void"}, type = "admin")
    @Operation(summary = "车间质检作废")
    @RepeatSubmit
    public ResponseDTO<String> updateVoid(@RequestBody @Valid WorkshopDTO.Transition input) {
        // 由业务服务复核来源和本次操作。
        return ResponseDTO.ok(service.transition(input, WorkshopService.Action.cancel));
    }
}
