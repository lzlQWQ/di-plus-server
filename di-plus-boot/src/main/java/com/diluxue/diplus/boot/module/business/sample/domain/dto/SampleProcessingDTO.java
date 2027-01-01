package com.diluxue.diplus.boot.module.business.sample.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 提交一张样品订单及一张外协加工草稿。配码主键列表只对应产出行，原料行不占位置。
 * 目标表单沿用外协新增授权，不能提交目标主键、版本或任何来源绑定字段。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
public record SampleProcessingDTO(
        @NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
        @NotNull @Size(min=1,max=500) @AuditField(policy=AuditFieldPolicy.IGNORE)
        List<@Valid @NotNull Line> lines,
        @Valid @NotNull @AuditField(policy=AuditFieldPolicy.IGNORE) CooperationUpdateDTO draft) {
    /** 配码源行与其预览版本一一对应，不能以名称或数组下标认领原行。 */
    public record Line(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version) {}
}
