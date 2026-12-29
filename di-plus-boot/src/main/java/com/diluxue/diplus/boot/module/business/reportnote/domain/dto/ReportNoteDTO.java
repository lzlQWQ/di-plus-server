package com.diluxue.diplus.boot.module.business.reportnote.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 单键报表备注。来源由实际入口确定，不能由客户端指定资源或备注主键。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
public class ReportNoteDTO {
    /** 原业务行主键。 */
    @NotNull @Positive @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long id;
    /** 零表示首次填写。 */
    @NotNull @Min(0)
    private Integer version;
    /** 只提交已更改字段，空数组清除单个值。 */
    @NotEmpty @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
}
