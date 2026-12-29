package com.diluxue.diplus.boot.module.business.cooperation.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 外购和外协成品入库财审，按来源与操作独立授权。 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/cooperation")
@Tag(name = "成品入库财审")
public class CooperationReceiptReviewController {
    private final CooperationService cooperation;

    /** 校验外购入库版本列表 -> 交原单服务批量财审 -> 返回本次处理的主键。 */
    @PostMapping("/buyin/reviews/financeApprove")
    @RepeatSubmit
    @Operation(summary = "外购成品入库批量财审")
    @SaCheckPermission(value = {"cooperation:buyin:query", "cooperation:buyin:financeApprove"}, type = "admin")
    public ResponseDTO<List<String>> executeFinancialApprovalBuyIn(@Valid @RequestBody StockUpdateDTO.ReceiptBatch batch) {
        // 来源类别由固定路由决定，不接受外部切换。
        return ResponseDTO.ok(cooperation.reviewReceipt(CooperationKind.buyin, batch, true));
    }

    /** 校验外购入库版本列表 -> 交原单服务批量撤销财审 -> 返回本次处理的主键。 */
    @PostMapping("/buyin/reviews/financeReverse")
    @RepeatSubmit
    @Operation(summary = "外购成品入库批量撤销财审")
    @SaCheckPermission(value = {"cooperation:buyin:query", "cooperation:buyin:financeReverse"}, type = "admin")
    public ResponseDTO<List<String>> executeFinancialReversalBuyIn(@Valid @RequestBody StockUpdateDTO.ReceiptBatch batch) {
        // 来源类别由固定路由决定，不接受外部切换。
        return ResponseDTO.ok(cooperation.reviewReceipt(CooperationKind.buyin, batch, false));
    }

    /** 校验外协入库版本列表 -> 交原单服务批量财审 -> 返回本次处理的主键。 */
    @PostMapping("/processin/reviews/financeApprove")
    @RepeatSubmit
    @Operation(summary = "外协成品入库批量财审")
    @SaCheckPermission(value = {"cooperation:processin:query", "cooperation:processin:financeApprove"}, type = "admin")
    public ResponseDTO<List<String>> executeFinancialApprovalProcessIn(@Valid @RequestBody StockUpdateDTO.ReceiptBatch batch) {
        // 来源类别由固定路由决定，不接受外部切换。
        return ResponseDTO.ok(cooperation.reviewReceipt(CooperationKind.processin, batch, true));
    }

    /** 校验外协入库版本列表 -> 交原单服务批量撤销财审 -> 返回本次处理的主键。 */
    @PostMapping("/processin/reviews/financeReverse")
    @RepeatSubmit
    @Operation(summary = "外协成品入库批量撤销财审")
    @SaCheckPermission(value = {"cooperation:processin:query", "cooperation:processin:financeReverse"}, type = "admin")
    public ResponseDTO<List<String>> executeFinancialReversalProcessIn(@Valid @RequestBody StockUpdateDTO.ReceiptBatch batch) {
        // 来源类别由固定路由决定，不接受外部切换。
        return ResponseDTO.ok(cooperation.reviewReceipt(CooperationKind.processin, batch, false));
    }
}
