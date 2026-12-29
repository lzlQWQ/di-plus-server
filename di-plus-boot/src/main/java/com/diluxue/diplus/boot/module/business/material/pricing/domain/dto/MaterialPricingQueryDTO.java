package com.diluxue.diplus.boot.module.business.material.pricing.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;
import jakarta.validation.groups.Default;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 阶梯损耗与采购价分页筛选。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "materialPricing", value = {"unitName", "spec", "colorCode", "minQty", "price",
        "supplierColorCode", "supplierColor", "maxQty", "fixedLoss", "lossRate", "validFrom", "validTo", "remark", "status", "createTime", "updateTime"})
public class MaterialPricingQueryDTO extends PageParam {
    /** 物料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Positive(groups = {Default.class, PageParam.Filter.class})
    private Long materialId;
    /** 供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Positive(groups = {Default.class, PageParam.Filter.class})
    private Long supplierId;
    /** 状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 12, groups = {Default.class, PageParam.Filter.class})
    private String status;
    /** 是否辅料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean accessoryFlag;
    /** 动态筛选。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 6000, groups = {Default.class, PageParam.Filter.class})
    private String extensionFilter;
}
