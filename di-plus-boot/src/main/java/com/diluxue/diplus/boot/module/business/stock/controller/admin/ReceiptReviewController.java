package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 自制成品入库财审和撤销财审，两项操作独立授权。 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/stock")
@Tag(name = "成品入库财审")
public class ReceiptReviewController {
    private final StockService stock;

    /** 校验自制入库版本列表 -> 交原单服务批量财审 -> 返回本次处理的主键。 */
    @PostMapping("/selfin/reviews/financeApprove")
    @RepeatSubmit
    @Operation(summary = "自制成品入库批量财审")
    @SaCheckPermission(value = {"stock:selfin:query", "stock:selfin:financeApprove"}, type = "admin")
    public ResponseDTO<List<String>> executeFinancialApprovalSelfIn(@Valid @RequestBody StockUpdateDTO.ReceiptBatch batch) {
        // 来源类别由固定路由决定，不接受外部切换。
        return ResponseDTO.ok(stock.reviewReceipt(batch, true));
    }

    /** 校验自制入库版本列表 -> 交原单服务批量撤销财审 -> 返回本次处理的主键。 */
    @PostMapping("/selfin/reviews/financeReverse")
    @RepeatSubmit
    @Operation(summary = "自制成品入库批量撤销财审")
    @SaCheckPermission(value = {"stock:selfin:query", "stock:selfin:financeReverse"}, type = "admin")
    public ResponseDTO<List<String>> executeFinancialReversalSelfIn(@Valid @RequestBody StockUpdateDTO.ReceiptBatch batch) {
        // 来源类别由固定路由决定，不接受外部切换。
        return ResponseDTO.ok(stock.reviewReceipt(batch, false));
    }
}
