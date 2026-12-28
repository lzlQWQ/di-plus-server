package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

/** 包装与费用审核请求。状态、人员和时间只由服务端维护。 */
@Data
public class ProductItemTechReviewDTO {
    /** 已保存的分组版本。 */
    @Positive @NotNull
    private Integer version;
}
