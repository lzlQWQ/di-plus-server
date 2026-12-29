package com.diluxue.diplus.boot.module.business.pieces.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 裁片与半成品专账，单张工票为收发与追溯的最小单位。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "pieceStock", purpose = FieldResource.Purpose.EXPORT)
public class PieceExcelVO {
    /** 专账单号。 */
    @ExcelProperty("专账单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
    private String number;
    /** 业务类型。 */
    @ExcelProperty("业务类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "kind")
    private String kind;
    /** 状态。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private String status;
    /** 工票。 */
    @ExcelProperty("工票")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "ticketId")
    private String ticketNo;
    /** 收货箱码按原始文本导出。 */
    @ExcelProperty("收货箱码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "boxCode")
    private String boxCode;
    /** 仓库。 */
    @ExcelProperty("仓库")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseId")
    private String warehouseName;
    /** 调入仓。 */
    @ExcelProperty("调入仓")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "targetWarehouseId")
    private String targetWarehouseName;
    /** 原入库单。 */
    @ExcelProperty("原入库单")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sourceId")
    private String sourceNo;
    /** 委外加工厂。 */
    @ExcelProperty("委外加工厂")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factoryId")
    private String factoryName;
    /** 业务件数。 */
    @ExcelProperty("业务件数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "quantity")
    private Integer quantity;
    /** 账面件数。 */
    @ExcelProperty("账面件数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bookQty")
    private Integer bookQty;
    /** 收发变动。 */
    @ExcelProperty("收发变动")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "deltaQty")
    private Integer deltaQty;
    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;
    /** 创建人。 */
    @ExcelProperty("创建人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private LocalDateTime createTime;
    /** 更新人。 */
    @ExcelProperty("更新人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private LocalDateTime updateTime;
}
