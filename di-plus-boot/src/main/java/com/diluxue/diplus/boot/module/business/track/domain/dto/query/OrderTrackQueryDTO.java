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
        "size", "quantity", "issuedQty", "scheduledQty", "lastScheduledDate", "reportedQty", "outsourcedQty", "stockInQty", "pendingQty",
        "completionRate", "materialCount", "readyCount"})
public class OrderTrackQueryDTO extends ExtensionQuery {
    /** 从生产订单进入时按单头主键定位。 */
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long orderId;

    /** 按款色码行展开，默认按整单。 */
    private Boolean split;

    /** 生产单号、外部单号、款号、款名、PO。 */
    @Size(max = 120, groups = {Default.class, PageParam.Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;

    /** 单头交货日期下界，含当天。 */
    private LocalDate dateStart;

    /** 单头交货日期上界，含当天。 */
    private LocalDate dateEnd;

    /** 是否逾期未完。 */
    private Boolean overdue;

    /** 已净入库数量是否满足订单。 */
    private Boolean completed;

    /** 用料是否全部满足，未知不参与是或否的判断。 */
    private Boolean ready;
}
