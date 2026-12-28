package com.diluxue.diplus.boot.module.business.order.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Positive;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 订单物料计划按来源生产单分页。 */
@Data
@EqualsAndHashCode(callSuper = true)
// 明细列通过计划明细、生产单及物料档案联合授权，不能借用同名的计划单头字段。
@PageParam.Headers(resource = "materialPlan", value = {"orderNo", "deliveryDate", "itemCode:", "itemName:", "spec:",
        "accessoryFlag:", "plannedQty:", "unitName:", "po:", "orderColor:", "orderSize:"})
public class MaterialPlanQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {
    @Positive
    @SerializeAsString
    private Long orderId;
    @Size(max = 120)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    @Size(max = 180)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String po;
    private Boolean accessoryFlag;
    /** 左栏仅取单据，右栏按当前选中的生产订单加载。 */
    private Boolean headersOnly;

    /** 仅加工用料选择器使用。默认仍按单头分页。 */
    private ProcessingMode processingMode;

    /** 按款色尺码展开或按同单同一 BOM 汇总后分页。 */
    public enum ProcessingMode { LINES, BOM }
}
