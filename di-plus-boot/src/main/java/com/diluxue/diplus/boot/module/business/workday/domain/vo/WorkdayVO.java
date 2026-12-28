package com.diluxue.diplus.boot.module.business.workday.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 每日投影，包括未生成的自然日。月内周与 ISO 周采用独立的查看权限。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "workday", name = "年月周工作日历", purpose = FieldResource.Purpose.OUTPUT)
public class WorkdayVO implements UserService.AuditRow, PageDesignService.Row {
    /** 已生成日期的内部主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 动态值由页面设计服务逐字段投影。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions = Map.of();
    /** 日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日期", editable = false, order = 1)
    private LocalDate day;
    /** ISO 周年。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "ISO 周年", editable = false, order = 2)
    private Integer weekYear;
    /** ISO 周次。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "ISO 周次", editable = false, order = 3)
    private Integer weekNo;
    /** 月内周次。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "月内周次", editable = false, order = 4)
    private Integer monthWeek;
    /** 本周月内开始。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本周月内开始", editable = false, order = 5)
    private LocalDate beginDate;
    /** 本周月内结束。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本周月内结束", editable = false, order = 6)
    private LocalDate endDate;
    /** 日期性质。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日期性质", editable = true, order = 7)
    private String kind;
    /** 日期说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日期说明", editable = true, order = 8)
    private String remark;
    /** 创建人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 9)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;
    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 10)
    private LocalDateTime createTime;
    /** 更新人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 11)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;
    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 12)
    private LocalDateTime updateTime;

    /** 批量生成仅填写生成日期与工作周，备注由单日维护。 */
    @FieldResource(value = "workdayCreate", name = "年月周工作日历·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 选择目标年月。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日期", editable = true, order = 1)
        private Boolean day;
        /** 每周工作日生成方案。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日期性质", editable = true, order = 2)
        private Boolean kind;
    }
}
