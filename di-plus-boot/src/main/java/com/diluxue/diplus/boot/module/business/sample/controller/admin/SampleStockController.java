package com.diluxue.diplus.boot.module.business.sample.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleStockAddDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleStockQueryDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleStockVO;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.business.sample.service.SampleStockActionEnum;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 样品订单的逐件收发。借用归还仍走原借单接口。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/sample/order/stock")
@RequiredArgsConstructor
@SaCheckLogin(type="admin")
@Tag(name="样衣仓")
@OperateLog(recordResponseData=false)
public class SampleStockController {
    private final SampleService service;

    /** 绑定单号、页码及表头 -> 返回实存或收发流水。 */
    @GetMapping("/page")
    @SaCheckPermission(value={"sample:order:query","sample:order:stock","sample:loan:query","product:item:query","basic:warehouse:query"},type="admin")
    @Operation(summary="查询样衣仓逐件实存及收发流水")
    public ResponseDTO<SampleStockVO.History> queryPage(@Valid SampleStockQueryDTO query) {
        // 单据、仓库和借样范围均在业务服务校验。
        return ResponseDTO.ok(service.stockHistory(query));
    }

    /** 验证请求 -> 样衣扫码入库 -> 返回样品订单主键。 */
    @PostMapping("/receipts")
    @SaCheckPermission(value={"sample:order:query","sample:order:stock","sample:order:stockIn","sample:loan:query","product:item:query","basic:warehouse:query"},type="admin")
    @Operation(summary="样衣扫码入库")
    @RepeatSubmit
    public ResponseDTO<String> createReceipt(@Valid @RequestBody SampleStockAddDTO input) {
        // 只允许当前路由指定的方向。
        return ResponseDTO.ok(service.postStock(input,SampleStockActionEnum.RECEIPT));
    }

    /** 验证请求 -> 样衣扫码出库 -> 返回样品订单主键。 */
    @PostMapping("/issues")
    @SaCheckPermission(value={"sample:order:query","sample:order:stock","sample:order:stockOut","sample:loan:query","product:item:query","basic:warehouse:query"},type="admin")
    @Operation(summary="样衣扫码出库")
    @RepeatSubmit
    public ResponseDTO<String> createIssue(@Valid @RequestBody SampleStockAddDTO input) {
        // 只允许当前路由指定的方向。
        return ResponseDTO.ok(service.postStock(input,SampleStockActionEnum.ISSUE));
    }

    /** 验证请求 -> 冲销样衣收发 -> 返回样品订单主键。 */
    @PostMapping("/reversals")
    @SaCheckPermission(value={"sample:order:query","sample:order:stock","sample:order:stockReverse","sample:loan:query","product:item:query","basic:warehouse:query"},type="admin")
    @Operation(summary="冲销样衣收发")
    @RepeatSubmit
    public ResponseDTO<String> createReversal(@Valid @RequestBody SampleStockAddDTO input) {
        // 实际方向按最近实物记录确认。
        return ResponseDTO.ok(service.postStock(input,SampleStockActionEnum.REVERSE_IN));
    }
}
