package com.diluxue.diplus.boot.module.business.notice.domain.vo;

import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import java.util.List;
import java.util.Map;

/**
 * 领料通知工作簿。导入列、自动纠错和导出标题共用同一名称。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public record NoticeExcelVO(List<Map<String, String>> rows, List<DynamicColumn> columns) {
    /** 在线纠错仅展示登录人可新增的列。 */
    public record Column(String field, String title) {}

    /** 按业务字段取标签，关联字段不得直接输出内部标识。 */
    public static final Map<String, String> TITLES = Map.ofEntries(
            Map.entry("groupKey", "分组号"), Map.entry("number", "通知单号"), Map.entry("status", "状态"),
            Map.entry("date", "开单日期"), Map.entry("sourceType", "来源类型"), Map.entry("sourceId", "来源单号"),
            Map.entry("mpsId", "制单编号"), Map.entry("warehouseId", "发料仓"), Map.entry("dueDate", "需料日期"),
            Map.entry("remark", "单头备注"), Map.entry("extensions", "单头动态字段"), Map.entry("totalQuantity", "合计数量"),
            Map.entry("createByName", "创建人"), Map.entry("updateByName", "更新人"),
            Map.entry("createTime", "创建时间"), Map.entry("updateTime", "更新时间"), Map.entry("demand", "来源行"),
            Map.entry("materialId", "物料"), Map.entry("spec", "规格"), Map.entry("color", "颜色"), Map.entry("unit", "单位"),
            Map.entry("quantity", "通知数量"), Map.entry("remaining", "来源可用量"), Map.entry("lineRemark", "明细备注"),
            Map.entry("rowExtensions", "明细动态字段"), Map.entry("lotId", "配库批次"),
            Map.entry("allocatedQuantity", "配库数量"), Map.entry("targetId", "领料单号"));
}
