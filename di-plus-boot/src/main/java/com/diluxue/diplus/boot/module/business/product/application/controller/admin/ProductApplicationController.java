package com.diluxue.diplus.boot.module.business.product.application.controller.admin;


import java.util.List;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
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
import org.springframework.web.bind.annotation.RestController;

import com.diluxue.diplus.boot.module.business.product.application.domain.dto.ProductApplicationAddDTO;
import com.diluxue.diplus.boot.module.business.product.application.domain.dto.ProductApplicationUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.application.domain.dto.query.ProductApplicationQueryDTO;
import com.diluxue.diplus.boot.module.business.product.application.domain.vo.ProductApplicationVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBatchDTO;
import com.diluxue.diplus.boot.module.business.product.application.service.ProductApplicationService;

/**
 * 款号申请与批量转款。
 * @author Codex
 * @since 2026/12/29
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/product/application")
@Tag(name = "款号申请")
public class ProductApplicationController {
    private final ProductApplicationService service;

    /** 执行流程：校验请求和操作权限 -> 委托服务查询款号申请 -> 返回成功结果。 */
    @GetMapping("/page")
    @Operation(summary = "查询款号申请")
    @SaCheckPermission(value = {"product:application:query"}, type = "admin")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<PageResult<ProductApplicationVO>> queryPage(@Valid @ModelAttribute ProductApplicationQueryDTO input) {
        // 只返回本次服务调用的明确结果，失败由全局处理。
        return ResponseDTO.ok(service.queryPage(input));
    }

    /** 执行流程：校验请求和操作权限 -> 委托服务读取款号申请 -> 返回成功结果。 */
    @GetMapping("/{id}")
    @Operation(summary = "读取款号申请")
    @SaCheckPermission(value = {"product:application:query"}, type = "admin")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductApplicationVO> queryDetail(@PathVariable Long id) {
        // 只返回本次服务调用的明确结果，失败由全局处理。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 执行流程：校验请求和操作权限 -> 委托服务提交款号申请 -> 返回成功结果。 */
    @PostMapping
    @Operation(summary = "提交款号申请")
    @SaCheckPermission(value = {"product:application:query", "product:application:add"}, type = "admin")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<String> create(@Valid @RequestBody ProductApplicationAddDTO input) {
        // 只返回本次服务调用的明确结果，失败由全局处理。
        return ResponseDTO.ok(service.create(input));
    }

    /** 执行流程：校验请求和操作权限 -> 委托服务修改或重新提交申请 -> 返回成功结果。 */
    @PutMapping
    @Operation(summary = "修改或重新提交申请")
    @SaCheckPermission(value = {"product:application:query", "product:application:update"}, type = "admin")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> update(@Valid @RequestBody ProductApplicationUpdateDTO input) {
        // 只返回本次服务调用的明确结果，失败由全局处理。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 执行流程：校验请求和操作权限 -> 委托服务撤回款号申请 -> 返回成功结果。 */
    @PutMapping("/withdrawals")
    @Operation(summary = "撤回款号申请")
    @SaCheckPermission(value = {"product:application:query", "product:application:withdraw"}, type = "admin")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> executeWithdraw(@Valid @RequestBody ProductBatchDTO.Row input) {
        // 只返回本次服务调用的明确结果，失败由全局处理。
        service.withdraw(input);
        return ResponseDTO.ok();
    }

    /** 执行流程：校验请求和操作权限 -> 委托服务删除已撤回申请 -> 返回成功结果。 */
    @DeleteMapping
    @Operation(summary = "删除已撤回申请")
    @SaCheckPermission(value = {"product:application:query", "product:application:delete"}, type = "admin")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<Void> delete(@Valid @RequestBody ProductBatchDTO.Row input) {
        // 只返回本次服务调用的明确结果，失败由全局处理。
        service.delete(input);
        return ResponseDTO.ok();
    }

    /** 执行流程：校验请求和操作权限 -> 委托服务生成款号 -> 返回成功结果。 */
    @PostMapping("/items")
    @Operation(summary = "生成款号")
    @SaCheckPermission(value = {"product:application:query", "product:application:generate", "product:item:query", "product:item:add"}, type = "admin")
    @OperateLog(recordResponseData = false)
    @RepeatSubmit
    public ResponseDTO<List<String>> generate(@Valid @RequestBody ProductBatchDTO input) {
        // 只返回本次服务调用的明确结果，失败由全局处理。
        return ResponseDTO.ok(service.generate(input));
    }
}
