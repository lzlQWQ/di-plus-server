package com.diluxue.diplus.boot.module.business.material.development.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentDimension;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 开发单明细专用动作，仅允许选中行、维度、驳回原因或正式建档动态值。
 * @author Codex
 * @since 2026/12/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DevelopmentLineActionDTO extends DevelopmentActionDTO {
    /** 已保存且归属同一开发单的行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotEmpty
    @Size(max = 100)
    private List<@NotNull @Valid Target> lines;
    /** 逐项办理的审批维度，见 {@link DevelopmentDimension}，归档时不得提交。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(min = 1, max = 3)
    private List<@NotNull DevelopmentDimension> dimensions;
    /** 仅驳回动作接受意见，不能为空白。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500)
    private String reason;

    /** 行主键与版本复用单头动作定位约束，正式建档仅接受额外的动态值。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Target extends DevelopmentActionDTO {
        /** 正式面料新增扩展，受原档授权和动态必填控制。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> extensions;
    }
}
