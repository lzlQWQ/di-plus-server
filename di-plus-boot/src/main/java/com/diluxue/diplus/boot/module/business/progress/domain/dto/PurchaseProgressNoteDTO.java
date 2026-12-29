package com.diluxue.diplus.boot.module.business.progress.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.reportnote.domain.dto.ReportNoteDTO;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

/**
 * 采购明细独立备注。原单只提供来源与权限，不得在此改写。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
public class PurchaseProgressNoteDTO extends ReportNoteDTO {
    /** 同时校验来源单头，拒绝串单。 */
    @NotNull @Positive @SerializeAsString
    private Long orderId;
}
