package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import lombok.Data;

/** 款号独有的工艺与尺寸资料。 */
public final class ProductTechDTO {
    private ProductTechDTO() {}

    @Data
    public static class Measurement {
        @NotBlank @Size(max=100) private String position;
        @Size(max=80) private String sizeCode;
        @NotNull @Positive @Digits(integer=8, fraction=4) private BigDecimal length;
        @PositiveOrZero @Digits(integer=8, fraction=4) private BigDecimal tolerance;
        @Size(max=500) private String remark;
    }

    @Data
    public static class Craft {
        @NotBlank @Size(max=100) private String position;
        @NotBlank @Size(max=2000) private String instruction;
    }

    @Data
    public static class Operation {
        @NotBlank @Size(max=100) private String name;
        @Size(max=100) private String position;
        @Positive @Digits(integer=8, fraction=4) private BigDecimal quantity;
        @Size(max=500) private String remark;
    }
}
