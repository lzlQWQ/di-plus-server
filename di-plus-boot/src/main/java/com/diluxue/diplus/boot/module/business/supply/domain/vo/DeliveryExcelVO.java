package com.diluxue.diplus.boot.module.business.supply.domain.vo;

import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import java.util.List;
import java.util.Map;

/**
 * 送货工作表仅存放授权后可见的文本。
 * @author Codex
 * @since 2026/12/28
 */
public record DeliveryExcelVO(List<Map<String, String>> rows, List<DynamicColumn> columns) {
    /** 纠错表格使用与模板完全相同的字段顺序。 */
    public record Column(String field, String title) {}

    /** 采购行号和采购单号共同指向有权的采购行。 */
    public static final List<Column> INPUTS = List.of(
            new Column("bizDate", "送货日期"),
            new Column("purchaseNo", "采购单号"),
            new Column("lineNo", "采购行号"),
            new Column("batch", "批次"),
            new Column("quantity", "送货数量"),
            new Column("rollNumber", "卷号"),
            new Column("supplierNo", "供应商送货单号"),
            new Column("dueDate", "预计到货日"),
            new Column("grossWeight", "毛重"),
            new Column("netWeight", "净重"),
            new Column("remark", "备注"),
            new Column("extensions", "动态字段"));

    /** 导出专属列。关联资料使用完整可见标签，无权时不回落到主键。 */
    public static final List<Column> OUTPUTS = List.of(
            new Column("number", "送货单号"), new Column("status", "状态"),
            new Column("deliveryBarcode", "送货条码"), new Column("signed", "签收状态"),
            new Column("giftQuantity", "其中赠量"), new Column("demand", "订单用料"),
            new Column("purchaseId", "采购单及行号"), new Column("party", "供应商"),
            new Column("materialId", "物料"), new Column("spec", "规格"),
            new Column("color", "颜色"), new Column("unit", "单位"),
            new Column("createTime", "创建时间"), new Column("updateTime", "更新时间"));
}
