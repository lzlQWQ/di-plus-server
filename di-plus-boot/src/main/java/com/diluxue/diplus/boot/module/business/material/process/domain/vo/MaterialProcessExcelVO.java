package com.diluxue.diplus.boot.module.business.material.process.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessOwner;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessStatus;
import java.util.List;
import lombok.Data;

/**
 * 面料加工工序授权导出，关联值只导出名称。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "materialProcess", purpose = FieldResource.Purpose.EXPORT)
public class MaterialProcessExcelVO {
    /** 工序档案号。 */
    @ExcelProperty("工序档案号")
    @FieldProperty(value = "number")
    private String number;
    /** 原档类型，取值见 {@link MaterialProcessOwner}。 */
    @ExcelProperty("原档类型")
    @FieldProperty(value = "ownerKind")
    private String ownerKind;
    /** 原档。 */
    @ExcelProperty("原档")
    @FieldProperty(value = "ownerId")
    private String ownerLabel;
    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(value = "remark")
    private String remark;
    /** 工序状态，取值见 {@link MaterialProcessStatus}。 */
    @ExcelProperty("工序状态")
    @FieldProperty(value = "status")
    private String status;
    /** 审核人。 */
    @ExcelProperty("审核人")
    @FieldProperty(value = "approvedBy")
    private String approvedByName;
    /** 审核时间。 */
    @ExcelProperty("审核时间")
    @FieldProperty(value = "approvedTime")
    private String approvedTime;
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
    public record Sheet(List<MaterialProcessExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}
}
