package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMaterialMonthExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMaterialMonthVO;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockMonthController.Change;
import com.diluxue.diplus.boot.module.business.stock.service.StockMonthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.web.bind.annotation.*;

/**
 * 物料月结及反月结，同一仓库按自然月独立推进。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/stock/material-month")
@RequiredArgsConstructor
@Tag(name = "物料月结报表")
@OperateLog(recordResponseData = false)
public class StockMaterialMonthController {
    private final StockMonthService service;
    private final ResponseUtil responses;

    /** 物料锁月，每个仓库均复核整仓版本。 */
    @PostMapping("/locks")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:materialMonth:query", "basic:warehouse:query", "supply:inbound:inventory", "stock:materialMonth:lock"})
    @Operation(summary = "物料锁月")
    public ResponseDTO<Void> executeLock(@Valid @RequestBody Change change) {
        service.revise(change, true, StockMonthService.Revision.LOCK);
        return ResponseDTO.ok();
    }

    /** 物料解锁月份，每个仓库均复核整仓版本。 */
    @PostMapping("/unlocks")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:materialMonth:query", "basic:warehouse:query", "supply:inbound:inventory", "stock:materialMonth:unlock"})
    @Operation(summary = "物料解锁月份")
    public ResponseDTO<Void> executeUnlock(@Valid @RequestBody Change change) {
        service.revise(change, true, StockMonthService.Revision.UNLOCK);
        return ResponseDTO.ok();
    }

    /** 物料重算月结，每个仓库均复核整仓版本。 */
    @PostMapping("/recalculations")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:materialMonth:query", "basic:warehouse:query", "supply:inbound:inventory", "stock:materialMonth:recalculate"})
    @Operation(summary = "物料重算月结")
    public ResponseDTO<Void> executeRecalculate(@Valid @RequestBody Change change) {
        service.revise(change, true, StockMonthService.Revision.RECALCULATE);
        return ResponseDTO.ok();
    }

    /** 物料批量月结，每个仓库均复核整仓版本。 */
    @PostMapping("/batch-closures")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:materialMonth:query", "basic:warehouse:query", "supply:inbound:inventory", "stock:materialMonth:close", "stock:materialMonth:batchClose"})
    @Operation(summary = "物料批量月结")
    public ResponseDTO<Void> batchClose(@Valid @RequestBody StockMonthController.BatchClosure change) {
        service.batchClose(change.rows(), true);
        return ResponseDTO.ok();
    }

    /** 物料与成品单独授权，不允许客户端指定账簿。 */
    @PutMapping("/notes")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:materialMonth:query", "basic:warehouse:query", "supply:inbound:inventory"})
    @Operation(summary = "保存物料月结批次独立备注")
    public ResponseDTO<Void> updateNote(@Valid @RequestBody StockMonthController.Note body) {
        service.saveNote(body, true);
        return ResponseDTO.ok();
    }

    /** 仅接受物料报表实际展示的明细列，面辅料的来源权限在服务层逐行复核。 */
    @Getter
    @Setter
    @NoArgsConstructor
    @PageParam.Headers({"warehouseName", "category", "itemCode", "itemName", "batch", "binName", "unit",
            "color", "spec", "opening", "inbound", "outbound", "closing"})
    public static class MaterialQuery extends StockMonthController.MonthQuery {
        @Schema(description = "物料类别", example = "面料") @Pattern(regexp = "面料|辅料|")
        private String category;
        @Schema(description = "规格", example = "150cm") @Size(max = 255)
        private String spec;
        @Schema(description = "只查期初或期末为负的批次")
        private Boolean abnormalOnly;

        /** 保留原业务参数顺序。 */
        public MaterialQuery(Long warehouseId, String month, int pageNum, int pageSize, String keyword, String category,
                             String color, String spec, Boolean hideZero, Boolean abnormalOnly) {
            super(warehouseId, month, pageNum, pageSize, keyword, color, hideZero);
            this.category = category;
            this.spec = spec;
            this.abnormalOnly = abnormalOnly;
        }
    }

    /** 解析仓库筛选 -> 仅返回当前账号可查询的实际仓库。 */
    @GetMapping("/options/warehouseId")
    @SaCheckPermission(type = "admin", value = {"stock:materialMonth:query", "basic:warehouse:query", "supply:inbound:inventory"})
    @Operation(summary = "查询物料月结仓库选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam(required = false) @Size(max = 100) String keyword) {
        // 用已授权仓库名称和编码匹配。
        return ResponseDTO.ok(service.materialOptions(keyword));
    }

    /** 校验年月 -> 按流水重算授权批次 -> 返回当前封账状态和分页。 */
    @GetMapping("/page")
    @SaCheckPermission(type = "admin", value = {"stock:materialMonth:query", "basic:warehouse:query", "supply:inbound:inventory"})
    @Operation(summary = "查询物料月结报表和试算")
    public ResponseDTO<StockMaterialMonthVO.Page> queryPage(@ModelAttribute @Valid MaterialQuery query) {
        // 本月允许试算，不能提前封账。
        return ResponseDTO.ok(service.materialPage(query));
    }

    /** 按筛选查全量 -> 空数据返回业务错误，否则交由统一工具导出。 */
    @GetMapping("/exports")
    @SaCheckPermission(type = "admin", value = {"stock:materialMonth:query", "basic:warehouse:query", "supply:inbound:inventory", "stock:materialMonth:export"})
    @Operation(summary = "导出物料月结报表")
    public void exportExcel(@ModelAttribute @Valid MaterialQuery query, HttpServletResponse response) throws IOException {
        // 在建立文件流之前复核导出权限。
        var sheet = service.materialExport(query);
        if (sheet.rows().isEmpty()) {
            // 不生成空工作簿。
            responses.write(response, ResponseDTO.userErrorParam("当前仓库和月份没有可导出的物料记录"));
            return;
        }
        // 期间状态列使用统一授权模型，明细列已经过来源和当前页面双重校验。
        ExcelUtil.exportExcelWithDynamicColumns(response, "物料月结报表.xlsx", StockMaterialMonthExcelVO.class,
                sheet.rows(), sheet.columns());
    }

    /** 获得防重票据 -> 对整个仓库执行月结或连续补结。 */
    @PostMapping("/closures")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:materialMonth:query", "basic:warehouse:query", "supply:inbound:inventory", "stock:materialMonth:close"})
    @Operation(summary = "物料月结或连续补月结")
    public ResponseDTO<Void> createClosure(@Valid @RequestBody Change change) {
        // 全部期间成功后才返回。
        service.changeMaterial(change, true);
        return ResponseDTO.ok();
    }

    /** 获得防重票据 -> 仅允许反结最后已结月。 */
    @PostMapping("/reversals")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:materialMonth:query", "basic:warehouse:query", "supply:inbound:inventory", "stock:materialMonth:reopen"})
    @Operation(summary = "物料反月结")
    public ResponseDTO<Void> createReversal(@Valid @RequestBody Change change) {
        // 反结不回写任何库存流水。
        service.changeMaterial(change, false);
        return ResponseDTO.ok();
    }
}
