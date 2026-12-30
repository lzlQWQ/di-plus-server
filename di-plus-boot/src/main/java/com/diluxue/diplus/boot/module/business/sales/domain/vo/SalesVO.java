package com.diluxue.diplus.boot.module.business.sales.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonValue;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 对外使用经权限裁剪的入口专属投影，未授权的属性不生成键。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public record SalesVO(@JsonValue Map<String, Object> fields) {
    /** 已授权记录及总数。 */
    public record Listing(long total, List<SalesVO> list) {}

    /** 受控操作摘要，禁止附带操作者主键、价格、备注及变更前后原文。 */
    public record History(LocalDateTime occurTime, String operation) {}

    /** 仅返回已授权的待领标签，管理端按可见规格读取扩展，不附带销售单或销售行主键。 */
    public record PieceCode(Integer seq, String sku, String pieceCode,
            @Schema(hidden = true) @JsonProperty(access = JsonProperty.Access.READ_ONLY)
            @JsonInclude(JsonInclude.Include.NON_NULL) String skuId) {}
}
