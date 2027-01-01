package com.diluxue.diplus.boot.module.business.sample.domain.vo;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * 报价与生产订单的授权比对。版本来自各自原单，不回传生产单其他款号、客户或来源档案快照。
 * 金额、用量、损耗和全部标识按字符串传输。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record QuoteProductionVO(Integer version, boolean bound, String productionOrderId,
                                Integer productionOrderVersion, String orderNo,
                                @AuditField(policy=AuditFieldPolicy.IGNORE) List<Row> rows) {
    /**
     * 生产用料的核对结果。action 区分补缺、覆盖、无变化与原行歧义，lineId 仅指唯一匹配的报价行。
     * 生产单行与报价行均不返回扩展字段，不能跨单回写。
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Row(String bomId, Integer bomVersion, String lineId, Integer lineVersion, String action,
                      String materialId, String materialName, Boolean accessoryFlag, String spec, String unitName,
                      String usageName, String colorNumber, String po,
                      String quantity, String lossRate, String price) {}
}
