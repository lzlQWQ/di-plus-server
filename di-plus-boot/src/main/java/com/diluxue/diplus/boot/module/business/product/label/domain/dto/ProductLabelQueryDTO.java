package com.diluxue.diplus.boot.module.business.product.label.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 授权范围内的打印单筛选。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(resource = "productLabel", value = {"number", "date", "remark", "approved", "printCount", "printed", "createTime", "updateTime"})
public class ProductLabelQueryDTO extends ExtensionQuery {
    /** 单号包含匹配。 */
    @Size(max = 64)
    private String number;
    /** 审核状态。 */
    private Boolean approved;
}
