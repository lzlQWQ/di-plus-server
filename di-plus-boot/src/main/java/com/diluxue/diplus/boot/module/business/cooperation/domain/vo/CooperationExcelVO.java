package com.diluxue.diplus.boot.module.business.cooperation.domain.vo;

import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import java.util.List;
import java.util.Map;

/**
 * 由当前单据权限生成的最终工作表。行只保留已经转换为单元格文字的授权值。
 * @author Codex
 * @since 2026/12/28
 */
public record CooperationExcelVO(List<Map<String, String>> rows, List<DynamicColumn> columns) {
    /** 导入纠错列来自生成模板时的同一份有序声明。 */
    public record Column(String field, String title) {}

    /** 导入和导出的中文列名，键与外协单据字段目录一致。 */
    public static final Map<String, String> TITLES = Map.ofEntries(
            Map.entry("groupKey", "分组号"),
            Map.entry("date", "开单日期"),
            Map.entry("supplierId", "供应商"),
            Map.entry("factoryId", "加工厂"),
            Map.entry("dueDate", "交期"),
            Map.entry("productionId", "生产单号"),
            Map.entry("mpsId", "制单号"),
            Map.entry("processId", "外发工序"),
            Map.entry("employeeId", "跟单员姓名"),
            Map.entry("contractId", "合同条款"),
            Map.entry("extraFee", "其他费用"),
            Map.entry("sourceId", "来源单号"),
            Map.entry("warehouseId", "仓库"),
            Map.entry("remark", "备注"),
            Map.entry("lineType", "行类型"),
            Map.entry("sourceLineId", "来源明细"),
            Map.entry("sourceBomId", "生产订单用料"),
            Map.entry("productionLineId", "生产明细"),
            Map.entry("styleId", "款号"),
            Map.entry("skuId", "货品规格"),
            Map.entry("po", "PO"),
            Map.entry("color", "颜色"),
            Map.entry("size", "尺码"),
            Map.entry("materialId", "物料编码"),
            Map.entry("spec", "规格"),
            Map.entry("stockId", "库存批次"),
            Map.entry("binId", "入库库位"),
            Map.entry("lossQuantity", "损耗数量"),
            Map.entry("quantity", "数量"),
            Map.entry("rollCount", "实收匹数"),
            Map.entry("receiptImage", "是否附图"),
            Map.entry("customerId", "出库客户"),
            Map.entry("financeApproved", "已财审"),
            Map.entry("price", "单价"),
            Map.entry("lineRemark", "明细备注"),
            Map.entry("extensions", "单头动态字段"),
            Map.entry("rowExtensions", "明细动态字段"),
            Map.entry("number", "单据编号"),
            Map.entry("status", "状态"),
            Map.entry("totalQuantity", "总数量"),
            Map.entry("totalAmount", "总金额"),
            Map.entry("amount", "明细金额"),
            Map.entry("available", "可用数量"),
            Map.entry("createByName", "创建人"),
            Map.entry("createTime", "创建时间"),
            Map.entry("updateByName", "更新人"),
            Map.entry("updateTime", "更新时间"));
}
