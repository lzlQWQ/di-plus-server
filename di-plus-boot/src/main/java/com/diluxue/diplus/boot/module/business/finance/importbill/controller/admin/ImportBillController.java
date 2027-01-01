package com.diluxue.diplus.boot.module.business.finance.importbill.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.finance.importbill.domain.dto.ImportBillQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.importbill.domain.dto.ImportBillUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.importbill.domain.vo.ImportBillVO;
import com.diluxue.diplus.boot.module.business.finance.importbill.service.ImportBillService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 进口单管理端接口。单据生命周期操作固定绑定各自的按钮，不接受客户端决定状态。
 * @author DiPlus
 * @since 2026/12/31
 */
@RestController
@RequestMapping("/admin/finance/importbill")
@Tag(name = "进口单")
@OperateLog(recordResponseData = false)
@RequiredArgsConstructor
public class ImportBillController {
    private final ImportBillService service;

    /** 查询进口单，按实际业务范围复核。 */
    @GetMapping("/page")
    @Operation(summary = "查询进口单")
    @SaCheckPermission(value = {"finance:importbill:query"}, type = "admin")
    public ResponseDTO<PageResult<ImportBillVO>> queryPage(@Valid @ModelAttribute ImportBillQueryDTO query) {
        return ResponseDTO.ok(service.page(query));
    }

    /** 查询可选采购入库批次，按实际业务范围复核。 */
    @GetMapping("/sources")
    @Operation(summary = "查询可选采购入库批次")
    @SaCheckPermission(value = {"finance:importbill:query", "finance:importbill:source"}, type = "admin")
    public ResponseDTO<List<ImportBillVO.Source>> querySources(@RequestParam(required = false) @Size(max = 100) String keyword,
                                                            @RequestParam(defaultValue = "1") @Positive @Max(10000) int page) {
        return ResponseDTO.ok(service.sources(keyword, page));
    }

    /** 按费用查询来源进口单，按实际业务范围复核。 */
    @GetMapping("/origins/{feeId}")
    @Operation(summary = "按费用查询来源进口单")
    @SaCheckPermission(value = {"finance:importbill:query", "finance:tradefee:query"}, type = "admin")
    public ResponseDTO<ImportBillVO.Origin> queryOrigin(@PathVariable @Positive Long feeId) {
        return ResponseDTO.ok(service.origin(feeId));
    }

    /** 查看进口单，按实际业务范围复核。 */
    @GetMapping("/{id}")
    @Operation(summary = "查看进口单")
    @SaCheckPermission(value = {"finance:importbill:query"}, type = "admin")
    public ResponseDTO<ImportBillVO> queryDetail(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(service.detail(id));
    }

    /** 查询进口单操作历史，按实际业务范围复核。 */
    @GetMapping("/{id}/history")
    @Operation(summary = "查询进口单操作历史")
    @SaCheckPermission(value = {"finance:importbill:query", "finance:importbill:history", "support:dataChangeLog:query"}, type = "admin")
    public ResponseDTO<List<ImportBillVO.History>> queryHistory(@PathVariable @Positive Long id) {
        return ResponseDTO.ok(service.history(id));
    }

    /** 新增进口单，按实际业务范围复核。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary = "新增进口单")
    @SaCheckPermission(value = {"finance:importbill:query", "finance:importbill:add"}, type = "admin")
    public ResponseDTO<String> create(@Valid @RequestBody ImportBillUpdateDTO input) {
        return ResponseDTO.ok(service.save(input, true));
    }

    /** 修改进口单，按实际业务范围复核。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "修改进口单")
    @SaCheckPermission(value = {"finance:importbill:query", "finance:importbill:update"}, type = "admin")
    public ResponseDTO<String> update(@Valid @RequestBody ImportBillUpdateDTO input) {
        return ResponseDTO.ok(service.save(input, false));
    }

    /** 审核进口单，按实际业务范围复核。 */
    @PutMapping("/reviews/approve")
    @RepeatSubmit
    @Operation(summary = "审核进口单")
    @SaCheckPermission(value = {"finance:importbill:query", "finance:importbill:approve"}, type = "admin")
    public ResponseDTO<String> executeApprove(@Valid @RequestBody ImportBillUpdateDTO.Review input) {
        return ResponseDTO.ok(service.review(input, "approve"));
    }

    /** 反审进口单，按实际业务范围复核。 */
    @PutMapping("/reviews/unapprove")
    @RepeatSubmit
    @Operation(summary = "反审进口单")
    @SaCheckPermission(value = {"finance:importbill:query", "finance:importbill:unapprove"}, type = "admin")
    public ResponseDTO<String> executeUnapprove(@Valid @RequestBody ImportBillUpdateDTO.Review input) {
        return ResponseDTO.ok(service.review(input, "unapprove"));
    }

    /** 作废进口单，按实际业务范围复核。 */
    @PutMapping("/reviews/void")
    @RepeatSubmit
    @Operation(summary = "作废进口单")
    @SaCheckPermission(value = {"finance:importbill:query", "finance:importbill:void"}, type = "admin")
    public ResponseDTO<String> executeVoid(@Valid @RequestBody ImportBillUpdateDTO.Review input) {
        return ResponseDTO.ok(service.review(input, "void"));
    }

    /** 进口单转进口费用，按实际业务范围复核。 */
    @PostMapping("/charges")
    @RepeatSubmit
    @Operation(summary = "进口单转进口费用")
    @SaCheckPermission(value = {"finance:importbill:query", "finance:importbill:charge", "finance:tradefee:query", "finance:tradefee:add", "finance:tradefee:source"}, type = "admin")
    public ResponseDTO<String> createCharge(@Valid @RequestBody ImportBillUpdateDTO.Charge input) {
        return ResponseDTO.ok(service.charge(input));
    }
}
