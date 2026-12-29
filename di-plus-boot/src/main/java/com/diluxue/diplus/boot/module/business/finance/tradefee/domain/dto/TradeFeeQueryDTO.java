package com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 分页与导出使用同一范围及动态字段过滤。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers({"number","kind","status","remark","createTime","updateTime"})
public class TradeFeeQueryDTO extends ExtensionQuery {
    /** 财务单号包含。 */
    @Size(max=60)
    private String number;
    /** 业务类别。 */
    @Size(max=10)
    private String kind;
    /** 当前状态。 */
    @Size(max=10)
    private String status;
}
