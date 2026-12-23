package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.util.List;

/** 批量操作只接收定位信息与目标值，既有明细在服务端合并。 */
@Data
public class ProductBatchDTO {
    @Positive private Long categoryId;
    @Valid @NotEmpty @Size(max=500) private List<@NotNull Row> rows;

    @Data
    public static class Row {
        @NotNull @Positive private Long id;
        @NotNull @PositiveOrZero private Integer version;
        @Positive private Long fileId;
        @Min(1) @Max(3) private Integer imageType;
        @Size(max=80) private String colorCode;
    }
}
