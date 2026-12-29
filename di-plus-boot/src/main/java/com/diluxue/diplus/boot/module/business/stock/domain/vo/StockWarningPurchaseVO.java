package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import java.util.List;

/**
 * 预警转单前的最新计算结果。数量全部使用十进制字符串，空上限表示按下限补足。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public record StockWarningPurchaseVO(String id, String category, String itemId, String itemCode, String itemName,
                                     String warehouseName, String unit, String color, String spec, String materialBarcode,
                                     String balance, String reserved, String available,
                                     String lowerQuantity, String upperQuantity, String draftQuantity,
                                     String transitQuantity, String suggestedQuantity, List<History> purchaseHistory) {
    /** 仅列出当前规则转出的采购，删除的草稿以 DELETED 保留追溯。 */
    public record History(String id, String orderNo, String status, String quantity) {}
}
