package com.diluxue.diplus.boot.module.business.srm.migration.controller.admin;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationAddDTO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.vo.SrmMigrationVO;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.srm.migration.service.SrmMigrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 供应商迁移预检、受控导入和旧衣智只读对账。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "供应商迁移及异常")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/srm/migration")
public class SrmMigrationController {
    private final SrmMigrationService service;

    /** 绑定参数 -> 查询迁移批次 -> 返回当前可见结果。 */
    @Operation(summary = "查询迁移批次")
    @GetMapping("/page")
    @SaCheckPermission(value = "srm:migration:query", type = "admin")
    public ResponseDTO<PageResult<SrmMigrationVO>> queryPage(@Valid @ModelAttribute SrmMigrationQueryDTO query) {
        // 服务内统一收敛记录权限并生成差异。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 绑定主键 -> 查看迁移差异 -> 返回当前可见结果。 */
    @Operation(summary = "查看迁移差异")
    @GetMapping("/{id}")
    @SaCheckPermission(value = "srm:migration:query", type = "admin")
    public ResponseDTO<SrmMigrationVO> queryDetail(@PathVariable Long id) {
        // 服务内统一收敛记录权限并生成差异。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 绑定参数 -> 登记并预检来源 -> 返回当前可见结果。 */
    @Operation(summary = "登记并预检来源")
    @PostMapping("/prechecks")
    @SaCheckPermission(value = "srm:migration:precheck", type = "admin")
    @RepeatSubmit
    public ResponseDTO<SrmMigrationVO> createPrecheck(@Valid @RequestBody SrmMigrationAddDTO input) {
        // 服务内统一收敛记录权限并生成差异。
        return ResponseDTO.ok(service.createPrecheck(input));
    }

    /** 绑定参数 -> 确认受控迁移 -> 返回当前可见结果。 */
    @Operation(summary = "确认受控迁移")
    @PostMapping("/confirmations")
    @SaCheckPermission(value = "srm:migration:import", type = "admin")
    @RepeatSubmit
    public ResponseDTO<SrmMigrationVO> createConfirmation(@Valid @RequestBody SrmMigrationUpdateDTO input) {
        // 服务内统一收敛记录权限并生成差异。
        return ResponseDTO.ok(service.createConfirmation(input));
    }

    /** 绑定参数 -> 重跑来源预检 -> 返回当前可见结果。 */
    @Operation(summary = "重跑来源预检")
    @PostMapping("/rechecks")
    @SaCheckPermission(value = "srm:migration:retry", type = "admin")
    @RepeatSubmit
    public ResponseDTO<SrmMigrationVO> createRecheck(@Valid @RequestBody SrmMigrationUpdateDTO input) {
        // 服务内统一收敛记录权限并生成差异。
        return ResponseDTO.ok(service.createRecheck(input));
    }

    /** 绑定参数 -> 说明并跳过异常行 -> 返回当前可见结果。 */
    @Operation(summary = "说明并跳过异常行")
    @PostMapping("/exclusions")
    @SaCheckPermission(value = "srm:migration:resolve", type = "admin")
    @RepeatSubmit
    public ResponseDTO<SrmMigrationVO> createExclusion(@Valid @RequestBody SrmMigrationUpdateDTO input) {
        // 服务内统一收敛记录权限并生成差异。
        return ResponseDTO.ok(service.createExclusion(input));
    }
}
