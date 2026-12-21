package com.diluxue.diplus.base.module.support.serialnumber.constant;

import lombok.AllArgsConstructor;
import lombok.Getter;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 单据序列号 枚举
 *
 * @author lzl
 * @date 2026-08-19
 */
@AllArgsConstructor
@Getter
public enum SerialNumberIdEnum implements BaseEnum {

    ORDER(1, "订单id"),

    CONTRACT(2, "合同id"),

    ;

    private final Integer id;

    private final String desc;

    @Override
    public Integer getValue() {
        return id;
    }

    @Override
    public String toString() {
        return "SerialNumberIdEnum{" +
                "id=" + id +
                ", desc='" + desc + '\'' +
                '}';
    }
}
