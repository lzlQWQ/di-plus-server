package com.diluxue.diplus.boot.module.business.material.control.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums;
import lombok.Data;

/**
 * 物料超数控制受控 Excel 全量导出模型。
 *
 * <p>所有枚举与时间均在服务端转为中文可读文本；按 {@code materialControl} 与来源档案字段查看权同步裁剪列，
 * 具体物料编码/名称在服务层额外按 201/202 数据范围与面辅料查看权置空防泄密。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL, purpose = FieldResource.Purpose.EXPORT)
public class MaterialOverageControlExcelVO {

    /** 控制主体中文名称。 */
    @ExcelProperty(value = "控制主体", index = 0)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String billType;

    /** 供应商编码（复用 {@code partnerSupplier.code} 查看权）。 */
    @ExcelProperty(value = "供应商编码", index = 1)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "partnerSupplier", value = "code")
    private String providerCode;

    /** 供应商名称（复用 {@code partnerSupplier.name} 查看权）。 */
    @ExcelProperty(value = "供应商名称", index = 2)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "partnerSupplier", value = "name")
    private String providerName;

    /** 物料维度中文名称。 */
    @ExcelProperty(value = "物料维度", index = 3)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String mateType;

    /** 物料编码（沿用 {@code materialId} 查看权并经服务层 201/202 范围裁剪）。 */
    @ExcelProperty(value = "物料编码", index = 4)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    private String materialCode;

    /** 物料名称（沿用 {@code materialId} 查看权并经服务层 201/202 范围裁剪）。 */
    @ExcelProperty(value = "物料名称", index = 5)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    private String materialName;

    /** 物料分类编码（复用 {@code materialCategory.code} 查看权）。 */
    @ExcelProperty(value = "物料分类编码", index = 6)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "materialCategory", value = "code")
    private String categoryCode;

    /** 物料分类名称（复用 {@code materialCategory.name} 查看权）。 */
    @ExcelProperty(value = "物料分类名称", index = 7)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "materialCategory", value = "name")
    private String categoryName;

    /** 单据类别中文名称。 */
    @ExcelProperty(value = "单据类别", index = 8)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String dataType;

    /** 超数类型中文名称。 */
    @ExcelProperty(value = "超数类型", index = 9)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String superNumberType;

    /** 序号文本。 */
    @ExcelProperty(value = "序号", index = 10)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sortOrder;

    /** 最小数量（不包含）文本。 */
    @ExcelProperty(value = "最小数量(不包含)", index = 11)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String minQty;

    /** 最大数量（包含）文本。 */
    @ExcelProperty(value = "最大数量(包含)", index = 12)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String maxQty;

    /** 控制方式中文名称。 */
    @ExcelProperty(value = "控制方式", index = 13)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String controlType;

    /** 超数率（%）文本。 */
    @ExcelProperty(value = "超数率(%)", index = 14)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String overRate;

    /** 超数值文本。 */
    @ExcelProperty(value = "超数值", index = 15)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String overQty;

    /** 超数上限文本。 */
    @ExcelProperty(value = "超数上限", index = 16)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String overLimit;

    /** 备注。 */
    @ExcelProperty(value = "备注", index = 17)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;

    /** 审核状态中文名称。 */
    @ExcelProperty(value = "审核状态", index = 18)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String checkState;

    /** 审核人姓名（沿用 {@code checkBy} 查看权）。 */
    @ExcelProperty(value = "审核人", index = 19)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "checkBy")
    private String checkByName;

    /** 审核时间文本。 */
    @ExcelProperty(value = "审核时间", index = 20)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String checkTime;

    /** 创建人姓名（沿用 {@code createBy} 查看权）。 */
    @ExcelProperty(value = "创建人", index = 21)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间文本。 */
    @ExcelProperty(value = "创建时间", index = 22)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String createTime;

    /** 更新人姓名（沿用 {@code updateBy} 查看权）。 */
    @ExcelProperty(value = "更新人", index = 23)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间文本。 */
    @ExcelProperty(value = "更新时间", index = 24)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String updateTime;
}
