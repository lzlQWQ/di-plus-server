package com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.query.PartnerSupplierQueryDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 供应商档案当前页动态行列受控导出请求参数。
 *
 * <p>仅接收查询筛选分页条件、当前页实际可见数据行主键列表与当前可见业务列键列表，
 * 不接受前端拼装的展示文字单元格、操作列或勾选状态。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class PartnerSupplierExportDTO {

    /** 单次当前页导出允许的最大行键数量，对齐分页上限。 */
    public static final int MAX_EXPORT_ROWS = 500;

    /** 单次当前页导出允许的最大列键数量。 */
    public static final int MAX_EXPORT_COLUMNS = 128;

    /** 当前已加载列表页对应的筛选、表头条件及分页参数。 */
    @Schema(description = "当前页查询与分页参数")
    @NotNull(message = "导出查询参数不能为空")
    @Valid
    private PartnerSupplierQueryDTO query;

    /** 当前页按展示顺序排列的数据行主键 ID 列表。 */
    @Schema(description = "当前页有序数据行 ID 列表")
    @SerializeElementsAsString
    @NotEmpty(message = "导出行列表不能为空")
    @Size(max = MAX_EXPORT_ROWS, message = "单页导出行数不能超过 500 条")
    private List<@NotNull(message = "行 ID 不能为空") @Positive(message = "行 ID 必须为正数") Long> rowIds;

    /** 当前页按用户可见顺序排列的业务列属性键列表。 */
    @Schema(description = "当前页有序可见业务列键列表")
    @NotEmpty(message = "导出列列表不能为空")
    @Size(max = MAX_EXPORT_COLUMNS, message = "导出列数量超过上限")
    private List<@NotBlank(message = "导出列键不能为空") @Size(max = 64, message = "导出列键过长") String> columnKeys;
}
