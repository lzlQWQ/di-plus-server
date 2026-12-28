package com.diluxue.diplus.boot.module.business.order.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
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

    /** 分页查找生产订单并展开符合条件的物料。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "order:materialplan:query", type = "admin")
    @Operation(summary = "分页查询订单物料计划")
    public ResponseDTO<PageResult<MaterialPlanVO>> queryPage(@Valid @ModelAttribute MaterialPlanQueryDTO query) {
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 审核整张计划，单头上下文同时用于数据变更日志。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:materialplan:query", "order:productionorder:query", "order:materialplan:approve"}, type = "admin")
    @Operation(summary = "审核订单物料计划")
    public ResponseDTO<String> updateApprove(@Valid @RequestBody OrderActionDTO input) {
        return ResponseDTO.ok(OrderKind.PRODUCTION_ORDER.withTarget(() -> service.review(input, true)));
    }

    /** 允许关闭开关后撤回已审核的历史计划。 */
    @PutMapping("/unapprove")
    @RepeatSubmit
    @SaCheckPermission(value = {"order:materialplan:query", "order:productionorder:query", "order:materialplan:unapprove"}, type = "admin")
    @Operation(summary = "撤审订单物料计划")
    public ResponseDTO<String> updateUnapprove(@Valid @RequestBody OrderActionDTO input) {
        return ResponseDTO.ok(OrderKind.PRODUCTION_ORDER.withTarget(() -> service.review(input, false)));
    }
}
