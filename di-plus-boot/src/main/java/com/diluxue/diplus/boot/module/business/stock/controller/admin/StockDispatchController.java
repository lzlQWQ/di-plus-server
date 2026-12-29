package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO.Dispatch;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.stock.service.StockService.DispatchMode;
import com.diluxue.diplus.boot.module.business.stock.service.StockService.Review;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 配货批量转出和出库确认。多单输入只接受主键、版本与动作所需的分箱、调拨参数。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/stock")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "配货与出库")
@OperateLog(recordResponseData = false)
public class StockDispatchController {
    private final StockService service;

    /** 校验版本清单 -> 按原单生成销售草稿，整批失败不返回部分主键。 */
    @PostMapping("/allocate/shipments")
    @RepeatSubmit
    @Operation(summary = "批量配货转出库")
    public ResponseDTO<List<String>> createShipments(@Valid @RequestBody Dispatch input) {
        // 生成草稿后仍需独立审核过账。
        return ResponseDTO.ok(service.dispatch(DispatchMode.ship, input));
    }

    /** 校验箱容 -> 分整箱与余量尾包，返回各箱对应的销售草稿主键。 */
    @PostMapping("/allocate/packages")
    @RepeatSubmit
    @Operation(summary = "配货按单色箱和尾包转出库")
    public ResponseDTO<List<String>> createPackages(@Valid @RequestBody Dispatch input) {
        // 各箱共享一次源单锁和事务。
        return ResponseDTO.ok(service.dispatch(DispatchMode.pack, input));
    }

    /** 校验目标仓 -> 关闭剩余配货并转调拨，返回调拨草稿主键。 */
    @PostMapping("/allocate/transfers")
    @RepeatSubmit
    @Operation(summary = "配货余量跨仓调拨")
    public ResponseDTO<List<String>> createTransfers(@Valid @RequestBody Dispatch input) {
        // 调拨失败同时撤回本次关闭。
        return ResponseDTO.ok(service.dispatch(DispatchMode.relocate, input));
    }

    /** 限定复核动作 -> 执行销售批量确认或撤销，返回处理完毕的单据主键。 */
    @PostMapping("/sale/reviews/{review}")
    @RepeatSubmit
    @Operation(summary = "销售审价、财审、收货确认与撤销")
    public ResponseDTO<List<String>> executeReview(@PathVariable Review review, @Valid @RequestBody Dispatch input) {
        // 动作和字段权限按请求身份逐单核对。
        return ResponseDTO.ok(service.review(review, input));
    }
}
