package com.diluxue.diplus.boot.module.business.product.label.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

/**
 * 打印单局部操作仅接收主键和版本。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@Setter
public class ProductLabelUpdateDTO {
    /** 单据主键。 */
    @NotNull @Positive @SerializeAsString
    private Long id;
    /** 原单版本。 */
    @NotNull @Min(0)
    private Integer version;

    /** 编辑时单独开放整单差异。 */
    @Getter
    @Setter
    public static class Edit extends ProductLabelAddDTO {
        /** 单据主键。 */
        @NotNull @Positive @SerializeAsString
        private Long id;
        /** 原单版本。 */
        @NotNull @Min(0)
        private Integer version;
    }
}
