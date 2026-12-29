package com.diluxue.diplus.boot.module.business.aps.period.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import lombok.Data;

/**
 * 排产档案生产周期当前主档节点明细受控导出模型。
 *
 * <p>各列逐一映射至 {@code apsPeriodRow} 及跨资源来源字段权限（{@code apsWorkflowRow} / {@code apsNode}），
 * 由 {@code ExcelUtil} 在开流前同步裁剪无查看权列，导出值基于完整流程结构计算结果输出，不含提前期列。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = ApsPeriodEntity.RESOURCE_ROW, purpose = FieldResource.Purpose.EXPORT)
public class ApsPeriodExcelVO {

    /** 序号（跨资源映射 {@code apsWorkflowRow.sortOrder}）。 */
    @ExcelProperty(value = "序号", index = 0)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "sortOrder")
    private String sortOrder;

    /** 生产节点名称（跨资源映射 {@code apsNode.name}）。 */
    @ExcelProperty(value = "生产节点", index = 1)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsNodeEntity.RESOURCE, value = "name")
    private String nodeName;

    /** 生产节点类型中文描述（跨资源映射 {@code apsNode.nodeType}）。 */
    @ExcelProperty(value = "节点类型", index = 2)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsNodeEntity.RESOURCE, value = "nodeType")
    private String nodeType;

    /** 排产类型中文描述（跨资源映射 {@code apsWorkflowRow.scheduleType}）。 */
    @ExcelProperty(value = "排产类型", index = 3)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "scheduleType")
    private String scheduleType;

    /** 前置节点名称（跨资源映射 {@code apsWorkflowRow.previousRowId}）。 */
    @ExcelProperty(value = "前置节点", index = 4)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "previousRowId")
    private String previousNodeName;

    /** 后续节点名称（跨资源映射 {@code apsWorkflowRow.nextRowId}）。 */
    @ExcelProperty(value = "后续节点", index = 5)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE_ROW, value = "nextRowId")
    private String nextNodeName;

    /** 准备周期（天）。 */
    @ExcelProperty(value = "准备周期(天)", index = 6)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String readyDays;

    /** 生产周期（天）。 */
    @ExcelProperty(value = "生产周期(天)", index = 7)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String productionDays;

    /** 子流程汇总周期（天，只读计算结果）。 */
    @ExcelProperty(value = "汇总周期(天)", index = 8)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String summaryDays;

    /** 预警周期（天）。 */
    @ExcelProperty(value = "预警周期(天)", index = 9)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String warningDays;

    /** 目标产能（保留高精度去尾零或原十进制文本）。 */
    @ExcelProperty(value = "目标产能", index = 10)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String targetCapacity;

    /** 子流程串并行中文描述（仅类型 7 父行展示）。 */
    @ExcelProperty(value = "串并行", index = 11)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String parallelFlag;

    /** 与主排产节点相差天数（只读计算结果，正数带 + 号）。 */
    @ExcelProperty(value = "与主节点相差天数", index = 12)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String diffDays;
}
