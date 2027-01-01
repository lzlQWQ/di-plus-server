package com.diluxue.diplus.boot.module.business.progress.domain.dto.query;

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
 * 采购进度列表与导出共享查询条件。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "purchaseProgress", value = {
        "orderNo", "status", "orderDate", "supplierName", "itemCode", "itemName",
        "spec", "color", "unitName", "po", "productionNo", "requisitionNo",
        "shares", "plannedQty", "quantity", "deliveredQty", "receivedQty", "inspectedQty",
        "qualifiedQty", "rejectedQty", "rejectedReturnQty", "stockInQty", "returnedQty", "netQty",
        "transitQty", "reservedQty", "pendingQty", "dueDate", "lastReceiptDate", "delayDays",
        "reviewerName", "reviewTime", "remark1", "remark2", "remark3", "remark4",
        "remark5", "replyOverDays", "replyPoints", "replyReason", "replyRegisteredAt",
        "replyRemindedAt", "lineClosedAt", "lineClosedBy", "lineCloseReason"})
public class PurchaseProgressQueryDTO extends ExtensionQuery {
    /** 选定的采购单头动态列，静态列仍走 headerSort。 */
    @Size(max = 64, groups = {Default.class, PageParam.Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sourceSort;

    /** 动态列方向，与来源编码成对提交。 */
    private Boolean sourceAsc;

    /** 按已发布的独立备注字段筛选。 */
    @Size(max = 6000, groups = {Default.class, PageParam.Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String noteFilter;

    /** 独立备注排序字段，不能同时提交单据或表头排序。 */
    @Size(max = 64, groups = {Default.class, PageParam.Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String noteSort;

    /** 独立备注排序方向。 */
    private Boolean noteAsc;

    /** 指定采购单。 */
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long orderId;
    /** 面料、辅料或不限。 */
    private Boolean accessoryFlag;
    /** 在可见快照和关联单号中按文字匹配。 */
    @Size(max = 120, groups = {Default.class, PageParam.Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 复核状态。 */
    private Boolean reviewed;
    /** 按当前快照有无站内催复时间筛选，省略时不限制，须具备该时间字段的查看权限。 */
    private Boolean reminded;
    /** 是否逾期未交。 */
    private Boolean overdue;
    /** 是否存在欠交。 */
    private Boolean pending;
    /** 交期起。 */
    private LocalDate dateStart;
    /** 交期止。 */
    private LocalDate dateEnd;
}
