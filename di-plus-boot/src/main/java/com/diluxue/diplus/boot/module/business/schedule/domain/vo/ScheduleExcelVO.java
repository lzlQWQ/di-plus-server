package com.diluxue.diplus.boot.module.business.schedule.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 排产列表完整条件导出。只输出已授权的原始字段和来源标签。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "supplySchedule", purpose = FieldResource.Purpose.EXPORT, plain = {"id", "extensions"})
public class ScheduleExcelVO implements PageDesignService.Row {
    /** 仅用于按原始主键批量取动态值，不进入文件。 */
    @SerializeAsString
    private Long id;
    /** 动态字段由公共导出工具按授权另行生成列。 */
    private Map<String, List<String>> extensions;
    /** 排产单号。 */
    @ExcelProperty("排产单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String number;
    /** 状态。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String status;
    /** 锁排。 */
    @ExcelProperty("锁排")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String scheduleLocked;
    /** 排产日期。 */
    @ExcelProperty("排产日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String bizDate;
    /** 生产订单行。 */
    @ExcelProperty("生产订单行")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String productionId;
    /** 制单。 */
    @ExcelProperty("制单")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String mpsLineId;
    /** 加工厂。 */
    @ExcelProperty("加工厂")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String factoryId;
    /** 生产线。 */
    @ExcelProperty("生产线")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String lineId;
    /** 当日产能。 */
    @ExcelProperty("当日产能")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String capacity;
    /** 排产数量。 */
    @ExcelProperty("排产数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String quantity;
    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;
    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String createTime;
    /** 更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String updateTime;
}
