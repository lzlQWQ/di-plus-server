package com.diluxue.diplus.boot.module.business.product.item.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductPriceAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductPriceUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductSkuQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductSkuService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 价格管理，保留所属款号的查询和来源权限。
 *
 * @author Codex
 * @since 2026/12/28
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/product/price")
@Tag(name = "价格管理")
public class ProductPriceController {

    private final ProductSkuService service;
    private final ResponseUtil responses;

    /**
     * 分页查询价格管理。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param query 筛选与分页条件
     * @return 分页查询价格管理结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = {"product:item:query", "product:price:query"}, type = "admin")
    @Operation(summary = "分页查询价格管理")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<PageResult<ProductPriceVO>> queryPage(@Valid @ModelAttribute ProductSkuQueryDTO.Price query) {
        // 交给款号聚合校验归属、字段与业务状态。
        return ResponseDTO.ok(service.queryPrices(query, false));
    }

    /**
     * 查询未定价规格。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param query 筛选与分页条件
     * @return 查询未定价规格结果
     */
    @GetMapping("/candidates")
    @SaCheckPermission(value = {"product:item:query", "product:price:query"}, type = "admin")
    @Operation(summary = "查询未定价规格")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<PageResult<ProductPriceVO>> queryCandidates(@Valid @ModelAttribute ProductSkuQueryDTO.Price query) {
        // 交给款号聚合校验归属、字段与业务状态。
        return ResponseDTO.ok(service.queryPrices(query, true));
    }

    /**
     * 读取价格管理详情。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param id 规格标识
     * @return 读取价格管理详情结果
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"product:item:query", "product:price:query"}, type = "admin")
    @Operation(summary = "读取价格管理详情")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductPriceVO> queryDetail(@PathVariable Long id) {
        // 交给款号聚合校验归属、字段与业务状态。
        return ResponseDTO.ok(service.queryPrice(id));
    }

    /**
     * 导出价格管理。执行流程：校验请求 -> 读取或写入已授权规格 -> 空记录返回业务错误，有数据则下载工作簿。
     *
     * @param query 完整筛选条件
     * @param response 文件或业务错误响应
     * @throws IOException 写入响应失败
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "product:price:export"}, type = "admin")
    @Operation(summary = "导出价格管理")
    @OperateLog(recordResponseData = false)
    public void exportRows(@Validated(PageParam.Filter.class) @ModelAttribute ProductSkuQueryDTO.Price query, HttpServletResponse response) throws IOException {
        // 按当前完整条件导出，空结果采用统一错误响应。
        var rows = service.exportPrices(query);
        if (rows.isEmpty()) {
            // 返回业务错误，避免客户端下载伪成功空文件。
            responses.write(response, ResponseDTO.userErrorParam("当前筛选条件下没有可导出的记录"));
            return;
        }
        // 统一导出器按照已登记的列权限组织单元格。
        ExcelUtil.exportExcel(response, "价格管理.xlsx", "价格管理", ProductPriceExcelVO.class, rows);
    }

    /**
     * 新增规格价格。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param input 本次业务字段
     * @return 新增规格价格结果
     */
    @PostMapping
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "product:price:add"}, type = "admin")
    @Operation(summary = "新增规格价格")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<String> create(@Valid @RequestBody ProductPriceAddDTO input) {
        // 交给款号聚合校验归属、字段与业务状态。
        return ResponseDTO.ok(service.createPrice(input));
    }

    /**
     * 校验所有目标身份和金额格式 -> 交给款号聚合同事务调价 -> 返回统一结果。
     * @param input 具体款号、规格版本及非空金额
     * @return 成功时为空，任一规格状态变化或权限不足均拒绝
     */
    @PutMapping("/batch")
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "product:price:update", "product:price:batchUpdate"}, type = "admin")
    @Operation(summary = "批量调整同款规格价格")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateBatch(@Valid @RequestBody ProductPriceUpdateDTO.Batch input) {
        // 带版本复核所有选定行，禁止通过此入口首次定价或修改已审核价。
        service.updateBatchPrices(input);
        return ResponseDTO.ok();
    }

    /**
     * 修改规格价格。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param input 本次业务字段
     * @return 修改规格价格结果
     */
    @PutMapping
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "product:price:update"}, type = "admin")
    @Operation(summary = "修改规格价格")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> update(@Valid @RequestBody ProductPriceUpdateDTO input) {
        // 交给款号聚合校验归属、字段与业务状态。
        service.updatePrice(input);
        return ResponseDTO.ok();
    }

    /**
     * 审核规格价格。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param input 目标规格及版本
     * @return 审核规格价格结果
     */
    @PutMapping("/approval")
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "product:price:approve"}, type = "admin")
    @Operation(summary = "审核规格价格")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateApproval(@Valid @RequestBody ProductPriceUpdateDTO.Approval input) {
        // 交给款号聚合校验归属、字段与业务状态。
        service.reviewPrice(input, true);
        return ResponseDTO.ok();
    }

    /**
     * 撤销规格价格审核。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param input 目标规格及版本
     * @return 撤销规格价格审核结果
     */
    @PutMapping("/revocation")
    @SaCheckPermission(value = {"product:item:query", "product:price:query", "product:price:revoke"}, type = "admin")
    @Operation(summary = "撤销规格价格审核")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateRevocation(@Valid @RequestBody ProductPriceUpdateDTO.Approval input) {
        // 交给款号聚合校验归属、字段与业务状态。
        service.reviewPrice(input, false);
        return ResponseDTO.ok();
    }
}
