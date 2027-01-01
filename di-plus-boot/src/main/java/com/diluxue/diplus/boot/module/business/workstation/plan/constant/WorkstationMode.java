package com.diluxue.diplus.boot.module.business.workstation.plan.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 工位方案类型。
 * @author DiPlus
 * @since 2026/12/31
 */
@Getter
@RequiredArgsConstructor
public enum WorkstationMode implements BaseEnum {
    /** 人员。 */
    PERSON("人员"),
    /** 机台。 */
    MACHINE("机台");

    /** 界面及导出名称。 */
    private final String desc;

    /** 固定状态码由枚举名提供，中文名称变化不影响存量记录。 */
    @Override
    public String getValue() {
        return name();
    }
}
