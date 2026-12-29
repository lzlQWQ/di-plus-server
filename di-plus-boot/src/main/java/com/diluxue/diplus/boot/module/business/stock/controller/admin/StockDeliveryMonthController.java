package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockDeliveryMonthVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockMonthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 供应商送货月结，按送货单日期独立关期。
 *
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/stock/delivery-month")
@RequiredArgsConstructor
@Tag(name = "送货月结")
@OperateLog(recordResponseData = false)
public class StockDeliveryMonthController {
    /** 严格自然月格式，避免非法月份进入服务。 */
    private static final String MONTH = "[1-9][0-9]{3}-(0[1-9]|1[0-2])";
    private final StockMonthService service;

    /** 服务端决定方向，客户端只确认月份与版本。 */
    public record Change(@NotBlank @Pattern(regexp = MONTH) String month, @NotNull @PositiveOrZero Integer version) {}

    /** 按所查月份核实面料和辅料送货单。 */
    @GetMapping("/status")
    @SaCheckPermission(type = "admin", value = {"stock:deliveryMonth:query", "supply:fabricdelivery:query", "supply:accessorydelivery:query"})
    @Operation(summary = "查询送货月结状态")
    public ResponseDTO<StockDeliveryMonthVO> queryStatus(@RequestParam @NotBlank @Pattern(regexp = MONTH) String month) {
        return ResponseDTO.ok(service.deliveryStatus(month));
    }

    /** 公司送货期间顺序推进。 */
    @PostMapping("/closures")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:deliveryMonth:query", "supply:fabricdelivery:query", "supply:accessorydelivery:query", "stock:deliveryMonth:close"})
    @Operation(summary = "送货月结")
    public ResponseDTO<Void> createClosure(@Valid @RequestBody Change change) {
        service.changeDelivery(change, true);
        return ResponseDTO.ok();
    }

    /** 只允许反结当前末期。 */
    @PostMapping("/reversals")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:deliveryMonth:query", "supply:fabricdelivery:query", "supply:accessorydelivery:query", "stock:deliveryMonth:reopen"})
    @Operation(summary = "送货反月结")
    public ResponseDTO<Void> createReversal(@Valid @RequestBody Change change) {
        service.changeDelivery(change, false);
        return ResponseDTO.ok();
    }
}
