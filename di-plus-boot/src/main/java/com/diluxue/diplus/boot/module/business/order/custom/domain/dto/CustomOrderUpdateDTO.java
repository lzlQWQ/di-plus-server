package com.diluxue.diplus.boot.module.business.order.custom.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** 非空值才参与变更，文本清空显式传空字符串。 */
public record CustomOrderUpdateDTO(
        @Positive @SerializeAsString Long id, @PositiveOrZero Integer version,
        @Pattern(regexp = "CUSTOM|PRODUCTION|NOTICE") String kind,
        @Positive @SerializeAsString Long customerId, LocalDate dueDate,
        @Positive @SerializeAsString Long salesId, @PositiveOrZero Integer salesVersion,
        @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE) String remark,
        @Size(min = 1, max = 500) List<@NotNull @Valid Line> lines,
        @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String,List<String>> extensions) {

    /** 通知只提交销售行，定制提交规格和数量，两者互斥。 */
    public record Line(@Positive @SerializeAsString Long id, @Positive @SerializeAsString Long salesLineId,
                       @Positive @SerializeAsString Long skuId, @Positive @Digits(integer = 16, fraction = 8) BigDecimal quantity,
                       @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE) String lineRemark,
                       @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String,List<String>> rowExtensions) {}

    /** 选择当前通知的真实行键，既不接受销售行替代，也不接受目标生产单主键。 */
    public record Selection(@NotNull @Positive @SerializeAsString Long id) {}

    /** 不传 rows 沿用整单操作。分组确认可指定加工厂、周期，分组撤销须提供原生产单版本。 */
    public record ProductionAction(
            @NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
            @PositiveOrZero Integer salesVersion, @Size(min = 1, max = 500) List<@NotNull @Valid Selection> rows,
            @Positive @SerializeAsString Long factoryId, @Positive @SerializeAsString Long periodId,
            @PositiveOrZero Integer targetVersion) {}

    /** 专用状态操作拒绝普通编辑字段。 */
    public record Action(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version) {}
}
