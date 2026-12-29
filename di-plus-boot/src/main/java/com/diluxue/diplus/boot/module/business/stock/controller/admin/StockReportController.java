package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 库存台账、收发存及预警。授权码由报表类型确定，所有入口在服务层复核。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/stock/{kind:tool|consume|finished|summary|report|warning}")
@SaCheckLogin(type = "admin")
@RequiredArgsConstructor
@Tag(name = "库存报表")
@OperateLog(recordResponseData = false)
public class StockReportController {
    /** 截止秒沿用上海业务时间，不接收时区、毫秒及会滚入次日的 24 时。 */
    private static final String END_TIME_PATTERN = "(?:[01][0-9]|2[0-3]):[0-5][0-9]:[0-5][0-9]";
    private final StockReportService service;
    private final ResponseUtil responses;

    /** 执行流程：校验筛选字段 -> 在授权批次内汇总或下钻 -> 分页。 */
    @GetMapping("/page")
    @Operation(summary = "查询库存报表或分组批次")
    public ResponseDTO<StockReportVO.Page> queryPage(@PathVariable StockReportKind kind, @Valid Query query) {
        return ResponseDTO.ok(service.page(kind, query));
    }

    /** 执行流程：重新确认批次可见性 -> 按过账时间查看变动和当时余额。 */
    @GetMapping("/events")
    @Operation(summary = "查询库存批次过账流水")
    public ResponseDTO<StockReportVO.Events> queryEvents(@PathVariable StockReportKind kind,
            @RequestParam @Positive Long lotId, @RequestParam @Min(1) @Max(1000000) int pageNum,
            @RequestParam @Min(1) @Max(500) int pageSize, @RequestParam(required = false) LocalDate dateStart,
            @RequestParam(required = false) LocalDate dateEnd,
            @RequestParam(required = false) @Pattern(regexp = END_TIME_PATTERN, message = "截止时刻应为 HH:mm:ss") String endTime) {
        return ResponseDTO.ok(service.events(kind, lotId, pageNum, pageSize, dateStart, dateEnd, endTime));
    }

    /** 执行流程：核对查看权及授权仓库 -> 匹配仓库编码或名称。 */
    @GetMapping("/options/warehouseId")
    @Operation(summary = "查询库存报表的可选仓库")
    public ResponseDTO<List<SelectOptionVO>> queryWarehouses(@PathVariable StockReportKind kind,
            @RequestParam(required = false) @Size(max = 100) String keyword) {
        return ResponseDTO.ok(service.options(kind, keyword));
    }

    /** 执行流程：复核导出操作 -> 重用列表筛选和字段裁剪 -> 按报表类型输出工作簿。 */
    @GetMapping("/exports")
    @Operation(summary = "导出库存报表、分组批次或单批次流水")
    public void exportExcel(@PathVariable StockReportKind kind, @Valid Query query,
            @RequestParam(required = false) @Positive Long lotId, HttpServletResponse response)
            throws IOException {
        if (lotId != null) {
            if (query.noteFilter() != null || query.noteSort() != null || query.noteAsc() != null
                    || query.headerSort() != null || query.headerFilters() != null && !query.headerFilters().isEmpty()) {
                responses.write(response, ResponseDTO.userErrorParam("批次流水不接受报表或批次表头条件"));
                return;
            }
            var events = service.exportEvents(kind, lotId, query.dateStart(), query.dateEnd(), query.endTime());
            if (events.rows().isEmpty()) {
                responses.write(response, ResponseDTO.userErrorParam("该批次在当前期间内没有可导出的流水"));
                return;
            }
            ExcelUtil.exportExcelWithDynamicColumns(response, kind.title + "·批次流水.xlsx", null, events.rows(),
                    StockReportExcelVO.eventColumns(events.columns(), events.rows()));
            return;
        }
        var sheet = service.export(kind, query);
        if (sheet.rows().isEmpty()) {
            responses.write(response, ResponseDTO.userErrorParam("当前筛选条件下没有可导出的库存记录"));
            return;
        }
        var rows = sheet.rows().stream().map(StockReportExcelVO::of).toList();
        var columns = new ArrayList<>(StockReportExcelVO.withArchives(StockReportExcelVO.columns(sheet.columns(), rows),
                sheet.extensionColumns(), sheet.rows(), row -> row.extensions));
        columns.addAll(sheet.noteColumns());
        ExcelUtil.exportExcelWithDynamicColumns(response, kind.title + ".xlsx", null, rows, columns);
    }

    /** 成品台账的批量编辑逐条提交各自的版本与修改，禁止传入整组广播值。 */
    public record Change(@NotNull @Positive Long lotId, @NotNull @Min(0) Integer version,
            @NotEmpty @Size(max = 100) @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions) {}

    /** 只接受批次主键和独立备注版本，不接受汇总金额或档案字段。 */
    public record Note(@NotNull @Positive Long lotId, @Positive Long groupKey, @NotNull @Min(0) Integer version,
            @NotEmpty @Size(max = 100) @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions,
            @Size(min = 1, max = 99) @AuditField(policy = AuditFieldPolicy.IGNORE) List<@NotNull @Valid Change> additional) {
        public Note(Long lotId, Long groupKey, Integer version, Map<String, List<String>> extensions) {
            this(lotId, groupKey, version, extensions, null);
        }
    }

    /** 各报表分开鉴权，只能对可下钻的真实批次保存。 */
    @PutMapping("/notes")
    @RepeatSubmit
    @Operation(summary = "保存库存批次独立备注")
    public ResponseDTO<Void> updateNote(@PathVariable StockReportKind kind, @Valid @RequestBody Note body) {
        service.saveNote(kind, body);
        return ResponseDTO.ok();
    }

    /** groupKey 由已授权的汇总行提供，服务端按相同条件重新确定成员。收发存日期含首尾。 */
    public record Query(@Min(1) @Max(1000000) int pageNum, @Min(1) @Max(500) int pageSize,
            @Size(max = 255) String keyword, @Positive Long warehouseId, @Size(max = 10) String category,
            @Size(max = 255) String color, @Size(max = 255) String size, @Size(max = 255) String spec,
            @Size(max = 255) String po, Boolean hideZero, @Size(max = 10) String warningStatus,
            LocalDate dateStart, LocalDate dateEnd, @Positive Long groupKey,
            @Schema(description = "品牌名称模糊匹配", example = "春山") @Size(max = 255) String brandName,
            @Schema(description = "子款号模糊匹配", example = "A01") @Size(max = 255) String subItemCode,
            @Schema(description = "子款名模糊匹配", example = "短款") @Size(max = 255) String subItemName,
            @AuditField(policy = AuditFieldPolicy.IGNORE) @Valid @Size(max = 64)
            List<PageParam.@NotNull HeaderFilter> headerFilters, @Valid PageParam.HeaderSort headerSort,
            @Size(max = 8192) @AuditField(policy = AuditFieldPolicy.IGNORE) String noteFilter,
            @Size(max = 64) String noteSort, Boolean noteAsc,
            @Schema(description = "收发存结束日的截止时刻，含该秒，省略时取日末", example = "16:30:00")
            @Pattern(regexp = END_TIME_PATTERN, message = "截止时刻应为 HH:mm:ss") String endTime) {
        /** 反查与通用表头不查询独立备注。 */
        public Query(int pageNum, int pageSize, String keyword, Long warehouseId, String category, String color,
                     String size, String spec, String po, Boolean hideZero, String warningStatus, LocalDate dateStart,
                     LocalDate dateEnd, Long groupKey, String brandName, String subItemCode, String subItemName,
                     List<PageParam.HeaderFilter> headerFilters, PageParam.HeaderSort headerSort) {
            this(pageNum, pageSize, keyword, warehouseId, category, color, size, spec, po, hideZero, warningStatus,
                    dateStart, dateEnd, groupKey, brandName, subItemCode, subItemName, headerFilters, headerSort, null, null, null, null);
        }
        /** 款号反查和原有查询不带表头条件。 */
        public Query(int pageNum, int pageSize, String keyword, Long warehouseId, String category, String color,
                     String size, String spec, String po, Boolean hideZero, String warningStatus, LocalDate dateStart,
                     LocalDate dateEnd, Long groupKey, String brandName, String subItemCode, String subItemName) {
            this(pageNum, pageSize, keyword, warehouseId, category, color, size, spec, po, hideZero, warningStatus,
                    dateStart, dateEnd, groupKey, brandName, subItemCode, subItemName, null, null);
        }
    }
}
