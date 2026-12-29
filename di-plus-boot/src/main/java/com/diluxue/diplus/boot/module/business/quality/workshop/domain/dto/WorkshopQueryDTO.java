package com.diluxue.diplus.boot.module.business.quality.workshop.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 单头查询及制单下钻共用权限条件。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(resource = "qualityWorkshop", value = {"number", "status", "mpsNo", "dispatchNo", "processName", "itemCode", "color", "sizeName", "inspectionQty", "badQty", "acceptedQty", "createTime", "updateTime"})
public class WorkshopQueryDTO extends ExtensionQuery {
    /** 质检单号。 */
    @Size(max = 64)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 过滤阶段，见 {@link com.diluxue.diplus.boot.module.business.quality.workshop.constant.WorkshopStatus}。 */
    @Size(max = 16)
    private String status;
    /** 钻取制单。 */
    @Positive @SerializeAsString
    private Long mpsId;
    /** 款色联合键中的款号。 */
    @Size(max = 255)
    private String itemCode;
    /** 款色联合键中的颜色。 */
    @Size(max = 255)
    private String color;
    /** 导出时是否使用当前下钻层级。 */
    private Boolean grouped;
    /** true 只看项目用料，false 只看派工，未传按来源授权收敛。 */
    private Boolean project;
}
