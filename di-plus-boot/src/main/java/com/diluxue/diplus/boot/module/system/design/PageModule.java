package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;

/** 业务模块白名单。来源投影只读，不为台账和计划维护副本。 */
public enum PageModule {
    productCategory("款号分类", "product:category:", "productCategory", "product_category", "", "code", "name", DataScopeTypeEnum.PRODUCT_CATEGORY),
    productStyle("款式风格", "product:style:", "productStyle", "product_style", "", "", "name", DataScopeTypeEnum.PRODUCT_STYLE),
    productBrand("品牌档案", "product:brand:", "productBrand", "product_brand", "", "code", "name", DataScopeTypeEnum.PRODUCT_BRAND),
    productColor("颜色档案", "product:color:", "productColor", "product_color", "", "code", "name", DataScopeTypeEnum.PRODUCT_COLOR),
    productColorCategory("颜色分类", "product:color:", "productColorCategory", "product_color_category", "", "code", "name", DataScopeTypeEnum.PRODUCT_COLOR_CATEGORY),
    productSizeGroup("尺码组档案", "product:sizeGroup:", "productSizeGroup", "product_size_group", "", "code", "name", DataScopeTypeEnum.PRODUCT_SIZE_GROUP),
    productSize("尺码档案", "product:sizeGroup:", "productSize", "product_size", "", "code", "name", DataScopeTypeEnum.PRODUCT_SIZE),
    productItem("款号档案", "product:item:", "productItem", "product_item", "", "code", "name", DataScopeTypeEnum.PRODUCT_ITEM),
    /** 规格条码按 SKU 主键选择，仅读取所属款号的主档动态字段。 */
    productBarcode("条码管理", "product:barcode:", "productItem", "product_item", "", "code", "name", DataScopeTypeEnum.PRODUCT_ITEM),
    /** 价格维护共用款号资源，限定已经录有价格的规格。 */
    productPrice("价格管理", "product:price:", "productItem", "product_item", "", "code", "name", DataScopeTypeEnum.PRODUCT_ITEM),
    materialCategory("物料分类", "material:category:", "materialCategory", "material_category", "", "code", "name", null),
    materialConversion("单位换算", "material:conversion:", "materialConversion", "material_conversion", "", "", "name", null),
    materialItem("面料档案", "material:item:", "materialItem", "material_item", "", "code", "name", DataScopeTypeEnum.MATERIAL_ITEM),
    materialAccessory("辅料档案", "material:accessory:", "materialAccessory", "material_item", "", "code", "name", DataScopeTypeEnum.MATERIAL_ACCESSORY),
    partnerFactoryCategory("加工厂分类", "partner:factoryCategory:", "partnerFactoryCategory", "partner_category", "", "code", "name", null),
    partnerSupplierCategory("供应商分类", "partner:supplierCategory:", "partnerSupplierCategory", "partner_category", "", "code", "name", null),
    partnerFactory("加工厂档案", "partner:factory:", "partnerFactory", "partner_archive", "", "code", "name", null),
    partnerSupplier("供应商档案", "partner:supplier:", "partnerSupplier", "partner_archive", "", "code", "name", null),
    basicCurrency("币种档案", "basic:currency:", "basicCurrency", "basic_currency", "", "code", "name", null),
    basicCountry("国家地区档案", "basic:country:", "basicCountry", "basic_country", "", "", "name", null),
    basicCompany("公司档案", "basic:company:", "basicCompany", "basic_company", "", "code", "name", null),
    basicTransport("运输方式档案", "basic:transport:", "basicTransport", "basic_transport", "", "", "name", null),
    basicWarehouseRule("默认仓库规则", "basic:warehouseRule:", "basicWarehouseRule", "basic_warehouse_rule", "", "", "name", null),
    basicDeliveryAddress("送货地址档案", "basic:deliveryaddress:", "basicDeliveryAddress", "basic_delivery_address", "", "code", "name", null),
    basicDeliveryCategory("送货公司分类", "basic:deliverycategory:", "basicDeliveryCategory", "basic_delivery_category", "", "code", "name", null),
    basicDeliveryCompany("送货公司档案", "basic:deliverycompany:", "basicDeliveryCompany", "basic_delivery_company", "", "code", "name", null),
    partnerSupplierAddress("供应商地址档案", "partner:supplieraddress:", "partnerSupplierAddress", "partner_supplier_address", "", "", "name", null),
    customer("客户档案", "customer:archive:", "customer", "customer_archive", "", "code", "name", null),
    basicCovenant("合同条款档案", "basic:covenant:", "basicCovenant", "basic_covenant", "", "", "name", null),
    basicBankAccount("银行账号档案", "basic:bankaccount:", "basicBankAccount", "basic_bank_account", "", "", "name", null),
    productStandard("执行标准档案", "product:standard:", "productStandard", "product_standard", "", "", "name", null),
    fabricPurchase("面料采购单", "order:fabricpurchase:", "fabricPurchase", "trade_order", "FABRIC_PURCHASE", "orderNo", "", DataScopeTypeEnum.FABRIC_PURCHASE),
    accessoryPurchase("辅料采购单", "order:accessorypurchase:", "accessoryPurchase", "trade_order", "ACCESSORY_PURCHASE", "orderNo", "", DataScopeTypeEnum.ACCESSORY_PURCHASE),
    productionOrder("生产订单", "order:productionorder:", "productionOrder", "trade_order", "PRODUCTION_ORDER", "orderNo", "", DataScopeTypeEnum.PRODUCTION_ORDER),
    materialPlan("订单物料计划", "order:materialplan:", "productionOrder", "trade_order", "PRODUCTION_ORDER", "orderNo", "", DataScopeTypeEnum.PRODUCTION_ORDER),
    fabricRequisition("面料申购单", "order:fabricrequisition:", "fabricRequisition", "trade_order", "FABRIC_REQUISITION", "orderNo", "", DataScopeTypeEnum.FABRIC_REQUISITION),
    accessoryRequisition("辅料申购单", "order:accessoryrequisition:", "accessoryRequisition", "trade_order", "ACCESSORY_REQUISITION", "orderNo", "", DataScopeTypeEnum.ACCESSORY_REQUISITION),
    processGroup("工序组档案", "process:group:", "processGroup", "process_group", "", "code", "name", null),
    processOperation("工序档案", "process:operation:", "processOperation", "process_operation", "", "code", "name", null),
    processCategory("工序分类", "process:category:", "processCategory", "process_category", "", "code", "name", null),
    /** 客供工序档案与本厂外发工序使用各自的权限、表和范围。 */
    processIncoming("来料加工工序", "process:incoming:", "processIncoming", "process_incoming", "", "code", "name", DataScopeTypeEnum.PROCESS_INCOMING, true),
    processOutsource("外发工序", "process:outsource:", "processOutsource", "process_outsource", "", "code", "name", null),
    processPart("部位档案", "process:part:", "processPart", "process_part", "", "code", "name", null),
    supplySubject("凭证科目", "supply:subject:", "supplySubject", "supply_record", "Subject", "number", "name", null),
    supplyReceipt("采购收货", "supply:receipt:", "supplyReceipt", "supply_record", "Receipt", "number", "", null),
    supplyQuality("来料质检", "supply:quality:", "supplyQuality", "supply_record", "Quality", "number", "", null),
    /** 面料检验的范围和来源来自面料检验单，不继承通用来料质检。 */
    supplyFabricQuality(SupplyKind.FabricQuality),
    /** 辅料检验独立使用辅料采购来源及对应检验权限。 */
    supplyAccessoryQuality(SupplyKind.AccessoryQuality),
    /** 按采购类型独立授权送货，不以库存仓库决定范围。 */
    supplyFabricDelivery(SupplyKind.FabricDelivery),
    /** 辅料送货仅使用辅料采购来源。 */
    supplyAccessoryDelivery(SupplyKind.AccessoryDelivery),
    supplyInbound("采购入库", "supply:inbound:", "supplyInbound", "supply_record", "Inbound", "number", "", null),
    supplyReject("不良退货", "supply:reject:", "supplyReject", "supply_record", "Reject", "number", "", null),
    supplyReturn("采购退货", "supply:return:", "supplyReturn", "supply_record", "Return", "number", "", null),
    supplyHold("库存抵扣", "supply:hold:", "supplyHold", "supply_record", "Hold", "number", "", null),
    supplyTransit("在途抵扣", "supply:transit:", "supplyTransit", "supply_record", "Transit", "number", "", null),
    supplyIssue("生产领料", "supply:issue:", "supplyIssue", "supply_record", "Issue", "number", "", null),
    supplyExtra("生产补料", "supply:extra:", "supplyExtra", "supply_record", "Extra", "number", "", null),
    supplyRefund("生产退料", "supply:refund:", "supplyRefund", "supply_record", "Refund", "number", "", null),
    supplyBom("BOM 版本", "supply:bom:", "supplyBom", "supply_record", "Bom", "number", "name", null),
    supplySubstitute("替代料审批", "supply:substitute:", "supplySubstitute", "supply_record", "Substitute", "number", "", null),
    supplyRate("工价审批", "supply:rate:", "supplyRate", "supply_record", "Rate", "number", "", null),
    supplySchedule("生产排产", "supply:schedule:", "supplySchedule", "supply_record", "Schedule", "number", "", null),
    supplyProgress("生产报工", "supply:progress:", "supplyProgress", "supply_record", "Progress", "number", "", null),
    supplyOutsource("外发加工", "supply:outsource:", "supplyOutsource", "supply_record", "Outsource", "number", "", null),
    supplyAccept("外发验收", "supply:accept:", "supplyAccept", "supply_record", "Accept", "number", "", null),
    supplySettlement("应付结算", "supply:settlement:", "supplySettlement", "supply_record", "Settlement", "number", "", null),
    supplyPayment("付款登记", "supply:payment:", "supplyPayment", "supply_record", "Payment", "number", "", null),
    supplyInventory("库存台账", "supply:inventory:", "supplyInbound", "supply_record", "Inbound", "number", "", null),
    basicWarehouse("仓库档案", "basic:warehouse:", "basicWarehouse", "basic_warehouse", "", "code", "name", null),
    basicLocation("货位档案", "basic:location:", "basicLocation", "basic_location", "", "code", "name", null),
    productSuitPart("套装部位档案", "product:suitPart:", "productSuitPart", "product_suit_part", "", "code", "name", null),
    productSizePart("尺寸部位档案", "product:sizePart:", "productSizePart", "product_size_part", "", "code", "name", null),
    productSizePartCategory("尺寸部位分类", "product:sizePartCategory:", "productSizePartCategory", "product_size_part_category", "", "code", "name", null),
    productCraft("工艺说明", "product:craft:", "productCraft", "product_craft", "", "code", "name", null),
    productCraftCategory("工艺说明分类", "product:craftCategory:", "productCraftCategory", "product_craft_category", "", "code", "name", null),
    productItemRoute("款工艺路线", "product:route:", "productItemRoute", "product_item_route_header", "", "", "", DataScopeTypeEnum.PRODUCT_ITEM),
    /** 销售单在独立表维护，明细继承单据范围。 */
    salesOrder("销售订单", "sales:order:", "salesOrder", "sales_order", "", "number", "", DataScopeTypeEnum.SALES_ORDER),
    /** 订单任务工作簿按原始范围，责任人例外由任务办理入口核验。 */
    orderTask("订单任务与审批待办", "order:task:", "orderTask", "trade_order_task", "", "number", "title", DataScopeTypeEnum.ORDER_TASK),
    /** 成品检验以本单和制单授权交集为准。 */
    finishedInspection("成品检验单", "quality:finished:", "finishedInspection", "finished_inspection", "", "number", "", DataScopeTypeEnum.FINISHED_INSPECTION),
    /** 公司共享规则，按物料、供应商和币种来源过滤。 */
    materialPricing("阶梯损耗与采购价", "material:pricing:", "materialPricing", "material_pricing", "", "minQty", "unitName", null),
    /** 品质方案按客户复核，发布后锁定。 */
    qualityPlan("品质参数与抽检方案", "quality:plan:", "qualityPlan", "quality_plan", "", "", "name", null),
    /** 制单按自身建档范围和生产单来源共同授权。 */
    mpsOrder("生产制单", "mps:order:", "mpsOrder", "mps_order", "", "number", "", DataScopeTypeEnum.MPS_ORDER),
    /** 通过制单、成品批次及原借出单的权限交集读写，不开放通用记录覆写。 */
    mpsSample("制单样衣账", "mps:sample:", "mpsSample", "mps_sample", "", "number", "", DataScopeTypeEnum.MPS_SAMPLE, true),
    /** 面料领料通知按面料权限及发料仓查询。 */
    noticeFabric(NoticeKind.fabric),
    /** 辅料领料通知与面料共表，授权和布局独立。 */
    noticeAccessory(NoticeKind.accessory),
    /** 日历全公司共享，只有已配置日期有主键和动态值。 */
    workday("年月周工作日历", "basic:workday:", "workday", "basic_workday", "", "day", "", null),
    sampleQuote("报价单", "sample:quote:", "sampleQuote", "sample_document", "quote", "number", "", DataScopeTypeEnum.SAMPLE_QUOTE),
    sampleOrder("样品订单", "sample:order:", "sampleOrder", "sample_document", "order", "number", "", DataScopeTypeEnum.SAMPLE_ORDER),
    sampleSchedule("样板排期", "sample:schedule:", "sampleSchedule", "sample_document", "schedule", "number", "", DataScopeTypeEnum.SAMPLE_SCHEDULE),
    sampleReview("样衣评审", "sample:review:", "sampleReview", "sample_document", "review", "number", "", DataScopeTypeEnum.SAMPLE_REVIEW),
    sampleLoan("样衣借还", "sample:loan:", "sampleLoan", "sample_document", "loan", "number", "", DataScopeTypeEnum.SAMPLE_LOAN),
    sampleProgress("样板生产进度", "sample:progress:", "sampleProgress", "sample_document", "progress", "number", "", DataScopeTypeEnum.SAMPLE_PROGRESS),
    sampleCapacity("样衣产能登记", "sample:capacity:", "sampleCapacity", "sample_document", "capacity", "number", "", DataScopeTypeEnum.SAMPLE_CAPACITY),
    sampleWage("样衣工工资", "sample:wage:", "sampleWage", "sample_document", "wage", "number", "", DataScopeTypeEnum.SAMPLE_WAGE),
    cooperationBuy(CooperationKind.buy),
    cooperationBuyin(CooperationKind.buyin),
    cooperationBuyreturn(CooperationKind.buyreturn),
    cooperationProcess(CooperationKind.process),
    cooperationFabricpick(CooperationKind.fabricpick),
    cooperationAccessorypick(CooperationKind.accessorypick),
    cooperationProcessin(CooperationKind.processin),
    cooperationProcessreturn(CooperationKind.processreturn),
    cooperationSettle(CooperationKind.settle),
    cooperationMaterial(CooperationKind.material),
    cooperationFabricissue(CooperationKind.fabricissue),
    cooperationAccessoryissue(CooperationKind.accessoryissue),
    cooperationFabricin(CooperationKind.fabricin),
    cooperationAccessoryin(CooperationKind.accessoryin),
    cooperationRefund(CooperationKind.refund),
    cooperationConsume(CooperationKind.consume),
    stockTransfer(StockKind.transfer),
    stockCount(StockKind.count),
    stockAdjust(StockKind.adjust),
    stockOtherin(StockKind.otherin),
    stockOtherout(StockKind.otherout),
    stockSale(StockKind.sale),
    stockRoll(StockKind.roll),
    stockSafety(StockKind.safety),
    stockSelfin(StockKind.selfin),
    /** 按加工厂及原入库批次复核次品退回。 */
    stockFactoryreject(StockKind.factoryreject),
    /** 配货预占与销售出库分别授权。 */
    stockAllocate(StockKind.allocate),
    /** 客户退货以实际销售行为来源。 */
    stockSalereturn(StockKind.salereturn),
    /** 应收对账与应付对账按单据分别授权。 */
    financeReceivablestatement(FinanceKind.receivablestatement),
    /** 应付对账。 */
    financePayablestatement(FinanceKind.payablestatement),
    /** 内部收款。 */
    financeReceipt(FinanceKind.receipt),
    /** 内部付款。 */
    financePayout(FinanceKind.payout),
    /** 预付款仅进入内部台账，使用独立字段与数据范围。 */
    financePrepayment(FinanceKind.prepayment),
    /** 应付期初余额。 */
    financePayableopening(FinanceKind.payableopening),
    /** 应付调账。 */
    financePayableadjust(FinanceKind.payableadjust),
    /** 应付异常费用。 */
    financePayableexpense(FinanceKind.payableexpense),
    /** 应收期初余额。 */
    financeReceivableopening(FinanceKind.receivableopening),
    /** 预收款。 */
    financeAdvance(FinanceKind.advance),
    /** 应收调账。 */
    financeReceivableadjust(FinanceKind.receivableadjust),
    attendanceRecord("考勤与人事", "attendance:record:", "attendanceRecord", "attendance_record", "", "number", "", DataScopeTypeEnum.ATTENDANCE_RECORD, true),
    attendanceRule("考勤规则", "attendance:rule:", "attendanceRule", "attendance_rule", "", "", "name", null, true),
    basicAgreement("往来框架协议", "basic:agreement:", "basicAgreement", "basic_agreement", "", "number", "name", DataScopeTypeEnum.BASIC_AGREEMENT, true),
    basicCapacity("工厂产能计划", "basic:capacity:", "basicCapacity", "basic_capacity", "", "number", "", DataScopeTypeEnum.BASIC_CAPACITY, true),
    basicContractParty("合同主体", "basic:contractParty:", "basicContractParty", "basic_contract_party", "", "number", "name", null, true),
    basicContractTitle("合同抬头", "basic:contractTitle:", "basicContractTitle", "basic_contract_title", "", "number", "name", null, true),
    basicFreight("分段运价", "basic:freight:", "basicFreight", "basic_freight", "", "", "name", null, true),
    basicPallet("托盘档案", "basic:pallet:", "basicPallet", "basic_pallet", "", "code", "name", DataScopeTypeEnum.BASIC_PALLET, true),
    basicPayMethod("付款方式", "basic:payMethod:", "basicPayMethod", "basic_pay_method", "", "code", "name", null, true),
    basicPurpose("结算用途", "basic:purpose:", "basicPurpose", "basic_purpose", "", "code", "name", null, true),
    basicTrade("港口与进出口费用", "basic:trade:", "basicTrade", "basic_trade", "", "", "name", null, true),
    annualPlan("年度企划", "annual:plan:", "annualPlan", "annual_plan", "", "number", "name", DataScopeTypeEnum.ANNUAL_PLAN, true),
    annualAllocation("企划分配", "annual:allocation:", "annualAllocation", "annual_allocation", "", "number", "", DataScopeTypeEnum.ANNUAL_ALLOCATION, true),
    bidProject("招投标项目", "project:bid:", "bidProject", "order_project", "bid", "number", "name", DataScopeTypeEnum.BID_PROJECT, true),
    cooperationOutsideNote("外协在外库存台账备注", "cooperation:outside:", "cooperationOutsideNote", "report_note", "cooperationOutsideNote", "", "", null, true),
    costShare("成本分摊", "cost:share:", "costShare", "mps_cost_share", "", "number", "", DataScopeTypeEnum.COST_SHARE, true),
    cuttingPlan("裁剪计划与工票", "cutting:plan:", "cuttingPlan", "cutting_plan", "", "number", "", DataScopeTypeEnum.CUTTING_PLAN, true),
    designTask("设计师任务", "project:design:", "designTask", "order_project", "design", "number", "name", DataScopeTypeEnum.DESIGN_TASK, true),
    workstationPlan("工位方案", "workstation:plan:", "workstationPlan", "workstation_plan", "", "number", "", DataScopeTypeEnum.WORKSTATION_PLAN, true),
    workstationEquipment("设备组与机台", "workstation:equipment:", "workstationEquipment", "workstation_equipment", "", "code", "name", DataScopeTypeEnum.WORKSTATION_EQUIPMENT, true),
    dispatchJob("工序派工", "dispatch:job:", "dispatchJob", "dispatch_job", "", "number", "", DataScopeTypeEnum.DISPATCH_JOB, true),
    financeBook("财务账套", "finance:book:", "financeBook", "finance_voucher", "book", "number", "name", null, true),
    financeLedgerNote("往来台账与季度对账备注", "finance:ledger:", "financeLedgerNote", "report_note", "financeLedgerNote", "", "", null, true),
    financeMonthCost("成本盘点与金额月结", "finance:monthCost:", "financeMonthCost", "report_note", "financeMonthCost", "", "", null, true),
    financeReceivableexpense(FinanceKind.receivableexpense),
    financeTemplate("制证模板", "finance:template:", "financeTemplate", "finance_voucher", "template", "number", "name", null, true),
    financeTradeFee("进出口发票与费用申请", "finance:tradefee:", "financeTradeFee", "finance_trade_fee", "", "number", "", DataScopeTypeEnum.FINANCE_TRADE_FEE, true),
    financeImportBill("进口单", "finance:importbill:", "financeImportBill", "finance_import_bill", "", "number", "", DataScopeTypeEnum.FINANCE_IMPORT_BILL, true),
    financeVoucher("记账凭证", "finance:voucher:", "financeVoucher", "finance_voucher", "voucher", "number", "", DataScopeTypeEnum.FINANCE_VOUCHER, true),
    materialDevelopment("面料开发单", "material:development:", "materialDevelopment", "material_development", "", "number", "name", DataScopeTypeEnum.MATERIAL_DEVELOPMENT, true),
    /** 主、子两级各用本级真实键，关联回查交给目录领域服务。 */
    materialTechnique("面料工艺目录", "material:technique:", "materialTechnique", "material_technique", "", "code", "name", DataScopeTypeEnum.MATERIAL_TECHNIQUE, true),
    /** 材质图册的字段、操作及扩展均绑定自身主键。 */
    materialGallery("材质图册", "material:gallery:", "materialGallery", "material_gallery", "", "", "name", DataScopeTypeEnum.MATERIAL_GALLERY, true),
    /** 材质分类的字段、操作及扩展均绑定自身主键。 */
    materialGalleryCategory("材质分类", "material:galleryCategory:", "materialGalleryCategory", "material_gallery_category", "", "code", "name", DataScopeTypeEnum.MATERIAL_GALLERY_CATEGORY, true),
    /** 开发和正式面料共用分组设计，按独立工序主档授权。 */
    materialProcess("面料加工工序", "material:process:", "materialProcess", "material_process", "", "number", "remark", DataScopeTypeEnum.MATERIAL_PROCESS, true),
    mpsCostNote("制单成本核算备注", "mps:cost:", "mpsCostNote", "report_note", "mpsCostNote", "", "", null, true),
    orderCustom("定制单与生产通知", "order:custom:", "orderCustom", "order_custom", "", "number", "", DataScopeTypeEnum.ORDER_CUSTOM, true),
    orderTrackNote("生产订单进度分码备注", "order:track:", "orderTrackNote", "report_note", "orderTrackNote", "", "", null, true),
    partnerAccountChange("收款账户变更", "partner:accountChange:", "partnerAccountChange", "partner_account_change", "", "number", "", DataScopeTypeEnum.PARTNER_ACCOUNT_CHANGE, true),
    /** 供方资料、组合、申请、报价和任务仅由原业务按档案身份、状态及办理范围读写。 */
    srmDirectory("供货分类", "srm:directory:", "srmDirectory", "partner_srm_category", "", "code", "name", null, true),
    srmProfile("供方准入档案", "srm:profile:", "srmProfile", "partner_srm_profile", "", "", "", null, true),
    srmProfileChange("供方准入与变更申请", "srm:profile:", "srmProfileChange", "partner_srm_profile_change", "", "number", "", DataScopeTypeEnum.SRM_PROFILE, true),
    srmRelation("供货组合", "srm:relation:", "srmRelation", "partner_srm_relation", "", "", "", null, true),
    srmRelationChange("供货组合申请", "srm:relation:", "srmRelationChange", "partner_srm_relation_change", "", "number", "", DataScopeTypeEnum.SRM_RELATION_CHANGE, true),
    srmRules("评分规则", "srm:rules:", "srmRules", "partner_srm_rule", "", "", "name", null, true),
    srmScore("分类评分", "srm:score:", "srmScore", "partner_srm_score_application", "", "applicationNo", "", DataScopeTypeEnum.SRM_SCORE, true),
    srmReview("供应商待办", "srm:review:", "srmReview", "partner_srm_review", "", "", "", null, true),
    srmBid("内部询价", "srm:bid:", "srmBid", "partner_srm_bid", "", "bidNo", "", DataScopeTypeEnum.SRM_BID, true),
    srmMigration("供应商迁移与对账", "srm:migration:", "srmMigration", "partner_srm_migration", "", "batchNo", "", DataScopeTypeEnum.SRM_MIGRATION, true),
    performanceAccount("绩效与额外奖励", "performance:account:", "performanceAccount", "performance_account", "", "number", "", DataScopeTypeEnum.PERFORMANCE_ACCOUNT, true),
    performanceRule("岗位绩效与工龄奖", "performance:rule:", "performanceRule", "performance_rule", "", "", "position", null, true),
    personnelCapacity("班组日人力", "personnel:capacity:", "personnelCapacity", "personnel_capacity", "", "", "", DataScopeTypeEnum.PERSONNEL_CAPACITY, true),
    personnelEmployee("业务员工", "personnel:employee:", "personnelEmployee", "personnel_employee", "", "code", "name", DataScopeTypeEnum.PERSONNEL_EMPLOYEE, true),
    personnelGrade("职务等级", "personnel:grade:", "personnelGrade", "personnel_grade", "", "code", "name", DataScopeTypeEnum.PERSONNEL_GRADE, true),
    personnelTeam("生产班组", "personnel:team:", "personnelTeam", "personnel_team", "", "code", "name", DataScopeTypeEnum.PERSONNEL_TEAM, true),
    pieceStock("裁片与半成品专账", "pieces:stock:", "pieceStock", "piece_stock", "", "number", "", DataScopeTypeEnum.PIECE_STOCK, true),
    productApplication("款号申请", "product:application:", "productApplication", "product_application", "", "number", "name", DataScopeTypeEnum.PRODUCT_APPLICATION, true),
    productCraftBank("工艺库", "product:craftBank:", "productCraftBank", "product_pattern", "BANK", "number", "name", DataScopeTypeEnum.PRODUCT_CRAFT_BANK, true),
    productPattern("版单与版型", "product:pattern:", "productPattern", "product_pattern", "PATTERN", "number", "name", DataScopeTypeEnum.PRODUCT_PATTERN, true),
    purchaseProgressNote("采购明细进度备注", "order:purchaseprogress:", "purchaseProgressNote", "report_note", "purchaseProgressNote", "", "", null, true),
    qualityCriterion("检验项目与工艺不良", "quality:criterion:", "qualityCriterion", "quality_criterion", "", "", "name", null, true),
    qualityPhysical("理化待转与物测单", "quality:physical:", "qualityPhysical", "quality_physical", "", "number", "", DataScopeTypeEnum.QUALITY_PHYSICAL, true),
    qualityWorkshop("车间质检任务", "quality:workshop:", "qualityWorkshop", "quality_workshop", "", "number", "", DataScopeTypeEnum.QUALITY_WORKSHOP, true),
    salesPackaging("客户包装与短溢", "sales:packaging:", "salesPackaging", "sales_packaging", "", "code", "name", null, true),
    stockConsumecount(StockKind.consumecount),
    stockConsumein(StockKind.consumein),
    stockConsumeout(StockKind.consumeout),
    stockConsumetransfer(StockKind.consumetransfer),
    stockFinishedNote("成品库存台账备注", "stock:finished:", "stockFinishedNote", "report_note", "stockFinishedNote", "", "", null, true),
    stockFrame(StockKind.frame),
    stockIncoming("客供来料加工", "stock:incoming:", "stockIncoming", "stock_incoming", "", "number", "", DataScopeTypeEnum.STOCK_INCOMING, true),
    stockMaterialMonthNote("物料月结批次备注", "stock:materialMonth:", "stockMaterialMonthNote", "report_note", "stockMaterialMonthNote", "", "", null, true),
    stockMonthNote("成品月结批次备注", "stock:month:", "stockMonthNote", "report_note", "stockMonthNote", "", "", null, true),
    stockPacking("成品装箱与稽查", "stock:packing:", "stockPacking", "stock_packing", "", "number", "", DataScopeTypeEnum.STOCK_PACKING, true),
    stockReportNote("收发存批次备注", "stock:report:", "stockReportNote", "report_note", "stockReportNote", "", "", null, true),
    stockSummaryNote("库存汇总批次备注", "stock:summary:", "stockSummaryNote", "report_note", "stockSummaryNote", "", "", null, true),
    stockToolcount(StockKind.toolcount),
    stockToolin(StockKind.toolin),
    stockToolout(StockKind.toolout),
    stockTooltransfer(StockKind.tooltransfer),
    stockTransport("预约与装运", "stock:transport:", "stockTransport", "stock_transport", "", "number", "", DataScopeTypeEnum.STOCK_TRANSPORT, true),
    stockWarningNote("库存预警批次备注", "stock:warning:", "stockWarningNote", "report_note", "stockWarningNote", "", "", null, true),
    workHours("计时工单", "workpay:hours:", "workHours", "workpay_hours", "", "number", "", DataScopeTypeEnum.WORK_HOURS, true),
    workpaySheet("工票计件与工资月结", "workpay:sheet:", "workpaySheet", "workpay_sheet", "", "number", "", DataScopeTypeEnum.WORKPAY_SHEET, true),
    productLabel("条码打印单", "product:label:", "productLabel", "product_label", "", "number", "", DataScopeTypeEnum.PRODUCT_LABEL, true),
    productPriceRatio("价格系数", "product:priceRatio:", "productPriceRatio", "product_price_ratio", "", "code", "", null, true),
    productSizeTranslate("码制翻译", "product:sizeTranslate:", "productSizeTranslate", "product_size_translate", "", "", "size_code", null, true),
    /** 排产档案生产节点，按建档部门与创建人隔离。 */
    apsNode("生产节点", "aps:node:", "apsNode", "aps_node", "", "", "name", DataScopeTypeEnum.APS_NODE),
    /** 排产档案生产流程，明细继承主档记录范围。 */
    apsWorkflow("生产流程", "aps:workflow:", "apsWorkflow", "aps_workflow", "", "", "name", DataScopeTypeEnum.APS_WORKFLOW),
    /** 排产档案生产周期，禁用状态及明细参数均由原服务校验。 */
    apsPeriod("生产周期", "aps:period:", "apsPeriod", "aps_period", "", "", "name", DataScopeTypeEnum.APS_PERIOD),
    materialControl("物料超数控制", "material:control:", "materialControl", "material_overage_control", "", "minQty", "maxQty", null);

    public final String title, prefix, source, table, kind, codeField, nameField;
    private final DataScopeTypeEnum scope;
    /** 仅由业务入口保存扩展值的页面不允许通用记录访问。 */
    private final boolean extensionOnly;

    /** 读取通知类别 -> 固定资源、权限和记录范围 -> 保留共表类别以便工作簿逐条校验。 */
    PageModule(NoticeKind document) {
        // 和原通知单使用同一资源与操作权限。
        this(document.title, document.permission, document.resource, "notice_document", document.name(),
                "number", "", document.scope);
    }

    /** 核对表名 -> 仅对通知单返回服务端固定的类别，其余模块返回空。 */
    public NoticeKind notice() {
        // 禁止从客户端读取共表类别。
        return "notice_document".equals(table) ? NoticeKind.valueOf(kind) : null;
    }

    /** 读取检验目录 -> 使用共表固定类别和独立的操作权限。 */
    PageModule(SupplyKind document) {
        // 主键和单号来自供应链主表，禁止通过同表的其他单据借读。
        this(document.title, document.permission, document.resource, "supply_record", document.name(),
                "number", "", document.scope);
    }

    /** 读取财务目录 -> 绑定独立单据权限、数据范围和共表类别。 */
    PageModule(FinanceKind document) {
        // 按业务目录登记，保持通用工作簿与财务原单一致。
        this(document.title, document.permission, document.resource, "finance_document", document.name(),
                "number", "", document.scope);
    }

    /** 判断表归属 -> 财务单据返回固定类别，其他模块返回空。 */
    public FinanceKind finance() {
        // 只允许使用枚举初始化时指定的类别。
        return "finance_document".equals(table) ? FinanceKind.valueOf(kind) : null;
    }

    /** 按入口识别 SKU 投影 -> 仅这两个页面采用规格定位、款号取值。 */
    public boolean sku() {
        return this == productBarcode || this == productPrice;
    }

    /** 外协单据共用表，资源、权限和记录范围取自同一单据目录。 */
    PageModule(CooperationKind document) {
        this(document.title, document.permission, document.resource, "cooperation_document", document.name(),
                "number", "", document.scope);
    }

    /** 本页面对应的外协单据类型，非外协资源返回空。 */
    public CooperationKind cooperation() {
        return "cooperation_document".equals(table) ? CooperationKind.valueOf(kind) : null;
    }

    /** 库存单据共用表，资源、权限和记录范围取自同一单据目录。 */
    PageModule(StockKind document) {
        this(document.title, document.permission, document.resource, "stock_document", document.name(),
                "number", "", document.scope);
    }

    /** 本页面对应的库存单据类型，非库存资源返回空。 */
    public StockKind stock() {
        return "stock_document".equals(table) ? StockKind.valueOf(kind) : null;
    }

    PageModule(String title, String prefix, String source, String table, String kind,
               String codeField, String nameField, DataScopeTypeEnum scope) {
        this(title,prefix,source,table,kind,codeField,nameField,scope,false);
    }

    /** 绑定页面及单据范围 -> 标识仅可从业务入口访问的扩展列。 */
    PageModule(String title, String prefix, String source, String table, String kind,
               String codeField, String nameField, DataScopeTypeEnum scope, boolean extensionOnly) {
        this.title=title;
        this.prefix=prefix;
        this.source=source;
        this.table=table;
        this.kind=kind;
        this.codeField=codeField;
        this.nameField=nameField;
        this.scope=scope;
        this.extensionOnly=extensionOnly;
    }

    /** 查询、导出、保存和历史必须由原业务复核授权，通用控制器仅返回设计结构。 */
    public boolean extensionOnly() { return extensionOnly; }

    /**
     * 判断本地业务键能否用于引用，真实记录范围由工作簿或原领域服务复核。
     * 步骤一 -> 排除不提供真实备注键的报表 -> 步骤二 -> 仅接受已登记的原单和投影。
     * @return 管理端和开放路由共用的可引用范围
     */
    public boolean references() {
        // 不用报表的批次、日期或明细组合键推测备注主键。
        return !"report_note".equals(table) && (!projection() || sku() || this == materialPlan || this == supplyInventory);
    }

    /**
     * 识别系统自动生成的供货组合和评估任务 -> 这两类仅在后续维护或保持原分时填说明。
     * @return 创建时没有人工录入步骤的资源
     */
    boolean generatedByWorkflow() {
        return this == srmRelation || this == srmReview;
    }

    /**
     * 申请、评分、规则版本、询价和迁移批次不能原位改写，修订必须另开记录。
     * @return 原业务是否允许动态字段的修改授权
     */
    boolean editableExtensions() {
        return switch (this) {
            case srmProfileChange, srmRelationChange, srmRules, srmScore, srmBid, srmMigration -> false;
            default -> true;
        };
    }

    /** 与模块已有文档同组，避免同一档案出现第二个授权目录。 */
    public String group() {
        return switch (this) {
            case srmDirectory -> "往来单位·供货分类";
            case srmProfile, srmProfileChange -> "供方准入与变更";
            case srmRelation, srmRelationChange -> "往来单位·供货组合与交接";
            case srmRules -> "供应商评分与公司配置";
            case srmReview -> "供应商评估待办";
            case srmMigration -> "供应商迁移及异常";
            case srmScore -> "往来单位·分类评分";
            case orderTask -> "订单任务";
            case productCategory -> "款号管理·款号分类";
            case productStyle -> "款号管理·款式风格";
            case productBrand -> "款号管理·品牌档案";
            case productColor -> "款号管理·颜色档案";
            case productColorCategory -> "款号管理·颜色分类";
            case productSizeGroup -> "款号管理·尺码组";
            case productSize -> "款号管理·尺码档案";
            case materialCategory -> "物料管理·物料分类";
            case materialConversion -> "物料管理·单位换算";
            case materialItem -> "物料管理·面料档案";
            case materialAccessory -> "物料管理·辅料档案";
            case partnerFactoryCategory -> "往来单位·加工厂分类";
            case partnerSupplierCategory -> "往来单位·供应商分类";
            case partnerFactory -> "往来单位·加工厂档案";
            case partnerSupplier -> "往来单位·供应商档案";
            case basicCurrency -> "基础档案·币种档案";
            case basicCountry -> "基础档案·国家地区档案";
            case basicCompany -> "基础档案·公司档案";
            case basicTransport -> "基础档案·运输方式档案";
            case basicWarehouseRule -> "基础档案·默认仓库规则";
            case basicDeliveryAddress -> "基础档案·送货地址档案";
            case basicDeliveryCategory -> "基础档案·送货公司分类";
            case basicDeliveryCompany -> "基础档案·送货公司档案";
            case partnerSupplierAddress -> "基础档案·供应商地址档案";
            case customer -> "往来单位·客户档案";
            case basicCovenant -> "基础档案·合同条款档案";
            case basicBankAccount -> "基础档案·银行账号档案";
            case productStandard -> "款号管理·执行标准档案";
            case fabricPurchase -> "业务单据·面料采购单";
            case accessoryPurchase -> "业务单据·辅料采购单";
            case productionOrder -> "业务单据·生产订单";
            case fabricRequisition -> "业务单据·面料申购单";
            case accessoryRequisition -> "业务单据·辅料申购单";
            case processGroup -> "工序档案·工序组档案";
            case processOperation -> "工序档案·工序主档";
            case processCategory -> "工序档案·工序分类";
            case processIncoming -> "工序档案·来料加工工序";
            case personnelGrade -> "人事考勤·职务等级";
            case processOutsource -> "工序档案·外发工序";
            case processPart -> "工序档案·部位档案";
            case basicWarehouse -> "基础档案·仓库";
            case basicLocation -> "基础档案·库位";
            case productSuitPart -> "产品档案·套装部位档案";
            case productSizePart -> "产品档案·尺寸部位档案";
            case productSizePartCategory -> "产品档案·尺寸部位分类";
            case productCraft -> "产品档案·工艺说明";
            case productCraftCategory -> "产品档案·工艺说明分类";
            case productItemRoute -> "基础档案·款工艺路线";
            case apsNode -> "排产档案·生产节点";
            case apsWorkflow -> "排产档案·生产流程";
            case apsPeriod -> "排产档案·生产周期";
            case materialControl -> "档案·物料超数控制";
            default -> title;
        };
    }

    public boolean projection() { return !source.equals(name()); }
    public boolean original() { return this==productItem || this==materialItem || this==materialAccessory; }
    /**
     * 判断是否为排产档案三档之一，供通用写入限制与字段写权分派共用。
     *
     * 执行流程：步骤一 -> 匹配生产节点、生产流程或生产周期枚举值 -> 步骤二 -> 返回是否属于排产档案。
     *
     * @return 属于排产档案返回 true，否则返回 false
     */
    public boolean aps() {
        return this == apsNode || this == apsWorkflow || this == apsPeriod;
    }
    /** 历史三档案保留原有授权键，其他模块与同页分类分别授权。 */
    public String webhookPermission() {
        if (projection()) throw new IllegalArgumentException("投影只允许从来源单操作");
        return original() ? prefix+"webhook" : "design:"+name()+":webhook";
    }

    /**
     * 执行流程：排除投影与不支持别名的模块 -> 三个原档案使用独立路由，其余按实际资源定位 -> 返回目标接口键。
     * @param alias 是否为仅发送主键的兼容别名通知
     * @return 开放目录中此资源的通知操作
     */
    String webhookRoute(boolean alias) {
        // 投影和缺少兼容操作的模块都不允许借用其他资源的开放授权。
        if (projection() || (alias && !original())) throw new IllegalArgumentException("该模块不支持此通知");
        // 仅允许枚举中登记的资源，不能接受客户端提供的任意路径。
        String path = switch (this) {
            case productItem -> "product/item";
            case materialItem -> "material/item";
            case materialAccessory -> "material/accessory";
            default -> "pageFields/" + name();
        };
        return "POST /openapi/" + path + (alias ? "/{id}/webhook" : "/webhook-events");
    }
    public String queryPermission() { return this==supplyInventory ? "supply:inbound:inventory" : prefix+"query"; }
    public String updatePermission() { return prefix+(this==productItemRoute ? "save" : "update"); }
    public SupplyKind supply() { return "supply_record".equals(table) ? SupplyKind.valueOf(kind) : null; }
    public DataScopeTypeEnum scope() { return supply()==null ? scope : supply().scope; }
}
