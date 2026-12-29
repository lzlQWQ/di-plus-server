package com.diluxue.diplus.boot.module.business.material.development.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.time.LocalDate;
import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 面料开发单导出列。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "materialDevelopment", purpose = FieldResource.Purpose.EXPORT)
public class DevelopmentExcelVO {
    /** 开发面料。 */
    @ExcelProperty("开发面料")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;
    /** 开单日期。 */
    @ExcelProperty("开单日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "fillDate")
    private LocalDate fillDate;
    /** 材质成分。 */
    @ExcelProperty("材质成分")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "composition")
    private String composition;
    /** 规格。 */
    @ExcelProperty("规格")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "spec")
    private String spec;
    /** 纱支。 */
    @ExcelProperty("纱支")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "yarnCount")
    private String yarnCount;
    /** 密度。 */
    @ExcelProperty("密度")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "density")
    private String density;
    /** 克重说明。 */
    @ExcelProperty("克重说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "weight")
    private String weight;
    /** 工艺要求。 */
    @ExcelProperty("工艺要求")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "technique")
    private String technique;
    /** 开发需求。 */
    @ExcelProperty("开发需求")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "demand")
    private String demand;
    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;
    /** 开发单号。 */
    @ExcelProperty("开发单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
    private String number;
    /** 状态。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private String status;
    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private LocalDateTime createTime;
    /** 更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private LocalDateTime updateTime;
    /** 面料编码。 */
    @ExcelProperty("面料编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    private String materialCode;
    /** 面料名称。 */
    @ExcelProperty("面料名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    private String materialName;
    /** 创建人。 */
    @ExcelProperty("创建人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 更新人。 */
    @ExcelProperty("更新人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
}
