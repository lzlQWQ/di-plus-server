package com.diluxue.diplus.boot.module.business.progress.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

/**
 * 同一批操作原子提交。只接受版本、主键和变更的跟进字段，目标状态由端点决定。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
public class PurchaseProgressUpdateDTO {
    /** 每次最多选择一百行。 */
    @Size(min = 1, max = 100)
    @NotNull
    @Valid
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull Row> rows;

    /** 采购行的新事件，未传的备注保留。 */
    @Data
    public static class Row {
        /** 采购行。 */
        @NotNull @Positive @SerializeAsString
        private Long id;
        /** 采购单头并发版本。 */
        @NotNull @PositiveOrZero
        private Integer version;
        /** 采购行留痕版本。 */
        @NotNull @PositiveOrZero
        private Integer revision;
        /** 未交原因。 */
        @Size(max = 500)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String remark1;
        /** 跟进措施。 */
        @Size(max = 500)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String remark2;
        /** 承诺交期说明。 */
        @Size(max = 500)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String remark3;
        /** 检验备注。 */
        @Size(max = 500)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String remark4;
        /** 其他。 */
        @Size(max = 500)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String remark5;
        /** 按已发生的超时天数登记。 */
        @Min(1) @Max(99999)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Integer replyOverDays;
        /** 扣分仅做记录。 */
        @PositiveOrZero @Digits(integer = 8, fraction = 4)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal replyPoints;
        /** 超时原因。 */
        @Size(max = 500)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String replyReason;
        /** 行结案说明，撤销时清除。 */
        @Size(max = 500)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String lineCloseReason;
    }
}
