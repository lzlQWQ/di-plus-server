package com.diluxue.diplus.boot.module.business.performance.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceKind;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceStatus;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 岗位绩效与工龄奖，按页填充名称和扩展。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "performanceRule", name = "岗位绩效与工龄奖", purpose = FieldResource.Purpose.OUTPUT)
public class PerformanceRuleVO implements PageDesignService.Row, UserService.ApprovedRow {
    /** 记录定位。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;
    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 页面动态字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;
    /** 规则类型，参见 {@link PerformanceKind}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规则类型", editable = false, order = 1)
    private String kind;
    /** 岗位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "岗位", editable = true, order = 2)
    private String position;
    /** 绩效等级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绩效等级", editable = true, order = 3)
    private String grade;
    /** 工时起点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工时起点", editable = true, order = 4)
    private BigDecimal minHours;
    /** 工时终点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工时终点", editable = true, order = 5)
    private BigDecimal maxHours;
    /** 绩效基数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绩效基数", editable = true, order = 6)
    private BigDecimal baseAmount;
    /** 满一年奖金。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "满一年奖金", editable = true, order = 7)
    private BigDecimal firstMoney;
    /** 逐年增加。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "逐年增加", editable = true, order = 8)
    private BigDecimal nextMoney;
    /** 启用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启用", editable = true, order = 9)
    private Boolean enabled;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
    private String remark;
    /** 状态，参见 {@link PerformanceStatus}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 11)
    private String status;
    /** 审核人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核人", editable = false, order = 12)
    private Long approvedBy;
    /** 审核人显示名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approvedBy")
    private String approvedByName;
    /** 审核时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 13)
    private LocalDateTime approvedAt;
    /** 创建人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 14)
    private Long createBy;
    /** 创建人显示名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 15)
    private LocalDateTime createTime;
    /** 更新人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 16)
    private Long updateBy;
    /** 更新人显示名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 17)
    private LocalDateTime updateTime;

    /** 独立授权，新增不继承修改权。 */
    @FieldResource(value = "performanceRuleCreate", name = "岗位绩效与工龄奖·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 规则类型，参见 {@link PerformanceKind}。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规则类型", editable = true, order = 1)
        private Boolean kind;
        /** 岗位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "岗位", editable = true, order = 2)
        private Boolean position;
        /** 绩效等级。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绩效等级", editable = true, order = 3)
        private Boolean grade;
        /** 工时起点。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工时起点", editable = true, order = 4)
        private Boolean minHours;
        /** 工时终点。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工时终点", editable = true, order = 5)
        private Boolean maxHours;
        /** 绩效基数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绩效基数", editable = true, order = 6)
        private Boolean baseAmount;
        /** 满一年奖金。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "满一年奖金", editable = true, order = 7)
        private Boolean firstMoney;
        /** 逐年增加。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "逐年增加", editable = true, order = 8)
        private Boolean nextMoney;
        /** 启用。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启用", editable = true, order = 9)
        private Boolean enabled;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private Boolean remark;
    }
}
