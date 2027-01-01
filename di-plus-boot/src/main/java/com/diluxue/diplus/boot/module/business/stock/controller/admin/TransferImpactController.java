package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 库存调拨单冲销前的只读确认。仅登记具体调拨路由，不能套用其他库存单据。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
@RestController
@RequestMapping("/admin/stock/transfer")
@RequiredArgsConstructor
@Tag(name = "库存调拨单")
@OperateLog(recordResponseData = false)
public class TransferImpactController {
    private final StockService service;

    /** 根据选中版本复核调拨单及来源 -> 返回操作影响。 */
    @GetMapping("/{id}/reverse-impact")
    @Operation(summary = "查询调拨冲销影响")
    @SaCheckPermission(value = {"stock:transfer:query", "stock:transfer:reverse", "basic:warehouse:query"}, type = "admin")
    public ResponseDTO<StockVO.ReverseImpact> queryReverseImpact(@PathVariable @Positive Long id,
                                                                 @RequestParam @NotNull @PositiveOrZero Integer version) {
        return ResponseDTO.ok(service.queryTransferImpact(id, version));
    }
}
