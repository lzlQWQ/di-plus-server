package com.diluxue.diplus.boot.module.business.track.domain.dto.query;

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
 * 生产订单进度列表与导出共用查询条件。
 * @author DiPlus
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "orderTrack", value = {
        "orderNo", "externalNo", "status", "orderDate", "dueDate", "itemCode", "itemName", "po", "color",
        "skuBarcode:lines", "salesSkuBarcode:lines", "colorCode:lines", "lineDueDate:lines", "price:lines", "cycleDays:lines",
        "size", "quantity", "issuedQty", "scheduledQty", "lastScheduledDate", "reportedQty", "outsourcedQty", "stockInQty", "pendingQty",
        "completionRate", "materialCount", "readyCount", "factoryName:orderNo", "factoryDueDate:lines",
        "nodeName:orderNo", "plannedDate:orderNo", "actualDate:orderNo", "nodeRemark:orderNo", "nodeState:orderNo",
        "orderCount:orderNo", "itemCount:itemCode"})
public class OrderTrackQueryDTO extends ExtensionQuery {
    /** 已发布且可查的生产单头动态列，静态列仍走 headerSort。 */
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

    /** 从生产订单进入时按单头主键定位。 */
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long orderId;

    /** 按款色码行展开，默认按整单。 */
    private Boolean split;

    /** 只在分行查询时显示原单选定的规格，保留未选规格的历史订单行。 */
    private Boolean skuDetail;

    /** 按指定加工厂归并整单，不与分色分码同时使用。 */
    private Boolean byFactory;

    /** 从加工厂汇总进入时只定位已复核的工厂主键。 */
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long factoryId;

    /** 生产单号、外部单号、款号、款名、PO。规格视图允许按 150 字符的完整条码查找。 */
    @Size(max = 150, groups = {Default.class, PageParam.Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;

    /** 单头交货日期下界，含当天。 */
    private LocalDate dateStart;

    /** 单头交货日期上界，含当天。 */
    private LocalDate dateEnd;

    /** 精确定位生产订单已保存的节点名称，未指定时取当前节点。 */
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String milestoneName;

    /** 是否属于节点逾期未完成，独立于订单交期。 */
    private Boolean milestoneLate;

    /** 是否逾期未完。 */
    private Boolean overdue;

    /** 已净入库数量是否满足订单。 */
    private Boolean completed;

    /** 用料是否全部满足，未知不参与是或否的判断。 */
    private Boolean ready;
}
