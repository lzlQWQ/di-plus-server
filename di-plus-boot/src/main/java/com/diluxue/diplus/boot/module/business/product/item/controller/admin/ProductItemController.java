package com.diluxue.diplus.boot.module.business.product.item.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * 款号档案及货品规格管理端入口。
 *
 * @author Codex
 * @since 2026/12/22
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/product/item")
@Tag(name = "款号档案")
public class ProductItemController {

    private final ProductItemService service;

    /**
     * 查询款号分页。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param query 筛选和分页条件
     * @return 查询款号分页结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "product:item:query", type = "admin")
    @Operation(summary = "查询款号分页")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<PageResult<ProductItemVO>> queryPage(@Valid @ModelAttribute ProductItemQueryDTO query) {
        // 交由款号服务执行查询款号分页，拒绝时由全局异常处理器响应
        return ResponseDTO.ok(service.queryPage(query));
    }

    /**
     * 读取款号档案。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param id 待查款号
     * @param ownerSetId 内建款限定的套装 ID
     * @return 读取款号档案结果
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "product:item:query", type = "admin")
    @Operation(summary = "读取款号档案")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductItemVO> queryDetail(@PathVariable Long id, @RequestParam(required = false) Long ownerSetId) {
        // 交由款号服务执行读取款号档案，拒绝时由全局异常处理器响应
        return ResponseDTO.ok(service.queryDetail(id, ownerSetId));
    }

    /**
     * 新增款号。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次新增款号请求
     * @return 新增款号结果
     */
    @PostMapping
    @SaCheckPermission(value = "product:item:add", type = "admin")
    @Operation(summary = "新增款号")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<String> create(@Valid @RequestBody ProductItemAddDTO input) {
        // 交由款号服务执行新增款号，拒绝时由全局异常处理器响应
        return ResponseDTO.ok(service.create(input));
    }

    /**
     * 编辑款号。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次编辑款号请求
     * @return 编辑款号结果
     */
    @PutMapping
    @SaCheckPermission(value = "product:item:update", type = "admin")
    @Operation(summary = "编辑款号")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> update(@Valid @RequestBody ProductItemUpdateDTO input) {
        // 交由款号服务执行编辑款号，拒绝时由全局异常处理器响应
        service.update(input);
        // 事务成功后无须回传业务数据
        return ResponseDTO.ok();
    }

    /**
     * 删除款号。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次删除款号请求
     * @return 删除款号结果
     */
    @DeleteMapping
    @SaCheckPermission(value = "product:item:delete", type = "admin")
    @Operation(summary = "删除款号")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> delete(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行删除款号，拒绝时由全局异常处理器响应
        service.delete(input);
        // 事务成功后无须回传业务数据
        return ResponseDTO.ok();
    }

    /**
     * 切换款号启停。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次切换款号启停请求
     * @return 切换款号启停结果
     */
    @PutMapping("/status")
    @SaCheckPermission(value = "product:item:status", type = "admin")
    @Operation(summary = "切换款号启停")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行切换款号启停，拒绝时由全局异常处理器响应
        service.updateStatus(input);
        // 事务成功后无须回传业务数据
        return ResponseDTO.ok();
    }

    /**
     * 生成缺失规格。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次生成缺失规格请求
     * @return 生成缺失规格结果
     */
    @PostMapping("/sku")
    @SaCheckPermission(value = "product:item:generate", type = "admin")
    @Operation(summary = "生成缺失规格")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Integer> generateSkus(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行生成缺失规格，拒绝时由全局异常处理器响应
        return ResponseDTO.ok(service.generateSkus(input));
    }

    /**
     * 切换规格启停。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次切换规格启停请求
     * @return 切换规格启停结果
     */
    @PutMapping("/sku/status")
    @SaCheckPermission(value = "product:item:status", type = "admin")
    @Operation(summary = "切换规格启停")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateSkuStatus(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行切换规格启停，拒绝时由全局异常处理器响应
        service.updateSkuStatus(input);
        // 事务成功后无须回传业务数据
        return ResponseDTO.ok();
    }

    /**
     * 按默认价刷新未审规格。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次按默认价刷新未审规格请求
     * @return 按默认价刷新未审规格结果
     */
    @PutMapping("/sku/price")
    @SaCheckPermission(value = "product:item:price", type = "admin")
    @Operation(summary = "按默认价刷新未审规格")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Integer> updatePrices(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行按默认价刷新未审规格，拒绝时由全局异常处理器响应
        return ResponseDTO.ok(service.updatePrices(input));
    }

    /**
     * 变更规格价格审核状态。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次变更规格价格审核状态请求
     * @return 变更规格价格审核状态结果
     */
    @PutMapping("/sku/approval")
    @SaCheckPermission(value = "product:item:approve", type = "admin")
    @Operation(summary = "变更规格价格审核状态")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updatePriceApproval(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行变更规格价格审核状态，拒绝时由全局异常处理器响应
        service.approvePrice(input);
        // 事务成功后无须回传业务数据
        return ResponseDTO.ok();
    }

    /**
     * 维护套装规格对照。执行流程：接收请求 -> 委托服务核对范围和业务条件 -> 返回统一响应。
     *
     * @param input 本次维护套装规格对照请求
     * @return 维护套装规格对照结果
     */
    @PutMapping("/sku/mapping")
    @SaCheckPermission(value = "product:item:mapping", type = "admin")
    @Operation(summary = "维护套装规格对照")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> updateMappings(@Valid @RequestBody ProductItemActionDTO input) {
        // 交由款号服务执行维护套装规格对照，拒绝时由全局异常处理器响应
        service.updateMappings(input);
        // 事务成功后无须回传业务数据
        return ResponseDTO.ok();
    }
}
