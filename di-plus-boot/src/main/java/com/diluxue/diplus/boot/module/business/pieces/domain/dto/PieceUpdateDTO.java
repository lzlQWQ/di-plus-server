package com.diluxue.diplus.boot.module.business.pieces.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 裁片与半成品专账，单张工票为收发与追溯的最小单位。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
public class PieceUpdateDTO extends PieceAddDTO.Action {
    /** 只允许修改草稿件数。 */
    @Digits(integer = 8, fraction = 0)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal quantity;
    /** 空字符串清空，未传保留。 */
    @Size(max = 300)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 自定义字段增量。 */
    @Size(max = 200)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
}
