package com.diluxue.diplus.boot.module.business.stock.incoming.constant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 客供来料加工单据状态。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum IncomingStatus implements BaseEnum {
    /** 草稿。 */
    DRAFT("草稿"),
    /** 已审核。 */
    APPROVED("已审核"),
    /** 已过账。 */
    POSTED("已过账"),
    /** 已冲销。 */
    REVERSED("已冲销"),
    /** 已作废。 */
    CANCELLED("已作废");

    /** 业务中文名称。 */
    private final String desc;

    /** 直接以枚举名作稳定编码。 */
    @Override
    public String getValue() {
        return name();
    }
}
