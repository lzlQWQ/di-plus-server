package com.diluxue.diplus.boot.module.business.material.gallery.category.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import java.util.List;
import lombok.Data;

/**
 * 材质分类授权导出，关联值只导出名称。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "materialGalleryCategory", purpose = FieldResource.Purpose.EXPORT)
public class MaterialGalleryCategoryExcelVO {
    /** 上级分类的真实主键。 */
    @ExcelProperty("上级分类")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentId")
    private String parentLabel;

    /** 分类编码。 */
    @ExcelProperty("分类编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private String code;

    /** 分类名称。 */
    @ExcelProperty("分类名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 排序。 */
    @ExcelProperty("排序")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sortOrder")
    private Integer sortOrder;

    /** 仅输出图片是否已登记，不导出文件地址。 */
    @ExcelProperty("图片")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "picture")
    private String picture;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;

    /** 上传人。 */
    @ExcelProperty("上传人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "uploader")
    private String uploader;

    /** 上传时间。 */
    @ExcelProperty("上传时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "uploadedAt")
    private String uploadedAt;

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
    public record Sheet(List<MaterialGalleryCategoryExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}
}
