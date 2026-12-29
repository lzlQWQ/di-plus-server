package com.diluxue.diplus.boot.module.business.finance.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.SettlementUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.SettlementVO;
import com.diluxue.diplus.boot.module.business.finance.service.SettlementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 结算附属操作保持独立授权，不执行银行支付或自动过账。 */
@RestController
@RequestMapping("/admin/finance/settlement")
@Tag(name = "出货及外协结算")
@OperateLog(recordResponseData = false)
@RequiredArgsConstructor
public class SettlementController {
    private final SettlementService service;

    /** 成品出货出货结算，继承原单操作范围。 */
    @GetMapping("/sale/{id}")
    @SaCheckPermission(value = {"stock:sale:query", "stock:sale:settlement"}, type = "admin")
    @Operation(summary = "成品出货出货结算")
    public ResponseDTO<SettlementVO> querySale(@PathVariable Long id) {
        return ResponseDTO.ok(service.detail(true, id));
    }

    /** 成品出货关闭待结，继承原单操作范围。 */
    @PostMapping("/sale/closeSettlement")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:sale:query", "stock:sale:closeSettlement"}, type = "admin")
    @Operation(summary = "成品出货关闭待结")
    public ResponseDTO<String> updateSaleCloseSettlement(@Valid @RequestBody SettlementUpdateDTO input) {
        return ResponseDTO.ok(service.update(true, "closeSettlement", input));
    }

    /** 成品出货恢复待结，继承原单操作范围。 */
    @PostMapping("/sale/reopenSettlement")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:sale:query", "stock:sale:reopenSettlement"}, type = "admin")
    @Operation(summary = "成品出货恢复待结")
    public ResponseDTO<String> updateSaleReopenSettlement(@Valid @RequestBody SettlementUpdateDTO input) {
        return ResponseDTO.ok(service.update(true, "reopenSettlement", input));
    }

    /** 成品出货批转结算，继承原单操作范围。 */
    @PostMapping("/sale/transferSettlement")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:sale:query", "stock:sale:transferSettlement"}, type = "admin")
    @Operation(summary = "成品出货批转结算")
    public ResponseDTO<String> updateSaleTransferSettlement(@Valid @RequestBody SettlementUpdateDTO input) {
        return ResponseDTO.ok(service.update(true, "transferSettlement", input));
    }

    /** 成品出货结算财审，继承原单操作范围。 */
    @PostMapping("/sale/reviewSettlement")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:sale:query", "stock:sale:reviewSettlement"}, type = "admin")
    @Operation(summary = "成品出货结算财审")
    public ResponseDTO<String> updateSaleReviewSettlement(@Valid @RequestBody SettlementUpdateDTO input) {
        return ResponseDTO.ok(service.update(true, "reviewSettlement", input));
    }

    /** 成品出货撤销结算财审，继承原单操作范围。 */
    @PostMapping("/sale/unreviewSettlement")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:sale:query", "stock:sale:unreviewSettlement"}, type = "admin")
    @Operation(summary = "成品出货撤销结算财审")
    public ResponseDTO<String> updateSaleUnreviewSettlement(@Valid @RequestBody SettlementUpdateDTO input) {
        return ResponseDTO.ok(service.update(true, "unreviewSettlement", input));
    }

    /** 成品出货取消结算，继承原单操作范围。 */
    @PostMapping("/sale/cancelSettlement")
    @RepeatSubmit
    @SaCheckPermission(value = {"stock:sale:query", "stock:sale:cancelSettlement"}, type = "admin")
    @Operation(summary = "成品出货取消结算")
    public ResponseDTO<String> updateSaleCancelSettlement(@Valid @RequestBody SettlementUpdateDTO input) {
        return ResponseDTO.ok(service.update(true, "cancelSettlement", input));
    }

    /** 外协结算复核，继承原单操作范围。 */
    @GetMapping("/coop/{id}")
    @SaCheckPermission(value = {"cooperation:settle:query", "cooperation:settle:settlement"}, type = "admin")
    @Operation(summary = "外协结算复核")
    public ResponseDTO<SettlementVO> queryCoop(@PathVariable Long id) {
        return ResponseDTO.ok(service.detail(false, id));
    }

    /** 外协生成核销扣费，继承原单操作范围。 */
    @PostMapping("/coop/generateFee")
    @RepeatSubmit
    @SaCheckPermission(value = {"cooperation:settle:query", "cooperation:settle:generateFee"}, type = "admin")
    @Operation(summary = "外协生成核销扣费")
    public ResponseDTO<String> updateCoopGenerateFee(@Valid @RequestBody SettlementUpdateDTO input) {
        return ResponseDTO.ok(service.update(false, "generateFee", input));
    }

    /** 外协结算调整，继承原单操作范围。 */
    @PostMapping("/coop/adjustSettlement")
    @RepeatSubmit
    @SaCheckPermission(value = {"cooperation:settle:query", "cooperation:settle:adjustSettlement"}, type = "admin")
    @Operation(summary = "外协结算调整")
    public ResponseDTO<String> updateCoopAdjustSettlement(@Valid @RequestBody SettlementUpdateDTO input) {
        return ResponseDTO.ok(service.update(false, "adjustSettlement", input));
    }

    /** 外协结算财审，继承原单操作范围。 */
    @PostMapping("/coop/reviewSettlement")
    @RepeatSubmit
    @SaCheckPermission(value = {"cooperation:settle:query", "cooperation:settle:reviewSettlement"}, type = "admin")
    @Operation(summary = "外协结算财审")
    public ResponseDTO<String> updateCoopReviewSettlement(@Valid @RequestBody SettlementUpdateDTO input) {
        return ResponseDTO.ok(service.update(false, "reviewSettlement", input));
    }

    /** 外协撤销结算财审，继承原单操作范围。 */
    @PostMapping("/coop/unreviewSettlement")
    @RepeatSubmit
    @SaCheckPermission(value = {"cooperation:settle:query", "cooperation:settle:unreviewSettlement"}, type = "admin")
    @Operation(summary = "外协撤销结算财审")
    public ResponseDTO<String> updateCoopUnreviewSettlement(@Valid @RequestBody SettlementUpdateDTO input) {
        return ResponseDTO.ok(service.update(false, "unreviewSettlement", input));
    }

    /** 外协内部支付登记，继承原单操作范围。 */
    @PostMapping("/coop/paySettlement")
    @RepeatSubmit
    @SaCheckPermission(value = {"cooperation:settle:query", "cooperation:settle:paySettlement"}, type = "admin")
    @Operation(summary = "外协内部支付登记")
    public ResponseDTO<String> updateCoopPaySettlement(@Valid @RequestBody SettlementUpdateDTO input) {
        return ResponseDTO.ok(service.update(false, "paySettlement", input));
    }

    /** 外协冲销内部支付，继承原单操作范围。 */
    @PostMapping("/coop/reversePayment")
    @RepeatSubmit
    @SaCheckPermission(value = {"cooperation:settle:query", "cooperation:settle:reversePayment"}, type = "admin")
    @Operation(summary = "外协冲销内部支付")
    public ResponseDTO<String> updateCoopReversePayment(@Valid @RequestBody SettlementUpdateDTO input) {
        return ResponseDTO.ok(service.update(false, "reversePayment", input));
    }

    /** 外协取消结算调整，继承原单操作范围。 */
    @PostMapping("/coop/cancelSettlement")
    @RepeatSubmit
    @SaCheckPermission(value = {"cooperation:settle:query", "cooperation:settle:cancelSettlement"}, type = "admin")
    @Operation(summary = "外协取消结算调整")
    public ResponseDTO<String> updateCoopCancelSettlement(@Valid @RequestBody SettlementUpdateDTO input) {
        return ResponseDTO.ok(service.update(false, "cancelSettlement", input));
    }
}
