package com.diluxue.diplus.boot.module.business.srm.profile.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 准入、开票与整档状态审批编码。枚举名与存储值保持一致。
 * @author DiPlus
 * @since 2026/12/29
 */
public final class ProfileEnum {
    /** 仅用作业务枚举的命名空间。 */
    private ProfileEnum() {}

    /** 准入、资料变更、启用、停用、清退。 */
    @Getter
    @RequiredArgsConstructor
    public enum Action implements BaseEnum {
        /** 准入。 */
        ADMIT("准入"),
        /** 资料变更。 */
        CHANGE("资料变更"),
        /** 启用。 */
        ENABLE("启用"),
        /** 停用。 */
        DISABLE("停用"),
        /** 清退。 */
        EXIT("清退");

        /** 中文含义。 */
        private final String desc;

        /** 枚举名 -> 稳定业务编码。 */
        @Override public String getValue() { return name(); }
    }

    /** 直接归档、按顺序办理的总监节点及历史财务复核。 */
    @Getter
    @RequiredArgsConstructor
    public enum Stage implements BaseEnum {
        /** 普通准入和资料变更由系统校验并归档，没有审批人。 */
        ARCHIVE("直接归档"),
        /** 启停清退的第一位总监。 */
        DIRECTOR1("供应链总监"),
        /** 启停清退的第二位总监。 */
        DIRECTOR2("设计总监"),
        /** 仅保留既有在途单据的财务复核。 */
        FINANCE("财务复核");

        /** 中文含义。 */
        private final String desc;

        /** 枚举名 -> 稳定业务编码。 */
        @Override public String getValue() { return name(); }
    }

    /** 在审、同意、驳回、退回、撤回。 */
    @Getter
    @RequiredArgsConstructor
    public enum State implements BaseEnum {
        /** 在审。 */
        PENDING("在审"),
        /** 同意。 */
        APPROVED("同意"),
        /** 驳回。 */
        REJECTED("驳回"),
        /** 退回。 */
        RETURNED("退回"),
        /** 撤回。 */
        WITHDRAWN("撤回");

        /** 中文含义。 */
        private final String desc;

        /** 枚举名 -> 稳定业务编码。 */
        @Override public String getValue() { return name(); }
    }

    /** 可开票、不可开票、待确认。 */
    @Getter
    @RequiredArgsConstructor
    public enum Ability implements BaseEnum {
        /** 可开票。 */
        YES("可开票"),
        /** 不可开票。 */
        NO("不可开票"),
        /** 待确认。 */
        UNKNOWN("待确认");

        /** 中文含义。 */
        private final String desc;

        /** 枚举名 -> 稳定业务编码。 */
        @Override public String getValue() { return name(); }
    }

    /** 专票、普票、无。 */
    @Getter
    @RequiredArgsConstructor
    public enum Kind implements BaseEnum {
        /** 专票。 */
        SPECIAL("专票"),
        /** 普票。 */
        NORMAL("普票"),
        /** 无。 */
        NONE("无");

        /** 中文含义。 */
        private final String desc;

        /** 枚举名 -> 稳定业务编码。 */
        @Override public String getValue() { return name(); }
    }

    /** 面料、辅料、面辅料、加工厂。 */
    @Getter
    @RequiredArgsConstructor
    public enum Supply implements BaseEnum {
        /** 面料。 */
        FABRIC("面料"),
        /** 辅料。 */
        TRIM("辅料"),
        /** 面辅料。 */
        BOTH("面辅料"),
        /** 加工厂。 */
        FACTORY("加工厂");

        /** 中文含义。 */
        private final String desc;

        /** 枚举名 -> 稳定业务编码。 */
        @Override public String getValue() { return name(); }
    }
}
