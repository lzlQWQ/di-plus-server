package com.diluxue.diplus.boot.module.business.cost.share.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.cost.share.domain.dto.CostShareQueryDTO;
import com.diluxue.diplus.boot.module.business.cost.share.domain.dto.CostShareUpdateDTO;
import com.diluxue.diplus.boot.module.business.cost.share.domain.vo.CostShareVO;
import com.diluxue.diplus.boot.module.business.cost.share.service.CostShareService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** 成本分摊。执行身份与应用授权均由原入口校验。 */
@RestController
@RequestMapping("/admin/cost/share")
@Tag(name = "成本分摊")
@OperateLog(recordResponseData = false)
@RequiredArgsConstructor
public class CostShareController {
    private final CostShareService service;
    private final PageWorkbook workbook;

    /** 复核原单及来源 -> 按项目主键导出已授权动态列。 */
    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出分摊项目动态列")
    @SaCheckPermission(value = {"cost:share:query", "cost:share:export"}, type = "admin")
    public void exportRowFields(@PathVariable @Positive Long id, @RequestParam String section,
                                HttpServletResponse response) throws IOException {
        // 原单复核行身份，工作簿只读取可见动态字段。
        var row = service.workbook(id, false);
        workbook.exportRows(PageModule.costShare, section, row, row.getVersion(), response);
    }

    /** 复核原单 -> 校验工作簿 -> 返回仅供草稿合并的字段补丁。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @Operation(summary = "预览分摊项目动态列导入")
    @SaCheckPermission(value = {"cost:share:query", "cost:share:update", "cost:share:import"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(
            @PathVariable @Positive Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        // 遵循原有明细工作簿协议，预览不写库。
        var row = service.workbook(id, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.costShare, section, row, row.getVersion(), file));
    }

    /** 校验条件 -> 返回分摊单列表。 */
    @GetMapping("/page")
    @Operation(summary = "分页查询成本分摊")
    @SaCheckPermission(value = "cost:share:query", type = "admin")
    public ResponseDTO<PageResult<CostShareVO>> queryPage(@Valid @ModelAttribute CostShareQueryDTO query) {
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 定位主单 -> 查询制造项目。 */
    @GetMapping("/{id}")
    @Operation(summary = "查询成本分摊详情")
    @SaCheckPermission(value = "cost:share:query", type = "admin")
    public ResponseDTO<CostShareVO> queryDetail(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /**
     * 查询同一核算修订在月末的归集金额。
     * 验证分摊单主键 -> 交由服务复核来源并归集 -> 返回已授权的制单项目。
     * @param id 已结转分摊单主键
     * @return 已归集项目，无制单时为空，来源失权时拒绝整次查询
     */
    @GetMapping("/{id}/allocations")
    @Operation(summary = "查询制单月末累计分摊")
    @SaCheckPermission(value = "cost:share:query", type = "admin")
    public ResponseDTO<List<CostShareVO.Project>> queryAllocations(@PathVariable @Positive Long id) {
        // 授权、范围、月份和精度由成本分摊服务统一控制。
        return ResponseDTO.ok(service.queryAllocations(id));
    }

    /** 校验待摊来源 -> 生成草稿。 */
    @PostMapping
    @Operation(summary = "生成待摊单")
    @SaCheckPermission(value = {"cost:share:query", "cost:share:add"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<String> create(@RequestBody @Valid CostShareUpdateDTO.Add body) {
        return ResponseDTO.ok(service.create(body).toString());
    }

    /** 校验版本 -> 修改备注及扩展 -> 返回执行结果。 */
    @PutMapping
    @Operation(summary = "成本分摊修改备注及扩展")
    @SaCheckPermission(value = {"cost:share:query", "cost:share:update"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> update(@RequestBody @Valid CostShareUpdateDTO.Edit body) {
        service.change(body, CostShareService.Action.UPDATE);
        return ResponseDTO.ok();
    }

    /** 校验版本 -> 追加项目 -> 返回执行结果。 */
    @PutMapping("/projects")
    @Operation(summary = "成本分摊追加项目")
    @SaCheckPermission(value = {"cost:share:query", "cost:share:append"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> addProjects(@RequestBody @Valid CostShareUpdateDTO.Append body) {
        service.change(body, CostShareService.Action.APPEND);
        return ResponseDTO.ok();
    }

    /** 校验版本 -> 重算 -> 返回执行结果。 */
    @PutMapping("/calculations")
    @Operation(summary = "成本分摊重算")
    @SaCheckPermission(value = {"cost:share:query", "cost:share:recalculate"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeRecalculate(@RequestBody @Valid CostShareUpdateDTO.Calculation body) {
        service.change(body, CostShareService.Action.RECALCULATE);
        return ResponseDTO.ok();
    }

    /** 校验版本 -> 费用调账 -> 返回执行结果。 */
    @PutMapping("/adjustments")
    @Operation(summary = "成本分摊费用调账")
    @SaCheckPermission(value = {"cost:share:query", "cost:share:adjust"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeAdjust(@RequestBody @Valid CostShareUpdateDTO.Adjustment body) {
        service.change(body, CostShareService.Action.ADJUST);
        return ResponseDTO.ok();
    }

    /** 校验版本 -> 审核 -> 返回执行结果。 */
    @PutMapping("/approvals")
    @Operation(summary = "成本分摊审核")
    @SaCheckPermission(value = {"cost:share:query", "cost:share:approve"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeApprove(@RequestBody @Valid CostShareUpdateDTO body) {
        service.change(body, CostShareService.Action.APPROVE);
        return ResponseDTO.ok();
    }

    /** 校验版本 -> 撤审 -> 返回执行结果。 */
    @PutMapping("/revocations")
    @Operation(summary = "成本分摊撤审")
    @SaCheckPermission(value = {"cost:share:query", "cost:share:revoke"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeRevoke(@RequestBody @Valid CostShareUpdateDTO body) {
        service.change(body, CostShareService.Action.REVOKE);
        return ResponseDTO.ok();
    }

    /** 校验版本 -> 结转 -> 返回执行结果。 */
    @PutMapping("/postings")
    @Operation(summary = "成本分摊结转")
    @SaCheckPermission(value = {"cost:share:query", "cost:share:post"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> executePost(@RequestBody @Valid CostShareUpdateDTO body) {
        service.change(body, CostShareService.Action.POST);
        return ResponseDTO.ok();
    }

    /** 校验版本 -> 冲销 -> 返回执行结果。 */
    @PutMapping("/reversals")
    @Operation(summary = "成本分摊冲销")
    @SaCheckPermission(value = {"cost:share:query", "cost:share:reverse"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeReverse(@RequestBody @Valid CostShareUpdateDTO body) {
        service.change(body, CostShareService.Action.REVERSE);
        return ResponseDTO.ok();
    }

    /** 校验版本 -> 作废 -> 返回执行结果。 */
    @PutMapping("/cancellations")
    @Operation(summary = "成本分摊作废")
    @SaCheckPermission(value = {"cost:share:query", "cost:share:cancel"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> executeCancel(@RequestBody @Valid CostShareUpdateDTO body) {
        service.change(body, CostShareService.Action.CANCEL);
        return ResponseDTO.ok();
    }
}
