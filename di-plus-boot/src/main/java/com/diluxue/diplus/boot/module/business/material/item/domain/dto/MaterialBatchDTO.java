package com.diluxue.diplus.boot.module.business.material.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import lombok.Data;

/** 只接收明确勾选的目标与打开时的版本。 */
public final class MaterialBatchDTO {
    private MaterialBatchDTO() {}

    @Data
    public static class Target {
        @SerializeAsString @NotNull @Positive
        private Long id;
        @NotNull @PositiveOrZero
        private Integer version;
    }

    @Data
    public static class Move {
        @SerializeAsString @NotNull @Positive
        private Long categoryId;
        @NotEmpty @Size(max = 500) @Valid
        private List<@NotNull Target> rows;
    }

    @Data
    public static class Sync {
        @SerializeAsString @NotNull @Positive
        private Long materialId;
        @NotNull @PositiveOrZero
        private Integer sourceVersion;
        @NotEmpty @Size(max = 500) @Valid
        private List<@NotNull Target> rows;
    }
    /** 档案试算只接受单位 ID、数量及档案版本。 */
    @Data
    public static class Trial {
        @SerializeAsString @NotNull @Positive
        private Long id;
        @NotNull @PositiveOrZero
        private Integer version;
        @SerializeAsString @NotNull @Positive
        private Long fromUnitId;
        @SerializeAsString @NotNull @Positive
        private Long toUnitId;
        @NotNull @PositiveOrZero @Digits(integer = 14, fraction = 8)
        private java.math.BigDecimal quantity;
    }
}
