package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 预警转单前的最新计算结果。数量全部使用十进制字符串，空上限表示按下限补足。
 *
 * @param warehouseId 仅管理端预览使用的生效规则仓库主键
 * @param safetyId 仅管理端预览使用的安全库存单头主键，规则明细键仍为 id
 * @author DiPlus
 * @since 2026/12/28
 */
public record StockWarningPurchaseVO(String id, String category, String itemId, String itemCode, String itemName,
                                     String warehouseName, String unit, String color, String spec, String materialBarcode,
                                     String balance, String reserved, String available,
                                     String lowerQuantity, String upperQuantity, String draftQuantity,
                                     String transitQuantity, String suggestedQuantity, List<History> purchaseHistory,
                                     @Schema(hidden = true) @JsonInclude(JsonInclude.Include.NON_NULL) String warehouseId,
                                     @Schema(hidden = true) @JsonInclude(JsonInclude.Include.NON_NULL) String safetyId) {
    /** 仅列出当前规则转出的采购，id 是采购单头主键，删除的草稿以 DELETED 保留追溯。 */
    public record History(String id, String orderNo, String status, String quantity) {}
}
