package com.diluxue.diplus.boot.module.business.order.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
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
}
