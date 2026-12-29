package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

/** 批量填写体积，空值不可用于批量清空档案。 */
@Data
public class ProductVolumeDTO {
    @Valid @NotNull @Size(min = 1, max = 500)
    private List<@NotNull Row> rows;

    @Data
    public static class Row {
        @SerializeAsString @NotNull @Positive
        private Long id;
        @NotNull @PositiveOrZero
        private Integer version;
        @NotNull @PositiveOrZero @Digits(integer = 14, fraction = 4)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal volume;
    }
}
