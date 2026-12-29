package com.diluxue.diplus.boot.module.business.product.priceratio.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import java.util.List;
import lombok.Data;

/**
 * 价格系数授权导出，关联值只导出名称。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "productPriceRatio", purpose = FieldResource.Purpose.EXPORT)
public class ProductPriceRatioExcelVO {
    /** 系数编码。 */
    @ExcelProperty("系数编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private String code;

    /** 环节。 */
    @ExcelProperty("环节")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "link")
    private String link;

    /** 通知类型。 */
    @ExcelProperty("通知类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "noticeType")
    private String noticeType;

    /** 订单类型。 */
    @ExcelProperty("订单类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderType")
    private String orderType;

    /** 派工类型。 */
    @ExcelProperty("派工类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "dispatchType")
    private String dispatchType;

    /** 适用车间仓库。 */
    @ExcelProperty("适用车间仓库")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseId")
    private String warehouseName;

    /** 款号分类。 */
    @ExcelProperty("款号分类")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    private String categoryName;

    /** 价格系数。 */
    @ExcelProperty("价格系数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "multiple")
    private String multiple;

    /** 数量下限（不含）。 */
    @ExcelProperty("数量下限（不含）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "minQty")
    private String minQty;

    /** 数量上限（含）。 */
    @ExcelProperty("数量上限（含）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "maxQty")
    private String maxQty;

    /** 生效日期。 */
    @ExcelProperty("生效日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "effectiveDate")
    private String effectiveDate;

    /** 特殊类型。 */
    @ExcelProperty("特殊类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "specialType")
    private String specialType;

    /** 状态。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "state")
    private String state;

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
    public record Sheet(List<ProductPriceRatioExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}
}
