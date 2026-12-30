package com.diluxue.diplus.boot.module.business.finance.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 只投影可见来源，金额按十进制文本返回。 */
public record SettlementVO(@SerializeAsString Long id, Integer version, String number, List<Row> rows, List<Consumption> consumptions) {
    /** 来源行以原行键定位。consumptionId 仅供管理端按有权读取的历史核销单展示扩展列。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Row(@SerializeAsString Long lineId, Integer sequence, String original, String status, String number,
            String amount, String fee, String delta, String payment, String consumption,
            @Schema(hidden = true) @JsonProperty(access = JsonProperty.Access.READ_ONLY) String consumptionId) {}

    /** 同一加工单可引用的已过账核销单。 */
    public record Consumption(@SerializeAsString Long id, Integer version, String number, String fee) {}
}
