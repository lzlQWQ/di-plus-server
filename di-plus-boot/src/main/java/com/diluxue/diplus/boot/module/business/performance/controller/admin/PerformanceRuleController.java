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

/** 岗位绩效与工龄奖管理端与受控开放平台入口。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/performance/rule")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "岗位绩效与工龄奖")
@OperateLog(recordResponseData = false)
public class PerformanceRuleController {
    private final PerformanceService service;

    /** 查询，绑定请求 -> 服务复核授权及范围 -> 返回授权数据。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"performance:rule:query"}, type = "admin")
    @Operation(summary = "岗位绩效与工龄奖·查询")
    public ResponseDTO<PageResult<PerformanceRuleVO>> queryPage(@Valid @ModelAttribute PerformanceRuleQueryDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.queryPageRule(input));
    }

    /** 查看详情，绑定请求 -> 服务复核授权及范围 -> 返回授权数据。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"performance:rule:query"}, type = "admin")
    @Operation(summary = "岗位绩效与工龄奖·查看详情")
    public ResponseDTO<PerformanceRuleVO> queryDetail(@PathVariable Long id) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.queryDetailRule(id));
    }

    /** 新建，绑定请求 -> 服务复核授权及范围 -> 返回处理单号对应的主键。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:rule:query", "performance:rule:add"}, type = "admin")
    @Operation(summary = "岗位绩效与工龄奖·新建")
    public ResponseDTO<Long> create(@Valid @RequestBody PerformanceRuleDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.createRule(input));
    }

    /** 修改，绑定请求 -> 服务复核授权及范围 -> 返回处理单号对应的主键。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:rule:query", "performance:rule:update"}, type = "admin")
    @Operation(summary = "岗位绩效与工龄奖·修改")
    public ResponseDTO<Long> update(@Valid @RequestBody PerformanceRuleDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.updateRule(input));
    }

    /** 审核，绑定请求 -> 服务复核授权及范围 -> 返回处理单号对应的主键。 */
    @PutMapping("/approvals")
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:rule:query", "performance:rule:approve"}, type = "admin")
    @Operation(summary = "岗位绩效与工龄奖·审核")
    public ResponseDTO<Long> executeApprove(@Valid @RequestBody PerformanceActionDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.approveRule(input));
    }

    /** 撤审，绑定请求 -> 服务复核授权及范围 -> 返回处理单号对应的主键。 */
    @PutMapping("/withdrawals")
    @RepeatSubmit
    @SaCheckPermission(value = {"performance:rule:query", "performance:rule:unapprove"}, type = "admin")
    @Operation(summary = "岗位绩效与工龄奖·撤审")
    public ResponseDTO<Long> executeUnapprove(@Valid @RequestBody PerformanceActionDTO input) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.unapproveRule(input));
    }

    /** 变更记录，绑定请求 -> 服务复核授权及范围 -> 返回授权数据。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"performance:rule:query", "performance:rule:history"}, type = "admin")
    @Operation(summary = "岗位绩效与工龄奖·变更记录")
    public ResponseDTO<List<PerformanceHistoryVO>> queryHistory(@PathVariable Long id) {
        // 由领域服务校验原单和字段权限。
        return ResponseDTO.ok(service.queryHistoryRule(id));
    }

    /** 导出，绑定请求 -> 服务复核授权及范围 -> 返回授权数据。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"performance:rule:query", "performance:rule:export"}, type = "admin")
    @Operation(summary = "岗位绩效与工龄奖·导出")
    public void export(@Validated(PageParam.Filter.class) @ModelAttribute PerformanceRuleQueryDTO input,
                       HttpServletResponse response) throws IOException {
        // 在打开响应前取得全部可导出固定列和扩展列。
        var rows = service.exportRule(input);
        // 统一工具负责中文文件名和权限表头。
        ExcelUtil.exportExcelWithDynamicColumns(response, "岗位绩效与工龄奖.xlsx", PerformanceRuleExcelVO.class,
                rows.rows(), rows.columns());
    }
}
