package com.diluxue.diplus.boot.module.business.product.item.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductUsageQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductUsagePageVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductUsageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 按已授权的款号查询跨业务使用记录。
 *
 * @author Codex
 * @since 2026/12/28
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "档案使用记录")
@RequestMapping("/admin/product/item")
public class ProductUsageController {
    private final ProductUsageService service;

    /**
     * 检查款号使用记录操作权，再查授权内的目标记录。
     *
     * @param id 款号主键
     * @param query 目标业务和分页条件
     * @return 可见记录及列
     */
    @GetMapping("/{id}/usage")
    @SaCheckPermission(value = {"product:item:query", "product:item:usage"}, type = "admin")
    @Operation(summary = "分页查询款号使用记录")
    @OperateLog(recordResponseData = false)
    public ResponseDTO<ProductUsagePageVO> queryStyle(@PathVariable @Positive Long id,
            @Valid @ModelAttribute ProductUsageQueryDTO query) {
        return ResponseDTO.ok(service.queryStyle(id, query));
    }
}
