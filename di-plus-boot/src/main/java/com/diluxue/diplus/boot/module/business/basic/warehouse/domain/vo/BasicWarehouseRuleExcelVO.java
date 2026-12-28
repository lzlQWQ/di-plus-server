package com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 默认仓库规则导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicWarehouseRule", purpose = FieldResource.Purpose.EXPORT)
public class BasicWarehouseRuleExcelVO {

    /** 规则名称。 */
    @ExcelProperty("规则名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 业务类型。 */
    @ExcelProperty("业务类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "business")
    private String business;

    /** 部门。 */
    @ExcelProperty("部门")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "departmentId")
    private String departmentName;

    /** 物料分类。 */
    @ExcelProperty("物料分类")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    private String categoryName;

    /** 默认仓库。 */
    @ExcelProperty("默认仓库")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseId")
    private String warehouseName;

    /** 优先级。 */
    @ExcelProperty("优先级")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "priority")
    private String priority;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;

    /** 停用状态。 */
    @ExcelProperty("停用状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private String disabledFlag;

}
