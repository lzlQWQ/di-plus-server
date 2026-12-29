package com.diluxue.diplus.boot.module.business.stock.domain.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 库存单据导入原文。关联列只接收用户能看到的标签或业务编码。
 * @author Codex
 * @since 2026/12/28
 */
@Getter
@Setter
public class StockImportDTO {
    /** 分组号。 */
    @Size(max = 100, message = "分组号过长")
    private String groupKey;

    /** 开单日期。 */
    @NotBlank(message = "开单日期必填")
    @Size(max = 1000, message = "开单日期过长")
    private String date;

    /** 仓库，不接收系统主键。 */
    @NotBlank(message = "仓库必填")
    @Size(max = 1000, message = "仓库过长")
    private String warehouseId;

    /** 目标仓库，不接收系统主键。 */
    @Size(max = 1000, message = "目标仓库过长")
    private String targetWarehouseId;

    /** 客户，不接收系统主键。 */
    @Size(max = 1000, message = "客户过长")
    private String customerId;

    /** 次品退厂的原加工厂编码或完整可见标签。 */
    @Size(max = 1000, message = "加工厂过长")
    private String factoryId;

    /** 按文本导入的辅料框码。 */
    @Size(max = 100, message = "框码过长")
    private String frameCode;

    /** 原因。 */
    @Size(max = 1000, message = "原因过长")
    private String reason;

    /** 备注。 */
    @Size(max = 1000, message = "备注过长")
    private String remark;

    /** 已审核生产报工单号，不接收系统主键。 */
    @Size(max = 1000, message = "生产报工单号过长")
    private String progressId;

    /** 配货或销售来源，使用可见单号与单内行号定位。 */
    @Size(max = 1000, message = "来源单据行过长")
    private String sourceLineId;

    /** 来源批次，不接收系统主键。 */
    @Size(max = 1000, message = "来源批次过长")
    private String lotId;

    /** 物料编码，不接收系统主键。 */
    @Size(max = 1000, message = "物料编码过长")
    private String materialId;

    /** 款号，不接收系统主键。 */
    @Size(max = 1000, message = "款号过长")
    private String styleId;
    /** 销售订单明细，使用授权的完整标签。 */
    @Size(max = 1000, message = "销售订单明细过长")
    private String salesLineId;
    /** 货品规格，使用授权的完整标签。 */
    @Size(max = 1000, message = "货品规格过长")
    private String skuId;

    /** 库位，不接收系统主键。 */
    @Size(max = 1000, message = "库位过长")
    private String binId;

    /** 目标库位，不接收系统主键。 */
    @Size(max = 1000, message = "目标库位过长")
    private String targetBinId;

    /** PO。 */
    @Size(max = 1000, message = "PO过长")
    private String po;

    /** 颜色。 */
    @Size(max = 1000, message = "颜色过长")
    private String color;

    /** 尺码。 */
    @Size(max = 1000, message = "尺码过长")
    private String size;

    /** 规格。 */
    @Size(max = 1000, message = "规格过长")
    private String spec;

    /** 新批号。 */
    @Size(max = 1000, message = "新批号过长")
    private String batch;

    /** 调入颜色。 */
    @Size(max = 1000, message = "调入颜色过长")
    private String targetColor;

    /** 调入规格。 */
    @Size(max = 1000, message = "调入规格过长")
    private String targetSpec;

    /** 调入色系。 */
    @Size(max = 1000, message = "调入色系过长")
    private String colorSeries;

    /** 释放跟单。 */
    @Size(max = 1000, message = "释放跟单过长")
    private String releaseTrack;

    /** 调拨来源码。 */
    @Size(max = 1000, message = "调拨来源码过长")
    private String scanCode;

    /** 卷匹条码。 */
    @Size(max = 1000, message = "卷匹条码过长")
    private String barcode;

    /** 数量。 */
    @NotBlank(message = "数量必填")
    @Size(max = 1000, message = "数量过长")
    private String quantity;

    /** 实收匹数独立于件数，空值不推测。 */
    @Size(max = 19, message = "实收匹数过长")
    private String rollCount;

    /** 已签收交接单号。 */
    @Size(max = 1000, message = "关联名称过长")
    private String dispatchId;

    /** 安全上限。 */
    @Size(max = 1000, message = "安全上限过长")
    private String upperQuantity;

    /** 单价。 */
    @Size(max = 1000, message = "单价过长")
    private String price;

    /** 明细备注。 */
    @Size(max = 1000, message = "明细备注过长")
    private String lineRemark;

    /** 单头动态字段。 */
    @Size(max = 32767, message = "单头动态字段过长")
    private String extensions;

    /** 明细动态字段。 */
    @Size(max = 32767, message = "明细动态字段过长")
    private String rowExtensions;

    /** 执行流程：识别模板契约之外的属性 -> 拒绝伪造系统字段。 */
    @JsonAnySetter
    public void rejectUnknown(String key, Object value) {
        throw new IllegalArgumentException("导入字段未在模板中登记");
    }
}
