package com.diluxue.diplus.boot.module.business.basic.warehouse.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import java.util.Arrays;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 仓库仓库类型，导入、表单和导出共用。
 * @author lzl
 */
@Getter
@RequiredArgsConstructor
public enum WarehouseQualityEnum implements BaseEnum {
    /** 正品仓。 */
    STANDARD(1, "正品仓"),
    /** B品仓。 */
    SECOND(2, "B品仓"),
    /** 次品仓。 */
    DEFECTIVE(3, "次品仓"),
    /** 配件仓。 */
    PART(4, "配件仓"),
    /** 退货仓。 */
    RETURN(5, "退货仓");

    /** 入库编码。 */
    private final Integer value;
    /** 表单及工作簿的中文名称。 */
    private final String desc;

    /** 按编码解析：匹配目录 -> 返回业务项；非法编码直接失败。 */
    public static WarehouseQualityEnum of(Integer code) {
        // 非法编码不能按默认项展示。
        return Arrays.stream(values()).filter(item -> item.equalsValue(code)).findFirst().orElseThrow();
    }
}
