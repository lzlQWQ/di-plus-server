package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import cn.idev.excel.annotation.ExcelProperty;
import lombok.AllArgsConstructor;
import lombok.Data;

/** 款号技术表格仅固定版本及主键定位列，其余列取当前档案可见字段的有序投影。 */
@Data
@AllArgsConstructor
public class ProductItemMeasureExcelVO {
    /** 款号主键。 */
    @ExcelProperty(value = "款号主键", index = 0)
    private String itemId;
    /** 技术分组。 */
    @ExcelProperty(value = "技术分组", index = 1)
    private String group;
    /** 分组版本。 */
    @ExcelProperty(value = "分组版本", index = 2)
    private String version;
    /** 行主键。 */
    @ExcelProperty(value = "行主键", index = 3)
    private String rowId;
}
