package com.diluxue.diplus.boot.module.business.finance.monthcost.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.finance.monthcost.domain.vo.MonthCostExcelVO;
import com.diluxue.diplus.boot.module.business.finance.monthcost.domain.vo.MonthCostVO;
import com.diluxue.diplus.boot.module.business.finance.monthcost.service.MonthCostService;
import com.diluxue.diplus.boot.module.business.finance.monthcost.service.MonthCostService.Action;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.web.bind.annotation.*;

/**
 * 对两种已授权数量账簿进行批次成本盘点。状态操作不接受客户端数量和金额。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/finance/month-cost")
@RequiredArgsConstructor
@Tag(name = "成本盘点与金额月结")
@OperateLog(recordResponseData = false)
public class MonthCostController {
    private static final String MONTH = "[1-9][0-9]{3}-(0[1-9]|1[0-2])";
    private static final String BOOK = "material|finished";
    private final MonthCostService service;
    private final ResponseUtil responses;

    /** 查询条件不足时不允许跨仓或混合账簿查询。 */
    @Getter
    @Setter
    @PageParam.Headers(value = {"itemCode", "batch", "opening", "inbound", "outbound", "closing",
            "openingAmount", "price", "amount", "difference", "inboundAmount", "weightedPrice",
            "weightedOutboundAmount"}, resource = "financeMonthCost")
    public static class Query extends PageParam {
        @NotBlank @Pattern(regexp = BOOK)
        private String book;
        @NotNull @Positive
        private Long warehouseId;
        @NotBlank @Pattern(regexp = MONTH)
        private String month;
        @Size(max = 8192) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String noteFilter;
        @Size(max = 64)
        private String noteSort;
        private Boolean noteAsc;
        @Override @Min(1) @Max(1000000)
        public Long getPageNum() { return super.getPageNum(); }
        @Override @Min(1)
        public Long getPageSize() { return super.getPageSize(); }
    }

    /** 状态变更必须同时匹配两个账簿的版本。 */
    @Getter
    @Setter
    public static class Change {
        @NotBlank @Pattern(regexp = BOOK)
        private String book;
        @NotNull @Positive
        private Long warehouseId;
        @NotBlank @Pattern(regexp = MONTH)
        private String month;
        @NotNull @PositiveOrZero
        private Integer version;
        @NotNull @PositiveOrZero
        private Integer stockVersion;
    }

    /** 月成本单价和财务核定入库成本可分别补录，期末金额、加权单价及出库金额始终由服务端计算。 */
    public record Price(@SerializeAsString @NotNull @Positive Long lotId,
                        @PositiveOrZero @Digits(integer = 12, fraction = 4) BigDecimal price,
                        @PositiveOrZero @Digits(integer = 20, fraction = 2) BigDecimal inboundAmount) {}

    /** 修改仅接收本次实际发生调价的批次。 */
    @Getter
    @Setter
    public static class Adjustment extends Change {
        @NotEmpty @Size(max = 500) @Valid @AuditField(policy = AuditFieldPolicy.IGNORE)
        private List<@NotNull Price> prices;
    }

    /** 备注使用独立版本，不能改变结账结果。 */
    @Getter
    @Setter
    public static class Note extends Change {
        @NotNull @Positive
        private Long lotId;
        @NotNull @PositiveOrZero
        private Integer noteVersion;
        @NotEmpty @Size(max = 100) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> extensions;
    }

    /** 复核授权来源并返回筛选汇总。 */
    @GetMapping("/page")
    @SaCheckPermission(type = "admin", value = {"finance:monthCost:query", "basic:warehouse:query"})
    @Operation(summary = "查询成本盘点与金额汇总")
    public ResponseDTO<MonthCostVO.Period> queryPage(@ModelAttribute @Valid Query query) {
        return ResponseDTO.ok(service.page(query));
    }

    /** 使用同一查询条件导出全部可见行。 */
    @GetMapping("/exports")
    @SaCheckPermission(type = "admin", value = {"finance:monthCost:query", "basic:warehouse:query", "finance:monthCost:export"})
    @Operation(summary = "导出成本盘点与金额月结")
    public void exportExcel(@ModelAttribute @Valid Query query, HttpServletResponse response) throws IOException {
        var sheet = service.export(query);
        if (sheet.rows().isEmpty()) {
            responses.write(response, ResponseDTO.userErrorParam("没有可导出的成本盘点明细"));
            return;
        }
        ExcelUtil.exportExcelWithDynamicColumns(response, "成本盘点与金额月结.xlsx", MonthCostExcelVO.class,
                sheet.rows(), sheet.columns());
    }

    /** 保存整批调价，对整仓重算期末金额。 */
    @PutMapping("/prices")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"finance:monthCost:query", "basic:warehouse:query", "finance:monthCost:adjust"})
    @Operation(summary = "调整批次月成本单价")
    public ResponseDTO<Void> executeAdjust(@Valid @RequestBody Adjustment body) {
        service.change(body, Action.ADJUST);
        return ResponseDTO.ok();
    }

    /** 独立备注不改变库存或财务版本。 */
    @PutMapping("/notes")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"finance:monthCost:query", "basic:warehouse:query"})
    @Operation(summary = "保存成本盘点批次备注")
    public ResponseDTO<Void> updateNote(@Valid @RequestBody Note body) {
        service.note(body);
        return ResponseDTO.ok();
    }

    /** 盘点审核，仅按完整仓库执行。 */
    @PostMapping("/approvals")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"finance:monthCost:query", "basic:warehouse:query", "finance:monthCost:approve"})
    @Operation(summary = "盘点审核")
    public ResponseDTO<Void> executeApprove(@Valid @RequestBody Change body) {
        service.change(body, Action.APPROVE);
        return ResponseDTO.ok();
    }

    /** 撤销盘点审核，仅按完整仓库执行。 */
    @PostMapping("/revocations")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"finance:monthCost:query", "basic:warehouse:query", "finance:monthCost:revoke"})
    @Operation(summary = "撤销盘点审核")
    public ResponseDTO<Void> executeRevoke(@Valid @RequestBody Change body) {
        service.change(body, Action.REVOKE);
        return ResponseDTO.ok();
    }

    /** 金额月结或重结，仅按完整仓库执行。 */
    @PostMapping("/closures")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"finance:monthCost:query", "basic:warehouse:query", "finance:monthCost:close"})
    @Operation(summary = "金额月结或重结")
    public ResponseDTO<Void> executeClose(@Valid @RequestBody Change body) {
        service.change(body, Action.CLOSE);
        return ResponseDTO.ok();
    }

    /** 金额反月结，仅按完整仓库执行。 */
    @PostMapping("/reversals")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"finance:monthCost:query", "basic:warehouse:query", "finance:monthCost:reopen"})
    @Operation(summary = "金额反月结")
    public ResponseDTO<Void> executeReopen(@Valid @RequestBody Change body) {
        service.change(body, Action.REOPEN);
        return ResponseDTO.ok();
    }

    /** 锁定财务期间，仅按完整仓库执行。 */
    @PostMapping("/locks")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"finance:monthCost:query", "basic:warehouse:query", "finance:monthCost:lock"})
    @Operation(summary = "锁定财务期间")
    public ResponseDTO<Void> executeLock(@Valid @RequestBody Change body) {
        service.change(body, Action.LOCK);
        return ResponseDTO.ok();
    }

    /** 解锁财务期间，仅按完整仓库执行。 */
    @PostMapping("/unlocks")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"finance:monthCost:query", "basic:warehouse:query", "finance:monthCost:unlock"})
    @Operation(summary = "解锁财务期间")
    public ResponseDTO<Void> executeUnlock(@Valid @RequestBody Change body) {
        service.change(body, Action.UNLOCK);
        return ResponseDTO.ok();
    }

    /** 强制反月结，仅按完整仓库执行。 */
    @PostMapping("/forced-reversals")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"finance:monthCost:query", "basic:warehouse:query", "finance:monthCost:force"})
    @Operation(summary = "强制反月结")
    public ResponseDTO<Void> executeForcedReversal(@Valid @RequestBody Change body) {
        service.change(body, Action.FORCE);
        return ResponseDTO.ok();
    }
}
