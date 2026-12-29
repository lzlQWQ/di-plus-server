package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Data;

/** 只允许指明已存用料行，确认人员、时间及结果由服务端决定。 */
@Data
public class ProductMaterialActionDTO {
    /** 款号主键。 */
    @SerializeAsString @NotNull @Positive
    private Long id;
    /** 款号及明细共享的乐观锁。 */
    @NotNull @PositiveOrZero
    private Integer version;
    /** 选中的面辅料行。 */
    @SerializeElementsAsString @NotNull @Size(min = 1, max = 500)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Positive Long> lineIds;
}
