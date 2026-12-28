package com.diluxue.diplus.boot.module.business.material.pricing.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.constraints.*;
import lombok.Data;

/**
 * 阶梯损耗与采购价状态操作。
 * @author Codex
 * @since 2026/12/28
 */
@Data
public class MaterialPricingActionDTO {
    /** 主键。 */
    @SerializeAsString
    @NotNull
    @Positive
    private Long id;
    /** 并发版本。 */
    @NotNull
    @PositiveOrZero
    private Integer version;
}
