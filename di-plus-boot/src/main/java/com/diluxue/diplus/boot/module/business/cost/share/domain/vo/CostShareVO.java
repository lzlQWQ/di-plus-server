package com.diluxue.diplus.boot.module.business.cost.share.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareEntity.Status;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 成本分摊逐字段授权。 */
@Data
@FieldResource(value = "costShare", name = "成本分摊", purpose = FieldResource.Purpose.OUTPUT)
public class CostShareVO implements PageDesignService.Row {
    /** 通过原单权限和日志授权后返回最近百条摘要。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "操作历史", editable = false, order = 18)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<History> history;

    /** 不输出经办人主键、工资或调账明细。 */
    public record History(LocalDateTime occurTime, String operation) {}

    /** 主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long id;
    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;
    /** 动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 分摊单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分摊单号", editable = false, order = 4)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;
    /** 归属日期。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "归属日期", editable = false, order = 5)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate date;
    /** 费用科目。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用科目", editable = false, order = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String subject;
    /** 待摊费用。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待摊费用", editable = false, order = 7)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal expense;
    /** 工资单。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工资单", editable = false, order = 8)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long wageId;
    /** 工资单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工资单号", editable = false, order = 9)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String wageNumber;
    /** 工资金额。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工资金额", editable = false, order = 10)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal wageAmount;
    /** 调账金额。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调账金额", editable = true, order = 11)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal adjustment;
    /** 调账原因。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调账原因", editable = true, order = 12)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reason;
    /** 待摊总额。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待摊总额", editable = false, order = 13)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal amount;
    /** 按数量分摊。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "按数量分摊", editable = true, order = 14)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean byQuantity;
    /** 分摊状态，见 {@link Status}。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分摊状态", editable = false, order = 15)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String status;
    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 16)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 制造项目。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制造项目", editable = true, order = 17)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Project> projects;

    /** 成本分摊·项目逐字段授权。 */
    @Data
    @FieldResource(value = "costShareProject", name = "成本分摊·项目", purpose = FieldResource.Purpose.OUTPUT)
    public static class Project implements DetailColumn {
        /** 项目主键。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        private Long id;
        /** 行扩展。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
        /** 核算制单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核算制单", editable = false, order = 3)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        private Long mpsId;
        /** 制单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 4)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String number;
        /** 独立项目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "独立项目", editable = false, order = 5)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String project;
        /** 制造数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制造数量", editable = false, order = 6)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal quantity;
        /** 分摊前成本。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分摊前成本", editable = false, order = 7)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal cost;
        /** 本币报价单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币报价单价", editable = false, order = 8)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal quote;
        /** 分摊额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分摊额", editable = false, order = 9)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal allocated;
        /** 摊后单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "摊后单价", editable = false, order = 10)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal unitCost;
        /** 单件成本减报价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件成本减报价", editable = false, order = 11)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal variance;
        /** 当前归属月生效的同版制单分摊合计，仅归集接口返回。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本月分摊合计", editable = false, order = 12)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal monthAllocated;
        /** 截至归属月末同版制单的有效分摊总额，含本月。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截至月末累计分摊", editable = false, order = 13)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal cumulativeAllocated;
        /** 原始核算成本只取一次，叠加累计分摊后平摊到每件。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "归集后单价", editable = false, order = 14)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal cumulativeUnitCost;
    }

    /** 成本分摊·新增逐字段授权。 */
    @FieldResource(value = "costShareCreate", name = "成本分摊·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 归属日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "归属日期", editable = true, order = 5)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private LocalDate date;
        /** 费用科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用科目", editable = true, order = 6)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String subject;
        /** 待摊费用。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待摊费用", editable = true, order = 7)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal expense;
        /** 工资单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工资单", editable = true, order = 8)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        private Long wageId;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 16)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String remark;
    }

    /** 成本分摊·项目·新增逐字段授权。 */
    @FieldResource(value = "costShareProjectCreate", name = "成本分摊·项目·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ProjectCreate {
        /** 核算制单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核算制单", editable = true, order = 3)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        private Long mpsId;
        /** 独立项目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "独立项目", editable = true, order = 5)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String project;
        /** 制造数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制造数量", editable = true, order = 6)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal quantity;
        /** 分摊前成本。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分摊前成本", editable = true, order = 7)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal cost;
        /** 本币报价单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币报价单价", editable = true, order = 8)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal quote;
    }
}
