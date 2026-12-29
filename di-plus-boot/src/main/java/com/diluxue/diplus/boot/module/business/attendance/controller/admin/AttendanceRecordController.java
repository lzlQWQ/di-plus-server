package com.diluxue.diplus.boot.module.business.attendance.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.attendance.domain.dto.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.vo.AttendanceRecordVO;
import com.diluxue.diplus.boot.module.business.attendance.service.AttendanceRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.attendance.constant.RecordStatus;

/** 考勤与人事管理接口。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "考勤与人事")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/attendance/record")
public class AttendanceRecordController {
    private final AttendanceRecordService service;

    /** 复核接口权限 -> 分页查询考勤与人事，失败由统一异常处理。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"attendance:record:query"}, type = "admin")
    @Operation(summary = "分页查询考勤与人事")
    public ResponseDTO<PageResult<AttendanceRecordVO>> queryPage(@Valid @ModelAttribute AttendanceRecordQueryDTO query) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 复核接口权限 -> 查看考勤与人事，失败由统一异常处理。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"attendance:record:query"}, type = "admin")
    @Operation(summary = "查看考勤与人事")
    public ResponseDTO<AttendanceRecordVO> queryDetail(@PathVariable Long id) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 复核接口权限 -> 新增考勤与人事，失败由统一异常处理。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"attendance:record:query", "attendance:record:add"}, type = "admin")
    @Operation(summary = "新增考勤与人事")
    public ResponseDTO<Long> create(@Valid @RequestBody AttendanceRecordAddDTO input) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.create(input));
    }

    /** 复核原单新增权限 -> 同事务逐人建单 -> 返回新增张数，任一失败全部回滚。 */
    @PostMapping("/batch")
    @RepeatSubmit
    @SaCheckPermission(value = {"attendance:record:query", "attendance:record:add"}, type = "admin")
    @Operation(summary = "批量新增考勤与人事")
    public ResponseDTO<Integer> createBatch(@Valid @RequestBody AttendanceRecordBatchAddDTO input) {
        // 逐人复核来源、字段及动态值，返回数量。
        return ResponseDTO.ok(service.createBatch(input));
    }

    /** 复核接口权限 -> 修改考勤与人事，失败由统一异常处理。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"attendance:record:query", "attendance:record:update"}, type = "admin")
    @Operation(summary = "修改考勤与人事")
    public ResponseDTO<Long> update(@Valid @RequestBody AttendanceRecordUpdateDTO input) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.update(input));
    }

    /** 复核接口权限 -> 审核考勤与人事，失败由统一异常处理。 */
    @PutMapping("/approval")
    @RepeatSubmit
    @SaCheckPermission(value = {"attendance:record:query", "attendance:record:approve"}, type = "admin")
    @Operation(summary = "审核考勤与人事")
    public ResponseDTO<Integer> executeApprove(@Valid @RequestBody AttendanceBatchDTO input) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.change(input, RecordStatus.APPROVED));
    }

    /** 复核接口权限 -> 撤审考勤与人事，失败由统一异常处理。 */
    @PutMapping("/reversal")
    @RepeatSubmit
    @SaCheckPermission(value = {"attendance:record:query", "attendance:record:reverse"}, type = "admin")
    @Operation(summary = "撤审考勤与人事")
    public ResponseDTO<Integer> executeReverse(@Valid @RequestBody AttendanceBatchDTO input) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.change(input, RecordStatus.PENDING));
    }

    /** 复核接口权限 -> 驳回考勤与人事，失败由统一异常处理。 */
    @PutMapping("/rejection")
    @RepeatSubmit
    @SaCheckPermission(value = {"attendance:record:query", "attendance:record:reject"}, type = "admin")
    @Operation(summary = "驳回考勤与人事")
    public ResponseDTO<Integer> executeReject(@Valid @RequestBody AttendanceBatchDTO input) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.change(input, RecordStatus.REJECTED));
    }

    /** 复核接口权限 -> 作废考勤与人事，失败由统一异常处理。 */
    @PutMapping("/cancellation")
    @RepeatSubmit
    @SaCheckPermission(value = {"attendance:record:query", "attendance:record:cancel"}, type = "admin")
    @Operation(summary = "作废考勤与人事")
    public ResponseDTO<Integer> executeCancel(@Valid @RequestBody AttendanceBatchDTO input) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.change(input, RecordStatus.CANCELLED));
    }

    /** 复核接口权限 -> 恢复考勤与人事，失败由统一异常处理。 */
    @PutMapping("/restoration")
    @RepeatSubmit
    @SaCheckPermission(value = {"attendance:record:query", "attendance:record:restore"}, type = "admin")
    @Operation(summary = "恢复考勤与人事")
    public ResponseDTO<Integer> executeRestore(@Valid @RequestBody AttendanceBatchDTO input) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.change(input, RecordStatus.RESTORED));
    }
}
