package com.diluxue.diplus.boot.module.business.quality.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityPlanDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityPlanExcelVO;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityPlanVO;
import com.diluxue.diplus.boot.module.business.quality.service.QualityPlanService;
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
 * 全公司共享检验版本，客户来源与动作独立授权。
 * @author Codex
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/quality/plan")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "品质参数与抽检方案")
@OperateLog(recordResponseData = false)
public class QualityPlanController {
    private final QualityPlanService service;

    /** 查询可见版本，支持动态条件。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "quality:plan:query", type = "admin")
    @Operation(summary = "查询品质参数与抽检方案")
    public ResponseDTO<PageResult<QualityPlanVO>> queryPage(@Valid @ModelAttribute QualityPlanQueryDTO query) {
        return ResponseDTO.ok(service.page(query));
    }

    /** 读取特定版本，包含已发布的历史记录。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "quality:plan:query", type = "admin")
    @Operation(summary = "查看检验方案版本")
    public ResponseDTO<QualityPlanVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(service.detail(id));
    }

    /** 复核方案范围，读取最近操作摘要。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"quality:plan:query", "quality:plan:history"}, type = "admin")
    @Operation(summary = "查看检验方案变更记录")
    public ResponseDTO<List<QualityPlanVO.History>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.changes(id));
    }

    /** 按送检日预览，保存检验单时再次确认。 */
    @GetMapping("/matches")
    @SaCheckPermission(value = "quality:plan:query", type = "admin")
    @Operation(summary = "预览送检日适用的检验方案")
    public ResponseDTO<QualityPlanVO> queryMatches(@Valid @ModelAttribute QualityPlanDTO.Match query) {
        return ResponseDTO.ok(service.preview(query));
    }

    /** 按字码查询初始档位。 */
    @GetMapping("/baselines")
    @SaCheckPermission(value = "quality:plan:query", type = "admin")
    @Operation(summary = "查看 AQL 基础抽检档位")
    public ResponseDTO<List<QualityPlanVO>> queryBaselines(@Valid @ModelAttribute QualityPlanDTO.Baseline query) {
        return ResponseDTO.ok(service.baselines(query));
    }

    /** 保存一份新的草稿。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:plan:query", "quality:plan:add"}, type = "admin")
    @Operation(summary = "新增检验方案草稿")
    public ResponseDTO<Long> create(@Valid @RequestBody QualityPlanDTO input) {
        return ResponseDTO.ok(service.create(input));
    }

    /** 在一个事务中复制已发布的客户要求，逐个创建草稿。 */
    @PostMapping("/copies")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:plan:query", "quality:plan:add"}, type = "admin")
    @Operation(summary = "批量复制客户检验要求")
    public ResponseDTO<List<String>> createCopies(@Valid @RequestBody QualityPlanDTO.Copies input) {
        return ResponseDTO.ok(service.copies(input));
    }

    /** 仅更新选中草稿的显式提交列。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:plan:query", "quality:plan:update"}, type = "admin")
    @Operation(summary = "修改检验方案草稿")
    public ResponseDTO<Long> update(@Valid @RequestBody QualityPlanDTO input) {
        return ResponseDTO.ok(service.update(input));
    }

    /** 检查同日冲突后冻结方案。 */
    @PutMapping("/publications")
    @RepeatSubmit
    @SaCheckPermission(value = {"quality:plan:query", "quality:plan:publish"}, type = "admin")
    @Operation(summary = "发布检验方案版本")
    public ResponseDTO<Long> updatePublish(@Valid @RequestBody QualityPlanDTO.Publish input) {
        return ResponseDTO.ok(service.publish(input));
    }

    /** 按列表口径导出可见列。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"quality:plan:query", "quality:plan:export"}, type = "admin")
    @Operation(summary = "导出品质参数与抽检方案")
    public void export(@Validated(PageParam.Filter.class) @ModelAttribute QualityPlanQueryDTO query,
                       HttpServletResponse response) throws IOException {
        var data = service.exportRows(query);
        ExcelUtil.exportExcelWithDynamicColumns(response, "品质参数与抽检方案.xlsx", QualityPlanExcelVO.class,
                data.rows(), data.columns());
    }
}
