package com.diluxue.diplus.boot.module.business.automation.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.automation.domain.dto.AutomationUpdateDTO;
import com.diluxue.diplus.boot.module.business.automation.domain.vo.AutomationVO;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 仅管理端可访问的公司策略编辑入口。
 * @author Codex
 * @since 2026/12/28
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "公司自动化配置")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/automation")
public class AutomationController {
    private final AutomationService service;

    /** 查询权限 -> 服务按当前账号逐字段返回可见参数。 */
    @GetMapping
    @SaCheckPermission(value = "automation:query", type = "admin")
    @Operation(summary = "查看公司自动化配置")
    public ResponseDTO<AutomationVO> queryDetail() {
        return ResponseDTO.ok(service.queryDetail());
    }

    /** 查询权限 -> 服务按实际提交项分别校验启停、修改权限 -> 返回新版本。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "automation:query", type = "admin")
    @Operation(summary = "修改或启停公司自动化配置")
    public ResponseDTO<AutomationVO> update(@Valid @RequestBody AutomationUpdateDTO input) {
        return ResponseDTO.ok(service.update(input));
    }
}
