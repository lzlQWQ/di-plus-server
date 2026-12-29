-- .190 升级前和升级后首次授权前各运行一次。先停写并核对备份，异常即停。
-- 本批无新增数据范围键，role_scopes、direct_scopes 固定为 0。原授权另与备份核对。
-- 1. 首尾编号不变，baseline 为 1。occupied_keys 和 block_size 由 0 变为 34，其余项始终为 0。
WITH start_menu AS (
    SELECT COALESCE(MIN(CASE WHEN api_perms='attendance:summary:freeze' THEN id END)-1,MAX(id),0) AS last_id FROM menu
)
SELECT m.last_id+1 AS first_id,m.last_id+34 AS last_id,
       (SELECT COUNT(*) FROM menu WHERE menu_no='BUSINESS_AUTOMATION' AND menu_type=2 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
          AND path='/business/automation/list' AND component='/business/automation/list.vue'
          AND (SELECT COUNT(*) FROM menu page JOIN menu b ON page.id=b.parent_id AND b.context_menu_id=page.id
               WHERE page.menu_no='MPS_ORDER' AND page.menu_type=2 AND page.path='/business/mps/order/list'
                 AND page.deleted=0 AND page.disabled_flag=0 AND page.visible_flag=1
                 AND b.api_perms='mps:order:suit' AND b.web_perms='mps:order:suit'
                 AND b.menu_type=3 AND b.perms_type=1 AND b.deleted=0 AND b.disabled_flag=0 AND b.visible_flag=1)=1) AS baseline,
       (SELECT COUNT(*) FROM menu WHERE CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(attendance:summary:freeze|attendance:summary:release|cutting:plan:batch|order:custom:technical|performance:account:batchAdd|performance:account:batchGenerate|performance:account:batchApprove|product:application:quote|product:craftBank:approveNode|product:craftBank:unapproveNode)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(product:pattern:approveNode|product:pattern:unapproveNode|project:bid:special|project:bid:contract|project:bid:deposit|project:bid:reverseDeposit|project:design:allocate|sales:order:issueCodes|sales:order:discardCodes|sales:order:previewCodes)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(sample:progress:track|sample:quote:applyLabor|sample:wage:pattern|stock:incoming:directReceive|stock:packing:combine|stock:packing:uncombine|stock:sale:forceapprove|stock:sale:proofApprove|supply:fabricquality:autoShortageCount|supply:rate:submit)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(supply:rate:unsubmit|supply:rate:reject|supply:rate:financeApprove|supply:rate:financeReverse)[[:space:]]*(,|$)') AS occupied_keys,
       (SELECT COUNT(*) FROM menu WHERE id BETWEEN m.last_id+1 AND m.last_id+34) AS block_size,
       (SELECT COUNT(*) FROM menu WHERE id NOT BETWEEN m.last_id+1 AND m.last_id+34 AND (parent_id BETWEEN m.last_id+1 AND m.last_id+34 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+34)) AS stray_links,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+34) AS role_grants,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+34) AS direct_grants,
       (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND ((resource_code='attendanceRule' AND field_code IN ('secondEndMinute','secondStartMinute','thirdEndMinute','thirdStartMinute'))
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
              OR (resource_code='supplyRate' AND field_code IN ('financeChecked','submitted')))) AS role_fields,
       (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND ((resource_code='attendanceRule' AND field_code IN ('secondEndMinute','secondStartMinute','thirdEndMinute','thirdStartMinute'))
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
              OR (resource_code='supplyRate' AND field_code IN ('financeChecked','submitted')))) AS direct_fields,
       0 AS role_scopes,
       0 AS direct_scopes,
       (SELECT COUNT(*) FROM open_endpoint WHERE route IN (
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
              'PUT /openapi/stock/packing/actions/uncombine')) AS endpoint_grants
FROM start_menu m;

-- 2. 共 34 行。prerequisites 恒为 1。occupied_slots 和 valid_count 都应从 0 变为 1。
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
        ROW('attendance:summary:freeze','ATTENDANCE_SUMMARY','ATTENDANCE_SUMMARY','冻结考勤',3,3,'','',0),
        ROW('attendance:summary:release','ATTENDANCE_SUMMARY','ATTENDANCE_SUMMARY','解除考勤冻结',4,3,'','',1),
        ROW('cutting:plan:batch','CUTTING_PLAN','CUTTING_PLAN','批量转裁剪计划',12,3,'','',2),
        ROW('order:custom:technical','ORDER_CUSTOM','ORDER_CUSTOM','带入款号技术资料',16,3,'','',3),
        ROW('performance:account:batchAdd','PERFORMANCE_ACCOUNT','PERFORMANCE_ACCOUNT','批量登记奖励',14,3,'','',4),
        ROW('performance:account:batchGenerate','PERFORMANCE_ACCOUNT','PERFORMANCE_ACCOUNT','批量生成绩效',15,3,'','',5),
        ROW('performance:account:batchApprove','PERFORMANCE_ACCOUNT','PERFORMANCE_ACCOUNT','批量审核',16,3,'','',6),
        ROW('product:application:quote','PRODUCT_APPLICATION','PRODUCT_APPLICATION','申请款送审转报价',7,3,'','',7),
        ROW('product:craftBank:approveNode','PRODUCT_CRAFT_BANK','PRODUCT_CRAFT_BANK','审核节点组',10,3,'','',8),
        ROW('product:craftBank:unapproveNode','PRODUCT_CRAFT_BANK','PRODUCT_CRAFT_BANK','撤审节点组',11,3,'','',9),
        ROW('product:pattern:approveNode','PRODUCT_PATTERN','PRODUCT_PATTERN','审核节点组',13,3,'','',10),
        ROW('product:pattern:unapproveNode','PRODUCT_PATTERN','PRODUCT_PATTERN','撤审节点组',14,3,'','',11),
        ROW('project:bid:special','BID_PROJECT','BID_PROJECT','立项特批',19,3,'','',12),
        ROW('project:bid:contract','BID_PROJECT','BID_PROJECT','登记中标合同',20,3,'','',13),
        ROW('project:bid:deposit','BID_PROJECT','BID_PROJECT','登记保证金退回',21,3,'','',14),
        ROW('project:bid:reverseDeposit','BID_PROJECT','BID_PROJECT','撤销保证金退回',22,3,'','',15),
        ROW('project:design:allocate','DESIGN_TASK','DESIGN_TASK','企划分配',17,3,'','',16),
        ROW('sales:order:issueCodes','SALES_ORDER','SALES_ORDER','订单预发件码',53,3,'','',17),
        ROW('sales:order:discardCodes','SALES_ORDER','SALES_ORDER','作废待装件码',54,3,'','',18),
        ROW('sales:order:previewCodes','SALES_ORDER','SALES_ORDER','预览待装件码',55,3,'','',19),
        ROW('sample:progress:track','SAMPLE_PROGRESS','SAMPLE_PROGRESS','查看节点跟踪',53,3,'','',20),
        ROW('sample:quote:applyLabor','SAMPLE_QUOTE','SAMPLE_QUOTE','按工序重算工费',57,3,'','',21),
        ROW('sample:wage:pattern','SAMPLE_WAGE','SAMPLE_WAGE','版单取价',52,3,'','',22),
        ROW('stock:incoming:directReceive','STOCK_INCOMING','STOCK_INCOMING','直接收货',14,3,'','',23),
        ROW('stock:packing:combine','STOCK_PACKING','STOCK_PACKING','跨计划合箱过账',20,3,'','',24),
        ROW('stock:packing:uncombine','STOCK_PACKING','STOCK_PACKING','解除合箱并冲销',21,3,'','',25),
        ROW('stock:sale:forceapprove','STOCK_SALE','STOCK_SALE','强制审核',64,3,'','',26),
        ROW('stock:sale:proofApprove','STOCK_SALE','STOCK_SALE','凭图审核',65,3,'','',27),
        ROW('supply:fabricquality:autoShortageCount','SUPPLY_FABRIC_QUALITY','SUPPLY_FABRIC_QUALITY','审核自动转短码盘点',52,3,'','',28),
        ROW('supply:rate:submit','SUPPLY_RATE','SUPPLY_RATE','提交',51,3,'','',29),
        ROW('supply:rate:unsubmit','SUPPLY_RATE','SUPPLY_RATE','撤回',52,3,'','',30),
        ROW('supply:rate:reject','SUPPLY_RATE','SUPPLY_RATE','驳回',53,3,'','',31),
        ROW('supply:rate:financeApprove','SUPPLY_RATE','SUPPLY_RATE','工价财审',54,3,'','',32),
        ROW('supply:rate:financeReverse','SUPPLY_RATE','SUPPLY_RATE','撤销工价财审',55,3,'','',33)
    ) AS items(node_key,anchor_key,parent_key,title,seq,kind,route,glyph,step_id)
), anchors AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           kind,
           CONVERT(route USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS route,
           CONVERT(query_perm USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS query_perm
    FROM (VALUES
        ROW('ATTENDANCE_SUMMARY',2,'/business/attendance/summary/list','attendance:summary:query'),
        ROW('CUTTING_PLAN',2,'/business/cutting/plan/list','cutting:plan:query'),
        ROW('ORDER_CUSTOM',2,'/business/order/custom/list','order:custom:query'),
        ROW('PERFORMANCE_ACCOUNT',2,'/business/performance/account/list','performance:account:query'),
        ROW('PRODUCT_APPLICATION',2,'/business/product/application/list','product:application:query'),
        ROW('PRODUCT_CRAFT_BANK',2,'/business/product/craft-bank/list','product:craftBank:query'),
        ROW('PRODUCT_PATTERN',2,'/business/product/pattern/list','product:pattern:query'),
        ROW('BID_PROJECT',2,'/business/project/bid/list','project:bid:query'),
        ROW('DESIGN_TASK',2,'/business/project/design/list','project:design:query'),
        ROW('SALES_ORDER',2,'/business/sales/order/list','sales:order:query'),
        ROW('SAMPLE_PROGRESS',2,'/business/sample/progress/list','sample:progress:query'),
        ROW('SAMPLE_QUOTE',2,'/business/sample/quote/list','sample:quote:query'),
        ROW('SAMPLE_WAGE',2,'/business/sample/wage/list','sample:wage:query'),
        ROW('STOCK_INCOMING',2,'/business/stock/incoming/list','stock:incoming:query'),
        ROW('STOCK_PACKING',2,'/business/stock/packing/list','stock:packing:query'),
        ROW('STOCK_SALE',2,'/business/stock/sale/list','stock:sale:query'),
        ROW('SUPPLY_FABRIC_QUALITY',2,'/business/supply/fabric-quality/list','supply:fabricquality:query'),
        ROW('SUPPLY_RATE',2,'/business/supply/rate/list','supply:rate:query')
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
LEFT JOIN menu h ON h.api_perms='attendance:summary:freeze' AND h.deleted=0
LEFT JOIN menu p ON p.menu_no=e.parent_key AND p.menu_type=e.kind-1 AND p.deleted=0 AND p.visible_flag=1 AND p.disabled_flag=0
LEFT JOIN menu a ON a.parent_id=p.id AND a.deleted=0 AND (a.sort=e.seq OR a.menu_name=e.title)
GROUP BY e.node_key ORDER BY MIN(e.step_id);
