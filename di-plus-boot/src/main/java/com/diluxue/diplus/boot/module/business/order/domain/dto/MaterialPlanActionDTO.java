package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 沿用生产单号和版本，只有物料计划支持按冻结用料及配码明细选择。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MaterialPlanActionDTO extends OrderActionDTO {
    /** 不传时对整单执行，空数组无效，避免误操作全部需求。 */
    @Valid
    @Size(min = 1, max = 500)
    @com.fasterxml.jackson.annotation.JsonSetter(nulls = com.fasterxml.jackson.annotation.Nulls.FAIL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull Row> rows;

    /** 仅接收主键，状态和需求量均由服务端复核。 */
    @Data
    public static class Row {
        /** 冻结用料主键。 */
        @NotNull @Positive @SerializeAsString
        private Long sourceBomId;
        /** 生产配码明细主键。 */
        @NotNull @Positive @SerializeAsString
        private Long sourceLineId;
    }
}
