package com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/**
 * 托盘档案导出，不含内部主键。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicPallet", purpose = FieldResource.Purpose.EXPORT)
public class PalletExcelVO {
    /** 托盘编码。 */
    @ExcelProperty("托盘编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private String code;

    /** 托盘名称。 */
    @ExcelProperty("托盘名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 仓库。 */
    @ExcelProperty("仓库")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseId")
    private String warehouseName;

    /** 库位。 */
    @ExcelProperty("库位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "locationId")
    private String locationName;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;

    /** 在盘箱数。 */
    @ExcelProperty("在盘箱数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "boxCount")
    private Integer boxCount;

    /** 在盘件数。 */
    @ExcelProperty("在盘件数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "quantity")
    private Integer quantity;

    /** 装载状态。 */
    @ExcelProperty("装载状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "loaded")
    private String loaded;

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
    private java.time.LocalDateTime createTime;

    /** 更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private java.time.LocalDateTime updateTime;
}
