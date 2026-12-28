package com.diluxue.diplus.boot.module.business.sample.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SamplePlanDTO;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 独立试排权限只对样板排期开放，不扩大其他样衣入口的可调用路径。 */
@RestController
@RequestMapping("/admin/sample/schedule")
@RequiredArgsConstructor
@SaCheckLogin(type="admin")
@Tag(name="样板排期")
@OperateLog(recordResponseData=false)
public class SamplePlanController {
    private final SampleService service;

    /** 校验试算请求 -> 复核来源及字段 -> 仅返回各工序建议日期，不创建单据。 */
    @PostMapping("/plans")
    @SaCheckPermission(value={"sample:schedule:query","sample:schedule:plan"},type="admin")
    @Operation(summary="按工序顺序试排样板计划")
    public ResponseDTO<List<SampleService.PlannedDates>> previewPlan(@Valid @RequestBody SamplePlanDTO input) {
        // 业务范围及节点顺序均由服务层核验。
        return ResponseDTO.ok(service.plan(input));
    }
}
