package com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import lombok.Data;

/**
 * 套装部位档案受控 Excel 导出模型。
 *
 * <p>全部列均映射至 {@code productSuitPart} 字段权限目录，由 {@code ExcelUtil} 在开流前同步裁剪无查看权列。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = ProductArchiveEnums.RESOURCE_SUIT_PART, purpose = FieldResource.Purpose.EXPORT)
public class ProductSuitPartExcelVO {

    /** 套装部位编码。 */
    @ExcelProperty(value = "编码", index = 0)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String code;

    /** 套装部位名称。 */
    @ExcelProperty(value = "名称", index = 1)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String name;

    /** 英文名称。 */
    @ExcelProperty(value = "英文名称", index = 2)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameEn;

    /** 繁体名称。 */
    @ExcelProperty(value = "繁体名称", index = 3)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameTw;

    /** 越南名称。 */
    @ExcelProperty(value = "越南名称", index = 4)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameVi;

    /** 日本名称。 */
    @ExcelProperty(value = "日本名称", index = 5)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameJa;

    /** 备注。 */
    @ExcelProperty(value = "备注", index = 6)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;

    /** 创建人姓名。 */
    @ExcelProperty(value = "创建人", index = 7)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间文本。 */
    @ExcelProperty(value = "创建时间", index = 8)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String createTime;

    /** 更新人姓名。 */
    @ExcelProperty(value = "更新人", index = 9)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间文本。 */
    @ExcelProperty(value = "更新时间", index = 10)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String updateTime;
}
