package com.diluxue.diplus.boot.module.business.finance.voucher.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** 数据库分页，名称仅供已授权的账套和模板查排。 */
@Getter
@Setter
@PageParam.Headers({"number","name","status","createTime","updateTime"})
public class VoucherQueryDTO extends ExtensionQuery {
    /** 支持编号字面包含。 */
    @Size(max = 80)
    private String keyword;
    /** 受控状态，见 VoucherKind.State。 */
    @Size(max = 20)
    private String status;
}
