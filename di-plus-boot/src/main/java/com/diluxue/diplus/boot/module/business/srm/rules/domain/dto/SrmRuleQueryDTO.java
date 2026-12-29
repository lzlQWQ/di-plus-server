package com.diluxue.diplus.boot.module.business.srm.rules.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 规则列表及动态列筛选。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(resource = "srmRules", value = {"name", "scope", "status", "versionNo", "devWeight",
        "supplyWeight", "minCoverage", "effectiveDate", "createTime", "publishedTime"})
public class SrmRuleQueryDTO extends ExtensionQuery {
    /** 名称包含匹配。 */
    @Size(max = 100)
    private String name;
    /** 精确匹配生效范围。 */
    @Size(max = 16)
    private String scope;
}
