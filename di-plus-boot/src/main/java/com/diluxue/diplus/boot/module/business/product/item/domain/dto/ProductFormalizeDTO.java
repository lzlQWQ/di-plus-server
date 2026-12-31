package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 设计转正。保留原批次和版本，只有该入口可请求改号或同时补规格。
 *
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ProductFormalizeDTO extends ProductBatchDTO {

    /** 不指定时保留原码。自动改号与手填正式款号互斥。 */
    @Schema(description = "按款号编号规则逐款分配新号，省略或 false 时不自动改号")
    @JsonSetter(nulls = Nulls.FAIL)
    private Boolean autoGenerateItemCode;

    /** 正式款号仅允许单款手填，按档案款号长度校验。 */
    @Schema(description = "仅单款可指定新款号，与自动改号互斥")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSetter(nulls = Nulls.FAIL)
    @Size(min = 1, max = 64)
    private String itemCode;

    /** 老调用与档案同步未明确勾选时，不触发独立规格操作。 */
    @Schema(description = "按启用款色、款码和品牌补齐缺失原款规格，省略或 false 时不补")
    @JsonSetter(nulls = Nulls.FAIL)
    private Boolean generateSkus;
}
