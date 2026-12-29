package com.diluxue.diplus.boot.module.business.performance.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.performance.domain.dto.*;
import com.diluxue.diplus.boot.module.business.performance.domain.vo.*;
import com.diluxue.diplus.boot.module.business.performance.service.PerformanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderTaskVO;

/** 绩效与额外奖励管理端与受控开放平台入口。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/performance/account")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "绩效与额外奖励")
@OperateLog(recordResponseData = false)
public class PerformanceAccountController {
    private final PerformanceService service;

    /** 查询，绑定请求 -> 服务复核授权及范围 -> 返回授权数据。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"performance:account:query"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·查询")
    public ResponseDTO<PageResult<PerformanceAccountVO>> queryPage(@Valid @ModelAttribute PerformanceAccountQueryDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.queryPageAccount(input));
    }

    /** 查看详情，绑定请求 -> 服务复核授权及范围 -> 返回授权数据。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"performance:account:query"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·查看详情")
    public ResponseDTO<PerformanceAccountVO> queryDetail(@PathVariable Long id) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.queryDetailAccount(id));
    }

    /** 新增额外奖励，绑定请求 -> 服务复核授权及范围 -> 返回处理单号对应的主键。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:account:query", "performance:account:add"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·新增额外奖励")
    public ResponseDTO<Long> create(@Valid @RequestBody PerformanceAccountDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.createAccount(input));
    }

    /** 绑定奖励清单 -> 复核每行员工、月份和期次 -> 返回全部草稿主键。 */
    @PostMapping("/bonus-batches")
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:account:query", "performance:account:add", "performance:account:batchAdd"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·批量登记奖励")
    public ResponseDTO<List<String>> createBonusBatch(@Valid @RequestBody PerformanceAccountDTO.Batch input) {
        // 单批一笔事务，所有奖励仅登记为草稿。
        return ResponseDTO.ok(service.createBonusBatch(input));
    }

    /** 绑定任务清单 -> 校验每项来源 -> 按选择顺序返回生成的绩效单主键。 */
    @PostMapping("/generation-batches")
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:account:query", "performance:account:pending",
            "performance:account:generate", "performance:account:batchGenerate"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·批量生成绩效")
    public ResponseDTO<List<String>> generateBatch(@Valid @RequestBody PerformanceAccountDTO.Batch input) {
        // 复用领域服务原有节点校验和占用。
        return ResponseDTO.ok(service.generateBatch(input));
    }

    /** 绑定核算单版本清单 -> 逐单复核 -> 全部审核成功才提交。 */
    @PutMapping("/approval-batches")
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:account:query", "performance:account:approve",
            "performance:account:batchApprove"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·批量审核")
    public ResponseDTO<List<String>> executeApproveBatch(@Valid @RequestBody PerformanceActionDTO.Batch input) {
        // 只改变内部审核状态，绝不发起外部支付。
        return ResponseDTO.ok(service.approveBatch(input));
    }

    /** 修改，绑定请求 -> 服务复核授权及范围 -> 返回处理单号对应的主键。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:account:query", "performance:account:update"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·修改")
    public ResponseDTO<Long> update(@Valid @RequestBody PerformanceAccountDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.updateAccount(input));
    }

    /** 审核，绑定请求 -> 服务复核授权及范围 -> 返回处理单号对应的主键。 */
    @PutMapping("/approvals")
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:account:query", "performance:account:approve"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·审核")
    public ResponseDTO<Long> executeApprove(@Valid @RequestBody PerformanceActionDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.approveAccount(input));
    }

    /** 撤审，绑定请求 -> 服务复核授权及范围 -> 返回处理单号对应的主键。 */
    @PutMapping("/withdrawals")
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:account:query", "performance:account:unapprove"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·撤审")
    public ResponseDTO<Long> executeUnapprove(@Valid @RequestBody PerformanceActionDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.unapproveAccount(input));
    }

    /** 变更记录，绑定请求 -> 服务复核授权及范围 -> 返回授权数据。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"performance:account:query", "performance:account:history"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·变更记录")
    public ResponseDTO<List<PerformanceHistoryVO>> queryHistory(@PathVariable Long id) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.queryHistoryAccount(id));
    }

    /** 导出，绑定请求 -> 服务复核授权及范围 -> 返回授权数据。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"performance:account:query", "performance:account:export"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·导出")
    public void export(@Validated(PageParam.Filter.class) @ModelAttribute PerformanceAccountQueryDTO input,
                       HttpServletResponse response) throws IOException {
        // 在打开响应前取得全部可导出固定列和扩展列。
        var rows = service.exportAccount(input);
        // 统一工具负责中文文件名和权限表头。
        ExcelUtil.exportExcelWithDynamicColumns(response, "绩效与额外奖励.xlsx", PerformanceAccountExcelVO.class,
                rows.rows(), rows.columns());
    }

    /** 待核算，绑定请求 -> 服务复核授权及范围 -> 返回授权数据。 */
    @GetMapping("/pending")
    @SaCheckPermission(value = {"performance:account:query", "performance:account:pending"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·待核算")
    public ResponseDTO<PageResult<OrderTaskVO>> queryPending(@Valid @ModelAttribute PerformancePendingQueryDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.queryPendingAccount(input));
    }

    /** 生成绩效，绑定请求 -> 服务复核授权及范围 -> 返回处理单号对应的主键。 */
    @PostMapping("/generations")
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:account:query", "performance:account:generate"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·生成绩效")
    public ResponseDTO<Long> generate(@Valid @RequestBody PerformanceAccountDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.generateAccount(input));
    }

    /** 关单，绑定请求 -> 服务复核授权及范围 -> 返回处理单号对应的主键。 */
    @PostMapping("/closures")
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:account:query", "performance:account:close"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·关单")
    public ResponseDTO<Long> executeClose(@Valid @RequestBody PerformanceAccountDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.closeAccount(input));
    }

    /** 恢复，绑定请求 -> 服务复核授权及范围 -> 返回处理单号对应的主键。 */
    @PutMapping("/reopenings")
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:account:query", "performance:account:reopen"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·恢复")
    public ResponseDTO<Long> executeReopen(@Valid @RequestBody PerformanceActionDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.reopenAccount(input));
    }

    /** 删除，绑定请求 -> 服务复核授权及范围 -> 返回处理单号对应的主键。 */
    @PutMapping("/removals")
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:account:query", "performance:account:remove"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·删除")
    public ResponseDTO<Long> remove(@Valid @RequestBody PerformanceActionDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.removeAccount(input));
    }

    /** 删除日志，绑定请求 -> 服务复核授权及范围 -> 返回授权数据。 */
    @GetMapping("/deletions")
    @SaCheckPermission(value = {"performance:account:query", "performance:account:deleted"}, type = "admin")
    @Operation(summary = "绩效与额外奖励·删除日志")
    public ResponseDTO<PageResult<PerformanceAccountVO>> queryDeleted(@Valid @ModelAttribute PerformanceAccountQueryDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.queryDeletedAccount(input));
    }
}
