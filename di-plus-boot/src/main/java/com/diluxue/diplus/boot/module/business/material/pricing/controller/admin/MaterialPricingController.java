package com.diluxue.diplus.boot.module.business.material.pricing.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.*;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingExcelVO;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingVO;
import com.diluxue.diplus.boot.module.business.material.pricing.service.MaterialPricingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 共享参数。历史价按原始采购单和物料范围单独复核。
 * @author Codex
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/material/pricing")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "阶梯损耗与采购价")
@OperateLog(recordResponseData = false)
public class MaterialPricingController {
    private final MaterialPricingService service;

    /** 对有权查看的规则分页。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "material:pricing:query", type = "admin")
    @Operation(summary = "分页查询阶梯损耗与采购价")
    public ResponseDTO<PageResult<MaterialPricingVO>> queryPage(@Valid @ModelAttribute MaterialPricingQueryDTO input) {
        return ResponseDTO.ok(service.queryPage(input));
    }

    /** 读取一条规则和可见的扩展字段。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "material:pricing:query", type = "admin")
    @Operation(summary = "查询阶梯规则详情")
    public ResponseDTO<MaterialPricingVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 按开单日、物料和数量试算。 */
    @GetMapping("/matches")
    @SaCheckPermission(value = "material:pricing:query", type = "admin")
    @Operation(summary = "匹配适用损耗率或采购单价")
    public ResponseDTO<MaterialPricingVO> queryMatches(@Valid @ModelAttribute MaterialPricingMatchDTO input) {
        return ResponseDTO.ok(service.queryMatches(input));
    }

    /** 查询已审核采购原单中的同规格历史价。 */
    @GetMapping("/history")
    @SaCheckPermission(value = {"material:pricing:query", "material:pricing:history"}, type = "admin")
    @Operation(summary = "查询最近三十条已审采购历史价")
    public ResponseDTO<List<MaterialPricingVO>> queryHistory(@Valid @ModelAttribute MaterialPricingMatchDTO input) {
        return ResponseDTO.ok(service.queryHistory(input));
    }

    /** 新建草稿。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:pricing:query", "material:pricing:add"}, type = "admin")
    @Operation(summary = "新增阶梯规则")
    public ResponseDTO<Long> create(@Valid @RequestBody MaterialPricingAddDTO input) {
        return ResponseDTO.ok(service.create(input));
    }

    /** 仅合并有权修改的字段。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:pricing:query", "material:pricing:update"}, type = "admin")
    @Operation(summary = "修改阶梯规则草稿")
    public ResponseDTO<Long> update(@Valid @RequestBody MaterialPricingUpdateDTO input) {
        return ResponseDTO.ok(service.update(input));
    }

    /** 激活新阶梯并校验唯一性。 */
    @PutMapping("/approvals")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:pricing:query", "material:pricing:approve"}, type = "admin")
    @Operation(summary = "审核阶梯规则")
    public ResponseDTO<Void> updateApprove(@Valid @RequestBody MaterialPricingActionDTO input) {
        service.approve(input);
        return ResponseDTO.ok();
    }

    /** 停止新单匹配，保留单据历史值。 */
    @PutMapping("/disables")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:pricing:query", "material:pricing:disable"}, type = "admin")
    @Operation(summary = "停用阶梯规则")
    public ResponseDTO<Void> updateDisable(@Valid @RequestBody MaterialPricingActionDTO input) {
        service.disable(input);
        return ResponseDTO.ok();
    }

    /** 与分页共用来源范围及筛选条件。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"material:pricing:query", "material:pricing:export"}, type = "admin")
    @Operation(summary = "导出阶梯损耗与采购价")
    public void export(@Validated(PageParam.Filter.class) @ModelAttribute MaterialPricingQueryDTO input,
            HttpServletResponse response) throws IOException {
        var data = service.exportRows(input);
        ExcelUtil.exportExcelWithDynamicColumns(response, "阶梯损耗与采购价.xlsx", MaterialPricingExcelVO.class,
                data.rows(), data.columns());
    }
}
