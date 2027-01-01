package com.diluxue.diplus.boot.module.business.personnel.grade.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

/**
 * 职务等级授权导出，关联值只导出名称。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "personnelGrade", purpose = FieldResource.Purpose.EXPORT)
public class PersonnelGradeExcelVO {
    /** 编码。 */
    @ExcelProperty("编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private String code;

    /** 名称。 */
    @ExcelProperty("名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 导出可读状态，不向工作簿写入内部布尔编码。 */
    @ExcelProperty("启用状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "enabled")
    private String enabled;

    /** 最低薪资。 */
    @ExcelProperty("最低薪资")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "salary")
    private BigDecimal salary;

    /** 编制人数。 */
    @ExcelProperty("编制人数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "complement")
    private Integer complement;

    /** 排序号。 */
    @ExcelProperty("排序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sortOrder")
    private Integer sortOrder;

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
    public record Sheet(List<PersonnelGradeExcelVO> rows, List<String> keys, List<ExcelUtil.DynamicColumn> columns) {}
}
