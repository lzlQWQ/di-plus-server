package com.diluxue.diplus.boot.module.business.order.custom.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** 仅单据自身字段允许直接筛选，来源名称不得参与未授权查询。 */
@Getter
@Setter
@PageParam.Headers(resource = "orderCustom", value = {"number","kind","status","remark","createTime","updateTime"})
public class CustomOrderQueryDTO extends ExtensionQuery {
    /** 单号模糊搜索。 */
    @Size(max = 32)
    private String number;
    /** 三类单据共用单号和范围。 */
    @Pattern(regexp = "CUSTOM|PRODUCTION|NOTICE")
    private String kind;
    /** 业务状态。 */
    @Pattern(regexp = "DRAFT|SUBMITTED|APPROVED|FINANCED|PART_PRODUCED|PRODUCED|VOID")
    private String status;
}
