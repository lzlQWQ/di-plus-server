package com.diluxue.diplus.boot.module.business.material.control.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 物料超数控制「供应商」模式下左侧供应商摘要分页查询参数。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "partnerSupplier", value = {"code", "name"})
public class MaterialOverageSupplierQueryDTO extends PageParam {

    /** 供应商编码或名称模糊关键词。 */
    @Schema(description = "供应商编码/名称关键词")
    @Size(max = 100, message = "供应商筛选关键词最多 100 字符")
    private String keyword;
}
