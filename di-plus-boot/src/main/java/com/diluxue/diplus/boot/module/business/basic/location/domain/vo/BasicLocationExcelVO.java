package com.diluxue.diplus.boot.module.business.basic.location.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/**
 * 库位授权导出列。
 * @author lzl
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicLocation", purpose = FieldResource.Purpose.EXPORT)
public class BasicLocationExcelVO {

    /** 所属仓库。 */
    @ExcelProperty("所属仓库")
    @FieldProperty(value = "warehouseId")
    private String warehouseName;

    /** 库位编码。 */
    @ExcelProperty("库位编码")
    @FieldProperty(value = "code")
    private String code;

    /** 库位名称。 */
    @ExcelProperty("库位名称")
    @FieldProperty(value = "name")
    private String name;

    /** 状态。 */
    @ExcelProperty("状态")
    @FieldProperty(value = "enabled")
    private String enabled;

    /** 是否空箱。 */
    @ExcelProperty("是否空箱")
    @FieldProperty(value = "isEmptyBox")
    private String isEmptyBox;

    /** 是否补空箱。 */
    @ExcelProperty("是否补空箱")
    @FieldProperty(value = "replenishEmptyBox")
    private String replenishEmptyBox;

    /** 料箱回库。 */
    @ExcelProperty("料箱回库")
    @FieldProperty(value = "boxBackToWarehouse")
    private String boxBackToWarehouse;

    /** 容量。 */
    @ExcelProperty("容量")
    @FieldProperty(value = "capacityQty")
    private String capacityQty;

    /** 货架号。 */
    @ExcelProperty("货架号")
    @FieldProperty(value = "shelfNo")
    private String shelfNo;

    /** 层号。 */
    @ExcelProperty("层号")
    @FieldProperty(value = "layerNo")
    private String layerNo;

    /** 层高。 */
    @ExcelProperty("层高")
    @FieldProperty(value = "layerHeight")
    private String layerHeight;

    /** 客户。 */
    @ExcelProperty("客户")
    @FieldProperty(value = "customerIds")
    private String customers;

    /** 物料。 */
    @ExcelProperty("物料")
    @FieldProperty(value = "accessoryIds")
    private String accessories;

    /** 创建人。 */
    @ExcelProperty("创建人")
    @FieldProperty(value = "createBy")
    private String createByName;

    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(value = "createTime")
    private String createTime;

    /** 修改人。 */
    @ExcelProperty("修改人")
    @FieldProperty(value = "updateBy")
    private String updateByName;

    /** 修改时间。 */
    @ExcelProperty("修改时间")
    @FieldProperty(value = "updateTime")
    private String updateTime;
}
