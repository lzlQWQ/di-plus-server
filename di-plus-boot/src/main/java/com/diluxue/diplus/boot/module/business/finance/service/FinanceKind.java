package com.diluxue.diplus.boot.module.business.finance.service;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;

import java.util.List;
import java.util.stream.Stream;
import java.util.Locale;
import lombok.RequiredArgsConstructor;

/**
 * 财务入口与编号、字段、业务动作、数据范围的固定映射。
 * @author DiPlus
 * @since 2026/12/28
 */
public enum FinanceKind implements BaseEnum {
    /** 应付款期初。 */
    payableopening("应付款期初", "financePayableopening", true, true, false),
    /** 应付调账单。 */
    payableadjust("应付调账单", "financePayableadjust", true, false, true),
    /** 应付异常费用单。 */
    payableexpense("应付异常费用单", "financePayableexpense", true, false, true),
    /** 应收款期初。 */
    receivableopening("应收款期初", "financeReceivableopening", false, true, false),
    /** 预付款单。 */
    prepayment("预付款单", "financePrepayment", true, false, false),
    /** 预收款单。 */
    advance("预收款单", "financeAdvance", false, false, false),
    /** 应收调账单。 */
    receivableadjust("应收调账单", "financeReceivableadjust", false, false, true),
    /** 应收异常费用按正负值独立入账，不再通过调账二次入账。 */
    receivableexpense("应收异常费用单", "financeReceivableexpense", false, false, true),
    /** 应收对账单。 */
    receivablestatement("应收对账单", "financeReceivablestatement", false, false, false),
    /** 应付对账单。 */
    payablestatement("应付对账单", "financePayablestatement", true, false, false),
    /** 收款单。 */
    receipt("收款单", "financeReceipt", false, false, false),
    /** 付款单。 */
    payout("付款单", "financePayout", true, false, false);

    /** 入口展示名称。 */
    public final String title;
    /** 静态字段和页面设计资源，新增使用同名 Create 资源。 */
    public final String resource;
    /** 操作权限前缀。 */
    public final String permission;
    /** 往来方向，应付与应收不合并。 */
    public final boolean payable;
    /** 同一对象与币种只允许一张已过账期初。 */
    public final boolean opening;
    /** 主表可维护字段。 */
    public final List<String> headers;
    /** 独占明细列，继承整组权限。 */
    public final List<String> columns;
    /** 强制必填，页面设计不能取消。 */
    public final List<String> required;
    /** 部门与创建人的独立范围。 */
    public final DataScopeTypeEnum scope;
    /** 各模块的自动发号场景。 */
    public final BizOrderTypeEnum number;

    /** 固定入口 -> 绑定资源和权限 -> 确定收款专用列与原因必填范围。 */
    FinanceKind(String title, String resource, boolean payable, boolean opening, boolean reason) {
        this.title = title;
        this.resource = resource;
        this.payable = payable;
        this.opening = opening;
        // 入口名称取自枚举，不拼接请求中的任意类型。
        permission = "finance:" + name() + ":";
        // 范围和编号采用相同的登记名，缺失时在初始化阶段暴露。
        String key = "FINANCE_" + name().toUpperCase(Locale.ROOT);
        scope = DataScopeTypeEnum.valueOf(key);
        number = BizOrderTypeEnum.valueOf(key);
        // 来源行用于对账、预付款和收付款，预收预付及普通收付款另需本公司账户。
        columns = linked() ? List.of("sourceType","sourceId","subjectId","amount","reason")
                : List.of("subjectId","amount","reason");
        headers = ("prepayment".equals(name()) || "receipt".equals(name()))
                ? List.of("date", "partnerType", "partnerId", "currencyId", "exchangeRate", "accountId", "receiptNo", "remark",
                        "imageFileId1", "imageFileId2")
                : ("payablestatement".equals(name()) || "receivableexpense".equals(name()))
                ? List.of("date", "partnerType", "partnerId", "currencyId", "exchangeRate", "remark", "imageFileId1", "imageFileId2")
                : hasAccount()
                ? List.of("date", "partnerType", "partnerId", "currencyId", "exchangeRate", "accountId", "receiptNo", "remark")
                : "payableexpense".equals(name())
                ? List.of("date", "partnerType", "partnerId", "currencyId", "exchangeRate", "remark",
                        "fabricPurchaseId", "accessoryPurchaseId", "processId", "processInId", "imageFileId1", "imageFileId2")
                : List.of("date", "partnerType", "partnerId", "currencyId", "exchangeRate", "remark");
        // 原币金额、汇率和科目在所有单据均需填写。
        required = Stream.concat(headers.stream(), columns.stream())
                .filter(k -> !FinanceExpenseSources.extra(k))
                .filter(k -> !k.equals("remark") && !k.equals("receiptNo") && (reason || !k.equals("reason"))).toList();
    }

    /** 枚举构造期间只根据固定名称判别，不能引用未初始化的枚举项。 */
    public boolean statement() { return name().endsWith("statement"); }

    /** 分次收付单据。 */
    public boolean cash() { return "receipt".equals(name()) || "payout".equals(name()); }

    /** 收付账户填写入口。 */
    public boolean hasAccount() { return cash() || "advance".equals(name()) || "prepayment".equals(name()); }

    /** 每行必须有可追溯的来源。 */
    public boolean linked() { return cash() || statement() || "prepayment".equals(name()); }

    /** 从非财务原单取数，查询和操作均须复核原业务范围。 */
    public boolean externalOrigin() { return statement() || this == prepayment; }

    /** 只接受与入口方向相符的固定来源。 */
    public List<String> sourceTypes() {
        return switch (this) {
            case receivablestatement -> List.of("SALE", "SALE_RETURN");
            case payablestatement -> List.of("SUPPLY", "COOP");
            case receipt -> List.of("receivablestatement", "receivableopening", "receivableadjust", "receivableexpense");
            case payout -> List.of("payablestatement", "payableopening", "payableadjust", "payableexpense");
            case prepayment -> List.of("FABRIC_PURCHASE", "ACCESSORY_PURCHASE", "BUY", "PROCESS", "MATERIAL");
            default -> List.of();
        };
    }

    /** 发起方仅限异常费用、预收和预付。 */
    public boolean matchSource() {
        return this == payableexpense || this == advance || this == prepayment;
    }

    /** 按当前方向确定另一侧的有效入口，禁止跨应收和应付关联。 */
    public List<FinanceKind> counterparts() {
        return switch (this) {
            case payableexpense, prepayment -> List.of(payableopening, payableadjust, payablestatement);
            case advance -> List.of(receivableopening, receivableadjust, receivableexpense, receivablestatement);
            case receipt, payout -> List.of();
            case payableopening, payableadjust, payablestatement -> List.of(payableexpense, prepayment);
            case receivableopening, receivableadjust, receivableexpense, receivablestatement -> List.of(advance);
        };
    }

    /** 核销子表单独流转，撤回、作废均为终态。 */
    @RequiredArgsConstructor
    public enum MatchStatus implements BaseEnum {
        /** 已预占。 */
        DRAFT("草稿"),
        /** 已生效。 */
        CONFIRMED("确认"),
        /** 已释放。 */
        WITHDRAWN("撤回"),
        /** 未生效释放。 */
        VOID("作废");

        /** 状态中文名。 */
        private final String title;
        /** 枚举名作为持久化值。 */
        public String getValue() { return name(); }
        /** 展示中文名称。 */
        public String getDesc() { return title; }
    }

    /** 预收预付和普通收付款逐行限正数，其他单据直接按正负方向入账。 */
    public boolean positiveOnly() {
        return this == advance || this == prepayment || cash();
    }

    /** 应收财审只适用于异常费用、对账和收款类单据。 */
    public boolean receivableReview() {
        return this == receivableexpense || this == receivablestatement || this == receipt || this == advance;
    }

    /** 固定状态动作 -> 输出与后台授权一致的操作码。 */
    public List<String> transitions() {
        return statement() ? List.of("approve", "unapprove", "post", "reverse", "void", "settle", "unsettle")
                : List.of("approve", "unapprove", "post", "reverse", "void");
    }

    /** 固定入口 -> 提取数据库类别。 */
    public String getValue() { return name(); }
    /** 读取标题 -> 用作枚举中文说明。 */
    public String getDesc() { return title; }

    /** 财务单据生命周期。 */
    @RequiredArgsConstructor
    public enum Status implements BaseEnum {
        /** 草稿。 */
        DRAFT("草稿"),
        /** 已审核。 */
        APPROVED("已审核"),
        /** 已过账。 */
        POSTED("已过账"),
        /** 已冲销。 */
        REVERSED("已冲销"),
        /** 已作废。 */
        VOID("已作废");

        /** 中文展示名称。 */
        public final String title;
        /** 读取枚举名 -> 用作持久化值。 */
        public String getValue() { return name(); }
        /** 读取标题 -> 用作导出说明。 */
        public String getDesc() { return title; }
    }

    /** 往来档案类别。 */
    @RequiredArgsConstructor
    public enum Partner implements BaseEnum {
        /** 供应商。 */
        SUPPLIER("供应商"),
        /** 加工厂。 */
        FACTORY("加工厂"),
        /** 客户。 */
        CUSTOMER("客户");

        /** 中文展示名称。 */
        public final String title;
        /** 读取枚举名 -> 用作持久化值。 */
        public String getValue() { return name(); }
        /** 读取标题 -> 用作导出说明。 */
        public String getDesc() { return title; }
    }
}
