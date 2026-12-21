package com.diluxue.diplus.boot.module.system.datascope.domain;

import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 数据可见范围选项视图对象。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataScopeViewTypeVO {

    /**
     * 数据可见范围编码，对应本人、本商户、指定商户或全部。
     *
     * @see DataScopeViewTypeEnum
     */
    @Schema(description = "可见范围")
    private Integer viewType;

    /**
     * 数据可见范围展示名称。
     */
    @Schema(description = "可见范围名称")
    private String viewTypeName;

    /**
     * 可见范围等级权重，用于前端选项排序与范围大小标识。
     */
    @Schema(description = "级别,用于表示范围大小")
    private Integer viewTypeLevel;
}
