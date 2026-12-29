package com.diluxue.diplus.boot.module.business.personnel.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 业务员工授权视图。 */
@Data
@FieldResource(value = "personnelEmployee", purpose = FieldResource.Purpose.OUTPUT, name = "业务员工")
public class EmployeeVO implements UserService.AuditRow, PageDesignService.Row {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 工号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工号", editable = true, order = 1)
    private String code;

    /** 姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "姓名", editable = true, order = 2)
    private String name;

    /** 班组。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "班组", editable = true, order = 3)
    private Long teamId;

    /** 岗位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "岗位", editable = true, order = 4)
    private String positionName;

    /** 入职日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入职日期", editable = true, order = 5)
    private LocalDate hireDate;

    /** 离职日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "离职日期", editable = true, order = 6)
    private LocalDate leaveDate;

    /** 员工等级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工等级", editable = true, order = 7)
    private String grade;

    /** 擅长技能。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "擅长技能", editable = true, order = 8)
    private String skills;

    /** 质量评分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "质量评分", editable = true, order = 9)
    private Integer qualityScore;

    /** 效率评分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "效率评分", editable = true, order = 10)
    private Integer speedScore;

    /** 技能评分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "技能评分", editable = true, order = 11)
    private Integer skillScore;

    /** 综合分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "综合分", editable = false, order = 12)
    private Integer totalScore;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 13)
    private String remark;

    /** 班组名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "teamId")
    private String teamName;

    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 16)
    private Long createBy;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 17)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 18)
    private Long updateBy;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 19)
    private LocalDateTime updateTime;

    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 页面扩展。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 当前授权下可见的变更时间和操作摘要。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更记录", editable = false, order = 99)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<String> history;

    /** 新增填写与修改现有档案独立授权。 */
    @FieldResource(value = "personnelEmployeeCreate", name = "业务员工新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {
        /** 新增时填写工号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工号", editable = true, order = 1)
        private String code;
        /** 新增时填写姓名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "姓名", editable = true, order = 2)
        private String name;
        /** 新增时填写班组。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "班组", editable = true, order = 3)
        @SerializeAsString
        private Long teamId;
        /** 新增时填写岗位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "岗位", editable = true, order = 4)
        private String positionName;
        /** 新增时填写入职日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入职日期", editable = true, order = 5)
        private LocalDate hireDate;
        /** 新增时填写离职日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "离职日期", editable = true, order = 6)
        private LocalDate leaveDate;
        /** 新增时填写员工等级。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工等级", editable = true, order = 7)
        private String grade;
        /** 新增时填写擅长技能。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "擅长技能", editable = true, order = 8)
        private String skills;
        /** 新增时填写质量评分。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "质量评分", editable = true, order = 9)
        private Integer qualityScore;
        /** 新增时填写效率评分。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "效率评分", editable = true, order = 10)
        private Integer speedScore;
        /** 新增时填写技能评分。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "技能评分", editable = true, order = 11)
        private Integer skillScore;
        /** 新增时填写备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 13)
        private String remark;
    }
}
