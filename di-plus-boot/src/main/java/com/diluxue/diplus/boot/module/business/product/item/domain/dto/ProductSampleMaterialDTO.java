package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Data;

/** 样品订单回拷只认真实样单用料，转正与补规格均须单独选择。 */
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

    /** 仅限回拷到同一设计款，保持原号和历史关联。 */
    @JsonSetter(nulls = Nulls.FAIL)
    @Schema(description = "本次回拷同时按原码转正式款，未传或 false 时只回拷用料")
    private Boolean designToItem;

    /** 不能把回拷当成独立生成规格的入口。 */
    @JsonSetter(nulls = Nulls.FAIL)
    @Schema(description = "仅在 designToItem=true 时可同时补齐原款规格，默认不补")
    private Boolean generateSkus;
}
