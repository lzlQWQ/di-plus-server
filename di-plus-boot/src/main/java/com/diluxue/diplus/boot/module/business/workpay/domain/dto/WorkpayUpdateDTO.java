package com.diluxue.diplus.boot.module.business.workpay.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** 草稿差异输入，人员和月份建单后固定，已保存工价仅可通过专项调整。 */
public record WorkpayUpdateDTO(@Positive Long id,@PositiveOrZero Integer version,
        @Positive @AuditField(policy=AuditFieldPolicy.IGNORE) Long employeeId,
        @Pattern(regexp="[1-9][0-9]{3}-(0[1-9]|1[0-2])") String month, Boolean includeReward,
        @Size(max=500) @AuditField(policy=AuditFieldPolicy.IGNORE) String remark,
        @Size(min=1,max=200) @AuditField(policy=AuditFieldPolicy.IGNORE) List<@Valid @NotNull Item> items,
        @AuditField(policy=AuditFieldPolicy.IGNORE) Map<String,List<String>> extensions) {

    /** 新工票传种类和数据。计时工单只传来源与财核版本，不接受手填价格，旧行仅补动态列。 */
    public record Item(@Positive Long id,WorkpayKind kind,@Positive Long sourceId,@Size(max=180) String processName,
            @Positive @Digits(integer=18,fraction=8) BigDecimal quantity,
            @Positive @Digits(integer=18,fraction=8) BigDecimal price,Map<String,List<String>> rowExtensions,
            @PositiveOrZero Integer sourceVersion) {}

    /** 专项调价只接受本单行、核准价和原因，禁止借此修改数量或归属。 */
    public record Adjustment(@NotNull @Positive Long id,@NotNull @PositiveOrZero Integer version,
            @NotNull @Positive Long itemId,@Positive @Digits(integer=18,fraction=8) @NotNull
            @AuditField(policy=AuditFieldPolicy.IGNORE) BigDecimal price,
            @NotBlank @Size(max=300) @AuditField(policy=AuditFieldPolicy.IGNORE) String reason) {}

    /** 状态动作只允许提交标识和读取时版本。 */
    public record Transition(@NotNull @Positive Long id,@NotNull @PositiveOrZero Integer version) {}
}
