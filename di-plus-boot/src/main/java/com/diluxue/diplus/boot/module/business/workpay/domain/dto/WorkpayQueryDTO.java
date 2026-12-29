package com.diluxue.diplus.boot.module.business.workpay.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** 工资列表与完整筛选导出共用同一表头白名单。 */
@Getter
@Setter
@PageParam.Headers({"number","month","status","createTime","updateTime"})
public class WorkpayQueryDTO extends ExtensionQuery {
    /** 单据编号搜索。 */
    @Size(max=32)
    private String number;
    /** 归属月份。 */
    @Size(max=7)
    private String month;
    /** 状态取自工资状态枚举。 */
    @Size(max=20)
    private String status;
}
