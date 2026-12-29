package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 样衣仓的一次动作固定对应一件增减。借还业务由借单驱动，不提供手工调整入口。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum SampleStockActionEnum implements BaseEnum {
    /** 实物首次入库或重新收回。 */
    RECEIPT("入库", 1),
    /** 正常发出。 */
    ISSUE("出库", -1),
    /** 抵消入库。 */
    REVERSE_IN("入库冲销", -1),
    /** 抵消发出。 */
    REVERSE_OUT("出库冲销", 1),
    /** 已审借单发出。 */
    BORROW("样衣借出", -1),
    /** 借单撤审退回原仓。 */
    REVOKE("借出冲销", 1),
    /** 扫码归还。 */
    RETURN("归还入库", 1);

    /** 流水显示的业务名称。 */
    private final String desc;
    /** 实存的有符号变化量。 */
    private final int delta;

    /** 读取枚举常量 -> 生成不可由请求指定的持久化动作编码。 */
    @Override
    public String getValue() {
        // 统一数据库枚举名与审计动作。
        return name();
    }
}
