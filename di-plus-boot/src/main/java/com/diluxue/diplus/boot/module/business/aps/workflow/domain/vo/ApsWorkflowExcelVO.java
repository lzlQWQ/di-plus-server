package com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import lombok.Data;

/**
 * 排产档案生产流程当前主档节点列表受控导出模型。
 *
 * <p>各列映射至 {@code apsWorkflowRow}（节点类型跨资源映射 {@code apsNode.nodeType}），
 * 由 {@code ExcelUtil} 在开流前同步裁剪无查看权列，服务层同时前置核验 {@code apsWorkflow.rows} 父组查看权
 * 与各关联档案的查询权和字段查看权。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = ApsWorkflowEntity.RESOURCE_ROW, purpose = FieldResource.Purpose.EXPORT)
public class ApsWorkflowExcelVO {

    /** 序号。 */
    @ExcelProperty(value = "序号", index = 0)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sortOrder;

    /** 生产节点名称。 */
    @ExcelProperty(value = "生产节点", index = 1)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nodeId")
    private String nodeName;

    /** 生产节点类型中文描述（跨资源映射 {@code apsNode.nodeType}）。 */
    @ExcelProperty(value = "节点类型", index = 2)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsNodeEntity.RESOURCE, value = "nodeType")
    private String nodeType;

    /** 排产类型中文描述。 */
    @ExcelProperty(value = "排产类型", index = 3)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String scheduleType;

    /** 前置节点名称。 */
    @ExcelProperty(value = "前置节点", index = 4)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "previousRowId")
    private String previousNodeName;

    /** 后续节点名称。 */
    @ExcelProperty(value = "后续节点", index = 5)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nextRowId")
    private String nextNodeName;

    /** 前置控制节点名称。 */
    @ExcelProperty(value = "前置控制节点", index = 6)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "controlRowId")
    private String controlNodeName;

    /** 工序组名称拼接文本。 */
    @ExcelProperty(value = "工序组", index = 7)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "processGroupIds")
    private String processGroupNames;

    /** 生产单位（指定部门）名称拼接文本。 */
    @ExcelProperty(value = "生产单位", index = 8)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "departmentIds")
    private String departmentNames;

    /** 最末节点中文描述（是/否）。 */
    @ExcelProperty(value = "最末节点", index = 9)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String endFlag;
}
