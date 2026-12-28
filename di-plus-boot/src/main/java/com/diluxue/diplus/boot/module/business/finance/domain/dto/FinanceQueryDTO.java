package com.diluxue.diplus.boot.module.business.finance.domain.dto;

import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import jakarta.validation.constraints.Positive;
import jakarta.validation.groups.Default;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;

/**
 * 往来分页、表头筛选和整单导出共用条件。
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@PageParam.Headers({"number", "status", "date", "partnerType", "exchangeRate", "totalAmount", "baseAmount", "remark", "receiptNo", "createTime", "updateTime", "approveTime", "postTime", "reverseTime"})
public class FinanceQueryDTO extends ExtensionQuery {
    /** 单号包含。 */
    @Size(groups = {Default.class, PageParam.Filter.class}, max = 100)
    private String keyword;
    /** 状态，见 {@link FinanceKind.Status}。 */
    @Size(groups = {Default.class, PageParam.Filter.class}, max = 20)
    private String status;
    /** 对象类别，见 {@link FinanceKind.Partner}。 */
    @Size(groups = {Default.class, PageParam.Filter.class}, max = 20)
    private String partnerType;
    /** 往来单位精确定位。 */
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long partnerId;
    /** 币种档案精确定位。 */
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long currencyId;
    /** 预收、预付及收付款可按本公司账户精确查询。 */
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long accountId;
    /** 业务日期下界，含当日。 */
    private LocalDate startDate;
    /** 业务日期上界，含当日。 */
    private LocalDate endDate;
}
