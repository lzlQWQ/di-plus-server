package com.diluxue.diplus.boot.module.business.attendance.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.attendance.domain.dto.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.vo.AttendanceRuleVO;
import com.diluxue.diplus.boot.module.business.attendance.service.AttendanceRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;

/** 考勤规则管理接口。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "考勤规则")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/attendance/rule")
public class AttendanceRuleController {
    private final AttendanceRuleService service;

    /** 复核接口权限 -> 分页查询考勤规则，失败由统一异常处理。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"attendance:rule:query"}, type = "admin")
    @Operation(summary = "分页查询考勤规则")
    public ResponseDTO<PageResult<AttendanceRuleVO>> queryPage(@Valid @ModelAttribute AttendanceRuleQueryDTO query) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 复核接口权限 -> 查看考勤规则，失败由统一异常处理。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"attendance:rule:query"}, type = "admin")
    @Operation(summary = "查看考勤规则")
    public ResponseDTO<AttendanceRuleVO> queryDetail(@PathVariable Long id) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 复核接口权限 -> 新增考勤规则，失败由统一异常处理。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"attendance:rule:query", "attendance:rule:add"}, type = "admin")
    @Operation(summary = "新增考勤规则")
    public ResponseDTO<Long> create(@Valid @RequestBody AttendanceRuleAddDTO input) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.create(input));
    }

    /** 复核接口权限 -> 修改考勤规则，失败由统一异常处理。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"attendance:rule:query", "attendance:rule:update"}, type = "admin")
    @Operation(summary = "修改考勤规则")
    public ResponseDTO<Long> update(@Valid @RequestBody AttendanceRuleUpdateDTO input) {
        // 领域服务校验范围及关联资料。
        return ResponseDTO.ok(service.update(input));
    }
}
