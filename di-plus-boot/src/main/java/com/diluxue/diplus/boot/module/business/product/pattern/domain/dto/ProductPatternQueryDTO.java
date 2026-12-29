package com.diluxue.diplus.boot.module.business.product.pattern.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;
import jakarta.validation.groups.Default;
import com.diluxue.diplus.base.common.domain.PageParam;

/**
 * 列表和导出使用相同条件，款号和工艺库反查按原单主键。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers({"number", "name", "category", "itemId", "patternCode", "revision", "shape",
        "approved", "ieApproved", "bankId", "totalSeconds", "totalPrice", "createBy", "createTime",
        "updateBy", "updateTime", "remark"})
public class ProductPatternQueryDTO extends ExtensionQuery {
    /** 名称包含匹配。 */
    @Size(max = 80, groups = {Default.class, PageParam.Filter.class})
    private String keyword;
    /** 审核条件。 */
    private Boolean approved;
    /** 款号反查。 */
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long itemId;
    /** 工艺库反查。 */
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long bankId;
    /** 版号包含匹配。 */
    @Size(max = 48, groups = {Default.class, PageParam.Filter.class})
    private String patternCode;
}
