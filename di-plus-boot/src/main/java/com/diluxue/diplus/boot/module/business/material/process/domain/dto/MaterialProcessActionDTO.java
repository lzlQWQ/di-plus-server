package com.diluxue.diplus.boot.module.business.material.process.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.constraints.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 审核、撤审、删除或同步均校验原档及工序档案的真实版本。
 * @author Codex
 * @since 2026/12/31
 */
@Data
public class MaterialProcessActionDTO {
    /** 工序档案主键。 */
    @SerializeAsString
    @NotNull
    @Positive
    private Long id;
    /** 工序档案版本。 */
    @NotNull
    @PositiveOrZero
    private Integer version;
    /** 原档版本。 */
    @NotNull
    @PositiveOrZero
    private Integer ownerVersion;

    /**
     * 同步目标必须为已指定的正式面料。已有目标档案还须明确同意替换并核对其主键及版本。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Transfer extends MaterialProcessActionDTO {
        /** 正式面料主键。 */
        @NotNull
        @Positive
        @SerializeAsString
        private Long fabricId;
        /** 正式面料版本。 */
        @NotNull
        @PositiveOrZero
        private Integer fabricVersion;
        /** 被替换的草稿主键，不存在时省略。 */
        @Positive
        @SerializeAsString
        private Long targetId;
        /** 被替换的草稿原版本。 */
        @PositiveOrZero
        private Integer targetVersion;
        /** 明确确认覆盖未审核的目标工序。 */
        private Boolean replace;
    }
}
