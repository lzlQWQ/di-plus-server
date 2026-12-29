-- .90 升级前和升级后首次授权前各运行一次。先停写并核对备份，异常即停。
-- 本批无新增数据范围键，role_scopes、direct_scopes 固定为 0。原授权另与备份核对。
-- 1. 首尾编号不变，baseline 为 1。occupied_keys 和 block_size 由 0 变为 60，其余项始终为 0。
WITH start_menu AS (
    SELECT COALESCE(MIN(CASE WHEN api_perms='order:materialplan:confirm' THEN id END)-1,MAX(id),0) AS last_id FROM menu
)
SELECT m.last_id+1 AS first_id,m.last_id+60 AS last_id,
       (SELECT COUNT(*) FROM menu WHERE menu_no='BUSINESS_AUTOMATION' AND menu_type=2 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
          AND path='/business/automation/list' AND component='/business/automation/list.vue'
          AND (SELECT COUNT(*) FROM menu page JOIN menu b ON page.id=b.parent_id AND b.context_menu_id=page.id
               WHERE page.menu_no='MPS_ORDER' AND page.menu_type=2 AND page.path='/business/mps/order/list'
                 AND page.deleted=0 AND page.disabled_flag=0 AND page.visible_flag=1
                 AND b.api_perms='mps:order:suit' AND b.web_perms='mps:order:suit'
                 AND b.menu_type=3 AND b.perms_type=1 AND b.deleted=0 AND b.disabled_flag=0 AND b.visible_flag=1)=1) AS baseline,
       (SELECT COUNT(*) FROM menu WHERE CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(order:materialplan:confirm|order:materialplan:unconfirm|order:materialplan:autoConfirm|product:item:confirmMaterial|product:item:unconfirmMaterial|sales:order:submit|sales:order:withdraw|sales:order:approveStyle|sales:order:unapproveStyle|sales:order:finance)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(sales:order:unfinance|sales:order:closeLine|sales:order:reopenLine|sales:order:financeStyle|sales:order:unfinanceStyle|sample:quote:revoke|sample:order:revoke|sample:schedule:revoke|sample:review:revoke|sample:review:exportEvidence)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(sample:loan:revoke|sample:progress:revoke|sample:capacity:revoke|sample:wage:revoke|cooperation:material:transfer|mps:order:batch|mps:order:color|mps:order:importDocument|mps:order:syncClose|order:productionorder:autoClose)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(product:price:batchUpdate|material:pricing:submit|material:pricing:withdraw|material:pricing:unapprove|material:pricing:finance|material:pricing:unfinance|material:pricing:sync|material:pricing:unsync|material:pricing:importPrice|material:pricing:refreshColor)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(supply:hold:allot|supply:hold:reverseAllot|supply:transit:allot|supply:transit:reverseAllot|supply:inbound:autoAllot|quality:finished:print|order:fabricpurchase:submit|order:fabricpurchase:withdraw|order:fabricpurchase:recheck|order:fabricpurchase:unrecheck)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(order:fabricpurchase:factoryFinance|order:fabricpurchase:unfactoryFinance|order:fabricpurchase:reprice|order:accessorypurchase:submit|order:accessorypurchase:withdraw|order:accessorypurchase:recheck|order:accessorypurchase:unrecheck|order:accessorypurchase:factoryFinance|order:accessorypurchase:unfactoryFinance|order:accessorypurchase:reprice)[[:space:]]*(,|$)') AS occupied_keys,
       (SELECT COUNT(*) FROM menu WHERE id BETWEEN m.last_id+1 AND m.last_id+60) AS block_size,
       (SELECT COUNT(*) FROM menu WHERE id NOT BETWEEN m.last_id+1 AND m.last_id+60 AND (parent_id BETWEEN m.last_id+1 AND m.last_id+60 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+60)) AS stray_links,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+60) AS role_grants,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+60) AS direct_grants,
       (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND (resource_code IN ('productMaterialConfirmation')
              OR (resource_code='accessoryPurchase' AND field_code IN ('factoryFinancedAt','recheckedAt'))
              OR (resource_code='automation' AND field_code IN ('ext_imsOrderSubmit','ext_mateLossRange','ext_matePriceCheckUseFinanceCheck','ext_mateProcessQtyIsOver','ext_mateProcessQtyIsOverAccessLimit','ext_mateProcessQtyIsOverAccessPercent','ext_mateProcessQtyIsOverFabricLimit','ext_mateProcessQtyIsOverFabricPercent','ext_orderAutoClose','ext_orderAutoCloseRatio','ext_orderAutoCloseType','ext_orderBomConfirmState','ext_orderBomCreate','ext_orderBomReserveScope','ext_orderGenMpsByColor','ext_orderSyncClose','ext_orderTypeBomCreate','ext_purchaseDefaultPrice','ext_purchaseRecheck','ext_wmsMatePriceCheckSync','ext_wmsPriceSubmit','ext_wmsPurFactoryFinanceCheck','ext_wmsPurUseSubmit'))
              OR (resource_code='cooperationMaterial' AND field_code IN ('productionId','sourceBomId'))
              OR (resource_code='cooperationMaterialCreate' AND field_code IN ('productionId','sourceBomId'))
              OR (resource_code='fabricPurchase' AND field_code IN ('factoryFinancedAt','recheckedAt'))
              OR (resource_code='finishedInspection' AND field_code IN ('approvedAt','approvedName','inspectionStage','majorDefects','majorQty','minorDefects','minorQty','negativeTolerance','sampleId','sampleLineId','sampleNo','washActual','washStandard'))
              OR (resource_code='finishedInspectionCreate' AND field_code IN ('inspectionStage','majorDefects','majorQty','minorDefects','minorQty','sampleId','sampleLineId','washActual'))
              OR (resource_code='materialPlan' AND field_code IN ('confirmationRequired','partialApproved'))
              OR (resource_code='materialPlanLine' AND field_code IN ('approved','confirmed','mateSource','spareFlag'))
              OR (resource_code='materialPricing' AND field_code IN ('categoryId','fixedLoss','maxQty'))
              OR (resource_code='materialPricingCreate' AND field_code IN ('categoryId','fixedLoss','maxQty'))
              OR (resource_code='productionOrderBom' AND field_code IN ('mateSource','spareFlag'))
              OR (resource_code='productionOrderBomCreate' AND field_code IN ('mateSource','spareFlag'))
              OR (resource_code='qualityPlan' AND field_code IN ('brandId','categoryId'))
              OR (resource_code='qualityPlanCreate' AND field_code IN ('brandId','categoryId'))
              OR (resource_code='salesOrder' AND field_code IN ('financeApproved','lineClosed','styleApproved','styleFinanceApproved'))
              OR (resource_code='stockSafety' AND field_code IN ('color','spec'))
              OR (resource_code='stockSafetyCreate' AND field_code IN ('color','spec'))
              OR (resource_code='supplyAccessoryQuality' AND field_code IN ('levelAccepted','levelActual','levelValues'))
              OR (resource_code='supplyAccessoryQualityCreate' AND field_code IN ('levelAccepted','levelActual','levelValues'))
              OR (resource_code='supplyFabricQuality' AND field_code IN ('colorLight','edgeDifference','endDifference','handFeel','inputUnit','inspectionLevel','levelAccepted','levelActual','levelValues','rateMode','rollRate','skew','supplierMeasured','supplierUnit'))
              OR (resource_code='supplyFabricQualityCreate' AND field_code IN ('colorLight','edgeDifference','endDifference','handFeel','inputUnit','inspectionLevel','levelAccepted','levelActual','levelValues','rateMode','rollRate','skew','supplierMeasured','supplierUnit')))) AS role_fields,
       (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND (resource_code IN ('productMaterialConfirmation')
              OR (resource_code='accessoryPurchase' AND field_code IN ('factoryFinancedAt','recheckedAt'))
              OR (resource_code='automation' AND field_code IN ('ext_imsOrderSubmit','ext_mateLossRange','ext_matePriceCheckUseFinanceCheck','ext_mateProcessQtyIsOver','ext_mateProcessQtyIsOverAccessLimit','ext_mateProcessQtyIsOverAccessPercent','ext_mateProcessQtyIsOverFabricLimit','ext_mateProcessQtyIsOverFabricPercent','ext_orderAutoClose','ext_orderAutoCloseRatio','ext_orderAutoCloseType','ext_orderBomConfirmState','ext_orderBomCreate','ext_orderBomReserveScope','ext_orderGenMpsByColor','ext_orderSyncClose','ext_orderTypeBomCreate','ext_purchaseDefaultPrice','ext_purchaseRecheck','ext_wmsMatePriceCheckSync','ext_wmsPriceSubmit','ext_wmsPurFactoryFinanceCheck','ext_wmsPurUseSubmit'))
              OR (resource_code='cooperationMaterial' AND field_code IN ('productionId','sourceBomId'))
              OR (resource_code='cooperationMaterialCreate' AND field_code IN ('productionId','sourceBomId'))
              OR (resource_code='fabricPurchase' AND field_code IN ('factoryFinancedAt','recheckedAt'))
              OR (resource_code='finishedInspection' AND field_code IN ('approvedAt','approvedName','inspectionStage','majorDefects','majorQty','minorDefects','minorQty','negativeTolerance','sampleId','sampleLineId','sampleNo','washActual','washStandard'))
              OR (resource_code='finishedInspectionCreate' AND field_code IN ('inspectionStage','majorDefects','majorQty','minorDefects','minorQty','sampleId','sampleLineId','washActual'))
              OR (resource_code='materialPlan' AND field_code IN ('confirmationRequired','partialApproved'))
              OR (resource_code='materialPlanLine' AND field_code IN ('approved','confirmed','mateSource','spareFlag'))
              OR (resource_code='materialPricing' AND field_code IN ('categoryId','fixedLoss','maxQty'))
              OR (resource_code='materialPricingCreate' AND field_code IN ('categoryId','fixedLoss','maxQty'))
              OR (resource_code='productionOrderBom' AND field_code IN ('mateSource','spareFlag'))
              OR (resource_code='productionOrderBomCreate' AND field_code IN ('mateSource','spareFlag'))
              OR (resource_code='qualityPlan' AND field_code IN ('brandId','categoryId'))
              OR (resource_code='qualityPlanCreate' AND field_code IN ('brandId','categoryId'))
              OR (resource_code='salesOrder' AND field_code IN ('financeApproved','lineClosed','styleApproved','styleFinanceApproved'))
              OR (resource_code='stockSafety' AND field_code IN ('color','spec'))
              OR (resource_code='stockSafetyCreate' AND field_code IN ('color','spec'))
              OR (resource_code='supplyAccessoryQuality' AND field_code IN ('levelAccepted','levelActual','levelValues'))
              OR (resource_code='supplyAccessoryQualityCreate' AND field_code IN ('levelAccepted','levelActual','levelValues'))
              OR (resource_code='supplyFabricQuality' AND field_code IN ('colorLight','edgeDifference','endDifference','handFeel','inputUnit','inspectionLevel','levelAccepted','levelActual','levelValues','rateMode','rollRate','skew','supplierMeasured','supplierUnit'))
              OR (resource_code='supplyFabricQualityCreate' AND field_code IN ('colorLight','edgeDifference','endDifference','handFeel','inputUnit','inspectionLevel','levelAccepted','levelActual','levelValues','rateMode','rollRate','skew','supplierMeasured','supplierUnit')))) AS direct_fields,
       0 AS role_scopes,
       0 AS direct_scopes,
       (SELECT COUNT(*) FROM open_endpoint WHERE route IN (
              'GET /admin/order/production-order/bom/import-template',
              'GET /admin/order/production-order/{id}/print',
              'GET /admin/sample/capacity/{id}/history',
              'GET /admin/sample/loan/{id}/history',
              'GET /admin/sample/order/{id}/history',
              'GET /admin/sample/progress/{id}/history',
              'GET /admin/sample/quote/{id}/history',
              'GET /admin/sample/review/{id}/evidence-export',
              'GET /admin/sample/review/{id}/history',
              'GET /admin/sample/schedule/{id}/history',
              'GET /admin/sample/wage/{id}/history',
              'GET /openapi/order/production-order/bom/import-template',
              'GET /openapi/order/production-order/{id}/print',
              'GET /openapi/sample/capacity/{id}/history',
              'GET /openapi/sample/loan/{id}/history',
              'GET /openapi/sample/order/{id}/history',
              'GET /openapi/sample/progress/{id}/history',
              'GET /openapi/sample/quote/{id}/history',
              'GET /openapi/sample/review/{id}/evidence-export',
              'GET /openapi/sample/review/{id}/history',
              'GET /openapi/sample/schedule/{id}/history',
              'GET /openapi/sample/wage/{id}/history',
              'POST /admin/order/accessory-requisition/purchases',
              'POST /admin/order/fabric-requisition/purchases',
              'POST /admin/order/production-order/bom/imports',
              'POST /admin/order/production-order/bom/imports/excel',
              'POST /admin/sales/order/approveStyle',
              'POST /admin/sales/order/closeLine',
              'POST /admin/sales/order/financeStyle',
              'POST /admin/sales/order/reopenLine',
              'POST /admin/sales/order/transitions/finance',
              'POST /admin/sales/order/transitions/submit',
              'POST /admin/sales/order/transitions/unfinance',
              'POST /admin/sales/order/transitions/withdraw',
              'POST /admin/sales/order/unapproveStyle',
              'POST /admin/sales/order/unfinanceStyle',
              'POST /admin/sample/capacity/transitions/revoke',
              'POST /admin/sample/loan/transitions/revoke',
              'POST /admin/sample/order/transitions/revoke',
              'POST /admin/sample/progress/transitions/revoke',
              'POST /admin/sample/quote/transitions/revoke',
              'POST /admin/sample/review/transitions/revoke',
              'POST /admin/sample/schedule/transitions/revoke',
              'POST /admin/sample/wage/transitions/revoke',
              'POST /admin/supply/AccessoryQuality/inspection-approvals',
              'POST /admin/supply/FabricQuality/inspection-approvals',
              'POST /admin/supply/Hold/batches',
              'POST /admin/supply/Hold/reservation-transitions/approve',
              'POST /admin/supply/Hold/reservation-transitions/reverse',
              'POST /admin/supply/Hold/reservation-transitions/void',
              'POST /admin/supply/Transit/batches',
              'POST /admin/supply/Transit/reservation-transitions/approve',
              'POST /admin/supply/Transit/reservation-transitions/reverse',
              'POST /admin/supply/Transit/reservation-transitions/void',
              'POST /openapi/order/accessory-requisition/purchases',
              'POST /openapi/order/fabric-requisition/purchases',
              'POST /openapi/order/production-order/bom/imports',
              'POST /openapi/order/production-order/bom/imports/excel',
              'POST /openapi/sales/order/approveStyle',
              'POST /openapi/sales/order/closeLine',
              'POST /openapi/sales/order/financeStyle',
              'POST /openapi/sales/order/reopenLine',
              'POST /openapi/sales/order/transitions/finance',
              'POST /openapi/sales/order/transitions/submit',
              'POST /openapi/sales/order/transitions/unfinance',
              'POST /openapi/sales/order/transitions/withdraw',
              'POST /openapi/sales/order/unapproveStyle',
              'POST /openapi/sales/order/unfinanceStyle',
              'POST /openapi/sample/capacity/transitions/revoke',
              'POST /openapi/sample/loan/transitions/revoke',
              'POST /openapi/sample/order/transitions/revoke',
              'POST /openapi/sample/progress/transitions/revoke',
              'POST /openapi/sample/quote/transitions/revoke',
              'POST /openapi/sample/review/transitions/revoke',
              'POST /openapi/sample/schedule/transitions/revoke',
              'POST /openapi/sample/wage/transitions/revoke',
              'POST /openapi/supply/AccessoryQuality/inspection-approvals',
              'POST /openapi/supply/FabricQuality/inspection-approvals',
              'POST /openapi/supply/Hold/batches',
              'POST /openapi/supply/Hold/reservation-transitions/approve',
              'POST /openapi/supply/Hold/reservation-transitions/reverse',
              'POST /openapi/supply/Hold/reservation-transitions/void',
              'POST /openapi/supply/Transit/batches',
              'POST /openapi/supply/Transit/reservation-transitions/approve',
              'POST /openapi/supply/Transit/reservation-transitions/reverse',
              'POST /openapi/supply/Transit/reservation-transitions/void',
              'PUT /admin/order/material-plan/confirm',
              'PUT /admin/order/material-plan/unconfirm',
              'PUT /admin/order/task/batch/completions',
              'PUT /admin/order/task/batch/receipts',
              'PUT /admin/order/task/batch/reminders',
              'PUT /admin/product/item/material/confirm',
              'PUT /admin/product/item/material/unconfirm',
              'PUT /openapi/order/material-plan/confirm',
              'PUT /openapi/order/material-plan/unconfirm',
              'PUT /openapi/order/task/batch/completions',
              'PUT /openapi/order/task/batch/receipts',
              'PUT /openapi/order/task/batch/reminders',
              'PUT /openapi/product/item/material/confirm',
              'PUT /openapi/product/item/material/unconfirm')) AS endpoint_grants
FROM start_menu m;

-- 2. 共 60 行。prerequisites 恒为 1。occupied_slots 和 valid_count 都应从 0 变为 1。
-- 原菜单、布局和人员及应用权限另与升级前备份逐项比对。已有人为授权的环境按原记录核对，不自动清理。
WITH expected AS (
    SELECT CONVERT(node_key USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS node_key,
           CONVERT(anchor_key USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS anchor_key,
           CONVERT(parent_key USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS parent_key,
           CONVERT(title USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS title,
           seq,
           kind,
           CONVERT(route USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS route,
           CONVERT(glyph USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS glyph,
           step_id
    FROM (VALUES
        ROW('order:materialplan:confirm','MATERIAL_PLAN','MATERIAL_PLAN','确认备料',35,3,'','',0),
        ROW('order:materialplan:unconfirm','MATERIAL_PLAN','MATERIAL_PLAN','取消确认备料',36,3,'','',1),
        ROW('order:materialplan:autoConfirm','MATERIAL_PLAN','MATERIAL_PLAN','自动确认备料',37,3,'','',2),
        ROW('product:item:confirmMaterial','PRODUCT_ITEM','PRODUCT_ITEM','用料确认',34,3,'','',3),
        ROW('product:item:unconfirmMaterial','PRODUCT_ITEM','PRODUCT_ITEM','用料反确认',35,3,'','',4),
        ROW('sales:order:submit','SALES_ORDER','SALES_ORDER','提交',34,3,'','',5),
        ROW('sales:order:withdraw','SALES_ORDER','SALES_ORDER','撤回',35,3,'','',6),
        ROW('sales:order:approveStyle','SALES_ORDER','SALES_ORDER','按款审核',36,3,'','',7),
        ROW('sales:order:unapproveStyle','SALES_ORDER','SALES_ORDER','按款撤审',37,3,'','',8),
        ROW('sales:order:finance','SALES_ORDER','SALES_ORDER','财审',38,3,'','',9),
        ROW('sales:order:unfinance','SALES_ORDER','SALES_ORDER','撤销财审',39,3,'','',10),
        ROW('sales:order:closeLine','SALES_ORDER','SALES_ORDER','关闭明细',40,3,'','',11),
        ROW('sales:order:reopenLine','SALES_ORDER','SALES_ORDER','恢复明细',41,3,'','',12),
        ROW('sales:order:financeStyle','SALES_ORDER','SALES_ORDER','按款财审',42,3,'','',13),
        ROW('sales:order:unfinanceStyle','SALES_ORDER','SALES_ORDER','按款撤销财审',43,3,'','',14),
        ROW('sample:quote:revoke','SAMPLE_QUOTE','SAMPLE_QUOTE','撤审',12,3,'','',15),
        ROW('sample:order:revoke','SAMPLE_ORDER','SAMPLE_ORDER','撤审',12,3,'','',16),
        ROW('sample:schedule:revoke','SAMPLE_SCHEDULE','SAMPLE_SCHEDULE','撤审',12,3,'','',17),
        ROW('sample:review:revoke','SAMPLE_REVIEW','SAMPLE_REVIEW','撤审',12,3,'','',18),
        ROW('sample:review:exportEvidence','SAMPLE_REVIEW','SAMPLE_REVIEW','导出带图评审',13,3,'','',19),
        ROW('sample:loan:revoke','SAMPLE_LOAN','SAMPLE_LOAN','撤审',12,3,'','',20),
        ROW('sample:progress:revoke','SAMPLE_PROGRESS','SAMPLE_PROGRESS','撤审',12,3,'','',21),
        ROW('sample:capacity:revoke','SAMPLE_CAPACITY','SAMPLE_CAPACITY','撤审',12,3,'','',22),
        ROW('sample:wage:revoke','SAMPLE_WAGE','SAMPLE_WAGE','撤审',12,3,'','',23),
        ROW('cooperation:material:transfer','COOPERATION_MATERIAL','COOPERATION_MATERIAL','生产订单BOM转入',10,3,'','',24),
        ROW('mps:order:batch','MPS_ORDER','MPS_ORDER','批量下达',24,3,'','',25),
        ROW('mps:order:color','MPS_ORDER','MPS_ORDER','按色下达',25,3,'','',26),
        ROW('mps:order:importDocument','MPS_ORDER','MPS_ORDER','整单导入',26,3,'','',27),
        ROW('mps:order:syncClose','MPS_ORDER','MPS_ORDER','同步制单结案',27,3,'','',28),
        ROW('order:productionorder:autoClose','PRODUCTION_ORDER','PRODUCTION_ORDER','自动结案',30,3,'','',29),
        ROW('product:price:batchUpdate','PRODUCT_PRICE','PRODUCT_PRICE','批量调价',14,3,'','',30),
        ROW('material:pricing:submit','MATERIAL_PRICING','MATERIAL_PRICING','提交报价',10,3,'','',31),
        ROW('material:pricing:withdraw','MATERIAL_PRICING','MATERIAL_PRICING','撤回报价',11,3,'','',32),
        ROW('material:pricing:unapprove','MATERIAL_PRICING','MATERIAL_PRICING','撤审报价',12,3,'','',33),
        ROW('material:pricing:finance','MATERIAL_PRICING','MATERIAL_PRICING','财审报价',13,3,'','',34),
        ROW('material:pricing:unfinance','MATERIAL_PRICING','MATERIAL_PRICING','撤销财审',14,3,'','',35),
        ROW('material:pricing:sync','MATERIAL_PRICING','MATERIAL_PRICING','同步采购价',15,3,'','',36),
        ROW('material:pricing:unsync','MATERIAL_PRICING','MATERIAL_PRICING','撤销同步',16,3,'','',37),
        ROW('material:pricing:importPrice','MATERIAL_PRICING','MATERIAL_PRICING','批量引价',17,3,'','',38),
        ROW('material:pricing:refreshColor','MATERIAL_PRICING','MATERIAL_PRICING','刷新供方颜色',18,3,'','',39),
        ROW('supply:hold:allot','SUPPLY_HOLD','SUPPLY_HOLD','同仓预留转拨',10,3,'','',40),
        ROW('supply:hold:reverseAllot','SUPPLY_HOLD','SUPPLY_HOLD','反拨预留',11,3,'','',41),
        ROW('supply:transit:allot','SUPPLY_TRANSIT','SUPPLY_TRANSIT','在途转拨',10,3,'','',42),
        ROW('supply:transit:reverseAllot','SUPPLY_TRANSIT','SUPPLY_TRANSIT','反拨在途',11,3,'','',43),
        ROW('supply:inbound:autoAllot','SUPPLY_INBOUND','SUPPLY_INBOUND','自动转拨在途',10,3,'','',44),
        ROW('quality:finished:print','FINISHED_INSPECTION','FINISHED_INSPECTION','打印',11,3,'','',45),
        ROW('order:fabricpurchase:submit','FABRIC_PURCHASE','FABRIC_PURCHASE','提交',33,3,'','',46),
        ROW('order:fabricpurchase:withdraw','FABRIC_PURCHASE','FABRIC_PURCHASE','撤回',34,3,'','',47),
        ROW('order:fabricpurchase:recheck','FABRIC_PURCHASE','FABRIC_PURCHASE','复审',35,3,'','',48),
        ROW('order:fabricpurchase:unrecheck','FABRIC_PURCHASE','FABRIC_PURCHASE','撤销复审',36,3,'','',49),
        ROW('order:fabricpurchase:factoryFinance','FABRIC_PURCHASE','FABRIC_PURCHASE','工厂财审',37,3,'','',50),
        ROW('order:fabricpurchase:unfactoryFinance','FABRIC_PURCHASE','FABRIC_PURCHASE','撤销工厂财审',38,3,'','',51),
        ROW('order:fabricpurchase:reprice','FABRIC_PURCHASE','FABRIC_PURCHASE','审后调价',39,3,'','',52),
        ROW('order:accessorypurchase:submit','ACCESSORY_PURCHASE','ACCESSORY_PURCHASE','提交',33,3,'','',53),
        ROW('order:accessorypurchase:withdraw','ACCESSORY_PURCHASE','ACCESSORY_PURCHASE','撤回',34,3,'','',54),
        ROW('order:accessorypurchase:recheck','ACCESSORY_PURCHASE','ACCESSORY_PURCHASE','复审',35,3,'','',55),
        ROW('order:accessorypurchase:unrecheck','ACCESSORY_PURCHASE','ACCESSORY_PURCHASE','撤销复审',36,3,'','',56),
        ROW('order:accessorypurchase:factoryFinance','ACCESSORY_PURCHASE','ACCESSORY_PURCHASE','工厂财审',37,3,'','',57),
        ROW('order:accessorypurchase:unfactoryFinance','ACCESSORY_PURCHASE','ACCESSORY_PURCHASE','撤销工厂财审',38,3,'','',58),
        ROW('order:accessorypurchase:reprice','ACCESSORY_PURCHASE','ACCESSORY_PURCHASE','审后调价',39,3,'','',59)
    ) AS items(node_key,anchor_key,parent_key,title,seq,kind,route,glyph,step_id)
), anchors AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           kind,
           CONVERT(route USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS route,
           CONVERT(query_perm USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS query_perm
    FROM (VALUES
        ROW('MATERIAL_PLAN',2,'/business/order/material-plan/list','order:materialplan:query'),
        ROW('PRODUCT_ITEM',2,'/business/product/item/list','product:item:query'),
        ROW('SALES_ORDER',2,'/business/sales/order/list','sales:order:query'),
        ROW('SAMPLE_QUOTE',2,'/business/sample/quote/list','sample:quote:query'),
        ROW('SAMPLE_ORDER',2,'/business/sample/order/list','sample:order:query'),
        ROW('SAMPLE_SCHEDULE',2,'/business/sample/schedule/list','sample:schedule:query'),
        ROW('SAMPLE_REVIEW',2,'/business/sample/review/list','sample:review:query'),
        ROW('SAMPLE_LOAN',2,'/business/sample/loan/list','sample:loan:query'),
        ROW('SAMPLE_PROGRESS',2,'/business/sample/progress/list','sample:progress:query'),
        ROW('SAMPLE_CAPACITY',2,'/business/sample/capacity/list','sample:capacity:query'),
        ROW('SAMPLE_WAGE',2,'/business/sample/wage/list','sample:wage:query'),
        ROW('COOPERATION_MATERIAL',2,'/business/cooperation/material/list','cooperation:material:query'),
        ROW('MPS_ORDER',2,'/business/mps/order/list','mps:order:query'),
        ROW('PRODUCTION_ORDER',2,'/business/order/production-order/list','order:productionorder:query'),
        ROW('PRODUCT_PRICE',2,'/business/product/price/list','product:price:query'),
        ROW('MATERIAL_PRICING',2,'/business/material/pricing/list','material:pricing:query'),
        ROW('SUPPLY_HOLD',2,'/business/supply/hold/list','supply:hold:query'),
        ROW('SUPPLY_TRANSIT',2,'/business/supply/transit/list','supply:transit:query'),
        ROW('SUPPLY_INBOUND',2,'/business/supply/inbound/list','supply:inbound:query'),
        ROW('FINISHED_INSPECTION',2,'/business/quality/finished/list','quality:finished:query'),
        ROW('FABRIC_PURCHASE',2,'/business/order/fabric-purchase/list','order:fabricpurchase:query'),
        ROW('ACCESSORY_PURCHASE',2,'/business/order/accessory-purchase/list','order:accessorypurchase:query')
    ) AS items(page_no,kind,route,query_perm)
), existing AS (
    SELECT r.page_no,COUNT(p.id) AS matches_count
    FROM anchors r LEFT JOIN menu p ON p.menu_no=r.page_no AND p.menu_type=r.kind AND p.disabled_flag=0
        AND p.visible_flag=1 AND p.deleted=0
        AND (r.kind=1 OR (p.path=r.route AND p.component=CONCAT(r.route,'.vue')
            AND (SELECT COUNT(*) FROM menu a WHERE a.parent_id=p.id AND a.context_menu_id=p.id
              AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
              AND a.api_perms=r.query_perm AND a.web_perms=a.api_perms)=1))
    GROUP BY r.page_no
)
SELECT e.node_key,MAX(x.matches_count) AS prerequisites,COUNT(a.id) AS occupied_slots,
       COUNT(CASE WHEN a.id=h.id+e.step_id AND a.menu_type=e.kind AND a.perms_type=1
          AND a.visible_flag=1 AND a.disabled_flag=0 AND a.menu_name=e.title AND a.sort=e.seq
          AND ((e.kind=3 AND a.menu_no='' AND a.context_menu_id=p.id AND a.api_perms=e.node_key AND a.web_perms=e.node_key)
            OR (e.kind=2 AND a.menu_no=e.node_key AND a.path=e.route AND a.component=CONCAT(e.route,'.vue')
                AND a.icon=e.glyph AND a.api_perms IS NULL AND a.web_perms IS NULL AND a.context_menu_id IS NULL))
          THEN 1 END) AS valid_count
FROM expected e JOIN existing x ON x.page_no=e.anchor_key
LEFT JOIN menu h ON h.api_perms='order:materialplan:confirm' AND h.deleted=0
LEFT JOIN menu p ON p.menu_no=e.parent_key AND p.menu_type=e.kind-1 AND p.deleted=0 AND p.visible_flag=1 AND p.disabled_flag=0
LEFT JOIN menu a ON a.parent_id=p.id AND a.deleted=0 AND (a.sort=e.seq OR a.menu_name=e.title)
GROUP BY e.node_key ORDER BY MIN(e.step_id);
