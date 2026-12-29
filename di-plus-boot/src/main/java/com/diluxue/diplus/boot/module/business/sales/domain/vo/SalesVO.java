package com.diluxue.diplus.boot.module.business.sales.domain.vo;

import com.fasterxml.jackson.annotation.JsonValue;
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

    /** 仅在独立件码预览授权和原销售行权限内返回待领用的标签。 */
    public record PieceCode(Integer seq, String sku, String pieceCode) {}
}
