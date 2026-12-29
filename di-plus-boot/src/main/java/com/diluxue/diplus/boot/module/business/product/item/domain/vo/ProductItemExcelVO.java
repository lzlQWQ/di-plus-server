package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import lombok.Data;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/** 一行一款，所有单元格使用文本避免精度损失。 */
@Data
@FieldResource(value = "productItem", purpose = FieldResource.Purpose.EXPORT)
public class ProductItemExcelVO {
    @ExcelProperty("编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private String code;
    @ExcelProperty("名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;
    @ExcelProperty("英文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameEn")
    private String nameEn;
    @ExcelProperty("繁体中文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameTw")
    private String nameTw;
    @ExcelProperty("越南语名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameVi")
    private String nameVi;
    @ExcelProperty("日文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameJa")
    private String nameJa;
    @ExcelProperty("套装标记")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "setFlag")
    private String setFlag;
    @ExcelProperty("品牌分规格标记")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "splitBrandFlag")
    private String splitBrandFlag;
    @ExcelProperty("款号分类ID")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    private String categoryId;
    @ExcelProperty("风格ID")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "styleId")
    private String styleId;
    @ExcelProperty("设计款号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "designNo")
    private String designNo;
    @ExcelProperty("设计师")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "designer")
    private String designer;
    @ExcelProperty("设计说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "designDescription")
    private String designDescription;
    @ExcelProperty("计量单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "unitId")
    private String unitId;
    @ExcelProperty("产品年份")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productYear")
    private String productYear;
    @ExcelProperty("季节")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "seasonId")
    private String seasonId;
    @ExcelProperty("系列")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "seriesId")
    private String seriesId;
    @ExcelProperty("波段")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "waveId")
    private String waveId;
    @ExcelProperty("适用性别")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "genderId")
    private String genderId;
    @ExcelProperty("主题")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "theme")
    private String theme;
    @ExcelProperty("样衣阶段")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sampleStageId")
    private String sampleStageId;
    @ExcelProperty("尺码组ID")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sizeGroupId")
    private String sizeGroupId;
    @ExcelProperty("生产类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionType")
    private String productionType;
    @ExcelProperty("工艺师")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "technologistId")
    private String technologistId;
    @ExcelProperty("排版师")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "markerMakerId")
    private String markerMakerId;
    @ExcelProperty("打版师")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "patternMakerId")
    private String patternMakerId;
    @ExcelProperty("绘图师")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "draftsmanId")
    private String draftsmanId;
    @ExcelProperty("生产工时（分钟/计量单位）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionMinutes")
    private String productionMinutes;
    @ExcelProperty("面料系列")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "fabricSeriesId")
    private String fabricSeriesId;
    @ExcelProperty("成分说明 1")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "composition1")
    private String composition1;
    @ExcelProperty("成分说明 2")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "composition2")
    private String composition2;
    @ExcelProperty("成分说明 3")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "composition3")
    private String composition3;
    @ExcelProperty("洗涤说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "washing")
    private String washing;
    @ExcelProperty("执行标准")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "executionStandard")
    private String executionStandard;
    @ExcelProperty("安全类别")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "safetyCategory")
    private String safetyCategory;
    @ExcelProperty("款号说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "description")
    private String description;
    @ExcelProperty("参考链接")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "referenceUrl")
    private String referenceUrl;
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;
    @ExcelProperty("吊牌价（元）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "tagPrice")
    private String tagPrice;
    @ExcelProperty("出货价（元）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "outPrice")
    private String outPrice;
    @ExcelProperty("成本价（元）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "costPrice")
    private String costPrice;
    @ExcelProperty("指定加工单价（元）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "processingPrice")
    private String processingPrice;
    @ExcelProperty("开发核价（元，手填）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "developmentPrice")
    private String developmentPrice;
    @ExcelProperty("大货核价（元，手填）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bulkPrice")
    private String bulkPrice;
    @ExcelProperty("款号品牌明细")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "brands")
    private String brands;
    @ExcelProperty("款色明细")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "colors")
    private String colors;
    @ExcelProperty("款码明细")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sizes")
    private String sizes;
    @ExcelProperty("款号图片明细")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "images")
    private String images;
    @ExcelProperty("套装组成明细")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parts")
    private String parts;
    @ExcelProperty("面辅料用量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materials")
    private String materials;
    @ExcelProperty("尺寸表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "measurements")
    private String measurements;
    @ExcelProperty("工艺说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "crafts")
    private String crafts;
    @ExcelProperty("二次工艺")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "operations")
    private String operations;
    @ExcelProperty("技术附件")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachments")
    private String attachments;
    @ExcelProperty("指定加工厂")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factories")
    private String factories;
    @ExcelProperty("款号体积")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "volume")
    private String volume;
}
