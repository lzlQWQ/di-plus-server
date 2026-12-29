package com.diluxue.diplus.boot.module.business.srm.evidence.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.RequiredArgsConstructor;

/**
 * 评分证据分组，仅用于展示和定位，不代表评分值。
 * @author DiPlus
 * @since 2026/12/29
 */
@RequiredArgsConstructor
public enum EvidenceKind implements BaseEnum {
    /** 工厂样单及来源。 */
    SAMPLE("开发打样"),
    /** 应交行的准时足量情况。 */
    DELIVERY("采购交付"),
    /** 收货检验批次。 */
    QUALITY("质量"),
    /** 有效报价档位。 */
    PRICE("价格"),
    /** 采购进度及净入库。 */
    PURCHASE("采购与退货"),
    /** 供应商外购与工厂加工。 */
    COOPERATION("外协"),
    /** 按往来身份和币种隔离的流水。 */
    FINANCE("财务往来");

    /** 中文显示名称。 */
    private final String title;

    /** 读取稳定枚举名 -> 返回客户端分组键。 */
    @Override
    public String getValue() {
        // 只取当前枚举名。
        return name();
    }

    /** 读取固定标题 -> 返回中文名称。 */
    @Override
    public String getDesc() {
        return title;
    }
}
