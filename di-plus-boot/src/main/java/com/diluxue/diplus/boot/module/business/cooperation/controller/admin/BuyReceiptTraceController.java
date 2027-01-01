package com.diluxue.diplus.boot.module.business.cooperation.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.BuyReceiptTraceVO;
import com.diluxue.diplus.boot.module.business.cooperation.service.BuyReceiptTraceService;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 成品外购收退核对，沿用三方查询权，禁止记录响应正文。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/cooperation/{kind}")
@Tag(name = "成品外购收退核对")
@OperateLog(recordResponseData = false)
public class BuyReceiptTraceController {
    private final BuyReceiptTraceService service;

    /**
     * 校验三方查询权 -> 重读入口单据及对应外购单 -> 按来源行核对。
     * @param kind 外购、外购入库或外购退货
     * @param id 当前单据主键
     * @param version 当前已读版本
     * @return 全链可见时的收退核对
     */
    @GetMapping("/{id}/buy-receipt-trace")
    @Operation(summary = "查询成品外购收退及财审数量")
    @SaCheckPermission(value = {"cooperation:buy:query", "cooperation:buyin:query", "cooperation:buyreturn:query"}, type = "admin")
    public ResponseDTO<BuyReceiptTraceVO> queryTrace(@PathVariable CooperationKind kind,
                                                    @PathVariable @Positive Long id, @RequestParam @Min(0) Integer version) {
        // 原单类型与关系按服务中的固定来源核验，不接收外部指定的上游或退货键。
        return ResponseDTO.ok(service.query(kind, id, version));
    }
}
