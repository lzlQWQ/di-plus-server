package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockMonthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.web.bind.annotation.*;

/**
 * 成品月结及反月结，同一仓库按自然月独立推进。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/stock/month")
@RequiredArgsConstructor
@Tag(name = "成品月结报表")
@OperateLog(recordResponseData = false)
public class StockMonthController {
    /** 固定年月格式，拒绝无效年月及日期后缀。 */
    private static final String MONTH = "[1-9][0-9]{3}-(0[1-9]|1[0-2])";

    private final StockMonthService service;
    private final ResponseUtil responses;

    /** 成品锁月，每个仓库均复核整仓版本。 */
    @PostMapping("/locks")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query", "stock:month:lock"})
    @Operation(summary = "成品锁月")
    public ResponseDTO<Void> executeLock(@Valid @RequestBody Change change) {
        service.revise(change, false, StockMonthService.Revision.LOCK);
        return ResponseDTO.ok();
    }

    /** 成品解锁月份，每个仓库均复核整仓版本。 */
    @PostMapping("/unlocks")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query", "stock:month:unlock"})
    @Operation(summary = "成品解锁月份")
    public ResponseDTO<Void> executeUnlock(@Valid @RequestBody Change change) {
        service.revise(change, false, StockMonthService.Revision.UNLOCK);
        return ResponseDTO.ok();
    }

    /** 成品重算月结，每个仓库均复核整仓版本。 */
    @PostMapping("/recalculations")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query", "stock:month:recalculate"})
    @Operation(summary = "成品重算月结")
    public ResponseDTO<Void> executeRecalculate(@Valid @RequestBody Change change) {
        service.revise(change, false, StockMonthService.Revision.RECALCULATE);
        return ResponseDTO.ok();
    }

    /** 成品批量月结，每个仓库均复核整仓版本。 */
    @PostMapping("/batch-closures")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query", "stock:month:close", "stock:month:batchClose"})
    @Operation(summary = "成品批量月结")
    public ResponseDTO<Void> batchClose(@Valid @RequestBody StockMonthController.BatchClosure change) {
        service.batchClose(change.rows(), false);
        return ResponseDTO.ok();
    }

    /** 同月按仓提交版本，不接受客户端指定账簿。 */
    public record BatchClosure(@NotEmpty @Size(max = 30) List<@NotNull @Valid Change> rows) {}

    /** 月结明细查询共用仓库、期间及表头协议，整仓封账只接收 Change。 */
    @Getter
    @Setter
    @NoArgsConstructor
    public abstract static class MonthQuery extends PageParam {
        @NotNull @Positive
        private Long warehouseId;
        @NotBlank @Pattern(regexp = MONTH)
        private String month;
        @Size(max = 255)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String keyword;
        @Size(max = 255)
        private String color;
        /** 隐藏期末数量为零的批次。 */
        private Boolean hideZero;
        /** 独立备注只影响明细查排，不参与封账范围计算。 */
        @Size(max = 8192) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String noteFilter;
        /** 当前可见的备注列编码。 */
        @Size(max = 64)
        private String noteSort;
        /** 备注列排序方向。 */
        private Boolean noteAsc;

        /** 保留原分页边界，非空和单页上限沿用 PageParam。 */
        @Override @Min(1) @Max(1000000)
        public Long getPageNum() { return super.getPageNum(); }

        @Override @Min(1)
        public Long getPageSize() { return super.getPageSize(); }

        /** 初始化查询参数，表头条件随分页对象单独设置。 */
        protected MonthQuery(Long warehouseId, String month, int pageNum, int pageSize, String keyword,
                             String color, Boolean hideZero) {
            this.warehouseId = warehouseId;
            this.month = month;
            setPageNum((long) pageNum);
            setPageSize((long) pageSize);
            this.keyword = keyword;
            this.color = color;
            this.hideZero = hideZero;
        }
    }

    /** 成品可查询款号和可见的子款标签，定位主键不能作为筛选项。 */
    @Getter
    @Setter
    @NoArgsConstructor
    @PageParam.Headers({"warehouseName", "itemCode", "itemName", "brandName", "subItemCode", "subItemName",
            "batch", "binName", "unit", "po", "color", "size", "spec", "opening", "inbound", "outbound", "closing"})
    public static class Query extends MonthQuery {
        @Schema(description = "只查期初或期末为负的批次")
        private Boolean abnormalOnly;
        @Size(max = 255)
        private String size;
        @Size(max = 255)
        private String po;
        @Schema(description = "品牌名称模糊匹配", example = "春山") @Size(max = 255)
        private String brandName;
        @Schema(description = "子款号模糊匹配", example = "A01") @Size(max = 255)
        private String subItemCode;
        @Schema(description = "子款名模糊匹配", example = "短款") @Size(max = 255)
        private String subItemName;

        /** 保留原业务参数顺序。 */
        public Query(Long warehouseId, String month, int pageNum, int pageSize, String keyword, String color,
                     String size, String po, Boolean hideZero, String brandName, String subItemCode, String subItemName) {
            super(warehouseId, month, pageNum, pageSize, keyword, color, hideZero);
            this.size = size;
            this.po = po;
            this.brandName = brandName;
            this.subItemCode = subItemCode;
            this.subItemName = subItemName;
        }
    }

    /** 月结仅接受仓库、月份、整仓状态版本和是否连续补结。 */
    public record Change(@NotNull @Positive Long warehouseId, @NotBlank @Pattern(regexp = MONTH) String month,
            @NotNull @PositiveOrZero Integer version, Boolean catchUp) {}

    /** 月结批次备注按账簿、仓库和月份隔离，备注版本独立于封账版本。 */
    public record Note(@NotNull @Positive Long warehouseId, @NotBlank @Pattern(regexp = MONTH) String month,
            @NotNull @Positive Long lotId, @NotNull @Min(0) Integer version,
            @NotEmpty @Size(max = 100) @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions) {}

    /** 重新核验本仓、本月和当前成品批次。 */
    @PutMapping("/notes")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query"})
    @Operation(summary = "保存成品月结批次独立备注")
    public ResponseDTO<Void> updateNote(@Valid @RequestBody Note body) {
        service.saveNote(body, false);
        return ResponseDTO.ok();
    }

    /** 解析仓库筛选 -> 仅返回当前账号可查询的实际仓库。 */
    @GetMapping("/options/warehouseId")
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query"})
    @Operation(summary = "查询成品月结仓库选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam(required = false) @Size(max = 100) String keyword) {
        // 用已授权仓库名称和编码匹配。
        return ResponseDTO.ok(service.options(keyword));
    }

    /** 校验年月 -> 按流水重算授权批次 -> 返回当前封账状态和分页。 */
    @GetMapping("/page")
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query"})
    @Operation(summary = "查询成品月结报表和试算")
    public ResponseDTO<StockMonthVO.Page> queryPage(@Valid Query query) {
        // 本月允许试算，不能提前封账。
        return ResponseDTO.ok(service.page(query));
    }

    /** 按筛选查全量 -> 空数据返回业务错误，否则交由统一工具导出。 */
    @GetMapping("/exports")
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query", "stock:month:export"})
    @Operation(summary = "导出成品月结报表")
    public void exportExcel(@Valid Query query, HttpServletResponse response) throws IOException {
        // 在建立文件流之前复核导出权限。
        var sheet = service.export(query);
        if (sheet.rows().isEmpty()) {
            // 不生成空工作簿。
            responses.write(response, ResponseDTO.userErrorParam("当前仓库和月份没有可导出的成品记录"));
            return;
        }
        // 期间状态列使用统一授权模型，明细列已经过来源和当前页面双重校验。
        ExcelUtil.exportExcelWithDynamicColumns(response, "成品月结报表.xlsx", StockMonthExcelVO.class,
                sheet.rows(), sheet.columns());
    }

    /** 获得防重票据 -> 对整个仓库执行月结或连续补结。 */
    @PostMapping("/closures")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query", "stock:month:close"})
    @Operation(summary = "成品月结或连续补月结")
    public ResponseDTO<Void> createClosure(@Valid @RequestBody Change change) {
        // 全部期间成功后才返回。
        service.change(change, true);
        return ResponseDTO.ok();
    }

    /** 获得防重票据 -> 仅允许反结最后已结月。 */
    @PostMapping("/reversals")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query", "stock:month:reopen"})
    @Operation(summary = "成品反月结")
    public ResponseDTO<Void> createReversal(@Valid @RequestBody Change change) {
        // 反结不回写任何库存流水。
        service.change(change, false);
        return ResponseDTO.ok();
    }
}
