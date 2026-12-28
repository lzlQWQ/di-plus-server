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
    /** 预收款单。 */
    advance("预收款单", "financeAdvance", false, false, false),
    /** 应收调账单。 */
    receivableadjust("应收调账单", "financeReceivableadjust", false, false, true);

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
    public final List<String> columns = List.of("subjectId", "amount", "reason");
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
        // 预收独有账户和参考号，其他入口不接受这两项。
        headers = !payable && !opening && !reason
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

    /** 发起方仅限异常费用和预收。 */
    public boolean matchSource() {
        return this == payableexpense || this == advance;
    }

    /** 按当前方向确定另一侧的有效入口，禁止跨应收和应付关联。 */
    public List<FinanceKind> counterparts() {
        return switch (this) {
            case payableexpense -> List.of(payableopening, payableadjust);
            case advance -> List.of(receivableopening, receivableadjust);
            case payableopening, payableadjust -> List.of(payableexpense);
            case receivableopening, receivableadjust -> List.of(advance);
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

    /** 识别预收款 -> 仅预收款逐行限正数，其他单据直接按正负方向入账。 */
    public boolean positiveOnly() {
        return this == advance;
    }

    /** 固定状态动作 -> 输出与后台授权一致的操作码。 */
    public List<String> transitions() {
        return List.of("approve", "unapprove", "post", "reverse", "void");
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
