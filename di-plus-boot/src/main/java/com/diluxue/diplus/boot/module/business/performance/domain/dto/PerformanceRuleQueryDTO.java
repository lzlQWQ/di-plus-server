package com.diluxue.diplus.boot.module.business.performance.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceKind;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceStatus;

/** 岗位绩效与工龄奖查询及导出条件。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "performanceRule", value = {"kind", "position", "grade", "minHours", "maxHours", "baseAmount", "firstMoney", "nextMoney", "status", "remark", "createTime", "enabled"})
public class PerformanceRuleQueryDTO extends ExtensionQuery {
    /** 按岗位筛选。 */
    @Size(max = 80, groups = {Default.class, PageParam.Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 状态，参见 {@link PerformanceStatus}。 */
    @Size(max = 16, groups = {Default.class, PageParam.Filter.class})
    private String status;
    /** 类型，参见 {@link PerformanceKind}。 */
    @Size(max = 16, groups = {Default.class, PageParam.Filter.class})
    private String kind;
}
