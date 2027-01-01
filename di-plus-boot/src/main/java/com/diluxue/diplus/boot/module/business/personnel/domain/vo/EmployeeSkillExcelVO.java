package com.diluxue.diplus.boot.module.business.personnel.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import java.util.List;
import lombok.Data;

/** 单名员工的已保存技能清单，不含登录用户信息和工资。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "personnelEmployee", purpose = FieldResource.Purpose.EXPORT)
public class EmployeeSkillExcelVO {

    /** 分项所属员工。 */
    @ExcelProperty("业务员工")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String employeeName;

    /** 经工序查询与员工评定双重授权的名称。 */
    @ExcelProperty("评定工序")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "skillOperationId")
    private String operationName;

    /** 以等级和分数合并显示，避免将 E 误认为空值。 */
    @ExcelProperty("工序评定等级")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "operationLevel")
    private String level;

    /** 静态列与动态列保持相同顺序。 */
    public record Sheet(List<EmployeeSkillExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}
}
