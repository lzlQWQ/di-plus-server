package com.diluxue.diplus.boot.module.business.quality.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 按检验参数字段权限导出，来源与审计人员仅输出姓名。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "qualityCriterion", purpose = FieldResource.Purpose.EXPORT)
public class QualityCriterionExcelVO {
    /** 类型。 */
    @ExcelProperty("类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "kind")
    private String kind;
    /** 所属上级。 */
    @ExcelProperty("所属上级")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentId")
    private String parentName;
    /** 其他上级仅导出已授权名称。 */
    @ExcelProperty("其他上级")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "extraParentIds")
    private String extraParentNames;
    /** 名称。 */
    @ExcelProperty("名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;
    /** 英文名称。 */
    @ExcelProperty("英文名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameEn")
    private String nameEn;
    /** 顺序。 */
    @ExcelProperty("顺序")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sortOrder")
    private Integer sortOrder;
    /** 合格级别。 */
    @ExcelProperty("合格级别")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "accepted")
    private String accepted;
    /** 默认物测类别。 */
    @ExcelProperty("默认物测类别")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "physicalType")
    private String physicalType;
    /** 物测下限。 */
    @ExcelProperty("物测下限")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "physicalMin")
    private String physicalMin;
    /** 物测上限。 */
    @ExcelProperty("物测上限")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "physicalMax")
    private String physicalMax;
    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;
    /** 停用。 */
    @ExcelProperty("停用")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private String disabledFlag;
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
