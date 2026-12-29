package com.diluxue.diplus.boot.module.business.product.priceratio.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.dto.ProductPriceRatioAddDTO;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.dto.ProductPriceRatioUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.dto.query.ProductPriceRatioQueryDTO;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.vo.ProductPriceRatioVO;
import com.diluxue.diplus.boot.module.business.product.priceratio.domain.vo.ProductPriceRatioExcelVO;
import com.diluxue.diplus.boot.module.business.product.priceratio.service.ProductPriceRatioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 价格系数参数维护和业务引用。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "产品档案·价格系数")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/product/price-ratio")
public class ProductPriceRatioController {

    private final ProductPriceRatioService service;

    /** 价格系数·分页查询，校验授权后按当前公司执行。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"product:priceRatio:query", "basic:warehouse:query", "product:category:query"}, type = "admin")
    @Operation(summary = "价格系数·分页查询")
    public ResponseDTO<PageResult<ProductPriceRatioVO>> queryPage(@Valid @ModelAttribute ProductPriceRatioQueryDTO query) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 价格系数·查询详情，校验授权后按当前公司执行。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"product:priceRatio:query", "basic:warehouse:query", "product:category:query"}, type = "admin")
    @Operation(summary = "价格系数·查询详情")
    public ResponseDTO<ProductPriceRatioVO> queryDetail(@PathVariable Long id) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 价格系数·新增，校验授权后按当前公司执行。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"product:priceRatio:query", "basic:warehouse:query", "product:category:query", "product:priceRatio:add"}, type = "admin")
    @Operation(summary = "价格系数·新增")
    public ResponseDTO<String> create(@Valid @RequestBody ProductPriceRatioAddDTO input) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.create(input));
    }

    /** 价格系数·修改，校验授权后按当前公司执行。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"product:priceRatio:query", "basic:warehouse:query", "product:category:query", "product:priceRatio:update"}, type = "admin")
    @Operation(summary = "价格系数·修改")
    public ResponseDTO<Void> update(@Valid @RequestBody ProductPriceRatioUpdateDTO input) {
        // 服务层处理来源、字段和状态校验。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 价格系数·删除，校验授权后按当前公司执行。 */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"product:priceRatio:query", "basic:warehouse:query", "product:category:query", "product:priceRatio:delete"}, type = "admin")
    @Operation(summary = "价格系数·删除")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProductPriceRatioUpdateDTO.Action input) {
        // 服务层处理来源、字段和状态校验。
        service.delete(input);
        return ResponseDTO.ok();
    }

    /** 价格系数·导出，校验授权后按当前公司执行。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"product:priceRatio:query", "basic:warehouse:query", "product:category:query", "product:priceRatio:export"}, type = "admin")
    @Operation(summary = "价格系数·导出")
    public void export(@Valid @ModelAttribute ProductPriceRatioQueryDTO query, HttpServletResponse response) throws IOException {
        // 服务层处理来源、字段和状态校验。
        var sheet = service.exportRows(query);
        // 固定列由统一字段注册裁剪，动态列按同次查询的授权布局追加。
        ExcelUtil.exportExcelWithDynamicColumns(response, "价格系数.xlsx", ProductPriceRatioExcelVO.class, sheet.rows(), sheet.columns());
    }

    /** 价格系数·启用，校验授权后按当前公司执行。 */
    @PutMapping("/activation")
    @RepeatSubmit
    @SaCheckPermission(value = {"product:priceRatio:query", "basic:warehouse:query", "product:category:query", "product:priceRatio:enable"}, type = "admin")
    @Operation(summary = "价格系数·启用")
    public ResponseDTO<Void> executeEnable(@Valid @RequestBody ProductPriceRatioUpdateDTO.Action input) {
        // 服务层处理来源、字段和状态校验。
        service.enable(input);
        return ResponseDTO.ok();
    }

    /** 价格系数·停用，校验授权后按当前公司执行。 */
    @PutMapping("/suspension")
    @RepeatSubmit
    @SaCheckPermission(value = {"product:priceRatio:query", "basic:warehouse:query", "product:category:query", "product:priceRatio:disable"}, type = "admin")
    @Operation(summary = "价格系数·停用")
    public ResponseDTO<Void> executeDisable(@Valid @RequestBody ProductPriceRatioUpdateDTO.Action input) {
        // 服务层处理来源、字段和状态校验。
        service.disable(input);
        return ResponseDTO.ok();
    }

    /** 价格系数·规格价格试算，校验授权后按当前公司执行。 */
    @GetMapping("/quotes")
    @SaCheckPermission(value = {"product:priceRatio:query", "basic:warehouse:query", "product:category:query", "product:priceRatio:quote", "product:item:query", "product:price:query"}, type = "admin")
    @Operation(summary = "价格系数·规格价格试算")
    public ResponseDTO<ProductPriceRatioVO.Result> queryQuote(@Valid @ModelAttribute ProductPriceRatioQueryDTO.Lookup input) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.quote(input));
    }

    /** 价格系数·查询派工计价，校验授权后按当前公司执行。 */
    @GetMapping("/charges")
    @SaCheckPermission(value = {"product:priceRatio:query", "basic:warehouse:query", "product:category:query", "product:priceRatio:quote", "product:item:query", "product:price:query", "stock:transport:query"}, type = "admin")
    @Operation(summary = "价格系数·查询派工计价")
    public ResponseDTO<ProductPriceRatioVO.Charge> queryCharge(@Valid @ModelAttribute ProductPriceRatioQueryDTO.Dispatch input) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryCharge(input));
    }

    /** 价格系数·确认派工计价，校验授权后按当前公司执行。 */
    @PostMapping("/charges")
    @RepeatSubmit
    @SaCheckPermission(value = {"product:priceRatio:query", "basic:warehouse:query", "product:category:query", "product:priceRatio:quote", "product:item:query", "product:price:query", "stock:transport:query", "product:priceRatio:charge", "stock:transport:update"}, type = "admin")
    @Operation(summary = "价格系数·确认派工计价")
    public ResponseDTO<String> createCharge(@Valid @RequestBody ProductPriceRatioQueryDTO.Charge input) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.charge(input));
    }

    /** 价格系数·撤销派工计价，校验授权后按当前公司执行。 */
    @DeleteMapping("/charges")
    @RepeatSubmit
    @SaCheckPermission(value = {"product:priceRatio:query", "basic:warehouse:query", "product:category:query", "product:priceRatio:quote", "product:item:query", "product:price:query", "stock:transport:query", "product:priceRatio:uncharge", "stock:transport:update"}, type = "admin")
    @Operation(summary = "价格系数·撤销派工计价")
    public ResponseDTO<Void> deleteCharge(@Valid @RequestBody ProductPriceRatioQueryDTO.Reversal input) {
        // 服务层处理来源、字段和状态校验。
        service.uncharge(input);
        return ResponseDTO.ok();
    }
}
