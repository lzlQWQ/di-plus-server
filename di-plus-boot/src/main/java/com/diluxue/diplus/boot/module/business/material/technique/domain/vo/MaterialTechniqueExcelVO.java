package com.diluxue.diplus.boot.module.business.material.technique.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.boot.module.business.material.technique.constant.MaterialTechniqueKind;
import java.util.List;
import lombok.Data;

/**
 * 面料工艺目录授权导出，关联值只导出名称。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "materialTechnique", purpose = FieldResource.Purpose.EXPORT)
public class MaterialTechniqueExcelVO {
    /** 所属类型，采用 {@link MaterialTechniqueKind} 的常量名。 */
    @ExcelProperty("工艺类别")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "kind")
    private String kind;

    /** 同类主级的真实主键，仅二级记录使用。 */
    @ExcelProperty("上级目录")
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

    /** 英文名。 */
    @ExcelProperty("英文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameEn")
    private String nameEn;

    /** 通用名。 */
    @ExcelProperty("通用名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "commonName")
    private String commonName;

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
    public record Sheet(List<MaterialTechniqueExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}
}
