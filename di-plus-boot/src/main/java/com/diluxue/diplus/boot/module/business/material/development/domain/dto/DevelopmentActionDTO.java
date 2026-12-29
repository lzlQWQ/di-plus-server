package com.diluxue.diplus.boot.module.business.material.development.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import jakarta.validation.constraints.*;

/**
 * 审核和结案只接受原主键和版本。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class DevelopmentActionDTO {
    /** 开发单主键。 */
    @SerializeAsString
    @NotNull
    @Positive
    private Long id;
    /** 原单版本。 */
    @NotNull
    @PositiveOrZero
    private Integer version;
}
