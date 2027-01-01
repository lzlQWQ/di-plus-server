package com.diluxue.diplus.boot.module.business.personnel.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

/** 受控的单名员工等级变更历史。未核准薪资时不生成金额列。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "personnelEmployee", purpose = FieldResource.Purpose.EXPORT)
public class EmployeeGradeExcelVO {
    /** 当前所属员工名称。 */
    @ExcelProperty("业务员工")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String employeeName;
    /** 生效日期。 */
    @ExcelProperty("生效日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "gradeDate")
    private String gradeDate;
    /** 关联或解除。 */
    @ExcelProperty("操作")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "gradeAssignments")
    private String action;
    /** 原档编码。 */
    @ExcelProperty("等级编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "gradeId")
    private String gradeCode;
    /** 原档名称。 */
    @ExcelProperty("等级名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "gradeId")
    private String gradeName;
    /** 关联时的最低薪资。 */
    @ExcelProperty("关联时最低薪资")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "gradeSalary")
    private BigDecimal gradeSalary;

    /** 已核历史及本次可输出的列。 */
    public record Sheet(List<EmployeeGradeExcelVO> rows, List<String> keys) {}
}
