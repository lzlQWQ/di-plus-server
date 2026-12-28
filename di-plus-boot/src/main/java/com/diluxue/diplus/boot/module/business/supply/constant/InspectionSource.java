package com.diluxue.diplus.boot.module.business.supply.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 检验来源决定 sourceId 所属表及是否生成库存业务额度。
 * @author Codex
 * @since 2026/12/28
 */
@Getter
@RequiredArgsConstructor
public enum InspectionSource implements BaseEnum {
    /** 收货批次，含历史未标记来源的检验。 */
    RECEIPT("RECEIPT", "采购收货"),
    /** 采购行前置检验，不参与合格量。 */
    PURCHASE("PURCHASE", "采购明细"),
    /** 送货前置检验，仅记录结果。 */
    DELIVERY("DELIVERY", "供应商送货"),
    /** 直接按物料检验，无订单或仓库。 */
    MATERIAL("MATERIAL", "物料档案"),
    /** 已过账的采购入库批次，仅可复检。 */
    INBOUND("INBOUND", "入库复检");

    /** 持久化值与请求参数共用。 */
    private final String value;
    /** 供配置及文档使用的中文名称。 */
    private final String desc;

    /** 检查来源 -> 仅历史空值和收货来源有库存业务额度。 */
    public static boolean receipt(String type) {
        // 未登记的非空类型不能生成入退额度。
        return type == null || RECEIPT.equalsValue(type);
    }
}
