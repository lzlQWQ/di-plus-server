package com.diluxue.diplus.boot.module.business.basic.country.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 国家地区档案导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicCountry", purpose = FieldResource.Purpose.EXPORT)
public class BasicCountryExcelVO {

    @ExcelProperty("国家地区名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    @ExcelProperty("简称（短码）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "shortCode")
    private String shortCode;

    @ExcelProperty("英文名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "enName")
    private String enName;

    @ExcelProperty("上级地区")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentId")
    private String parentName;

    @ExcelProperty("排序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sortOrder")
    private Integer sortOrder;

    @ExcelProperty("产地证名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "gspFormName")
    private String gspFormName;

    @ExcelProperty("产地证号码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "gspFormNo")
    private String gspFormNo;

    @ExcelProperty("分类标识")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryIdentification")
    private String categoryIdentification;

    @ExcelProperty("吊牌类别")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "tagCategory")
    private String tagCategory;

    @ExcelProperty("主唛")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "mainLabel")
    private String mainLabel;

    @ExcelProperty("洗水唛")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "washedLabel")
    private String washedLabel;

    @ExcelProperty("尺码唛")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sizeLabel")
    private String sizeLabel;

    @ExcelProperty("吊牌")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "listingLabel")
    private String listingLabel;

    @ExcelProperty("英文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameEn")
    private String nameEn;

    @ExcelProperty("繁体中文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameTw")
    private String nameTw;

    @ExcelProperty("日文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameJa")
    private String nameJa;

    @ExcelProperty("越南语名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameVi")
    private String nameVi;

    /** 只展示可读的创建人姓名。 */
    @ExcelProperty("创建人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间按业务日期时间显示到秒。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private String createTime;

    /** 只展示可读的更新人姓名。 */
    @ExcelProperty("更新人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 未更新记录允许更新时刻为空。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private String updateTime;
}
