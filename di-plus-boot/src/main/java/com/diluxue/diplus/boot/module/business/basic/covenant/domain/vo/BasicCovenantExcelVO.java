package com.diluxue.diplus.boot.module.business.basic.covenant.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 合同条款档案导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicCovenant", purpose = FieldResource.Purpose.EXPORT)
public class BasicCovenantExcelVO {

    /** 条款名称。 */
    @ExcelProperty("条款名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 适用单据。 */
    @ExcelProperty("适用单据")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "covenantType")
    private String covenantType;

    /** 付款方式。 */
    @ExcelProperty("付款方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "payType")
    private String payType;

    /** 默认条款。 */
    @ExcelProperty("默认条款")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "defaultFlag")
    private String defaultFlag;

    /** 条款正文。 */
    @ExcelProperty("条款正文")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "covenant")
    private String covenant;

    /** 繁体正文。 */
    @ExcelProperty("繁体正文")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "covenantTw")
    private String covenantTw;

    /** 英文正文。 */
    @ExcelProperty("英文正文")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "covenantEn")
    private String covenantEn;

    /** 停用状态。 */
    @ExcelProperty("停用状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private String disabledFlag;

}
