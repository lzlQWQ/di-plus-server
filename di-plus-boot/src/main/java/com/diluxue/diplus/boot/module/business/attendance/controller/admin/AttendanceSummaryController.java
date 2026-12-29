package com.diluxue.diplus.boot.module.business.attendance.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.attendance.domain.dto.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.vo.AttendanceSummaryVO;
import com.diluxue.diplus.boot.module.business.attendance.service.AttendanceRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 日月考勤管理接口。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "日月考勤")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/attendance/summary")
public class AttendanceSummaryController {
    private final AttendanceRecordService service;

    /** 复核接口权限 -> 查询日月考勤，失败由统一异常处理。 */
    @GetMapping
    @SaCheckPermission(value = {"attendance:summary:query", "attendance:record:query", "attendance:rule:query"}, type = "admin")
    @Operation(summary = "查询日月考勤")
    public ResponseDTO<List<AttendanceSummaryVO>> queryMonth(@Valid @ModelAttribute AttendanceSummaryQueryDTO query) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.summary(query, false));
    }

    /** 复核接口权限 -> 考勤工资试算，失败由统一异常处理。 */
    @GetMapping("/salary")
    @SaCheckPermission(value = {"attendance:summary:query", "attendance:summary:salary", "attendance:record:query", "attendance:rule:query"}, type = "admin")
    @Operation(summary = "考勤工资试算")
    public ResponseDTO<List<AttendanceSummaryVO>> querySalary(@Valid @ModelAttribute AttendanceSummaryQueryDTO query) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.summary(query, true));
    }

    /** 检查冻结和来源权限 -> 按日或月锁定来源 -> 返回变更行数。 */
    @PutMapping("/freeze")
    @RepeatSubmit
    @SaCheckPermission(value = {"attendance:summary:query", "attendance:summary:freeze", "attendance:record:query", "attendance:rule:query"}, type = "admin")
    @Operation(summary = "冻结日月考勤")
    public ResponseDTO<Integer> executeFreeze(@Valid @RequestBody AttendanceFreezeUpdateDTO input) {
        // 冻结动作不接受客户端工时。
        return ResponseDTO.ok(service.changeFreeze(input, true));
    }

    /** 检查解冻和来源权限 -> 按版本解除冻结 -> 返回变更行数。 */
    @PutMapping("/release")
    @RepeatSubmit
    @SaCheckPermission(value = {"attendance:summary:query", "attendance:summary:release", "attendance:record:query", "attendance:rule:query"}, type = "admin")
    @Operation(summary = "解除日月考勤冻结")
    public ResponseDTO<Integer> executeRelease(@Valid @RequestBody AttendanceFreezeUpdateDTO input) {
        // 月解冻不改变各日冻结状态。
        return ResponseDTO.ok(service.changeFreeze(input, false));
    }
}
