package com.diluxue.diplus.boot.module.business.task.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 订单任务列表和导出共用的表头筛选、排序及日期查询。
 * @author DiPlus
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "orderTask", value = {"number", "title", "status", "dueDate", "remark",
        "receivedAt", "completedAt", "result", "cancelReason", "cancelledAt", "remindCount", "lastRemindAt",
        "createTime", "updateTime"})
public class OrderTaskQueryDTO extends PageParam {
    /** 任务单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 32, groups = {Default.class, Filter.class})
    private String number;
    /** 关联生产订单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive(groups = {Default.class, Filter.class})
    @SerializeAsString
    private Long productionId;
    /** 状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Pattern(regexp = "PENDING|ACCEPTED|COMPLETED|CANCELLED|", groups = {Default.class, Filter.class})
    private String status;
    /** 截止日起。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate dueStart;
    /** 截止日止。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate dueEnd;
    /** 只看本人负责。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean mine;
    /** 只看逾期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean overdue;
    /** 动态筛选。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 6000, groups = {Default.class, Filter.class})
    private String extensionFilter;
}
