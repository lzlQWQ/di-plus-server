-- V20261229.190 依赖 V20261229.129 和本次业务结构。追加 0 页和 34 个操作。
-- 停写并备份，先执行 checks/业务联动_操作核对.sql。同一连接、严格模式，出错立即停止并回滚。
-- 本脚本只新增菜单，不覆盖旧菜单，不调整已有排序，不授予角色、个人或开放应用权限。
START TRANSACTION;
SET @m_attendance_summary = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='ATTENDANCE_SUMMARY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/attendance/summary/list' AND p.component='/business/attendance/summary/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='attendance:summary:query' AND a.web_perms=a.api_perms);
SET @m_cutting_plan = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='CUTTING_PLAN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cutting/plan/list' AND p.component='/business/cutting/plan/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cutting:plan:query' AND a.web_perms=a.api_perms);
SET @m_order_custom = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='ORDER_CUSTOM' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/order/custom/list' AND p.component='/business/order/custom/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='order:custom:query' AND a.web_perms=a.api_perms);
SET @m_performance_account = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PERFORMANCE_ACCOUNT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/performance/account/list' AND p.component='/business/performance/account/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='performance:account:query' AND a.web_perms=a.api_perms);
SET @m_product_application = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_APPLICATION' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/application/list' AND p.component='/business/product/application/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:application:query' AND a.web_perms=a.api_perms);
SET @m_product_craft_bank = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_CRAFT_BANK' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/craft-bank/list' AND p.component='/business/product/craft-bank/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:craftBank:query' AND a.web_perms=a.api_perms);
SET @m_product_pattern = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_PATTERN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/pattern/list' AND p.component='/business/product/pattern/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:pattern:query' AND a.web_perms=a.api_perms);
SET @m_bid_project = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='BID_PROJECT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/project/bid/list' AND p.component='/business/project/bid/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='project:bid:query' AND a.web_perms=a.api_perms);
SET @m_design_task = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='DESIGN_TASK' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/project/design/list' AND p.component='/business/project/design/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='project:design:query' AND a.web_perms=a.api_perms);
SET @m_sales_order = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SALES_ORDER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sales/order/list' AND p.component='/business/sales/order/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sales:order:query' AND a.web_perms=a.api_perms);
SET @m_sample_progress = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_PROGRESS' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/progress/list' AND p.component='/business/sample/progress/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:progress:query' AND a.web_perms=a.api_perms);
SET @m_sample_quote = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_QUOTE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/quote/list' AND p.component='/business/sample/quote/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:quote:query' AND a.web_perms=a.api_perms);
SET @m_sample_wage = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_WAGE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/wage/list' AND p.component='/business/sample/wage/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:wage:query' AND a.web_perms=a.api_perms);
SET @m_stock_incoming = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_INCOMING' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/incoming/list' AND p.component='/business/stock/incoming/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:incoming:query' AND a.web_perms=a.api_perms);
SET @m_stock_packing = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_PACKING' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/packing/list' AND p.component='/business/stock/packing/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:packing:query' AND a.web_perms=a.api_perms);
SET @m_stock_sale = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_SALE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/sale/list' AND p.component='/business/stock/sale/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:sale:query' AND a.web_perms=a.api_perms);
SET @m_supply_fabric_quality = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_FABRIC_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/fabric-quality/list' AND p.component='/business/supply/fabric-quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:fabricquality:query' AND a.web_perms=a.api_perms);
SET @m_supply_rate = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_RATE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/rate/list' AND p.component='/business/supply/rate/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:rate:query' AND a.web_perms=a.api_perms);

-- 缺少前置、重放、同名同位或发现残留授权时，主键取空，首条插入失败。
SET @menu_id = (
    SELECT m.last_id FROM (
        SELECT COALESCE(MAX(id),0) AS last_id,COUNT(CASE WHEN CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(attendance:summary:freeze|attendance:summary:release|cutting:plan:batch|order:custom:technical|performance:account:batchAdd|performance:account:batchGenerate|performance:account:batchApprove|product:application:quote|product:craftBank:approveNode|product:craftBank:unapproveNode)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(product:pattern:approveNode|product:pattern:unapproveNode|project:bid:special|project:bid:contract|project:bid:deposit|project:bid:reverseDeposit|project:design:allocate|sales:order:issueCodes|sales:order:discardCodes|sales:order:previewCodes)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(sample:progress:track|sample:quote:applyLabor|sample:wage:pattern|stock:incoming:directReceive|stock:packing:combine|stock:packing:uncombine|stock:sale:forceapprove|stock:sale:proofApprove|supply:fabricquality:autoShortageCount|supply:rate:submit)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(supply:rate:unsubmit|supply:rate:reject|supply:rate:financeApprove|supply:rate:financeReverse)[[:space:]]*(,|$)' THEN 1 END) AS conflicts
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
      AND @m_attendance_summary IS NOT NULL
      AND @m_cutting_plan IS NOT NULL
      AND @m_order_custom IS NOT NULL
      AND @m_performance_account IS NOT NULL
      AND @m_product_application IS NOT NULL
      AND @m_product_craft_bank IS NOT NULL
      AND @m_product_pattern IS NOT NULL
      AND @m_bid_project IS NOT NULL
      AND @m_design_task IS NOT NULL
      AND @m_sales_order IS NOT NULL
      AND @m_sample_progress IS NOT NULL
      AND @m_sample_quote IS NOT NULL
      AND @m_sample_wage IS NOT NULL
      AND @m_stock_incoming IS NOT NULL
      AND @m_stock_packing IS NOT NULL
      AND @m_stock_sale IS NOT NULL
      AND @m_supply_fabric_quality IS NOT NULL
      AND @m_supply_rate IS NOT NULL
      AND (SELECT COUNT(*) FROM menu WHERE deleted=0 AND ((parent_id=@m_attendance_summary AND (sort IN (3,4) OR menu_name IN ('冻结考勤','解除考勤冻结')))
              OR (parent_id=@m_cutting_plan AND (sort IN (12) OR menu_name IN ('批量转裁剪计划')))
              OR (parent_id=@m_order_custom AND (sort IN (16) OR menu_name IN ('带入款号技术资料')))
              OR (parent_id=@m_performance_account AND (sort IN (14,15,16) OR menu_name IN ('批量登记奖励','批量生成绩效','批量审核')))
              OR (parent_id=@m_product_application AND (sort IN (7) OR menu_name IN ('申请款送审转报价')))
              OR (parent_id=@m_product_craft_bank AND (sort IN (10,11) OR menu_name IN ('审核节点组','撤审节点组')))
              OR (parent_id=@m_product_pattern AND (sort IN (13,14) OR menu_name IN ('审核节点组','撤审节点组')))
              OR (parent_id=@m_bid_project AND (sort IN (19,20,21,22) OR menu_name IN ('立项特批','登记中标合同','登记保证金退回','撤销保证金退回')))
              OR (parent_id=@m_design_task AND (sort IN (17) OR menu_name IN ('企划分配')))
              OR (parent_id=@m_sales_order AND (sort IN (53,54,55) OR menu_name IN ('订单预发件码','作废待装件码','预览待装件码')))
              OR (parent_id=@m_sample_progress AND (sort IN (53) OR menu_name IN ('查看节点跟踪')))
              OR (parent_id=@m_sample_quote AND (sort IN (57) OR menu_name IN ('按工序重算工费')))
              OR (parent_id=@m_sample_wage AND (sort IN (52) OR menu_name IN ('版单取价')))
              OR (parent_id=@m_stock_incoming AND (sort IN (14) OR menu_name IN ('直接收货')))
              OR (parent_id=@m_stock_packing AND (sort IN (20,21) OR menu_name IN ('跨计划合箱过账','解除合箱并冲销')))
              OR (parent_id=@m_stock_sale AND (sort IN (64,65) OR menu_name IN ('强制审核','凭图审核')))
              OR (parent_id=@m_supply_fabric_quality AND (sort IN (52) OR menu_name IN ('审核自动转短码盘点')))
              OR (parent_id=@m_supply_rate AND (sort IN (51,52,53,54,55) OR menu_name IN ('提交','撤回','驳回','工价财审','撤销工价财审')))))=0
      AND (SELECT COUNT(*) FROM menu WHERE id NOT BETWEEN m.last_id+1 AND m.last_id+34 AND (parent_id BETWEEN m.last_id+1 AND m.last_id+34 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+34))=0
      AND (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+34)=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+34)=0
      AND (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND ((resource_code='attendanceRule' AND field_code IN ('secondEndMinute','secondStartMinute','thirdEndMinute','thirdStartMinute'))
              OR (resource_code='attendanceRuleCreate' AND field_code IN ('secondEndMinute','secondStartMinute','thirdEndMinute','thirdStartMinute'))
              OR (resource_code='attendanceSummary' AND field_code IN ('frozen'))
              OR (resource_code='automation' AND field_code IN ('ext_applicationQuoteOnSubmit','ext_customOrderTechnicalOnSubmit','ext_customerCreditControl','ext_deliveryGiftQty','ext_fabricShortageApprove','ext_fabricShortageCount','ext_fabricShortagePost','ext_imsProcessPriceSubmit','ext_isGenMateProviderList','ext_patternRequireNodeApproval','ext_patternWagePricing','ext_physicalDefaultTests','ext_salesCloseToTransfer','ext_salesCloseWarehouseId','ext_wmsPurSaveUpdateProviderColor'))
              OR (resource_code='basicFreight' AND field_code IN ('currencyId'))
              OR (resource_code='basicFreightCreate' AND field_code IN ('currencyId'))
              OR (resource_code='bidProject' AND field_code IN ('closingRequired','contractAmount','contractNo','deliveryDate','depositAmount','depositReturns','orderAmount','orderPrice','returnedAmount','specialReason'))
              OR (resource_code='bidProjectCreate' AND field_code IN ('closingRequired','depositAmount'))
              OR (resource_code='costShareProject' AND field_code IN ('cumulativeAllocated','cumulativeUnitCost','monthAllocated'))
              OR (resource_code='designTask' AND field_code IN ('designerId','series'))
              OR (resource_code='financeAdvance' AND field_code IN ('invoiceAmount'))
              OR (resource_code='financeMonthCost' AND field_code IN ('inboundAmount','weightedOutboundAmount','weightedPrice'))
              OR (resource_code='financeMonthCostCreate' AND field_code IN ('inboundAmount'))
              OR (resource_code='financeReceivablestatement' AND field_code IN ('invoiceAmount'))
              OR (resource_code='financeTemplate' AND field_code IN ('adjustmentId'))
              OR (resource_code='financeTemplateCreate' AND field_code IN ('adjustmentId'))
              OR (resource_code='financeTradeFee' AND field_code IN ('allocationNumber','allocationTotal','arrivalPortId','attachments','departurePortId','totalVolume','volume','voyage'))
              OR (resource_code='financeTradeFeeCreate' AND field_code IN ('arrivalPortId','attachments','departurePortId','volume','voyage'))
              OR (resource_code='materialPlanLine' AND field_code IN ('deliveryGiftQty'))
              OR (resource_code='orderCustom' AND field_code IN ('technicalData'))
              OR (resource_code='performanceAccount' AND field_code IN ('bonusTerm'))
              OR (resource_code='performanceAccountCreate' AND field_code IN ('bonusTerm'))
              OR (resource_code='pieceStock' AND field_code IN ('boxCode'))
              OR (resource_code='pieceStockCreate' AND field_code IN ('boxCode'))
              OR (resource_code='productApplication' AND field_code IN ('quoteNumber'))
              OR (resource_code='productCraftBank' AND field_code IN ('nodeApproved'))
              OR (resource_code='productItemTechStandard' AND field_code IN ('packPartId'))
              OR (resource_code='productItemTechStandardCreate' AND field_code IN ('packPartId'))
              OR (resource_code='productPattern' AND field_code IN ('nodeApproved'))
              OR (resource_code='productionOrderLine' AND field_code IN ('colorNameEn'))
              OR (resource_code='productionOrderLineCreate' AND field_code IN ('colorNameEn'))
              OR (resource_code='qualityCriterion' AND field_code IN ('extraParentIds','physicalMax','physicalMin','physicalType'))
              OR (resource_code='qualityCriterionCreate' AND field_code IN ('extraParentIds','physicalMax','physicalMin','physicalType'))
              OR (resource_code='sampleCapacity' AND field_code IN ('workCode'))
              OR (resource_code='sampleCapacityCreate' AND field_code IN ('workCode'))
              OR (resource_code='sampleProgress' AND field_code IN ('workCode'))
              OR (resource_code='sampleProgressCreate' AND field_code IN ('workCode'))
              OR (resource_code='sampleWage' AND field_code IN ('workCode'))
              OR (resource_code='sampleWageCreate' AND field_code IN ('workCode'))
              OR (resource_code='stockPacking' AND field_code IN ('bundleCode'))
              OR (resource_code='stockSale' AND field_code IN ('receiptImage'))
              OR (resource_code='stockSaleCreate' AND field_code IN ('receiptImage'))
              OR (resource_code='supplyRate' AND field_code IN ('financeChecked','submitted'))))=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND ((resource_code='attendanceRule' AND field_code IN ('secondEndMinute','secondStartMinute','thirdEndMinute','thirdStartMinute'))
              OR (resource_code='attendanceRuleCreate' AND field_code IN ('secondEndMinute','secondStartMinute','thirdEndMinute','thirdStartMinute'))
              OR (resource_code='attendanceSummary' AND field_code IN ('frozen'))
              OR (resource_code='automation' AND field_code IN ('ext_applicationQuoteOnSubmit','ext_customOrderTechnicalOnSubmit','ext_customerCreditControl','ext_deliveryGiftQty','ext_fabricShortageApprove','ext_fabricShortageCount','ext_fabricShortagePost','ext_imsProcessPriceSubmit','ext_isGenMateProviderList','ext_patternRequireNodeApproval','ext_patternWagePricing','ext_physicalDefaultTests','ext_salesCloseToTransfer','ext_salesCloseWarehouseId','ext_wmsPurSaveUpdateProviderColor'))
              OR (resource_code='basicFreight' AND field_code IN ('currencyId'))
              OR (resource_code='basicFreightCreate' AND field_code IN ('currencyId'))
              OR (resource_code='bidProject' AND field_code IN ('closingRequired','contractAmount','contractNo','deliveryDate','depositAmount','depositReturns','orderAmount','orderPrice','returnedAmount','specialReason'))
              OR (resource_code='bidProjectCreate' AND field_code IN ('closingRequired','depositAmount'))
              OR (resource_code='costShareProject' AND field_code IN ('cumulativeAllocated','cumulativeUnitCost','monthAllocated'))
              OR (resource_code='designTask' AND field_code IN ('designerId','series'))
              OR (resource_code='financeAdvance' AND field_code IN ('invoiceAmount'))
              OR (resource_code='financeMonthCost' AND field_code IN ('inboundAmount','weightedOutboundAmount','weightedPrice'))
              OR (resource_code='financeMonthCostCreate' AND field_code IN ('inboundAmount'))
              OR (resource_code='financeReceivablestatement' AND field_code IN ('invoiceAmount'))
              OR (resource_code='financeTemplate' AND field_code IN ('adjustmentId'))
              OR (resource_code='financeTemplateCreate' AND field_code IN ('adjustmentId'))
              OR (resource_code='financeTradeFee' AND field_code IN ('allocationNumber','allocationTotal','arrivalPortId','attachments','departurePortId','totalVolume','volume','voyage'))
              OR (resource_code='financeTradeFeeCreate' AND field_code IN ('arrivalPortId','attachments','departurePortId','volume','voyage'))
              OR (resource_code='materialPlanLine' AND field_code IN ('deliveryGiftQty'))
              OR (resource_code='orderCustom' AND field_code IN ('technicalData'))
              OR (resource_code='performanceAccount' AND field_code IN ('bonusTerm'))
              OR (resource_code='performanceAccountCreate' AND field_code IN ('bonusTerm'))
              OR (resource_code='pieceStock' AND field_code IN ('boxCode'))
              OR (resource_code='pieceStockCreate' AND field_code IN ('boxCode'))
              OR (resource_code='productApplication' AND field_code IN ('quoteNumber'))
              OR (resource_code='productCraftBank' AND field_code IN ('nodeApproved'))
              OR (resource_code='productItemTechStandard' AND field_code IN ('packPartId'))
              OR (resource_code='productItemTechStandardCreate' AND field_code IN ('packPartId'))
              OR (resource_code='productPattern' AND field_code IN ('nodeApproved'))
              OR (resource_code='productionOrderLine' AND field_code IN ('colorNameEn'))
              OR (resource_code='productionOrderLineCreate' AND field_code IN ('colorNameEn'))
              OR (resource_code='qualityCriterion' AND field_code IN ('extraParentIds','physicalMax','physicalMin','physicalType'))
              OR (resource_code='qualityCriterionCreate' AND field_code IN ('extraParentIds','physicalMax','physicalMin','physicalType'))
              OR (resource_code='sampleCapacity' AND field_code IN ('workCode'))
              OR (resource_code='sampleCapacityCreate' AND field_code IN ('workCode'))
              OR (resource_code='sampleProgress' AND field_code IN ('workCode'))
              OR (resource_code='sampleProgressCreate' AND field_code IN ('workCode'))
              OR (resource_code='sampleWage' AND field_code IN ('workCode'))
              OR (resource_code='sampleWageCreate' AND field_code IN ('workCode'))
              OR (resource_code='stockPacking' AND field_code IN ('bundleCode'))
              OR (resource_code='stockSale' AND field_code IN ('receiptImage'))
              OR (resource_code='stockSaleCreate' AND field_code IN ('receiptImage'))
              OR (resource_code='supplyRate' AND field_code IN ('financeChecked','submitted'))))=0
      AND (SELECT COUNT(*) FROM open_endpoint WHERE route IN (
              'GET /admin/cost/share/{id}/allocations',
              'GET /admin/finance/tradefee/attachments/files/{fileId}',
              'GET /admin/production/schedule/macro-plans',
              'GET /admin/sales/order/{id}/piece-codes',
              'GET /admin/sample/schedule/orders/{id}/progress',
              'GET /admin/supply/AccessoryDelivery/{id}/delivery-signatures',
              'GET /admin/supply/FabricDelivery/{id}/delivery-signatures',
              'GET /openapi/cost/share/{id}/allocations',
              'GET /openapi/finance/tradefee/attachments/files/{fileId}',
              'GET /openapi/production/schedule/macro-plans',
              'GET /openapi/sales/order/{id}/piece-codes',
              'GET /openapi/sample/schedule/orders/{id}/progress',
              'GET /openapi/supply/AccessoryDelivery/{id}/delivery-signatures',
              'GET /openapi/supply/FabricDelivery/{id}/delivery-signatures',
              'POST /admin/attendance/record/batch',
              'POST /admin/cutting/plan/batches',
              'POST /admin/finance/tradefee/attachments/uploads',
              'POST /admin/order/material-plan/reservations',
              'POST /admin/order/production-order/sample-transfers',
              'POST /admin/performance/account/bonus-batches',
              'POST /admin/performance/account/generation-batches',
              'POST /admin/pieces/stock/cutIn/batches',
              'POST /admin/pieces/stock/semiIn/batches',
              'POST /admin/project/bid/deposit-returns',
              'POST /admin/sales/order/discard-codes',
              'POST /admin/sales/order/issue-codes',
              'POST /admin/stock/count/frame-previews',
              'POST /admin/stock/count/scan-previews',
              'POST /admin/stock/incoming/direct-receipts',
              'POST /admin/stock/otherout/frame-previews',
              'POST /admin/stock/sale/transitions/forceapprove',
              'POST /admin/stock/transfer/batch-transitions/approve',
              'POST /admin/stock/transfer/batch-transitions/post',
              'POST /admin/stock/transfer/batch-transitions/reverse',
              'POST /admin/stock/transfer/batch-transitions/void',
              'POST /admin/stock/transfer/frame-previews',
              'POST /admin/stock/transfer/scan-previews',
              'POST /admin/supply/Inbound/frame-receipts',
              'POST /admin/supply/Rate/transitions/financeApprove',
              'POST /admin/supply/Rate/transitions/financeReverse',
              'POST /admin/supply/Rate/transitions/reject',
              'POST /admin/supply/Rate/transitions/submit',
              'POST /admin/supply/Rate/transitions/unsubmit',
              'POST /openapi/attendance/record/batch',
              'POST /openapi/cutting/plan/batches',
              'POST /openapi/finance/tradefee/attachments/uploads',
              'POST /openapi/order/material-plan/reservations',
              'POST /openapi/order/production-order/sample-transfers',
              'POST /openapi/performance/account/bonus-batches',
              'POST /openapi/performance/account/generation-batches',
              'POST /openapi/pieces/stock/cutIn/batches',
              'POST /openapi/pieces/stock/semiIn/batches',
              'POST /openapi/project/bid/deposit-returns',
              'POST /openapi/sales/order/discard-codes',
              'POST /openapi/sales/order/issue-codes',
              'POST /openapi/stock/count/frame-previews',
              'POST /openapi/stock/count/scan-previews',
              'POST /openapi/stock/incoming/direct-receipts',
              'POST /openapi/stock/otherout/frame-previews',
              'POST /openapi/stock/sale/transitions/forceapprove',
              'POST /openapi/stock/transfer/batch-transitions/approve',
              'POST /openapi/stock/transfer/batch-transitions/post',
              'POST /openapi/stock/transfer/batch-transitions/reverse',
              'POST /openapi/stock/transfer/batch-transitions/void',
              'POST /openapi/stock/transfer/frame-previews',
              'POST /openapi/stock/transfer/scan-previews',
              'POST /openapi/supply/Inbound/frame-receipts',
              'POST /openapi/supply/Rate/transitions/financeApprove',
              'POST /openapi/supply/Rate/transitions/financeReverse',
              'POST /openapi/supply/Rate/transitions/reject',
              'POST /openapi/supply/Rate/transitions/submit',
              'POST /openapi/supply/Rate/transitions/unsubmit',
              'PUT /admin/attendance/summary/freeze',
              'PUT /admin/attendance/summary/release',
              'PUT /admin/order/custom/technical-snapshot',
              'PUT /admin/performance/account/approval-batches',
              'PUT /admin/pieces/stock/approve/batches',
              'PUT /admin/pieces/stock/post/batches',
              'PUT /admin/pieces/stock/reverse/batches',
              'PUT /admin/pieces/stock/unapprove/batches',
              'PUT /admin/pieces/stock/void/batches',
              'PUT /admin/product/craft-bank/approveNode',
              'PUT /admin/product/craft-bank/unapproveNode',
              'PUT /admin/product/pattern/approveNode',
              'PUT /admin/product/pattern/unapproveNode',
              'PUT /admin/project/bid/contract',
              'PUT /admin/project/bid/deposit-returns/reversal',
              'PUT /admin/project/bid/special-approval',
              'PUT /admin/project/design/allocations',
              'PUT /admin/sample/quote/labor-cost',
              'PUT /admin/stock/packing/actions/combine',
              'PUT /admin/stock/packing/actions/uncombine',
              'PUT /openapi/attendance/summary/freeze',
              'PUT /openapi/attendance/summary/release',
              'PUT /openapi/order/custom/technical-snapshot',
              'PUT /openapi/performance/account/approval-batches',
              'PUT /openapi/pieces/stock/approve/batches',
              'PUT /openapi/pieces/stock/post/batches',
              'PUT /openapi/pieces/stock/reverse/batches',
              'PUT /openapi/pieces/stock/unapprove/batches',
              'PUT /openapi/pieces/stock/void/batches',
              'PUT /openapi/product/craft-bank/approveNode',
              'PUT /openapi/product/craft-bank/unapproveNode',
              'PUT /openapi/product/pattern/approveNode',
              'PUT /openapi/product/pattern/unapproveNode',
              'PUT /openapi/project/bid/contract',
              'PUT /openapi/project/bid/deposit-returns/reversal',
              'PUT /openapi/project/bid/special-approval',
              'PUT /openapi/project/design/allocations',
              'PUT /openapi/sample/quote/labor-cost',
              'PUT /openapi/stock/packing/actions/combine',
              'PUT /openapi/stock/packing/actions/uncombine'))=0
);

SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冻结考勤',3,@m_attendance_summary,3,'attendance:summary:freeze','attendance:summary:freeze',@m_attendance_summary,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','解除考勤冻结',3,@m_attendance_summary,4,'attendance:summary:release','attendance:summary:release',@m_attendance_summary,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量转裁剪计划',3,@m_cutting_plan,12,'cutting:plan:batch','cutting:plan:batch',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','带入款号技术资料',3,@m_order_custom,16,'order:custom:technical','order:custom:technical',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量登记奖励',3,@m_performance_account,14,'performance:account:batchAdd','performance:account:batchAdd',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量生成绩效',3,@m_performance_account,15,'performance:account:batchGenerate','performance:account:batchGenerate',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量审核',3,@m_performance_account,16,'performance:account:batchApprove','performance:account:batchApprove',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请款送审转报价',3,@m_product_application,7,'product:application:quote','product:application:quote',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核节点组',3,@m_product_craft_bank,10,'product:craftBank:approveNode','product:craftBank:approveNode',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审节点组',3,@m_product_craft_bank,11,'product:craftBank:unapproveNode','product:craftBank:unapproveNode',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核节点组',3,@m_product_pattern,13,'product:pattern:approveNode','product:pattern:approveNode',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审节点组',3,@m_product_pattern,14,'product:pattern:unapproveNode','product:pattern:unapproveNode',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','立项特批',3,@m_bid_project,19,'project:bid:special','project:bid:special',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','登记中标合同',3,@m_bid_project,20,'project:bid:contract','project:bid:contract',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','登记保证金退回',3,@m_bid_project,21,'project:bid:deposit','project:bid:deposit',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销保证金退回',3,@m_bid_project,22,'project:bid:reverseDeposit','project:bid:reverseDeposit',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','企划分配',3,@m_design_task,17,'project:design:allocate','project:design:allocate',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','订单预发件码',3,@m_sales_order,53,'sales:order:issueCodes','sales:order:issueCodes',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废待装件码',3,@m_sales_order,54,'sales:order:discardCodes','sales:order:discardCodes',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','预览待装件码',3,@m_sales_order,55,'sales:order:previewCodes','sales:order:previewCodes',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看节点跟踪',3,@m_sample_progress,53,'sample:progress:track','sample:progress:track',@m_sample_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按工序重算工费',3,@m_sample_quote,57,'sample:quote:applyLabor','sample:quote:applyLabor',@m_sample_quote,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','版单取价',3,@m_sample_wage,52,'sample:wage:pattern','sample:wage:pattern',@m_sample_wage,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','直接收货',3,@m_stock_incoming,14,'stock:incoming:directReceive','stock:incoming:directReceive',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','跨计划合箱过账',3,@m_stock_packing,20,'stock:packing:combine','stock:packing:combine',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','解除合箱并冲销',3,@m_stock_packing,21,'stock:packing:uncombine','stock:packing:uncombine',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','强制审核',3,@m_stock_sale,64,'stock:sale:forceapprove','stock:sale:forceapprove',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','凭图审核',3,@m_stock_sale,65,'stock:sale:proofApprove','stock:sale:proofApprove',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核自动转短码盘点',3,@m_supply_fabric_quality,52,'supply:fabricquality:autoShortageCount','supply:fabricquality:autoShortageCount',@m_supply_fabric_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_supply_rate,51,'supply:rate:submit','supply:rate:submit',@m_supply_rate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_supply_rate,52,'supply:rate:unsubmit','supply:rate:unsubmit',@m_supply_rate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','驳回',3,@m_supply_rate,53,'supply:rate:reject','supply:rate:reject',@m_supply_rate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','工价财审',3,@m_supply_rate,54,'supply:rate:financeApprove','supply:rate:financeApprove',@m_supply_rate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销工价财审',3,@m_supply_rate,55,'supply:rate:financeReverse','supply:rate:financeReverse',@m_supply_rate,1,1,1);
COMMIT;
