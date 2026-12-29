package com.diluxue.diplus.boot.module.business.stock.incoming.constant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 客供来料加工流转动作。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum IncomingAction implements BaseEnum {
    /** 审核。 */
    APPROVE("审核"),
    /** 撤审。 */
    UNAPPROVE("撤审"),
    /** 过账。 */
    POST("过账"),
    /** 冲销。 */
    REVERSE("冲销"),
    /** 作废。 */
    CANCEL("作废");

    /** 业务中文名称。 */
    private final String desc;

    /** 直接以枚举名作稳定编码。 */
    @Override
    public String getValue() {
        return name();
    }
}
