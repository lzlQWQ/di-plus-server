package com.diluxue.diplus.boot.module.business.annual.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 年度企划与分配状态。
 * @author DiPlus
 * @since 2026/12/31
 */
@Getter
@RequiredArgsConstructor
public enum AnnualStatus implements BaseEnum {
    /** 草稿。 */
    DRAFT("草稿"),
    /** 已审核。 */
    APPROVED("已审核"),
    /** 已作废。 */
    VOID("已作废");

    /** 界面及导出名称。 */
    private final String desc;

    /** 固定状态码由枚举名提供，中文名称变化不影响存量记录。 */
    @Override
    public String getValue() {
        return name();
    }
}
