package com.diluxue.diplus.boot.module.business.finance.domain.vo;

import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import java.util.List;
import java.util.Map;

/**
 * 按授权准备的财务工作表，仅保留格式化后的可见单元格。
 * @author Codex
 * @since 2026/12/28
 */
public record FinanceExcelVO(List<Map<String, String>> rows, List<DynamicColumn> columns) {
    /** 导入模板与在线纠错共用的列名。 */
    public record Column(String field, String title) {}

    /** 仅允许以下业务字段进入工作簿，显示顺序按单据种类和用户授权确定。 */
    public static final Map<String, String> TITLES = Map.ofEntries(
            Map.entry("sourceType", "来源类型"),
            Map.entry("sourceId", "来源单号及行序"),
            Map.entry("sourceAmount", "来源原额"),
            Map.entry("sourceRemaining", "来源可用额"),
            Map.entry("settled", "结算状态"),
            Map.entry("groupKey", "分组号"),
            Map.entry("date", "开单日期"),
            Map.entry("partnerType", "往来类型"),
            Map.entry("partnerId", "往来对象"),
            Map.entry("currencyId", "币种"),
            Map.entry("exchangeRate", "汇率"),
            Map.entry("accountId", "收款账户"),
            Map.entry("receiptNo", "收款参考号"),
            Map.entry("advanceSalesId", "来源销售单"),
            Map.entry("contractNo", "客户合同号"),
            Map.entry("fabricPurchaseId", "面料采购单"),
            Map.entry("accessoryPurchaseId", "辅料采购单"),
            Map.entry("processId", "外协加工单"),
            Map.entry("processInId", "外协入库单"),
            Map.entry("imageFileId1", "异常凭据图片一"),
            Map.entry("imageFileId2", "异常凭据图片二"),
            Map.entry("remark", "备注"),
            Map.entry("extensions", "单头动态字段"),
            Map.entry("subjectId", "凭证科目"),
            Map.entry("amount", "明细金额"),
            Map.entry("reason", "原因"),
            Map.entry("rowExtensions", "明细动态字段"),
            Map.entry("number", "单据编号"),
            Map.entry("status", "状态"),
            Map.entry("totalAmount", "原币合计"),
            Map.entry("baseAmount", "本币合计"),
            Map.entry("balance", "可见余额"),
            Map.entry("createTime", "创建时间"),
            Map.entry("updateTime", "更新时间"),
            Map.entry("submitTime", "提交时间"),
            Map.entry("financeApproveTime", "财审时间"),
            Map.entry("managerApproveTime", "主管审批时间"),
            Map.entry("cashierApproveTime", "出纳复核时间"),
            Map.entry("invoiceNo", "发票号码"),
            Map.entry("invoiceAmount", "发票金额"),
            Map.entry("invoiceApproveTime", "发票审核时间"),
            Map.entry("dueDate", "付款到期日"),
            Map.entry("originalAmount", "调价前金额"),
            Map.entry("confirmTime", "明细确认时间"),
            Map.entry("approveTime", "审核时间"),
            Map.entry("postTime", "过账时间"),
            Map.entry("reverseTime", "冲销时间"));
}
