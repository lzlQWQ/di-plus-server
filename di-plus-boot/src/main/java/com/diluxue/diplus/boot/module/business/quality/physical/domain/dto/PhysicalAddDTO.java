package com.diluxue.diplus.boot.module.business.quality.physical.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity.Source;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** 只允许用真实来源创建待转任务。 */
public record PhysicalAddDTO(@NotNull Source sourceType, @NotNull @Positive @SerializeAsString Long sourceId,
                             @NotNull @PositiveOrZero Integer sourceVersion,
                             @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE) String remark,
                             @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions) {

    /** 独立状态变更仅允许标识与版本，盘点额外要求核对批次条码和实盘数。 */
    public record Action(@Positive @NotNull @SerializeAsString Long id, @PositiveOrZero @NotNull Integer version,
                         @Size(max = 200) @AuditField(policy = AuditFieldPolicy.IGNORE) String barcode,
                         @PositiveOrZero @Digits(integer = 12, fraction = 4) BigDecimal actualQty) {}

    /** 编辑仅修改明细与说明，缺失的授权列保留原值。 */
    public record Edit(@Positive @NotNull @SerializeAsString Long id, @PositiveOrZero @NotNull Integer version,
                       @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE) String remark,
                       @Size(max = 100) @AuditField(policy = AuditFieldPolicy.IGNORE) List<@NotNull @Valid Line> tests,
                       @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions) {}

    /** 数值以十进制文本输入。缺键保留已存值，空串显式清空，图片数组按授权整组替换。 */
    public record Line(@Positive @SerializeAsString Long rowKey, @Size(max = 100) String testName,
                       @Size(max = 21) String lowerLimit, @Size(max = 21) String upperLimit,
                       @Size(max = 21) String measured, @Size(max = 9) List<@NotNull @Positive Long> reportImages,
                       Map<String, List<String>> rowExtensions) {}
}
