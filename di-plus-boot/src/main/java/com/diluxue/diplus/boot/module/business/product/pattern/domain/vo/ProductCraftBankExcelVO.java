package com.diluxue.diplus.boot.module.business.product.pattern.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 工艺库授权导出。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "productCraftBank", purpose = FieldResource.Purpose.EXPORT)
public class ProductCraftBankExcelVO {
    /** 单号。 */
    @ExcelProperty("单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
    private String number;
    /** 审核状态。 */
    @ExcelProperty("审核状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approved")
    private String approved;
    /** 标准工时（秒）。 */
    @ExcelProperty("标准工时（秒）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "totalSeconds")
    private BigDecimal totalSeconds;
    /** 工价合计。 */
    @ExcelProperty("工价合计")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "totalPrice")
    private BigDecimal totalPrice;
    /** 创建人。 */
    @ExcelProperty("创建人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 更新人。 */
    @ExcelProperty("更新人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private LocalDateTime createTime;
    /** 更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private LocalDateTime updateTime;
    /** 名称。 */
    @ExcelProperty("名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;
    /** 分类。 */
    @ExcelProperty("分类")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "category")
    private String category;
    /** 说明。 */
    @ExcelProperty("说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;
}
