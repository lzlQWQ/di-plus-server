package com.diluxue.diplus.boot.module.business.product.item.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductSkuQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeExcelVO;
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
 * 条码管理，保留所属款号的查询和来源权限。
 *
 * @author Codex
 * @since 2026/12/28
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/product/barcode")
@Tag(name = "条码管理")
public class ProductBarcodeController {

    private final ProductSkuService service;
    private final ResponseUtil responses;

    /**
     * 分页查询条码管理。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param query 筛选与分页条件
     * @return 分页查询条码管理结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = {"product:item:query", "product:barcode:query"}, type = "admin")
    @Operation(summary = "分页查询条码管理")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<PageResult<ProductBarcodeVO>> queryPage(@Valid @ModelAttribute ProductSkuQueryDTO query) {
        // 交给款号聚合校验归属、字段与业务状态。
        return ResponseDTO.ok(service.queryBarcodes(query, false));
    }

    /**
     * 查询未分配条码组合。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param query 筛选与分页条件
     * @return 查询未分配条码组合结果
     */
    @GetMapping("/candidates")
    @SaCheckPermission(value = {"product:item:query", "product:barcode:query"}, type = "admin")
    @Operation(summary = "查询未分配条码组合")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<PageResult<ProductBarcodeVO>> queryCandidates(@Valid @ModelAttribute ProductSkuQueryDTO query) {
        // 交给款号聚合校验归属、字段与业务状态。
        return ResponseDTO.ok(service.queryBarcodes(query, true));
    }

    /**
     * 读取条码管理详情。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param id 规格标识
     * @return 读取条码管理详情结果
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"product:item:query", "product:barcode:query"}, type = "admin")
    @Operation(summary = "读取条码管理详情")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductBarcodeVO> queryDetail(@PathVariable Long id) {
        // 交给款号聚合校验归属、字段与业务状态。
        return ResponseDTO.ok(service.queryBarcode(id));
    }

    /**
     * 导出条码管理。执行流程：校验请求 -> 读取或写入已授权规格 -> 空记录返回业务错误，有数据则下载工作簿。
     *
     * @param query 完整筛选条件
     * @param response 文件或业务错误响应
     * @throws IOException 写入响应失败
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"product:item:query", "product:barcode:query", "product:barcode:export"}, type = "admin")
    @Operation(summary = "导出条码管理")
    @OperateLog(recordResponseData = false)
    public void exportRows(@Validated(PageParam.Filter.class) @ModelAttribute ProductSkuQueryDTO query, HttpServletResponse response) throws IOException {
        // 按当前完整条件导出，空结果采用统一错误响应。
        var rows = service.exportBarcodes(query);
        if (rows.isEmpty()) {
            // 返回业务错误，避免客户端下载伪成功空文件。
            responses.write(response, ResponseDTO.userErrorParam("当前筛选条件下没有可导出的记录"));
            return;
        }
        // 统一导出器按照已登记的列权限组织单元格。
        ExcelUtil.exportExcel(response, "条码管理.xlsx", "条码管理", ProductBarcodeExcelVO.class, rows);
    }

    /**
     * 新增规格条码。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param input 本次业务字段
     * @return 新增规格条码结果
     */
    @PostMapping
    @SaCheckPermission(value = {"product:item:query", "product:barcode:query", "product:barcode:add"}, type = "admin")
    @Operation(summary = "新增规格条码")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<String> create(@Valid @RequestBody ProductBarcodeAddDTO input) {
        // 交给款号聚合校验归属、字段与业务状态。
        return ResponseDTO.ok(service.createBarcode(input));
    }

    /**
     * 修改规格条码。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param input 本次业务字段
     * @return 修改规格条码结果
     */
    @PutMapping
    @SaCheckPermission(value = {"product:item:query", "product:barcode:query", "product:barcode:update"}, type = "admin")
    @Operation(summary = "修改规格条码")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> update(@Valid @RequestBody ProductBarcodeUpdateDTO input) {
        // 交给款号聚合校验归属、字段与业务状态。
        service.updateBarcode(input);
        return ResponseDTO.ok();
    }

    /**
     * 切换规格条码启停状态。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param input 目标规格、版本和状态
     * @return 切换规格条码启停状态结果
     */
    @PutMapping("/status")
    @SaCheckPermission(value = {"product:item:query", "product:barcode:query", "product:barcode:status"}, type = "admin")
    @Operation(summary = "切换规格条码启停状态")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody ProductBarcodeUpdateDTO.Status input) {
        // 交给款号聚合校验归属、字段与业务状态。
        service.changeBarcodeStatus(input);
        return ResponseDTO.ok();
    }

    /**
     * 审核条码。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param input 目标规格及版本
     * @return 审核条码结果
     */
    @PutMapping("/approval")
    @SaCheckPermission(value = {"product:item:query", "product:barcode:query", "product:barcode:approve"}, type = "admin")
    @Operation(summary = "审核条码")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateApproval(@Valid @RequestBody ProductBarcodeUpdateDTO.Review input) {
        // 交给款号聚合校验归属、字段与业务状态。
        service.reviewBarcode(input, true);
        return ResponseDTO.ok();
    }

    /**
     * 撤销条码审核。执行流程：校验请求 -> 读取或写入已授权规格 -> 返回统一响应。
     *
     * @param input 目标规格及版本
     * @return 撤销条码审核结果
     */
    @PutMapping("/revocation")
    @SaCheckPermission(value = {"product:item:query", "product:barcode:query", "product:barcode:revoke"}, type = "admin")
    @Operation(summary = "撤销条码审核")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateRevocation(@Valid @RequestBody ProductBarcodeUpdateDTO.Review input) {
        // 交给款号聚合校验归属、字段与业务状态。
        service.reviewBarcode(input, false);
        return ResponseDTO.ok();
    }
}
