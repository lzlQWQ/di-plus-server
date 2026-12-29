package com.diluxue.diplus.boot.module.business.cost.share.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareEntity.Status;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** 金额依赖实时来源权限，禁止用表头推测来源信息。 */
@Getter
@Setter
@PageParam.Headers(resource = "costShare", value = {"number", "date", "subject", "remark"})
public class CostShareQueryDTO extends ExtensionQuery {
    /** 编号模糊匹配。 */
    @Size(max = 64)
    private String number;
    /** 状态筛选，见 {@link Status}。 */
    private Status status;
}
