package com.diluxue.diplus.boot.module.business.basic.currency.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 币种档案导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicCurrency", purpose = FieldResource.Purpose.EXPORT)
public class BasicCurrencyExcelVO {

    @ExcelProperty("币种编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private String code;

    @ExcelProperty("币种名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    @ExcelProperty("符号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "symbol")
    private String symbol;

    @ExcelProperty("本位币")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "baseFlag")
    private String baseFlag;

    @ExcelProperty("汇率")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "exchangeRate")
    private String exchangeRate;

    @ExcelProperty("汇率类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "exchangeRateType")
    private String exchangeRateType;

    @ExcelProperty("买入汇率")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "inExchangeRate")
    private String inExchangeRate;

    @ExcelProperty("卖出汇率")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "outExchangeRate")
    private String outExchangeRate;

    @ExcelProperty("生效日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "beginDate")
    private String beginDate;

    @ExcelProperty("截止日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "endDate")
    private String endDate;

    @ExcelProperty("默认币种")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "defaultFlag")
    private String defaultFlag;

    @ExcelProperty("汇率所属本位币")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "standardId")
    private String standardName;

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
