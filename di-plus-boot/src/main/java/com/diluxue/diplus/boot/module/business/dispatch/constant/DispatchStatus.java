package com.diluxue.diplus.boot.module.business.dispatch.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 派工状态。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum DispatchStatus implements BaseEnum {
    /** 计划中。 */
    DRAFT("DRAFT", "计划中"),
    /** 待主管确认。 */
    APPROVED("APPROVED", "待主管确认"),
    /** 待上线。 */
    READY("READY", "待上线"),
    /** 生产中。 */
    ONLINE("ONLINE", "生产中"),
    /** 已下线。 */
    OFFLINE("OFFLINE", "已下线"),
    /** 交接待收。 */
    PENDING("PENDING", "交接待收"),
    /** 已签收。 */
    RECEIVED("RECEIVED", "已签收"),
    /** 返工中。 */
    REWORK("REWORK", "返工中"),
    /** 已取消。 */
    CANCELLED("CANCELLED", "已取消");

    /** 持久化状态编码。 */
    private final String value;
    /** 界面及审计中文名称。 */
    private final String desc;
}
