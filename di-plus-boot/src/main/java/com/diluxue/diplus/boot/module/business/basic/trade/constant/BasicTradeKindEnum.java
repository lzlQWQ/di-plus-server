package com.diluxue.diplus.boot.module.business.basic.trade.constant;

import java.util.Arrays;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 进出口基础档案类别，费用项目可建立同类别树，港杂费从属于港口。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum BasicTradeKindEnum {
    PORT("港口"), PORT_FEE("港杂费"), OWNER("船东"), SHIPPING("运费"),
    INBOUND("进口费用"), OUTBOUND("出口费用"), FOREIGN("外贸费用");

    /** 业务界面和表内保存的项目类别。 */
    private final String label;

    /** 未登记的种类返回空，由保存入口拒绝。 */
    public static BasicTradeKindEnum parse(String label) {
        return Arrays.stream(values()).filter(item -> item.label.equals(label)).findFirst().orElse(null);
    }

    /** 港杂费必须归属港口，费用树限同类，独立港口和船东不挂上级。 */
    public boolean accepts(String parent) {
        return switch (this) {
            case PORT_FEE -> PORT.label.equals(parent);
            case PORT, OWNER -> parent == null;
            default -> parent == null || label.equals(parent);
        };
    }
}
