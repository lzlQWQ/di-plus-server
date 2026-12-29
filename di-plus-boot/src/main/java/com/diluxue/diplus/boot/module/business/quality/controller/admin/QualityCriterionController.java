package com.diluxue.diplus.boot.module.business.quality.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityCriterionDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityCriterionQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityCriterionExcelVO;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityCriterionVO;
import com.diluxue.diplus.boot.module.business.quality.service.QualityCriterionService;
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
 * 全公司共享检验项目，操作独立授权。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/quality/criterion")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "检验项目与工艺不良")
@OperateLog(recordResponseData = false)
public class QualityCriterionController {
    private final QualityCriterionService service;

    /** 查询可见参数，支持动态条件。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "quality:criterion:query", type = "admin")
    @Operation(summary = "查询检验项目与工艺不良")
    public ResponseDTO<PageResult<QualityCriterionVO>> queryPage(@Valid @ModelAttribute QualityCriterionQueryDTO query) {
        return ResponseDTO.ok(service.page(query));
    }

    /** 按主键读取参数。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "quality:criterion:query", type = "admin")
    @Operation(summary = "查看检验参数")
    public ResponseDTO<QualityCriterionVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(service.detail(id));
    }

    /** 面辅料检验选用项目、不良与级别，复核选择时的版本。 */
    @GetMapping("/{id}/selection")
    @SaCheckPermission(value = "quality:criterion:query", type = "admin")
    @Operation(summary = "选用启用的检验项目、值域或不良定义")
    public ResponseDTO<List<QualityCriterionVO>> querySelection(@PathVariable Long id, @RequestParam Integer version) {
        return ResponseDTO.ok(service.selection(id, version));
    }

    /** 复核参数范围，读取最近操作摘要。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"quality:criterion:query", "quality:criterion:history"}, type = "admin")
    @Operation(summary = "查看检验参数变更记录")
    public ResponseDTO<List<QualityCriterionVO.History>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.changes(id));
    }

    /** 保存一份新的参数。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:criterion:query", "quality:criterion:add"}, type = "admin")
    @Operation(summary = "新增检验参数")
    public ResponseDTO<Long> create(@Valid @RequestBody QualityCriterionDTO input) {
        return ResponseDTO.ok(service.create(input));
    }

    /** 仅更新选中参数的显式提交列。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:criterion:query", "quality:criterion:update"}, type = "admin")
    @Operation(summary = "修改检验参数")
    public ResponseDTO<Long> update(@Valid @RequestBody QualityCriterionDTO input) {
        return ResponseDTO.ok(service.update(input));
    }

    /** 停用前检查直接引用，启用时复核上级。 */
    @PutMapping("/status")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:criterion:query", "quality:criterion:status"}, type = "admin")
    @Operation(summary = "启停检验参数")
    public ResponseDTO<Long> updateStatus(@Valid @RequestBody QualityCriterionDTO.Status input) {
        return ResponseDTO.ok(service.status(input));
    }

    /** 按列表口径导出可见列。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"quality:criterion:query", "quality:criterion:export"}, type = "admin")
    @Operation(summary = "导出检验项目与工艺不良")
    public void export(@Validated(PageParam.Filter.class) @ModelAttribute QualityCriterionQueryDTO query,
                       HttpServletResponse response) throws IOException {
        var data = service.exportRows(query);
        ExcelUtil.exportExcelWithDynamicColumns(response, "检验项目与工艺不良.xlsx", QualityCriterionExcelVO.class,
                data.rows(), data.columns());
    }
}
