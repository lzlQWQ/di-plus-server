package com.diluxue.diplus.boot.module.business.finance.monthcost.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Getter;

/**
 * 期间固定列，批次及独立备注列按实际可见范围追加。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@ExcelIgnoreUnannotated
@FieldResource(value = "financeMonthCost", purpose = FieldResource.Purpose.EXPORT)
public class MonthCostExcelVO {
    /** 账簿名称。 */
    @ExcelProperty("账簿")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private final String book;
    /** 名称不以仓库主键代替。 */
    @ExcelProperty("仓库")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private final String warehouseName;
    /** 会计自然月。 */
    @ExcelProperty("月份")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private final String month;
    /** 盘点状态。 */
    @ExcelProperty("盘点状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private final String status;

    /** 只能使用当前授权查询返回的期间。 */
    public MonthCostExcelVO(MonthCostVO.Period period) {
        book = period.book;
        warehouseName = period.warehouseName;
        month = period.month;
        status = period.status;
    }
}
