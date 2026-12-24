package com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseQualityEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import lombok.Data;

/**
 * 仓库授权导出列。
 * @author lzl
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicWarehouse", purpose = FieldResource.Purpose.EXPORT)
public class BasicWarehouseExcelVO {

    /** 上级仓库。 */
    @ExcelProperty("上级仓库")
    @FieldProperty(value = "parentId")
    private String parentName;

    /** 同级顺序。 */
    @ExcelProperty("同级顺序")
    @FieldProperty(value = "sortOrder")
    private String sortOrder;

    /** 仓库编码。 */
    @ExcelProperty("仓库编码")
    @FieldProperty(value = "code")
    private String code;

    /** 仓库名称。 */
    @ExcelProperty("仓库名称")
    @FieldProperty(value = "name")
    private String name;

    /** 客户。 */
    @ExcelProperty("客户")
    @FieldProperty(value = "customerId")
    private String customerName;

    /** 公司。 */
    @ExcelProperty("公司")
    @FieldProperty(value = "companyId")
    private String companyName;

    /** 所属部门。 */
    @ExcelProperty("所属部门")
    @FieldProperty(value = "departmentId")
    private String departmentName;

    /** 类型，见 {@link WarehouseTypeEnum}。 */
    @ExcelProperty("类型")
    @FieldProperty(value = "type")
    private String type;

    /** 仓库类型，见 {@link WarehouseQualityEnum}。 */
    @ExcelProperty("仓库类型")
    @FieldProperty(value = "warehouseType")
    private String warehouseType;

    /** 生产单位。 */
    @ExcelProperty("生产单位")
    @FieldProperty(value = "produceUnit")
    private String produceUnit;

    /** 楼层。 */
    @ExcelProperty("楼层")
    @FieldProperty(value = "floor")
    private String floor;

    /** 重货最大存储层号。 */
    @ExcelProperty("重货最大存储层号")
    @FieldProperty(value = "heavyGoodsMaxLayerNo")
    private String heavyGoodsMaxLayerNo;

    /** 聚水潭主仓编号。 */
    @ExcelProperty("聚水潭主仓编号")
    @FieldProperty(value = "jstWarehouseMainCode")
    private String jstWarehouseMainCode;

    /** 聚水潭分仓编号。 */
    @ExcelProperty("聚水潭分仓编号")
    @FieldProperty(value = "jstWarehouseCode")
    private String jstWarehouseCode;

    /** oracleNs仓库id。 */
    @ExcelProperty("oracleNs仓库id")
    @FieldProperty(value = "oracleNsErpId")
    private String oracleNsErpId;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(value = "remark")
    private String remark;

    /** 调入仓库。 */
    @ExcelProperty("调入仓库")
    @FieldProperty(value = "warehouseInId")
    private String warehouseInName;

    /** 调入库位。 */
    @ExcelProperty("调入库位")
    @FieldProperty(value = "locationInId")
    private String locationInName;

    /** 是否启用。 */
    @ExcelProperty("是否启用")
    @FieldProperty(value = "enabled")
    private String enabled;

    /** 区分库位。 */
    @ExcelProperty("区分库位")
    @FieldProperty(value = "imsDistinguishStock")
    private String imsDistinguishStock;

    /** 增加库存。 */
    @ExcelProperty("增加库存")
    @FieldProperty(value = "isAddStock")
    private String isAddStock;

    /** 允许多次入库。 */
    @ExcelProperty("允许多次入库")
    @FieldProperty(value = "cardAgainIn")
    private String cardAgainIn;

    /** 负库存。 */
    @ExcelProperty("负库存")
    @FieldProperty(value = "isNegative")
    private String isNegative;

    /** 含税。 */
    @ExcelProperty("含税")
    @FieldProperty(value = "includingTax")
    private String includingTax;

    /** 生产订单。 */
    @ExcelProperty("生产订单")
    @FieldProperty(value = "apsOrder")
    private String apsOrder;

    /** 订单物料结案。 */
    @ExcelProperty("订单物料结案")
    @FieldProperty(value = "orderMateClose")
    private String orderMateClose;

    /** 参与成品出入库计算。 */
    @ExcelProperty("参与成品出入库计算")
    @FieldProperty(value = "imsInOutCount")
    private String imsInOutCount;

    /** 是否中转仓。 */
    @ExcelProperty("是否中转仓")
    @FieldProperty(value = "isTransit")
    private String isTransit;

    /** 是否参与自动调拨运算。 */
    @ExcelProperty("是否参与自动调拨运算")
    @FieldProperty(value = "isAutoAllot")
    private String isAutoAllot;

    /** 销售订单结案仓库。 */
    @ExcelProperty("销售订单结案仓库")
    @FieldProperty(value = "imsOrderClose")
    private String imsOrderClose;

    /** 成品库存区分生产订单。 */
    @ExcelProperty("成品库存区分生产订单")
    @FieldProperty(value = "imsStockDiffOrder")
    private String imsStockDiffOrder;

    /** 有单价金额。 */
    @ExcelProperty("有单价金额")
    @FieldProperty(value = "genBillDefaultPrice")
    private String genBillDefaultPrice;

    /** 是否抽库存仓。 */
    @ExcelProperty("是否抽库存仓")
    @FieldProperty(value = "isExtractStock")
    private String isExtractStock;

    /** 不库存预留。 */
    @ExcelProperty("不库存预留")
    @FieldProperty(value = "notReserveStock")
    private String notReserveStock;

    /** 库位手输建档。 */
    @ExcelProperty("库位手输建档")
    @FieldProperty(value = "isDict")
    private String isDict;

    /** 空箱解绑库位。 */
    @ExcelProperty("空箱解绑库位")
    @FieldProperty(value = "emptyBoxUnbindLocation")
    private String emptyBoxUnbindLocation;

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
