package com.diluxue.diplus.boot.module.business.srm.bid.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.bid.constant.SrmBidEnum;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 内部询价 · 列表筛选。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "srmBid", value = {"bidNo", "teamName", "processNo", "description",
        "needSample", "sampleDate", "deadline", "status", "createTime"})
public class SrmBidQueryDTO extends PageParam {
    /** 单号或组别。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String keyword;
    /** 单据状态。见 {@link SrmBidEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 20)
    private String status;
    /** 供方。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    private Long archiveId;
    /** 六小时内到期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean urgent;
    /** 扩展字段筛选。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 6000)
    private String extensionFilter;
}
