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

/** 样品订单回拷只收版本、来源行和覆盖选项，具体用料由当前租户内的样单提供。 */
@Data
public class ProductSampleMaterialDTO {
    /** 目标款号。 */
    @SerializeAsString @NotNull @Positive
    private Long id;
    /** 款号版本。 */
    @NotNull @PositiveOrZero
    private Integer version;
    /** 已审核样单。 */
    @SerializeAsString @NotNull @Positive
    private Long sampleId;
    /** 选中时的样单版本。 */
    @NotNull @PositiveOrZero
    private Integer sampleVersion;
    /** 样单用料行。 */
    @SerializeElementsAsString @NotNull @Size(min = 1, max = 200)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Positive Long> lineIds;
    /** 允许覆盖同料、同规格及同部位匹配行的单耗、损耗与备注。 */
    private Boolean replaceExisting;
    /** 清除样单损耗。 */
    private Boolean clearLoss;
}
