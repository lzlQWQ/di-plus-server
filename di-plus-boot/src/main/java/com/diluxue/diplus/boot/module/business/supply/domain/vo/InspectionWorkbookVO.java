package com.diluxue.diplus.boot.module.business.supply.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Flaw;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.LabTest;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Roll;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 检验工作簿的父记录身份与稳定明细，只供通用工作簿读取，不作为业务响应。
 * @author Codex
 * @since 2026/12/28
 */
@Data
public class InspectionWorkbookVO implements PageDesignService.Row {
    /** 检验单主键。 */
    @SerializeAsString
    private Long id;
    /** 主单状态。 */
    private String status;
    /** 主单乐观锁。 */
    private Integer version;
    /** 工作簿不接收主单动态列。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 经过授权的逐卷实测与动态列。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Roll> rolls;
    /** 经过授权的疵点明细与动态列。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Flaw> flaws;
    /** 经过授权的理化项目与动态列。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<LabTest> tests;
}
