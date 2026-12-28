package com.diluxue.diplus.boot.module.business.cooperation.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import lombok.Getter;

/**
 * 仅导出有权查看的在外台账列，不导出领料或库存主键。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@ExcelIgnoreUnannotated
@FieldResource(value = "cooperationOutside", purpose = FieldResource.Purpose.EXPORT)
public class OutsideExcelVO {
    /** 领料单号。 */
    @ExcelProperty("领料单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String number;
    /** 领料类型。 */
    @ExcelProperty("领料类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String kind;
    /** 领料日期。 */
    @ExcelProperty("领料日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String date;
    /** 加工单号。 */
    @ExcelProperty("加工单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String sourceNumber;
    /** 加工厂。 */
    @ExcelProperty("加工厂")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String factoryName;
    /** 原发料仓。 */
    @ExcelProperty("原发料仓")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String warehouseName;
    /** 物料编码与名称。 */
    @ExcelProperty("物料编码与名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String materialName;
    /** 领料规格。 */
    @ExcelProperty("领料规格")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String spec;
    /** 原批号。 */
    @ExcelProperty("原批号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String batch;
    /** 库存单位。 */
    @ExcelProperty("库存单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String unit;
    /** 过账净领料量。 */
    @ExcelProperty("过账净领料量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String quantity;
    /** 累计退料量。 */
    @ExcelProperty("累计退料量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String returned;
    /** 累计实耗量。 */
    @ExcelProperty("累计实耗量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String consumed;
    /** 累计损耗量。 */
    @ExcelProperty("累计损耗量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String lossQuantity;
    /** 在外余额。 */
    @ExcelProperty("在外余额")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String balance;
    /** 待过账占用量。 */
    @ExcelProperty("待过账占用量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String reserved;
    /** 可退可核销量。 */
    @ExcelProperty("可退可核销量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    public String available;

    /** 执行流程：复制已授权字段 -> 将领料类别转为中文 -> 按原精度保留实物数量。 */
    public OutsideExcelVO(OutsideVO row) {
        // 所有属性均来自同一已裁剪的投影，原始主键和未授权列不参与文本转换。
        number = row.number;
        kind = row.kind == null ? null : CooperationKind.valueOf(row.kind).title;
        date = row.date;
        sourceNumber = row.sourceNumber;
        factoryName = row.factoryName;
        warehouseName = row.warehouseName;
        materialName = row.materialName;
        spec = row.spec;
        batch = row.batch;
        unit = row.unit;
        quantity = row.quantity;
        returned = row.returned;
        consumed = row.consumed;
        lossQuantity = row.lossQuantity;
        balance = row.balance;
        reserved = row.reserved;
        available = row.available;
    }
}
