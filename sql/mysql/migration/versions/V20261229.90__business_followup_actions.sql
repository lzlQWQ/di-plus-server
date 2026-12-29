-- V20261229.90 依赖 V20261228.101 和本次业务结构。追加 0 页和 60 个操作。
-- 停写并备份，先执行 checks/业务补齐_菜单核对.sql。同一连接、严格模式，出错立即停止并回滚。
-- 本脚本只新增菜单，不覆盖旧菜单，不调整已有排序，不授予角色、个人或开放应用权限。
START TRANSACTION;
SET @m_material_plan = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MATERIAL_PLAN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/order/material-plan/list' AND p.component='/business/order/material-plan/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='order:materialplan:query' AND a.web_perms=a.api_perms);
SET @m_product_item = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_ITEM' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/item/list' AND p.component='/business/product/item/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:item:query' AND a.web_perms=a.api_perms);
SET @m_sales_order = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SALES_ORDER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sales/order/list' AND p.component='/business/sales/order/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sales:order:query' AND a.web_perms=a.api_perms);
SET @m_sample_quote = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_QUOTE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/quote/list' AND p.component='/business/sample/quote/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:quote:query' AND a.web_perms=a.api_perms);
SET @m_sample_order = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_ORDER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/order/list' AND p.component='/business/sample/order/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:order:query' AND a.web_perms=a.api_perms);
SET @m_sample_schedule = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_SCHEDULE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/schedule/list' AND p.component='/business/sample/schedule/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:schedule:query' AND a.web_perms=a.api_perms);
SET @m_sample_review = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_REVIEW' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/review/list' AND p.component='/business/sample/review/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:review:query' AND a.web_perms=a.api_perms);
SET @m_sample_loan = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_LOAN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/loan/list' AND p.component='/business/sample/loan/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:loan:query' AND a.web_perms=a.api_perms);
SET @m_sample_progress = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_PROGRESS' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/progress/list' AND p.component='/business/sample/progress/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:progress:query' AND a.web_perms=a.api_perms);
SET @m_sample_capacity = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_CAPACITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/capacity/list' AND p.component='/business/sample/capacity/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:capacity:query' AND a.web_perms=a.api_perms);
SET @m_sample_wage = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_WAGE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/wage/list' AND p.component='/business/sample/wage/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:wage:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_material = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_MATERIAL' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/material/list' AND p.component='/business/cooperation/material/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:material:query' AND a.web_perms=a.api_perms);
SET @m_mps_order = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MPS_ORDER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/mps/order/list' AND p.component='/business/mps/order/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='mps:order:query' AND a.web_perms=a.api_perms);
SET @m_production_order = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCTION_ORDER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/order/production-order/list' AND p.component='/business/order/production-order/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='order:productionorder:query' AND a.web_perms=a.api_perms);
SET @m_product_price = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_PRICE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/price/list' AND p.component='/business/product/price/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:price:query' AND a.web_perms=a.api_perms);
SET @m_material_pricing = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MATERIAL_PRICING' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/material/pricing/list' AND p.component='/business/material/pricing/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='material:pricing:query' AND a.web_perms=a.api_perms);
SET @m_supply_hold = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_HOLD' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/hold/list' AND p.component='/business/supply/hold/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:hold:query' AND a.web_perms=a.api_perms);
SET @m_supply_transit = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_TRANSIT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/transit/list' AND p.component='/business/supply/transit/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:transit:query' AND a.web_perms=a.api_perms);
SET @m_supply_inbound = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_INBOUND' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/inbound/list' AND p.component='/business/supply/inbound/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:inbound:query' AND a.web_perms=a.api_perms);
SET @m_finished_inspection = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FINISHED_INSPECTION' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/quality/finished/list' AND p.component='/business/quality/finished/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='quality:finished:query' AND a.web_perms=a.api_perms);
SET @m_fabric_purchase = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FABRIC_PURCHASE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/order/fabric-purchase/list' AND p.component='/business/order/fabric-purchase/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='order:fabricpurchase:query' AND a.web_perms=a.api_perms);
SET @m_accessory_purchase = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='ACCESSORY_PURCHASE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/order/accessory-purchase/list' AND p.component='/business/order/accessory-purchase/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='order:accessorypurchase:query' AND a.web_perms=a.api_perms);

-- 缺少前置、重放、同名同位或发现残留授权时，主键取空，首条插入失败。
SET @menu_id = (
    SELECT m.last_id FROM (
        SELECT COALESCE(MAX(id),0) AS last_id,COUNT(CASE WHEN CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(order:materialplan:confirm|order:materialplan:unconfirm|order:materialplan:autoConfirm|product:item:confirmMaterial|product:item:unconfirmMaterial|sales:order:submit|sales:order:withdraw|sales:order:approveStyle|sales:order:unapproveStyle|sales:order:finance)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(sales:order:unfinance|sales:order:closeLine|sales:order:reopenLine|sales:order:financeStyle|sales:order:unfinanceStyle|sample:quote:revoke|sample:order:revoke|sample:schedule:revoke|sample:review:revoke|sample:review:exportEvidence)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(sample:loan:revoke|sample:progress:revoke|sample:capacity:revoke|sample:wage:revoke|cooperation:material:transfer|mps:order:batch|mps:order:color|mps:order:importDocument|mps:order:syncClose|order:productionorder:autoClose)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(product:price:batchUpdate|material:pricing:submit|material:pricing:withdraw|material:pricing:unapprove|material:pricing:finance|material:pricing:unfinance|material:pricing:sync|material:pricing:unsync|material:pricing:importPrice|material:pricing:refreshColor)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(supply:hold:allot|supply:hold:reverseAllot|supply:transit:allot|supply:transit:reverseAllot|supply:inbound:autoAllot|quality:finished:print|order:fabricpurchase:submit|order:fabricpurchase:withdraw|order:fabricpurchase:recheck|order:fabricpurchase:unrecheck)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(order:fabricpurchase:factoryFinance|order:fabricpurchase:unfactoryFinance|order:fabricpurchase:reprice|order:accessorypurchase:submit|order:accessorypurchase:withdraw|order:accessorypurchase:recheck|order:accessorypurchase:unrecheck|order:accessorypurchase:factoryFinance|order:accessorypurchase:unfactoryFinance|order:accessorypurchase:reprice)[[:space:]]*(,|$)' THEN 1 END) AS conflicts
        FROM menu
    ) m
    WHERE m.conflicts=0
      AND (SELECT COUNT(*) FROM menu WHERE menu_no='BUSINESS_AUTOMATION' AND menu_type=2 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
          AND path='/business/automation/list' AND component='/business/automation/list.vue'
          AND (SELECT COUNT(*) FROM menu page JOIN menu b ON page.id=b.parent_id AND b.context_menu_id=page.id
               WHERE page.menu_no='MPS_ORDER' AND page.menu_type=2 AND page.path='/business/mps/order/list'
                 AND page.deleted=0 AND page.disabled_flag=0 AND page.visible_flag=1
                 AND b.api_perms='mps:order:suit' AND b.web_perms='mps:order:suit'
                 AND b.menu_type=3 AND b.perms_type=1 AND b.deleted=0 AND b.disabled_flag=0 AND b.visible_flag=1)=1)=1
      AND @m_material_plan IS NOT NULL
      AND @m_product_item IS NOT NULL
      AND @m_sales_order IS NOT NULL
      AND @m_sample_quote IS NOT NULL
      AND @m_sample_order IS NOT NULL
      AND @m_sample_schedule IS NOT NULL
      AND @m_sample_review IS NOT NULL
      AND @m_sample_loan IS NOT NULL
      AND @m_sample_progress IS NOT NULL
      AND @m_sample_capacity IS NOT NULL
      AND @m_sample_wage IS NOT NULL
      AND @m_cooperation_material IS NOT NULL
      AND @m_mps_order IS NOT NULL
      AND @m_production_order IS NOT NULL
      AND @m_product_price IS NOT NULL
      AND @m_material_pricing IS NOT NULL
      AND @m_supply_hold IS NOT NULL
      AND @m_supply_transit IS NOT NULL
      AND @m_supply_inbound IS NOT NULL
      AND @m_finished_inspection IS NOT NULL
      AND @m_fabric_purchase IS NOT NULL
      AND @m_accessory_purchase IS NOT NULL
      AND (SELECT COUNT(*) FROM menu WHERE deleted=0 AND ((parent_id=@m_material_plan AND (sort IN (35,36,37) OR menu_name IN ('确认备料','取消确认备料','自动确认备料')))
              OR (parent_id=@m_product_item AND (sort IN (34,35) OR menu_name IN ('用料确认','用料反确认')))
              OR (parent_id=@m_sales_order AND (sort IN (34,35,36,37,38,39,40,41,42,43) OR menu_name IN ('提交','撤回','按款审核','按款撤审','财审','撤销财审','关闭明细','恢复明细','按款财审','按款撤销财审')))
              OR (parent_id=@m_sample_quote AND (sort IN (12) OR menu_name IN ('撤审')))
              OR (parent_id=@m_sample_order AND (sort IN (12) OR menu_name IN ('撤审')))
              OR (parent_id=@m_sample_schedule AND (sort IN (12) OR menu_name IN ('撤审')))
              OR (parent_id=@m_sample_review AND (sort IN (12,13) OR menu_name IN ('撤审','导出带图评审')))
              OR (parent_id=@m_sample_loan AND (sort IN (12) OR menu_name IN ('撤审')))
              OR (parent_id=@m_sample_progress AND (sort IN (12) OR menu_name IN ('撤审')))
              OR (parent_id=@m_sample_capacity AND (sort IN (12) OR menu_name IN ('撤审')))
              OR (parent_id=@m_sample_wage AND (sort IN (12) OR menu_name IN ('撤审')))
              OR (parent_id=@m_cooperation_material AND (sort IN (10) OR menu_name IN ('生产订单BOM转入')))
              OR (parent_id=@m_mps_order AND (sort IN (24,25,26,27) OR menu_name IN ('批量下达','按色下达','整单导入','同步制单结案')))
              OR (parent_id=@m_production_order AND (sort IN (30) OR menu_name IN ('自动结案')))
              OR (parent_id=@m_product_price AND (sort IN (14) OR menu_name IN ('批量调价')))
              OR (parent_id=@m_material_pricing AND (sort IN (10,11,12,13,14,15,16,17,18) OR menu_name IN ('提交报价','撤回报价','撤审报价','财审报价','撤销财审','同步采购价','撤销同步','批量引价','刷新供方颜色')))
              OR (parent_id=@m_supply_hold AND (sort IN (10,11) OR menu_name IN ('同仓预留转拨','反拨预留')))
              OR (parent_id=@m_supply_transit AND (sort IN (10,11) OR menu_name IN ('在途转拨','反拨在途')))
              OR (parent_id=@m_supply_inbound AND (sort IN (10) OR menu_name IN ('自动转拨在途')))
              OR (parent_id=@m_finished_inspection AND (sort IN (11) OR menu_name IN ('打印')))
              OR (parent_id=@m_fabric_purchase AND (sort IN (33,34,35,36,37,38,39) OR menu_name IN ('提交','撤回','复审','撤销复审','工厂财审','撤销工厂财审','审后调价')))
              OR (parent_id=@m_accessory_purchase AND (sort IN (33,34,35,36,37,38,39) OR menu_name IN ('提交','撤回','复审','撤销复审','工厂财审','撤销工厂财审','审后调价')))))=0
      AND (SELECT COUNT(*) FROM menu WHERE id NOT BETWEEN m.last_id+1 AND m.last_id+60 AND (parent_id BETWEEN m.last_id+1 AND m.last_id+60 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+60))=0
      AND (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+60)=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+60)=0
      AND (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND (resource_code IN ('productMaterialConfirmation')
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
              OR (resource_code='supplyFabricQualityCreate' AND field_code IN ('colorLight','edgeDifference','endDifference','handFeel','inputUnit','inspectionLevel','levelAccepted','levelActual','levelValues','rateMode','rollRate','skew','supplierMeasured','supplierUnit'))))=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND (resource_code IN ('productMaterialConfirmation')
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
              OR (resource_code='supplyFabricQualityCreate' AND field_code IN ('colorLight','edgeDifference','endDifference','handFeel','inputUnit','inspectionLevel','levelAccepted','levelActual','levelValues','rateMode','rollRate','skew','supplierMeasured','supplierUnit'))))=0
      AND (SELECT COUNT(*) FROM open_endpoint WHERE route IN (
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
              'PUT /openapi/product/item/material/unconfirm'))=0
);

SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','确认备料',3,@m_material_plan,35,'order:materialplan:confirm','order:materialplan:confirm',@m_material_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','取消确认备料',3,@m_material_plan,36,'order:materialplan:unconfirm','order:materialplan:unconfirm',@m_material_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','自动确认备料',3,@m_material_plan,37,'order:materialplan:autoConfirm','order:materialplan:autoConfirm',@m_material_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','用料确认',3,@m_product_item,34,'product:item:confirmMaterial','product:item:confirmMaterial',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','用料反确认',3,@m_product_item,35,'product:item:unconfirmMaterial','product:item:unconfirmMaterial',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_sales_order,34,'sales:order:submit','sales:order:submit',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_sales_order,35,'sales:order:withdraw','sales:order:withdraw',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按款审核',3,@m_sales_order,36,'sales:order:approveStyle','sales:order:approveStyle',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按款撤审',3,@m_sales_order,37,'sales:order:unapproveStyle','sales:order:unapproveStyle',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财审',3,@m_sales_order,38,'sales:order:finance','sales:order:finance',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_sales_order,39,'sales:order:unfinance','sales:order:unfinance',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','关闭明细',3,@m_sales_order,40,'sales:order:closeLine','sales:order:closeLine',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','恢复明细',3,@m_sales_order,41,'sales:order:reopenLine','sales:order:reopenLine',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按款财审',3,@m_sales_order,42,'sales:order:financeStyle','sales:order:financeStyle',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按款撤销财审',3,@m_sales_order,43,'sales:order:unfinanceStyle','sales:order:unfinanceStyle',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_sample_quote,12,'sample:quote:revoke','sample:quote:revoke',@m_sample_quote,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_sample_order,12,'sample:order:revoke','sample:order:revoke',@m_sample_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_sample_schedule,12,'sample:schedule:revoke','sample:schedule:revoke',@m_sample_schedule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_sample_review,12,'sample:review:revoke','sample:review:revoke',@m_sample_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出带图评审',3,@m_sample_review,13,'sample:review:exportEvidence','sample:review:exportEvidence',@m_sample_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_sample_loan,12,'sample:loan:revoke','sample:loan:revoke',@m_sample_loan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_sample_progress,12,'sample:progress:revoke','sample:progress:revoke',@m_sample_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_sample_capacity,12,'sample:capacity:revoke','sample:capacity:revoke',@m_sample_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_sample_wage,12,'sample:wage:revoke','sample:wage:revoke',@m_sample_wage,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生产订单BOM转入',3,@m_cooperation_material,10,'cooperation:material:transfer','cooperation:material:transfer',@m_cooperation_material,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量下达',3,@m_mps_order,24,'mps:order:batch','mps:order:batch',@m_mps_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按色下达',3,@m_mps_order,25,'mps:order:color','mps:order:color',@m_mps_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','整单导入',3,@m_mps_order,26,'mps:order:importDocument','mps:order:importDocument',@m_mps_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','同步制单结案',3,@m_mps_order,27,'mps:order:syncClose','mps:order:syncClose',@m_mps_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','自动结案',3,@m_production_order,30,'order:productionorder:autoClose','order:productionorder:autoClose',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量调价',3,@m_product_price,14,'product:price:batchUpdate','product:price:batchUpdate',@m_product_price,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交报价',3,@m_material_pricing,10,'material:pricing:submit','material:pricing:submit',@m_material_pricing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回报价',3,@m_material_pricing,11,'material:pricing:withdraw','material:pricing:withdraw',@m_material_pricing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审报价',3,@m_material_pricing,12,'material:pricing:unapprove','material:pricing:unapprove',@m_material_pricing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财审报价',3,@m_material_pricing,13,'material:pricing:finance','material:pricing:finance',@m_material_pricing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_material_pricing,14,'material:pricing:unfinance','material:pricing:unfinance',@m_material_pricing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','同步采购价',3,@m_material_pricing,15,'material:pricing:sync','material:pricing:sync',@m_material_pricing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销同步',3,@m_material_pricing,16,'material:pricing:unsync','material:pricing:unsync',@m_material_pricing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量引价',3,@m_material_pricing,17,'material:pricing:importPrice','material:pricing:importPrice',@m_material_pricing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','刷新供方颜色',3,@m_material_pricing,18,'material:pricing:refreshColor','material:pricing:refreshColor',@m_material_pricing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','同仓预留转拨',3,@m_supply_hold,10,'supply:hold:allot','supply:hold:allot',@m_supply_hold,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反拨预留',3,@m_supply_hold,11,'supply:hold:reverseAllot','supply:hold:reverseAllot',@m_supply_hold,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','在途转拨',3,@m_supply_transit,10,'supply:transit:allot','supply:transit:allot',@m_supply_transit,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反拨在途',3,@m_supply_transit,11,'supply:transit:reverseAllot','supply:transit:reverseAllot',@m_supply_transit,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','自动转拨在途',3,@m_supply_inbound,10,'supply:inbound:autoAllot','supply:inbound:autoAllot',@m_supply_inbound,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印',3,@m_finished_inspection,11,'quality:finished:print','quality:finished:print',@m_finished_inspection,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_fabric_purchase,33,'order:fabricpurchase:submit','order:fabricpurchase:submit',@m_fabric_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_fabric_purchase,34,'order:fabricpurchase:withdraw','order:fabricpurchase:withdraw',@m_fabric_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','复审',3,@m_fabric_purchase,35,'order:fabricpurchase:recheck','order:fabricpurchase:recheck',@m_fabric_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销复审',3,@m_fabric_purchase,36,'order:fabricpurchase:unrecheck','order:fabricpurchase:unrecheck',@m_fabric_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','工厂财审',3,@m_fabric_purchase,37,'order:fabricpurchase:factoryFinance','order:fabricpurchase:factoryFinance',@m_fabric_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销工厂财审',3,@m_fabric_purchase,38,'order:fabricpurchase:unfactoryFinance','order:fabricpurchase:unfactoryFinance',@m_fabric_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审后调价',3,@m_fabric_purchase,39,'order:fabricpurchase:reprice','order:fabricpurchase:reprice',@m_fabric_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_accessory_purchase,33,'order:accessorypurchase:submit','order:accessorypurchase:submit',@m_accessory_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_accessory_purchase,34,'order:accessorypurchase:withdraw','order:accessorypurchase:withdraw',@m_accessory_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','复审',3,@m_accessory_purchase,35,'order:accessorypurchase:recheck','order:accessorypurchase:recheck',@m_accessory_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销复审',3,@m_accessory_purchase,36,'order:accessorypurchase:unrecheck','order:accessorypurchase:unrecheck',@m_accessory_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','工厂财审',3,@m_accessory_purchase,37,'order:accessorypurchase:factoryFinance','order:accessorypurchase:factoryFinance',@m_accessory_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销工厂财审',3,@m_accessory_purchase,38,'order:accessorypurchase:unfactoryFinance','order:accessorypurchase:unfactoryFinance',@m_accessory_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审后调价',3,@m_accessory_purchase,39,'order:accessorypurchase:reprice','order:accessorypurchase:reprice',@m_accessory_purchase,1,1,1);
COMMIT;
