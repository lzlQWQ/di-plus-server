package com.diluxue.diplus.boot.module.business.cooperation.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO.Installment;
import com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO.Line;
import com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO.Fee;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 已裁剪的加工单调整记录，不返回申请人身份、审批人身份或任何下游单据。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CooperationAdjustmentVO(Integer version, String contractTemplate, List<Limit> limits, List<History> history) {
    /** 有可用数查看权时展示本单最小可调整数量。 */
    public record Limit(@SerializeAsString Long lineId, @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal minimum) {}

    /** 合同与分期为本次快照，数价仅列出变动行。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record History(@SerializeAsString Long id, String status, boolean canApprove, String reason,
            LocalDateTime createTime, LocalDateTime updateTime, String contractText,
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal oldExtraFee,
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal extraFee,
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal oldTotalAmount,
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalAmount,
            List<Installment> installments, List<Line> lines, List<Fee> fees, List<FileVO> contractFiles) {}
}
