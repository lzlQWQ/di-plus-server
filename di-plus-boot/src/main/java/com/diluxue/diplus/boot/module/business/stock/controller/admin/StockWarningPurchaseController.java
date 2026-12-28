package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockWarningPurchaseVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockWarningPurchaseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 预警转单测算。实际制单由对应采购入口执行。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "库存预警")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/stock/warning/purchases")
public class StockWarningPurchaseController {
    private final StockWarningPurchaseService service;

    /**
     * 执行流程：复核来源、仓库与采购范围 -> 计算库存缺口并返回同规则的采购历史。
     *
     * @param id 生效预警行主键
     * @return 授权后的测算结果，权限不完整时拒绝测算
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"stock:warning:purchase", "stock:warning:query", "stock:safety:query",
            "basic:warehouse:query", "supply:inbound:inventory"}, type = "admin")
    @Operation(summary = "查询库存预警转采购测算和历史")
    public ResponseDTO<StockWarningPurchaseVO> preview(@PathVariable Long id) {
        // 原始库存、预占和采购进度须按同一事务快照读取。
        return ResponseDTO.ok(service.preview(id));
    }
}
