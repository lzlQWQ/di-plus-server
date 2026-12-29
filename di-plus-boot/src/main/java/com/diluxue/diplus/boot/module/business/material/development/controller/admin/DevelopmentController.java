package com.diluxue.diplus.boot.module.business.material.development.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.material.development.domain.dto.*;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentVO;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentExcelVO;
import com.diluxue.diplus.boot.module.business.material.development.service.DevelopmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 面料开发单管理和审核。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/material/development")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "面料开发单")
@OperateLog(recordResponseData = false)
public class DevelopmentController {
    private final DevelopmentService service;

    /** 分页查询面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"material:development:query"}, type = "admin")
    @Operation(summary = "分页查询面料开发单")
    public ResponseDTO<PageResult<DevelopmentVO>> queryPage(@Valid @ModelAttribute DevelopmentQueryDTO input) {
        // 领域校验失败直接返回统一业务错误。
        return ResponseDTO.ok(service.queryPage(input));
    }

    /** 查看面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"material:development:query"}, type = "admin")
    @Operation(summary = "查看面料开发单")
    public ResponseDTO<DevelopmentVO> queryDetail(@PathVariable Long id) {
        // 领域校验失败直接返回统一业务错误。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 查看变更历史面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"material:development:query", "material:development:history"}, type = "admin")
    @Operation(summary = "查看变更历史面料开发单")
    public ResponseDTO<List<DevelopmentVO.History>> queryHistory(@PathVariable Long id) {
        // 领域校验失败直接返回统一业务错误。
        return ResponseDTO.ok(service.history(id));
    }

    /** 新增面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:add"}, type = "admin")
    @Operation(summary = "新增面料开发单")
    public ResponseDTO<String> create(@Valid @RequestBody DevelopmentAddDTO input) {
        // 领域校验失败直接返回统一业务错误。
        return ResponseDTO.ok(service.create(input));
    }

    /** 修改面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:update"}, type = "admin")
    @Operation(summary = "修改面料开发单")
    public ResponseDTO<Void> update(@Valid @RequestBody DevelopmentUpdateDTO input) {
        // 领域校验失败直接返回统一业务错误。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 审核面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @PutMapping("/approvals")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:approve"}, type = "admin")
    @Operation(summary = "审核面料开发单")
    public ResponseDTO<Void> executeApprove(@Valid @RequestBody DevelopmentActionDTO input) {
        // 领域校验失败直接返回统一业务错误。
        service.approve(input);
        return ResponseDTO.ok();
    }

    /** 撤审面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @PutMapping("/revocations")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:revoke"}, type = "admin")
    @Operation(summary = "撤审面料开发单")
    public ResponseDTO<Void> executeRevoke(@Valid @RequestBody DevelopmentActionDTO input) {
        // 领域校验失败直接返回统一业务错误。
        service.revoke(input);
        return ResponseDTO.ok();
    }

    /** 结案面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @PutMapping("/closures")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:close"}, type = "admin")
    @Operation(summary = "结案面料开发单")
    public ResponseDTO<Void> executeClose(@Valid @RequestBody DevelopmentActionDTO input) {
        // 领域校验失败直接返回统一业务错误。
        service.close(input);
        return ResponseDTO.ok();
    }

    /** 重开面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @PutMapping("/reopenings")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:reopen"}, type = "admin")
    @Operation(summary = "重开面料开发单")
    public ResponseDTO<Void> executeReopen(@Valid @RequestBody DevelopmentActionDTO input) {
        // 领域校验失败直接返回统一业务错误。
        service.reopen(input);
        return ResponseDTO.ok();
    }

    /** 导出全部匹配单据。复核条件 -> 取全部可见记录 -> 裁剪工作簿列。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"material:development:query", "material:development:export"}, type = "admin")
    @Operation(summary = "导出面料开发单")
    public void export(@Validated(PageParam.Filter.class) @ModelAttribute DevelopmentQueryDTO input,
            HttpServletResponse response) throws IOException {
        // 无数据时服务抛出业务错误，开流前终止。
        var data = service.exportRows(input);
        // 固定字段由通用导出工具按授权列裁剪。
        ExcelUtil.exportExcelWithDynamicColumns(response, "面料开发单.xlsx", DevelopmentExcelVO.class,
                data.rows(), data.columns());
    }
}
