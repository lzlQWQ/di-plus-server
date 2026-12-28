package com.diluxue.diplus.boot.module.business.product.item.domain.dto.query;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 档案使用记录只按已登记的业务资源切换，不接受表名、列名和自定义排序。
 *
 * @param target 目标业务资源码，服务端根据来源档案校验可用集合
 * @param pageNum 页号
 * @param pageSize 每页记录数
 * @author Codex
 * @since 2026/12/28
 */
public record ProductUsageQueryDTO(
        @Schema(description = "关联资源码，按档案类型限定", example = "productionOrder")
        @NotBlank @Size(max = 40) String target,
        @Schema(description = "从 1 开始的页号", example = "1") @Min(1) @Max(1000000) int pageNum,
        @Schema(description = "每页 1 至 500 条", example = "20") @Min(1) @Max(500) int pageSize) {
}
