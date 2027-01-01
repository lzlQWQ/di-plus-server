package com.diluxue.diplus.boot.module.business.cutting.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.cutting.domain.dto.CuttingDTO;
import com.diluxue.diplus.boot.module.business.cutting.domain.dto.CuttingQueryDTO;
import com.diluxue.diplus.boot.module.business.cutting.domain.vo.CuttingVO;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 按动作独立授权，运营和开放平台共用领域校验。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/cutting/plan")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "裁剪计划与工票")
@OperateLog(recordResponseData = false)
public class CuttingController {
    private final CuttingService service;

    /** 按已审裁剪计划号筛选 -> 返回可供申购单使用的实裁超量。 */
    @GetMapping("/excesses")
    @SaCheckPermission(value = "cutting:plan:query", type = "admin")
    @Operation(summary = "查询已审核超裁来源")
    public ResponseDTO<List<CuttingService.Excess>> queryExcesses(@Valid @ModelAttribute CuttingDTO.Search input) {
        return ResponseDTO.ok(service.excesses(input.keyword()));
    }

    /** 接收查询 -> 按授权范围返回裁剪计划分页。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "cutting:plan:query", type = "admin")
    @Operation(summary = "查询裁剪计划分页")
    public ResponseDTO<PageResult<CuttingVO>> queryPage(@Valid @ModelAttribute CuttingQueryDTO input) {
        // 返回按当前用户裁剪的记录。
        return ResponseDTO.ok(service.page(input));
    }

    /** 接收查询 -> 按授权范围返回裁剪计划与工票详情。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "cutting:plan:query", type = "admin")
    @Operation(summary = "查询裁剪计划与工票详情")
    public ResponseDTO<CuttingVO> queryDetail(@PathVariable Long id,
            @RequestParam(required = false) Boolean crewDetails) {
        // 返回按当前用户裁剪的记录。
        return ResponseDTO.ok(service.detail(id, Boolean.TRUE.equals(crewDetails)));
    }

    /**
     * 查询一批可本地打印的裁剪工票。流程为校验计划和选票 -> 复核实时状态 -> 仅返回本批标签字段。
     * @param id 裁剪计划主键
     * @param input 预览时的计划版本和本次选中的工票主键
     * @return 按选择顺序返回标签。越权、重复、跨单或失效均整批拒绝。
     */
    @GetMapping("/{id}/ticket-labels")
    @SaCheckPermission(value = {"cutting:plan:query", "cutting:plan:print"}, type = "admin")
    @Operation(summary = "查询裁剪工票打印标签")
    public ResponseDTO<CuttingVO> queryTicketLabels(@PathVariable @Positive Long id, @Valid @ModelAttribute CuttingDTO.Labels input) {
        // 预览和打印前复核共用同一只读契约，服务端不触发发号、扫码或设备操作。
        return ResponseDTO.ok(service.ticketLabels(id, input));
    }

    /** 接收查询 -> 按授权范围返回裁剪可用来源。 */
    @GetMapping("/sources")
    @SaCheckPermission(value = "cutting:plan:query", type = "admin")
    @Operation(summary = "查询裁剪可用来源")
    public ResponseDTO<List<CuttingVO.Source>> querySources(@Valid @ModelAttribute CuttingDTO.Search input) {
        // 返回按当前用户裁剪的记录。
        return ResponseDTO.ok(service.sources(input));
    }

    /** 接收查询 -> 按授权范围返回已扫码有效工票。 */
    @GetMapping("/tickets")
    @SaCheckPermission(value = "cutting:plan:query", type = "admin")
    @Operation(summary = "查询已扫码有效工票")
    public ResponseDTO<List<CuttingService.Ticket>> queryTickets(@Valid @ModelAttribute CuttingDTO.Search input) {
        // 返回按当前用户裁剪的记录。
        return ResponseDTO.ok(service.tickets(input));
    }

    /** 校验输入 -> 同事务执行转裁剪计划并返回主单主键。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"cutting:plan:query", "cutting:plan:add"}, type = "admin")
    @Operation(summary = "转裁剪计划")
    public ResponseDTO<Long> create(@Valid @RequestBody CuttingDTO input) {
        // 保留独立业务动作和授权。
        return ResponseDTO.ok(service.create(input));
    }

    /** 校验批量授权及每行入参 -> 同事务逐行转入 -> 按提交顺序返回单据主键。 */
    @PostMapping("/batches")
    @RepeatSubmit
    @SaCheckPermission(value = {"cutting:plan:query", "cutting:plan:add", "cutting:plan:batch"}, type = "admin")
    @Operation(summary = "批量转裁剪计划")
    public ResponseDTO<List<String>> createBatch(@Valid @RequestBody CuttingDTO.Batch input) {
        // 整批共享一次请求号，逐张计划产生独立审计。
        return ResponseDTO.ok(service.createBatch(input));
    }

    /** 校验输入 -> 同事务执行修改并返回主单主键。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"cutting:plan:query", "cutting:plan:update"}, type = "admin")
    @Operation(summary = "修改裁剪草稿")
    public ResponseDTO<Long> update(@Valid @RequestBody CuttingDTO input) {
        // 保留独立业务动作和授权。
        return ResponseDTO.ok(service.update(input));
    }

    /** 校验输入 -> 同事务执行审核并扎包并返回主单主键。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @SaCheckPermission(value = {"cutting:plan:query", "cutting:plan:approve"}, type = "admin")
    @Operation(summary = "审核并扎包")
    public ResponseDTO<Long> executeApprove(@Valid @RequestBody CuttingDTO.Action input) {
        // 保留独立业务动作和授权。
        return ResponseDTO.ok(service.approve(input));
    }

    /** 校验输入 -> 同事务执行撤审并返回主单主键。 */
    @PutMapping("/unapprove")
    @RepeatSubmit
    @SaCheckPermission(value = {"cutting:plan:query", "cutting:plan:unapprove"}, type = "admin")
    @Operation(summary = "撤审")
    public ResponseDTO<Long> executeUnapprove(@Valid @RequestBody CuttingDTO.Action input) {
        // 保留独立业务动作和授权。
        return ResponseDTO.ok(service.unapprove(input));
    }

    /** 校验输入 -> 同事务执行作废并返回主单主键。 */
    @PutMapping("/void")
    @RepeatSubmit
    @SaCheckPermission(value = {"cutting:plan:query", "cutting:plan:void"}, type = "admin")
    @Operation(summary = "作废")
    public ResponseDTO<Long> executeVoidPlan(@Valid @RequestBody CuttingDTO.Action input) {
        // 保留独立业务动作和授权。
        return ResponseDTO.ok(service.voidPlan(input));
    }

    /** 校验输入 -> 同事务执行拆扎并返回主单主键。 */
    @PutMapping("/split")
    @RepeatSubmit
    @SaCheckPermission(value = {"cutting:plan:query", "cutting:plan:split"}, type = "admin")
    @Operation(summary = "拆扎")
    public ResponseDTO<Long> executeSplit(@Valid @RequestBody CuttingDTO.Action input) {
        // 保留独立业务动作和授权。
        return ResponseDTO.ok(service.split(input));
    }

    /** 校验输入 -> 同事务执行工票扫码并返回主单主键。 */
    @PutMapping("/scan")
    @RepeatSubmit
    @SaCheckPermission(value = {"cutting:plan:query", "cutting:plan:scan"}, type = "admin")
    @Operation(summary = "工票扫码")
    public ResponseDTO<Long> executeScan(@Valid @RequestBody CuttingDTO.Action input) {
        // 保留独立业务动作和授权。
        return ResponseDTO.ok(service.scan(input));
    }

    /** 校验输入 -> 同事务执行撤销扫码并返回主单主键。 */
    @PutMapping("/unscan")
    @RepeatSubmit
    @SaCheckPermission(value = {"cutting:plan:query", "cutting:plan:unscan"}, type = "admin")
    @Operation(summary = "撤销扫码")
    public ResponseDTO<Long> executeUnscan(@Valid @RequestBody CuttingDTO.Action input) {
        // 保留独立业务动作和授权。
        return ResponseDTO.ok(service.unscan(input));
    }

    /** 校验输入 -> 同事务执行登记异常卡并返回主单主键。 */
    @PutMapping("/exception")
    @RepeatSubmit
    @SaCheckPermission(value = {"cutting:plan:query", "cutting:plan:exception"}, type = "admin")
    @Operation(summary = "登记异常卡")
    public ResponseDTO<Long> markException(@Valid @RequestBody CuttingDTO.Action input) {
        // 保留独立业务动作和授权。
        return ResponseDTO.ok(service.exception(input));
    }

    /** 校验输入 -> 同事务执行恢复异常卡并返回主单主键。 */
    @PutMapping("/restore")
    @RepeatSubmit
    @SaCheckPermission(value = {"cutting:plan:query", "cutting:plan:restore"}, type = "admin")
    @Operation(summary = "恢复异常卡")
    public ResponseDTO<Long> executeRestore(@Valid @RequestBody CuttingDTO.Action input) {
        // 保留独立业务动作和授权。
        return ResponseDTO.ok(service.restore(input));
    }
}
