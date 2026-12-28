package com.diluxue.diplus.boot.module.business.finance.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import java.time.LocalDate;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

/**
 * 往来报表查询。记账区间限定发生额，区间前的授权流水形成期初。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(resource = "financeLedger", value = {
        "payable", "partnerType", "partnerName", "currencyCode", "quarter", "kind",
        "number", "date", "eventType", "entryTime", "opening", "increase",
        "decrease", "net", "closing", "baseOpening", "baseIncrease", "baseDecrease",
        "baseNet", "baseClosing", "entries"})
public class FinanceLedgerQueryDTO extends ExtensionQuery {
    /** 汇总粒度，见 {@link View}。 */
    @NotNull(groups = {Default.class, PageParam.Filter.class})
    private View view;
    /** 记账起始日，含当日。 */
    @NotNull(groups = {Default.class, PageParam.Filter.class})
    private LocalDate startDate;
    /** 记账截止日，含当日。 */
    @NotNull(groups = {Default.class, PageParam.Filter.class})
    private LocalDate endDate;
    /** 应付为真，应收为假，未指定时分别列示。 */
    private Boolean payable;
    /** 往来身份，见 {@link FinanceKind.Partner}。 */
    private FinanceKind.Partner partnerType;
    /** 从汇总定位已授权的对象。 */
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long partnerId;
    /** 仅搜索来源授权后的名称或编码。 */
    @Size(groups = {Default.class, PageParam.Filter.class}, max = 120)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String partnerName;
    /** 以过账单保留的币种编码分组。 */
    @Size(groups = {Default.class, PageParam.Filter.class}, max = 64)
    private String currencyCode;
    /** 从发生额下钻时限定来源，见 {@link FinanceKind}。 */
    private FinanceKind kind;
    /** 只在余额与季度对账中按授权期末值过滤。 */
    private Boolean zeroHidden;

    /** 同一组已授权流水的四种呈现方式。 */
    @RequiredArgsConstructor
    public enum View implements BaseEnum {
        /** 按单据类别汇总。 */
        ACTIVITY("应收应付发生额"),
        /** 按身份与币种汇总。 */
        BALANCE("余额表"),
        /** 每次过账或冲销一行。 */
        DETAIL("往来台账"),
        /** 按自然季度分段结转。 */
        QUARTER("季度对账");

        /** 下载文件和业务界面名称。 */
        private final String title;

        /** 读取当前枚举 -> 取得请求编码。 */
        public String getValue() { return name(); }

        /** 读取视图 -> 输出中文标题。 */
        public String getDesc() { return title; }
    }
}
