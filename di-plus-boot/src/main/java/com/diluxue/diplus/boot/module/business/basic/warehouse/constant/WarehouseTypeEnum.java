package com.diluxue.diplus.boot.module.business.basic.warehouse.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import java.util.Arrays;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 仓库类型，导入、表单和导出共用。
 * @author lzl
 */
@Getter
@RequiredArgsConstructor
public enum WarehouseTypeEnum implements BaseEnum {
    /** 成品仓。 */
    FINISHED(1, "成品仓"),
    /** 面料仓。 */
    FABRIC(2, "面料仓"),
    /** 半成品仓。 */
    SEMI_FINISHED(3, "半成品仓"),
    /** 裁片仓。 */
    CUT(4, "裁片仓"),
    /** 辅料仓。 */
    ACCESSORY(5, "辅料仓"),
    /** 包装材料。 */
    PACKING(6, "包装材料"),
    /** 面辅料仓。 */
    MATERIAL(7, "面辅料仓"),
    /** 样衣仓。 */
    SAMPLE(8, "样衣仓"),
    /** 通用仓。 */
    GENERAL(9, "通用仓"),
    /** 面料余料仓。 */
    FABRIC_REMNANT(10, "面料余料仓"),
    /** 辅料余料仓。 */
    ACCESSORY_REMNANT(11, "辅料余料仓"),
    /** 成品面料仓。 */
    FINISHED_FABRIC(12, "成品面料仓"),
    /** 胚布仓。 */
    GREIGE(13, "胚布仓"),
    /** 纱线仓。 */
    YARN(14, "纱线仓"),
    /** 板面料仓。 */
    SAMPLE_FABRIC(15, "板面料仓"),
    /** 板辅料仓。 */
    SAMPLE_ACCESSORY(16, "板辅料仓"),
    /** 板面辅料仓。 */
    SAMPLE_MATERIAL(17, "板面辅料仓"),
    /** 面料线边仓。 */
    FABRIC_LINE(18, "面料线边仓"),
    /** 辅料线边仓。 */
    ACCESSORY_LINE(19, "辅料线边仓"),
    /** 工作站。 */
    STATION(20, "工作站"),
    /** 接驳仓。 */
    TRANSFER(21, "接驳仓");

    /** 入库编码。 */
    private final Integer value;
    /** 表单及工作簿的中文名称。 */
    private final String desc;

    /** 按编码解析：匹配目录 -> 返回业务项；非法编码直接失败。 */
    public static WarehouseTypeEnum of(Integer code) {
        // 非法编码不能按默认项展示。
        return Arrays.stream(values()).filter(item -> item.equalsValue(code)).findFirst().orElseThrow();
    }

    /** 判断调入资格：成品仓、半成品仓和通用仓可作为目标。 */
    public boolean transferTarget() {
        return this == FINISHED || this == SEMI_FINISHED || this == GENERAL;
    }

    /** 判断客户默认仓资格：成品、通用和两类线边仓均可供选择。 */
    public boolean customerTarget() {
        return this == FINISHED || this == GENERAL || this == FABRIC_LINE || this == ACCESSORY_LINE;
    }

    /** 判断多次入库资格：只对半成品及裁片开放。 */
    public boolean multipleReceipts() {
        return this == SEMI_FINISHED || this == CUT;
    }
}
