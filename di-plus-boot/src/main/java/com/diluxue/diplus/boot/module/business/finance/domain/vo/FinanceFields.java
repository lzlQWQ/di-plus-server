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
        /** 核销关联单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销关联单据", editable = false, order = 30)
        private Boolean matchTargetId;
        /** 核销金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销金额", editable = false, order = 31)
        private Boolean matchAmount;
        /** 核销备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销备注", editable = false, order = 32)
        private Boolean matchRemark;
        /** 核销状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销状态", editable = false, order = 33)
        private Boolean matchStatus;
        /** 核销可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销可用额", editable = false, order = 34)
        private Boolean matchRemaining;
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
        /** 提交时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "提交时间", editable = false, order = 70)
        private Boolean submitTime;
        /** 核销关联单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销关联单据", editable = false, order = 30)
        private Boolean matchTargetId;
        /** 核销金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销金额", editable = false, order = 31)
        private Boolean matchAmount;
        /** 核销备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销备注", editable = false, order = 32)
        private Boolean matchRemark;
        /** 核销状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销状态", editable = false, order = 33)
        private Boolean matchStatus;
        /** 核销可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销可用额", editable = false, order = 34)
        private Boolean matchRemaining;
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
        /** 提交时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "提交时间", editable = false, order = 70)
        private Boolean submitTime;
        /** 财审时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审时间", editable = false, order = 71)
        private Boolean financeApproveTime;
        /** 面料采购单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面料采购单", editable = true, order = 40)
        private Boolean fabricPurchaseId;
        /** 辅料采购单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "辅料采购单", editable = true, order = 41)
        private Boolean accessoryPurchaseId;
        /** 外协加工单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外协加工单", editable = true, order = 42)
        private Boolean processId;
        /** 外协入库单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外协入库单", editable = true, order = 43)
        private Boolean processInId;
        /** 异常凭据图片一。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "异常凭据图片一", editable = true, order = 44)
        private Boolean imageFileId1;
        /** 异常凭据图片二。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "异常凭据图片二", editable = true, order = 45)
        private Boolean imageFileId2;
        /** 核销关联单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销关联单据", editable = false, order = 30)
        private Boolean matchTargetId;
        /** 核销金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销金额", editable = true, order = 31)
        private Boolean matchAmount;
        /** 核销备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销备注", editable = true, order = 32)
        private Boolean matchRemark;
        /** 核销状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销状态", editable = false, order = 33)
        private Boolean matchStatus;
        /** 核销可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销可用额", editable = false, order = 34)
        private Boolean matchRemaining;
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
        /** 面料采购单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面料采购单", editable = true, order = 40)
        private Boolean fabricPurchaseId;
        /** 辅料采购单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "辅料采购单", editable = true, order = 41)
        private Boolean accessoryPurchaseId;
        /** 外协加工单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外协加工单", editable = true, order = 42)
        private Boolean processId;
        /** 外协入库单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外协入库单", editable = true, order = 43)
        private Boolean processInId;
        /** 异常凭据图片一。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "异常凭据图片一", editable = true, order = 44)
        private Boolean imageFileId1;
        /** 异常凭据图片二。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "异常凭据图片二", editable = true, order = 45)
        private Boolean imageFileId2;
        /** 核销关联单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销关联单据", editable = true, order = 30)
        private Boolean matchTargetId;
        /** 核销金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销金额", editable = true, order = 31)
        private Boolean matchAmount;
        /** 核销备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销备注", editable = true, order = 32)
        private Boolean matchRemark;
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
        /** 核销关联单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销关联单据", editable = false, order = 30)
        private Boolean matchTargetId;
        /** 核销金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销金额", editable = false, order = 31)
        private Boolean matchAmount;
        /** 核销备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销备注", editable = false, order = 32)
        private Boolean matchRemark;
        /** 核销状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销状态", editable = false, order = 33)
        private Boolean matchStatus;
        /** 核销可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销可用额", editable = false, order = 34)
        private Boolean matchRemaining;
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
        /** 财审时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审时间", editable = false, order = 70)
        private Boolean financeApproveTime;
        /** 发票号码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票号码", editable = true, order = 71)
        private Boolean invoiceNo;
        /** 发票审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票审核时间", editable = false, order = 72)
        private Boolean invoiceApproveTime;
        /** 应收分票金额，登记与撤销分别校验操作权及修改权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票金额", editable = true, order = 73)
        private Boolean invoiceAmount;
        /** 来源销售单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源销售单", editable = false, order = 54)
        private Boolean advanceSalesId;
        /** 客户合同号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户合同号", editable = true, order = 55)
        private Boolean contractNo;
        /** 待预收关闭状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待预收关闭状态", editable = false, order = 56)
        private Boolean poolClosed;
        /** 核销关联单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销关联单据", editable = false, order = 30)
        private Boolean matchTargetId;
        /** 核销金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销金额", editable = true, order = 31)
        private Boolean matchAmount;
        /** 核销备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销备注", editable = true, order = 32)
        private Boolean matchRemark;
        /** 核销状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销状态", editable = false, order = 33)
        private Boolean matchStatus;
        /** 核销可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销可用额", editable = false, order = 34)
        private Boolean matchRemaining;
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
        /** 来源销售单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源销售单", editable = true, order = 54)
        private Boolean advanceSalesId;
        /** 客户合同号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户合同号", editable = true, order = 55)
        private Boolean contractNo;
        /** 核销关联单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销关联单据", editable = true, order = 30)
        private Boolean matchTargetId;
        /** 核销金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销金额", editable = true, order = 31)
        private Boolean matchAmount;
        /** 核销备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销备注", editable = true, order = 32)
        private Boolean matchRemark;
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
        /** 核销关联单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销关联单据", editable = false, order = 30)
        private Boolean matchTargetId;
        /** 核销金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销金额", editable = false, order = 31)
        private Boolean matchAmount;
        /** 核销备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销备注", editable = false, order = 32)
        private Boolean matchRemark;
        /** 核销状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销状态", editable = false, order = 33)
        private Boolean matchStatus;
        /** 核销可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销可用额", editable = false, order = 34)
        private Boolean matchRemaining;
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

    /** 应收异常费用单。 */
    @FieldResource(value = "financeReceivableexpense", name = "应收异常费用单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Receivableexpense {
        /** 凭据图片一。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片一", editable = true, order = 81)
        private Boolean imageFileId1;
        /** 凭据图片二。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片二", editable = true, order = 82)
        private Boolean imageFileId2;
        /** 财审时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审时间", editable = false, order = 50)
        private Boolean financeApproveTime;
        /** 核销关联单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销关联单据", editable = false, order = 30)
        private Boolean matchTargetId;
        /** 核销金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销金额", editable = false, order = 31)
        private Boolean matchAmount;
        /** 核销备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销备注", editable = false, order = 32)
        private Boolean matchRemark;
        /** 核销状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销状态", editable = false, order = 33)
        private Boolean matchStatus;
        /** 核销可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销可用额", editable = false, order = 34)
        private Boolean matchRemaining;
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

    /** 应收异常费用单·新增。 */
    @FieldResource(value = "financeReceivableexpenseCreate", name = "应收异常费用单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ReceivableexpenseCreate {
        /** 凭据图片一。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片一", editable = true, order = 81)
        private Boolean imageFileId1;
        /** 凭据图片二。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片二", editable = true, order = 82)
        private Boolean imageFileId2;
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

    /** 应收对账单。 */
    @FieldResource(value = "financeReceivablestatement", name = "应收对账单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Receivablestatement {
        /** 财审时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审时间", editable = false, order = 70)
        private Boolean financeApproveTime;
        /** 发票号码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票号码", editable = true, order = 71)
        private Boolean invoiceNo;
        /** 发票审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票审核时间", editable = false, order = 72)
        private Boolean invoiceApproveTime;
        /** 应收分票金额，登记与撤销分别校验操作权及修改权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票金额", editable = true, order = 73)
        private Boolean invoiceAmount;
        /** 核销关联单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销关联单据", editable = false, order = 30)
        private Boolean matchTargetId;
        /** 核销金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销金额", editable = false, order = 31)
        private Boolean matchAmount;
        /** 核销备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销备注", editable = false, order = 32)
        private Boolean matchRemark;
        /** 核销状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销状态", editable = false, order = 33)
        private Boolean matchStatus;
        /** 核销可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销可用额", editable = false, order = 34)
        private Boolean matchRemaining;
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
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 40)
        private Boolean sourceType;
        /** 来源单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 41)
        private Boolean sourceId;
        /** 来源原额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源原额", editable = false, order = 42)
        private Boolean sourceAmount;
        /** 来源可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源可用额", editable = false, order = 43)
        private Boolean sourceRemaining;
        /** 结算状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结算状态", editable = false, order = 44)
        private Boolean settled;
    }

    /** 应收对账单·新增。 */
    @FieldResource(value = "financeReceivablestatementCreate", name = "应收对账单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ReceivablestatementCreate {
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
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 40)
        private Boolean sourceType;
        /** 来源单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 41)
        private Boolean sourceId;
    }

    /** 应付对账单。 */
    @FieldResource(value = "financePayablestatement", name = "应付对账单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Payablestatement {
        /** 提交时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "提交时间", editable = false, order = 70)
        private Boolean submitTime;
        /** 财审时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审时间", editable = false, order = 71)
        private Boolean financeApproveTime;
        /** 主管审批时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主管审批时间", editable = false, order = 72)
        private Boolean managerApproveTime;
        /** 发票号码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票号码", editable = true, order = 73)
        private Boolean invoiceNo;
        /** 发票金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票金额", editable = true, order = 74)
        private Boolean invoiceAmount;
        /** 发票审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票审核时间", editable = false, order = 75)
        private Boolean invoiceApproveTime;
        /** 调价前金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调价前金额", editable = false, order = 76)
        private Boolean originalAmount;
        /** 明细确认时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细确认时间", editable = false, order = 77)
        private Boolean confirmTime;
        /** 凭据图片一。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片一", editable = true, order = 78)
        private Boolean imageFileId1;
        /** 凭据图片二。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片二", editable = true, order = 79)
        private Boolean imageFileId2;
        /** 核销关联单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销关联单据", editable = false, order = 30)
        private Boolean matchTargetId;
        /** 核销金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销金额", editable = false, order = 31)
        private Boolean matchAmount;
        /** 核销备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销备注", editable = false, order = 32)
        private Boolean matchRemark;
        /** 核销状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销状态", editable = false, order = 33)
        private Boolean matchStatus;
        /** 核销可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销可用额", editable = false, order = 34)
        private Boolean matchRemaining;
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
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 40)
        private Boolean sourceType;
        /** 来源单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 41)
        private Boolean sourceId;
        /** 来源原额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源原额", editable = false, order = 42)
        private Boolean sourceAmount;
        /** 来源可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源可用额", editable = false, order = 43)
        private Boolean sourceRemaining;
        /** 结算状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结算状态", editable = false, order = 44)
        private Boolean settled;
    }

    /** 应付对账单·新增。 */
    @FieldResource(value = "financePayablestatementCreate", name = "应付对账单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class PayablestatementCreate {
        /** 凭据图片一。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片一", editable = true, order = 70)
        private Boolean imageFileId1;
        /** 凭据图片二。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片二", editable = true, order = 71)
        private Boolean imageFileId2;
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
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 40)
        private Boolean sourceType;
        /** 来源单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 41)
        private Boolean sourceId;
    }

    /** 收款单。 */
    @FieldResource(value = "financeReceipt", name = "收款单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Receipt {
        /** 凭据图片一。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片一", editable = true, order = 81)
        private Boolean imageFileId1;
        /** 凭据图片二。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片二", editable = true, order = 82)
        private Boolean imageFileId2;
        /** 财审时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审时间", editable = false, order = 70)
        private Boolean financeApproveTime;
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
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 40)
        private Boolean sourceType;
        /** 来源单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 41)
        private Boolean sourceId;
        /** 来源原额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源原额", editable = false, order = 42)
        private Boolean sourceAmount;
        /** 来源可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源可用额", editable = false, order = 43)
        private Boolean sourceRemaining;
        /** 收款账户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款账户", editable = true, order = 16)
        private Boolean accountId;
        /** 收款参考号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款参考号", editable = true, order = 17)
        private Boolean receiptNo;
    }

    /** 收款单·新增。 */
    @FieldResource(value = "financeReceiptCreate", name = "收款单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ReceiptCreate {
        /** 凭据图片一。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片一", editable = true, order = 81)
        private Boolean imageFileId1;
        /** 凭据图片二。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片二", editable = true, order = 82)
        private Boolean imageFileId2;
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
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 40)
        private Boolean sourceType;
        /** 来源单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 41)
        private Boolean sourceId;
        /** 收款账户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款账户", editable = true, order = 16)
        private Boolean accountId;
        /** 收款参考号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款参考号", editable = true, order = 17)
        private Boolean receiptNo;
    }

    /** 预付款单。 */
    @FieldResource(value = "financePrepayment", name = "预付款单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Prepayment {
        /** 提交时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "提交时间", editable = false, order = 70)
        private Boolean submitTime;
        /** 财审时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审时间", editable = false, order = 71)
        private Boolean financeApproveTime;
        /** 主管审批时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主管审批时间", editable = false, order = 72)
        private Boolean managerApproveTime;
        /** 出纳复核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出纳复核时间", editable = false, order = 73)
        private Boolean cashierApproveTime;
        /** 付款到期日。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款到期日", editable = true, order = 74)
        private Boolean dueDate;
        /** 发票号码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票号码", editable = true, order = 75)
        private Boolean invoiceNo;
        /** 发票金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票金额", editable = true, order = 76)
        private Boolean invoiceAmount;
        /** 发票审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票审核时间", editable = false, order = 77)
        private Boolean invoiceApproveTime;
        /** 凭据图片一。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片一", editable = true, order = 78)
        private Boolean imageFileId1;
        /** 凭据图片二。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片二", editable = true, order = 79)
        private Boolean imageFileId2;
        /** 核销关联单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销关联单据", editable = false, order = 30)
        private Boolean matchTargetId;
        /** 核销金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销金额", editable = true, order = 31)
        private Boolean matchAmount;
        /** 核销备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销备注", editable = true, order = 32)
        private Boolean matchRemark;
        /** 核销状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销状态", editable = false, order = 33)
        private Boolean matchStatus;
        /** 核销可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销可用额", editable = false, order = 34)
        private Boolean matchRemaining;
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
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 40)
        private Boolean sourceType;
        /** 来源单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 41)
        private Boolean sourceId;
        /** 来源原额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源原额", editable = false, order = 42)
        private Boolean sourceAmount;
        /** 来源可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源可用额", editable = false, order = 43)
        private Boolean sourceRemaining;
        /** 付款账户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款账户", editable = true, order = 16)
        private Boolean accountId;
        /** 付款参考号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款参考号", editable = true, order = 17)
        private Boolean receiptNo;
    }

    /** 预付款单·新增。 */
    @FieldResource(value = "financePrepaymentCreate", name = "预付款单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class PrepaymentCreate {
        /** 凭据图片一。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片一", editable = true, order = 70)
        private Boolean imageFileId1;
        /** 凭据图片二。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭据图片二", editable = true, order = 71)
        private Boolean imageFileId2;
        /** 核销关联单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销关联单据", editable = true, order = 30)
        private Boolean matchTargetId;
        /** 核销金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销金额", editable = true, order = 31)
        private Boolean matchAmount;
        /** 核销备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核销备注", editable = true, order = 32)
        private Boolean matchRemark;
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
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 40)
        private Boolean sourceType;
        /** 来源单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 41)
        private Boolean sourceId;
        /** 付款账户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款账户", editable = true, order = 16)
        private Boolean accountId;
        /** 付款参考号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款参考号", editable = true, order = 17)
        private Boolean receiptNo;
    }

    /** 付款单。 */
    @FieldResource(value = "financePayout", name = "付款单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Payout {
        /** 提交时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "提交时间", editable = false, order = 70)
        private Boolean submitTime;
        /** 财审时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审时间", editable = false, order = 71)
        private Boolean financeApproveTime;
        /** 出纳复核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出纳复核时间", editable = false, order = 72)
        private Boolean cashierApproveTime;
        /** 付款到期日。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款到期日", editable = true, order = 73)
        private Boolean dueDate;
        /** 发票号码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票号码", editable = true, order = 74)
        private Boolean invoiceNo;
        /** 发票金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票金额", editable = true, order = 75)
        private Boolean invoiceAmount;
        /** 发票审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票审核时间", editable = false, order = 76)
        private Boolean invoiceApproveTime;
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
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 40)
        private Boolean sourceType;
        /** 来源单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 41)
        private Boolean sourceId;
        /** 来源原额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源原额", editable = false, order = 42)
        private Boolean sourceAmount;
        /** 来源可用额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源可用额", editable = false, order = 43)
        private Boolean sourceRemaining;
        /** 付款账户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款账户", editable = true, order = 16)
        private Boolean accountId;
        /** 付款参考号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款参考号", editable = true, order = 17)
        private Boolean receiptNo;
    }

    /** 付款单·新增。 */
    @FieldResource(value = "financePayoutCreate", name = "付款单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class PayoutCreate {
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
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 40)
        private Boolean sourceType;
        /** 来源单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 41)
        private Boolean sourceId;
        /** 付款账户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款账户", editable = true, order = 16)
        private Boolean accountId;
        /** 付款参考号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款参考号", editable = true, order = 17)
        private Boolean receiptNo;
    }
}
