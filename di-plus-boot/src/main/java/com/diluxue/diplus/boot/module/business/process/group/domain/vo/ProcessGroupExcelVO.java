package com.diluxue.diplus.boot.module.business.process.group.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import lombok.Data;

/**
 * 工序组档案全量筛选受控导出模型。
 *
 * <p>全部导出列映射至 {@code processGroup} 字段权限目录，由 {@code ExcelUtil} 在开流前同步裁剪无查看权列。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_GROUP, purpose = FieldResource.Purpose.EXPORT)
public class ProcessGroupExcelVO {

    /** 工序组编码。 */
    @ExcelProperty(value = "工序组编码", index = 0)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String code;

    /** 工序组名称。 */
    @ExcelProperty(value = "工序组名称", index = 1)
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

    /** 工序组类型中文描述。 */
    @ExcelProperty(value = "类型", index = 6)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String type;

    /** 排序号。 */
    @ExcelProperty(value = "排序号", index = 7)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sortOrder;

    /** 是否吊挂中文描述。 */
    @ExcelProperty(value = "是否吊挂", index = 8)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isHanging;

    /** 默认工序组默认工序中文描述。 */
    @ExcelProperty(value = "默认工序组默认工序", index = 9)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isDefaultGroupDefaultOp;

    /** 物流点中文描述。 */
    @ExcelProperty(value = "物流点", index = 10)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String logisticsPoint;

    /** 是否产量计划车缝价中文描述。 */
    @ExcelProperty(value = "是否产量计划车缝价", index = 11)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isSewingPrice;

    /** 备注。 */
    @ExcelProperty(value = "备注", index = 12)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;

    /** 创建人姓名。 */
    @ExcelProperty(value = "创建人", index = 13)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间文本。 */
    @ExcelProperty(value = "创建时间", index = 14)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String createTime;

    /** 更新人姓名。 */
    @ExcelProperty(value = "更新人", index = 15)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间文本。 */
    @ExcelProperty(value = "更新时间", index = 16)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String updateTime;
}
