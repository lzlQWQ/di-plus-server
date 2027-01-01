package com.diluxue.diplus.boot.module.business.workstation.equipment.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.boot.module.business.workstation.equipment.constant.WorkstationEquipmentStatus;
import java.util.List;
import lombok.Data;

/**
 * 设备组与机台授权导出，关联值只导出名称。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "workstationEquipment", purpose = FieldResource.Purpose.EXPORT)
public class WorkstationEquipmentExcelVO {
    /** 启用状态，采用 {@link WorkstationEquipmentStatus} 的常量名。 */
    @ExcelProperty("启用状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private String status;

    /** 所属设备组的真实主键，仅机台记录使用。 */
    @ExcelProperty("所属设备组")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentId")
    private String parentName;

    /** 编码。 */
    @ExcelProperty("编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private String code;

    /** 名称。 */
    @ExcelProperty("名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 规格型号。 */
    @ExcelProperty("规格型号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "specification")
    private String specification;

    /** 工位编号。 */
    @ExcelProperty("工位编号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "stationNo")
    private String stationNo;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;

    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private String createTime;

    /** 更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private String updateTime;
    /** 创建人展示姓名，沿用创建人查看权。 */
    @ExcelProperty("创建人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 更新人展示姓名，沿用更新人查看权。 */
    @ExcelProperty("更新人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 同一次授权查询的固定行和动态列，按原始结果顺序对齐。 */
    public record Sheet(List<WorkstationEquipmentExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}
}
