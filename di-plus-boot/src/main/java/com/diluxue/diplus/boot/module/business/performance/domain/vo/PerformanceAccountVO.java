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

/** 绩效与额外奖励，按页填充名称和扩展。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "performanceAccount", name = "绩效与额外奖励", purpose = FieldResource.Purpose.OUTPUT)
public class PerformanceAccountVO implements PageDesignService.Row, UserService.ApprovedRow {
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
    /** 核算单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核算单号", editable = false, order = 1)
    private String number;
    /** 核算类型，参见 {@link PerformanceKind}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核算类型", editable = false, order = 2)
    private String kind;
    /** 来源任务。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源任务", editable = false, order = 3)
    private Long taskId;
    /** 来源任务显示名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "taskId")
    private String taskNumber;
    /** 生产单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产单号", editable = false, order = 4)
    private String productionNo;
    /** 完成时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "完成时间", editable = false, order = 5)
    private LocalDateTime completedAt;
    /** 员工。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = false, order = 6)
    private Long employeeId;
    /** 员工显示名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "employeeId")
    private String employeeName;
    /** 岗位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "岗位", editable = false, order = 7)
    private String position;
    /** 核算月份。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核算月份", editable = false, order = 8)
    private String period;
    /** 同一月份内的奖励期次，节点绩效不填。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "奖励期次", editable = false, order = 40)
    private Integer bonusTerm;
    /** 款号工时。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号工时", editable = false, order = 9)
    private BigDecimal hours;
    /** 绩效等级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绩效等级", editable = false, order = 10)
    private String grade;
    /** 绩效基数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绩效基数", editable = false, order = 11)
    private BigDecimal baseAmount;
    /** 订单类别比例。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单类别比例", editable = false, order = 12)
    private BigDecimal classRate;
    /** 调整比例。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调整比例", editable = true, order = 13)
    private BigDecimal adjustRate;
    /** 关单原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关单原因", editable = false, order = 14)
    private String closeReason;
    /** 计入工龄奖。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计入工龄奖", editable = true, order = 15)
    private Boolean includeTenure;
    /** 整年工龄。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "整年工龄", editable = false, order = 16)
    private Integer tenureYears;
    /** 工龄奖。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工龄奖", editable = false, order = 17)
    private BigDecimal tenureAmount;
    /** 培训天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "培训天数", editable = true, order = 18)
    private Integer trainingBonusDays;
    /** 夜班天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "夜班天数", editable = true, order = 19)
    private Integer nightSubsidyDays;
    /** 报餐次数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报餐次数", editable = true, order = 20)
    private Integer mealOrders;
    /** 用餐次数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用餐次数", editable = true, order = 21)
    private Integer mealUses;
    /** E级技术奖。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "E级技术奖", editable = true, order = 22)
    private BigDecimal technicalAward;
    /** 责任奖金。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "责任奖金", editable = true, order = 23)
    private BigDecimal responsibilityBonus;
    /** 绩效奖金。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绩效奖金", editable = true, order = 24)
    private BigDecimal performanceBonus;
    /** 水电费。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "水电费", editable = true, order = 25)
    private BigDecimal waterElec;
    /** 特殊加款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "特殊加款", editable = true, order = 26)
    private BigDecimal otherAddPrice;
    /** 加款说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加款说明", editable = true, order = 27)
    private String otherAddDesc;
    /** 特殊减款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "特殊减款", editable = true, order = 28)
    private BigDecimal otherReducePrice;
    /** 减款说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "减款说明", editable = true, order = 29)
    private String otherReduceDesc;
    /** 社保。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "社保", editable = true, order = 30)
    private BigDecimal socialSecurity;
    /** 实得金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实得金额", editable = false, order = 31)
    private BigDecimal actualAmount;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 32)
    private String remark;
    /** 状态，参见 {@link PerformanceStatus}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 33)
    private String status;
    /** 审核人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核人", editable = false, order = 34)
    private Long approvedBy;
    /** 审核人显示名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approvedBy")
    private String approvedByName;
    /** 审核时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 35)
    private LocalDateTime approvedAt;
    /** 创建人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 36)
    private Long createBy;
    /** 创建人显示名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 37)
    private LocalDateTime createTime;
    /** 更新人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 38)
    private Long updateBy;
    /** 更新人显示名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 39)
    private LocalDateTime updateTime;

    /** 独立授权，新增不继承修改权。 */
    @FieldResource(value = "performanceAccountCreate", name = "绩效与额外奖励·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 来源任务。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源任务", editable = true, order = 3)
        private Boolean taskId;
        /** 员工。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 6)
        private Boolean employeeId;
        /** 核算月份。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核算月份", editable = true, order = 8)
        private Boolean period;
        /** 奖励期次仅在登记时指定。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "奖励期次", editable = true, order = 40)
        private Boolean bonusTerm;
        /** 订单类别比例。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单类别比例", editable = true, order = 12)
        private Boolean classRate;
        /** 调整比例。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调整比例", editable = true, order = 13)
        private Boolean adjustRate;
        /** 关单原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关单原因", editable = true, order = 14)
        private Boolean closeReason;
        /** 计入工龄奖。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计入工龄奖", editable = true, order = 15)
        private Boolean includeTenure;
        /** 培训天数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "培训天数", editable = true, order = 18)
        private Boolean trainingBonusDays;
        /** 夜班天数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "夜班天数", editable = true, order = 19)
        private Boolean nightSubsidyDays;
        /** 报餐次数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报餐次数", editable = true, order = 20)
        private Boolean mealOrders;
        /** 用餐次数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用餐次数", editable = true, order = 21)
        private Boolean mealUses;
        /** E级技术奖。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "E级技术奖", editable = true, order = 22)
        private Boolean technicalAward;
        /** 责任奖金。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "责任奖金", editable = true, order = 23)
        private Boolean responsibilityBonus;
        /** 绩效奖金。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绩效奖金", editable = true, order = 24)
        private Boolean performanceBonus;
        /** 水电费。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "水电费", editable = true, order = 25)
        private Boolean waterElec;
        /** 特殊加款。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "特殊加款", editable = true, order = 26)
        private Boolean otherAddPrice;
        /** 加款说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加款说明", editable = true, order = 27)
        private Boolean otherAddDesc;
        /** 特殊减款。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "特殊减款", editable = true, order = 28)
        private Boolean otherReducePrice;
        /** 减款说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "减款说明", editable = true, order = 29)
        private Boolean otherReduceDesc;
        /** 社保。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "社保", editable = true, order = 30)
        private Boolean socialSecurity;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 32)
        private Boolean remark;
    }
}
