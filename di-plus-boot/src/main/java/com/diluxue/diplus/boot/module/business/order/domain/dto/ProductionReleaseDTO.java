package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/** 兼容原单笔下发，上限包含主单。 */
@Getter
@Setter
public class ProductionReleaseDTO extends OrderActionDTO {
    /** 同批其余生产订单，各自使用当前版本，任一失败全部回滚。 */
    @Size(max = 49)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Valid OrderActionDTO> others;
}
