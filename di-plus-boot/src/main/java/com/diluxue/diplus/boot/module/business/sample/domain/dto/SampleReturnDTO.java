package com.diluxue.diplus.boot.module.business.sample.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/** 新增归还记录。原单版本用于拒绝重复或过期请求，未提交的行保持不变。 */
public record SampleReturnDTO(
        @NotNull @PositiveOrZero Integer version,
        @AuditField(policy=AuditFieldPolicy.IGNORE)
        @NotEmpty @Size(max=500) List<@NotNull @Valid Item> lines) {
    /** 原行主键和本次归还正整数件数。 */
    public record Item(@NotNull @Positive @SerializeAsString Long lineId,
                       @NotNull @Pattern(regexp="[1-9][0-9]{0,17}") String quantity,
                       @Size(max=64) String pieceCode) {
        /** 兼容按款色码归还的旧调用，明确省略逐件码。 */
        public Item(Long lineId, String quantity) {
            this(lineId, quantity, null);
        }
    }
}
