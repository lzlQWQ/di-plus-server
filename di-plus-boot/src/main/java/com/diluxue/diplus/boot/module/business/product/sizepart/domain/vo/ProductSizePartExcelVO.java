package com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import lombok.Data;

/**
 * 尺寸部位档案受控 Excel 固定列导出模型（不含测量图原文件；动态尺码列由业务层鉴权后交 {@code ExcelUtil} 拼接）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = ProductArchiveEnums.RESOURCE_SIZE_PART, purpose = FieldResource.Purpose.EXPORT)
public class ProductSizePartExcelVO {

    /** 所属分类名称（跨资源沿用 {@code productSizePartCategory.name} 查看权）。 */
    @ExcelProperty(value = "所属分类", index = 0)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, value = "name")
    private String categoryName;

    /** 尺寸部位编码。 */
    @ExcelProperty(value = "编码", index = 1)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String code;

    /** 尺寸部位名称。 */
    @ExcelProperty(value = "名称", index = 2)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String name;

    /** 单位。 */
    @ExcelProperty(value = "单位", index = 3)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String unit;

    /** 测量方法。 */
    @ExcelProperty(value = "测量方法", index = 4)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String measureMethod;

    /** 正误差文本。 */
    @ExcelProperty(value = "正误差", index = 5)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String positiveError;

    /** 负误差文本。 */
    @ExcelProperty(value = "负误差", index = 6)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String negativeError;

    /** 误差文本。 */
    @ExcelProperty(value = "误差文本", index = 7)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String errorText;

    /** 允许公差。 */
    @ExcelProperty(value = "允许公差", index = 8)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String permissibleTolerance;

    /** 前跳规则文本。 */
    @ExcelProperty(value = "前跳规则", index = 9)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String preSkipRule;

    /** 后跳规则文本。 */
    @ExcelProperty(value = "后跳规则", index = 10)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nextSkipRule;

    /** 位置备注。 */
    @ExcelProperty(value = "位置备注", index = 11)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String locationRemark;

    /** 启用状态中文文本。 */
    @ExcelProperty(value = "启用状态", index = 12)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String status;

    /** 排序号文本。 */
    @ExcelProperty(value = "排序号", index = 13)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sortOrder;

    /** 创建人姓名。 */
    @ExcelProperty(value = "创建人", index = 14)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间文本。 */
    @ExcelProperty(value = "创建时间", index = 15)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String createTime;

    /** 更新人姓名。 */
    @ExcelProperty(value = "更新人", index = 16)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间文本。 */
    @ExcelProperty(value = "更新时间", index = 17)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String updateTime;
}
