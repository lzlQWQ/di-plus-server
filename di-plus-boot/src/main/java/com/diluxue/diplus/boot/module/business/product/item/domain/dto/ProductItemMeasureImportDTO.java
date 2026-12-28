package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 款号分码、量体和充绒表格原始行。按字符串接收主键及十进制数，避免 Excel 往返时损失精度。 */
@Data
public class ProductItemMeasureImportDTO {
    /** 款号主键。 */
    @Schema(description = "款号主键")
    @Size(max = 19)
    private String itemId;
    /** 技术分组。 */
    @Schema(description = "技术分组")
    @Size(max = 10)
    private String group;
    /** 分组版本。 */
    @Schema(description = "分组版本")
    @Size(max = 10)
    private String version;
    /** 行主键。 */
    @Schema(description = "行主键")
    @Size(max = 19)
    private String rowId;
    /** 姓名。 */
    @Schema(description = "姓名")
    @Size(max = 80)
    private String personName;
    /** 工号。 */
    @Schema(description = "工号")
    @Size(max = 80)
    private String personCode;
    /** 部门。 */
    @Schema(description = "部门")
    @Size(max = 100)
    private String departmentName;
    /** 部位。 */
    @Schema(description = "部位")
    @Size(max = 120)
    private String name;
    /** 款码。 */
    @Schema(description = "款码")
    @Size(max = 80)
    private String styleSize;
    /** 尺寸单位。 */
    @Schema(description = "尺寸单位")
    @Size(max = 8)
    private String measureUnit;
    /** 尺寸。 */
    @Schema(description = "尺寸")
    @Size(max = 26)
    private String measureValue;
    /** 正公差。 */
    @Schema(description = "正公差")
    @Size(max = 26)
    private String positiveError;
    /** 负公差。 */
    @Schema(description = "负公差")
    @Size(max = 26)
    private String negativeError;
    /** 洗后尺寸。 */
    @Schema(description = "洗后尺寸")
    @Size(max = 26)
    private String washValue;
    /** 原始尺寸。 */
    @Schema(description = "原始尺寸")
    @Size(max = 26)
    private String originalValue;
    /** 客户尺寸。 */
    @Schema(description = "客户尺寸")
    @Size(max = 26)
    private String customerValue;
    /** 前档差。 */
    @Schema(description = "前档差")
    @Size(max = 26)
    private String stepBefore;
    /** 后档差。 */
    @Schema(description = "后档差")
    @Size(max = 26)
    private String stepAfter;
    /** 逐码档差。 */
    @Schema(description = "逐码档差")
    @Size(max = 26)
    private String stepOverride;
    /** 面积。 */
    @Schema(description = "面积")
    @Size(max = 26)
    private String fillArea;
    /** 充绒系数。 */
    @Schema(description = "充绒系数")
    @Size(max = 26)
    private String fillRate;
    /** 充绒量（克，只读）。 */
    @Schema(description = "充绒量（克，只读）")
    @Size(max = 26)
    private String fillWeight;
    /** 备注。 */
    @Schema(description = "备注")
    @Size(max = 300)
    private String remark;
}
