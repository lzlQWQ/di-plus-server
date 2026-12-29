package com.diluxue.diplus.boot.module.business.order.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.order.domain.dto.MaterialPlanActionDTO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.MaterialPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanVO;
import com.diluxue.diplus.boot.module.business.order.service.impl.MaterialPlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 订单物料计划按生产单原范围查询。转单由目标单据保存事务完成。 */
@RestController
@RequiredArgsConstructor
@Tag(name = "订单物料计划")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/order/material-plan")
public class MaterialPlanController {
    private final MaterialPlanService service;

    /** 接收勾选配码 -> 按原生产单锁定可用需求 -> 同一事务匹配余料并返回原单主键。 */
    @PostMapping("/reservations")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:materialplan:query", "order:productionorder:query",
            "order:materialplan:transfer", "order:productionorder:transfer"}, type = "admin")
    @Operation(summary = "按物料计划选中需求匹配库存和在途余料")
    public ResponseDTO<String> createReservations(@Valid @RequestBody MaterialPlanActionDTO input) {
        // 生产单上下文约束来源查询和本次版本变更审计。
        return ResponseDTO.ok(OrderKind.PRODUCTION_ORDER.withTarget(() -> service.reserveSelected(input)));
    }

    /** 分页查找生产订单并展开符合条件的物料。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "order:materialplan:query", type = "admin")
    @Operation(summary = "分页查询订单物料计划")
    public ResponseDTO<PageResult<MaterialPlanVO>> queryPage(@Valid @ModelAttribute MaterialPlanQueryDTO query) {
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 审核计划或指定行，单头上下文同时用于数据变更日志。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:materialplan:query", "order:productionorder:query", "order:materialplan:approve"}, type = "admin")
    @Operation(summary = "审核订单物料计划")
    public ResponseDTO<String> updateApprove(@Valid @RequestBody MaterialPlanActionDTO input) {
        return ResponseDTO.ok(OrderKind.PRODUCTION_ORDER.withTarget(() -> service.review(input, true)));
    }

    /** 允许关闭开关后撤回已审核的历史计划。 */
    @PutMapping("/unapprove")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:materialplan:query", "order:productionorder:query", "order:materialplan:unapprove"}, type = "admin")
    @Operation(summary = "撤审订单物料计划")
    public ResponseDTO<String> updateUnapprove(@Valid @RequestBody MaterialPlanActionDTO input) {
        return ResponseDTO.ok(OrderKind.PRODUCTION_ORDER.withTarget(() -> service.review(input, false)));
    }

    /** 只确认备料，不触发审核、抵扣或采购。 */
    @PutMapping("/confirm")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:materialplan:query", "order:productionorder:query", "order:materialplan:confirm"}, type = "admin")
    @Operation(summary = "确认订单物料计划备料")
    public ResponseDTO<String> updateConfirm(@Valid @RequestBody MaterialPlanActionDTO input) {
        return ResponseDTO.ok(OrderKind.PRODUCTION_ORDER.withTarget(() -> service.confirm(input, true)));
    }

    /** 关闭配置后仍可释放已确认且未审核的行。 */
    @PutMapping("/unconfirm")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:materialplan:query", "order:productionorder:query", "order:materialplan:unconfirm"}, type = "admin")
    @Operation(summary = "取消订单物料计划备料确认")
    public ResponseDTO<String> updateUnconfirm(@Valid @RequestBody MaterialPlanActionDTO input) {
        return ResponseDTO.ok(OrderKind.PRODUCTION_ORDER.withTarget(() -> service.confirm(input, false)));
    }
}
