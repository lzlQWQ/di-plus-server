package com.diluxue.diplus.boot.module.business.workstation.equipment.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 设备组与机台启停状态。设备组与下属机台分别控制。
 * @author Codex
 * @since 2026/12/31
 */
@Getter
@RequiredArgsConstructor
public enum WorkstationEquipmentStatus implements BaseEnum {
    /** 设备组与机台均启用时才能排入工位方案。 */
    ENABLED("启用"),
    /** 停用后仍可追溯历史，不能新增分配。 */
    DISABLED("停用");

    /** 业务界面和导出的中文名称。 */
    private final String desc;

    /** 持久化类型标识 -> 取枚举常量名，避免显示文字改动影响既有目录。 */
    @Override
    public String getValue() {
        // 接口与持久化使用相同的稳定字符串标识。
        return name();
    }
}
