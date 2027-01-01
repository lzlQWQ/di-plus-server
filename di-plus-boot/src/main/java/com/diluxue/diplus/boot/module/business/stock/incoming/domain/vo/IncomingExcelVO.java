package com.diluxue.diplus.boot.module.business.stock.incoming.domain.vo;

import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.stock.incoming.constant.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.Map;
import java.util.List;
import lombok.Data;
import cn.idev.excel.annotation.*;

/**
 * 全量筛选后导出授权的来料列。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "stockIncoming", purpose = FieldResource.Purpose.EXPORT)
public class IncomingExcelVO {
    /** 单号。 */
    @ExcelProperty("单号")
    @FieldProperty("number")
    private String number;
    /** 单据类别，见 {@link IncomingKind}。 */
    @ExcelProperty("单据类别")
    @FieldProperty("kind")
    private String kind;
    /** 状态，见 {@link IncomingStatus}。 */
    @ExcelProperty("状态")
    @FieldProperty("status")
    private String status;
    /** 板号。 */
    @ExcelProperty("板号")
    @FieldProperty("boardNumber")
    private String boardNumber;
    /** 来源单号。 */
    @ExcelProperty("来源单号")
    @FieldProperty("sourceNumber")
    private String sourceNumber;
    /** 客户名称。 */
    @ExcelProperty("客户名称")
    @FieldProperty("customerName")
    private String customerName;
    /** 仓库名称。 */
    @ExcelProperty("仓库名称")
    @FieldProperty("warehouseName")
    private String warehouseName;
    /** 本厂工序名称。 */
    @ExcelProperty("本厂工序名称")
    @FieldProperty("processName")
    private String processName;
    /** 有权查看的原工序编码与名称，避免在工作簿暴露内部主键。 */
    @ExcelProperty("来料加工工序")
    @FieldProperty("incomingProcessIds")
    private String incomingProcessText;
    /** 业务日期。 */
    @ExcelProperty("业务日期")
    @FieldProperty("date")
    private String date;
    /** 客户款号。 */
    @ExcelProperty("客户款号")
    @FieldProperty("customerItem")
    private String customerItem;
    /** 单位。 */
    @ExcelProperty("单位")
    @FieldProperty("unit")
    private String unit;
    /** 合同号。 */
    @ExcelProperty("合同号")
    @FieldProperty("contractNo")
    private String contractNo;
    /** 工艺说明。 */
    @ExcelProperty("工艺说明")
    @FieldProperty("processRemark")
    private String processRemark;
    /** 部位。 */
    @ExcelProperty("部位")
    @FieldProperty("part")
    private String part;
    /** 色号。 */
    @ExcelProperty("色号")
    @FieldProperty("colorCode")
    private String colorCode;
    /** 尺码。 */
    @ExcelProperty("尺码")
    @FieldProperty("sizeCode")
    private String sizeCode;
    /** 收货条码。 */
    @ExcelProperty("收货条码")
    @FieldProperty("barcode")
    private String barcode;
    /** 单据数量。 */
    @ExcelProperty("单据数量")
    @FieldProperty("quantity")
    private BigDecimal quantity;
    /** 加工单价。 */
    @ExcelProperty("加工单价")
    @FieldProperty("price")
    private BigDecimal price;
    /** 加工金额。 */
    @ExcelProperty("加工金额")
    @FieldProperty("amount")
    private BigDecimal amount;
    /** 已占用。 */
    @ExcelProperty("已占用")
    @FieldProperty("reserved")
    private BigDecimal reserved;
    /** 已执行。 */
    @ExcelProperty("已执行")
    @FieldProperty("used")
    private BigDecimal used;
    /** 剩余可转。 */
    @ExcelProperty("剩余可转")
    @FieldProperty("available")
    private BigDecimal available;
    /** 退货占用。 */
    @ExcelProperty("退货占用")
    @FieldProperty("returnReserved")
    private BigDecimal returnReserved;
    /** 已退货。 */
    @ExcelProperty("已退货")
    @FieldProperty("returned")
    private BigDecimal returned;
    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty("remark")
    private String remark;
    /** 列表中可见的创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty("createTime")
    private String createTime;
    /** 列表中可见的最近一次更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty("updateTime")
    private String updateTime;
}
