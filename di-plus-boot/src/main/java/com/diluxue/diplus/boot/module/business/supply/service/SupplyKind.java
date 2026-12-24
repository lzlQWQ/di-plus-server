package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import java.util.List;
import java.util.Locale;

/** 业务入口白名单。关联、必填和可写列均由服务端决定。 */
public enum SupplyKind {
    Warehouse("仓库档案", null, false,
            "bizDate name companyId address remark", "bizDate name", ""),
    Bin("货位档案", null, false,
            "bizDate warehouseId name remark", "bizDate warehouseId name", ""),
    Grant("仓库授权", null, false,
            "bizDate warehouseId employeeId remark", "bizDate warehouseId employeeId", ""),
    Subject("凭证科目", null, false,
            "bizDate name category remark", "bizDate name category", ""),
    Receipt("采购收货", DataScopeTypeEnum.SUPPLY_RECEIPT, false,
            "bizDate purchaseId warehouseId batch quantity remark", "bizDate purchaseId warehouseId batch quantity", ""),
    Quality("来料质检", DataScopeTypeEnum.SUPPLY_QUALITY, false,
            "bizDate sourceId quantity rejected defect remark", "bizDate sourceId quantity rejected", "Receipt"),
    Inbound("采购入库", DataScopeTypeEnum.SUPPLY_INBOUND, true,
            "bizDate sourceId binId quantity remark", "bizDate sourceId binId quantity", "Quality"),
    Reject("不良退货", DataScopeTypeEnum.SUPPLY_REJECT, false,
            "bizDate sourceId quantity remark", "bizDate sourceId quantity", "Quality"),
    Return("采购退货", DataScopeTypeEnum.SUPPLY_RETURN, true,
            "bizDate sourceId quantity remark", "bizDate sourceId quantity", "Inbound"),
    Hold("库存抵扣", DataScopeTypeEnum.SUPPLY_HOLD, false,
            "bizDate sourceId demand quantity remark", "bizDate sourceId demand quantity", "Inbound"),
    Transit("在途抵扣", DataScopeTypeEnum.SUPPLY_TRANSIT, false,
            "bizDate purchaseId demand quantity remark", "bizDate purchaseId demand quantity", ""),
    Issue("生产领料", DataScopeTypeEnum.SUPPLY_ISSUE, true,
            "bizDate sourceId demand reservationId quantity remark", "bizDate sourceId demand quantity", "Inbound"),
    Extra("生产补料", DataScopeTypeEnum.SUPPLY_EXTRA, true,
            "bizDate sourceId productionId quantity reason remark", "bizDate sourceId productionId quantity reason", "Inbound"),
    Refund("生产退料", DataScopeTypeEnum.SUPPLY_REFUND, true,
            "bizDate sourceId quantity remark", "bizDate sourceId quantity", "Issue Extra"),
    Bom("BOM 版本", null, false,
            "bizDate styleId name remark", "bizDate styleId name", ""),
    Substitute("替代料审批", null, false,
            "bizDate sourceId originalId materialId quantity remark", "bizDate sourceId originalId materialId quantity", "Bom"),
    Rate("工价审批", DataScopeTypeEnum.SUPPLY_RATE, false,
            "bizDate processId factoryId price remark", "bizDate processId factoryId price", ""),
    Schedule("生产排产", DataScopeTypeEnum.SUPPLY_SCHEDULE, false,
            "bizDate productionId factoryId lineId capacity quantity remark", "bizDate productionId factoryId lineId capacity quantity", ""),
    Progress("生产报工", DataScopeTypeEnum.SUPPLY_PROGRESS, false,
            "bizDate sourceId quantity rejected remark", "bizDate sourceId quantity rejected", "Schedule"),
    Outsource("外发加工", DataScopeTypeEnum.SUPPLY_OUTSOURCE, false,
            "bizDate sourceId productionId quantity dueDate remark", "bizDate sourceId productionId quantity dueDate", "Rate"),
    Accept("外发验收", DataScopeTypeEnum.SUPPLY_ACCEPT, false,
            "bizDate sourceId quantity rejected remark", "bizDate sourceId quantity rejected", "Outsource"),
    Settlement("应付结算", DataScopeTypeEnum.SUPPLY_SETTLEMENT, true,
            "bizDate sourceId subjectId quantity remark", "bizDate sourceId subjectId quantity", "Inbound Accept"),
    Payment("付款登记", DataScopeTypeEnum.SUPPLY_PAYMENT, true,
            "bizDate sourceId accountId amount remark", "bizDate sourceId accountId amount", "Settlement");

    public final String title;
    public final DataScopeTypeEnum scope;
    public final boolean posting;
    public final List<String> inputs;
    public final List<String> required;
    public final List<String> sources;
    public final String resource;
    public final String permission;

    SupplyKind(String title, DataScopeTypeEnum scope, boolean posting, String inputs, String required, String sources) {
        this.title = title;
        this.scope = scope;
        this.posting = posting;
        this.inputs = List.of(inputs.split(" "));
        this.required = List.of(required.split(" "));
        this.sources = sources.isBlank() ? List.of() : List.of(sources.split(" "));
        resource = "supply" + name();
        permission = "supply:" + name().toLowerCase(Locale.ROOT) + ":";
    }
    public boolean archive() {
        return this == Warehouse || this == Bin || this == Grant || this == Subject;
    }
}
