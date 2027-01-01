package com.diluxue.diplus.boot.module.business.workpay.hours.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 独立计时单据状态。
 * @author Codex
 * @since 2026/12/31
 */
@Getter
@RequiredArgsConstructor
public enum WorkHoursStatus implements BaseEnum {
    /** 尚未审核，可编辑或作废。 */
    DRAFT("草稿"),
    /** 业务审核完成。 */
    APPROVED("已审核"),
    /** 财务复核通过，可供工资单引用。 */
    FINANCED("已财核"),
    /** 不再计入有效计划数量，保留单据历史。 */
    VOID("已作废");

    /** 业务界面和导出的中文名称。 */
    private final String desc;

    /** 持久化类型标识 -> 取枚举常量名，避免显示文字改动影响历史单据。 */
    @Override
    public String getValue() {
        // 接口与持久化使用相同的稳定字符串标识。
        return name();
    }
}
