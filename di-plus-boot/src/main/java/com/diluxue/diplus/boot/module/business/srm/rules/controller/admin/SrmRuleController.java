package com.diluxue.diplus.boot.module.business.srm.rules.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmRuleQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmRuleAddDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmRuleActionDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmSettingsUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmSwitchUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmRuleVO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmSettingsVO;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * 分离试算、发布、重跑、组织及开关的公司配置入口。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "供应商评分与公司配置")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/srm/rules")
public class SrmRuleController {
    private final SrmRuleService rules;

    /** 检查独立操作权 -> 查询规则版本 -> 统一返回。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "srm:rules:query", type = "admin")
    @Operation(summary = "查询规则版本")
    public ResponseDTO<PageResult<SrmRuleVO>> queryPage(@Valid @ModelAttribute SrmRuleQueryDTO query) {
        // 查询规则版本，授权范围和版本校验由服务统一处理。
        return ResponseDTO.ok(rules.queryPage(query));
    }

    /** 检查独立操作权 -> 查看规则详情 -> 统一返回。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "srm:rules:query", type = "admin")
    @Operation(summary = "查看规则详情")
    public ResponseDTO<SrmRuleVO> queryDetail(@PathVariable Long id) {
        // 查看规则详情，授权范围和版本校验由服务统一处理。
        return ResponseDTO.ok(rules.queryDetail(id));
    }

    /** 检查独立操作权 -> 新增规则版本 -> 统一返回。 */
    @PostMapping
    @SaCheckPermission(value = "srm:rules:create", type = "admin")
    @Operation(summary = "新增规则版本")
    @RepeatSubmit
    public ResponseDTO<Long> create(@Valid @RequestBody SrmRuleAddDTO input) {
        // 新增规则版本，授权范围和版本校验由服务统一处理。
        return ResponseDTO.ok(rules.create(input));
    }

    /** 检查独立操作权 -> 试算规则影响 -> 统一返回。 */
    @PostMapping("/trial")
    @SaCheckPermission(value = "srm:rules:trial", type = "admin")
    @Operation(summary = "试算规则影响")
    @RepeatSubmit
    public ResponseDTO<SrmRuleVO> previewImpact(@Valid @RequestBody SrmRuleActionDTO input) {
        // 试算规则影响，授权范围和版本校验由服务统一处理。
        return ResponseDTO.ok(rules.trial(input));
    }

    /** 检查独立操作权 -> 发布并重算规则 -> 统一返回。 */
    @PutMapping("/publication")
    @SaCheckPermission(value = "srm:rules:publish", type = "admin")
    @Operation(summary = "发布并重算规则")
    @RepeatSubmit
    public ResponseDTO<SrmRuleVO> executePublication(@Valid @RequestBody SrmRuleActionDTO input) {
        // 发布并重算规则，授权范围和版本校验由服务统一处理。
        return ResponseDTO.ok(rules.publish(input));
    }

    /** 检查独立操作权 -> 重跑当前规则 -> 统一返回。 */
    @PutMapping("/recalculation")
    @SaCheckPermission(value = "srm:rules:rerun", type = "admin")
    @Operation(summary = "重跑当前规则")
    @RepeatSubmit
    public ResponseDTO<SrmRuleVO> executeRecalculation(@Valid @RequestBody SrmRuleActionDTO input) {
        // 重跑当前规则，授权范围和版本校验由服务统一处理。
        return ResponseDTO.ok(rules.rerun(input));
    }

    /** 检查独立操作权 -> 查询组织与业务开关 -> 统一返回。 */
    @GetMapping("/settings")
    @SaCheckPermission(value = "srm:rules:query", type = "admin")
    @Operation(summary = "查询组织与业务开关")
    public ResponseDTO<SrmSettingsVO> querySettings() {
        // 查询组织与业务开关，授权范围和版本校验由服务统一处理。
        return ResponseDTO.ok(rules.querySettings());
    }

    /** 检查独立操作权 -> 维护评分组织与周期 -> 统一返回。 */
    @PutMapping("/settings")
    @SaCheckPermission(value = "srm:rules:settings", type = "admin")
    @Operation(summary = "维护评分组织与周期")
    @RepeatSubmit
    public ResponseDTO<Void> updateSettings(@Valid @RequestBody SrmSettingsUpdateDTO input) {
        // 维护评分组织与周期，授权范围和版本校验由服务统一处理。
        rules.updateSettings(input);
        return ResponseDTO.ok();
    }

    /** 检查独立操作权 -> 调整公司业务开关 -> 统一返回。 */
    @PutMapping("/switches")
    @SaCheckPermission(value = "srm:rules:switch", type = "admin")
    @Operation(summary = "调整公司业务开关")
    @RepeatSubmit
    public ResponseDTO<Void> updateSwitches(@Valid @RequestBody SrmSwitchUpdateDTO input) {
        // 调整公司业务开关，授权范围和版本校验由服务统一处理。
        rules.updateSwitches(input);
        return ResponseDTO.ok();
    }
}
