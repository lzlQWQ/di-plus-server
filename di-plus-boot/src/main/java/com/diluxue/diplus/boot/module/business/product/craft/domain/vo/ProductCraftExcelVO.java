package com.diluxue.diplus.boot.module.business.product.craft.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import lombok.Data;

/**
 * 工艺说明受控 Excel 导出模型（不含二进制图片与附件原文件）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = ProductArchiveEnums.RESOURCE_CRAFT, purpose = FieldResource.Purpose.EXPORT)
public class ProductCraftExcelVO {

    /** 所属分类名称（跨资源沿用 {@code productCraftCategory.name} 查看权）。 */
    @ExcelProperty(value = "所属分类", index = 0)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProductArchiveEnums.RESOURCE_CRAFT_CATEGORY, value = "name")
    private String categoryName;

    /** 工艺说明编码。 */
    @ExcelProperty(value = "编码", index = 1)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String code;

    /** 工艺说明名称。 */
    @ExcelProperty(value = "名称", index = 2)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String name;

    /** 工艺描述。 */
    @ExcelProperty(value = "工艺描述", index = 3)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String description;

    /** 备注。 */
    @ExcelProperty(value = "备注", index = 4)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;

    /** 创建人姓名。 */
    @ExcelProperty(value = "创建人", index = 5)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间文本。 */
    @ExcelProperty(value = "创建时间", index = 6)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String createTime;

    /** 更新人姓名。 */
    @ExcelProperty(value = "更新人", index = 7)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间文本。 */
    @ExcelProperty(value = "更新时间", index = 8)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String updateTime;
}
