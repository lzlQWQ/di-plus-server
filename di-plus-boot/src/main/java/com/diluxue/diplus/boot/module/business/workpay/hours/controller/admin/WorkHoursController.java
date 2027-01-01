package com.diluxue.diplus.boot.module.business.workpay.hours.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.dto.WorkHoursAddDTO;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.dto.WorkHoursUpdateDTO;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.dto.query.WorkHoursQueryDTO;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.vo.WorkHoursExcelVO;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.vo.WorkHoursVO;
import com.diluxue.diplus.boot.module.business.workpay.hours.service.WorkHoursService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 计时工单与工资选单。
 * @author Codex
 * @since 2026/12/31
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "生产执行·计时工单")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/workpay/hours")
public class WorkHoursController {

    private final WorkHoursService service;

    /** 计时工单·分页查询，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"workpay:hours:query"}, type = "admin")
    @Operation(summary = "计时工单·分页查询")
    public ResponseDTO<PageResult<WorkHoursVO>> queryPage(@Valid @ModelAttribute WorkHoursQueryDTO query) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 计时工单·查询详情，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"workpay:hours:query"}, type = "admin")
    @Operation(summary = "计时工单·查询详情")
    public ResponseDTO<WorkHoursVO> queryDetail(@PathVariable Long id) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 计时工单·新增，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"workpay:hours:query", "workpay:hours:add"}, type = "admin")
    @Operation(summary = "计时工单·新增")
    public ResponseDTO<String> create(@Valid @RequestBody WorkHoursAddDTO input) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.create(input));
    }

    /** 计时工单·修改，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"workpay:hours:query", "workpay:hours:update"}, type = "admin")
    @Operation(summary = "计时工单·修改")
    public ResponseDTO<Void> update(@Valid @RequestBody WorkHoursUpdateDTO input) {
        // 服务层处理来源、字段和状态校验。
        service.update(input);
        // 更新不回显受控数据，调用方重新读取当前版本。
        return ResponseDTO.ok();
    }

    /** 按在职员工、工资月和现有查看权限查询可转入工资的计时工单。 */
    @GetMapping("/payable")
    @SaCheckPermission(value = {"workpay:hours:query", "workpay:hours:pay", "workpay:sheet:query"}, type = "admin")
    @Operation(summary = "计时工单·查询可转工资工单")
    public ResponseDTO<PageResult<WorkHoursVO>> queryPayable(@Valid @ModelAttribute WorkHoursQueryDTO query) {
        // 仅供查询本次工资可用的未占用财核工单。
        return ResponseDTO.ok(service.payable(query));
    }

    /** 计时工单·审核，仅接受真实主键和读取版本。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @SaCheckPermission(value = {"workpay:hours:query", "workpay:hours:approve"}, type = "admin")
    @Operation(summary = "计时工单·审核")
    public ResponseDTO<Void> executeApprove(@Valid @RequestBody WorkHoursUpdateDTO.Action input) {
        // 操作类型由受控入口指定。
        service.transition(input, "approve");
        return ResponseDTO.ok();
    }

    /** 计时工单·撤审，仅接受真实主键和读取版本。 */
    @PutMapping("/revoke")
    @RepeatSubmit
    @SaCheckPermission(value = {"workpay:hours:query", "workpay:hours:revoke"}, type = "admin")
    @Operation(summary = "计时工单·撤审")
    public ResponseDTO<Void> executeRevoke(@Valid @RequestBody WorkHoursUpdateDTO.Action input) {
        // 操作类型由受控入口指定。
        service.transition(input, "revoke");
        return ResponseDTO.ok();
    }

    /** 计时工单·财核，仅接受真实主键和读取版本。 */
    @PutMapping("/finance")
    @RepeatSubmit
    @SaCheckPermission(value = {"workpay:hours:query", "workpay:hours:finance"}, type = "admin")
    @Operation(summary = "计时工单·财核")
    public ResponseDTO<Void> executeFinance(@Valid @RequestBody WorkHoursUpdateDTO.Action input) {
        // 操作类型由受控入口指定。
        service.transition(input, "finance");
        return ResponseDTO.ok();
    }

    /** 计时工单·撤销财核，仅接受真实主键和读取版本。 */
    @PutMapping("/unfinance")
    @RepeatSubmit
    @SaCheckPermission(value = {"workpay:hours:query", "workpay:hours:unfinance"}, type = "admin")
    @Operation(summary = "计时工单·撤销财核")
    public ResponseDTO<Void> executeUnfinance(@Valid @RequestBody WorkHoursUpdateDTO.Action input) {
        // 操作类型由受控入口指定。
        service.transition(input, "unfinance");
        return ResponseDTO.ok();
    }

    /** 计时工单·作废，仅接受真实主键和读取版本。 */
    @PutMapping("/void")
    @RepeatSubmit
    @SaCheckPermission(value = {"workpay:hours:query", "workpay:hours:void"}, type = "admin")
    @Operation(summary = "计时工单·作废")
    public ResponseDTO<Void> executeVoid(@Valid @RequestBody WorkHoursUpdateDTO.Action input) {
        // 操作类型由受控入口指定。
        service.transition(input, "void");
        return ResponseDTO.ok();
    }

    /** 计时工单·导出，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"workpay:hours:query", "workpay:hours:export"}, type = "admin")
    @Operation(summary = "计时工单·导出")
    public void export(@Valid @ModelAttribute WorkHoursQueryDTO query, HttpServletResponse response) throws IOException {
        // 服务层处理来源、字段和状态校验。
        var sheet = service.exportRows(query);
        // 固定列由统一字段注册裁剪，动态列按同次查询的授权布局追加。
        ExcelUtil.exportExcelWithDynamicColumns(response, "计时工单.xlsx", WorkHoursExcelVO.class, sheet.rows(), sheet.columns());
    }
}
