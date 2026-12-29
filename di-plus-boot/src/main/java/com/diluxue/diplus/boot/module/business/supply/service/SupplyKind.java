package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import java.util.List;
import java.util.Locale;

/** 业务入口白名单。关联、必填和可写列均由服务端决定。 */
public enum SupplyKind {
    Subject("凭证科目", null, false,
            "bizDate name category remark", "bizDate name category", ""),
    /** 供应商送货按采购行、批次和卷号拆分，审核不记实存。 */
    FabricDelivery("面料送货单", DataScopeTypeEnum.SUPPLY_FABRIC_DELIVERY, false,
            "bizDate purchaseId demand batch rollNumber quantity giftQuantity supplierNo dueDate grossWeight netWeight deliveryImages remark", "bizDate purchaseId batch quantity", ""),
    /** 辅料送货独立授权，不能关联面料采购。 */
    AccessoryDelivery("辅料送货单", DataScopeTypeEnum.SUPPLY_ACCESSORY_DELIVERY, false,
            "bizDate purchaseId demand batch rollNumber quantity giftQuantity supplierNo dueDate grossWeight netWeight deliveryImages remark", "bizDate purchaseId batch quantity", ""),
    Receipt("采购收货", DataScopeTypeEnum.SUPPLY_RECEIPT, false,
            "bizDate purchaseId sourceId warehouseId demand batch materialBarcode quantity remark", "bizDate purchaseId warehouseId batch quantity", ""),
    Quality("来料质检", DataScopeTypeEnum.SUPPLY_QUALITY, false,
            "bizDate sourceId quantity rejected defect remark", "bizDate sourceId quantity rejected", "Receipt"),
    /** 面料收货批次，来源限定面料采购和面料档案。 */
    FabricQuality("面料检验单", DataScopeTypeEnum.SUPPLY_FABRIC_QUALITY, false,
            "bizDate sourceId sourceType inspectorId inspectionType quantity sampleQuantity rejected defect defectImages inspectionItems rolls flaws tests qualityCustomerId remark",
            "bizDate sourceId inspectorId inspectionType quantity rejected", "Receipt"),
    /** 辅料检验独立授权，与面料检验共用收货占量算法。 */
    AccessoryQuality("辅料检验单", DataScopeTypeEnum.SUPPLY_ACCESSORY_QUALITY, false,
            "bizDate sourceId sourceType inspectorId inspectionType quantity sampleQuantity rejected defect defectImages inspectionItems samplingLevel qualityLevel flaws tests qualityCustomerId remark",
            "bizDate sourceId inspectorId inspectionType quantity rejected", "Receipt"),
    Inbound("采购入库", DataScopeTypeEnum.SUPPLY_INBOUND, true,
            "bizDate inboundMode sourceId binId materialBarcode quantity remark", "bizDate sourceId binId quantity", "Quality FabricQuality AccessoryQuality"),
    Reject("不良退货", DataScopeTypeEnum.SUPPLY_REJECT, false,
            "bizDate sourceId quantity remark", "bizDate sourceId quantity", "Quality FabricQuality AccessoryQuality"),
    Return("采购退货", DataScopeTypeEnum.SUPPLY_RETURN, true,
            "bizDate sourceId quantity remark", "bizDate sourceId quantity", "Inbound"),
    Hold("库存抵扣", DataScopeTypeEnum.SUPPLY_HOLD, false,
            "bizDate sourceId demand reservationId quantity remark", "bizDate sourceId demand quantity", "Inbound"),
    Transit("在途抵扣", DataScopeTypeEnum.SUPPLY_TRANSIT, false,
            "bizDate purchaseId demand quantity remark", "bizDate purchaseId demand quantity", ""),
    Issue("生产领料", DataScopeTypeEnum.SUPPLY_ISSUE, true,
            "bizDate sourceId demand mpsId reservationId quantity remark", "bizDate sourceId demand quantity", "Inbound"),
    Extra("生产补料", DataScopeTypeEnum.SUPPLY_EXTRA, true,
            "bizDate sourceId productionId mpsId quantity reason remark", "bizDate sourceId productionId quantity reason", "Inbound"),
    Refund("生产退料", DataScopeTypeEnum.SUPPLY_REFUND, true,
            "bizDate sourceId quantity remark", "bizDate sourceId quantity", "Issue Extra"),
    Bom("BOM 版本", null, false,
            "bizDate styleId name remark", "bizDate styleId name", ""),
    Substitute("替代料审批", null, false,
            "bizDate sourceId originalId materialId quantity remark", "bizDate sourceId originalId materialId quantity", "Bom"),
    Rate("工价审批", DataScopeTypeEnum.SUPPLY_RATE, false,
            "bizDate processId factoryId price remark", "bizDate processId factoryId price", ""),
    Schedule("生产排产", DataScopeTypeEnum.SUPPLY_SCHEDULE, false,
            "bizDate productionId mpsLineId factoryId lineId capacity quantity remark", "bizDate productionId factoryId lineId capacity quantity", ""),
    Progress("生产报工", DataScopeTypeEnum.SUPPLY_PROGRESS, false,
            "bizDate sourceId quantity rejected remark", "bizDate sourceId quantity rejected", "Schedule"),
    Outsource("外发加工", DataScopeTypeEnum.SUPPLY_OUTSOURCE, false,
            "bizDate sourceId productionId mpsLineId quantity dueDate remark", "bizDate sourceId productionId quantity dueDate", "Rate"),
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
    /** 单据新建和修改涉及来源额度时，开放接口和原业务服务共用转单授权条件。 */
    public boolean requiresTransfer() {
        return !sources.isEmpty() || delivery() || this == Receipt || this == Transit || this == Schedule;
    }

    /** 判定是否为送货入口，不含实际收货。 */
    public boolean delivery() {
        return this == FabricDelivery || this == AccessoryDelivery;
    }

    /** 制单配码行沿排产与外发两条执行路径传递。 */
    public boolean mpsExecution() {
        return this == Schedule || this == Outsource || this == Progress || this == Accept;
    }

    /** 工作簿的动态字段更新也要锁原单，按普通保存入口复核来源。 */
    public boolean verifyExtensions() {
        // 与普通编辑及开放平台共用转单规则，避免新增入口漏掉采购行、检验、结算等上游复核。
        // 工价虽无上游转单，但提交后仅可由审批动作解锁，动态字段须同样校验。
        return this == Rate || requiresTransfer();
    }

    public boolean archive() {
        return this == Subject;
    }

    /** 核对单据类型 -> 仅面辅料分立入口要求检验员和抽检信息。 */
    public boolean inspection() {
        return this == FabricQuality || this == AccessoryQuality;
    }

    /** 识别新旧质检 -> 对同一收货批次统一扣减可检数量。 */
    public boolean quality() {
        // 通用来料质检的历史单据与分档检验单共用入库、退货链。
        return this == Quality || inspection();
    }
}
