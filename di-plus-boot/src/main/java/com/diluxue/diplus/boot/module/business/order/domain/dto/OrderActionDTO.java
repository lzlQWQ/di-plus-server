package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.baomidou.mybatisplus.annotation.*;
import jakarta.validation.constraints.*;
import lombok.Data;

/** 所有状态转换都要求原版本，目标状态由服务端推导。 */
@Data
public class OrderActionDTO {
    @NotNull @Positive @SerializeAsString
    private Long id;
    @NotNull @PositiveOrZero
    private Integer version;
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500)
    private String reason;
}
