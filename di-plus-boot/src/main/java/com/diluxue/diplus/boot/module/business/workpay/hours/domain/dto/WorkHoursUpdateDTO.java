package com.diluxue.diplus.boot.module.business.workpay.hours.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import lombok.Data;

/**
 * 计时工单增量编辑。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@FieldResource(value = "workHours", purpose = FieldResource.Purpose.UPDATE)
public class WorkHoursUpdateDTO {

    /** 计时工单主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @Positive
    private Long id;

    /** 操作前版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;

    /** 独立计时填写内容，关联时取已授权工序名称快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 180, groups = FieldAccess.Update.class)
    private String taskName;

    /** 关联计划或派工的本次完成件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class)
    private Integer quantity;

    /** 开始时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Pattern(regexp = "(?:[01][0-9]|2[0-3]):[0-5][0-9]", groups = FieldAccess.Update.class)
    private String startTime;

    /** 结束时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Pattern(regexp = "(?:[01][0-9]|2[0-3]):[0-5][0-9]", groups = FieldAccess.Update.class)
    private String endTime;

    /** 无起止时间时填写，按小时计。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class)
    @Digits(integer = 2, fraction = 8, groups = FieldAccess.Update.class)
    @DecimalMax(value = "24", groups = FieldAccess.Update.class)
    private BigDecimal manualHours;

    /** 正班小时，与另一分项一并登记。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(groups = FieldAccess.Update.class)
    @Digits(integer = 2, fraction = 8, groups = FieldAccess.Update.class)
    @DecimalMax(value = "24", groups = FieldAccess.Update.class)
    private BigDecimal regularHours;

    /** 加班小时，与另一分项一并登记。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(groups = FieldAccess.Update.class)
    @Digits(integer = 2, fraction = 8, groups = FieldAccess.Update.class)
    @DecimalMax(value = "24", groups = FieldAccess.Update.class)
    private BigDecimal overtimeHours;

    /** 按小时计价，不从员工档案推算。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class)
    @Digits(integer = 10, fraction = 6, groups = FieldAccess.Update.class)
    private BigDecimal price;

    /** 计时说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;

    /** 按发布版本提交的动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /**
     * 核对单个版本的状态动作，不允许混入修改字段。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    public static class Action {
        /** 计时工单主键。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long id;

        /** 操作前版本。 */
        @NotNull
        @PositiveOrZero
        private Integer version;
    }
}
