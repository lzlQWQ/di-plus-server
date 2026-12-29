package com.diluxue.diplus.boot.module.business.quality.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 按方案字段权限导出，来源与审计人员仅输出姓名。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "qualityPlan", purpose = FieldResource.Purpose.EXPORT)
public class QualityPlanExcelVO {
    /** 方案名称。 */
    @ExcelProperty("方案名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;
    /** 适用类型。 */
    @ExcelProperty("适用类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "kind")
    private String kind;
    /** 生效日。 */
    @ExcelProperty("生效日")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "effectiveDate")
    private LocalDate effectiveDate;
    /** 适用客户。 */
    @ExcelProperty("适用客户")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "customerId")
    private String customerName;
    /** 适用品牌。 */
    @ExcelProperty("适用品牌")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "brandId")
    private String brandName;
    /** 款号分类。 */
    @ExcelProperty("款号分类")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    private String categoryName;
    /** 物料分类。 */
    @ExcelProperty("物料分类")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialCategoryId")
    private String materialCategoryName;
    /** 起始数量。 */
    @ExcelProperty("起始数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "minQty")
    private BigDecimal minQty;
    /** 截止数量。 */
    @ExcelProperty("截止数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "maxQty")
    private BigDecimal maxQty;
    /** 建议检验方式。 */
    @ExcelProperty("建议检验方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "inspectionMethod")
    private String inspectionMethod;
    /** 抽检率（%）。 */
    @ExcelProperty("抽检率（%）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "inspectionRate")
    private BigDecimal inspectionRate;
    /** 定额抽检数。 */
    @ExcelProperty("定额抽检数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "fixedQty")
    private BigDecimal fixedQty;
    /** 疵点标准。 */
    @ExcelProperty("疵点标准")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "flawStandard")
    private String flawStandard;
    /** 排序号。 */
    @ExcelProperty("排序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sortOrder")
    private Integer sortOrder;
    /** 检验要求。 */
    @ExcelProperty("检验要求")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "requirement")
    private String requirement;
    /** 色差容限。 */
    @ExcelProperty("色差容限")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "tolerance")
    private BigDecimal tolerance;
    /** 抽样水平。 */
    @ExcelProperty("抽样水平")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "samplingLevel")
    private String samplingLevel;
    /** 接收质量限。 */
    @ExcelProperty("接收质量限")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "qualityLevel")
    private String qualityLevel;
    /** 批量起点。 */
    @ExcelProperty("批量起点")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "firstQty")
    private Integer firstQty;
    /** 批量终点。 */
    @ExcelProperty("批量终点")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lastQty")
    private Integer lastQty;
    /** 应抽数量。 */
    @ExcelProperty("应抽数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sampleQty")
    private Integer sampleQty;
    /** 接收上限。 */
    @ExcelProperty("接收上限")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "acceptLimit")
    private Integer acceptLimit;
    /** 拒收下限。 */
    @ExcelProperty("拒收下限")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "rejectLimit")
    private Integer rejectLimit;
    /** 发布状态。 */
    @ExcelProperty("发布状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "published")
    private String published;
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
