package com.diluxue.diplus.boot.module.business.personnel.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 独立提交已保存员工的技能行，明确区分新增和修改，缺席行不代表删除。 */
@Data
@FieldResource(value = "personnelEmployee", purpose = FieldResource.Purpose.UPDATE)
public class EmployeeSkillDTO {

    /** 评定所属业务员工，用所在部门或本人范围核准。 */
    @NotNull
    @Positive
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long employeeId;

    /** 员工版本，员工主档和任一工序技能变更都会推进。 */
    @NotNull
    @Positive
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 当前公司发布版本。 */
    @NotNull
    @PositiveOrZero
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer revision;

    /** 仅传本次涉及的行，不能将遗漏理解为删除。 */
    @Valid
    @NotEmpty
    @Size(max = 1000)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull Line> operationSkills;

    /** 更新时校验原主键、工序和版本，新增时由服务端分配主键。 */
    @Data
    @FieldResource(value = "personnelEmployee", purpose = FieldResource.Purpose.UPDATE)
    public static class Line implements DetailColumn {

        /** 明细原键，新增时不得指定。 */
        @Positive
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;

        /** 明细原版本，新增时不得指定。 */
        @Positive
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Integer version;

        /** 必须直接选取工序档案，更新时只作原关联核对。 */
        @NotNull
        @Positive
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private Long skillOperationId;

        /** 六档之一，零分必须保留。 */
        @NotNull
        @PositiveOrZero
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Integer operationLevel;

        /** 由公司页面设计按行区分新增和编辑权限。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /** 显式移除一项评定，只接受所属员工、明细与页面的并发条件。 */
    @Data
    public static class Removal {

        /** 评定所属的业务员工。 */
        @NotNull
        @Positive
        @SerializeAsString
        private Long employeeId;

        /** 只移除本人的这一条工序技能。 */
        @NotNull
        @Positive
        @SerializeAsString
        private Long rowId;

        /** 员工版本。 */
        @NotNull
        @Positive
        private Integer version;

        /** 技能明细版本。 */
        @NotNull
        @Positive
        private Integer rowVersion;

        /** 公司页面发布版本。 */
        @NotNull
        @PositiveOrZero
        private Integer revision;
    }
}
