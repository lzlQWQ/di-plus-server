package com.diluxue.diplus.boot.module.business.supply.domain.vo;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Map;

/**
 * 来源选项，仅按当前来源和目标字段权限提供批次信息。
 * @param value 来源记录键
 * @param label 已裁剪的单号和物料名称
 * @param remaining 收货可检余额，前置或复检为单次上限，独立物料为空
 * @param exempt 有免检权限且分类允许时为真，无权时省略
 * @param rollNumber 直接送检或转收货后有权查看的送货卷号，其余来源为空
 * @param materialId 可查看物料时用于试算分类抽检标准
 * @param referenceKeys 管理端按来源字段分别授权的只读主表引用
 * @author Codex
 * @since 2026/12/28
 */
public record InspectionOptionVO(String value, String label, String remaining, Boolean exempt, String rollNumber, String materialId,
                                 @JsonInclude(JsonInclude.Include.NON_EMPTY) @AuditField(policy = AuditFieldPolicy.IGNORE)
                                 @Schema(hidden = true)
                                 Map<String, SupplyFields.Reference> referenceKeys) {
    /** 沿用原构造方式时不提供额外主键。 */
    public InspectionOptionVO(String value, String label, String remaining, Boolean exempt, String rollNumber, String materialId) {
        this(value, label, remaining, exempt, rollNumber, materialId, null);
    }
}
