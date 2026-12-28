package com.diluxue.diplus.boot.module.business.progress.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.progress.domain.dto.PurchaseProgressUpdateDTO;
import com.diluxue.diplus.boot.module.business.progress.domain.dto.query.PurchaseProgressQueryDTO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressExcelVO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressVO;
import com.diluxue.diplus.boot.module.business.progress.service.PurchaseProgressService;
import com.diluxue.diplus.boot.module.business.progress.service.PurchaseProgressService.Action;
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
 * 按采购行跟进送货、收货、检验与入退库，单独记录复核，不改变业务单状态。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/order/purchase-progress")
@Tag(name = "采购明细进度报表")
@OperateLog(recordResponseData = false)
@RequiredArgsConstructor
public class PurchaseProgressController {
    private final PurchaseProgressService service;

    /** 按采购行筛选 -> 返回可见进度。 */
    @GetMapping("/page")
    @Operation(summary = "分页查询采购明细进度")
    @SaCheckPermission(value = "order:purchaseprogress:query", type = "admin")
    public ResponseDTO<PageResult<PurchaseProgressVO>> queryPage(@Valid @ModelAttribute PurchaseProgressQueryDTO query) {
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 按采购行主键查询 -> 展开有权限的采购执行记录。 */
    @GetMapping("/{id}")
    @Operation(summary = "查询采购进度详情与业务追溯")
    @SaCheckPermission(value = "order:purchaseprogress:query", type = "admin")
    public ResponseDTO<PurchaseProgressVO> queryDetail(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 查询来源 -> 按修订号倒序展示每次操作后的快照。 */
    @GetMapping("/{id}/history")
    @Operation(summary = "查询采购行跟进与复核历史")
    @SaCheckPermission(value = {"order:purchaseprogress:query", "order:purchaseprogress:history"}, type = "admin")
    public ResponseDTO<List<PurchaseProgressVO>> queryHistory(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(service.queryHistory(id));
    }

    /** 复核筛选 -> 导出全部匹配的可见列。 */
    @GetMapping("/exports")
    @Operation(summary = "导出采购明细进度")
    @SaCheckPermission(value = {"order:purchaseprogress:query", "order:purchaseprogress:export"}, type = "admin")
    public void exportExcel(@Validated(PageParam.Filter.class) @ModelAttribute PurchaseProgressQueryDTO query,
                            HttpServletResponse response) throws IOException {
        var sheet = service.export(query);
        ExcelUtil.exportExcelWithDynamicColumns(response, "采购明细进度.xlsx",
                PurchaseProgressExcelVO.class, sheet.rows(), sheet.columns());
    }

    /** 复核原单及事件版本 -> 批量记录采购跟进备注。 */
    @PostMapping("/remark")
    @Operation(summary = "批量记录采购跟进备注")
    @SaCheckPermission(value = {"order:purchaseprogress:query", "order:purchaseprogress:remark"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> updateRemarks(@Valid @RequestBody PurchaseProgressUpdateDTO body) {
        service.append(body, Action.NOTE);
        return ResponseDTO.ok();
    }

    /** 复核原单及事件版本 -> 批量复核采购明细进度。 */
    @PostMapping("/review")
    @Operation(summary = "批量复核采购明细进度")
    @SaCheckPermission(value = {"order:purchaseprogress:query", "order:purchaseprogress:review"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> markReviewed(@Valid @RequestBody PurchaseProgressUpdateDTO body) {
        service.append(body, Action.REVIEW);
        return ResponseDTO.ok();
    }

    /** 复核原单及事件版本 -> 批量撤销采购明细复核。 */
    @PostMapping("/unreview")
    @Operation(summary = "批量撤销采购明细复核")
    @SaCheckPermission(value = {"order:purchaseprogress:query", "order:purchaseprogress:unreview"}, type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> resetReview(@Valid @RequestBody PurchaseProgressUpdateDTO body) {
        service.append(body, Action.UNREVIEW);
        return ResponseDTO.ok();
    }
}
