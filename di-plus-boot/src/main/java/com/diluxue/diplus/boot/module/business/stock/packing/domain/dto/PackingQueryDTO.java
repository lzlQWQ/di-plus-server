package com.diluxue.diplus.boot.module.business.stock.packing.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 按计划、单据和状态筛选装箱计划。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(value = {"number", "documentNumber", "bundleCode", "status", "capacity", "quantity", "createTime"}, resource = "stockPacking")
public class PackingQueryDTO extends PageParam {
    /** 计划单号片段。 */
    @Size(max = 40)
    private String number;
    /** 库存单号片段。 */
    @Size(max = 40)
    private String documentNumber;
    /** 整箱冲销时按原外箱码精确查找计划。 */
    @Size(max = 40)
    private String bundleCode;
    /** 只允许按可见状态筛选。 */
    @Size(max = 16)
    private String status;
    /** 动态字段条件由公司设计服务解析。 */
    @Size(max = 16000)
    private String extraFilter;
}
