package com.diluxue.diplus.boot.module.business.finance.importbill.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 进口单列表与表头筛选。
 * @author DiPlus
 * @since 2026/12/31
 */
@Getter
@Setter
@PageParam.Headers({"number", "status", "billDate", "voyage", "customsNumber", "declarationDate", "remark", "updateTime"})
public class ImportBillQueryDTO extends ExtensionQuery {
    /** 按单号查询。 */
    @Size(max = 60)
    private String number;
    /** 单据状态。 */
    @Size(max = 10)
    private String status;
    /** 船名航次或航班。 */
    @Size(max = 100)
    private String voyage;
}
