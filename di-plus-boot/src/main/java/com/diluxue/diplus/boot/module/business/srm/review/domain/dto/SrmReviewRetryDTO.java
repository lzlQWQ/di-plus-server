package com.diluxue.diplus.boot.module.business.srm.review.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 异常重试仅接收定位和版本，禁止指定接收人、保持依据或改写评估扩展。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmReview", purpose = FieldResource.Purpose.UPDATE)
public class SrmReviewRetryDTO {

    /** 补扫使用供货组合主键，提醒使用评估任务主键。 */
    @NotNull
    @Positive
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 对应组合或评估任务的当前业务版本。 */
    @NotNull
    @PositiveOrZero
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
}
