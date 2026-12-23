package com.diluxue.diplus.boot.module.business.partner.factory.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.query.PartnerFactoryQueryDTO;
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
 * 加工厂档案当前页受控导出请求参数。
 *
 * <p>仅承载当前页的筛选排序查询条件、当前页有序主键列表与有序业务列键列表，
 * 不接收前端单元格文本；服务端按同一页重查并核验行集有效性与列权限后生成文件。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class PartnerFactoryExportDTO {

    /** 当前页使用的完整筛选、表头条件、排序与分页参数。 */
    @Schema(description = "当前页查询条件")
    @NotNull(message = "查询条件不能为空")
    @Valid
    private PartnerFactoryQueryDTO query;

    /** 当前页已加载且有序展示的加工厂档案主键 ID 列表。 */
    @Schema(description = "当前页有序行主键列表")
    @SerializeElementsAsString
    @NotEmpty(message = "导出行列表不能为空")
    @Size(max = 500, message = "单次当前页导出最多 500 行")
    private List<@NotNull(message = "导出行主键不能为空") @Positive(message = "导出行主键必须为正数") Long> rowIds;

    /** 当前页可见且有序排列的导出业务列键列表。 */
    @Schema(description = "当前页有序可见业务列键列表")
    @NotEmpty(message = "导出列列表不能为空")
    @Size(max = 100, message = "导出列数量超限")
    private List<@NotBlank(message = "导出列键不能为空") @Size(max = 64, message = "导出列键长度超限") String> columnKeys;
}
