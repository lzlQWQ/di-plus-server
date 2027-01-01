package com.diluxue.diplus.boot.module.business.workpay.hours.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.workpay.hours.constant.WorkHoursStatus;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;

/**
 * 计时工单分页、详情共用的授权输出。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@FieldResource(value = "workHours", name = "计时工单", purpose = FieldResource.Purpose.OUTPUT)
public class WorkHoursVO implements PageDesignService.Row, UserService.AuditRow {

    /** 计时工单主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 统一生成的 TW 计时单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计时单号", editable = false, order = 1)
    private String number;

    /** 业务状态，取 {@link WorkHoursStatus} 的常量名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
    private String status;

    /** 实际生产员工的业务档案主键。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计时员工", editable = false, order = 3)
    private Long employeeId;

    /** 计时员工显示值，与来源主键共用字段权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "employeeId")
    private String employeeName;

    /** 计时归属日，按自然月计薪。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计时日期", editable = false, order = 4)
    private LocalDate workDate;

    /** 已签收派工的真实主键。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源派工", editable = false, order = 5)
    private Long dispatchId;

    /** 来源派工显示值，与来源主键共用字段权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "dispatchId")
    private String dispatchNumber;

    /** 有权限的实际裁剪计划主键。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "裁剪计划", editable = false, order = 6)
    private Long planId;

    /** 裁剪计划显示值，与来源主键共用字段权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "planId")
    private String planNumber;

    /** 该计划关联制单采用的工序主键。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产工序", editable = false, order = 7)
    private Long operationId;

    /** 生产工序显示值，与来源主键共用字段权限。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "operationId")
    private String operationName;

    /** 独立计时填写内容，关联时取已授权工序名称快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计时事项", editable = true, order = 8)
    private String taskName;

    /** 关联计划或派工的本次完成件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "完成件数", editable = true, order = 9)
    private Integer quantity;

    /** 开始时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开始时间", editable = true, order = 10)
    private String startTime;

    /** 结束时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结束时间", editable = true, order = 11)
    private String endTime;

    /** 无起止时间时填写，按小时计。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "手填小时", editable = true, order = 12)
    private BigDecimal manualHours;

    /** 正班小时，与另一分项一并登记。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "正班小时", editable = true, order = 17)
    private BigDecimal regularHours;

    /** 加班小时，与另一分项一并登记。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加班小时", editable = true, order = 18)
    private BigDecimal overtimeHours;

    /** 由起止分钟或手填小时确定的工资数量。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核定工时", editable = false, order = 13)
    private BigDecimal hours;

    /** 按小时计价，不从员工档案推算。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计时单价", editable = true, order = 14)
    private BigDecimal price;

    /** 核定工时乘计时单价，按行四舍五入到分。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计时金额", editable = false, order = 15)
    private BigDecimal amount;

    /** 计时说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计时说明", editable = true, order = 16)
    private String remark;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 31)
    private LocalDateTime createTime;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 32)
    private LocalDateTime updateTime;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 41)
    private Long createBy;

    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 42)
    private Long updateBy;

    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 按发布版本提交的动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /**
     * 新增填写权与编辑权独立，员工、日期及关联来源在建档后不可变。
     * @author Codex
     * @since 2026/12/31
     */
    @FieldResource(value = "workHoursCreate", name = "计时工单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 实际生产员工的业务档案主键。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计时员工", editable = true, order = 103)
        private Boolean employeeId;

        /** 计时归属日，按自然月计薪。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计时日期", editable = true, order = 104)
        private Boolean workDate;

        /** 已签收派工的真实主键。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源派工", editable = true, order = 105)
        private Boolean dispatchId;

        /** 有权限的实际裁剪计划主键。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "裁剪计划", editable = true, order = 106)
        private Boolean planId;

        /** 该计划关联制单采用的工序主键。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产工序", editable = true, order = 107)
        private Boolean operationId;

        /** 独立计时填写内容，关联时取已授权工序名称快照。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计时事项", editable = true, order = 108)
        private Boolean taskName;

        /** 关联计划或派工的本次完成件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "完成件数", editable = true, order = 109)
        private Boolean quantity;

        /** 开始时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开始时间", editable = true, order = 110)
        private Boolean startTime;

        /** 结束时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结束时间", editable = true, order = 111)
        private Boolean endTime;

        /** 无起止时间时填写，按小时计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "手填小时", editable = true, order = 112)
        private Boolean manualHours;

        /** 正班小时，与另一分项一并登记。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "正班小时", editable = true, order = 117)
        private Boolean regularHours;

        /** 加班小时，与另一分项一并登记。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加班小时", editable = true, order = 118)
        private Boolean overtimeHours;

        /** 按小时计价，不从员工档案推算。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计时单价", editable = true, order = 114)
        private Boolean price;

        /** 计时说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计时说明", editable = true, order = 116)
        private Boolean remark;
    }
}
