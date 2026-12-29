package com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import java.util.List;
import lombok.Data;

/**
 * 码制翻译授权导出，关联值只导出名称。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "productSizeTranslate", purpose = FieldResource.Purpose.EXPORT)
public class ProductSizeTranslateExcelVO {
    /** 尺码编码。 */
    @ExcelProperty("尺码编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sizeCode")
    private String sizeCode;

    /** 译文。 */
    @ExcelProperty("译文")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "translation")
    private String translation;

    /** 保留数字。 */
    @ExcelProperty("保留数字")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "addNumber")
    private String addNumber;

    /** 加服饰备注。 */
    @ExcelProperty("加服饰备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "addClothingNotes")
    private String addClothingNotes;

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
    public record Sheet(List<ProductSizeTranslateExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}
}
