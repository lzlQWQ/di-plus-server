package com.diluxue.diplus.boot.module.business.process.outsource.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import lombok.Data;

/**
 * 外发工序受控全量导出模型。
 *
 * <p>全部单元格内容均由服务端转换为可读中文或标准数值文本，导出开流前由
 * {@code ExcelUtil} 依据当前账号对 {@code processOutsource} 及关联资源的字段查看权裁剪表头与列数据。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, purpose = FieldResource.Purpose.EXPORT)
public class ProcessOutsourceExcelVO {

    /** 加工类型中文描述。 */
    @ExcelProperty("加工类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String outsourceType;

    /** 外发工序编码。 */
    @ExcelProperty("编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String code;

    /** 外发工序名称。 */
    @ExcelProperty("名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String name;

    /** 加工厂分类名称。 */
    @ExcelProperty("加工厂分类")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factoryTypeId")
    private String factoryTypeName;

    /** 交接点中文描述。 */
    @ExcelProperty("交接点")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sendType;

    /** 工价文本。 */
    @ExcelProperty("工价")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String price;

    /** 业务类型中文描述。 */
    @ExcelProperty("业务类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String businessType;

    /** 特殊工艺类型中文描述。 */
    @ExcelProperty("特殊工艺类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String specialProcessType;

    /** 关联工序组名称拼接文本。 */
    @ExcelProperty("关联工序组")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "groupIds")
    private String groupNames;

    /** 关联工序名称拼接文本。 */
    @ExcelProperty("关联工序")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "operationIds")
    private String operationNames;

    /** 启停状态中文描述（启用 / 停用）。 */
    @ExcelProperty("启停状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String status;

    /** 是否外厂裁剪中文描述（是 / 否）。 */
    @ExcelProperty("是否外厂裁剪")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isOutsourceCut;

    /** 是否整件缝制中文描述（是 / 否）。 */
    @ExcelProperty("是否整件缝制")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isWholeSew;

    /** 是否整件外发中文描述（是 / 否）。 */
    @ExcelProperty("是否整件外发")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isWholeOutsource;

    /** 按二次发卡回收中文描述（是 / 否）。 */
    @ExcelProperty("按二次发卡回收")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String backBySecondCard;

    /** 是否外协入库中文描述（是 / 否）。 */
    @ExcelProperty("是否外协入库")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isOutsourcingIn;

    /** 是否扫码入库时过滤中文描述（是 / 否）。 */
    @ExcelProperty("是否扫码入库时过滤")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isScanInFilter;

    /** 默认报价单中文描述（是 / 否）。 */
    @ExcelProperty("默认报价单")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String defaultQuote;

    /** 默认款号报价单中文描述（是 / 否）。 */
    @ExcelProperty("默认款号报价单")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String defaultItemQuote;

    /** 默认订单报价单中文描述（是 / 否）。 */
    @ExcelProperty("默认订单报价单")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String defaultOrderQuote;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;

    /** 创建人姓名。 */
    @ExcelProperty("创建人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间文本。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String createTime;

    /** 更新人姓名。 */
    @ExcelProperty("更新人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间文本。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String updateTime;
}
