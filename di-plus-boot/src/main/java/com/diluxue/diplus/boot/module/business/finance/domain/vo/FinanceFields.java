package com.diluxue.diplus.boot.module.business.finance.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/**
 * 按单据登记独立的查看修改与新增填写资源；业务主键和并发版本不参与授权。
 * @author DiPlus
 * @since 2026/12/28
 */
public final class FinanceFields {
    /** 仅提供嵌套模型 -> 禁止构造目录实例。 */
    private FinanceFields() {}

    /** 应付款期初。 */
    @FieldResource(value = "financePayableopening", name = "应付款期初", purpose = FieldResource.Purpose.OUTPUT)
    public static class Payableopening {
        /** 单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 原币合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币合计", editable = false, order = 3)
        private Boolean totalAmount;
        /** 本币合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币合计", editable = false, order = 4)
        private Boolean baseAmount;
        /** 可见往来余额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可见往来余额", editable = false, order = 5)
        private Boolean balance;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 6)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 7)
        private Boolean updateTime;
        /** 审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 8)
        private Boolean approveTime;
        /** 过账时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "过账时间", editable = false, order = 9)
        private Boolean postTime;
        /** 冲销时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "冲销时间", editable = false, order = 10)
        private Boolean reverseTime;
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 往来类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来类型", editable = true, order = 12)
        private Boolean partnerType;
        /** 往来单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 13)
        private Boolean partnerId;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 14)
        private Boolean currencyId;
        /** 汇率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 15)
        private Boolean exchangeRate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 19)
        private Boolean lines;
        /** 凭证科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 20)
        private Boolean subjectId;
        /** 原币金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币金额", editable = true, order = 21)
        private Boolean amount;
        /** 原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 22)
        private Boolean reason;
    }

    /** 应付款期初·新增。 */
    @FieldResource(value = "financePayableopeningCreate", name = "应付款期初·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class PayableopeningCreate {
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 往来类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来类型", editable = true, order = 12)
        private Boolean partnerType;
        /** 往来单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 13)
        private Boolean partnerId;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 14)
        private Boolean currencyId;
        /** 汇率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 15)
        private Boolean exchangeRate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 19)
        private Boolean lines;
        /** 凭证科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 20)
        private Boolean subjectId;
        /** 原币金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币金额", editable = true, order = 21)
        private Boolean amount;
        /** 原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 22)
        private Boolean reason;
    }

    /** 应付调账单。 */
    @FieldResource(value = "financePayableadjust", name = "应付调账单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Payableadjust {
        /** 单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 原币合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币合计", editable = false, order = 3)
        private Boolean totalAmount;
        /** 本币合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币合计", editable = false, order = 4)
        private Boolean baseAmount;
        /** 可见往来余额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可见往来余额", editable = false, order = 5)
        private Boolean balance;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 6)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 7)
        private Boolean updateTime;
        /** 审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 8)
        private Boolean approveTime;
        /** 过账时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "过账时间", editable = false, order = 9)
        private Boolean postTime;
        /** 冲销时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "冲销时间", editable = false, order = 10)
        private Boolean reverseTime;
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 往来类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来类型", editable = true, order = 12)
        private Boolean partnerType;
        /** 往来单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 13)
        private Boolean partnerId;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 14)
        private Boolean currencyId;
        /** 汇率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 15)
        private Boolean exchangeRate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 19)
        private Boolean lines;
        /** 凭证科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 20)
        private Boolean subjectId;
        /** 原币金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币金额", editable = true, order = 21)
        private Boolean amount;
        /** 原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 22)
        private Boolean reason;
    }

    /** 应付调账单·新增。 */
    @FieldResource(value = "financePayableadjustCreate", name = "应付调账单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class PayableadjustCreate {
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 往来类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来类型", editable = true, order = 12)
        private Boolean partnerType;
        /** 往来单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 13)
        private Boolean partnerId;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 14)
        private Boolean currencyId;
        /** 汇率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 15)
        private Boolean exchangeRate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 19)
        private Boolean lines;
        /** 凭证科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 20)
        private Boolean subjectId;
        /** 原币金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币金额", editable = true, order = 21)
        private Boolean amount;
        /** 原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 22)
        private Boolean reason;
    }

    /** 应付异常费用单。 */
    @FieldResource(value = "financePayableexpense", name = "应付异常费用单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Payableexpense {
        /** 单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 原币合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币合计", editable = false, order = 3)
        private Boolean totalAmount;
        /** 本币合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币合计", editable = false, order = 4)
        private Boolean baseAmount;
        /** 可见往来余额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可见往来余额", editable = false, order = 5)
        private Boolean balance;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 6)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 7)
        private Boolean updateTime;
        /** 审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 8)
        private Boolean approveTime;
        /** 过账时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "过账时间", editable = false, order = 9)
        private Boolean postTime;
        /** 冲销时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "冲销时间", editable = false, order = 10)
        private Boolean reverseTime;
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 往来类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来类型", editable = true, order = 12)
        private Boolean partnerType;
        /** 往来单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 13)
        private Boolean partnerId;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 14)
        private Boolean currencyId;
        /** 汇率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 15)
        private Boolean exchangeRate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 19)
        private Boolean lines;
        /** 凭证科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 20)
        private Boolean subjectId;
        /** 原币金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币金额", editable = true, order = 21)
        private Boolean amount;
        /** 原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 22)
        private Boolean reason;
    }

    /** 应付异常费用单·新增。 */
    @FieldResource(value = "financePayableexpenseCreate", name = "应付异常费用单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class PayableexpenseCreate {
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 往来类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来类型", editable = true, order = 12)
        private Boolean partnerType;
        /** 往来单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 13)
        private Boolean partnerId;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 14)
        private Boolean currencyId;
        /** 汇率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 15)
        private Boolean exchangeRate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 19)
        private Boolean lines;
        /** 凭证科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 20)
        private Boolean subjectId;
        /** 原币金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币金额", editable = true, order = 21)
        private Boolean amount;
        /** 原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 22)
        private Boolean reason;
    }

    /** 应收款期初。 */
    @FieldResource(value = "financeReceivableopening", name = "应收款期初", purpose = FieldResource.Purpose.OUTPUT)
    public static class Receivableopening {
        /** 单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 原币合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币合计", editable = false, order = 3)
        private Boolean totalAmount;
        /** 本币合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币合计", editable = false, order = 4)
        private Boolean baseAmount;
        /** 可见往来余额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可见往来余额", editable = false, order = 5)
        private Boolean balance;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 6)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 7)
        private Boolean updateTime;
        /** 审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 8)
        private Boolean approveTime;
        /** 过账时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "过账时间", editable = false, order = 9)
        private Boolean postTime;
        /** 冲销时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "冲销时间", editable = false, order = 10)
        private Boolean reverseTime;
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 往来类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来类型", editable = true, order = 12)
        private Boolean partnerType;
        /** 往来单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 13)
        private Boolean partnerId;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 14)
        private Boolean currencyId;
        /** 汇率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 15)
        private Boolean exchangeRate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 19)
        private Boolean lines;
        /** 凭证科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 20)
        private Boolean subjectId;
        /** 原币金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币金额", editable = true, order = 21)
        private Boolean amount;
        /** 原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 22)
        private Boolean reason;
    }

    /** 应收款期初·新增。 */
    @FieldResource(value = "financeReceivableopeningCreate", name = "应收款期初·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ReceivableopeningCreate {
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 往来类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来类型", editable = true, order = 12)
        private Boolean partnerType;
        /** 往来单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 13)
        private Boolean partnerId;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 14)
        private Boolean currencyId;
        /** 汇率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 15)
        private Boolean exchangeRate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 19)
        private Boolean lines;
        /** 凭证科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 20)
        private Boolean subjectId;
        /** 原币金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币金额", editable = true, order = 21)
        private Boolean amount;
        /** 原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 22)
        private Boolean reason;
    }

    /** 预收款单。 */
    @FieldResource(value = "financeAdvance", name = "预收款单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Advance {
        /** 单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 原币合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币合计", editable = false, order = 3)
        private Boolean totalAmount;
        /** 本币合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币合计", editable = false, order = 4)
        private Boolean baseAmount;
        /** 可见往来余额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可见往来余额", editable = false, order = 5)
        private Boolean balance;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 6)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 7)
        private Boolean updateTime;
        /** 审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 8)
        private Boolean approveTime;
        /** 过账时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "过账时间", editable = false, order = 9)
        private Boolean postTime;
        /** 冲销时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "冲销时间", editable = false, order = 10)
        private Boolean reverseTime;
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 往来类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来类型", editable = true, order = 12)
        private Boolean partnerType;
        /** 往来单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 13)
        private Boolean partnerId;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 14)
        private Boolean currencyId;
        /** 汇率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 15)
        private Boolean exchangeRate;
        /** 收款账户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款账户", editable = true, order = 16)
        private Boolean accountId;
        /** 收款参考号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款参考号", editable = true, order = 17)
        private Boolean receiptNo;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 19)
        private Boolean lines;
        /** 凭证科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 20)
        private Boolean subjectId;
        /** 原币金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币金额", editable = true, order = 21)
        private Boolean amount;
        /** 原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 22)
        private Boolean reason;
    }

    /** 预收款单·新增。 */
    @FieldResource(value = "financeAdvanceCreate", name = "预收款单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class AdvanceCreate {
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 往来类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来类型", editable = true, order = 12)
        private Boolean partnerType;
        /** 往来单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 13)
        private Boolean partnerId;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 14)
        private Boolean currencyId;
        /** 汇率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 15)
        private Boolean exchangeRate;
        /** 收款账户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款账户", editable = true, order = 16)
        private Boolean accountId;
        /** 收款参考号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款参考号", editable = true, order = 17)
        private Boolean receiptNo;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 19)
        private Boolean lines;
        /** 凭证科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 20)
        private Boolean subjectId;
        /** 原币金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币金额", editable = true, order = 21)
        private Boolean amount;
        /** 原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 22)
        private Boolean reason;
    }

    /** 应收调账单。 */
    @FieldResource(value = "financeReceivableadjust", name = "应收调账单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Receivableadjust {
        /** 单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 原币合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币合计", editable = false, order = 3)
        private Boolean totalAmount;
        /** 本币合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币合计", editable = false, order = 4)
        private Boolean baseAmount;
        /** 可见往来余额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可见往来余额", editable = false, order = 5)
        private Boolean balance;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 6)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 7)
        private Boolean updateTime;
        /** 审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 8)
        private Boolean approveTime;
        /** 过账时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "过账时间", editable = false, order = 9)
        private Boolean postTime;
        /** 冲销时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "冲销时间", editable = false, order = 10)
        private Boolean reverseTime;
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 往来类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来类型", editable = true, order = 12)
        private Boolean partnerType;
        /** 往来单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 13)
        private Boolean partnerId;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 14)
        private Boolean currencyId;
        /** 汇率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 15)
        private Boolean exchangeRate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 19)
        private Boolean lines;
        /** 凭证科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 20)
        private Boolean subjectId;
        /** 原币金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币金额", editable = true, order = 21)
        private Boolean amount;
        /** 原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 22)
        private Boolean reason;
    }

    /** 应收调账单·新增。 */
    @FieldResource(value = "financeReceivableadjustCreate", name = "应收调账单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ReceivableadjustCreate {
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 往来类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来类型", editable = true, order = 12)
        private Boolean partnerType;
        /** 往来单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 13)
        private Boolean partnerId;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 14)
        private Boolean currencyId;
        /** 汇率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 15)
        private Boolean exchangeRate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 19)
        private Boolean lines;
        /** 凭证科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 20)
        private Boolean subjectId;
        /** 原币金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原币金额", editable = true, order = 21)
        private Boolean amount;
        /** 原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 22)
        private Boolean reason;
    }
}
