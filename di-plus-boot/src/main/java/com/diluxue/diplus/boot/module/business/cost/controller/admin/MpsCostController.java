package com.diluxue.diplus.boot.module.business.cost.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.reportnote.domain.dto.ReportNoteDTO;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.cost.domain.dto.MpsCostClosureDTO;
import com.diluxue.diplus.boot.module.business.cost.domain.dto.MpsCostQueryDTO;
import com.diluxue.diplus.boot.module.business.cost.domain.dto.MpsCostUpdateDTO;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostClosureVO;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostVO;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostExcelVO;
import com.diluxue.diplus.boot.module.business.cost.service.MpsCostClosureService;
import com.diluxue.diplus.boot.module.business.cost.service.MpsCostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 制单成本核算，确认和撤销均只追加内部核算记录。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/mps/cost")
@Tag(name = "制单成本核算")
@OperateLog(recordResponseData = false)
public class MpsCostController {
    private final MpsCostService service;
    private final MpsCostClosureService closures;

    /** 核验制单归属与备注版本 -> 仅保存已授权的独立动态备注。 */
    @PutMapping("/notes")
    @Operation(summary = "保存制单成本扩展备注")
    @SaCheckPermission(value = "mps:cost:query", type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> updateNote(@RequestBody @Valid ReportNoteDTO body) {
        service.saveNote(body);
        return ResponseDTO.ok();
    }

    /** 筛选可见制单 -> 返回已确认结果及其版本。 */
    @GetMapping("/page")
    @Operation(summary = "分页查询制单成本")
    @SaCheckPermission(value = "mps:cost:query", type = "admin")
    public ResponseDTO<PageResult<MpsCostVO>> queryPage(@Valid @ModelAttribute MpsCostQueryDTO query) {
        // 查询和导出统一权限和筛选
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 预览已审分摊归集，按制单主键及来源修订复核权限。 */
    @GetMapping("/{id}/allocations")
    @Operation(summary = "预览已审分摊归集")
    @SaCheckPermission(value = {"mps:cost:query", "mps:cost:allocation", "cost:share:query"}, type = "admin")
    public ResponseDTO<MpsCostClosureVO> queryAllocations(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(closures.queryAllocations(id));
    }

    /** 查询核算归集和结案历史，按制单主键及来源修订复核权限。 */
    @GetMapping("/{id}/closures")
    @Operation(summary = "查询核算归集和结案历史")
    @SaCheckPermission(value = {"mps:cost:query", "mps:cost:allocation", "cost:share:query", "mps:cost:history"}, type = "admin")
    public ResponseDTO<List<MpsCostClosureVO>> queryClosures(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(closures.queryHistory(id));
    }

    /** 采集分摊费用，按制单主键及来源修订复核权限。 */
    @PutMapping("/allocations")
    @Operation(summary = "采集分摊费用")
    @SaCheckPermission(value = {"mps:cost:query", "mps:cost:allocation", "cost:share:query", "mps:cost:aggregate"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeAggregation(@RequestBody @Valid MpsCostClosureDTO body) {
        closures.change(body, MpsCostClosureService.Action.COLLECTED);
        return ResponseDTO.ok();
    }

    /** 核算结案，按制单主键及来源修订复核权限。 */
    @PutMapping("/closures")
    @Operation(summary = "核算结案")
    @SaCheckPermission(value = {"mps:cost:query", "mps:cost:allocation", "cost:share:query", "mps:cost:close"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeClosing(@RequestBody @Valid MpsCostClosureDTO.Close body) {
        closures.change(body, MpsCostClosureService.Action.CLOSED);
        return ResponseDTO.ok();
    }

    /** 核算解结，按制单主键及来源修订复核权限。 */
    @PutMapping("/reopenings")
    @Operation(summary = "核算解结")
    @SaCheckPermission(value = {"mps:cost:query", "mps:cost:allocation", "cost:share:query", "mps:cost:reopen"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeReopening(@RequestBody @Valid MpsCostClosureDTO body) {
        closures.change(body, MpsCostClosureService.Action.REOPENED);
        return ResponseDTO.ok();
    }

    /** 复核来源 -> 返回实时试算与缺项。 */
    @GetMapping("/{id}")
    @Operation(summary = "查询制单成本试算与费用明细")
    @SaCheckPermission(value = "mps:cost:query", type = "admin")
    public ResponseDTO<MpsCostVO> queryDetail(@PathVariable @Positive Long id) {
        // 不使用前端回传业务金额
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 复核当前权限 -> 追溯历史确认和撤销。 */
    @GetMapping("/{id}/history")
    @Operation(summary = "查询制单成本核算历史")
    @SaCheckPermission(value = {"mps:cost:query", "mps:cost:history"}, type = "admin")
    public ResponseDTO<List<MpsCostVO>> queryHistory(@PathVariable @Positive Long id) {
        // 历史独立授权
        return ResponseDTO.ok(service.queryHistory(id));
    }

    /** 读取全部匹配项 -> 输出可见列和来源扩展列。 */
    @GetMapping("/exports")
    @Operation(summary = "导出制单成本")
    @SaCheckPermission(value = {"mps:cost:query", "mps:cost:export", "mps:order:export"}, type = "admin")
    public void exportExcel(@Validated(PageParam.Filter.class) @ModelAttribute MpsCostQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 数据源与分页共用同一核算结果
        var sheet = service.export(query);
        // 使用统一 Excel 输出和字段裁剪
        ExcelUtil.exportExcelWithDynamicColumns(response, "制单成本.xlsx", MpsCostExcelVO.class, sheet.rows(), sheet.columns());
    }

    /** 复查版本和试算依据 -> 追加确认事件。 */
    @PostMapping("/confirm")
    @Operation(summary = "确认制单成本")
    @SaCheckPermission(value = {"mps:cost:query", "mps:cost:confirm"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeConfirmation(@RequestBody @Valid MpsCostUpdateDTO body) {
        // 服务端重新试算并阻止缺项确认
        service.append(body, true);
        // 操作结果由历史回读
        return ResponseDTO.ok();
    }

    /** 核对有效版本 -> 追加撤销事件。 */
    @PostMapping("/revoke")
    @Operation(summary = "撤销制单成本确认")
    @SaCheckPermission(value = {"mps:cost:query", "mps:cost:revoke"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeRevocation(@RequestBody @Valid MpsCostUpdateDTO body) {
        // 撤销不改原有结果
        service.append(body, false);
        // 操作结果由历史回读
        return ResponseDTO.ok();
    }
}
