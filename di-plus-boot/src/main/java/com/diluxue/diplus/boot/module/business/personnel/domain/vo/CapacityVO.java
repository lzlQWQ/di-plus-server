package com.diluxue.diplus.boot.module.business.personnel.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 班组日人力授权视图。 */
@Data
@FieldResource(value = "personnelCapacity", purpose = FieldResource.Purpose.OUTPUT, name = "班组日人力")
public class CapacityVO implements UserService.AuditRow, PageDesignService.Row {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 班组。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "班组", editable = true, order = 1)
    private Long teamId;

    /** 工作日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工作日期", editable = true, order = 2)
    private LocalDate workDate;

    /** 基础人数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "基础人数", editable = true, order = 3)
    private Integer people;

    /** 每人工时。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每人工时", editable = true, order = 4)
    private BigDecimal hours;

    /** 工时来源仅跟随每人工时查看权，不接受单独提交。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "hours")
    private Boolean inheritHours;

    /** 增员人数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "增员人数", editable = true, order = 5)
    private Integer extraPeople;

    /** 每人加时。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每人加时", editable = true, order = 6)
    private BigDecimal extraHours;

    /** 目标产量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "目标产量", editable = true, order = 7)
    private Integer targetQty;

    /** 合计人时。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计人时", editable = false, order = 8)
    private BigDecimal personHours;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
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
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 12)
    private Long createBy;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 13)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 14)
    private Long updateBy;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 15)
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
    @FieldResource(value = "personnelCapacityCreate", name = "班组日人力新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {
        /** 新增时填写班组。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "班组", editable = true, order = 1)
        @SerializeAsString
        private Long teamId;
        /** 新增时填写工作日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工作日期", editable = true, order = 2)
        private LocalDate workDate;
        /** 新增时填写基础人数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "基础人数", editable = true, order = 3)
        private Integer people;
        /** 新增时填写每人工时。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每人工时", editable = true, order = 4)
        private BigDecimal hours;
        /** 新增时填写增员人数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "增员人数", editable = true, order = 5)
        private Integer extraPeople;
        /** 新增时填写每人加时。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每人加时", editable = true, order = 6)
        private BigDecimal extraHours;
        /** 新增时填写目标产量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "目标产量", editable = true, order = 7)
        private Integer targetQty;
        /** 新增时填写备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
        private String remark;
    }
}
