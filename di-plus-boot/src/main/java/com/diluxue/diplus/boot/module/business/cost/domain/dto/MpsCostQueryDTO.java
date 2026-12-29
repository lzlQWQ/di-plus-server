package com.diluxue.diplus.boot.module.business.cost.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 制单成本列表与导出共用查询条件。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "mpsCost", value = {
        "number", "date", "totalQuantity", "operatorName", "operationTime", "fabricAmount", "accessoryAmount",
        "laborAmount", "cooperationAmount", "otherAmount", "totalAmount", "unitCost"})
public class MpsCostQueryDTO extends ExtensionQuery {
    /** 仅接受服务端确定的单一来源的可见列表字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64, groups = {Default.class, PageParam.Filter.class})
    private String sourceSort;
    /** 与来源字段成对提交，升序为真。 */
    private Boolean sourceAsc;
    /** 按授权备注单头列筛选。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 6000, groups = {Default.class, PageParam.Filter.class})
    private String noteFilter;
    /** 按备注列排序，和其他排序互斥。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64, groups = {Default.class, PageParam.Filter.class})
    private String noteSort;
    /** 备注列升序为真。 */
    private Boolean noteAsc;
    /** 从指定制单跳入。 */
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long mpsId;
    /** 只匹配制单编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class})
    private String keyword;
    /** 制单日期起。 */
    private LocalDate startDate;
    /** 制单日期止。 */
    private LocalDate endDate;
    /** 按最近一次事件的有效确认状态筛选。 */
    private Boolean confirmed;
}
