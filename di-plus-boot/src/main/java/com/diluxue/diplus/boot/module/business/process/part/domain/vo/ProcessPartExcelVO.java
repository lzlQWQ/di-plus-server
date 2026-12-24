package com.diluxue.diplus.boot.module.business.process.part.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import lombok.Data;

/**
 * 部位档案按树形展平全量筛选受控导出模型。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_PART, purpose = FieldResource.Purpose.EXPORT)
public class ProcessPartExcelVO {

    /** 部位类型中文描述。 */
    @ExcelProperty(value = "部位类型", index = 0)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String partType;

    /** 上级部位名称。 */
    @ExcelProperty(value = "上级部位", index = 1)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentId")
    private String parentName;

    /** 部位编码。 */
    @ExcelProperty(value = "部位编码", index = 2)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String code;

    /** 编码简称。 */
    @ExcelProperty(value = "编码简称", index = 3)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String shortCode;

    /** 部位名称。 */
    @ExcelProperty(value = "部位名称", index = 4)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String name;

    /** 英文名称。 */
    @ExcelProperty(value = "英文名称", index = 5)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameEn;

    /** 繁体名称。 */
    @ExcelProperty(value = "繁体名称", index = 6)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameTw;

    /** 越南名称。 */
    @ExcelProperty(value = "越南名称", index = 7)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameVi;

    /** 日本名称。 */
    @ExcelProperty(value = "日本名称", index = 8)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameJa;

    /** 默认工序名称。 */
    @ExcelProperty(value = "默认工序", index = 9)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_OPERATION, value = "name")
    private String defaultOperationName;

    /** 是否辅料 BOM 默认部位。 */
    @ExcelProperty(value = "是否辅料BOM默认部位", index = 10)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isAccessoryBomPart;

    /** 部位标识。 */
    @ExcelProperty(value = "部位标识", index = 11)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String partIdentification;

    /** 排序号。 */
    @ExcelProperty(value = "排序号", index = 12)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sortOrder;

    /** 启停状态。 */
    @ExcelProperty(value = "启停状态", index = 13)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String status;

    /** 备注。 */
    @ExcelProperty(value = "备注", index = 14)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;

    /** 创建人姓名。 */
    @ExcelProperty(value = "创建人", index = 15)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间。 */
    @ExcelProperty(value = "创建时间", index = 16)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String createTime;

    /** 更新人姓名。 */
    @ExcelProperty(value = "更新人", index = 17)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间。 */
    @ExcelProperty(value = "更新时间", index = 18)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String updateTime;
}
