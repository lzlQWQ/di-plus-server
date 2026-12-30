package com.diluxue.diplus.boot.module.business.cost.share.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareEntity.Status;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** 列表只查排可展示总额，含工资来源的金额始终屏蔽。 */
@Getter
@Setter
@PageParam.Headers(resource = "costShare", value = {"number", "date", "subject", "remark", "amount"})
public class CostShareQueryDTO extends ExtensionQuery {
    /** 编号模糊匹配。 */
    @Size(max = 64)
    private String number;
    /** 状态筛选，见 {@link Status}。 */
    private Status status;
}
