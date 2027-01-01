package com.diluxue.diplus.boot.module.business.personnel.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.Data;

/** 员工职务等级变更窗口。原等级文字仍由原字段控制，不用它推测档案身份。 */
@Data
@FieldResource(value = "personnelEmployee", purpose = FieldResource.Purpose.OUTPUT)
public class EmployeeGradeVO {
    /** 所属员工主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 本次读到的员工版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 受控员工姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String employeeName;
    /** 变更历史倒序。首行为关联时表示当前有效，首行为解除时表示当前未关联。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "职务等级关联", editable = true, order = 24)
    private List<Entry> gradeAssignments;

    /** 已留存的职务等级及最低薪资。 */
    @Data
    @FieldResource(value = "personnelEmployee", purpose = FieldResource.Purpose.OUTPUT)
    public static class Entry {
        /** 历史行主键，不允许前端指定或复用。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;
        /** 档案主键。 */
        @SerializeAsString
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联职务等级", editable = true, order = 25)
        private Long gradeId;
        /** 关联时档案版本。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "gradeId")
        private Integer gradeVersion;
        /** 原档编码。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "gradeId")
        private String gradeCode;
        /** 原档名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "gradeId")
        private String gradeName;
        /** 生效日期。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "等级生效日期", editable = true, order = 26)
        private LocalDate gradeDate;
        /** 关联为真，解除为假。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "gradeAssignments")
        private Boolean assigned;
        /** 仅关联行可显示，必须同时具备档案薪资与员工快照授权。 */
        @SerializeAsString
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联时最低薪资", editable = false, order = 27)
        private BigDecimal gradeSalary;
    }
}
