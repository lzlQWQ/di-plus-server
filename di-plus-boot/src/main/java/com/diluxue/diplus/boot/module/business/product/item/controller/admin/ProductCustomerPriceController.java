package com.diluxue.diplus.boot.module.business.product.item.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductCustomerPriceAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductCustomerPriceUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductCustomerPriceQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductCustomerPriceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 客户及等级价，保留所属款号的查询和来源权限。
 *
 * @author Codex
 * @since 2026/12/28
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/product/customer-price")
@Tag(name = "客户及等级价")
public class ProductCustomerPriceController {

    private final ProductCustomerPriceService service;
    private final ResponseUtil responses;

    /**
     * 分页查询客户及等级价。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param query 筛选与分页条件
     * @return 分页查询客户及等级价结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "customer:archive:query", "product:customerPrice:query"}, type = "admin")
    @Operation(summary = "分页查询客户及等级价")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<PageResult<ProductCustomerPriceVO>> queryPage(@Valid @ModelAttribute ProductCustomerPriceQueryDTO query) {
        // 交给款号聚合校验归属、字段与业务状态。
        return ResponseDTO.ok(service.queryPrices(query, false));
    }

    /**
     * 查询可选货品规格。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param query 筛选与分页条件
     * @return 查询可选货品规格结果
     */
    @GetMapping("/sku/page")
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "customer:archive:query", "product:customerPrice:query"}, type = "admin")
    @Operation(summary = "查询可选货品规格")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<PageResult<ProductCustomerPriceVO>> querySkuPage(@Valid @ModelAttribute ProductCustomerPriceQueryDTO.Sku query) {
        // 交给款号聚合校验归属、字段与业务状态。
        return ResponseDTO.ok(service.queryPrices(query, true));
    }

    /**
     * 读取客户及等级价详情。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param id 规格标识
     * @return 读取客户及等级价详情结果
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "customer:archive:query", "product:customerPrice:query"}, type = "admin")
    @Operation(summary = "读取客户及等级价详情")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductCustomerPriceVO> queryDetail(@PathVariable Long id) {
        // 交给款号聚合校验归属、字段与业务状态。
        return ResponseDTO.ok(service.queryPrice(id));
    }

    /**
     * 导出客户及等级价。执行流程：校验请求 -> 读取或写入已授权规格 -> 空记录返回业务错误，有数据则下载工作簿。
     *
     * @param query 完整筛选条件
     * @param response 文件或业务错误响应
     * @throws IOException 写入响应失败
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "customer:archive:query", "product:customerPrice:query", "product:customerPrice:export"}, type = "admin")
    @Operation(summary = "导出客户及等级价")
    @OperateLog(recordResponseData = false)
    public void exportRows(@Validated(PageParam.Filter.class) @ModelAttribute ProductCustomerPriceQueryDTO query, HttpServletResponse response) throws IOException {
        // 按当前完整条件导出，空结果采用统一错误响应。
        var rows = service.exportPrices(query);
        if (rows.isEmpty()) {
            // 返回业务错误，避免客户端下载伪成功空文件。
            responses.write(response, ResponseDTO.userErrorParam("当前筛选条件下没有可导出的记录"));
            return;
        }
        // 统一导出器按照已登记的列权限组织单元格。
        ExcelUtil.exportExcel(response, "客户及等级价.xlsx", "客户及等级价", ProductCustomerPriceExcelVO.class, rows);
    }

    /**
     * 新增客户及等级价。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param input 本次业务字段
     * @return 新增客户及等级价结果
     */
    @PostMapping
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "customer:archive:query", "product:customerPrice:query", "product:customerPrice:add"}, type = "admin")
    @Operation(summary = "新增客户及等级价")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<String> create(@Valid @RequestBody ProductCustomerPriceAddDTO input) {
        // 交给款号聚合校验归属、字段与业务状态。
        return ResponseDTO.ok(service.createPrice(input));
    }

    /**
     * 校验目标和金额 -> 按款号范围执行多行改价 -> 返回统一结果。
     * @param input 选中定价行及版本、目标金额
     * @return 任一行变化时整体失败，否则返回空
     */
    @PutMapping("/batch")
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "customer:archive:query", "product:customerPrice:query",
            "product:customerPrice:update", "product:customerPrice:batchUpdate"}, type = "admin")
    @Operation(summary = "批量调整客户及等级价格")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateBatch(@Valid @RequestBody ProductCustomerPriceUpdateDTO.Batch input) {
        // 先核对整批身份，已审、停用和无权行均不可跳过。
        service.updateBatch(input);
        return ResponseDTO.ok();
    }

    /**
     * 修改客户及等级价。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param input 本次业务字段
     * @return 修改客户及等级价结果
     */
    @PutMapping
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "customer:archive:query", "product:customerPrice:query", "product:customerPrice:update"}, type = "admin")
    @Operation(summary = "修改客户及等级价")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> update(@Valid @RequestBody ProductCustomerPriceUpdateDTO input) {
        // 交给款号聚合校验归属、字段与业务状态。
        service.updatePrice(input);
        return ResponseDTO.ok();
    }

    /**
     * 审核客户及等级价。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param input 目标规格及版本
     * @return 审核客户及等级价结果
     */
    @PutMapping("/approval")
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "customer:archive:query", "product:customerPrice:query", "product:customerPrice:approve"}, type = "admin")
    @Operation(summary = "审核客户及等级价")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateApproval(@Valid @RequestBody ProductCustomerPriceUpdateDTO.Approval input) {
        // 交给款号聚合校验归属、字段与业务状态。
        service.reviewPrice(input, true);
        return ResponseDTO.ok();
    }

    /**
     * 撤销客户及等级价审核。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param input 目标规格及版本
     * @return 撤销客户及等级价审核结果
     */
    @PutMapping("/revocation")
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "customer:archive:query", "product:customerPrice:query", "product:customerPrice:revoke"}, type = "admin")
    @Operation(summary = "撤销客户及等级价审核")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateRevocation(@Valid @RequestBody ProductCustomerPriceUpdateDTO.Approval input) {
        // 交给款号聚合校验归属、字段与业务状态。
        service.reviewPrice(input, false);
        return ResponseDTO.ok();
    }

    /**
     * 查询启用客户。执行流程：复核来源姓名权限 -> 按关键字查询。
     *
     * @param keyword 客户名关键字
     * @return 定价候选客户
     */
    @GetMapping("/options")
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "customer:archive:query", "product:customerPrice:query"}, type = "admin")
    @Operation(summary = "查询客户授权价可选客户")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<List<ProductCustomerPriceVO>> queryOptions(@RequestParam(required = false) String keyword) {
        // 只返回选择客户必需的内部关联键和名字。
        return ResponseDTO.ok(service.queryOptions(keyword));
    }

    /**
     * 主动查找已审销售单价。执行流程：复核权限和目标 -> 读取选定日期可用的首个价格。
     *
     * @param skuId 具体货品规格
     * @param skuVersion 所选规格的版本
     * @param customerId 客户
     * @param effectiveDate 销售业务日期
     * @param po 销售订单明细 PO，空时只取通用价
     * @return 价格及其来源，不写入销售单
     */
    @GetMapping("/quote")
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "customer:archive:query", "product:customerPrice:query", "product:customerPrice:quote"}, type = "admin")
    @Operation(summary = "按客户、规格和业务日期查询已审核销售单价")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductCustomerPriceVO> queryQuote(@RequestParam Long skuId, @RequestParam Integer skuVersion, @RequestParam Long customerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveDate, @RequestParam(required = false) String po) {
        // 只查询价格，是否替换已有值由销售人员确认。
        return ResponseDTO.ok(service.queryQuote(skuId, skuVersion, customerId, effectiveDate, po));
    }
}
