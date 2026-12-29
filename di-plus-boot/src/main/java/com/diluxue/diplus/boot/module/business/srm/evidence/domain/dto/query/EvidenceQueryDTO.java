package com.diluxue.diplus.boot.module.business.srm.evidence.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import lombok.Data;

/**
 * 仅根据已授权的组合定位证据，不接受独立指定的档案或分类。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
public class EvidenceQueryDTO {
    /** 供货组合主键。 */
    @NotNull @Positive @SerializeAsString
    private Long relationId;
    /** 统计起日，含当日。 */
    @NotNull
    private LocalDate dateStart;
    /** 统计止日，含当日。 */
    @NotNull
    private LocalDate dateEnd;
}
