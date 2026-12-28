package com.diluxue.diplus.boot.module.business.cost.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.util.Objects;
import lombok.Data;

/**
 * 可见核算结果，不导出原始主键、校验标记及追溯内部信息。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "mpsCost", purpose = FieldResource.Purpose.EXPORT)
public class MpsCostExcelVO {
    /** 制单号。 */
    @ExcelProperty("制单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
    private String number;

    /** 开单日期。 */
    @ExcelProperty("开单日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "date")
    private String date;

    /** 制单件数。 */
    @ExcelProperty("制单件数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "totalQuantity")
    private String totalQuantity;

    /** 已确认。 */
    @ExcelProperty("已确认")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "confirmed")
    private String confirmed;

    /** 操作人。 */
    @ExcelProperty("操作人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "operatorName")
    private String operatorName;

    /** 操作时间。 */
    @ExcelProperty("操作时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "operationTime")
    private String operationTime;

    /** 面料金额。 */
    @ExcelProperty("面料金额")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "fabricAmount")
    private String fabricAmount;

    /** 辅料金额。 */
    @ExcelProperty("辅料金额")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "accessoryAmount")
    private String accessoryAmount;

    /** 报工费用。 */
    @ExcelProperty("报工费用")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "laborAmount")
    private String laborAmount;

    /** 外协费用。 */
    @ExcelProperty("外协费用")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "cooperationAmount")
    private String cooperationAmount;

    /** 其他费用。 */
    @ExcelProperty("其他费用")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "otherAmount")
    private String otherAmount;

    /** 总成本。 */
    @ExcelProperty("总成本")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "totalAmount")
    private String totalAmount;

    /** 单件成本。 */
    @ExcelProperty("单件成本")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "unitCost")
    private String unitCost;

    /** 取授权后的成本行 -> 转为可读日期与状态 -> 生成导出行。 */
    public static MpsCostExcelVO from(MpsCostVO row) {
        // 仅转换服务端已按字段及来源裁剪的值
        var out = new MpsCostExcelVO();
        // 制单号按当前授权输出
        out.number = row.getNumber();
        // 开单日期按当前授权输出
        out.date = Objects.toString(row.getDate(), "").replace('T', ' ');
        // 制单件数按当前授权输出
        out.totalQuantity = row.getTotalQuantity();
        // 已确认按当前授权输出
        out.confirmed = row.getConfirmed() == null ? null : row.getConfirmed() ? "已确认" : "未确认";
        // 操作人按当前授权输出
        out.operatorName = row.getOperatorName();
        // 操作时间按当前授权输出
        out.operationTime = Objects.toString(row.getOperationTime(), "").replace('T', ' ');
        // 面料金额按当前授权输出
        out.fabricAmount = row.getFabricAmount();
        // 辅料金额按当前授权输出
        out.accessoryAmount = row.getAccessoryAmount();
        // 报工费用按当前授权输出
        out.laborAmount = row.getLaborAmount();
        // 外协费用按当前授权输出
        out.cooperationAmount = row.getCooperationAmount();
        // 其他费用按当前授权输出
        out.otherAmount = row.getOtherAmount();
        // 总成本按当前授权输出
        out.totalAmount = row.getTotalAmount();
        // 单件成本按当前授权输出
        out.unitCost = row.getUnitCost();
        return out;
    }
}
