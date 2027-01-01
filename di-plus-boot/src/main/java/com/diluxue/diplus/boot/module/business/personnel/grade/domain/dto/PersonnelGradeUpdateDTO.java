package com.diluxue.diplus.boot.module.business.personnel.grade.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 职务等级增量编辑。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@FieldResource(value = "personnelGrade", purpose = FieldResource.Purpose.UPDATE)
public class PersonnelGradeUpdateDTO {

    /** 等级主键。 */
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

    /** 编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 50, groups = FieldAccess.Update.class)
    private String code;

    /** 名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 120, groups = FieldAccess.Update.class)
    private String name;

    /** 最低薪资。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Digits(integer = 14, fraction = 2, groups = FieldAccess.Update.class)
    @PositiveOrZero(groups = FieldAccess.Update.class)
    private BigDecimal salary;

    /** 编制人数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(groups = FieldAccess.Update.class)
    private Integer complement;

    /** 排序号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    @PositiveOrZero(groups = FieldAccess.Update.class)
    private Integer sortOrder;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;

    /** 按发布版本提交的动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /**
     * 指定启停或删除所需的精确版本，不允许混入修改字段。
     * @author DiPlus
     * @since 2026/12/31
     */
    @Data
    public static class Action {
        /** 等级主键。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long id;

        /** 操作前版本。 */
        @NotNull
        @PositiveOrZero
        private Integer version;
    }

    /** 只显式设置目标状态，避免重发同一请求时反向切换。 */
    @Data
    @lombok.EqualsAndHashCode(callSuper = true)
    public static class Availability extends Action {
        /** 新的可选用状态。 */
        @NotNull
        private Boolean enabled;
    }
}
