-- V20261229.92 依赖 V20261229.90 和本次业务结构。追加 61 页和 1482 个操作。
-- 停写并备份，先执行 checks/业务扩展_菜单核对.sql。同一连接、严格模式，出错立即停止并回滚。
-- 本脚本只新增菜单，不覆盖旧菜单，不调整已有排序，不授予角色、个人或开放应用权限。
START TRANSACTION;
SET @m_supply_subject = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_SUBJECT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/subject/list' AND p.component='/business/supply/subject/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:subject:query' AND a.web_perms=a.api_perms);
SET @m_supply_settlement_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='SUPPLY_SETTLEMENT_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_basic_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='BASIC_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_finished_barcode_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='FINISHED_BARCODE_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_material_stock_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='MATERIAL_STOCK_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_stock_count = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_COUNT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/count/list' AND p.component='/business/stock/count/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:count:query' AND a.web_perms=a.api_perms);
SET @m_order_production_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='ORDER_PRODUCTION_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_basic_delivery_address = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='BASIC_DELIVERY_ADDRESS' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/basic/delivery-address/list' AND p.component='/business/basic/delivery-address/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='basic:deliveryaddress:query' AND a.web_perms=a.api_perms);
SET @m_supply_bom_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='SUPPLY_BOM_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_supply_fabric_delivery = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_FABRIC_DELIVERY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/fabric-delivery/list' AND p.component='/business/supply/fabric-delivery/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:fabricdelivery:query' AND a.web_perms=a.api_perms);
SET @m_supply_accessory_delivery = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_ACCESSORY_DELIVERY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/accessory-delivery/list' AND p.component='/business/supply/accessory-delivery/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:accessorydelivery:query' AND a.web_perms=a.api_perms);
SET @m_stock_finished = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_FINISHED' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/finished/list' AND p.component='/business/stock/finished/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:finished:query' AND a.web_perms=a.api_perms);
SET @m_purchase_progress = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PURCHASE_PROGRESS' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/progress/list' AND p.component='/business/progress/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='order:purchaseprogress:query' AND a.web_perms=a.api_perms);
SET @m_mps_order = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MPS_ORDER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/mps/order/list' AND p.component='/business/mps/order/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='mps:order:query' AND a.web_perms=a.api_perms);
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
SET @m_sample_order = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_ORDER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/order/list' AND p.component='/business/sample/order/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:order:query' AND a.web_perms=a.api_perms);
SET @m_sample_review = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_REVIEW' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/review/list' AND p.component='/business/sample/review/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:review:query' AND a.web_perms=a.api_perms);
SET @m_sample_progress = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_PROGRESS' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/progress/list' AND p.component='/business/sample/progress/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:progress:query' AND a.web_perms=a.api_perms);
SET @m_product_price = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_PRICE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/price/list' AND p.component='/business/product/price/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:price:query' AND a.web_perms=a.api_perms);
SET @m_order_track = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='ORDER_TRACK' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/track/list' AND p.component='/business/track/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='order:track:query' AND a.web_perms=a.api_perms);
SET @m_material_conversion = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MATERIAL_CONVERSION' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/material/conversion/list' AND p.component='/business/material/conversion/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='material:conversion:query' AND a.web_perms=a.api_perms);
SET @m_product_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='PRODUCT_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_stock_selfin = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_SELFIN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/selfin/list' AND p.component='/business/stock/selfin/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:selfin:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_buyin = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_BUYIN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/buyin/list' AND p.component='/business/cooperation/buyin/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:buyin:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_processin = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_PROCESSIN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/processin/list' AND p.component='/business/cooperation/processin/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:processin:query' AND a.web_perms=a.api_perms);
SET @m_stock_factoryreject = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_FACTORYREJECT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/factoryreject/list' AND p.component='/business/stock/factoryreject/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:factoryreject:query' AND a.web_perms=a.api_perms);
SET @m_notice_fabric = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='NOTICE_FABRIC' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/notice/fabric/list' AND p.component='/business/notice/fabric/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='notice:fabric:query' AND a.web_perms=a.api_perms);
SET @m_notice_accessory = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='NOTICE_ACCESSORY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/notice/accessory/list' AND p.component='/business/notice/accessory/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='notice:accessory:query' AND a.web_perms=a.api_perms);
SET @m_stock_month = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_MONTH' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/month/list' AND p.component='/business/stock/month/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:month:query' AND a.web_perms=a.api_perms);
SET @m_stock_material_month = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_MATERIAL_MONTH' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/material-month/list' AND p.component='/business/stock/material-month/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:materialMonth:query' AND a.web_perms=a.api_perms);
SET @m_material_category = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MATERIAL_CATEGORY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/material/category/list' AND p.component='/business/material/category/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='material:category:query' AND a.web_perms=a.api_perms);
SET @m_material_item = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MATERIAL_ITEM' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/material/item/list' AND p.component='/business/material/item/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='material:item:query' AND a.web_perms=a.api_perms);
SET @m_material_accessory = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MATERIAL_ACCESSORY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/material/accessory/list' AND p.component='/business/material/accessory/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='material:accessory:query' AND a.web_perms=a.api_perms);
SET @m_production_order = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCTION_ORDER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/order/production-order/list' AND p.component='/business/order/production-order/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='order:productionorder:query' AND a.web_perms=a.api_perms);
SET @m_stock_allocate = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_ALLOCATE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/allocate/list' AND p.component='/business/stock/allocate/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:allocate:query' AND a.web_perms=a.api_perms);
SET @m_stock_sale = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_SALE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/sale/list' AND p.component='/business/stock/sale/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:sale:query' AND a.web_perms=a.api_perms);
SET @m_order_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='ORDER_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_finance_payableadjust = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FINANCE_PAYABLEADJUST' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/finance/payableadjust/list' AND p.component='/business/finance/payableadjust/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='finance:payableadjust:query' AND a.web_perms=a.api_perms);
SET @m_finance_payableexpense = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FINANCE_PAYABLEEXPENSE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/finance/payableexpense/list' AND p.component='/business/finance/payableexpense/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='finance:payableexpense:query' AND a.web_perms=a.api_perms);
SET @m_finance_payablestatement = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FINANCE_PAYABLESTATEMENT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/finance/payablestatement/list' AND p.component='/business/finance/payablestatement/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='finance:payablestatement:query' AND a.web_perms=a.api_perms);
SET @m_finance_prepayment = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FINANCE_PREPAYMENT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/finance/prepayment/list' AND p.component='/business/finance/prepayment/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='finance:prepayment:query' AND a.web_perms=a.api_perms);
SET @m_finance_payout = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FINANCE_PAYOUT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/finance/payout/list' AND p.component='/business/finance/payout/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='finance:payout:query' AND a.web_perms=a.api_perms);
SET @m_partner_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='PARTNER_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_quality_inspection_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='QUALITY_INSPECTION_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_finished_stock_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='FINISHED_STOCK_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_order_task = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='ORDER_TASK' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/tasks/list' AND p.component='/business/tasks/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='order:task:query' AND a.web_perms=a.api_perms);
SET @m_supply_schedule = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_SCHEDULE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/schedule/list' AND p.component='/business/supply/schedule/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:schedule:query' AND a.web_perms=a.api_perms);
SET @m_quality_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='QUALITY_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_product_category = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_CATEGORY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/category/list' AND p.component='/business/product/category/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:category:query' AND a.web_perms=a.api_perms);
SET @m_product_style = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_STYLE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/style/list' AND p.component='/business/product/style/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:style:query' AND a.web_perms=a.api_perms);
SET @m_product_brand = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_BRAND' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/brand/list' AND p.component='/business/product/brand/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:brand:query' AND a.web_perms=a.api_perms);
SET @m_product_color = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_COLOR' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/color/list' AND p.component='/business/product/color/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:color:query' AND a.web_perms=a.api_perms);
SET @m_product_size_group = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_SIZE_GROUP' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/size-group/list' AND p.component='/business/product/size-group/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:sizeGroup:query' AND a.web_perms=a.api_perms);
SET @m_basic_currency = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='BASIC_CURRENCY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/basic/currency/list' AND p.component='/business/basic/currency/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='basic:currency:query' AND a.web_perms=a.api_perms);
SET @m_basic_country = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='BASIC_COUNTRY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/basic/country/list' AND p.component='/business/basic/country/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='basic:country:query' AND a.web_perms=a.api_perms);
SET @m_basic_company = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='BASIC_COMPANY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/basic/company/list' AND p.component='/business/basic/company/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='basic:company:query' AND a.web_perms=a.api_perms);
SET @m_basic_transport = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='BASIC_TRANSPORT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/basic/transport/list' AND p.component='/business/basic/transport/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='basic:transport:query' AND a.web_perms=a.api_perms);
SET @m_basic_warehouse_rule = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='BASIC_WAREHOUSE_RULE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/basic/warehouse-rule/list' AND p.component='/business/basic/warehouse-rule/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='basic:warehouseRule:query' AND a.web_perms=a.api_perms);
SET @m_basic_delivery_category = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='BASIC_DELIVERY_CATEGORY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/basic/delivery-category/list' AND p.component='/business/basic/delivery-category/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='basic:deliverycategory:query' AND a.web_perms=a.api_perms);
SET @m_basic_delivery_company = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='BASIC_DELIVERY_COMPANY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/basic/delivery-company/list' AND p.component='/business/basic/delivery-company/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='basic:deliverycompany:query' AND a.web_perms=a.api_perms);
SET @m_basic_covenant = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='BASIC_COVENANT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/basic/covenant/list' AND p.component='/business/basic/covenant/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='basic:covenant:query' AND a.web_perms=a.api_perms);
SET @m_basic_bank_account = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='BASIC_BANK_ACCOUNT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/basic/bank-account/list' AND p.component='/business/basic/bank-account/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='basic:bankaccount:query' AND a.web_perms=a.api_perms);
SET @m_product_standard = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_STANDARD' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/standard/list' AND p.component='/business/product/standard/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:standard:query' AND a.web_perms=a.api_perms);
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
SET @m_fabric_requisition = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FABRIC_REQUISITION' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/order/fabric-requisition/list' AND p.component='/business/order/fabric-requisition/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='order:fabricrequisition:query' AND a.web_perms=a.api_perms);
SET @m_accessory_requisition = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='ACCESSORY_REQUISITION' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/order/accessory-requisition/list' AND p.component='/business/order/accessory-requisition/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='order:accessoryrequisition:query' AND a.web_perms=a.api_perms);
SET @m_supply_receipt = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_RECEIPT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/receipt/list' AND p.component='/business/supply/receipt/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:receipt:query' AND a.web_perms=a.api_perms);
SET @m_supply_quality = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/quality/list' AND p.component='/business/supply/quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:quality:query' AND a.web_perms=a.api_perms);
SET @m_supply_fabric_quality = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_FABRIC_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/fabric-quality/list' AND p.component='/business/supply/fabric-quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:fabricquality:query' AND a.web_perms=a.api_perms);
SET @m_supply_accessory_quality = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_ACCESSORY_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/accessory-quality/list' AND p.component='/business/supply/accessory-quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:accessoryquality:query' AND a.web_perms=a.api_perms);
SET @m_supply_inbound = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_INBOUND' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/inbound/list' AND p.component='/business/supply/inbound/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:inbound:query' AND a.web_perms=a.api_perms);
SET @m_supply_reject = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_REJECT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/reject/list' AND p.component='/business/supply/reject/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:reject:query' AND a.web_perms=a.api_perms);
SET @m_supply_return = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_RETURN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/return/list' AND p.component='/business/supply/return/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:return:query' AND a.web_perms=a.api_perms);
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
SET @m_supply_issue = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_ISSUE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/issue/list' AND p.component='/business/supply/issue/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:issue:query' AND a.web_perms=a.api_perms);
SET @m_supply_extra = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_EXTRA' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/extra/list' AND p.component='/business/supply/extra/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:extra:query' AND a.web_perms=a.api_perms);
SET @m_supply_refund = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_REFUND' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/refund/list' AND p.component='/business/supply/refund/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:refund:query' AND a.web_perms=a.api_perms);
SET @m_supply_bom = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_BOM' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/bom/list' AND p.component='/business/supply/bom/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:bom:query' AND a.web_perms=a.api_perms);
SET @m_supply_substitute = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_SUBSTITUTE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/substitute/list' AND p.component='/business/supply/substitute/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:substitute:query' AND a.web_perms=a.api_perms);
SET @m_supply_rate = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_RATE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/rate/list' AND p.component='/business/supply/rate/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:rate:query' AND a.web_perms=a.api_perms);
SET @m_supply_progress = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_PROGRESS' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/progress/list' AND p.component='/business/supply/progress/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:progress:query' AND a.web_perms=a.api_perms);
SET @m_supply_outsource = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_OUTSOURCE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/outsource/list' AND p.component='/business/supply/outsource/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:outsource:query' AND a.web_perms=a.api_perms);
SET @m_supply_accept = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_ACCEPT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/accept/list' AND p.component='/business/supply/accept/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:accept:query' AND a.web_perms=a.api_perms);
SET @m_supply_settlement = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_SETTLEMENT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/settlement/list' AND p.component='/business/supply/settlement/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:settlement:query' AND a.web_perms=a.api_perms);
SET @m_supply_payment = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_PAYMENT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/payment/list' AND p.component='/business/supply/payment/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='supply:payment:query' AND a.web_perms=a.api_perms);
SET @m_material_pricing = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MATERIAL_PRICING' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/material/pricing/list' AND p.component='/business/material/pricing/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='material:pricing:query' AND a.web_perms=a.api_perms);
SET @m_quality_plan = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='QUALITY_PLAN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/quality/plan/list' AND p.component='/business/quality/plan/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='quality:plan:query' AND a.web_perms=a.api_perms);
SET @m_sample_quote = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_QUOTE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/quote/list' AND p.component='/business/sample/quote/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:quote:query' AND a.web_perms=a.api_perms);
SET @m_sample_schedule = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_SCHEDULE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/schedule/list' AND p.component='/business/sample/schedule/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:schedule:query' AND a.web_perms=a.api_perms);
SET @m_sample_loan = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SAMPLE_LOAN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/loan/list' AND p.component='/business/sample/loan/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='sample:loan:query' AND a.web_perms=a.api_perms);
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
SET @m_cooperation_buy = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_BUY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/buy/list' AND p.component='/business/cooperation/buy/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:buy:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_buyreturn = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_BUYRETURN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/buyreturn/list' AND p.component='/business/cooperation/buyreturn/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:buyreturn:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_process = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_PROCESS' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/process/list' AND p.component='/business/cooperation/process/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:process:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_fabricpick = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_FABRICPICK' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/fabricpick/list' AND p.component='/business/cooperation/fabricpick/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:fabricpick:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_accessorypick = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_ACCESSORYPICK' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/accessorypick/list' AND p.component='/business/cooperation/accessorypick/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:accessorypick:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_processreturn = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_PROCESSRETURN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/processreturn/list' AND p.component='/business/cooperation/processreturn/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:processreturn:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_settle = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_SETTLE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/settle/list' AND p.component='/business/cooperation/settle/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:settle:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_material = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_MATERIAL' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/material/list' AND p.component='/business/cooperation/material/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:material:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_fabricissue = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_FABRICISSUE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/fabricissue/list' AND p.component='/business/cooperation/fabricissue/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:fabricissue:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_accessoryissue = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_ACCESSORYISSUE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/accessoryissue/list' AND p.component='/business/cooperation/accessoryissue/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:accessoryissue:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_fabricin = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_FABRICIN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/fabricin/list' AND p.component='/business/cooperation/fabricin/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:fabricin:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_accessoryin = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_ACCESSORYIN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/accessoryin/list' AND p.component='/business/cooperation/accessoryin/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:accessoryin:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_refund = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_REFUND' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/refund/list' AND p.component='/business/cooperation/refund/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:refund:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_consume = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_CONSUME' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/consume/list' AND p.component='/business/cooperation/consume/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:consume:query' AND a.web_perms=a.api_perms);
SET @m_stock_transfer = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_TRANSFER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/transfer/list' AND p.component='/business/stock/transfer/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:transfer:query' AND a.web_perms=a.api_perms);
SET @m_stock_adjust = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_ADJUST' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/adjust/list' AND p.component='/business/stock/adjust/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:adjust:query' AND a.web_perms=a.api_perms);
SET @m_stock_otherin = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_OTHERIN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/otherin/list' AND p.component='/business/stock/otherin/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:otherin:query' AND a.web_perms=a.api_perms);
SET @m_stock_otherout = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_OTHEROUT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/otherout/list' AND p.component='/business/stock/otherout/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:otherout:query' AND a.web_perms=a.api_perms);
SET @m_stock_roll = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_ROLL' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/roll/list' AND p.component='/business/stock/roll/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:roll:query' AND a.web_perms=a.api_perms);
SET @m_stock_safety = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_SAFETY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/safety/list' AND p.component='/business/stock/safety/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:safety:query' AND a.web_perms=a.api_perms);
SET @m_stock_salereturn = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_SALERETURN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/salereturn/list' AND p.component='/business/stock/salereturn/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:salereturn:query' AND a.web_perms=a.api_perms);
SET @m_finance_receivablestatement = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FINANCE_RECEIVABLESTATEMENT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/finance/receivablestatement/list' AND p.component='/business/finance/receivablestatement/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='finance:receivablestatement:query' AND a.web_perms=a.api_perms);
SET @m_finance_receipt = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FINANCE_RECEIPT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/finance/receipt/list' AND p.component='/business/finance/receipt/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='finance:receipt:query' AND a.web_perms=a.api_perms);
SET @m_finance_payableopening = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FINANCE_PAYABLEOPENING' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/finance/payableopening/list' AND p.component='/business/finance/payableopening/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='finance:payableopening:query' AND a.web_perms=a.api_perms);
SET @m_finance_receivableopening = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FINANCE_RECEIVABLEOPENING' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/finance/receivableopening/list' AND p.component='/business/finance/receivableopening/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='finance:receivableopening:query' AND a.web_perms=a.api_perms);
SET @m_finance_advance = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FINANCE_ADVANCE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/finance/advance/list' AND p.component='/business/finance/advance/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='finance:advance:query' AND a.web_perms=a.api_perms);
SET @m_finance_receivableadjust = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FINANCE_RECEIVABLEADJUST' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/finance/receivableadjust/list' AND p.component='/business/finance/receivableadjust/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='finance:receivableadjust:query' AND a.web_perms=a.api_perms);
SET @m_material_overage_control = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MATERIAL_OVERAGE_CONTROL' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/material/overage-control/list' AND p.component='/business/material/overage-control/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='material:control:query' AND a.web_perms=a.api_perms);
SET @m_finance_receivable_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='FINANCE_RECEIVABLE_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_data_center_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='DATA_CENTER_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_development_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='DEVELOPMENT_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_mps_cost = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MPS_COST' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cost/list' AND p.component='/business/cost/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='mps:cost:query' AND a.web_perms=a.api_perms);
SET @m_cooperation_outside = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_OUTSIDE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/outside/list' AND p.component='/business/cooperation/outside/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='cooperation:outside:query' AND a.web_perms=a.api_perms);
SET @m_finance_ledger = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FINANCE_LEDGER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/finance/ledger/list' AND p.component='/business/finance/ledger/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='finance:ledger:query' AND a.web_perms=a.api_perms);
SET @m_stock_summary = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_SUMMARY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/summary/list' AND p.component='/business/stock/summary/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:summary:query' AND a.web_perms=a.api_perms);
SET @m_stock_report = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_REPORT' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/report/list' AND p.component='/business/stock/report/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:report:query' AND a.web_perms=a.api_perms);
SET @m_stock_warning = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_WARNING' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/warning/list' AND p.component='/business/stock/warning/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='stock:warning:query' AND a.web_perms=a.api_perms);
SET @m_archive_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='ARCHIVE_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_material_fabric_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='MATERIAL_FABRIC_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);
SET @m_finished_out_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='FINISHED_OUT_ROOT' AND p.menu_type=1 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0);

-- 缺少前置、重放、同名同位或发现残留授权时，主键取空，首条插入失败。
SET @menu_id = (
    SELECT m.last_id FROM (
        SELECT COALESCE(MAX(id),0) AS last_id,COUNT(CASE WHEN menu_no IN ('FINANCE_VOUCHER','FINANCE_BOOK','FINANCE_TEMPLATE','ATTENDANCE_RULE','ATTENDANCE_RECORD','ATTENDANCE_SUMMARY','PRODUCT_LABEL','STOCK_FRAME','BASIC_CONTRACT_PARTY','BASIC_CONTRACT_TITLE','BASIC_AGREEMENT','BASIC_CAPACITY','COST_SHARE','ORDER_CUSTOM','BASIC_FREIGHT','BASIC_TRADE','CUTTING_PLAN','DISPATCH_JOB','PRODUCT_IMAGE_SEARCH','STOCK_INCOMING','STOCK_DELIVERY_MONTH','PRODUCT_PATTERN','PRODUCT_CRAFT_BANK','FINANCE_MONTH_COST','SALES_PACKAGING','STOCK_PACKING','BASIC_PALLET','BASIC_PURPOSE','BASIC_PAY_METHOD','PARTNER_ACCOUNT_CHANGE','PERFORMANCE_ACCOUNT','PERFORMANCE_RULE','PERSONNEL_EMPLOYEE','PERSONNEL_TEAM','PERSONNEL_CAPACITY','QUALITY_PHYSICAL','PIECE_STOCK','QUALITY_CRITERION','FINANCE_RECEIVABLEEXPENSE','STOCK_CONSUMECOUNT','STOCK_CONSUMEIN','STOCK_CONSUMEOUT','STOCK_CONSUMETRANSFER','STOCK_TOOLCOUNT','STOCK_TOOLIN','STOCK_TOOLOUT','STOCK_TOOLTRANSFER','PRINT_WORKBENCH','DESIGN_TASK','BID_PROJECT','STOCK_MOVEMENT','PRODUCT_PRICE_RATIO','PRODUCT_SIZE_TRANSLATE','PRODUCT_APPLICATION','MATERIAL_DEVELOPMENT','STOCK_TOOL','STOCK_CONSUME','FINANCE_TRADE_FEE','STOCK_TRANSPORT','WORKPAY_SHEET','QUALITY_WORKSHOP')
              OR TRIM(LEADING '/' FROM path) IN ('business/attendance/record/list','business/attendance/record/list.vue','business/attendance/rule/list','business/attendance/rule/list.vue','business/attendance/summary/list','business/attendance/summary/list.vue','business/basic/agreement/list','business/basic/agreement/list.vue','business/basic/capacity/list','business/basic/capacity/list.vue','business/basic/contract-party/list','business/basic/contract-party/list.vue','business/basic/contract-title/list','business/basic/contract-title/list.vue','business/basic/freight/list','business/basic/freight/list.vue','business/basic/pallet/list','business/basic/pallet/list.vue','business/basic/pay-method/list','business/basic/pay-method/list.vue','business/basic/purpose/list','business/basic/purpose/list.vue','business/basic/trade/list','business/basic/trade/list.vue','business/cost/share/list','business/cost/share/list.vue','business/cutting/plan/list','business/cutting/plan/list.vue','business/dispatch/list','business/dispatch/list.vue','business/finance/book/list','business/finance/book/list.vue','business/finance/month-cost/list','business/finance/month-cost/list.vue','business/finance/receivableexpense/list','business/finance/receivableexpense/list.vue','business/finance/template/list','business/finance/template/list.vue','business/finance/tradefee/list','business/finance/tradefee/list.vue','business/finance/voucher/list','business/finance/voucher/list.vue','business/material/development/list','business/material/development/list.vue','business/order/custom/list','business/order/custom/list.vue','business/partner/account-change/list','business/partner/account-change/list.vue','business/performance/account/list','business/performance/account/list.vue','business/performance/rule/list','business/performance/rule/list.vue','business/personnel/capacity/list','business/personnel/capacity/list.vue','business/personnel/employee/list','business/personnel/employee/list.vue','business/personnel/team/list','business/personnel/team/list.vue','business/pieces/stock/list','business/pieces/stock/list.vue','business/print/workbench/list','business/print/workbench/list.vue','business/product/application/list','business/product/application/list.vue','business/product/craft-bank/list','business/product/craft-bank/list.vue','business/product/image-search/list','business/product/image-search/list.vue','business/product/label/list','business/product/label/list.vue','business/product/pattern/list','business/product/pattern/list.vue','business/product/price-ratio/list','business/product/price-ratio/list.vue','business/product/size-translate/list','business/product/size-translate/list.vue','business/project/bid/list','business/project/bid/list.vue','business/project/design/list','business/project/design/list.vue','business/quality/criterion/list','business/quality/criterion/list.vue','business/quality/physical/list','business/quality/physical/list.vue','business/quality/workshop/list','business/quality/workshop/list.vue','business/sales/packaging/list','business/sales/packaging/list.vue','business/stock/consume/list','business/stock/consume/list.vue','business/stock/consumecount/list','business/stock/consumecount/list.vue','business/stock/consumein/list','business/stock/consumein/list.vue','business/stock/consumeout/list','business/stock/consumeout/list.vue','business/stock/consumetransfer/list','business/stock/consumetransfer/list.vue','business/stock/delivery-month/list','business/stock/delivery-month/list.vue','business/stock/frame/list','business/stock/frame/list.vue','business/stock/incoming/list','business/stock/incoming/list.vue','business/stock/movement/list','business/stock/movement/list.vue','business/stock/packing/list','business/stock/packing/list.vue','business/stock/tool/list','business/stock/tool/list.vue','business/stock/toolcount/list','business/stock/toolcount/list.vue','business/stock/toolin/list','business/stock/toolin/list.vue','business/stock/toolout/list','business/stock/toolout/list.vue','business/stock/tooltransfer/list','business/stock/tooltransfer/list.vue','business/stock/transport/list','business/stock/transport/list.vue','business/workpay/sheet/list','business/workpay/sheet/list.vue')
              OR TRIM(LEADING '/' FROM component) IN ('business/attendance/record/list','business/attendance/record/list.vue','business/attendance/rule/list','business/attendance/rule/list.vue','business/attendance/summary/list','business/attendance/summary/list.vue','business/basic/agreement/list','business/basic/agreement/list.vue','business/basic/capacity/list','business/basic/capacity/list.vue','business/basic/contract-party/list','business/basic/contract-party/list.vue','business/basic/contract-title/list','business/basic/contract-title/list.vue','business/basic/freight/list','business/basic/freight/list.vue','business/basic/pallet/list','business/basic/pallet/list.vue','business/basic/pay-method/list','business/basic/pay-method/list.vue','business/basic/purpose/list','business/basic/purpose/list.vue','business/basic/trade/list','business/basic/trade/list.vue','business/cost/share/list','business/cost/share/list.vue','business/cutting/plan/list','business/cutting/plan/list.vue','business/dispatch/list','business/dispatch/list.vue','business/finance/book/list','business/finance/book/list.vue','business/finance/month-cost/list','business/finance/month-cost/list.vue','business/finance/receivableexpense/list','business/finance/receivableexpense/list.vue','business/finance/template/list','business/finance/template/list.vue','business/finance/tradefee/list','business/finance/tradefee/list.vue','business/finance/voucher/list','business/finance/voucher/list.vue','business/material/development/list','business/material/development/list.vue','business/order/custom/list','business/order/custom/list.vue','business/partner/account-change/list','business/partner/account-change/list.vue','business/performance/account/list','business/performance/account/list.vue','business/performance/rule/list','business/performance/rule/list.vue','business/personnel/capacity/list','business/personnel/capacity/list.vue','business/personnel/employee/list','business/personnel/employee/list.vue','business/personnel/team/list','business/personnel/team/list.vue','business/pieces/stock/list','business/pieces/stock/list.vue','business/print/workbench/list','business/print/workbench/list.vue','business/product/application/list','business/product/application/list.vue','business/product/craft-bank/list','business/product/craft-bank/list.vue','business/product/image-search/list','business/product/image-search/list.vue','business/product/label/list','business/product/label/list.vue','business/product/pattern/list','business/product/pattern/list.vue','business/product/price-ratio/list','business/product/price-ratio/list.vue','business/product/size-translate/list','business/product/size-translate/list.vue','business/project/bid/list','business/project/bid/list.vue','business/project/design/list','business/project/design/list.vue','business/quality/criterion/list','business/quality/criterion/list.vue','business/quality/physical/list','business/quality/physical/list.vue','business/quality/workshop/list','business/quality/workshop/list.vue','business/sales/packaging/list','business/sales/packaging/list.vue','business/stock/consume/list','business/stock/consume/list.vue','business/stock/consumecount/list','business/stock/consumecount/list.vue','business/stock/consumein/list','business/stock/consumein/list.vue','business/stock/consumeout/list','business/stock/consumeout/list.vue','business/stock/consumetransfer/list','business/stock/consumetransfer/list.vue','business/stock/delivery-month/list','business/stock/delivery-month/list.vue','business/stock/frame/list','business/stock/frame/list.vue','business/stock/incoming/list','business/stock/incoming/list.vue','business/stock/movement/list','business/stock/movement/list.vue','business/stock/packing/list','business/stock/packing/list.vue','business/stock/tool/list','business/stock/tool/list.vue','business/stock/toolcount/list','business/stock/toolcount/list.vue','business/stock/toolin/list','business/stock/toolin/list.vue','business/stock/toolout/list','business/stock/toolout/list.vue','business/stock/tooltransfer/list','business/stock/tooltransfer/list.vue','business/stock/transport/list','business/stock/transport/list.vue','business/workpay/sheet/list','business/workpay/sheet/list.vue')
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(supply:subject:hierarchy|supply:subject:print|finance:voucher:query|finance:voucher:add|finance:voucher:update|finance:voucher:approve|finance:voucher:unapprove|finance:voucher:batchApprove|finance:voucher:batchUnapprove|finance:voucher:void)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:voucher:upload|finance:voucher:retry|finance:voucher:withdraw|finance:voucher:generate|finance:voucher:external|finance:voucher:export|finance:voucher:import|design:financeVoucher:edit|design:financeVoucher:fields|design:financeVoucher:layout)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:financeVoucher:required|design:financeVoucher:buttons|design:financeVoucher:rows|design:financeVoucher:remove|design:financeVoucher:publish|finance:book:query|finance:book:add|finance:book:update|finance:book:enable|finance:book:disable)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:financeBook:edit|design:financeBook:fields|design:financeBook:layout|design:financeBook:required|design:financeBook:buttons|design:financeBook:remove|design:financeBook:publish|finance:template:query|finance:template:add|finance:template:update)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:template:enable|finance:template:disable|design:financeTemplate:edit|design:financeTemplate:fields|design:financeTemplate:layout|design:financeTemplate:required|design:financeTemplate:buttons|design:financeTemplate:remove|design:financeTemplate:publish|attendance:rule:query)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(attendance:rule:add|attendance:rule:update|design:attendanceRule:edit|design:attendanceRule:fields|design:attendanceRule:layout|design:attendanceRule:required|design:attendanceRule:buttons|design:attendanceRule:remove|design:attendanceRule:publish|attendance:record:query)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(attendance:record:add|attendance:record:update|attendance:record:approve|attendance:record:reverse|attendance:record:reject|attendance:record:cancel|attendance:record:restore|design:attendanceRecord:edit|design:attendanceRecord:fields|design:attendanceRecord:layout)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:attendanceRecord:required|design:attendanceRecord:buttons|design:attendanceRecord:remove|design:attendanceRecord:publish|attendance:summary:query|attendance:summary:salary|product:label:query|product:label:add|product:label:update|product:label:remove)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(product:label:approve|product:label:revoke|product:label:clear|product:label:print|product:label:reprint|product:label:export|product:label:import|design:productLabel:edit|design:productLabel:fields|design:productLabel:layout)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:productLabel:required|design:productLabel:buttons|design:productLabel:rows|design:productLabel:remove|design:productLabel:publish|stock:frame:query|stock:frame:add|stock:frame:update|stock:frame:delete|stock:frame:approve)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:frame:unapprove|stock:frame:void|stock:frame:post|stock:frame:reverse|stock:frame:pack|stock:frame:unpack|stock:frame:import|stock:frame:export|stock:frame:generate|stock:frame:print)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:stockFrame:edit|design:stockFrame:fields|design:stockFrame:layout|design:stockFrame:required|design:stockFrame:buttons|design:stockFrame:rows|design:stockFrame:remove|design:stockFrame:publish|design:stockFrame:webhook|basic:contractParty:query)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(basic:contractParty:add|basic:contractParty:update|basic:contractParty:share|design:basicContractParty:edit|design:basicContractParty:fields|design:basicContractParty:layout|design:basicContractParty:required|design:basicContractParty:buttons|design:basicContractParty:remove|design:basicContractParty:publish)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(basic:contractTitle:query|basic:contractTitle:add|basic:contractTitle:update|design:basicContractTitle:edit|design:basicContractTitle:fields|design:basicContractTitle:layout|design:basicContractTitle:required|design:basicContractTitle:buttons|design:basicContractTitle:remove|design:basicContractTitle:publish)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(basic:agreement:query|basic:agreement:add|basic:agreement:update|basic:agreement:copy|basic:agreement:approve|basic:agreement:unapprove|design:basicAgreement:edit|design:basicAgreement:fields|design:basicAgreement:layout|design:basicAgreement:required)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:basicAgreement:buttons|design:basicAgreement:remove|design:basicAgreement:publish|basic:capacity:query|basic:capacity:add|basic:capacity:update|basic:capacity:generate|design:basicCapacity:edit|design:basicCapacity:fields|design:basicCapacity:layout)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:basicCapacity:required|design:basicCapacity:buttons|design:basicCapacity:remove|design:basicCapacity:publish|cost:share:query|cost:share:add|cost:share:update|cost:share:append|cost:share:recalculate|cost:share:adjust)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(cost:share:approve|cost:share:revoke|cost:share:post|cost:share:reverse|cost:share:cancel|cost:share:voucher|cost:share:export|cost:share:import|design:costShare:edit|design:costShare:fields)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:costShare:layout|design:costShare:required|design:costShare:buttons|design:costShare:rows|design:costShare:remove|design:costShare:publish|stock:count:collect|stock:count:scan|stock:count:scanFrame|stock:count:submit)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:count:withdraw|stock:count:print|stock:count:workbook|stock:count:fabric|stock:count:accessory|stock:count:finished|order:custom:query|order:custom:add|order:custom:update|order:custom:submit)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(order:custom:withdraw|order:custom:approve|order:custom:unapprove|order:custom:finance|order:custom:unfinance|order:custom:produce|order:custom:reverse|order:custom:cancel|order:custom:importSales|order:custom:import)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(order:custom:export|design:orderCustom:edit|design:orderCustom:fields|design:orderCustom:layout|design:orderCustom:required|design:orderCustom:buttons|design:orderCustom:rows|design:orderCustom:remove|design:orderCustom:publish|basic:freight:query)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(basic:freight:add|basic:freight:update|basic:freight:delete|basic:freight:disabled|basic:freight:export|basic:freight:import|basic:freight:approve|basic:freight:revoke|basic:freight:match|basic:freight:history)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(basic:freight:adjust|design:basicFreight:edit|design:basicFreight:fields|design:basicFreight:layout|design:basicFreight:required|design:basicFreight:buttons|design:basicFreight:remove|design:basicFreight:publish|basic:trade:query|basic:trade:add)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(basic:trade:update|basic:trade:delete|basic:trade:disabled|basic:trade:export|basic:trade:adjust|design:basicTrade:edit|design:basicTrade:fields|design:basicTrade:layout|design:basicTrade:required|design:basicTrade:buttons)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:basicTrade:remove|design:basicTrade:publish|basic:deliveryaddress:default|basic:deliveryaddress:print|cutting:plan:query|cutting:plan:add|cutting:plan:update|cutting:plan:approve|cutting:plan:unapprove|cutting:plan:void)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(cutting:plan:split|cutting:plan:scan|cutting:plan:unscan|cutting:plan:exception|cutting:plan:restore|design:cuttingPlan:edit|design:cuttingPlan:fields|design:cuttingPlan:layout|design:cuttingPlan:required|design:cuttingPlan:buttons)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:cuttingPlan:remove|design:cuttingPlan:publish|supply:fabricdelivery:barcode|supply:fabricdelivery:split|supply:fabricdelivery:sign|supply:fabricdelivery:unsign|supply:fabricdelivery:dispatch|supply:fabricdelivery:overage|supply:fabricdelivery:allocate|supply:fabricdelivery:print)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(supply:accessorydelivery:barcode|supply:accessorydelivery:split|supply:accessorydelivery:sign|supply:accessorydelivery:unsign|supply:accessorydelivery:dispatch|supply:accessorydelivery:overage|supply:accessorydelivery:allocate|supply:accessorydelivery:print|dispatch:job:query|dispatch:job:add)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(dispatch:job:update|dispatch:job:approve|dispatch:job:revoke|dispatch:job:confirm|dispatch:job:unconfirm|dispatch:job:online|dispatch:job:offline|dispatch:job:supplement|dispatch:job:adjust|dispatch:job:handover)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(dispatch:job:receive|dispatch:job:rework|dispatch:job:repair|dispatch:job:reverse|dispatch:job:cancel|design:dispatchJob:edit|design:dispatchJob:fields|design:dispatchJob:layout|design:dispatchJob:required|design:dispatchJob:buttons)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:dispatchJob:remove|design:dispatchJob:publish|stock:finished:skc|stock:finished:trace|stock:finished:rebatch|stock:finished:merge|stock:finished:noteAdd|stock:finished:noteUpdate|design:stockFinishedNote:edit|design:stockFinishedNote:fields)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:stockFinishedNote:layout|design:stockFinishedNote:required|design:stockFinishedNote:buttons|design:stockFinishedNote:remove|design:stockFinishedNote:publish|order:purchaseprogress:reply|order:purchaseprogress:cancelReply|order:purchaseprogress:remind|order:purchaseprogress:closeLine|order:purchaseprogress:reopenLine)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(order:purchaseprogress:noteAdd|order:purchaseprogress:noteUpdate|design:purchaseProgressNote:edit|design:purchaseProgressNote:fields|design:purchaseProgressNote:layout|design:purchaseProgressNote:required|design:purchaseProgressNote:buttons|design:purchaseProgressNote:remove|design:purchaseProgressNote:publish|mps:order:reverseOrder)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(mps:order:refreshBom|mps:order:print|product:item:materialApprove|product:item:materialRevoke|product:item:partsApprove|product:item:partsRevoke|product:item:imagesApprove|product:item:imagesRevoke|product:item:attachmentsApprove|product:item:attachmentsRevoke)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(product:item:importAttachments|product:item:importSample|product:item:customerApprove|product:item:customerRevoke|product:item:print|product:item:formalize|product:item:design|product:item:batchApprove|product:item:batchRevoke|product:item:quote)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(product:item:unquote|product:item:force|product:item:syncPeers|product:item:generateColors|product:item:send|product:item:paperApprove|product:item:paperRevoke|product:item:paperBatch|sales:order:delivery|sales:order:produce)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(sales:order:print|sample:order:finance|sample:order:unfinance|sample:order:sendFactory|sample:order:cancelFactory|sample:order:transferProduction|sample:order:print|sample:order:stock|sample:order:stockIn|sample:order:stockOut)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(sample:order:stockReverse|sample:review:reconsider|sample:review:print|sample:progress:close|sample:progress:reopen|sample:progress:print|product:customerPrice:batchUpdate|order:track:noteAdd|order:track:noteUpdate|design:orderTrackNote:edit)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:orderTrackNote:fields|design:orderTrackNote:layout|design:orderTrackNote:required|design:orderTrackNote:buttons|design:orderTrackNote:remove|design:orderTrackNote:publish|material:conversion:move|material:conversion:history|material:conversion:print|product:imageSearch:query)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:incoming:query|stock:incoming:add|stock:incoming:update|stock:incoming:receive|stock:incoming:ship|stock:incoming:return|stock:incoming:settle|stock:incoming:approve|stock:incoming:unapprove|stock:incoming:post)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:incoming:reverse|stock:incoming:cancel|stock:incoming:export|design:stockIncoming:edit|design:stockIncoming:fields|design:stockIncoming:layout|design:stockIncoming:required|design:stockIncoming:buttons|design:stockIncoming:remove|design:stockIncoming:publish)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:selfin:financeApprove|stock:selfin:financeReverse|stock:selfin:proofApprove|stock:selfin:autoSale|stock:selfin:print|cooperation:buyin:financeApprove|cooperation:buyin:financeReverse|cooperation:buyin:proofApprove|cooperation:buyin:autoSale|cooperation:buyin:print)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(cooperation:processin:financeApprove|cooperation:processin:financeReverse|cooperation:processin:proofApprove|cooperation:processin:autoSale|cooperation:processin:print|stock:factoryreject:price|stock:factoryreject:print|notice:fabric:split|notice:fabric:undoSplit|notice:fabric:autoIssue)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(notice:fabric:forceOut|notice:fabric:forceReview|notice:fabric:undoForce|notice:fabric:countResidue|notice:fabric:print|notice:accessory:split|notice:accessory:undoSplit|notice:accessory:autoIssue|notice:accessory:forceOut|notice:accessory:forceReview)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(notice:accessory:undoForce|notice:accessory:countResidue|notice:accessory:print|stock:month:lock|stock:month:unlock|stock:month:recalculate|stock:month:batchClose|stock:month:noteAdd|stock:month:noteUpdate|design:stockMonthNote:edit)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:stockMonthNote:fields|design:stockMonthNote:layout|design:stockMonthNote:required|design:stockMonthNote:buttons|design:stockMonthNote:remove|design:stockMonthNote:publish|stock:materialMonth:lock|stock:materialMonth:unlock|stock:materialMonth:recalculate|stock:materialMonth:batchClose)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:materialMonth:noteAdd|stock:materialMonth:noteUpdate|design:stockMaterialMonthNote:edit|design:stockMaterialMonthNote:fields|design:stockMaterialMonthNote:layout|design:stockMaterialMonthNote:required|design:stockMaterialMonthNote:buttons|design:stockMaterialMonthNote:remove|design:stockMaterialMonthNote:publish|stock:deliveryMonth:query)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:deliveryMonth:close|stock:deliveryMonth:reopen|material:category:reorder|material:category:print|material:item:apply|material:item:approve|material:item:revoke|material:item:merge|material:item:barcode|material:item:print)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(material:accessory:apply|material:accessory:approve|material:accessory:revoke|material:accessory:merge|material:accessory:barcode|material:accessory:print|product:pattern:query|product:pattern:add|product:pattern:update|product:pattern:copy)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(product:pattern:approve|product:pattern:unapprove|product:pattern:history|product:pattern:export|product:pattern:approveIe|product:pattern:unapproveIe|product:pattern:applyBank|product:pattern:import|design:productPattern:edit|design:productPattern:fields)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:productPattern:layout|design:productPattern:required|design:productPattern:buttons|design:productPattern:rows|design:productPattern:remove|design:productPattern:publish|product:craftBank:query|product:craftBank:add|product:craftBank:update|product:craftBank:copy)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(product:craftBank:approve|product:craftBank:unapprove|product:craftBank:history|product:craftBank:export|product:craftBank:import|design:productCraftBank:edit|design:productCraftBank:fields|design:productCraftBank:layout|design:productCraftBank:required|design:productCraftBank:buttons)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:productCraftBank:rows|design:productCraftBank:remove|design:productCraftBank:publish|finance:monthCost:query|finance:monthCost:adjust|finance:monthCost:approve|finance:monthCost:revoke|finance:monthCost:close|finance:monthCost:reopen|finance:monthCost:lock)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:monthCost:unlock|finance:monthCost:force|finance:monthCost:export|finance:monthCost:noteAdd|finance:monthCost:noteUpdate|design:financeMonthCost:edit|design:financeMonthCost:fields|design:financeMonthCost:layout|design:financeMonthCost:required|design:financeMonthCost:buttons)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:financeMonthCost:remove|design:financeMonthCost:publish|order:productionorder:holdFinished|order:productionorder:releaseFinished|order:productionorder:adjustBom|order:productionorder:refreshBom|order:productionorder:print|order:productionorder:submit|order:productionorder:withdraw|order:productionorder:release)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(order:productionorder:recall|order:productionorder:approveColors|order:productionorder:unapproveColors|order:productionorder:approvePacking|order:productionorder:unapprovePacking|order:productionorder:approveHours|order:productionorder:unapproveHours|order:productionorder:approveInstructions|order:productionorder:unapproveInstructions|order:productionorder:approveFabric)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(order:productionorder:unapproveFabric|order:productionorder:approveAccessory|order:productionorder:unapproveAccessory|order:productionorder:sandboxImport|stock:allocate:ship|stock:allocate:pack|stock:allocate:relocate|stock:allocate:print|stock:sale:priceReview|stock:sale:undoPriceReview)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:sale:financeReview|stock:sale:undoFinanceReview|stock:sale:receive|stock:sale:undoReceive|stock:sale:print|stock:sale:settlement|stock:sale:closeSettlement|stock:sale:reopenSettlement|stock:sale:transferSettlement|stock:sale:reviewSettlement)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:sale:unreviewSettlement|stock:sale:cancelSettlement|sales:packaging:query|sales:packaging:add|sales:packaging:update|sales:packaging:copy|sales:packaging:disabled|sales:packaging:delete|sales:packaging:quote|sales:packaging:history)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(sales:packaging:import|sales:packaging:export|design:salesPackaging:edit|design:salesPackaging:fields|design:salesPackaging:layout|design:salesPackaging:required|design:salesPackaging:buttons|design:salesPackaging:rows|design:salesPackaging:remove|design:salesPackaging:publish)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:packing:query|stock:packing:add|stock:packing:update|stock:packing:suspend|stock:packing:resume|stock:packing:stop|stock:packing:start|stock:packing:scan|stock:packing:unpack|stock:packing:regroup)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:packing:seal|stock:packing:open|stock:packing:inspect|stock:packing:post|stock:packing:reverse|stock:packing:cancel|stock:packing:print|stock:packing:import|stock:packing:export|design:stockPacking:edit)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:stockPacking:fields|design:stockPacking:layout|design:stockPacking:required|design:stockPacking:buttons|design:stockPacking:rows|design:stockPacking:remove|design:stockPacking:publish|basic:pallet:query|basic:pallet:add|basic:pallet:update)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(basic:pallet:delete|basic:pallet:load|basic:pallet:unload|basic:pallet:report|basic:pallet:export|basic:pallet:import|design:basicPallet:edit|design:basicPallet:fields|design:basicPallet:layout|design:basicPallet:required)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:basicPallet:buttons|design:basicPallet:rows|design:basicPallet:remove|design:basicPallet:publish|design:basicPallet:webhook|finance:payableadjust:submit|finance:payableadjust:withdraw|finance:payableadjust:print|finance:payableexpense:submit|finance:payableexpense:withdraw)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:payableexpense:financeCheck|finance:payableexpense:financeUndo|finance:payableexpense:print|finance:payablestatement:submit|finance:payablestatement:withdraw|finance:payablestatement:financeCheck|finance:payablestatement:financeUndo|finance:payablestatement:managerCheck|finance:payablestatement:managerUndo|finance:payablestatement:invoice)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:payablestatement:invoiceCheck|finance:payablestatement:invoiceUndo|finance:payablestatement:confirmLines|finance:payablestatement:resetLines|finance:payablestatement:price|finance:payablestatement:group|finance:payablestatement:print|finance:prepayment:submit|finance:prepayment:withdraw|finance:prepayment:financeCheck)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:prepayment:financeUndo|finance:prepayment:managerCheck|finance:prepayment:managerUndo|finance:prepayment:cashierCheck|finance:prepayment:cashierUndo|finance:prepayment:invoice|finance:prepayment:invoiceCheck|finance:prepayment:invoiceUndo|finance:prepayment:factoryBatch|finance:prepayment:close)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:prepayment:purchaseRequest|finance:prepayment:print|finance:payout:submit|finance:payout:withdraw|finance:payout:financeCheck|finance:payout:financeUndo|finance:payout:cashierCheck|finance:payout:cashierUndo|finance:payout:invoice|finance:payout:invoiceCheck)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:payout:invoiceUndo|finance:payout:print|basic:purpose:query|basic:purpose:add|basic:purpose:update|basic:purpose:delete|design:basicPurpose:edit|design:basicPurpose:fields|design:basicPurpose:layout|design:basicPurpose:required)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:basicPurpose:buttons|design:basicPurpose:remove|design:basicPurpose:publish|basic:payMethod:query|basic:payMethod:add|basic:payMethod:update|basic:payMethod:delete|basic:payMethod:move|design:basicPayMethod:edit|design:basicPayMethod:fields)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:basicPayMethod:layout|design:basicPayMethod:required|design:basicPayMethod:buttons|design:basicPayMethod:remove|design:basicPayMethod:publish|partner:accountChange:query|partner:accountChange:add|partner:accountChange:update|partner:accountChange:delete|partner:accountChange:approve)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(partner:accountChange:revoke|design:partnerAccountChange:edit|design:partnerAccountChange:fields|design:partnerAccountChange:layout|design:partnerAccountChange:required|design:partnerAccountChange:buttons|design:partnerAccountChange:remove|design:partnerAccountChange:publish|performance:account:query|performance:account:add)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(performance:account:update|performance:account:approve|performance:account:unapprove|performance:account:history|performance:account:export|performance:account:pending|performance:account:generate|performance:account:close|performance:account:reopen|performance:account:remove)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(performance:account:deleted|design:performanceAccount:edit|design:performanceAccount:fields|design:performanceAccount:layout|design:performanceAccount:required|design:performanceAccount:buttons|design:performanceAccount:remove|design:performanceAccount:publish|performance:rule:query|performance:rule:add)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(performance:rule:update|performance:rule:approve|performance:rule:unapprove|performance:rule:history|performance:rule:export|design:performanceRule:edit|design:performanceRule:fields|design:performanceRule:layout|design:performanceRule:required|design:performanceRule:buttons)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:performanceRule:remove|design:performanceRule:publish|personnel:employee:query|personnel:employee:add|personnel:employee:update|design:personnelEmployee:edit|design:personnelEmployee:fields|design:personnelEmployee:layout|design:personnelEmployee:required|design:personnelEmployee:buttons)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:personnelEmployee:remove|design:personnelEmployee:publish|personnel:team:query|personnel:team:add|personnel:team:update|design:personnelTeam:edit|design:personnelTeam:fields|design:personnelTeam:layout|design:personnelTeam:required|design:personnelTeam:buttons)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:personnelTeam:remove|design:personnelTeam:publish|personnel:capacity:query|personnel:capacity:add|personnel:capacity:update|design:personnelCapacity:edit|design:personnelCapacity:fields|design:personnelCapacity:layout|design:personnelCapacity:required|design:personnelCapacity:buttons)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:personnelCapacity:remove|design:personnelCapacity:publish|quality:physical:query|quality:physical:add|quality:physical:update|quality:physical:generate|quality:physical:close|quality:physical:reopen|quality:physical:reject|quality:physical:restore)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(quality:physical:submit|quality:physical:withdraw|quality:physical:approve|quality:physical:unapprove|quality:physical:count|quality:physical:cancelCount|quality:physical:print|quality:physical:export|quality:physical:void|quality:physical:history)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(quality:physical:import|design:qualityPhysical:edit|design:qualityPhysical:fields|design:qualityPhysical:layout|design:qualityPhysical:required|design:qualityPhysical:buttons|design:qualityPhysical:rows|design:qualityPhysical:remove|design:qualityPhysical:publish|pieces:stock:query)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(pieces:stock:semiIn|pieces:stock:semiOut|pieces:stock:semiTransfer|pieces:stock:semiCount|pieces:stock:semiAdjust|pieces:stock:cutIn|pieces:stock:cutOut|pieces:stock:cutReturn|pieces:stock:cutTransfer|pieces:stock:cutIssue)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(pieces:stock:update|pieces:stock:approve|pieces:stock:unapprove|pieces:stock:post|pieces:stock:reverse|pieces:stock:void|pieces:stock:stock|pieces:stock:kits|pieces:stock:export|design:pieceStock:edit)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:pieceStock:fields|design:pieceStock:layout|design:pieceStock:required|design:pieceStock:buttons|design:pieceStock:remove|design:pieceStock:publish|order:task:approval|order:task:approve|order:task:reject|order:task:restart)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(order:task:retry|order:task:copy|order:task:warehouse|order:task:issue|order:task:receipt|order:task:print|supply:schedule:optimize|supply:schedule:move|supply:schedule:releaseGroup|supply:schedule:reverseGroup)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(supply:schedule:workload|supply:schedule:print|quality:criterion:query|quality:criterion:add|quality:criterion:update|quality:criterion:status|quality:criterion:export|quality:criterion:history|design:qualityCriterion:edit|design:qualityCriterion:fields)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:qualityCriterion:layout|design:qualityCriterion:required|design:qualityCriterion:buttons|design:qualityCriterion:remove|design:qualityCriterion:publish|product:category:print|product:category:sync|product:category:send|product:style:print|product:brand:print)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(product:brand:sync|product:color:print|product:color:sync|product:color:send|product:color:sendCategory|product:sizeGroup:print|product:sizeGroup:send|product:sizeGroup:sendSize|basic:currency:print|basic:country:print)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(basic:company:print|basic:transport:print|basic:warehouseRule:print|basic:deliverycategory:print|basic:deliverycompany:print|basic:covenant:print|basic:bankaccount:print|product:standard:print|order:fabricpurchase:print|order:accessorypurchase:print)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(order:fabricrequisition:print|order:fabricrequisition:submit|order:fabricrequisition:withdraw|order:fabricrequisition:finance|order:fabricrequisition:unfinance|order:accessoryrequisition:print|order:accessoryrequisition:submit|order:accessoryrequisition:withdraw|order:accessoryrequisition:finance|order:accessoryrequisition:unfinance)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(supply:receipt:print|supply:quality:print|supply:fabricquality:print|supply:fabricquality:shortageCount|supply:accessoryquality:print|supply:inbound:print|supply:inbound:forceApprove|supply:inbound:financeApprove|supply:inbound:financeReverse|supply:reject:print)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(supply:return:print|supply:hold:print|supply:transit:print|supply:issue:print|supply:extra:print|supply:refund:print|supply:bom:print|supply:substitute:print|supply:rate:print|supply:progress:print)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(supply:outsource:print|supply:accept:print|supply:settlement:print|supply:payment:print|material:pricing:print|quality:plan:print|sample:quote:print|sample:quote:finance|sample:quote:unfinance|sample:quote:sign)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(sample:quote:unsign|sample:quote:reprice|sample:quote:copyCrafts|sample:schedule:print|sample:loan:print|sample:loan:stockPost|sample:loan:stockReverse|sample:capacity:print|sample:wage:print|sample:wage:batch)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(cooperation:buy:print|cooperation:buyreturn:print|cooperation:process:print|cooperation:fabricpick:print|cooperation:accessorypick:print|cooperation:processreturn:print|cooperation:settle:print|cooperation:settle:settlement|cooperation:settle:generateFee|cooperation:settle:adjustSettlement)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(cooperation:settle:reviewSettlement|cooperation:settle:unreviewSettlement|cooperation:settle:paySettlement|cooperation:settle:reversePayment|cooperation:settle:cancelSettlement|cooperation:material:print|cooperation:fabricissue:print|cooperation:accessoryissue:print|cooperation:fabricin:print|cooperation:accessoryin:print)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(cooperation:refund:print|cooperation:consume:print|stock:transfer:print|stock:transfer:fabric|stock:transfer:accessory|stock:transfer:color|stock:transfer:reclassify|stock:transfer:rebatch|stock:transfer:release|stock:transfer:restore)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:transfer:scan|stock:transfer:forceapprove|stock:adjust:print|stock:otherin:print|stock:otherin:opening|stock:otherin:stopcode|stock:otherin:startcode|stock:otherout:print|stock:roll:print|stock:roll:stopcode)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:roll:startcode|stock:safety:print|stock:salereturn:print|finance:receivablestatement:print|finance:receivablestatement:reject|finance:receivablestatement:financeApprove|finance:receivablestatement:financeRevoke|finance:receivablestatement:invoice|finance:receivablestatement:invoiceApprove|finance:receivablestatement:invoiceRevoke)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:receivablestatement:invoiceClear|finance:receivablestatement:group|finance:receipt:print|finance:receipt:reject|finance:receipt:financeApprove|finance:receipt:financeRevoke|finance:payableopening:print|finance:receivableopening:print|finance:advance:print|finance:advance:reject)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:advance:financeApprove|finance:advance:financeRevoke|finance:advance:invoice|finance:advance:invoiceApprove|finance:advance:invoiceRevoke|finance:advance:invoiceClear|finance:advance:pool|finance:advance:generate|finance:advance:closePool|finance:advance:reopenPool)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:receivableadjust:print|material:control:print|finance:receivableexpense:print|finance:receivableexpense:query|finance:receivableexpense:add|finance:receivableexpense:update|finance:receivableexpense:approve|finance:receivableexpense:unapprove|finance:receivableexpense:post|finance:receivableexpense:reverse)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:receivableexpense:void|finance:receivableexpense:import|finance:receivableexpense:export|finance:receivableexpense:matchQuery|finance:receivableexpense:reject|finance:receivableexpense:financeApprove|finance:receivableexpense:financeRevoke|design:financeReceivableexpense:edit|design:financeReceivableexpense:fields|design:financeReceivableexpense:layout)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:financeReceivableexpense:required|design:financeReceivableexpense:buttons|design:financeReceivableexpense:rows|design:financeReceivableexpense:remove|design:financeReceivableexpense:publish|design:financeReceivableexpense:webhook|stock:consumecount:print|stock:consumecount:query|stock:consumecount:add|stock:consumecount:update)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:consumecount:delete|stock:consumecount:approve|stock:consumecount:unapprove|stock:consumecount:void|stock:consumecount:import|stock:consumecount:export|stock:consumecount:post|stock:consumecount:reverse|design:stockConsumecount:edit|design:stockConsumecount:fields)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:stockConsumecount:layout|design:stockConsumecount:required|design:stockConsumecount:buttons|design:stockConsumecount:rows|design:stockConsumecount:remove|design:stockConsumecount:publish|design:stockConsumecount:webhook|stock:consumein:print|stock:consumein:query|stock:consumein:add)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:consumein:update|stock:consumein:delete|stock:consumein:approve|stock:consumein:unapprove|stock:consumein:void|stock:consumein:import|stock:consumein:export|stock:consumein:post|stock:consumein:reverse|design:stockConsumein:edit)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:stockConsumein:fields|design:stockConsumein:layout|design:stockConsumein:required|design:stockConsumein:buttons|design:stockConsumein:rows|design:stockConsumein:remove|design:stockConsumein:publish|design:stockConsumein:webhook|stock:consumeout:print|stock:consumeout:query)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:consumeout:add|stock:consumeout:update|stock:consumeout:delete|stock:consumeout:approve|stock:consumeout:unapprove|stock:consumeout:void|stock:consumeout:import|stock:consumeout:export|stock:consumeout:post|stock:consumeout:reverse)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:stockConsumeout:edit|design:stockConsumeout:fields|design:stockConsumeout:layout|design:stockConsumeout:required|design:stockConsumeout:buttons|design:stockConsumeout:rows|design:stockConsumeout:remove|design:stockConsumeout:publish|design:stockConsumeout:webhook|stock:consumetransfer:print)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:consumetransfer:query|stock:consumetransfer:add|stock:consumetransfer:update|stock:consumetransfer:delete|stock:consumetransfer:approve|stock:consumetransfer:unapprove|stock:consumetransfer:void|stock:consumetransfer:import|stock:consumetransfer:export|stock:consumetransfer:post)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:consumetransfer:reverse|design:stockConsumetransfer:edit|design:stockConsumetransfer:fields|design:stockConsumetransfer:layout|design:stockConsumetransfer:required|design:stockConsumetransfer:buttons|design:stockConsumetransfer:rows|design:stockConsumetransfer:remove|design:stockConsumetransfer:publish|design:stockConsumetransfer:webhook)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:toolcount:print|stock:toolcount:query|stock:toolcount:add|stock:toolcount:update|stock:toolcount:delete|stock:toolcount:approve|stock:toolcount:unapprove|stock:toolcount:void|stock:toolcount:import|stock:toolcount:export)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:toolcount:post|stock:toolcount:reverse|design:stockToolcount:edit|design:stockToolcount:fields|design:stockToolcount:layout|design:stockToolcount:required|design:stockToolcount:buttons|design:stockToolcount:rows|design:stockToolcount:remove|design:stockToolcount:publish)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:stockToolcount:webhook|stock:toolin:print|stock:toolin:query|stock:toolin:add|stock:toolin:update|stock:toolin:delete|stock:toolin:approve|stock:toolin:unapprove|stock:toolin:void|stock:toolin:import)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:toolin:export|stock:toolin:post|stock:toolin:reverse|design:stockToolin:edit|design:stockToolin:fields|design:stockToolin:layout|design:stockToolin:required|design:stockToolin:buttons|design:stockToolin:rows|design:stockToolin:remove)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:stockToolin:publish|design:stockToolin:webhook|stock:toolout:print|stock:toolout:query|stock:toolout:add|stock:toolout:update|stock:toolout:delete|stock:toolout:approve|stock:toolout:unapprove|stock:toolout:void)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:toolout:import|stock:toolout:export|stock:toolout:post|stock:toolout:reverse|design:stockToolout:edit|design:stockToolout:fields|design:stockToolout:layout|design:stockToolout:required|design:stockToolout:buttons|design:stockToolout:rows)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:stockToolout:remove|design:stockToolout:publish|design:stockToolout:webhook|stock:tooltransfer:print|stock:tooltransfer:query|stock:tooltransfer:add|stock:tooltransfer:update|stock:tooltransfer:delete|stock:tooltransfer:approve|stock:tooltransfer:unapprove)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:tooltransfer:void|stock:tooltransfer:import|stock:tooltransfer:export|stock:tooltransfer:post|stock:tooltransfer:reverse|design:stockTooltransfer:edit|design:stockTooltransfer:fields|design:stockTooltransfer:layout|design:stockTooltransfer:required|design:stockTooltransfer:buttons)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:stockTooltransfer:rows|design:stockTooltransfer:remove|design:stockTooltransfer:publish|design:stockTooltransfer:webhook|print:workbench:query|project:design:query|project:design:add|project:design:update|project:design:submit|project:design:withdraw)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(project:design:approve|project:design:reject|project:design:revoke|project:design:item|project:design:transfer|project:design:reverse|project:design:finish|project:design:review|project:design:cancel|project:design:export)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(project:design:import|design:designTask:edit|design:designTask:fields|design:designTask:layout|design:designTask:required|design:designTask:buttons|design:designTask:rows|design:designTask:remove|design:designTask:publish|project:bid:query)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(project:bid:add|project:bid:update|project:bid:submit|project:bid:withdraw|project:bid:approve|project:bid:reject|project:bid:revoke|project:bid:item|project:bid:transfer|project:bid:reverse)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(project:bid:confirm|project:bid:award|project:bid:archive|project:bid:unarchive|project:bid:cancel|project:bid:export|project:bid:import|design:bidProject:edit|design:bidProject:fields|design:bidProject:layout)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:bidProject:required|design:bidProject:buttons|design:bidProject:rows|design:bidProject:remove|design:bidProject:publish|mps:cost:noteAdd|mps:cost:noteUpdate|design:mpsCostNote:edit|design:mpsCostNote:fields|design:mpsCostNote:layout)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:mpsCostNote:required|design:mpsCostNote:buttons|design:mpsCostNote:remove|design:mpsCostNote:publish|cooperation:outside:noteAdd|cooperation:outside:noteUpdate|design:cooperationOutsideNote:edit|design:cooperationOutsideNote:fields|design:cooperationOutsideNote:layout|design:cooperationOutsideNote:required)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:cooperationOutsideNote:buttons|design:cooperationOutsideNote:remove|design:cooperationOutsideNote:publish|finance:ledger:noteAdd|finance:ledger:noteUpdate|design:financeLedgerNote:edit|design:financeLedgerNote:fields|design:financeLedgerNote:layout|design:financeLedgerNote:required|design:financeLedgerNote:buttons)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:financeLedgerNote:remove|design:financeLedgerNote:publish|stock:summary:noteAdd|stock:summary:noteUpdate|design:stockSummaryNote:edit|design:stockSummaryNote:fields|design:stockSummaryNote:layout|design:stockSummaryNote:required|design:stockSummaryNote:buttons|design:stockSummaryNote:remove)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:stockSummaryNote:publish|stock:report:noteAdd|stock:report:noteUpdate|design:stockReportNote:edit|design:stockReportNote:fields|design:stockReportNote:layout|design:stockReportNote:required|design:stockReportNote:buttons|design:stockReportNote:remove|design:stockReportNote:publish)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:warning:noteAdd|stock:warning:noteUpdate|design:stockWarningNote:edit|design:stockWarningNote:fields|design:stockWarningNote:layout|design:stockWarningNote:required|design:stockWarningNote:buttons|design:stockWarningNote:remove|design:stockWarningNote:publish|stock:movement:query)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:movement:export|product:priceRatio:query|product:priceRatio:add|product:priceRatio:update|product:priceRatio:delete|product:priceRatio:export|product:priceRatio:enable|product:priceRatio:disable|product:priceRatio:quote|product:priceRatio:charge)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(product:priceRatio:uncharge|design:productPriceRatio:edit|design:productPriceRatio:fields|design:productPriceRatio:layout|design:productPriceRatio:required|design:productPriceRatio:buttons|design:productPriceRatio:remove|design:productPriceRatio:publish|product:sizeTranslate:query|product:sizeTranslate:add)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(product:sizeTranslate:update|product:sizeTranslate:delete|product:sizeTranslate:export|product:sizeTranslate:resolve|design:productSizeTranslate:edit|design:productSizeTranslate:fields|design:productSizeTranslate:layout|design:productSizeTranslate:required|design:productSizeTranslate:buttons|design:productSizeTranslate:remove)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:productSizeTranslate:publish|product:application:query|product:application:add|product:application:update|product:application:withdraw|product:application:generate|product:application:delete|design:productApplication:edit|design:productApplication:fields|design:productApplication:layout)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:productApplication:required|design:productApplication:buttons|design:productApplication:remove|design:productApplication:publish|material:development:query|material:development:add|material:development:update|material:development:approve|material:development:revoke|material:development:close)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(material:development:reopen|material:development:export|material:development:history|design:materialDevelopment:edit|design:materialDevelopment:fields|design:materialDevelopment:layout|design:materialDevelopment:required|design:materialDevelopment:buttons|design:materialDevelopment:remove|design:materialDevelopment:publish)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:tool:query|stock:tool:export|stock:consume:query|stock:consume:export|finance:tradefee:query|finance:tradefee:add|finance:tradefee:update|finance:tradefee:source|finance:tradefee:submit|finance:tradefee:withdraw)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:tradefee:approve|finance:tradefee:unapprove|finance:tradefee:confirm|finance:tradefee:unconfirm|finance:tradefee:reject|finance:tradefee:finance|finance:tradefee:unfinance|finance:tradefee:refresh|finance:tradefee:verify|finance:tradefee:convert)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(finance:tradefee:void|finance:tradefee:history|finance:tradefee:export|design:financeTradeFee:edit|design:financeTradeFee:fields|design:financeTradeFee:layout|design:financeTradeFee:required|design:financeTradeFee:buttons|design:financeTradeFee:remove|design:financeTradeFee:publish)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:transport:query|stock:transport:add|stock:transport:update|stock:transport:submit|stock:transport:withdraw|stock:transport:approve|stock:transport:unapprove|stock:transport:dispatch|stock:transport:recall|stock:transport:finish)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(stock:transport:reopen|stock:transport:convert|stock:transport:cancelConversion|stock:transport:void|stock:transport:ticket|stock:transport:import|stock:transport:export|design:stockTransport:edit|design:stockTransport:fields|design:stockTransport:layout)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:stockTransport:required|design:stockTransport:buttons|design:stockTransport:rows|design:stockTransport:remove|design:stockTransport:publish|workpay:sheet:query|workpay:sheet:add|workpay:sheet:update|workpay:sheet:adjust|workpay:sheet:approve)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(workpay:sheet:revoke|workpay:sheet:post|workpay:sheet:reverse|workpay:sheet:void|workpay:sheet:export|workpay:sheet:import|design:workpaySheet:edit|design:workpaySheet:fields|design:workpaySheet:layout|design:workpaySheet:required)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:workpaySheet:buttons|design:workpaySheet:rows|design:workpaySheet:remove|design:workpaySheet:publish|quality:workshop:query|quality:workshop:add|quality:workshop:update|quality:workshop:assign|quality:workshop:confirm|quality:workshop:result)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(quality:workshop:reverse|quality:workshop:void|quality:workshop:summary|quality:workshop:export|quality:workshop:history|design:qualityWorkshop:edit|design:qualityWorkshop:fields|design:qualityWorkshop:layout|design:qualityWorkshop:required|design:qualityWorkshop:buttons)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:qualityWorkshop:remove|design:qualityWorkshop:publish)[[:space:]]*(,|$)' THEN 1 END) AS conflicts
        FROM menu
    ) m
    WHERE m.conflicts=0
      AND (SELECT COUNT(*) FROM menu WHERE menu_no='BUSINESS_AUTOMATION' AND menu_type=2 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
          AND path='/business/automation/list' AND component='/business/automation/list.vue'
          AND (SELECT COUNT(*) FROM menu page JOIN menu b ON page.id=b.parent_id AND b.context_menu_id=page.id
               WHERE page.menu_no='MPS_ORDER' AND page.menu_type=2 AND page.path='/business/mps/order/list'
                 AND page.deleted=0 AND page.disabled_flag=0 AND page.visible_flag=1
                 AND b.api_perms='mps:order:suit' AND b.web_perms='mps:order:suit'
                 AND b.menu_type=3 AND b.perms_type=1 AND b.deleted=0 AND b.disabled_flag=0 AND b.visible_flag=1)=1
          AND (SELECT COUNT(DISTINCT a.api_perms) FROM menu p JOIN menu a ON p.id=a.parent_id AND p.id=a.context_menu_id
               WHERE p.menu_type=2 AND p.deleted=0 AND a.menu_type=3 AND a.perms_type=1 AND a.deleted=0
                 AND a.web_perms=a.api_perms AND ((p.menu_no='MATERIAL_PLAN' AND a.api_perms IN ('order:materialplan:confirm','order:materialplan:unconfirm','order:materialplan:autoConfirm'))
              OR (p.menu_no='PRODUCT_ITEM' AND a.api_perms IN ('product:item:confirmMaterial','product:item:unconfirmMaterial'))
              OR (p.menu_no='SALES_ORDER' AND a.api_perms IN ('sales:order:submit','sales:order:withdraw','sales:order:approveStyle','sales:order:unapproveStyle','sales:order:finance','sales:order:unfinance','sales:order:closeLine','sales:order:reopenLine','sales:order:financeStyle','sales:order:unfinanceStyle'))
              OR (p.menu_no='SAMPLE_QUOTE' AND a.api_perms IN ('sample:quote:revoke'))
              OR (p.menu_no='SAMPLE_ORDER' AND a.api_perms IN ('sample:order:revoke'))
              OR (p.menu_no='SAMPLE_SCHEDULE' AND a.api_perms IN ('sample:schedule:revoke'))
              OR (p.menu_no='SAMPLE_REVIEW' AND a.api_perms IN ('sample:review:revoke','sample:review:exportEvidence'))
              OR (p.menu_no='SAMPLE_LOAN' AND a.api_perms IN ('sample:loan:revoke'))
              OR (p.menu_no='SAMPLE_PROGRESS' AND a.api_perms IN ('sample:progress:revoke'))
              OR (p.menu_no='SAMPLE_CAPACITY' AND a.api_perms IN ('sample:capacity:revoke'))
              OR (p.menu_no='SAMPLE_WAGE' AND a.api_perms IN ('sample:wage:revoke'))
              OR (p.menu_no='COOPERATION_MATERIAL' AND a.api_perms IN ('cooperation:material:transfer'))
              OR (p.menu_no='MPS_ORDER' AND a.api_perms IN ('mps:order:batch','mps:order:color','mps:order:importDocument','mps:order:syncClose'))
              OR (p.menu_no='PRODUCTION_ORDER' AND a.api_perms IN ('order:productionorder:autoClose'))
              OR (p.menu_no='PRODUCT_PRICE' AND a.api_perms IN ('product:price:batchUpdate'))
              OR (p.menu_no='MATERIAL_PRICING' AND a.api_perms IN ('material:pricing:submit','material:pricing:withdraw','material:pricing:unapprove','material:pricing:finance','material:pricing:unfinance','material:pricing:sync','material:pricing:unsync','material:pricing:importPrice','material:pricing:refreshColor'))
              OR (p.menu_no='SUPPLY_HOLD' AND a.api_perms IN ('supply:hold:allot','supply:hold:reverseAllot'))
              OR (p.menu_no='SUPPLY_TRANSIT' AND a.api_perms IN ('supply:transit:allot','supply:transit:reverseAllot'))
              OR (p.menu_no='SUPPLY_INBOUND' AND a.api_perms IN ('supply:inbound:autoAllot'))
              OR (p.menu_no='FINISHED_INSPECTION' AND a.api_perms IN ('quality:finished:print'))
              OR (p.menu_no='FABRIC_PURCHASE' AND a.api_perms IN ('order:fabricpurchase:submit','order:fabricpurchase:withdraw','order:fabricpurchase:recheck','order:fabricpurchase:unrecheck','order:fabricpurchase:factoryFinance','order:fabricpurchase:unfactoryFinance','order:fabricpurchase:reprice'))
              OR (p.menu_no='ACCESSORY_PURCHASE' AND a.api_perms IN ('order:accessorypurchase:submit','order:accessorypurchase:withdraw','order:accessorypurchase:recheck','order:accessorypurchase:unrecheck','order:accessorypurchase:factoryFinance','order:accessorypurchase:unfactoryFinance','order:accessorypurchase:reprice'))))=60)=1
      AND @m_supply_subject IS NOT NULL
      AND @m_supply_settlement_root IS NOT NULL
      AND @m_basic_root IS NOT NULL
      AND @m_finished_barcode_root IS NOT NULL
      AND @m_material_stock_root IS NOT NULL
      AND @m_stock_count IS NOT NULL
      AND @m_order_production_root IS NOT NULL
      AND @m_basic_delivery_address IS NOT NULL
      AND @m_supply_bom_root IS NOT NULL
      AND @m_supply_fabric_delivery IS NOT NULL
      AND @m_supply_accessory_delivery IS NOT NULL
      AND @m_stock_finished IS NOT NULL
      AND @m_purchase_progress IS NOT NULL
      AND @m_mps_order IS NOT NULL
      AND @m_product_item IS NOT NULL
      AND @m_sales_order IS NOT NULL
      AND @m_sample_order IS NOT NULL
      AND @m_sample_review IS NOT NULL
      AND @m_sample_progress IS NOT NULL
      AND @m_product_price IS NOT NULL
      AND @m_order_track IS NOT NULL
      AND @m_material_conversion IS NOT NULL
      AND @m_product_root IS NOT NULL
      AND @m_stock_selfin IS NOT NULL
      AND @m_cooperation_buyin IS NOT NULL
      AND @m_cooperation_processin IS NOT NULL
      AND @m_stock_factoryreject IS NOT NULL
      AND @m_notice_fabric IS NOT NULL
      AND @m_notice_accessory IS NOT NULL
      AND @m_stock_month IS NOT NULL
      AND @m_stock_material_month IS NOT NULL
      AND @m_material_category IS NOT NULL
      AND @m_material_item IS NOT NULL
      AND @m_material_accessory IS NOT NULL
      AND @m_production_order IS NOT NULL
      AND @m_stock_allocate IS NOT NULL
      AND @m_stock_sale IS NOT NULL
      AND @m_order_root IS NOT NULL
      AND @m_finance_payableadjust IS NOT NULL
      AND @m_finance_payableexpense IS NOT NULL
      AND @m_finance_payablestatement IS NOT NULL
      AND @m_finance_prepayment IS NOT NULL
      AND @m_finance_payout IS NOT NULL
      AND @m_partner_root IS NOT NULL
      AND @m_quality_inspection_root IS NOT NULL
      AND @m_finished_stock_root IS NOT NULL
      AND @m_order_task IS NOT NULL
      AND @m_supply_schedule IS NOT NULL
      AND @m_quality_root IS NOT NULL
      AND @m_product_category IS NOT NULL
      AND @m_product_style IS NOT NULL
      AND @m_product_brand IS NOT NULL
      AND @m_product_color IS NOT NULL
      AND @m_product_size_group IS NOT NULL
      AND @m_basic_currency IS NOT NULL
      AND @m_basic_country IS NOT NULL
      AND @m_basic_company IS NOT NULL
      AND @m_basic_transport IS NOT NULL
      AND @m_basic_warehouse_rule IS NOT NULL
      AND @m_basic_delivery_category IS NOT NULL
      AND @m_basic_delivery_company IS NOT NULL
      AND @m_basic_covenant IS NOT NULL
      AND @m_basic_bank_account IS NOT NULL
      AND @m_product_standard IS NOT NULL
      AND @m_fabric_purchase IS NOT NULL
      AND @m_accessory_purchase IS NOT NULL
      AND @m_fabric_requisition IS NOT NULL
      AND @m_accessory_requisition IS NOT NULL
      AND @m_supply_receipt IS NOT NULL
      AND @m_supply_quality IS NOT NULL
      AND @m_supply_fabric_quality IS NOT NULL
      AND @m_supply_accessory_quality IS NOT NULL
      AND @m_supply_inbound IS NOT NULL
      AND @m_supply_reject IS NOT NULL
      AND @m_supply_return IS NOT NULL
      AND @m_supply_hold IS NOT NULL
      AND @m_supply_transit IS NOT NULL
      AND @m_supply_issue IS NOT NULL
      AND @m_supply_extra IS NOT NULL
      AND @m_supply_refund IS NOT NULL
      AND @m_supply_bom IS NOT NULL
      AND @m_supply_substitute IS NOT NULL
      AND @m_supply_rate IS NOT NULL
      AND @m_supply_progress IS NOT NULL
      AND @m_supply_outsource IS NOT NULL
      AND @m_supply_accept IS NOT NULL
      AND @m_supply_settlement IS NOT NULL
      AND @m_supply_payment IS NOT NULL
      AND @m_material_pricing IS NOT NULL
      AND @m_quality_plan IS NOT NULL
      AND @m_sample_quote IS NOT NULL
      AND @m_sample_schedule IS NOT NULL
      AND @m_sample_loan IS NOT NULL
      AND @m_sample_capacity IS NOT NULL
      AND @m_sample_wage IS NOT NULL
      AND @m_cooperation_buy IS NOT NULL
      AND @m_cooperation_buyreturn IS NOT NULL
      AND @m_cooperation_process IS NOT NULL
      AND @m_cooperation_fabricpick IS NOT NULL
      AND @m_cooperation_accessorypick IS NOT NULL
      AND @m_cooperation_processreturn IS NOT NULL
      AND @m_cooperation_settle IS NOT NULL
      AND @m_cooperation_material IS NOT NULL
      AND @m_cooperation_fabricissue IS NOT NULL
      AND @m_cooperation_accessoryissue IS NOT NULL
      AND @m_cooperation_fabricin IS NOT NULL
      AND @m_cooperation_accessoryin IS NOT NULL
      AND @m_cooperation_refund IS NOT NULL
      AND @m_cooperation_consume IS NOT NULL
      AND @m_stock_transfer IS NOT NULL
      AND @m_stock_adjust IS NOT NULL
      AND @m_stock_otherin IS NOT NULL
      AND @m_stock_otherout IS NOT NULL
      AND @m_stock_roll IS NOT NULL
      AND @m_stock_safety IS NOT NULL
      AND @m_stock_salereturn IS NOT NULL
      AND @m_finance_receivablestatement IS NOT NULL
      AND @m_finance_receipt IS NOT NULL
      AND @m_finance_payableopening IS NOT NULL
      AND @m_finance_receivableopening IS NOT NULL
      AND @m_finance_advance IS NOT NULL
      AND @m_finance_receivableadjust IS NOT NULL
      AND @m_material_overage_control IS NOT NULL
      AND @m_finance_receivable_root IS NOT NULL
      AND @m_data_center_root IS NOT NULL
      AND @m_development_root IS NOT NULL
      AND @m_mps_cost IS NOT NULL
      AND @m_cooperation_outside IS NOT NULL
      AND @m_finance_ledger IS NOT NULL
      AND @m_stock_summary IS NOT NULL
      AND @m_stock_report IS NOT NULL
      AND @m_stock_warning IS NOT NULL
      AND @m_archive_root IS NOT NULL
      AND @m_material_fabric_root IS NOT NULL
      AND @m_finished_out_root IS NOT NULL
      AND (SELECT COUNT(*) FROM menu WHERE deleted=0 AND ((parent_id=@m_supply_subject AND (sort IN (50,51) OR menu_name IN ('调整上级','打印科目树')))
              OR (parent_id=@m_supply_settlement_root AND (sort IN (200,210,220,230,240,250,260) OR menu_name IN ('记账凭证','财务账套','制证模板','成本分摊','成本盘点与金额月结','绩效与额外奖励','进出口发票与费用申请')))
              OR (parent_id=@m_basic_root AND (sort IN (200,210,220,230,240,250,260,270,280,290,300,310,320,330,340,350) OR menu_name IN ('考勤规则','考勤与人事','日月考勤','合同主体','合同抬头','往来框架协议','工厂产能计划','分段运价','港口与进出口费用','托盘档案','结算用途','付款方式','岗位绩效与工龄奖','业务员工','生产班组','班组日人力')))
              OR (parent_id=@m_finished_barcode_root AND (sort IN (200,210) OR menu_name IN ('条码打印单','成品装箱与稽查')))
              OR (parent_id=@m_material_stock_root AND (sort IN (200,210,220,300,270,280,290,260,230,240,250,310,320) OR menu_name IN ('辅料唯一码与装框','客供来料加工','送货月结','易耗品盘点单','易耗品入库单','易耗品出库单','易耗品调拨单','工具盘点单','工具入库单','工具出库单','工具调拨单','工具库存台账','易耗品库存台账')))
              OR (parent_id=@m_stock_count AND (sort IN (50,51,52,53,54,55,56,57,58,59) OR menu_name IN ('按条件建盘','扫码盘点','整框盘点','提交盘点','撤回盘点','打印盘点表','回写实盘工作簿','面料盘点','辅料盘点','成品盘点')))
              OR (parent_id=@m_order_production_root AND (sort IN (200) OR menu_name IN ('定制单与生产通知')))
              OR (parent_id=@m_basic_delivery_address AND (sort IN (50,51) OR menu_name IN ('设置默认地址','打印预览')))
              OR (parent_id=@m_supply_bom_root AND (sort IN (200,210,220) OR menu_name IN ('裁剪计划与工票','工序派工','工票计件与工资月结')))
              OR (parent_id=@m_supply_fabric_delivery AND (sort IN (50,51,52,53,54,55,56,57) OR menu_name IN ('生成送货条码','拆码拆批','签收送货','撤销签收','代工直送发料','超数送货审批','采购分配','打印预览')))
              OR (parent_id=@m_supply_accessory_delivery AND (sort IN (50,51,52,53,54,55,56,57) OR menu_name IN ('生成送货条码','拆码拆批','签收送货','撤销签收','代工直送发料','超数送货审批','采购分配','打印预览')))
              OR (parent_id=@m_stock_finished AND (sort IN (50,51,52,53,54,55,200,201,202,203,204,206,207) OR menu_name IN ('SKC 看板','占用及变更追溯','批量改批','生成合并调整单','新增扩展备注','修改扩展备注','编辑页面','字段管理','布局管理','必填管理','按钮管理','删除动态字段','发布页面')))
              OR (parent_id=@m_purchase_progress AND (sort IN (50,51,52,53,54,55,56,200,201,202,203,204,206,207) OR menu_name IN ('登记回复超时','撤销超时登记','站内催复','采购行结案','采购行反结案','新增扩展备注','修改扩展备注','编辑页面','字段管理','布局管理','必填管理','按钮管理','删除动态字段','发布页面')))
              OR (parent_id=@m_mps_order AND (sort IN (50,51,52) OR menu_name IN ('制单并生成生产订单','接收订单用料刷新','打印预览')))
              OR (parent_id=@m_product_item AND (sort IN (50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,68,69,70,71,72,73,74,75) OR menu_name IN ('用料审核','用料撤审','套装组成审核','套装组成撤审','款图审核','款图撤审','技术附件审核','技术附件撤审','批量导入技术附件','样单用料回拷','客户尺寸审核','客户尺寸撤审','打印预览','设计转正','转设计款','批量审核','批量撤审','送审报价','撤回报价','强制修改','同步同类款','生成款色','模拟发送款号','纸样审核','纸样撤审','纸样批量上传')))
              OR (parent_id=@m_sales_order AND (sort IN (50,51,52) OR menu_name IN ('销售交付跟踪','手工转生产','打印预览')))
              OR (parent_id=@m_sample_order AND (sort IN (50,51,52,53,54,55,56,57,58,59) OR menu_name IN ('财审','撤销财审','登记送厂','撤销送厂','按样单建生产单','打印预览','样衣仓查询','样衣入库过账','样衣出库过账','样衣收发冲销')))
              OR (parent_id=@m_sample_review AND (sort IN (50,51) OR menu_name IN ('复议','打印预览')))
              OR (parent_id=@m_sample_progress AND (sort IN (50,51,52) OR menu_name IN ('关闭','重开','打印预览')))
              OR (parent_id=@m_product_price AND (sort IN (50) OR menu_name IN ('客户与等级批量调价')))
              OR (parent_id=@m_order_track AND (sort IN (50,51,200,201,202,203,204,206,207) OR menu_name IN ('新增扩展备注','修改扩展备注','编辑页面','字段管理','布局管理','必填管理','按钮管理','删除动态字段','发布页面')))
              OR (parent_id=@m_material_conversion AND (sort IN (50,51,52) OR menu_name IN ('调整换算顺序','查看换算历史','打印预览')))
              OR (parent_id=@m_product_root AND (sort IN (200,210,220,230,240) OR menu_name IN ('以图检索','版单与版型','工艺库','价格系数','码制翻译')))
              OR (parent_id=@m_stock_selfin AND (sort IN (50,51,52,53,54) OR menu_name IN ('批量财审','撤销财审','凭图审核','联动生成出库','打印预览')))
              OR (parent_id=@m_cooperation_buyin AND (sort IN (50,51,52,53,54) OR menu_name IN ('批量财审','撤销财审','凭图审核','联动生成出库','打印预览')))
              OR (parent_id=@m_cooperation_processin AND (sort IN (50,51,52,53,54) OR menu_name IN ('批量财审','撤销财审','凭图审核','联动生成出库','打印预览')))
              OR (parent_id=@m_stock_factoryreject AND (sort IN (50,51) OR menu_name IN ('退厂改价','打印预览')))
              OR (parent_id=@m_notice_fabric AND (sort IN (50,51,52,53,54,55,56,57) OR menu_name IN ('拆批审核','撤销拆批','自动配库发料','申请强制出库','复核并转领料','撤回强制出库','余料转盘点','打印预览')))
              OR (parent_id=@m_notice_accessory AND (sort IN (50,51,52,53,54,55,56,57) OR menu_name IN ('拆批审核','撤销拆批','自动配库发料','申请强制出库','复核并转领料','撤回强制出库','余料转盘点','打印预览')))
              OR (parent_id=@m_stock_month AND (sort IN (50,51,52,53,54,55,200,201,202,203,204,206,207) OR menu_name IN ('锁月','解锁月份','重算月结','批量月结','新增扩展备注','修改扩展备注','编辑页面','字段管理','布局管理','必填管理','按钮管理','删除动态字段','发布页面')))
              OR (parent_id=@m_stock_material_month AND (sort IN (50,51,52,53,54,55,200,201,202,203,204,206,207) OR menu_name IN ('锁月','解锁月份','重算月结','批量月结','新增扩展备注','修改扩展备注','编辑页面','字段管理','布局管理','必填管理','按钮管理','删除动态字段','发布页面')))
              OR (parent_id=@m_material_category AND (sort IN (50,51) OR menu_name IN ('同级上移下移','打印预览')))
              OR (parent_id=@m_material_item AND (sort IN (50,51,52,53,54,55) OR menu_name IN ('提交变更申请','审核变更','撤销变更','合并物料','生成规格条码','打印预览')))
              OR (parent_id=@m_material_accessory AND (sort IN (50,51,52,53,54,55) OR menu_name IN ('提交变更申请','审核变更','撤销变更','合并物料','生成规格条码','打印预览')))
              OR (parent_id=@m_production_order AND (sort IN (50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,68,69,70,71) OR menu_name IN ('预留成品','释放成品','调整用料并刷新制单','刷新制单用料','打印预览','提交生产订单','撤回生产订单','下发生产订单','撤回下发','审核款色','撤审款色','审核箱规配比','撤审箱规配比','审核工时','撤审工时','审核生产说明','撤审生产说明','审核面料用料','撤审面料用料','审核辅料用料','撤审辅料用料','模拟 ERP 下载')))
              OR (parent_id=@m_stock_allocate AND (sort IN (50,51,52,53) OR menu_name IN ('批量转出','按箱转出','配货跨仓调拨','打印预览')))
              OR (parent_id=@m_stock_sale AND (sort IN (50,51,52,53,54,55,56,57,58,59,60,61,62,63) OR menu_name IN ('审价','撤销审价','财审','撤销财审','收货确认','撤销收货确认','打印预览','出货结算','关闭待结','恢复待结','批转结算','结算财审','撤销结算财审','取消结算')))
              OR (parent_id=@m_order_root AND (sort IN (200) OR menu_name IN ('客户包装与短溢')))
              OR (parent_id=@m_finance_payableadjust AND (sort IN (50,51,52) OR menu_name IN ('提交','撤回提交','打印预览')))
              OR (parent_id=@m_finance_payableexpense AND (sort IN (50,51,52,53,54) OR menu_name IN ('提交','撤回提交','财审','撤销财审','打印预览')))
              OR (parent_id=@m_finance_payablestatement AND (sort IN (50,51,52,53,54,55,56,57,58,59,60,61,62,63) OR menu_name IN ('提交','撤回提交','财审','撤销财审','主管审批','撤销主管审批','登记发票','发票审核','撤销发票审核','确认明细','撤销明细确认','批量调价','批量组单','打印预览')))
              OR (parent_id=@m_finance_prepayment AND (sort IN (50,51,52,53,54,55,56,57,58,59,60,61,62,63,64) OR menu_name IN ('提交','撤回提交','财审','撤销财审','主管审批','撤销主管审批','出纳复核','撤销出纳复核','登记发票','发票审核','撤销发票审核','工厂批量预付','关单','采购付款申请','打印预览')))
              OR (parent_id=@m_finance_payout AND (sort IN (50,51,52,53,54,55,56,57,58,59) OR menu_name IN ('提交','撤回提交','财审','撤销财审','出纳复核','撤销出纳复核','登记发票','发票审核','撤销发票审核','打印预览')))
              OR (parent_id=@m_partner_root AND (sort IN (200) OR menu_name IN ('收款账户变更')))
              OR (parent_id=@m_quality_inspection_root AND (sort IN (200,210) OR menu_name IN ('理化待转与物测单','车间质检任务')))
              OR (parent_id=@m_finished_stock_root AND (sort IN (200,210) OR menu_name IN ('裁片与半成品专账','收发单据分析')))
              OR (parent_id=@m_order_task AND (sort IN (50,51,52,53,54,55,56,57,58,59) OR menu_name IN ('审批记录','同意审批','驳回审批','重启审批','重试审核写回','审批抄送','批量设置任务仓库','任务转出料','任务转入库','打印预览')))
              OR (parent_id=@m_supply_schedule AND (sort IN (50,51,52,53,54,55) OR menu_name IN ('跨线优化排产','甘特调整排产','分组下达','分组冲销','按工时设置产能','打印预览')))
              OR (parent_id=@m_quality_root AND (sort IN (200) OR menu_name IN ('检验项目与工艺不良')))
              OR (parent_id=@m_product_category AND (sort IN (50,51,52) OR menu_name IN ('打印预览','模拟同步分类','模拟发送分类')))
              OR (parent_id=@m_product_style AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_product_brand AND (sort IN (50,51) OR menu_name IN ('打印预览','模拟同步品牌')))
              OR (parent_id=@m_product_color AND (sort IN (50,51,52,53) OR menu_name IN ('打印预览','模拟同步颜色','模拟发送颜色','模拟发送分类')))
              OR (parent_id=@m_product_size_group AND (sort IN (50,51,52) OR menu_name IN ('打印预览','模拟发送尺码组','模拟发送尺码')))
              OR (parent_id=@m_basic_currency AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_basic_country AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_basic_company AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_basic_transport AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_basic_warehouse_rule AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_basic_delivery_category AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_basic_delivery_company AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_basic_covenant AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_basic_bank_account AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_product_standard AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_fabric_purchase AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_accessory_purchase AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_fabric_requisition AND (sort IN (50,51,52,53,54) OR menu_name IN ('打印预览','提交','撤回提交','财审','反财审')))
              OR (parent_id=@m_accessory_requisition AND (sort IN (50,51,52,53,54) OR menu_name IN ('打印预览','提交','撤回提交','财审','反财审')))
              OR (parent_id=@m_supply_receipt AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_quality AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_fabric_quality AND (sort IN (50,51) OR menu_name IN ('打印预览','转短码盘点')))
              OR (parent_id=@m_supply_accessory_quality AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_inbound AND (sort IN (50,51,52,53) OR menu_name IN ('打印预览','强制审批入库','入库财审','撤销入库财审')))
              OR (parent_id=@m_supply_reject AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_return AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_hold AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_transit AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_issue AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_extra AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_refund AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_bom AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_substitute AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_rate AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_progress AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_outsource AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_accept AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_settlement AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_supply_payment AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_material_pricing AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_quality_plan AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_sample_quote AND (sort IN (50,51,52,53,54,55,56) OR menu_name IN ('打印预览','财审','撤销财审','报价签名','撤销签名','重算料价','复制工序')))
              OR (parent_id=@m_sample_schedule AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_sample_loan AND (sort IN (50,51,52) OR menu_name IN ('打印预览','借还库存过账','借出库存冲销')))
              OR (parent_id=@m_sample_capacity AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_sample_wage AND (sort IN (50,51) OR menu_name IN ('打印预览','生产单批量转工资')))
              OR (parent_id=@m_cooperation_buy AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_cooperation_buyreturn AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_cooperation_process AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_cooperation_fabricpick AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_cooperation_accessorypick AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_cooperation_processreturn AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_cooperation_settle AND (sort IN (50,51,52,53,54,55,56,57,58) OR menu_name IN ('打印预览','结算复核','生成核销扣费','结算调整','结算财审','撤销结算财审','内部支付登记','冲销内部支付','取消结算调整')))
              OR (parent_id=@m_cooperation_material AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_cooperation_fabricissue AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_cooperation_accessoryissue AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_cooperation_fabricin AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_cooperation_accessoryin AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_cooperation_refund AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_cooperation_consume AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_stock_transfer AND (sort IN (50,51,52,53,54,55,56,57,58,59) OR menu_name IN ('打印预览','面料调拨','辅料调拨','色系记录','批量换色规','同仓变更批次','解锁跟单库存','回退跟单解锁','条码调拨','强制审核')))
              OR (parent_id=@m_stock_adjust AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_stock_otherin AND (sort IN (50,51,52,53) OR menu_name IN ('打印预览','期初条码建账','停用条码','启用条码')))
              OR (parent_id=@m_stock_otherout AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_stock_roll AND (sort IN (50,51,52) OR menu_name IN ('打印预览','停用条码','启用条码')))
              OR (parent_id=@m_stock_safety AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_stock_salereturn AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_finance_receivablestatement AND (sort IN (50,51,52,53,54,55,56,57,58) OR menu_name IN ('打印预览','财务驳回','批量财审','撤销财审','批量开票登记','发票审核','撤销发票审核','撤销开票登记','按来源组单')))
              OR (parent_id=@m_finance_receipt AND (sort IN (50,51,52,53) OR menu_name IN ('打印预览','财务驳回','批量财审','撤销财审')))
              OR (parent_id=@m_finance_payableopening AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_finance_receivableopening AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_finance_advance AND (sort IN (50,51,52,53,54,55,56,57,58,59,60,61) OR menu_name IN ('打印预览','财务驳回','批量财审','撤销财审','批量开票登记','发票审核','撤销发票审核','撤销开票登记','待预收查询','从销售合同生成预收','关闭待预收','恢复待预收')))
              OR (parent_id=@m_finance_receivableadjust AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_material_overage_control AND (sort IN (50) OR menu_name IN ('打印预览')))
              OR (parent_id=@m_finance_receivable_root AND (sort IN (200) OR menu_name IN ('应收异常费用单')))
              OR (parent_id=@m_data_center_root AND (sort IN (200) OR menu_name IN ('打印工作台')))
              OR (parent_id=@m_development_root AND (sort IN (200,210) OR menu_name IN ('设计师任务','招投标项目')))
              OR (parent_id=@m_mps_cost AND (sort IN (50,51,200,201,202,203,204,206,207) OR menu_name IN ('新增扩展备注','修改扩展备注','编辑页面','字段管理','布局管理','必填管理','按钮管理','删除动态字段','发布页面')))
              OR (parent_id=@m_cooperation_outside AND (sort IN (50,51,200,201,202,203,204,206,207) OR menu_name IN ('新增扩展备注','修改扩展备注','编辑页面','字段管理','布局管理','必填管理','按钮管理','删除动态字段','发布页面')))
              OR (parent_id=@m_finance_ledger AND (sort IN (50,51,200,201,202,203,204,206,207) OR menu_name IN ('新增扩展备注','修改扩展备注','编辑页面','字段管理','布局管理','必填管理','按钮管理','删除动态字段','发布页面')))
              OR (parent_id=@m_stock_summary AND (sort IN (50,51,200,201,202,203,204,206,207) OR menu_name IN ('新增扩展备注','修改扩展备注','编辑页面','字段管理','布局管理','必填管理','按钮管理','删除动态字段','发布页面')))
              OR (parent_id=@m_stock_report AND (sort IN (50,51,200,201,202,203,204,206,207) OR menu_name IN ('新增扩展备注','修改扩展备注','编辑页面','字段管理','布局管理','必填管理','按钮管理','删除动态字段','发布页面')))
              OR (parent_id=@m_stock_warning AND (sort IN (50,51,200,201,202,203,204,206,207) OR menu_name IN ('新增扩展备注','修改扩展备注','编辑页面','字段管理','布局管理','必填管理','按钮管理','删除动态字段','发布页面')))
              OR (parent_id=@m_archive_root AND (sort IN (200) OR menu_name IN ('款号申请')))
              OR (parent_id=@m_material_fabric_root AND (sort IN (200) OR menu_name IN ('面料开发单')))
              OR (parent_id=@m_finished_out_root AND (sort IN (200) OR menu_name IN ('预约与装运')))))=0
      AND (SELECT COUNT(*) FROM menu WHERE id NOT BETWEEN m.last_id+1 AND m.last_id+1543 AND (parent_id BETWEEN m.last_id+1 AND m.last_id+1543 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+1543))=0
      AND (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+1543)=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+1543)=0
      AND (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND (resource_code IN ('attendanceRecord','attendanceRecordCreate','attendanceRule','attendanceRuleCreate','attendanceSummary','basicAgreement','basicAgreementCreate','basicCapacity','basicCapacityCreate','basicContractParty','basicContractPartyCreate','basicContractTitle','basicContractTitleCreate','basicFreight','basicFreightCreate','basicPallet','basicPalletCreate','basicPalletLine','basicPalletLineCreate','basicPayMethod','basicPayMethodCreate','basicPurpose','basicPurposeCreate','basicTrade','basicTradeCreate','bidProject','bidProjectCreate','cooperationOutsideNote','costShare','costShareCreate','costShareProject','costShareProjectCreate','cuttingPlan','cuttingPlanCreate','designTask','designTaskCreate','dispatchJob','dispatchJobCreate','financeBook','financeBookCreate','financeLedgerNote','financeMonthCost','financeMonthCostCreate','financeReceivableexpense','financeReceivableexpenseCreate','financeTemplate','financeTemplateCreate','financeTradeFee','financeTradeFeeCreate','financeVoucher','financeVoucherCreate','materialDevelopment','materialDevelopmentCreate','materialPricingPart','materialPricingPartCreate','mpsCostNote','orderCustom','orderCustomCreate','orderTrackNote','partnerAccountChange','partnerAccountChangeCreate','performanceAccount','performanceAccountCreate','performanceRule','performanceRuleCreate','personnelCapacity','personnelCapacityCreate','personnelEmployee','personnelEmployeeCreate','personnelTeam','personnelTeamCreate','pieceStock','pieceStockCreate','productApplication','productApplicationCreate','productCraftBank','productCraftBankCreate','productItemTechCustomer','productItemTechCustomerCreate','productItemTechCustoms','productItemTechCustomsCreate','productItemTechPaper','productItemTechPaperCreate','productItemTechPattern','productItemTechPatternCreate','productItemTechStandard','productItemTechStandardCreate','productLabel','productLabelCreate','productLabelLine','productLabelLineCreate','productPattern','productPatternCreate','productPriceRatio','productPriceRatioCreate','productSizeTranslate','productSizeTranslateCreate','productionFinishedHold','productionFinishedHoldCreate','productionReview','purchaseProgressNote','qualityCriterion','qualityCriterionCreate','qualityPhysical','qualityPhysicalCreate','qualityWorkshop','qualityWorkshopCreate','salesPackaging','salesPackagingCreate','stockConsume','stockConsumecount','stockConsumecountCreate','stockConsumein','stockConsumeinCreate','stockConsumeout','stockConsumeoutCreate','stockConsumetransfer','stockConsumetransferCreate','stockDeliveryMonth','stockFinishedNote','stockFrame','stockFrameCreate','stockIncoming','stockIncomingCreate','stockMaterialMonthNote','stockMonthNote','stockMovement','stockPacking','stockPackingCreate','stockReportNote','stockSummaryNote','stockTool','stockToolcount','stockToolcountCreate','stockToolin','stockToolinCreate','stockToolout','stockTooloutCreate','stockTooltransfer','stockTooltransferCreate','stockTransport','stockTransportCreate','stockWarningNote','tradeApproval','workpaySheet','workpaySheetCreate')
              OR (resource_code='accessoryPurchase' AND field_code IN ('contractTitleId'))
              OR (resource_code='accessoryPurchaseCreate' AND field_code IN ('contractTitleId'))
              OR (resource_code='accessoryRequisitionLine' AND field_code IN ('cuttingPlanId','suggestedSupplierId'))
              OR (resource_code='accessoryRequisitionLineCreate' AND field_code IN ('cuttingPlanId','suggestedSupplierId'))
              OR (resource_code='automation' AND field_code IN ('ext_contractAgreementRequired','ext_countSubmitRequired','ext_deliverySignTransfer','ext_imsInsourcingInGenImsOut','ext_imsOrderDetailItemGenSubItem','ext_imsOutsourcingInGenImsOut','ext_imsProcessInGenImsOut','ext_imsReceiptImageRequired','ext_imsReceiptSaleApprove','ext_imsReceiptSalePost','ext_inboundDeviation','ext_inboundFinanceRequired','ext_inboundUntested','ext_mpsGenOrder','ext_noticeAutoIssue','ext_onWayReserveApproveAllot','ext_onWayReserveIsGenAllot','ext_onWayReservePostAllot','ext_patternAutoCode','ext_patternRequireIe','ext_patternTimeDigits','ext_patternUniqueSequence','ext_physicalSubmitRequired','ext_productionBomCreateMaterial','ext_productionErpSandbox','ext_productionReviewBeforeApprove','ext_productionSubmitBeforeApprove','ext_scheduleCuttingEnabled','ext_stockMonthAutoLock','ext_tradeInvoiceExpense','ext_wmsPurRqsUseSubmit'))
              OR (resource_code='basicDeliveryAddress' AND field_code IN ('defaultFlag'))
              OR (resource_code='cooperationBuyin' AND field_code IN ('customerId','financeApproved','receiptImage','rollCount'))
              OR (resource_code='cooperationBuyinCreate' AND field_code IN ('customerId','receiptImage','rollCount'))
              OR (resource_code='cooperationMaterial' AND field_code IN ('contractFiles','feeAmount','feeName','feeNote','installmentCurrencyId','installmentForeignAmount','installmentRate'))
              OR (resource_code='cooperationProcess' AND field_code IN ('contractFiles','feeAmount','feeName','feeNote','installmentCurrencyId','installmentForeignAmount','installmentRate'))
              OR (resource_code='cooperationProcessin' AND field_code IN ('customerId','financeApproved','receiptImage','rollCount'))
              OR (resource_code='cooperationProcessinCreate' AND field_code IN ('customerId','receiptImage','rollCount'))
              OR (resource_code='cooperationSettle' AND field_code IN ('settlementAmount','settlementConsumption','settlementDelta','settlementFee','settlementPayment','settlementStatus'))
              OR (resource_code='cooperationSettleCreate' AND field_code IN ('settlementConsumption','settlementDelta'))
              OR (resource_code='fabricPurchase' AND field_code IN ('contractTitleId'))
              OR (resource_code='fabricPurchaseCreate' AND field_code IN ('contractTitleId'))
              OR (resource_code='fabricPurchaseLine' AND field_code IN ('cuttingPlanId','suggestedSupplierId'))
              OR (resource_code='fabricPurchaseLineCreate' AND field_code IN ('cuttingPlanId','suggestedSupplierId'))
              OR (resource_code='fabricRequisitionLine' AND field_code IN ('cuttingPlanId','suggestedSupplierId'))
              OR (resource_code='fabricRequisitionLineCreate' AND field_code IN ('cuttingPlanId','suggestedSupplierId'))
              OR (resource_code='financeAdvance' AND field_code IN ('advanceSalesId','contractNo','financeApproveTime','invoiceApproveTime','invoiceNo','poolClosed'))
              OR (resource_code='financeAdvanceCreate' AND field_code IN ('advanceSalesId','contractNo'))
              OR (resource_code='financeLedger' AND field_code IN ('season','settledAmount','unsettledAmount'))
              OR (resource_code='financePayableadjust' AND field_code IN ('submitTime'))
              OR (resource_code='financePayableexpense' AND field_code IN ('financeApproveTime','submitTime'))
              OR (resource_code='financePayablestatement' AND field_code IN ('confirmTime','financeApproveTime','imageFileId1','imageFileId2','invoiceAmount','invoiceApproveTime','invoiceNo','managerApproveTime','originalAmount','submitTime'))
              OR (resource_code='financePayablestatementCreate' AND field_code IN ('imageFileId1','imageFileId2'))
              OR (resource_code='financePayout' AND field_code IN ('cashierApproveTime','dueDate','financeApproveTime','invoiceAmount','invoiceApproveTime','invoiceNo','submitTime'))
              OR (resource_code='financePrepayment' AND field_code IN ('cashierApproveTime','dueDate','financeApproveTime','imageFileId1','imageFileId2','invoiceAmount','invoiceApproveTime','invoiceNo','managerApproveTime','submitTime'))
              OR (resource_code='financePrepaymentCreate' AND field_code IN ('imageFileId1','imageFileId2'))
              OR (resource_code='financeReceipt' AND field_code IN ('financeApproveTime','imageFileId1','imageFileId2'))
              OR (resource_code='financeReceiptCreate' AND field_code IN ('imageFileId1','imageFileId2'))
              OR (resource_code='financeReceivablestatement' AND field_code IN ('financeApproveTime','invoiceApproveTime','invoiceNo'))
              OR (resource_code='finishedInspection' AND field_code IN ('bomInspected','craftImages','craftPosition','criterionId','hasPrenatal','prenatalImages','priorBomInspected','resultImages','resultStatus'))
              OR (resource_code='finishedInspectionCreate' AND field_code IN ('bomInspected','craftImages','craftPosition','criterionId','prenatalImages','resultImages','resultStatus'))
              OR (resource_code='materialAccessory' AND field_code IN ('barcodes','changeCategoryId','changeName','changeReason','changeState','mergedIntoId'))
              OR (resource_code='materialAccessoryCreate' AND field_code IN ('changeCategoryId','changeName','changeReason'))
              OR (resource_code='materialConversion' AND field_code IN ('sortOrder'))
              OR (resource_code='materialItem' AND field_code IN ('barcodes','changeCategoryId','changeName','changeReason','changeState','mergedIntoId'))
              OR (resource_code='materialItemCreate' AND field_code IN ('changeCategoryId','changeName','changeReason'))
              OR (resource_code='materialPricing' AND field_code IN ('parts','supplierColor','supplierColorCode'))
              OR (resource_code='materialPricingCreate' AND field_code IN ('supplierColor','supplierColorCode'))
              OR (resource_code='noticeAccessory' AND field_code IN ('applicationId','caseCode','countId','dyeLot','forceReason','frameCode','groupCode','issueImages','rollCode','scanCode'))
              OR (resource_code='noticeAccessoryCreate' AND field_code IN ('caseCode','dyeLot','forceReason','frameCode','groupCode','issueImages','rollCode','scanCode'))
              OR (resource_code='noticeFabric' AND field_code IN ('applicationId','caseCode','countId','dyeLot','forceReason','frameCode','groupCode','issueImages','rollCode','scanCode'))
              OR (resource_code='noticeFabricCreate' AND field_code IN ('caseCode','dyeLot','forceReason','frameCode','groupCode','issueImages','rollCode','scanCode'))
              OR (resource_code='orderTask' AND field_code IN ('warehouseId'))
              OR (resource_code='orderTrackMaterial' AND field_code IN ('availableSets','singleQty','usageName'))
              OR (resource_code='productItem' AND field_code IN ('approvedFlag','attachmentsApprovedFlag','designFlag','imagesApprovedFlag','partsApprovedFlag','quoteSubmittedFlag','volume'))
              OR (resource_code='productItemTechWash' AND field_code IN ('composition','washSymbol'))
              OR (resource_code='productItemTechWashCreate' AND field_code IN ('composition','washSymbol'))
              OR (resource_code='productMaterialConfirmation' AND field_code IN ('alternateColor','approved','approvedAt','approvedByName'))
              OR (resource_code='productionOrderMilestone' AND field_code IN ('workMinutes'))
              OR (resource_code='productionOrderMilestoneCreate' AND field_code IN ('workMinutes'))
              OR (resource_code='productionOrderRatioPlan' AND field_code IN ('boxCount','looseQty'))
              OR (resource_code='productionOrderRatioPlanCreate' AND field_code IN ('boxCount','looseQty'))
              OR (resource_code='purchaseProgress' AND field_code IN ('lineCloseReason','lineClosedAt','lineClosedBy','replyOverDays','replyPoints','replyReason','replyRegisteredAt','replyRemindedAt'))
              OR (resource_code='qualityPlan' AND field_code IN ('fixedQty','flawStandard','inspectionMethod','inspectionRate','materialCategoryId','maxQty','minQty','sortOrder'))
              OR (resource_code='qualityPlanCreate' AND field_code IN ('fixedQty','flawStandard','inspectionMethod','inspectionRate','materialCategoryId','maxQty','minQty','sortOrder'))
              OR (resource_code='salesOrder' AND field_code IN ('costAmount','costItem','costMaterialId','costPrice','costQuantity','costRemark','costTotal','costs','estimatedProfit','subItems'))
              OR (resource_code='salesOrderCreate' AND field_code IN ('costItem','costMaterialId','costPrice','costQuantity','costRemark','costs'))
              OR (resource_code='sampleOrder' AND field_code IN ('actualValue','crafts','employeeId','factoryId','financeTime','hours','lossRate','materialId','materials','measurePart','measureSize','measurements','operationName','packName','packQuantity','packUnit','packaging','part','photoCaption','photoId','pictures','price','sentTime','spec','standardValue','stockAction','stockBalance','stockDelta','stockTime','stockWarehouseId','tolerance','usageName'))
              OR (resource_code='sampleOrderCreate' AND field_code IN ('actualValue','crafts','employeeId','factoryId','hours','lossRate','materialId','materials','measurePart','measureSize','measurements','operationName','packName','packQuantity','packUnit','packaging','part','photoCaption','photoId','pictures','price','spec','standardValue','stockWarehouseId','tolerance','usageName'))
              OR (resource_code='sampleProgress' AND field_code IN ('closedTime'))
              OR (resource_code='sampleQuote' AND field_code IN ('crafts','currency','exchangeRate','financeTime','hours','lossRate','operationName','part','photoCaption','photoId','pictures','profitAmount','projectQty','schemeName','schemePrice','schemeTotal','schemes','signedAt','signedName'))
              OR (resource_code='sampleQuoteCreate' AND field_code IN ('crafts','currency','exchangeRate','hours','lossRate','operationName','part','photoCaption','photoId','pictures','projectQty','schemeName','schemes'))
              OR (resource_code='sampleReview' AND field_code IN ('experimentName','experiments','failureReason','handleResult','handleScheme','pieceCode','responsibilityOwner','reviewImage2Id','reviewImage3Id','reviewImage4Id','revisionCount','testColor','testPart','verifyDuration','verifyFrequency','verifyResult'))
              OR (resource_code='sampleReviewCreate' AND field_code IN ('experimentName','experiments','failureReason','handleResult','handleScheme','pieceCode','responsibilityOwner','reviewImage2Id','reviewImage3Id','reviewImage4Id','testColor','testPart','verifyDuration','verifyFrequency','verifyResult'))
              OR (resource_code='sampleSchedule' AND field_code IN ('taskCode','teamName'))
              OR (resource_code='sampleScheduleCreate' AND field_code IN ('teamName'))
              OR (resource_code='stockFactoryreject' AND field_code IN ('amount','price','totalAmount'))
              OR (resource_code='stockFactoryrejectCreate' AND field_code IN ('price'))
              OR (resource_code='stockFinished' AND field_code IN ('newBatch','oldBatch','sourceKind','sourceNumber','sourceQuantity','sourceStatus'))
              OR (resource_code='stockMaterialMonth' AND field_code IN ('locked'))
              OR (resource_code='stockMonth' AND field_code IN ('locked'))
              OR (resource_code='stockOtherin' AND field_code IN ('barcode','barcodeState'))
              OR (resource_code='stockOtherinCreate' AND field_code IN ('barcode'))
              OR (resource_code='stockRoll' AND field_code IN ('barcodeState'))
              OR (resource_code='stockSafety' AND field_code IN ('materialBarcode'))
              OR (resource_code='stockSale' AND field_code IN ('financeApproved','priceApproved','received','settlementAmount','settlementNumber','settlementStatus'))
              OR (resource_code='stockSelfin' AND field_code IN ('customerId','dispatchId','financeApproved','receiptImage','rollCount'))
              OR (resource_code='stockSelfinCreate' AND field_code IN ('customerId','dispatchId','receiptImage','rollCount'))
              OR (resource_code='stockTransfer' AND field_code IN ('colorSeries','releaseTrack','scanCode','targetColor','targetSpec'))
              OR (resource_code='stockTransferCreate' AND field_code IN ('colorSeries','releaseTrack','scanCode','targetColor','targetSpec'))
              OR (resource_code='stockWarning' AND field_code IN ('materialBarcode'))
              OR (resource_code='supplyAccessoryDelivery' AND field_code IN ('deliveryBarcode','deliveryImages','demand','giftQuantity','inspectedQuantity','inspectedRolls','signed'))
              OR (resource_code='supplyAccessoryDeliveryCreate' AND field_code IN ('deliveryImages','demand','giftQuantity'))
              OR (resource_code='supplyFabricDelivery' AND field_code IN ('deliveryBarcode','deliveryImages','demand','giftQuantity','inspectedQuantity','inspectedRolls','signed'))
              OR (resource_code='supplyFabricDeliveryCreate' AND field_code IN ('deliveryImages','demand','giftQuantity'))
              OR (resource_code='supplyFabricQuality' AND field_code IN ('countNumber'))
              OR (resource_code='supplyHold' AND field_code IN ('allotDelta','allotNumber','reservationId'))
              OR (resource_code='supplyHoldCreate' AND field_code IN ('reservationId'))
              OR (resource_code='supplyInbound' AND field_code IN ('financeChecked','giftQuantity','inboundMode','materialBarcode'))
              OR (resource_code='supplyInboundCreate' AND field_code IN ('inboundMode','materialBarcode'))
              OR (resource_code='supplyReceipt' AND field_code IN ('demand','giftQuantity','materialBarcode'))
              OR (resource_code='supplyReceiptCreate' AND field_code IN ('demand','materialBarcode'))
              OR (resource_code='supplyReject' AND field_code IN ('materialBarcode'))
              OR (resource_code='supplyReturn' AND field_code IN ('materialBarcode'))
              OR (resource_code='supplySchedule' AND field_code IN ('minutesPerPiece','shiftHours','workers'))
              OR (resource_code='supplyScheduleCreate' AND field_code IN ('minutesPerPiece','shiftHours','workers'))
              OR (resource_code='supplySubject' AND field_code IN ('parentId'))))=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND (resource_code IN ('attendanceRecord','attendanceRecordCreate','attendanceRule','attendanceRuleCreate','attendanceSummary','basicAgreement','basicAgreementCreate','basicCapacity','basicCapacityCreate','basicContractParty','basicContractPartyCreate','basicContractTitle','basicContractTitleCreate','basicFreight','basicFreightCreate','basicPallet','basicPalletCreate','basicPalletLine','basicPalletLineCreate','basicPayMethod','basicPayMethodCreate','basicPurpose','basicPurposeCreate','basicTrade','basicTradeCreate','bidProject','bidProjectCreate','cooperationOutsideNote','costShare','costShareCreate','costShareProject','costShareProjectCreate','cuttingPlan','cuttingPlanCreate','designTask','designTaskCreate','dispatchJob','dispatchJobCreate','financeBook','financeBookCreate','financeLedgerNote','financeMonthCost','financeMonthCostCreate','financeReceivableexpense','financeReceivableexpenseCreate','financeTemplate','financeTemplateCreate','financeTradeFee','financeTradeFeeCreate','financeVoucher','financeVoucherCreate','materialDevelopment','materialDevelopmentCreate','materialPricingPart','materialPricingPartCreate','mpsCostNote','orderCustom','orderCustomCreate','orderTrackNote','partnerAccountChange','partnerAccountChangeCreate','performanceAccount','performanceAccountCreate','performanceRule','performanceRuleCreate','personnelCapacity','personnelCapacityCreate','personnelEmployee','personnelEmployeeCreate','personnelTeam','personnelTeamCreate','pieceStock','pieceStockCreate','productApplication','productApplicationCreate','productCraftBank','productCraftBankCreate','productItemTechCustomer','productItemTechCustomerCreate','productItemTechCustoms','productItemTechCustomsCreate','productItemTechPaper','productItemTechPaperCreate','productItemTechPattern','productItemTechPatternCreate','productItemTechStandard','productItemTechStandardCreate','productLabel','productLabelCreate','productLabelLine','productLabelLineCreate','productPattern','productPatternCreate','productPriceRatio','productPriceRatioCreate','productSizeTranslate','productSizeTranslateCreate','productionFinishedHold','productionFinishedHoldCreate','productionReview','purchaseProgressNote','qualityCriterion','qualityCriterionCreate','qualityPhysical','qualityPhysicalCreate','qualityWorkshop','qualityWorkshopCreate','salesPackaging','salesPackagingCreate','stockConsume','stockConsumecount','stockConsumecountCreate','stockConsumein','stockConsumeinCreate','stockConsumeout','stockConsumeoutCreate','stockConsumetransfer','stockConsumetransferCreate','stockDeliveryMonth','stockFinishedNote','stockFrame','stockFrameCreate','stockIncoming','stockIncomingCreate','stockMaterialMonthNote','stockMonthNote','stockMovement','stockPacking','stockPackingCreate','stockReportNote','stockSummaryNote','stockTool','stockToolcount','stockToolcountCreate','stockToolin','stockToolinCreate','stockToolout','stockTooloutCreate','stockTooltransfer','stockTooltransferCreate','stockTransport','stockTransportCreate','stockWarningNote','tradeApproval','workpaySheet','workpaySheetCreate')
              OR (resource_code='accessoryPurchase' AND field_code IN ('contractTitleId'))
              OR (resource_code='accessoryPurchaseCreate' AND field_code IN ('contractTitleId'))
              OR (resource_code='accessoryRequisitionLine' AND field_code IN ('cuttingPlanId','suggestedSupplierId'))
              OR (resource_code='accessoryRequisitionLineCreate' AND field_code IN ('cuttingPlanId','suggestedSupplierId'))
              OR (resource_code='automation' AND field_code IN ('ext_contractAgreementRequired','ext_countSubmitRequired','ext_deliverySignTransfer','ext_imsInsourcingInGenImsOut','ext_imsOrderDetailItemGenSubItem','ext_imsOutsourcingInGenImsOut','ext_imsProcessInGenImsOut','ext_imsReceiptImageRequired','ext_imsReceiptSaleApprove','ext_imsReceiptSalePost','ext_inboundDeviation','ext_inboundFinanceRequired','ext_inboundUntested','ext_mpsGenOrder','ext_noticeAutoIssue','ext_onWayReserveApproveAllot','ext_onWayReserveIsGenAllot','ext_onWayReservePostAllot','ext_patternAutoCode','ext_patternRequireIe','ext_patternTimeDigits','ext_patternUniqueSequence','ext_physicalSubmitRequired','ext_productionBomCreateMaterial','ext_productionErpSandbox','ext_productionReviewBeforeApprove','ext_productionSubmitBeforeApprove','ext_scheduleCuttingEnabled','ext_stockMonthAutoLock','ext_tradeInvoiceExpense','ext_wmsPurRqsUseSubmit'))
              OR (resource_code='basicDeliveryAddress' AND field_code IN ('defaultFlag'))
              OR (resource_code='cooperationBuyin' AND field_code IN ('customerId','financeApproved','receiptImage','rollCount'))
              OR (resource_code='cooperationBuyinCreate' AND field_code IN ('customerId','receiptImage','rollCount'))
              OR (resource_code='cooperationMaterial' AND field_code IN ('contractFiles','feeAmount','feeName','feeNote','installmentCurrencyId','installmentForeignAmount','installmentRate'))
              OR (resource_code='cooperationProcess' AND field_code IN ('contractFiles','feeAmount','feeName','feeNote','installmentCurrencyId','installmentForeignAmount','installmentRate'))
              OR (resource_code='cooperationProcessin' AND field_code IN ('customerId','financeApproved','receiptImage','rollCount'))
              OR (resource_code='cooperationProcessinCreate' AND field_code IN ('customerId','receiptImage','rollCount'))
              OR (resource_code='cooperationSettle' AND field_code IN ('settlementAmount','settlementConsumption','settlementDelta','settlementFee','settlementPayment','settlementStatus'))
              OR (resource_code='cooperationSettleCreate' AND field_code IN ('settlementConsumption','settlementDelta'))
              OR (resource_code='fabricPurchase' AND field_code IN ('contractTitleId'))
              OR (resource_code='fabricPurchaseCreate' AND field_code IN ('contractTitleId'))
              OR (resource_code='fabricPurchaseLine' AND field_code IN ('cuttingPlanId','suggestedSupplierId'))
              OR (resource_code='fabricPurchaseLineCreate' AND field_code IN ('cuttingPlanId','suggestedSupplierId'))
              OR (resource_code='fabricRequisitionLine' AND field_code IN ('cuttingPlanId','suggestedSupplierId'))
              OR (resource_code='fabricRequisitionLineCreate' AND field_code IN ('cuttingPlanId','suggestedSupplierId'))
              OR (resource_code='financeAdvance' AND field_code IN ('advanceSalesId','contractNo','financeApproveTime','invoiceApproveTime','invoiceNo','poolClosed'))
              OR (resource_code='financeAdvanceCreate' AND field_code IN ('advanceSalesId','contractNo'))
              OR (resource_code='financeLedger' AND field_code IN ('season','settledAmount','unsettledAmount'))
              OR (resource_code='financePayableadjust' AND field_code IN ('submitTime'))
              OR (resource_code='financePayableexpense' AND field_code IN ('financeApproveTime','submitTime'))
              OR (resource_code='financePayablestatement' AND field_code IN ('confirmTime','financeApproveTime','imageFileId1','imageFileId2','invoiceAmount','invoiceApproveTime','invoiceNo','managerApproveTime','originalAmount','submitTime'))
              OR (resource_code='financePayablestatementCreate' AND field_code IN ('imageFileId1','imageFileId2'))
              OR (resource_code='financePayout' AND field_code IN ('cashierApproveTime','dueDate','financeApproveTime','invoiceAmount','invoiceApproveTime','invoiceNo','submitTime'))
              OR (resource_code='financePrepayment' AND field_code IN ('cashierApproveTime','dueDate','financeApproveTime','imageFileId1','imageFileId2','invoiceAmount','invoiceApproveTime','invoiceNo','managerApproveTime','submitTime'))
              OR (resource_code='financePrepaymentCreate' AND field_code IN ('imageFileId1','imageFileId2'))
              OR (resource_code='financeReceipt' AND field_code IN ('financeApproveTime','imageFileId1','imageFileId2'))
              OR (resource_code='financeReceiptCreate' AND field_code IN ('imageFileId1','imageFileId2'))
              OR (resource_code='financeReceivablestatement' AND field_code IN ('financeApproveTime','invoiceApproveTime','invoiceNo'))
              OR (resource_code='finishedInspection' AND field_code IN ('bomInspected','craftImages','craftPosition','criterionId','hasPrenatal','prenatalImages','priorBomInspected','resultImages','resultStatus'))
              OR (resource_code='finishedInspectionCreate' AND field_code IN ('bomInspected','craftImages','craftPosition','criterionId','prenatalImages','resultImages','resultStatus'))
              OR (resource_code='materialAccessory' AND field_code IN ('barcodes','changeCategoryId','changeName','changeReason','changeState','mergedIntoId'))
              OR (resource_code='materialAccessoryCreate' AND field_code IN ('changeCategoryId','changeName','changeReason'))
              OR (resource_code='materialConversion' AND field_code IN ('sortOrder'))
              OR (resource_code='materialItem' AND field_code IN ('barcodes','changeCategoryId','changeName','changeReason','changeState','mergedIntoId'))
              OR (resource_code='materialItemCreate' AND field_code IN ('changeCategoryId','changeName','changeReason'))
              OR (resource_code='materialPricing' AND field_code IN ('parts','supplierColor','supplierColorCode'))
              OR (resource_code='materialPricingCreate' AND field_code IN ('supplierColor','supplierColorCode'))
              OR (resource_code='noticeAccessory' AND field_code IN ('applicationId','caseCode','countId','dyeLot','forceReason','frameCode','groupCode','issueImages','rollCode','scanCode'))
              OR (resource_code='noticeAccessoryCreate' AND field_code IN ('caseCode','dyeLot','forceReason','frameCode','groupCode','issueImages','rollCode','scanCode'))
              OR (resource_code='noticeFabric' AND field_code IN ('applicationId','caseCode','countId','dyeLot','forceReason','frameCode','groupCode','issueImages','rollCode','scanCode'))
              OR (resource_code='noticeFabricCreate' AND field_code IN ('caseCode','dyeLot','forceReason','frameCode','groupCode','issueImages','rollCode','scanCode'))
              OR (resource_code='orderTask' AND field_code IN ('warehouseId'))
              OR (resource_code='orderTrackMaterial' AND field_code IN ('availableSets','singleQty','usageName'))
              OR (resource_code='productItem' AND field_code IN ('approvedFlag','attachmentsApprovedFlag','designFlag','imagesApprovedFlag','partsApprovedFlag','quoteSubmittedFlag','volume'))
              OR (resource_code='productItemTechWash' AND field_code IN ('composition','washSymbol'))
              OR (resource_code='productItemTechWashCreate' AND field_code IN ('composition','washSymbol'))
              OR (resource_code='productMaterialConfirmation' AND field_code IN ('alternateColor','approved','approvedAt','approvedByName'))
              OR (resource_code='productionOrderMilestone' AND field_code IN ('workMinutes'))
              OR (resource_code='productionOrderMilestoneCreate' AND field_code IN ('workMinutes'))
              OR (resource_code='productionOrderRatioPlan' AND field_code IN ('boxCount','looseQty'))
              OR (resource_code='productionOrderRatioPlanCreate' AND field_code IN ('boxCount','looseQty'))
              OR (resource_code='purchaseProgress' AND field_code IN ('lineCloseReason','lineClosedAt','lineClosedBy','replyOverDays','replyPoints','replyReason','replyRegisteredAt','replyRemindedAt'))
              OR (resource_code='qualityPlan' AND field_code IN ('fixedQty','flawStandard','inspectionMethod','inspectionRate','materialCategoryId','maxQty','minQty','sortOrder'))
              OR (resource_code='qualityPlanCreate' AND field_code IN ('fixedQty','flawStandard','inspectionMethod','inspectionRate','materialCategoryId','maxQty','minQty','sortOrder'))
              OR (resource_code='salesOrder' AND field_code IN ('costAmount','costItem','costMaterialId','costPrice','costQuantity','costRemark','costTotal','costs','estimatedProfit','subItems'))
              OR (resource_code='salesOrderCreate' AND field_code IN ('costItem','costMaterialId','costPrice','costQuantity','costRemark','costs'))
              OR (resource_code='sampleOrder' AND field_code IN ('actualValue','crafts','employeeId','factoryId','financeTime','hours','lossRate','materialId','materials','measurePart','measureSize','measurements','operationName','packName','packQuantity','packUnit','packaging','part','photoCaption','photoId','pictures','price','sentTime','spec','standardValue','stockAction','stockBalance','stockDelta','stockTime','stockWarehouseId','tolerance','usageName'))
              OR (resource_code='sampleOrderCreate' AND field_code IN ('actualValue','crafts','employeeId','factoryId','hours','lossRate','materialId','materials','measurePart','measureSize','measurements','operationName','packName','packQuantity','packUnit','packaging','part','photoCaption','photoId','pictures','price','spec','standardValue','stockWarehouseId','tolerance','usageName'))
              OR (resource_code='sampleProgress' AND field_code IN ('closedTime'))
              OR (resource_code='sampleQuote' AND field_code IN ('crafts','currency','exchangeRate','financeTime','hours','lossRate','operationName','part','photoCaption','photoId','pictures','profitAmount','projectQty','schemeName','schemePrice','schemeTotal','schemes','signedAt','signedName'))
              OR (resource_code='sampleQuoteCreate' AND field_code IN ('crafts','currency','exchangeRate','hours','lossRate','operationName','part','photoCaption','photoId','pictures','projectQty','schemeName','schemes'))
              OR (resource_code='sampleReview' AND field_code IN ('experimentName','experiments','failureReason','handleResult','handleScheme','pieceCode','responsibilityOwner','reviewImage2Id','reviewImage3Id','reviewImage4Id','revisionCount','testColor','testPart','verifyDuration','verifyFrequency','verifyResult'))
              OR (resource_code='sampleReviewCreate' AND field_code IN ('experimentName','experiments','failureReason','handleResult','handleScheme','pieceCode','responsibilityOwner','reviewImage2Id','reviewImage3Id','reviewImage4Id','testColor','testPart','verifyDuration','verifyFrequency','verifyResult'))
              OR (resource_code='sampleSchedule' AND field_code IN ('taskCode','teamName'))
              OR (resource_code='sampleScheduleCreate' AND field_code IN ('teamName'))
              OR (resource_code='stockFactoryreject' AND field_code IN ('amount','price','totalAmount'))
              OR (resource_code='stockFactoryrejectCreate' AND field_code IN ('price'))
              OR (resource_code='stockFinished' AND field_code IN ('newBatch','oldBatch','sourceKind','sourceNumber','sourceQuantity','sourceStatus'))
              OR (resource_code='stockMaterialMonth' AND field_code IN ('locked'))
              OR (resource_code='stockMonth' AND field_code IN ('locked'))
              OR (resource_code='stockOtherin' AND field_code IN ('barcode','barcodeState'))
              OR (resource_code='stockOtherinCreate' AND field_code IN ('barcode'))
              OR (resource_code='stockRoll' AND field_code IN ('barcodeState'))
              OR (resource_code='stockSafety' AND field_code IN ('materialBarcode'))
              OR (resource_code='stockSale' AND field_code IN ('financeApproved','priceApproved','received','settlementAmount','settlementNumber','settlementStatus'))
              OR (resource_code='stockSelfin' AND field_code IN ('customerId','dispatchId','financeApproved','receiptImage','rollCount'))
              OR (resource_code='stockSelfinCreate' AND field_code IN ('customerId','dispatchId','receiptImage','rollCount'))
              OR (resource_code='stockTransfer' AND field_code IN ('colorSeries','releaseTrack','scanCode','targetColor','targetSpec'))
              OR (resource_code='stockTransferCreate' AND field_code IN ('colorSeries','releaseTrack','scanCode','targetColor','targetSpec'))
              OR (resource_code='stockWarning' AND field_code IN ('materialBarcode'))
              OR (resource_code='supplyAccessoryDelivery' AND field_code IN ('deliveryBarcode','deliveryImages','demand','giftQuantity','inspectedQuantity','inspectedRolls','signed'))
              OR (resource_code='supplyAccessoryDeliveryCreate' AND field_code IN ('deliveryImages','demand','giftQuantity'))
              OR (resource_code='supplyFabricDelivery' AND field_code IN ('deliveryBarcode','deliveryImages','demand','giftQuantity','inspectedQuantity','inspectedRolls','signed'))
              OR (resource_code='supplyFabricDeliveryCreate' AND field_code IN ('deliveryImages','demand','giftQuantity'))
              OR (resource_code='supplyFabricQuality' AND field_code IN ('countNumber'))
              OR (resource_code='supplyHold' AND field_code IN ('allotDelta','allotNumber','reservationId'))
              OR (resource_code='supplyHoldCreate' AND field_code IN ('reservationId'))
              OR (resource_code='supplyInbound' AND field_code IN ('financeChecked','giftQuantity','inboundMode','materialBarcode'))
              OR (resource_code='supplyInboundCreate' AND field_code IN ('inboundMode','materialBarcode'))
              OR (resource_code='supplyReceipt' AND field_code IN ('demand','giftQuantity','materialBarcode'))
              OR (resource_code='supplyReceiptCreate' AND field_code IN ('demand','materialBarcode'))
              OR (resource_code='supplyReject' AND field_code IN ('materialBarcode'))
              OR (resource_code='supplyReturn' AND field_code IN ('materialBarcode'))
              OR (resource_code='supplySchedule' AND field_code IN ('minutesPerPiece','shiftHours','workers'))
              OR (resource_code='supplyScheduleCreate' AND field_code IN ('minutesPerPiece','shiftHours','workers'))
              OR (resource_code='supplySubject' AND field_code IN ('parentId'))))=0
      AND (SELECT COUNT(*) FROM role_data_scope WHERE deleted=0 AND data_scope_type IN (1037,1042,1043,1044,1045,1046,1047,1054,1055,1056,1059,1063,1064,1065,1066,1069,1071,1073,1074,1075,1078,1079,1086,1087,1097,1101,1137,1142,1159,1187,1239,1240,1242,1259,1339,1359,1459,1559,1659,1759))=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND data_scope_type IN (1037,1042,1043,1044,1045,1046,1047,1054,1055,1056,1059,1063,1064,1065,1066,1069,1071,1073,1074,1075,1078,1079,1086,1087,1097,1101,1137,1142,1159,1187,1239,1240,1242,1259,1339,1359,1459,1559,1659,1759))=0
      AND (SELECT COUNT(*) FROM open_endpoint WHERE route IN (
              'DELETE /admin/basic/freight',
              'DELETE /admin/basic/pallet',
              'DELETE /admin/basic/pallet/lines',
              'DELETE /admin/basic/pay-method',
              'DELETE /admin/basic/purpose',
              'DELETE /admin/basic/trade',
              'DELETE /admin/material/accessory/changes/approval',
              'DELETE /admin/material/item/changes/approval',
              'DELETE /admin/partner/account-change',
              'DELETE /admin/product/application',
              'DELETE /admin/product/price-ratio',
              'DELETE /admin/product/price-ratio/charges',
              'DELETE /admin/product/size-translate',
              'DELETE /admin/sales/packaging',
              'DELETE /openapi/basic/freight',
              'DELETE /openapi/basic/pallet',
              'DELETE /openapi/basic/pallet/lines',
              'DELETE /openapi/basic/pay-method',
              'DELETE /openapi/basic/purpose',
              'DELETE /openapi/basic/trade',
              'DELETE /openapi/material/accessory/changes/approval',
              'DELETE /openapi/material/item/changes/approval',
              'DELETE /openapi/partner/account-change',
              'DELETE /openapi/product/application',
              'DELETE /openapi/product/price-ratio',
              'DELETE /openapi/product/price-ratio/charges',
              'DELETE /openapi/product/size-translate',
              'DELETE /openapi/sales/packaging',
              'GET /admin/accounting/book/page',
              'GET /admin/accounting/book/{id}',
              'GET /admin/accounting/book/{id}/history',
              'GET /admin/accounting/subjects',
              'GET /admin/accounting/subjects/print',
              'GET /admin/accounting/template/page',
              'GET /admin/accounting/template/{id}',
              'GET /admin/accounting/template/{id}/history',
              'GET /admin/accounting/voucher/page',
              'GET /admin/accounting/voucher/{id}',
              'GET /admin/accounting/voucher/{id}/history',
              'GET /admin/accounting/voucher/{id}/row-fields/export',
              'GET /admin/attendance/record/page',
              'GET /admin/attendance/record/{id}',
              'GET /admin/attendance/rule/page',
              'GET /admin/attendance/rule/{id}',
              'GET /admin/attendance/summary',
              'GET /admin/attendance/summary/salary',
              'GET /admin/basic/agreement/page',
              'GET /admin/basic/agreement/{id}',
              'GET /admin/basic/agreement/{id}/copy',
              'GET /admin/basic/capacity/page',
              'GET /admin/basic/capacity/{id}',
              'GET /admin/basic/contract-party/options',
              'GET /admin/basic/contract-party/page',
              'GET /admin/basic/contract-party/{id}',
              'GET /admin/basic/contract-title/options',
              'GET /admin/basic/contract-title/page',
              'GET /admin/basic/contract-title/{id}',
              'GET /admin/basic/freight/exports',
              'GET /admin/basic/freight/import-template',
              'GET /admin/basic/freight/matches',
              'GET /admin/basic/freight/options',
              'GET /admin/basic/freight/page',
              'GET /admin/basic/freight/suppliers/options',
              'GET /admin/basic/freight/{id}',
              'GET /admin/basic/freight/{id}/history',
              'GET /admin/basic/pallet/exports',
              'GET /admin/basic/pallet/options',
              'GET /admin/basic/pallet/page',
              'GET /admin/basic/pallet/report',
              'GET /admin/basic/pallet/{id}',
              'GET /admin/basic/pallet/{id}/history',
              'GET /admin/basic/pallet/{id}/row-fields/export',
              'GET /admin/basic/pay-method/categories',
              'GET /admin/basic/pay-method/page',
              'GET /admin/basic/pay-method/{id}',
              'GET /admin/basic/pay-method/{id}/history',
              'GET /admin/basic/purpose/page',
              'GET /admin/basic/purpose/{id}',
              'GET /admin/basic/purpose/{id}/history',
              'GET /admin/basic/trade/exports',
              'GET /admin/basic/trade/options',
              'GET /admin/basic/trade/page',
              'GET /admin/basic/trade/tree',
              'GET /admin/basic/trade/{id}',
              'GET /admin/business/personnel/capacities/page',
              'GET /admin/business/personnel/capacities/{id}',
              'GET /admin/business/personnel/employees/options',
              'GET /admin/business/personnel/employees/page',
              'GET /admin/business/personnel/employees/{id}',
              'GET /admin/business/personnel/teams/options',
              'GET /admin/business/personnel/teams/page',
              'GET /admin/business/personnel/teams/{id}',
              'GET /admin/cost/share/page',
              'GET /admin/cost/share/{id}',
              'GET /admin/cost/share/{id}/row-fields/export',
              'GET /admin/cutting/plan/excesses',
              'GET /admin/cutting/plan/page',
              'GET /admin/cutting/plan/sources',
              'GET /admin/cutting/plan/tickets',
              'GET /admin/cutting/plan/{id}',
              'GET /admin/dispatch/jobs/inspection/options',
              'GET /admin/dispatch/jobs/options',
              'GET /admin/dispatch/jobs/page',
              'GET /admin/dispatch/jobs/{id}',
              'GET /admin/finance/advance/pool',
              'GET /admin/finance/month-cost/exports',
              'GET /admin/finance/month-cost/page',
              'GET /admin/finance/payablestatement/imageFileId1/files/{fileId}',
              'GET /admin/finance/payablestatement/imageFileId2/files/{fileId}',
              'GET /admin/finance/prepayment/imageFileId1/files/{fileId}',
              'GET /admin/finance/prepayment/imageFileId2/files/{fileId}',
              'GET /admin/finance/receipt/imageFileId1/files/{fileId}',
              'GET /admin/finance/receipt/imageFileId2/files/{fileId}',
              'GET /admin/finance/receivableexpense/exports',
              'GET /admin/finance/receivableexpense/imageFileId1/files/{fileId}',
              'GET /admin/finance/receivableexpense/imageFileId2/files/{fileId}',
              'GET /admin/finance/receivableexpense/import-columns',
              'GET /admin/finance/receivableexpense/import-template',
              'GET /admin/finance/receivableexpense/page',
              'GET /admin/finance/receivableexpense/partners/{id}/subject',
              'GET /admin/finance/receivableexpense/{field}/options',
              'GET /admin/finance/receivableexpense/{id}',
              'GET /admin/finance/receivableexpense/{id}/history',
              'GET /admin/finance/receivableexpense/{id}/matches',
              'GET /admin/finance/receivableexpense/{id}/matches/exports',
              'GET /admin/finance/receivableexpense/{id}/row-fields/export',
              'GET /admin/finance/settlement/coop/{id}',
              'GET /admin/finance/settlement/sale/{id}',
              'GET /admin/finance/tradefee/exports',
              'GET /admin/finance/tradefee/page',
              'GET /admin/finance/tradefee/sources',
              'GET /admin/finance/tradefee/{id}',
              'GET /admin/finance/tradefee/{id}/history',
              'GET /admin/material/accessory/{id}/barcodes',
              'GET /admin/material/conversion/inbound-source',
              'GET /admin/material/conversion/issue-source',
              'GET /admin/material/conversion/{id}/history',
              'GET /admin/material/development/exports',
              'GET /admin/material/development/page',
              'GET /admin/material/development/{id}',
              'GET /admin/material/development/{id}/history',
              'GET /admin/material/item/{id}/barcodes',
              'GET /admin/material/pricing/{id}/parts',
              'GET /admin/material/pricing/{id}/row-fields/export',
              'GET /admin/mps/order/import-template',
              'GET /admin/order/accessory-purchase/{id}/adjustments/history',
              'GET /admin/order/custom/exports',
              'GET /admin/order/custom/page',
              'GET /admin/order/custom/{id}',
              'GET /admin/order/custom/{id}/history',
              'GET /admin/order/custom/{id}/row-fields/export',
              'GET /admin/order/fabric-purchase/{id}/adjustments/history',
              'GET /admin/order/production-order/sandbox-source/{id}',
              'GET /admin/order/production-order/snapshots/same-style',
              'GET /admin/order/production-order/{id}/finished-holds',
              'GET /admin/order/production-order/{id}/finished-lots',
              'GET /admin/order/task/approvals/{id}',
              'GET /admin/order/task/{id}/accessory-issues',
              'GET /admin/order/task/{id}/fabric-issues',
              'GET /admin/order/task/{id}/receipts',
              'GET /admin/pageFields/accessoryPurchase/print-preview',
              'GET /admin/pageFields/accessoryRequisition/print-preview',
              'GET /admin/pageFields/attendanceRecord/extensions',
              'GET /admin/pageFields/attendanceRule/extensions',
              'GET /admin/pageFields/basicAgreement/extensions',
              'GET /admin/pageFields/basicBankAccount/print-preview',
              'GET /admin/pageFields/basicCapacity/extensions',
              'GET /admin/pageFields/basicCompany/print-preview',
              'GET /admin/pageFields/basicContractParty/extensions',
              'GET /admin/pageFields/basicContractTitle/extensions',
              'GET /admin/pageFields/basicCountry/print-preview',
              'GET /admin/pageFields/basicCovenant/print-preview',
              'GET /admin/pageFields/basicCurrency/print-preview',
              'GET /admin/pageFields/basicDeliveryAddress/print-preview',
              'GET /admin/pageFields/basicDeliveryCategory/print-preview',
              'GET /admin/pageFields/basicDeliveryCompany/print-preview',
              'GET /admin/pageFields/basicFreight/extensions',
              'GET /admin/pageFields/basicPallet/extensions',
              'GET /admin/pageFields/basicPayMethod/extensions',
              'GET /admin/pageFields/basicPurpose/extensions',
              'GET /admin/pageFields/basicTrade/extensions',
              'GET /admin/pageFields/basicTransport/print-preview',
              'GET /admin/pageFields/basicWarehouseRule/print-preview',
              'GET /admin/pageFields/bidProject/extensions',
              'GET /admin/pageFields/cooperationAccessoryin/print-preview',
              'GET /admin/pageFields/cooperationAccessoryissue/print-preview',
              'GET /admin/pageFields/cooperationAccessorypick/print-preview',
              'GET /admin/pageFields/cooperationBuy/print-preview',
              'GET /admin/pageFields/cooperationBuyin/print-preview',
              'GET /admin/pageFields/cooperationBuyreturn/print-preview',
              'GET /admin/pageFields/cooperationConsume/print-preview',
              'GET /admin/pageFields/cooperationFabricin/print-preview',
              'GET /admin/pageFields/cooperationFabricissue/print-preview',
              'GET /admin/pageFields/cooperationFabricpick/print-preview',
              'GET /admin/pageFields/cooperationMaterial/print-preview',
              'GET /admin/pageFields/cooperationOutsideNote/extensions',
              'GET /admin/pageFields/cooperationProcess/print-preview',
              'GET /admin/pageFields/cooperationProcessin/print-preview',
              'GET /admin/pageFields/cooperationProcessreturn/print-preview',
              'GET /admin/pageFields/cooperationRefund/print-preview',
              'GET /admin/pageFields/cooperationSettle/print-preview',
              'GET /admin/pageFields/costShare/extensions',
              'GET /admin/pageFields/cuttingPlan/extensions',
              'GET /admin/pageFields/designTask/extensions',
              'GET /admin/pageFields/dispatchJob/extensions',
              'GET /admin/pageFields/fabricPurchase/print-preview',
              'GET /admin/pageFields/fabricRequisition/print-preview',
              'GET /admin/pageFields/financeAdvance/print-preview',
              'GET /admin/pageFields/financeBook/extensions',
              'GET /admin/pageFields/financeLedgerNote/extensions',
              'GET /admin/pageFields/financeMonthCost/extensions',
              'GET /admin/pageFields/financePayableadjust/print-preview',
              'GET /admin/pageFields/financePayableexpense/print-preview',
              'GET /admin/pageFields/financePayableopening/print-preview',
              'GET /admin/pageFields/financePayablestatement/print-preview',
              'GET /admin/pageFields/financePayout/print-preview',
              'GET /admin/pageFields/financePrepayment/print-preview',
              'GET /admin/pageFields/financeReceipt/print-preview',
              'GET /admin/pageFields/financeReceivableadjust/print-preview',
              'GET /admin/pageFields/financeReceivableexpense/export',
              'GET /admin/pageFields/financeReceivableexpense/extensions',
              'GET /admin/pageFields/financeReceivableexpense/page',
              'GET /admin/pageFields/financeReceivableexpense/print-preview',
              'GET /admin/pageFields/financeReceivableopening/print-preview',
              'GET /admin/pageFields/financeReceivablestatement/print-preview',
              'GET /admin/pageFields/financeTemplate/extensions',
              'GET /admin/pageFields/financeTradeFee/extensions',
              'GET /admin/pageFields/financeVoucher/extensions',
              'GET /admin/pageFields/materialAccessory/print-preview',
              'GET /admin/pageFields/materialCategory/print-preview',
              'GET /admin/pageFields/materialControl/print-preview',
              'GET /admin/pageFields/materialConversion/print-preview',
              'GET /admin/pageFields/materialDevelopment/extensions',
              'GET /admin/pageFields/materialItem/print-preview',
              'GET /admin/pageFields/materialPricing/print-preview',
              'GET /admin/pageFields/mpsCostNote/extensions',
              'GET /admin/pageFields/mpsOrder/print-preview',
              'GET /admin/pageFields/noticeAccessory/print-preview',
              'GET /admin/pageFields/noticeFabric/print-preview',
              'GET /admin/pageFields/orderCustom/extensions',
              'GET /admin/pageFields/orderTask/print-preview',
              'GET /admin/pageFields/orderTrackNote/extensions',
              'GET /admin/pageFields/partnerAccountChange/extensions',
              'GET /admin/pageFields/performanceAccount/extensions',
              'GET /admin/pageFields/performanceRule/extensions',
              'GET /admin/pageFields/personnelCapacity/extensions',
              'GET /admin/pageFields/personnelEmployee/extensions',
              'GET /admin/pageFields/personnelTeam/extensions',
              'GET /admin/pageFields/pieceStock/extensions',
              'GET /admin/pageFields/productApplication/extensions',
              'GET /admin/pageFields/productBrand/print-preview',
              'GET /admin/pageFields/productCategory/print-preview',
              'GET /admin/pageFields/productColor/print-preview',
              'GET /admin/pageFields/productCraftBank/extensions',
              'GET /admin/pageFields/productItem/print-preview',
              'GET /admin/pageFields/productLabel/extensions',
              'GET /admin/pageFields/productPattern/extensions',
              'GET /admin/pageFields/productPriceRatio/extensions',
              'GET /admin/pageFields/productSizeGroup/print-preview',
              'GET /admin/pageFields/productSizeTranslate/extensions',
              'GET /admin/pageFields/productStandard/print-preview',
              'GET /admin/pageFields/productStyle/print-preview',
              'GET /admin/pageFields/productionOrder/print-preview',
              'GET /admin/pageFields/purchaseProgressNote/extensions',
              'GET /admin/pageFields/qualityCriterion/extensions',
              'GET /admin/pageFields/qualityPhysical/extensions',
              'GET /admin/pageFields/qualityPlan/print-preview',
              'GET /admin/pageFields/qualityWorkshop/extensions',
              'GET /admin/pageFields/salesOrder/print-preview',
              'GET /admin/pageFields/salesPackaging/extensions',
              'GET /admin/pageFields/sampleCapacity/print-preview',
              'GET /admin/pageFields/sampleLoan/print-preview',
              'GET /admin/pageFields/sampleOrder/print-preview',
              'GET /admin/pageFields/sampleProgress/print-preview',
              'GET /admin/pageFields/sampleQuote/print-preview',
              'GET /admin/pageFields/sampleReview/print-preview',
              'GET /admin/pageFields/sampleSchedule/print-preview',
              'GET /admin/pageFields/sampleWage/print-preview',
              'GET /admin/pageFields/stockAdjust/print-preview',
              'GET /admin/pageFields/stockAllocate/print-preview',
              'GET /admin/pageFields/stockConsumecount/export',
              'GET /admin/pageFields/stockConsumecount/extensions',
              'GET /admin/pageFields/stockConsumecount/page',
              'GET /admin/pageFields/stockConsumecount/print-preview',
              'GET /admin/pageFields/stockConsumein/export',
              'GET /admin/pageFields/stockConsumein/extensions',
              'GET /admin/pageFields/stockConsumein/page',
              'GET /admin/pageFields/stockConsumein/print-preview',
              'GET /admin/pageFields/stockConsumeout/export',
              'GET /admin/pageFields/stockConsumeout/extensions',
              'GET /admin/pageFields/stockConsumeout/page',
              'GET /admin/pageFields/stockConsumeout/print-preview',
              'GET /admin/pageFields/stockConsumetransfer/export',
              'GET /admin/pageFields/stockConsumetransfer/extensions',
              'GET /admin/pageFields/stockConsumetransfer/page',
              'GET /admin/pageFields/stockConsumetransfer/print-preview',
              'GET /admin/pageFields/stockFactoryreject/print-preview',
              'GET /admin/pageFields/stockFinishedNote/extensions',
              'GET /admin/pageFields/stockFrame/export',
              'GET /admin/pageFields/stockFrame/extensions',
              'GET /admin/pageFields/stockFrame/page',
              'GET /admin/pageFields/stockFrame/print-preview',
              'GET /admin/pageFields/stockIncoming/extensions',
              'GET /admin/pageFields/stockMaterialMonthNote/extensions',
              'GET /admin/pageFields/stockMonthNote/extensions',
              'GET /admin/pageFields/stockOtherin/print-preview',
              'GET /admin/pageFields/stockOtherout/print-preview',
              'GET /admin/pageFields/stockPacking/extensions',
              'GET /admin/pageFields/stockReportNote/extensions',
              'GET /admin/pageFields/stockRoll/print-preview',
              'GET /admin/pageFields/stockSafety/print-preview',
              'GET /admin/pageFields/stockSale/print-preview',
              'GET /admin/pageFields/stockSalereturn/print-preview',
              'GET /admin/pageFields/stockSelfin/print-preview',
              'GET /admin/pageFields/stockSummaryNote/extensions',
              'GET /admin/pageFields/stockToolcount/export',
              'GET /admin/pageFields/stockToolcount/extensions',
              'GET /admin/pageFields/stockToolcount/page',
              'GET /admin/pageFields/stockToolcount/print-preview',
              'GET /admin/pageFields/stockToolin/export',
              'GET /admin/pageFields/stockToolin/extensions',
              'GET /admin/pageFields/stockToolin/page',
              'GET /admin/pageFields/stockToolin/print-preview',
              'GET /admin/pageFields/stockToolout/export',
              'GET /admin/pageFields/stockToolout/extensions',
              'GET /admin/pageFields/stockToolout/page',
              'GET /admin/pageFields/stockToolout/print-preview',
              'GET /admin/pageFields/stockTooltransfer/export',
              'GET /admin/pageFields/stockTooltransfer/extensions',
              'GET /admin/pageFields/stockTooltransfer/page',
              'GET /admin/pageFields/stockTooltransfer/print-preview',
              'GET /admin/pageFields/stockTransfer/print-preview',
              'GET /admin/pageFields/stockTransport/extensions',
              'GET /admin/pageFields/stockWarningNote/extensions',
              'GET /admin/pageFields/supplyAccept/print-preview',
              'GET /admin/pageFields/supplyAccessoryDelivery/print-preview',
              'GET /admin/pageFields/supplyAccessoryQuality/print-preview',
              'GET /admin/pageFields/supplyBom/print-preview',
              'GET /admin/pageFields/supplyExtra/print-preview',
              'GET /admin/pageFields/supplyFabricDelivery/print-preview',
              'GET /admin/pageFields/supplyFabricQuality/print-preview',
              'GET /admin/pageFields/supplyHold/print-preview',
              'GET /admin/pageFields/supplyInbound/print-preview',
              'GET /admin/pageFields/supplyIssue/print-preview',
              'GET /admin/pageFields/supplyOutsource/print-preview',
              'GET /admin/pageFields/supplyPayment/print-preview',
              'GET /admin/pageFields/supplyProgress/print-preview',
              'GET /admin/pageFields/supplyQuality/print-preview',
              'GET /admin/pageFields/supplyRate/print-preview',
              'GET /admin/pageFields/supplyReceipt/print-preview',
              'GET /admin/pageFields/supplyRefund/print-preview',
              'GET /admin/pageFields/supplyReject/print-preview',
              'GET /admin/pageFields/supplyReturn/print-preview',
              'GET /admin/pageFields/supplySchedule/print-preview',
              'GET /admin/pageFields/supplySettlement/print-preview',
              'GET /admin/pageFields/supplySubstitute/print-preview',
              'GET /admin/pageFields/supplyTransit/print-preview',
              'GET /admin/pageFields/workpaySheet/extensions',
              'GET /admin/partner/account-change/page',
              'GET /admin/partner/account-change/{id}',
              'GET /admin/partner/account-change/{id}/history',
              'GET /admin/performance/account/deletions',
              'GET /admin/performance/account/exports',
              'GET /admin/performance/account/page',
              'GET /admin/performance/account/pending',
              'GET /admin/performance/account/{id}',
              'GET /admin/performance/account/{id}/history',
              'GET /admin/performance/rule/exports',
              'GET /admin/performance/rule/page',
              'GET /admin/performance/rule/{id}',
              'GET /admin/performance/rule/{id}/history',
              'GET /admin/pieces/stock/exports',
              'GET /admin/pieces/stock/kits',
              'GET /admin/pieces/stock/page',
              'GET /admin/pieces/stock/stock',
              'GET /admin/pieces/stock/warehouses',
              'GET /admin/pieces/stock/{id}',
              'GET /admin/product/application/page',
              'GET /admin/product/application/{id}',
              'GET /admin/product/craft-bank/exports',
              'GET /admin/product/craft-bank/page',
              'GET /admin/product/craft-bank/{id}',
              'GET /admin/product/craft-bank/{id}/history',
              'GET /admin/product/craft-bank/{id}/row-fields/export',
              'GET /admin/product/image-search/candidates',
              'GET /admin/product/image-search/{source}/{id}/{fileId}/content',
              'GET /admin/product/label/page',
              'GET /admin/product/label/{id}',
              'GET /admin/product/label/{id}/row-fields/export',
              'GET /admin/product/pattern/exports',
              'GET /admin/product/pattern/page',
              'GET /admin/product/pattern/{id}',
              'GET /admin/product/pattern/{id}/history',
              'GET /admin/product/pattern/{id}/row-fields/export',
              'GET /admin/product/price-ratio/charges',
              'GET /admin/product/price-ratio/exports',
              'GET /admin/product/price-ratio/page',
              'GET /admin/product/price-ratio/quotes',
              'GET /admin/product/price-ratio/{id}',
              'GET /admin/product/size-translate/exports',
              'GET /admin/product/size-translate/page',
              'GET /admin/product/size-translate/translations',
              'GET /admin/product/size-translate/{id}',
              'GET /admin/production/schedule/capacities/history',
              'GET /admin/project/bid/exports',
              'GET /admin/project/bid/page',
              'GET /admin/project/bid/{id}',
              'GET /admin/project/bid/{id}/history',
              'GET /admin/project/bid/{id}/row-fields/export',
              'GET /admin/project/design/exports',
              'GET /admin/project/design/page',
              'GET /admin/project/design/{id}',
              'GET /admin/project/design/{id}/history',
              'GET /admin/project/design/{id}/row-fields/export',
              'GET /admin/quality/criterion/exports',
              'GET /admin/quality/criterion/page',
              'GET /admin/quality/criterion/{id}',
              'GET /admin/quality/criterion/{id}/history',
              'GET /admin/quality/criterion/{id}/selection',
              'GET /admin/quality/finished/{id}/paper',
              'GET /admin/quality/physical/export',
              'GET /admin/quality/physical/page',
              'GET /admin/quality/physical/sources',
              'GET /admin/quality/physical/{id}',
              'GET /admin/quality/physical/{id}/history',
              'GET /admin/quality/physical/{id}/print',
              'GET /admin/quality/physical/{id}/row-fields/export',
              'GET /admin/quality/workshop/export',
              'GET /admin/quality/workshop/page',
              'GET /admin/quality/workshop/summary',
              'GET /admin/quality/workshop/{id}',
              'GET /admin/quality/workshop/{id}/history',
              'GET /admin/sales/order/{id}/delivery',
              'GET /admin/sales/packaging/orders/{id}',
              'GET /admin/sales/packaging/page',
              'GET /admin/sales/packaging/tree',
              'GET /admin/sales/packaging/{id}',
              'GET /admin/sales/packaging/{id}/row-fields/export',
              'GET /admin/sales/packaging/{id}/snapshots',
              'GET /admin/sample/order/stock/page',
              'GET /admin/stock/consume/events',
              'GET /admin/stock/consume/exports',
              'GET /admin/stock/consume/options/warehouseId',
              'GET /admin/stock/consume/page',
              'GET /admin/stock/consumecount/exports',
              'GET /admin/stock/consumecount/import-columns',
              'GET /admin/stock/consumecount/import-template',
              'GET /admin/stock/consumecount/options/{field}',
              'GET /admin/stock/consumecount/page',
              'GET /admin/stock/consumecount/{id}',
              'GET /admin/stock/consumecount/{id}/history',
              'GET /admin/stock/consumecount/{id}/row-fields/export',
              'GET /admin/stock/consumein/exports',
              'GET /admin/stock/consumein/import-columns',
              'GET /admin/stock/consumein/import-template',
              'GET /admin/stock/consumein/options/{field}',
              'GET /admin/stock/consumein/page',
              'GET /admin/stock/consumein/{id}',
              'GET /admin/stock/consumein/{id}/history',
              'GET /admin/stock/consumein/{id}/row-fields/export',
              'GET /admin/stock/consumeout/exports',
              'GET /admin/stock/consumeout/import-columns',
              'GET /admin/stock/consumeout/import-template',
              'GET /admin/stock/consumeout/options/{field}',
              'GET /admin/stock/consumeout/page',
              'GET /admin/stock/consumeout/{id}',
              'GET /admin/stock/consumeout/{id}/history',
              'GET /admin/stock/consumeout/{id}/row-fields/export',
              'GET /admin/stock/consumetransfer/exports',
              'GET /admin/stock/consumetransfer/import-columns',
              'GET /admin/stock/consumetransfer/import-template',
              'GET /admin/stock/consumetransfer/options/{field}',
              'GET /admin/stock/consumetransfer/page',
              'GET /admin/stock/consumetransfer/{id}',
              'GET /admin/stock/consumetransfer/{id}/history',
              'GET /admin/stock/consumetransfer/{id}/row-fields/export',
              'GET /admin/stock/count/collection',
              'GET /admin/stock/count/frame-scan',
              'GET /admin/stock/count/scan',
              'GET /admin/stock/count/{id}/print',
              'GET /admin/stock/count/{id}/workbook/import-template',
              'GET /admin/stock/delivery-month/status',
              'GET /admin/stock/finished/skc',
              'GET /admin/stock/finished/skc/lots',
              'GET /admin/stock/finished/snapshots',
              'GET /admin/stock/finished/trace',
              'GET /admin/stock/frame/exports',
              'GET /admin/stock/frame/import-columns',
              'GET /admin/stock/frame/import-template',
              'GET /admin/stock/frame/lots',
              'GET /admin/stock/frame/options/{field}',
              'GET /admin/stock/frame/page',
              'GET /admin/stock/frame/{id}',
              'GET /admin/stock/frame/{id}/history',
              'GET /admin/stock/frame/{id}/row-fields/export',
              'GET /admin/stock/incoming/exports',
              'GET /admin/stock/incoming/options',
              'GET /admin/stock/incoming/page',
              'GET /admin/stock/incoming/{id}',
              'GET /admin/stock/movement/exports',
              'GET /admin/stock/movement/page',
              'GET /admin/stock/packing/page',
              'GET /admin/stock/packing/{id}',
              'GET /admin/stock/packing/{id}/history',
              'GET /admin/stock/packing/{id}/labels',
              'GET /admin/stock/packing/{id}/row-fields/export',
              'GET /admin/stock/tool/events',
              'GET /admin/stock/tool/exports',
              'GET /admin/stock/tool/options/warehouseId',
              'GET /admin/stock/tool/page',
              'GET /admin/stock/toolcount/exports',
              'GET /admin/stock/toolcount/import-columns',
              'GET /admin/stock/toolcount/import-template',
              'GET /admin/stock/toolcount/options/{field}',
              'GET /admin/stock/toolcount/page',
              'GET /admin/stock/toolcount/{id}',
              'GET /admin/stock/toolcount/{id}/history',
              'GET /admin/stock/toolcount/{id}/row-fields/export',
              'GET /admin/stock/toolin/exports',
              'GET /admin/stock/toolin/import-columns',
              'GET /admin/stock/toolin/import-template',
              'GET /admin/stock/toolin/options/{field}',
              'GET /admin/stock/toolin/page',
              'GET /admin/stock/toolin/{id}',
              'GET /admin/stock/toolin/{id}/history',
              'GET /admin/stock/toolin/{id}/row-fields/export',
              'GET /admin/stock/toolout/exports',
              'GET /admin/stock/toolout/import-columns',
              'GET /admin/stock/toolout/import-template',
              'GET /admin/stock/toolout/options/{field}',
              'GET /admin/stock/toolout/page',
              'GET /admin/stock/toolout/{id}',
              'GET /admin/stock/toolout/{id}/history',
              'GET /admin/stock/toolout/{id}/row-fields/export',
              'GET /admin/stock/tooltransfer/exports',
              'GET /admin/stock/tooltransfer/import-columns',
              'GET /admin/stock/tooltransfer/import-template',
              'GET /admin/stock/tooltransfer/options/{field}',
              'GET /admin/stock/tooltransfer/page',
              'GET /admin/stock/tooltransfer/{id}',
              'GET /admin/stock/tooltransfer/{id}/history',
              'GET /admin/stock/tooltransfer/{id}/row-fields/export',
              'GET /admin/stock/transport/page',
              'GET /admin/stock/transport/sources',
              'GET /admin/stock/transport/{id}',
              'GET /admin/stock/transport/{id}/history',
              'GET /admin/stock/transport/{id}/row-fields/export',
              'GET /admin/stock/transport/{id}/ticket',
              'GET /admin/supply/AccessoryDelivery/{id}/delivery-lots',
              'GET /admin/supply/FabricDelivery/{id}/delivery-lots',
              'GET /admin/workpay/sheet/exports',
              'GET /admin/workpay/sheet/page',
              'GET /admin/workpay/sheet/{id}',
              'GET /admin/workpay/sheet/{id}/history',
              'GET /admin/workpay/sheet/{id}/row-fields/export',
              'GET /openapi/accounting/book/page',
              'GET /openapi/accounting/book/{id}',
              'GET /openapi/accounting/book/{id}/history',
              'GET /openapi/accounting/subjects',
              'GET /openapi/accounting/subjects/print',
              'GET /openapi/accounting/template/page',
              'GET /openapi/accounting/template/{id}',
              'GET /openapi/accounting/template/{id}/history',
              'GET /openapi/accounting/voucher/page',
              'GET /openapi/accounting/voucher/{id}',
              'GET /openapi/accounting/voucher/{id}/history',
              'GET /openapi/accounting/voucher/{id}/row-fields/export',
              'GET /openapi/attendance/record/page',
              'GET /openapi/attendance/record/{id}',
              'GET /openapi/attendance/rule/page',
              'GET /openapi/attendance/rule/{id}',
              'GET /openapi/attendance/summary',
              'GET /openapi/attendance/summary/salary',
              'GET /openapi/basic/agreement/page',
              'GET /openapi/basic/agreement/{id}',
              'GET /openapi/basic/agreement/{id}/copy',
              'GET /openapi/basic/capacity/page',
              'GET /openapi/basic/capacity/{id}',
              'GET /openapi/basic/contract-party/options',
              'GET /openapi/basic/contract-party/page',
              'GET /openapi/basic/contract-party/{id}',
              'GET /openapi/basic/contract-title/options',
              'GET /openapi/basic/contract-title/page',
              'GET /openapi/basic/contract-title/{id}',
              'GET /openapi/basic/freight/exports',
              'GET /openapi/basic/freight/import-template',
              'GET /openapi/basic/freight/matches',
              'GET /openapi/basic/freight/options',
              'GET /openapi/basic/freight/page',
              'GET /openapi/basic/freight/suppliers/options',
              'GET /openapi/basic/freight/{id}',
              'GET /openapi/basic/freight/{id}/history',
              'GET /openapi/basic/pallet/exports',
              'GET /openapi/basic/pallet/options',
              'GET /openapi/basic/pallet/page',
              'GET /openapi/basic/pallet/report',
              'GET /openapi/basic/pallet/{id}',
              'GET /openapi/basic/pallet/{id}/history',
              'GET /openapi/basic/pallet/{id}/row-fields/export',
              'GET /openapi/basic/pay-method/categories',
              'GET /openapi/basic/pay-method/page',
              'GET /openapi/basic/pay-method/{id}',
              'GET /openapi/basic/pay-method/{id}/history',
              'GET /openapi/basic/purpose/page',
              'GET /openapi/basic/purpose/{id}',
              'GET /openapi/basic/purpose/{id}/history',
              'GET /openapi/basic/trade/exports',
              'GET /openapi/basic/trade/options',
              'GET /openapi/basic/trade/page',
              'GET /openapi/basic/trade/tree',
              'GET /openapi/basic/trade/{id}',
              'GET /openapi/business/personnel/capacities/page',
              'GET /openapi/business/personnel/capacities/{id}',
              'GET /openapi/business/personnel/employees/options',
              'GET /openapi/business/personnel/employees/page',
              'GET /openapi/business/personnel/employees/{id}',
              'GET /openapi/business/personnel/teams/options',
              'GET /openapi/business/personnel/teams/page',
              'GET /openapi/business/personnel/teams/{id}',
              'GET /openapi/cost/share/page',
              'GET /openapi/cost/share/{id}',
              'GET /openapi/cost/share/{id}/row-fields/export',
              'GET /openapi/cutting/plan/excesses',
              'GET /openapi/cutting/plan/page',
              'GET /openapi/cutting/plan/sources',
              'GET /openapi/cutting/plan/tickets',
              'GET /openapi/cutting/plan/{id}',
              'GET /openapi/dispatch/jobs/inspection/options',
              'GET /openapi/dispatch/jobs/options',
              'GET /openapi/dispatch/jobs/page',
              'GET /openapi/dispatch/jobs/{id}',
              'GET /openapi/finance/advance/pool',
              'GET /openapi/finance/month-cost/exports',
              'GET /openapi/finance/month-cost/page',
              'GET /openapi/finance/payablestatement/imageFileId1/files/{fileId}',
              'GET /openapi/finance/payablestatement/imageFileId2/files/{fileId}',
              'GET /openapi/finance/prepayment/imageFileId1/files/{fileId}',
              'GET /openapi/finance/prepayment/imageFileId2/files/{fileId}',
              'GET /openapi/finance/receipt/imageFileId1/files/{fileId}',
              'GET /openapi/finance/receipt/imageFileId2/files/{fileId}',
              'GET /openapi/finance/receivableexpense/exports',
              'GET /openapi/finance/receivableexpense/imageFileId1/files/{fileId}',
              'GET /openapi/finance/receivableexpense/imageFileId2/files/{fileId}',
              'GET /openapi/finance/receivableexpense/import-columns',
              'GET /openapi/finance/receivableexpense/import-template',
              'GET /openapi/finance/receivableexpense/page',
              'GET /openapi/finance/receivableexpense/partners/{id}/subject',
              'GET /openapi/finance/receivableexpense/{field}/options',
              'GET /openapi/finance/receivableexpense/{id}',
              'GET /openapi/finance/receivableexpense/{id}/history',
              'GET /openapi/finance/receivableexpense/{id}/matches',
              'GET /openapi/finance/receivableexpense/{id}/matches/exports',
              'GET /openapi/finance/receivableexpense/{id}/row-fields/export',
              'GET /openapi/finance/settlement/coop/{id}',
              'GET /openapi/finance/settlement/sale/{id}',
              'GET /openapi/finance/tradefee/exports',
              'GET /openapi/finance/tradefee/page',
              'GET /openapi/finance/tradefee/sources',
              'GET /openapi/finance/tradefee/{id}',
              'GET /openapi/finance/tradefee/{id}/history',
              'GET /openapi/material/accessory/{id}/barcodes',
              'GET /openapi/material/conversion/inbound-source',
              'GET /openapi/material/conversion/issue-source',
              'GET /openapi/material/conversion/{id}/history',
              'GET /openapi/material/development/exports',
              'GET /openapi/material/development/page',
              'GET /openapi/material/development/{id}',
              'GET /openapi/material/development/{id}/history',
              'GET /openapi/material/item/{id}/barcodes',
              'GET /openapi/material/pricing/{id}/parts',
              'GET /openapi/material/pricing/{id}/row-fields/export',
              'GET /openapi/mps/order/import-template',
              'GET /openapi/order/accessory-purchase/{id}/adjustments/history',
              'GET /openapi/order/custom/exports',
              'GET /openapi/order/custom/page',
              'GET /openapi/order/custom/{id}',
              'GET /openapi/order/custom/{id}/history',
              'GET /openapi/order/custom/{id}/row-fields/export',
              'GET /openapi/order/fabric-purchase/{id}/adjustments/history',
              'GET /openapi/order/production-order/sandbox-source/{id}',
              'GET /openapi/order/production-order/snapshots/same-style',
              'GET /openapi/order/production-order/{id}/finished-holds',
              'GET /openapi/order/production-order/{id}/finished-lots',
              'GET /openapi/order/task/approvals/{id}',
              'GET /openapi/order/task/{id}/accessory-issues',
              'GET /openapi/order/task/{id}/fabric-issues',
              'GET /openapi/order/task/{id}/receipts',
              'GET /openapi/pageFields/accessoryPurchase/print-preview',
              'GET /openapi/pageFields/accessoryRequisition/print-preview',
              'GET /openapi/pageFields/attendanceRecord/extensions',
              'GET /openapi/pageFields/attendanceRule/extensions',
              'GET /openapi/pageFields/basicAgreement/extensions',
              'GET /openapi/pageFields/basicBankAccount/print-preview',
              'GET /openapi/pageFields/basicCapacity/extensions',
              'GET /openapi/pageFields/basicCompany/print-preview',
              'GET /openapi/pageFields/basicContractParty/extensions',
              'GET /openapi/pageFields/basicContractTitle/extensions',
              'GET /openapi/pageFields/basicCountry/print-preview',
              'GET /openapi/pageFields/basicCovenant/print-preview',
              'GET /openapi/pageFields/basicCurrency/print-preview',
              'GET /openapi/pageFields/basicDeliveryAddress/print-preview',
              'GET /openapi/pageFields/basicDeliveryCategory/print-preview',
              'GET /openapi/pageFields/basicDeliveryCompany/print-preview',
              'GET /openapi/pageFields/basicFreight/extensions',
              'GET /openapi/pageFields/basicPallet/extensions',
              'GET /openapi/pageFields/basicPayMethod/extensions',
              'GET /openapi/pageFields/basicPurpose/extensions',
              'GET /openapi/pageFields/basicTrade/extensions',
              'GET /openapi/pageFields/basicTransport/print-preview',
              'GET /openapi/pageFields/basicWarehouseRule/print-preview',
              'GET /openapi/pageFields/bidProject/extensions',
              'GET /openapi/pageFields/cooperationAccessoryin/print-preview',
              'GET /openapi/pageFields/cooperationAccessoryissue/print-preview',
              'GET /openapi/pageFields/cooperationAccessorypick/print-preview',
              'GET /openapi/pageFields/cooperationBuy/print-preview',
              'GET /openapi/pageFields/cooperationBuyin/print-preview',
              'GET /openapi/pageFields/cooperationBuyreturn/print-preview',
              'GET /openapi/pageFields/cooperationConsume/print-preview',
              'GET /openapi/pageFields/cooperationFabricin/print-preview',
              'GET /openapi/pageFields/cooperationFabricissue/print-preview',
              'GET /openapi/pageFields/cooperationFabricpick/print-preview',
              'GET /openapi/pageFields/cooperationMaterial/print-preview',
              'GET /openapi/pageFields/cooperationOutsideNote/extensions',
              'GET /openapi/pageFields/cooperationProcess/print-preview',
              'GET /openapi/pageFields/cooperationProcessin/print-preview',
              'GET /openapi/pageFields/cooperationProcessreturn/print-preview',
              'GET /openapi/pageFields/cooperationRefund/print-preview',
              'GET /openapi/pageFields/cooperationSettle/print-preview',
              'GET /openapi/pageFields/costShare/extensions',
              'GET /openapi/pageFields/cuttingPlan/extensions',
              'GET /openapi/pageFields/designTask/extensions',
              'GET /openapi/pageFields/dispatchJob/extensions',
              'GET /openapi/pageFields/fabricPurchase/print-preview',
              'GET /openapi/pageFields/fabricRequisition/print-preview',
              'GET /openapi/pageFields/financeAdvance/print-preview',
              'GET /openapi/pageFields/financeBook/extensions',
              'GET /openapi/pageFields/financeLedgerNote/extensions',
              'GET /openapi/pageFields/financeMonthCost/extensions',
              'GET /openapi/pageFields/financePayableadjust/print-preview',
              'GET /openapi/pageFields/financePayableexpense/print-preview',
              'GET /openapi/pageFields/financePayableopening/print-preview',
              'GET /openapi/pageFields/financePayablestatement/print-preview',
              'GET /openapi/pageFields/financePayout/print-preview',
              'GET /openapi/pageFields/financePrepayment/print-preview',
              'GET /openapi/pageFields/financeReceipt/print-preview',
              'GET /openapi/pageFields/financeReceivableadjust/print-preview',
              'GET /openapi/pageFields/financeReceivableexpense/export',
              'GET /openapi/pageFields/financeReceivableexpense/extensions',
              'GET /openapi/pageFields/financeReceivableexpense/page',
              'GET /openapi/pageFields/financeReceivableexpense/print-preview',
              'GET /openapi/pageFields/financeReceivableopening/print-preview',
              'GET /openapi/pageFields/financeReceivablestatement/print-preview',
              'GET /openapi/pageFields/financeTemplate/extensions',
              'GET /openapi/pageFields/financeTradeFee/extensions',
              'GET /openapi/pageFields/financeVoucher/extensions',
              'GET /openapi/pageFields/materialAccessory/print-preview',
              'GET /openapi/pageFields/materialCategory/print-preview',
              'GET /openapi/pageFields/materialControl/print-preview',
              'GET /openapi/pageFields/materialConversion/print-preview',
              'GET /openapi/pageFields/materialDevelopment/extensions',
              'GET /openapi/pageFields/materialItem/print-preview',
              'GET /openapi/pageFields/materialPricing/print-preview',
              'GET /openapi/pageFields/mpsCostNote/extensions',
              'GET /openapi/pageFields/mpsOrder/print-preview',
              'GET /openapi/pageFields/noticeAccessory/print-preview',
              'GET /openapi/pageFields/noticeFabric/print-preview',
              'GET /openapi/pageFields/orderCustom/extensions',
              'GET /openapi/pageFields/orderTask/print-preview',
              'GET /openapi/pageFields/orderTrackNote/extensions',
              'GET /openapi/pageFields/partnerAccountChange/extensions',
              'GET /openapi/pageFields/performanceAccount/extensions',
              'GET /openapi/pageFields/performanceRule/extensions',
              'GET /openapi/pageFields/personnelCapacity/extensions',
              'GET /openapi/pageFields/personnelEmployee/extensions',
              'GET /openapi/pageFields/personnelTeam/extensions',
              'GET /openapi/pageFields/pieceStock/extensions',
              'GET /openapi/pageFields/productApplication/extensions',
              'GET /openapi/pageFields/productBrand/print-preview',
              'GET /openapi/pageFields/productCategory/print-preview',
              'GET /openapi/pageFields/productColor/print-preview',
              'GET /openapi/pageFields/productCraftBank/extensions',
              'GET /openapi/pageFields/productItem/print-preview',
              'GET /openapi/pageFields/productLabel/extensions',
              'GET /openapi/pageFields/productPattern/extensions',
              'GET /openapi/pageFields/productPriceRatio/extensions',
              'GET /openapi/pageFields/productSizeGroup/print-preview',
              'GET /openapi/pageFields/productSizeTranslate/extensions',
              'GET /openapi/pageFields/productStandard/print-preview',
              'GET /openapi/pageFields/productStyle/print-preview',
              'GET /openapi/pageFields/productionOrder/print-preview',
              'GET /openapi/pageFields/purchaseProgressNote/extensions',
              'GET /openapi/pageFields/qualityCriterion/extensions',
              'GET /openapi/pageFields/qualityPhysical/extensions',
              'GET /openapi/pageFields/qualityPlan/print-preview',
              'GET /openapi/pageFields/qualityWorkshop/extensions',
              'GET /openapi/pageFields/salesOrder/print-preview',
              'GET /openapi/pageFields/salesPackaging/extensions',
              'GET /openapi/pageFields/sampleCapacity/print-preview',
              'GET /openapi/pageFields/sampleLoan/print-preview',
              'GET /openapi/pageFields/sampleOrder/print-preview',
              'GET /openapi/pageFields/sampleProgress/print-preview',
              'GET /openapi/pageFields/sampleQuote/print-preview',
              'GET /openapi/pageFields/sampleReview/print-preview',
              'GET /openapi/pageFields/sampleSchedule/print-preview',
              'GET /openapi/pageFields/sampleWage/print-preview',
              'GET /openapi/pageFields/stockAdjust/print-preview',
              'GET /openapi/pageFields/stockAllocate/print-preview',
              'GET /openapi/pageFields/stockConsumecount/export',
              'GET /openapi/pageFields/stockConsumecount/extensions',
              'GET /openapi/pageFields/stockConsumecount/page',
              'GET /openapi/pageFields/stockConsumecount/print-preview',
              'GET /openapi/pageFields/stockConsumein/export',
              'GET /openapi/pageFields/stockConsumein/extensions',
              'GET /openapi/pageFields/stockConsumein/page',
              'GET /openapi/pageFields/stockConsumein/print-preview',
              'GET /openapi/pageFields/stockConsumeout/export',
              'GET /openapi/pageFields/stockConsumeout/extensions',
              'GET /openapi/pageFields/stockConsumeout/page',
              'GET /openapi/pageFields/stockConsumeout/print-preview',
              'GET /openapi/pageFields/stockConsumetransfer/export',
              'GET /openapi/pageFields/stockConsumetransfer/extensions',
              'GET /openapi/pageFields/stockConsumetransfer/page',
              'GET /openapi/pageFields/stockConsumetransfer/print-preview',
              'GET /openapi/pageFields/stockFactoryreject/print-preview',
              'GET /openapi/pageFields/stockFinishedNote/extensions',
              'GET /openapi/pageFields/stockFrame/export',
              'GET /openapi/pageFields/stockFrame/extensions',
              'GET /openapi/pageFields/stockFrame/page',
              'GET /openapi/pageFields/stockFrame/print-preview',
              'GET /openapi/pageFields/stockIncoming/extensions',
              'GET /openapi/pageFields/stockMaterialMonthNote/extensions',
              'GET /openapi/pageFields/stockMonthNote/extensions',
              'GET /openapi/pageFields/stockOtherin/print-preview',
              'GET /openapi/pageFields/stockOtherout/print-preview',
              'GET /openapi/pageFields/stockPacking/extensions',
              'GET /openapi/pageFields/stockReportNote/extensions',
              'GET /openapi/pageFields/stockRoll/print-preview',
              'GET /openapi/pageFields/stockSafety/print-preview',
              'GET /openapi/pageFields/stockSale/print-preview',
              'GET /openapi/pageFields/stockSalereturn/print-preview',
              'GET /openapi/pageFields/stockSelfin/print-preview',
              'GET /openapi/pageFields/stockSummaryNote/extensions',
              'GET /openapi/pageFields/stockToolcount/export',
              'GET /openapi/pageFields/stockToolcount/extensions',
              'GET /openapi/pageFields/stockToolcount/page',
              'GET /openapi/pageFields/stockToolcount/print-preview',
              'GET /openapi/pageFields/stockToolin/export',
              'GET /openapi/pageFields/stockToolin/extensions',
              'GET /openapi/pageFields/stockToolin/page',
              'GET /openapi/pageFields/stockToolin/print-preview',
              'GET /openapi/pageFields/stockToolout/export',
              'GET /openapi/pageFields/stockToolout/extensions',
              'GET /openapi/pageFields/stockToolout/page',
              'GET /openapi/pageFields/stockToolout/print-preview',
              'GET /openapi/pageFields/stockTooltransfer/export',
              'GET /openapi/pageFields/stockTooltransfer/extensions',
              'GET /openapi/pageFields/stockTooltransfer/page',
              'GET /openapi/pageFields/stockTooltransfer/print-preview',
              'GET /openapi/pageFields/stockTransfer/print-preview',
              'GET /openapi/pageFields/stockTransport/extensions',
              'GET /openapi/pageFields/stockWarningNote/extensions',
              'GET /openapi/pageFields/supplyAccept/print-preview',
              'GET /openapi/pageFields/supplyAccessoryDelivery/print-preview',
              'GET /openapi/pageFields/supplyAccessoryQuality/print-preview',
              'GET /openapi/pageFields/supplyBom/print-preview',
              'GET /openapi/pageFields/supplyExtra/print-preview',
              'GET /openapi/pageFields/supplyFabricDelivery/print-preview',
              'GET /openapi/pageFields/supplyFabricQuality/print-preview',
              'GET /openapi/pageFields/supplyHold/print-preview',
              'GET /openapi/pageFields/supplyInbound/print-preview',
              'GET /openapi/pageFields/supplyIssue/print-preview',
              'GET /openapi/pageFields/supplyOutsource/print-preview',
              'GET /openapi/pageFields/supplyPayment/print-preview',
              'GET /openapi/pageFields/supplyProgress/print-preview',
              'GET /openapi/pageFields/supplyQuality/print-preview',
              'GET /openapi/pageFields/supplyRate/print-preview',
              'GET /openapi/pageFields/supplyReceipt/print-preview',
              'GET /openapi/pageFields/supplyRefund/print-preview',
              'GET /openapi/pageFields/supplyReject/print-preview',
              'GET /openapi/pageFields/supplyReturn/print-preview',
              'GET /openapi/pageFields/supplySchedule/print-preview',
              'GET /openapi/pageFields/supplySettlement/print-preview',
              'GET /openapi/pageFields/supplySubstitute/print-preview',
              'GET /openapi/pageFields/supplyTransit/print-preview',
              'GET /openapi/pageFields/workpaySheet/extensions',
              'GET /openapi/partner/account-change/page',
              'GET /openapi/partner/account-change/{id}',
              'GET /openapi/partner/account-change/{id}/history',
              'GET /openapi/performance/account/deletions',
              'GET /openapi/performance/account/exports',
              'GET /openapi/performance/account/page',
              'GET /openapi/performance/account/pending',
              'GET /openapi/performance/account/{id}',
              'GET /openapi/performance/account/{id}/history',
              'GET /openapi/performance/rule/exports',
              'GET /openapi/performance/rule/page',
              'GET /openapi/performance/rule/{id}',
              'GET /openapi/performance/rule/{id}/history',
              'GET /openapi/pieces/stock/exports',
              'GET /openapi/pieces/stock/kits',
              'GET /openapi/pieces/stock/page',
              'GET /openapi/pieces/stock/stock',
              'GET /openapi/pieces/stock/warehouses',
              'GET /openapi/pieces/stock/{id}',
              'GET /openapi/product/application/page',
              'GET /openapi/product/application/{id}',
              'GET /openapi/product/craft-bank/exports',
              'GET /openapi/product/craft-bank/page',
              'GET /openapi/product/craft-bank/{id}',
              'GET /openapi/product/craft-bank/{id}/history',
              'GET /openapi/product/craft-bank/{id}/row-fields/export',
              'GET /openapi/product/image-search/candidates',
              'GET /openapi/product/image-search/{source}/{id}/{fileId}/content',
              'GET /openapi/product/label/page',
              'GET /openapi/product/label/{id}',
              'GET /openapi/product/label/{id}/row-fields/export',
              'GET /openapi/product/pattern/exports',
              'GET /openapi/product/pattern/page',
              'GET /openapi/product/pattern/{id}',
              'GET /openapi/product/pattern/{id}/history',
              'GET /openapi/product/pattern/{id}/row-fields/export',
              'GET /openapi/product/price-ratio/charges',
              'GET /openapi/product/price-ratio/exports',
              'GET /openapi/product/price-ratio/page',
              'GET /openapi/product/price-ratio/quotes',
              'GET /openapi/product/price-ratio/{id}',
              'GET /openapi/product/size-translate/exports',
              'GET /openapi/product/size-translate/page',
              'GET /openapi/product/size-translate/translations',
              'GET /openapi/product/size-translate/{id}',
              'GET /openapi/production/schedule/capacities/history',
              'GET /openapi/project/bid/exports',
              'GET /openapi/project/bid/page',
              'GET /openapi/project/bid/{id}',
              'GET /openapi/project/bid/{id}/history',
              'GET /openapi/project/bid/{id}/row-fields/export',
              'GET /openapi/project/design/exports',
              'GET /openapi/project/design/page',
              'GET /openapi/project/design/{id}',
              'GET /openapi/project/design/{id}/history',
              'GET /openapi/project/design/{id}/row-fields/export',
              'GET /openapi/quality/criterion/exports',
              'GET /openapi/quality/criterion/page',
              'GET /openapi/quality/criterion/{id}',
              'GET /openapi/quality/criterion/{id}/history',
              'GET /openapi/quality/criterion/{id}/selection',
              'GET /openapi/quality/finished/{id}/paper',
              'GET /openapi/quality/physical/export',
              'GET /openapi/quality/physical/page',
              'GET /openapi/quality/physical/sources',
              'GET /openapi/quality/physical/{id}',
              'GET /openapi/quality/physical/{id}/history',
              'GET /openapi/quality/physical/{id}/print',
              'GET /openapi/quality/physical/{id}/row-fields/export',
              'GET /openapi/quality/workshop/export',
              'GET /openapi/quality/workshop/page',
              'GET /openapi/quality/workshop/summary',
              'GET /openapi/quality/workshop/{id}',
              'GET /openapi/quality/workshop/{id}/history',
              'GET /openapi/sales/order/{id}/delivery',
              'GET /openapi/sales/packaging/orders/{id}',
              'GET /openapi/sales/packaging/page',
              'GET /openapi/sales/packaging/tree',
              'GET /openapi/sales/packaging/{id}',
              'GET /openapi/sales/packaging/{id}/row-fields/export',
              'GET /openapi/sales/packaging/{id}/snapshots',
              'GET /openapi/sample/order/stock/page',
              'GET /openapi/stock/consume/events',
              'GET /openapi/stock/consume/exports',
              'GET /openapi/stock/consume/options/warehouseId',
              'GET /openapi/stock/consume/page',
              'GET /openapi/stock/consumecount/exports',
              'GET /openapi/stock/consumecount/import-columns',
              'GET /openapi/stock/consumecount/import-template',
              'GET /openapi/stock/consumecount/options/{field}',
              'GET /openapi/stock/consumecount/page',
              'GET /openapi/stock/consumecount/{id}',
              'GET /openapi/stock/consumecount/{id}/history',
              'GET /openapi/stock/consumecount/{id}/row-fields/export',
              'GET /openapi/stock/consumein/exports',
              'GET /openapi/stock/consumein/import-columns',
              'GET /openapi/stock/consumein/import-template',
              'GET /openapi/stock/consumein/options/{field}',
              'GET /openapi/stock/consumein/page',
              'GET /openapi/stock/consumein/{id}',
              'GET /openapi/stock/consumein/{id}/history',
              'GET /openapi/stock/consumein/{id}/row-fields/export',
              'GET /openapi/stock/consumeout/exports',
              'GET /openapi/stock/consumeout/import-columns',
              'GET /openapi/stock/consumeout/import-template',
              'GET /openapi/stock/consumeout/options/{field}',
              'GET /openapi/stock/consumeout/page',
              'GET /openapi/stock/consumeout/{id}',
              'GET /openapi/stock/consumeout/{id}/history',
              'GET /openapi/stock/consumeout/{id}/row-fields/export',
              'GET /openapi/stock/consumetransfer/exports',
              'GET /openapi/stock/consumetransfer/import-columns',
              'GET /openapi/stock/consumetransfer/import-template',
              'GET /openapi/stock/consumetransfer/options/{field}',
              'GET /openapi/stock/consumetransfer/page',
              'GET /openapi/stock/consumetransfer/{id}',
              'GET /openapi/stock/consumetransfer/{id}/history',
              'GET /openapi/stock/consumetransfer/{id}/row-fields/export',
              'GET /openapi/stock/count/collection',
              'GET /openapi/stock/count/frame-scan',
              'GET /openapi/stock/count/scan',
              'GET /openapi/stock/count/{id}/print',
              'GET /openapi/stock/count/{id}/workbook/import-template',
              'GET /openapi/stock/delivery-month/status',
              'GET /openapi/stock/finished/skc',
              'GET /openapi/stock/finished/skc/lots',
              'GET /openapi/stock/finished/snapshots',
              'GET /openapi/stock/finished/trace',
              'GET /openapi/stock/frame/exports',
              'GET /openapi/stock/frame/import-columns',
              'GET /openapi/stock/frame/import-template',
              'GET /openapi/stock/frame/lots',
              'GET /openapi/stock/frame/options/{field}',
              'GET /openapi/stock/frame/page',
              'GET /openapi/stock/frame/{id}',
              'GET /openapi/stock/frame/{id}/history',
              'GET /openapi/stock/frame/{id}/row-fields/export',
              'GET /openapi/stock/incoming/exports',
              'GET /openapi/stock/incoming/options',
              'GET /openapi/stock/incoming/page',
              'GET /openapi/stock/incoming/{id}',
              'GET /openapi/stock/movement/exports',
              'GET /openapi/stock/movement/page',
              'GET /openapi/stock/packing/page',
              'GET /openapi/stock/packing/{id}',
              'GET /openapi/stock/packing/{id}/history',
              'GET /openapi/stock/packing/{id}/labels',
              'GET /openapi/stock/packing/{id}/row-fields/export',
              'GET /openapi/stock/tool/events',
              'GET /openapi/stock/tool/exports',
              'GET /openapi/stock/tool/options/warehouseId',
              'GET /openapi/stock/tool/page',
              'GET /openapi/stock/toolcount/exports',
              'GET /openapi/stock/toolcount/import-columns',
              'GET /openapi/stock/toolcount/import-template',
              'GET /openapi/stock/toolcount/options/{field}',
              'GET /openapi/stock/toolcount/page',
              'GET /openapi/stock/toolcount/{id}',
              'GET /openapi/stock/toolcount/{id}/history',
              'GET /openapi/stock/toolcount/{id}/row-fields/export',
              'GET /openapi/stock/toolin/exports',
              'GET /openapi/stock/toolin/import-columns',
              'GET /openapi/stock/toolin/import-template',
              'GET /openapi/stock/toolin/options/{field}',
              'GET /openapi/stock/toolin/page',
              'GET /openapi/stock/toolin/{id}',
              'GET /openapi/stock/toolin/{id}/history',
              'GET /openapi/stock/toolin/{id}/row-fields/export',
              'GET /openapi/stock/toolout/exports',
              'GET /openapi/stock/toolout/import-columns',
              'GET /openapi/stock/toolout/import-template',
              'GET /openapi/stock/toolout/options/{field}',
              'GET /openapi/stock/toolout/page',
              'GET /openapi/stock/toolout/{id}',
              'GET /openapi/stock/toolout/{id}/history',
              'GET /openapi/stock/toolout/{id}/row-fields/export',
              'GET /openapi/stock/tooltransfer/exports',
              'GET /openapi/stock/tooltransfer/import-columns',
              'GET /openapi/stock/tooltransfer/import-template',
              'GET /openapi/stock/tooltransfer/options/{field}',
              'GET /openapi/stock/tooltransfer/page',
              'GET /openapi/stock/tooltransfer/{id}',
              'GET /openapi/stock/tooltransfer/{id}/history',
              'GET /openapi/stock/tooltransfer/{id}/row-fields/export',
              'GET /openapi/stock/transport/page',
              'GET /openapi/stock/transport/sources',
              'GET /openapi/stock/transport/{id}',
              'GET /openapi/stock/transport/{id}/history',
              'GET /openapi/stock/transport/{id}/row-fields/export',
              'GET /openapi/stock/transport/{id}/ticket',
              'GET /openapi/supply/AccessoryDelivery/{id}/delivery-lots',
              'GET /openapi/supply/FabricDelivery/{id}/delivery-lots',
              'GET /openapi/workpay/sheet/exports',
              'GET /openapi/workpay/sheet/page',
              'GET /openapi/workpay/sheet/{id}',
              'GET /openapi/workpay/sheet/{id}/history',
              'GET /openapi/workpay/sheet/{id}/row-fields/export',
              'POST /admin/accounting/book',
              'POST /admin/accounting/template',
              'POST /admin/accounting/voucher',
              'POST /admin/accounting/voucher/external',
              'POST /admin/accounting/voucher/generate',
              'POST /admin/accounting/voucher/{id}/row-fields/import',
              'POST /admin/attendance/record',
              'POST /admin/attendance/rule',
              'POST /admin/basic/agreement',
              'POST /admin/basic/capacity',
              'POST /admin/basic/capacity/periods',
              'POST /admin/basic/contract-party',
              'POST /admin/basic/contract-title',
              'POST /admin/basic/freight',
              'POST /admin/basic/freight/imports',
              'POST /admin/basic/freight/imports/excel',
              'POST /admin/basic/pallet',
              'POST /admin/basic/pallet/lines',
              'POST /admin/basic/pallet/{id}/row-fields/import',
              'POST /admin/basic/pay-method',
              'POST /admin/basic/purpose',
              'POST /admin/basic/trade',
              'POST /admin/business/personnel/capacities',
              'POST /admin/business/personnel/employees',
              'POST /admin/business/personnel/teams',
              'POST /admin/cooperation/buyin/reviews/financeApprove',
              'POST /admin/cooperation/buyin/reviews/financeReverse',
              'POST /admin/cooperation/process/allocations',
              'POST /admin/cooperation/processin/reviews/financeApprove',
              'POST /admin/cooperation/processin/reviews/financeReverse',
              'POST /admin/cost/share',
              'POST /admin/cost/share/{id}/row-fields/import',
              'POST /admin/cutting/plan',
              'POST /admin/dispatch/jobs',
              'POST /admin/finance/month-cost/approvals',
              'POST /admin/finance/month-cost/closures',
              'POST /admin/finance/month-cost/forced-reversals',
              'POST /admin/finance/month-cost/locks',
              'POST /admin/finance/month-cost/reversals',
              'POST /admin/finance/month-cost/revocations',
              'POST /admin/finance/month-cost/unlocks',
              'POST /admin/finance/payablestatement/imageFileId1/uploads',
              'POST /admin/finance/payablestatement/imageFileId2/uploads',
              'POST /admin/finance/payablestatement/reviews/group',
              'POST /admin/finance/prepayment/imageFileId1/uploads',
              'POST /admin/finance/prepayment/imageFileId2/uploads',
              'POST /admin/finance/prepayment/reviews/factoryBatch',
              'POST /admin/finance/receipt/imageFileId1/uploads',
              'POST /admin/finance/receipt/imageFileId2/uploads',
              'POST /admin/finance/receivableexpense',
              'POST /admin/finance/receivableexpense/imageFileId1/uploads',
              'POST /admin/finance/receivableexpense/imageFileId2/uploads',
              'POST /admin/finance/receivableexpense/imports',
              'POST /admin/finance/receivableexpense/imports/excel',
              'POST /admin/finance/receivableexpense/transitions/approve',
              'POST /admin/finance/receivableexpense/transitions/post',
              'POST /admin/finance/receivableexpense/transitions/reverse',
              'POST /admin/finance/receivableexpense/transitions/unapprove',
              'POST /admin/finance/receivableexpense/transitions/void',
              'POST /admin/finance/receivableexpense/{id}/row-fields/import',
              'POST /admin/finance/receivablestatement/reviews/group',
              'POST /admin/finance/settlement/coop/adjustSettlement',
              'POST /admin/finance/settlement/coop/cancelSettlement',
              'POST /admin/finance/settlement/coop/generateFee',
              'POST /admin/finance/settlement/coop/paySettlement',
              'POST /admin/finance/settlement/coop/reversePayment',
              'POST /admin/finance/settlement/coop/reviewSettlement',
              'POST /admin/finance/settlement/coop/unreviewSettlement',
              'POST /admin/finance/settlement/sale/cancelSettlement',
              'POST /admin/finance/settlement/sale/closeSettlement',
              'POST /admin/finance/settlement/sale/reopenSettlement',
              'POST /admin/finance/settlement/sale/reviewSettlement',
              'POST /admin/finance/settlement/sale/transferSettlement',
              'POST /admin/finance/settlement/sale/unreviewSettlement',
              'POST /admin/finance/tradefee',
              'POST /admin/material/accessory/barcodes',
              'POST /admin/material/accessory/changes',
              'POST /admin/material/development',
              'POST /admin/material/item/barcodes',
              'POST /admin/material/item/changes',
              'POST /admin/material/pricing/purchase-imports',
              'POST /admin/material/pricing/{id}/row-fields/import',
              'POST /admin/mps/order/batches',
              'POST /admin/mps/order/imports',
              'POST /admin/mps/order/imports/excel',
              'POST /admin/notice/accessory/transitions/autoIssue',
              'POST /admin/notice/accessory/transitions/countResidue',
              'POST /admin/notice/accessory/transitions/forceOut',
              'POST /admin/notice/accessory/transitions/forceReview',
              'POST /admin/notice/accessory/transitions/split',
              'POST /admin/notice/accessory/transitions/undoForce',
              'POST /admin/notice/accessory/transitions/undoSplit',
              'POST /admin/notice/fabric/transitions/autoIssue',
              'POST /admin/notice/fabric/transitions/countResidue',
              'POST /admin/notice/fabric/transitions/forceOut',
              'POST /admin/notice/fabric/transitions/forceReview',
              'POST /admin/notice/fabric/transitions/split',
              'POST /admin/notice/fabric/transitions/undoForce',
              'POST /admin/notice/fabric/transitions/undoSplit',
              'POST /admin/order/custom',
              'POST /admin/order/custom/{id}/row-fields/import',
              'POST /admin/order/production-order/finished-holds',
              'POST /admin/order/production-order/mps',
              'POST /admin/order/purchase-progress/cancelReply',
              'POST /admin/order/purchase-progress/closeLine',
              'POST /admin/order/purchase-progress/remind',
              'POST /admin/order/purchase-progress/reopenLine',
              'POST /admin/order/purchase-progress/reply',
              'POST /admin/pageFields/financeReceivableexpense/import',
              'POST /admin/pageFields/financeReceivableexpense/webhook-events',
              'POST /admin/pageFields/stockConsumecount/import',
              'POST /admin/pageFields/stockConsumecount/webhook-events',
              'POST /admin/pageFields/stockConsumein/import',
              'POST /admin/pageFields/stockConsumein/webhook-events',
              'POST /admin/pageFields/stockConsumeout/import',
              'POST /admin/pageFields/stockConsumeout/webhook-events',
              'POST /admin/pageFields/stockConsumetransfer/import',
              'POST /admin/pageFields/stockConsumetransfer/webhook-events',
              'POST /admin/pageFields/stockFrame/import',
              'POST /admin/pageFields/stockFrame/webhook-events',
              'POST /admin/pageFields/stockToolcount/import',
              'POST /admin/pageFields/stockToolcount/webhook-events',
              'POST /admin/pageFields/stockToolin/import',
              'POST /admin/pageFields/stockToolin/webhook-events',
              'POST /admin/pageFields/stockToolout/import',
              'POST /admin/pageFields/stockToolout/webhook-events',
              'POST /admin/pageFields/stockTooltransfer/import',
              'POST /admin/pageFields/stockTooltransfer/webhook-events',
              'POST /admin/partner/account-change',
              'POST /admin/performance/account',
              'POST /admin/performance/account/closures',
              'POST /admin/performance/account/generations',
              'POST /admin/performance/rule',
              'POST /admin/pieces/stock/cutIn',
              'POST /admin/pieces/stock/cutIssue',
              'POST /admin/pieces/stock/cutOut',
              'POST /admin/pieces/stock/cutReturn',
              'POST /admin/pieces/stock/cutTransfer',
              'POST /admin/pieces/stock/semiAdjust',
              'POST /admin/pieces/stock/semiCount',
              'POST /admin/pieces/stock/semiIn',
              'POST /admin/pieces/stock/semiOut',
              'POST /admin/pieces/stock/semiTransfer',
              'POST /admin/product/application',
              'POST /admin/product/application/items',
              'POST /admin/product/brand/sync-preview',
              'POST /admin/product/category/dispatch-preview',
              'POST /admin/product/category/sync-preview',
              'POST /admin/product/color-category/dispatch-preview',
              'POST /admin/product/color/dispatch-preview',
              'POST /admin/product/color/sync-preview',
              'POST /admin/product/craft-bank',
              'POST /admin/product/craft-bank/copies',
              'POST /admin/product/craft-bank/{id}/row-fields/import',
              'POST /admin/product/item/dispatch-preview',
              'POST /admin/product/item/{itemId}/tech/customer/approve',
              'POST /admin/product/item/{itemId}/tech/customer/revoke',
              'POST /admin/product/item/{itemId}/tech/paper/approve',
              'POST /admin/product/item/{itemId}/tech/paper/revoke',
              'POST /admin/product/label',
              'POST /admin/product/label/{id}/row-fields/import',
              'POST /admin/product/pattern',
              'POST /admin/product/pattern/copies',
              'POST /admin/product/pattern/{id}/row-fields/import',
              'POST /admin/product/price-ratio',
              'POST /admin/product/price-ratio/charges',
              'POST /admin/product/size-group/dispatch-preview',
              'POST /admin/product/size-translate',
              'POST /admin/product/size/dispatch-preview',
              'POST /admin/production/schedule/cross/previews',
              'POST /admin/production/schedule/cross/splits',
              'POST /admin/project/bid',
              'POST /admin/project/bid/{id}/row-fields/import',
              'POST /admin/project/design',
              'POST /admin/project/design/{id}/row-fields/import',
              'POST /admin/quality/criterion',
              'POST /admin/quality/physical',
              'POST /admin/quality/physical/{id}/row-fields/import',
              'POST /admin/quality/plan/copies',
              'POST /admin/quality/workshop',
              'POST /admin/sales/order/produce',
              'POST /admin/sales/packaging',
              'POST /admin/sales/packaging/copies',
              'POST /admin/sales/packaging/{id}/row-fields/import',
              'POST /admin/sample/order/stock/issues',
              'POST /admin/sample/order/stock/receipts',
              'POST /admin/sample/order/stock/reversals',
              'POST /admin/sample/order/transitions/cancelFactory',
              'POST /admin/sample/order/transitions/finance',
              'POST /admin/sample/order/transitions/sendFactory',
              'POST /admin/sample/order/transitions/unfinance',
              'POST /admin/sample/progress/transitions/close',
              'POST /admin/sample/progress/transitions/reopen',
              'POST /admin/sample/quote/craft-copies',
              'POST /admin/sample/quote/material-repricing',
              'POST /admin/sample/quote/transitions/finance',
              'POST /admin/sample/quote/transitions/sign',
              'POST /admin/sample/quote/transitions/unfinance',
              'POST /admin/sample/quote/transitions/unsign',
              'POST /admin/sample/review/transitions/reconsider',
              'POST /admin/sample/wage/batches',
              'POST /admin/stock/allocate/packages',
              'POST /admin/stock/allocate/shipments',
              'POST /admin/stock/allocate/transfers',
              'POST /admin/stock/consumecount',
              'POST /admin/stock/consumecount/imports',
              'POST /admin/stock/consumecount/imports/excel',
              'POST /admin/stock/consumecount/transitions/approve',
              'POST /admin/stock/consumecount/transitions/delete',
              'POST /admin/stock/consumecount/transitions/post',
              'POST /admin/stock/consumecount/transitions/reverse',
              'POST /admin/stock/consumecount/transitions/unapprove',
              'POST /admin/stock/consumecount/transitions/void',
              'POST /admin/stock/consumecount/{id}/row-fields/import',
              'POST /admin/stock/consumein',
              'POST /admin/stock/consumein/imports',
              'POST /admin/stock/consumein/imports/excel',
              'POST /admin/stock/consumein/transitions/approve',
              'POST /admin/stock/consumein/transitions/delete',
              'POST /admin/stock/consumein/transitions/post',
              'POST /admin/stock/consumein/transitions/reverse',
              'POST /admin/stock/consumein/transitions/unapprove',
              'POST /admin/stock/consumein/transitions/void',
              'POST /admin/stock/consumein/{id}/row-fields/import',
              'POST /admin/stock/consumeout',
              'POST /admin/stock/consumeout/imports',
              'POST /admin/stock/consumeout/imports/excel',
              'POST /admin/stock/consumeout/transitions/approve',
              'POST /admin/stock/consumeout/transitions/delete',
              'POST /admin/stock/consumeout/transitions/post',
              'POST /admin/stock/consumeout/transitions/reverse',
              'POST /admin/stock/consumeout/transitions/unapprove',
              'POST /admin/stock/consumeout/transitions/void',
              'POST /admin/stock/consumeout/{id}/row-fields/import',
              'POST /admin/stock/consumetransfer',
              'POST /admin/stock/consumetransfer/imports',
              'POST /admin/stock/consumetransfer/imports/excel',
              'POST /admin/stock/consumetransfer/transitions/approve',
              'POST /admin/stock/consumetransfer/transitions/delete',
              'POST /admin/stock/consumetransfer/transitions/post',
              'POST /admin/stock/consumetransfer/transitions/reverse',
              'POST /admin/stock/consumetransfer/transitions/unapprove',
              'POST /admin/stock/consumetransfer/transitions/void',
              'POST /admin/stock/consumetransfer/{id}/row-fields/import',
              'POST /admin/stock/count/transitions/submit',
              'POST /admin/stock/count/transitions/withdraw',
              'POST /admin/stock/count/{id}/workbook/imports',
              'POST /admin/stock/count/{id}/workbook/imports/excel',
              'POST /admin/stock/delivery-month/closures',
              'POST /admin/stock/delivery-month/reversals',
              'POST /admin/stock/finished/merges',
              'POST /admin/stock/frame',
              'POST /admin/stock/frame/imports',
              'POST /admin/stock/frame/imports/excel',
              'POST /admin/stock/frame/transitions/approve',
              'POST /admin/stock/frame/transitions/delete',
              'POST /admin/stock/frame/transitions/post',
              'POST /admin/stock/frame/transitions/reverse',
              'POST /admin/stock/frame/transitions/unapprove',
              'POST /admin/stock/frame/transitions/void',
              'POST /admin/stock/frame/{id}/row-fields/import',
              'POST /admin/stock/incoming',
              'POST /admin/stock/incoming/receipts',
              'POST /admin/stock/incoming/returns',
              'POST /admin/stock/incoming/settlements',
              'POST /admin/stock/incoming/shipments',
              'POST /admin/stock/material-month/batch-closures',
              'POST /admin/stock/material-month/locks',
              'POST /admin/stock/material-month/recalculations',
              'POST /admin/stock/material-month/unlocks',
              'POST /admin/stock/month/batch-closures',
              'POST /admin/stock/month/locks',
              'POST /admin/stock/month/recalculations',
              'POST /admin/stock/month/unlocks',
              'POST /admin/stock/otherin/transitions/startcode',
              'POST /admin/stock/otherin/transitions/stopcode',
              'POST /admin/stock/packing',
              'POST /admin/stock/packing/{id}/row-fields/import',
              'POST /admin/stock/roll/transitions/startcode',
              'POST /admin/stock/roll/transitions/stopcode',
              'POST /admin/stock/sale/reviews/financeReview',
              'POST /admin/stock/sale/reviews/priceReview',
              'POST /admin/stock/sale/reviews/receive',
              'POST /admin/stock/sale/reviews/undoFinanceReview',
              'POST /admin/stock/sale/reviews/undoPriceReview',
              'POST /admin/stock/sale/reviews/undoReceive',
              'POST /admin/stock/selfin/reviews/financeApprove',
              'POST /admin/stock/selfin/reviews/financeReverse',
              'POST /admin/stock/toolcount',
              'POST /admin/stock/toolcount/imports',
              'POST /admin/stock/toolcount/imports/excel',
              'POST /admin/stock/toolcount/transitions/approve',
              'POST /admin/stock/toolcount/transitions/delete',
              'POST /admin/stock/toolcount/transitions/post',
              'POST /admin/stock/toolcount/transitions/reverse',
              'POST /admin/stock/toolcount/transitions/unapprove',
              'POST /admin/stock/toolcount/transitions/void',
              'POST /admin/stock/toolcount/{id}/row-fields/import',
              'POST /admin/stock/toolin',
              'POST /admin/stock/toolin/imports',
              'POST /admin/stock/toolin/imports/excel',
              'POST /admin/stock/toolin/transitions/approve',
              'POST /admin/stock/toolin/transitions/delete',
              'POST /admin/stock/toolin/transitions/post',
              'POST /admin/stock/toolin/transitions/reverse',
              'POST /admin/stock/toolin/transitions/unapprove',
              'POST /admin/stock/toolin/transitions/void',
              'POST /admin/stock/toolin/{id}/row-fields/import',
              'POST /admin/stock/toolout',
              'POST /admin/stock/toolout/imports',
              'POST /admin/stock/toolout/imports/excel',
              'POST /admin/stock/toolout/transitions/approve',
              'POST /admin/stock/toolout/transitions/delete',
              'POST /admin/stock/toolout/transitions/post',
              'POST /admin/stock/toolout/transitions/reverse',
              'POST /admin/stock/toolout/transitions/unapprove',
              'POST /admin/stock/toolout/transitions/void',
              'POST /admin/stock/toolout/{id}/row-fields/import',
              'POST /admin/stock/tooltransfer',
              'POST /admin/stock/tooltransfer/imports',
              'POST /admin/stock/tooltransfer/imports/excel',
              'POST /admin/stock/tooltransfer/transitions/approve',
              'POST /admin/stock/tooltransfer/transitions/delete',
              'POST /admin/stock/tooltransfer/transitions/post',
              'POST /admin/stock/tooltransfer/transitions/reverse',
              'POST /admin/stock/tooltransfer/transitions/unapprove',
              'POST /admin/stock/tooltransfer/transitions/void',
              'POST /admin/stock/tooltransfer/{id}/row-fields/import',
              'POST /admin/stock/transfer/transitions/forceapprove',
              'POST /admin/stock/transport',
              'POST /admin/stock/transport/{id}/row-fields/import',
              'POST /admin/supply/AccessoryDelivery/delivery-barcodes',
              'POST /admin/supply/AccessoryDelivery/delivery-cancellations',
              'POST /admin/supply/AccessoryDelivery/delivery-signatures',
              'POST /admin/supply/AccessoryDelivery/delivery-splits',
              'POST /admin/supply/FabricDelivery/delivery-barcodes',
              'POST /admin/supply/FabricDelivery/delivery-cancellations',
              'POST /admin/supply/FabricDelivery/delivery-signatures',
              'POST /admin/supply/FabricDelivery/delivery-splits',
              'POST /admin/supply/FabricQuality/transitions/shortageCount',
              'POST /admin/supply/Inbound/transitions/financeApprove',
              'POST /admin/supply/Inbound/transitions/financeReverse',
              'POST /admin/supply/Inbound/transitions/forceApprove',
              'POST /admin/workpay/sheet',
              'POST /admin/workpay/sheet/{id}/row-fields/import',
              'POST /openapi/accounting/book',
              'POST /openapi/accounting/template',
              'POST /openapi/accounting/voucher',
              'POST /openapi/accounting/voucher/external',
              'POST /openapi/accounting/voucher/generate',
              'POST /openapi/accounting/voucher/{id}/row-fields/import',
              'POST /openapi/attendance/record',
              'POST /openapi/attendance/rule',
              'POST /openapi/basic/agreement',
              'POST /openapi/basic/capacity',
              'POST /openapi/basic/capacity/periods',
              'POST /openapi/basic/contract-party',
              'POST /openapi/basic/contract-title',
              'POST /openapi/basic/freight',
              'POST /openapi/basic/freight/imports',
              'POST /openapi/basic/freight/imports/excel',
              'POST /openapi/basic/pallet',
              'POST /openapi/basic/pallet/lines',
              'POST /openapi/basic/pallet/{id}/row-fields/import',
              'POST /openapi/basic/pay-method',
              'POST /openapi/basic/purpose',
              'POST /openapi/basic/trade',
              'POST /openapi/business/personnel/capacities',
              'POST /openapi/business/personnel/employees',
              'POST /openapi/business/personnel/teams',
              'POST /openapi/cooperation/buyin/reviews/financeApprove',
              'POST /openapi/cooperation/buyin/reviews/financeReverse',
              'POST /openapi/cooperation/process/allocations',
              'POST /openapi/cooperation/processin/reviews/financeApprove',
              'POST /openapi/cooperation/processin/reviews/financeReverse',
              'POST /openapi/cost/share',
              'POST /openapi/cost/share/{id}/row-fields/import',
              'POST /openapi/cutting/plan',
              'POST /openapi/dispatch/jobs',
              'POST /openapi/finance/month-cost/approvals',
              'POST /openapi/finance/month-cost/closures',
              'POST /openapi/finance/month-cost/forced-reversals',
              'POST /openapi/finance/month-cost/locks',
              'POST /openapi/finance/month-cost/reversals',
              'POST /openapi/finance/month-cost/revocations',
              'POST /openapi/finance/month-cost/unlocks',
              'POST /openapi/finance/payablestatement/imageFileId1/uploads',
              'POST /openapi/finance/payablestatement/imageFileId2/uploads',
              'POST /openapi/finance/payablestatement/reviews/group',
              'POST /openapi/finance/prepayment/imageFileId1/uploads',
              'POST /openapi/finance/prepayment/imageFileId2/uploads',
              'POST /openapi/finance/prepayment/reviews/factoryBatch',
              'POST /openapi/finance/receipt/imageFileId1/uploads',
              'POST /openapi/finance/receipt/imageFileId2/uploads',
              'POST /openapi/finance/receivableexpense',
              'POST /openapi/finance/receivableexpense/imageFileId1/uploads',
              'POST /openapi/finance/receivableexpense/imageFileId2/uploads',
              'POST /openapi/finance/receivableexpense/imports',
              'POST /openapi/finance/receivableexpense/imports/excel',
              'POST /openapi/finance/receivableexpense/transitions/approve',
              'POST /openapi/finance/receivableexpense/transitions/post',
              'POST /openapi/finance/receivableexpense/transitions/reverse',
              'POST /openapi/finance/receivableexpense/transitions/unapprove',
              'POST /openapi/finance/receivableexpense/transitions/void',
              'POST /openapi/finance/receivableexpense/{id}/row-fields/import',
              'POST /openapi/finance/receivablestatement/reviews/group',
              'POST /openapi/finance/settlement/coop/adjustSettlement',
              'POST /openapi/finance/settlement/coop/cancelSettlement',
              'POST /openapi/finance/settlement/coop/generateFee',
              'POST /openapi/finance/settlement/coop/paySettlement',
              'POST /openapi/finance/settlement/coop/reversePayment',
              'POST /openapi/finance/settlement/coop/reviewSettlement',
              'POST /openapi/finance/settlement/coop/unreviewSettlement',
              'POST /openapi/finance/settlement/sale/cancelSettlement',
              'POST /openapi/finance/settlement/sale/closeSettlement',
              'POST /openapi/finance/settlement/sale/reopenSettlement',
              'POST /openapi/finance/settlement/sale/reviewSettlement',
              'POST /openapi/finance/settlement/sale/transferSettlement',
              'POST /openapi/finance/settlement/sale/unreviewSettlement',
              'POST /openapi/finance/tradefee',
              'POST /openapi/material/accessory/barcodes',
              'POST /openapi/material/accessory/changes',
              'POST /openapi/material/development',
              'POST /openapi/material/item/barcodes',
              'POST /openapi/material/item/changes',
              'POST /openapi/material/pricing/purchase-imports',
              'POST /openapi/material/pricing/{id}/row-fields/import',
              'POST /openapi/mps/order/batches',
              'POST /openapi/mps/order/imports',
              'POST /openapi/mps/order/imports/excel',
              'POST /openapi/notice/accessory/transitions/autoIssue',
              'POST /openapi/notice/accessory/transitions/countResidue',
              'POST /openapi/notice/accessory/transitions/forceOut',
              'POST /openapi/notice/accessory/transitions/forceReview',
              'POST /openapi/notice/accessory/transitions/split',
              'POST /openapi/notice/accessory/transitions/undoForce',
              'POST /openapi/notice/accessory/transitions/undoSplit',
              'POST /openapi/notice/fabric/transitions/autoIssue',
              'POST /openapi/notice/fabric/transitions/countResidue',
              'POST /openapi/notice/fabric/transitions/forceOut',
              'POST /openapi/notice/fabric/transitions/forceReview',
              'POST /openapi/notice/fabric/transitions/split',
              'POST /openapi/notice/fabric/transitions/undoForce',
              'POST /openapi/notice/fabric/transitions/undoSplit',
              'POST /openapi/order/custom',
              'POST /openapi/order/custom/{id}/row-fields/import',
              'POST /openapi/order/production-order/finished-holds',
              'POST /openapi/order/production-order/mps',
              'POST /openapi/order/purchase-progress/cancelReply',
              'POST /openapi/order/purchase-progress/closeLine',
              'POST /openapi/order/purchase-progress/remind',
              'POST /openapi/order/purchase-progress/reopenLine',
              'POST /openapi/order/purchase-progress/reply',
              'POST /openapi/pageFields/financeReceivableexpense/import',
              'POST /openapi/pageFields/financeReceivableexpense/webhook-events',
              'POST /openapi/pageFields/stockConsumecount/import',
              'POST /openapi/pageFields/stockConsumecount/webhook-events',
              'POST /openapi/pageFields/stockConsumein/import',
              'POST /openapi/pageFields/stockConsumein/webhook-events',
              'POST /openapi/pageFields/stockConsumeout/import',
              'POST /openapi/pageFields/stockConsumeout/webhook-events',
              'POST /openapi/pageFields/stockConsumetransfer/import',
              'POST /openapi/pageFields/stockConsumetransfer/webhook-events',
              'POST /openapi/pageFields/stockFrame/import',
              'POST /openapi/pageFields/stockFrame/webhook-events',
              'POST /openapi/pageFields/stockToolcount/import',
              'POST /openapi/pageFields/stockToolcount/webhook-events',
              'POST /openapi/pageFields/stockToolin/import',
              'POST /openapi/pageFields/stockToolin/webhook-events',
              'POST /openapi/pageFields/stockToolout/import',
              'POST /openapi/pageFields/stockToolout/webhook-events',
              'POST /openapi/pageFields/stockTooltransfer/import',
              'POST /openapi/pageFields/stockTooltransfer/webhook-events',
              'POST /openapi/partner/account-change',
              'POST /openapi/performance/account',
              'POST /openapi/performance/account/closures',
              'POST /openapi/performance/account/generations',
              'POST /openapi/performance/rule',
              'POST /openapi/pieces/stock/cutIn',
              'POST /openapi/pieces/stock/cutIssue',
              'POST /openapi/pieces/stock/cutOut',
              'POST /openapi/pieces/stock/cutReturn',
              'POST /openapi/pieces/stock/cutTransfer',
              'POST /openapi/pieces/stock/semiAdjust',
              'POST /openapi/pieces/stock/semiCount',
              'POST /openapi/pieces/stock/semiIn',
              'POST /openapi/pieces/stock/semiOut',
              'POST /openapi/pieces/stock/semiTransfer',
              'POST /openapi/product/application',
              'POST /openapi/product/application/items',
              'POST /openapi/product/brand/sync-preview',
              'POST /openapi/product/category/dispatch-preview',
              'POST /openapi/product/category/sync-preview',
              'POST /openapi/product/color-category/dispatch-preview',
              'POST /openapi/product/color/dispatch-preview',
              'POST /openapi/product/color/sync-preview',
              'POST /openapi/product/craft-bank',
              'POST /openapi/product/craft-bank/copies',
              'POST /openapi/product/craft-bank/{id}/row-fields/import',
              'POST /openapi/product/item/dispatch-preview',
              'POST /openapi/product/item/{itemId}/tech/customer/approve',
              'POST /openapi/product/item/{itemId}/tech/customer/revoke',
              'POST /openapi/product/item/{itemId}/tech/paper/approve',
              'POST /openapi/product/item/{itemId}/tech/paper/revoke',
              'POST /openapi/product/label',
              'POST /openapi/product/label/{id}/row-fields/import',
              'POST /openapi/product/pattern',
              'POST /openapi/product/pattern/copies',
              'POST /openapi/product/pattern/{id}/row-fields/import',
              'POST /openapi/product/price-ratio',
              'POST /openapi/product/price-ratio/charges',
              'POST /openapi/product/size-group/dispatch-preview',
              'POST /openapi/product/size-translate',
              'POST /openapi/product/size/dispatch-preview',
              'POST /openapi/production/schedule/cross/previews',
              'POST /openapi/production/schedule/cross/splits',
              'POST /openapi/project/bid',
              'POST /openapi/project/bid/{id}/row-fields/import',
              'POST /openapi/project/design',
              'POST /openapi/project/design/{id}/row-fields/import',
              'POST /openapi/quality/criterion',
              'POST /openapi/quality/physical',
              'POST /openapi/quality/physical/{id}/row-fields/import',
              'POST /openapi/quality/plan/copies',
              'POST /openapi/quality/workshop',
              'POST /openapi/sales/order/produce',
              'POST /openapi/sales/packaging',
              'POST /openapi/sales/packaging/copies',
              'POST /openapi/sales/packaging/{id}/row-fields/import',
              'POST /openapi/sample/order/stock/issues',
              'POST /openapi/sample/order/stock/receipts',
              'POST /openapi/sample/order/stock/reversals',
              'POST /openapi/sample/order/transitions/cancelFactory',
              'POST /openapi/sample/order/transitions/finance',
              'POST /openapi/sample/order/transitions/sendFactory',
              'POST /openapi/sample/order/transitions/unfinance',
              'POST /openapi/sample/progress/transitions/close',
              'POST /openapi/sample/progress/transitions/reopen',
              'POST /openapi/sample/quote/craft-copies',
              'POST /openapi/sample/quote/material-repricing',
              'POST /openapi/sample/quote/transitions/finance',
              'POST /openapi/sample/quote/transitions/sign',
              'POST /openapi/sample/quote/transitions/unfinance',
              'POST /openapi/sample/quote/transitions/unsign',
              'POST /openapi/sample/review/transitions/reconsider',
              'POST /openapi/sample/wage/batches',
              'POST /openapi/stock/allocate/packages',
              'POST /openapi/stock/allocate/shipments',
              'POST /openapi/stock/allocate/transfers',
              'POST /openapi/stock/consumecount',
              'POST /openapi/stock/consumecount/imports',
              'POST /openapi/stock/consumecount/imports/excel',
              'POST /openapi/stock/consumecount/transitions/approve',
              'POST /openapi/stock/consumecount/transitions/delete',
              'POST /openapi/stock/consumecount/transitions/post',
              'POST /openapi/stock/consumecount/transitions/reverse',
              'POST /openapi/stock/consumecount/transitions/unapprove',
              'POST /openapi/stock/consumecount/transitions/void',
              'POST /openapi/stock/consumecount/{id}/row-fields/import',
              'POST /openapi/stock/consumein',
              'POST /openapi/stock/consumein/imports',
              'POST /openapi/stock/consumein/imports/excel',
              'POST /openapi/stock/consumein/transitions/approve',
              'POST /openapi/stock/consumein/transitions/delete',
              'POST /openapi/stock/consumein/transitions/post',
              'POST /openapi/stock/consumein/transitions/reverse',
              'POST /openapi/stock/consumein/transitions/unapprove',
              'POST /openapi/stock/consumein/transitions/void',
              'POST /openapi/stock/consumein/{id}/row-fields/import',
              'POST /openapi/stock/consumeout',
              'POST /openapi/stock/consumeout/imports',
              'POST /openapi/stock/consumeout/imports/excel',
              'POST /openapi/stock/consumeout/transitions/approve',
              'POST /openapi/stock/consumeout/transitions/delete',
              'POST /openapi/stock/consumeout/transitions/post',
              'POST /openapi/stock/consumeout/transitions/reverse',
              'POST /openapi/stock/consumeout/transitions/unapprove',
              'POST /openapi/stock/consumeout/transitions/void',
              'POST /openapi/stock/consumeout/{id}/row-fields/import',
              'POST /openapi/stock/consumetransfer',
              'POST /openapi/stock/consumetransfer/imports',
              'POST /openapi/stock/consumetransfer/imports/excel',
              'POST /openapi/stock/consumetransfer/transitions/approve',
              'POST /openapi/stock/consumetransfer/transitions/delete',
              'POST /openapi/stock/consumetransfer/transitions/post',
              'POST /openapi/stock/consumetransfer/transitions/reverse',
              'POST /openapi/stock/consumetransfer/transitions/unapprove',
              'POST /openapi/stock/consumetransfer/transitions/void',
              'POST /openapi/stock/consumetransfer/{id}/row-fields/import',
              'POST /openapi/stock/count/transitions/submit',
              'POST /openapi/stock/count/transitions/withdraw',
              'POST /openapi/stock/count/{id}/workbook/imports',
              'POST /openapi/stock/count/{id}/workbook/imports/excel',
              'POST /openapi/stock/delivery-month/closures',
              'POST /openapi/stock/delivery-month/reversals',
              'POST /openapi/stock/finished/merges',
              'POST /openapi/stock/frame',
              'POST /openapi/stock/frame/imports',
              'POST /openapi/stock/frame/imports/excel',
              'POST /openapi/stock/frame/transitions/approve',
              'POST /openapi/stock/frame/transitions/delete',
              'POST /openapi/stock/frame/transitions/post',
              'POST /openapi/stock/frame/transitions/reverse',
              'POST /openapi/stock/frame/transitions/unapprove',
              'POST /openapi/stock/frame/transitions/void',
              'POST /openapi/stock/frame/{id}/row-fields/import',
              'POST /openapi/stock/incoming',
              'POST /openapi/stock/incoming/receipts',
              'POST /openapi/stock/incoming/returns',
              'POST /openapi/stock/incoming/settlements',
              'POST /openapi/stock/incoming/shipments',
              'POST /openapi/stock/material-month/batch-closures',
              'POST /openapi/stock/material-month/locks',
              'POST /openapi/stock/material-month/recalculations',
              'POST /openapi/stock/material-month/unlocks',
              'POST /openapi/stock/month/batch-closures',
              'POST /openapi/stock/month/locks',
              'POST /openapi/stock/month/recalculations',
              'POST /openapi/stock/month/unlocks',
              'POST /openapi/stock/otherin/transitions/startcode',
              'POST /openapi/stock/otherin/transitions/stopcode',
              'POST /openapi/stock/packing',
              'POST /openapi/stock/packing/{id}/row-fields/import',
              'POST /openapi/stock/roll/transitions/startcode',
              'POST /openapi/stock/roll/transitions/stopcode',
              'POST /openapi/stock/sale/reviews/financeReview',
              'POST /openapi/stock/sale/reviews/priceReview',
              'POST /openapi/stock/sale/reviews/receive',
              'POST /openapi/stock/sale/reviews/undoFinanceReview',
              'POST /openapi/stock/sale/reviews/undoPriceReview',
              'POST /openapi/stock/sale/reviews/undoReceive',
              'POST /openapi/stock/selfin/reviews/financeApprove',
              'POST /openapi/stock/selfin/reviews/financeReverse',
              'POST /openapi/stock/toolcount',
              'POST /openapi/stock/toolcount/imports',
              'POST /openapi/stock/toolcount/imports/excel',
              'POST /openapi/stock/toolcount/transitions/approve',
              'POST /openapi/stock/toolcount/transitions/delete',
              'POST /openapi/stock/toolcount/transitions/post',
              'POST /openapi/stock/toolcount/transitions/reverse',
              'POST /openapi/stock/toolcount/transitions/unapprove',
              'POST /openapi/stock/toolcount/transitions/void',
              'POST /openapi/stock/toolcount/{id}/row-fields/import',
              'POST /openapi/stock/toolin',
              'POST /openapi/stock/toolin/imports',
              'POST /openapi/stock/toolin/imports/excel',
              'POST /openapi/stock/toolin/transitions/approve',
              'POST /openapi/stock/toolin/transitions/delete',
              'POST /openapi/stock/toolin/transitions/post',
              'POST /openapi/stock/toolin/transitions/reverse',
              'POST /openapi/stock/toolin/transitions/unapprove',
              'POST /openapi/stock/toolin/transitions/void',
              'POST /openapi/stock/toolin/{id}/row-fields/import',
              'POST /openapi/stock/toolout',
              'POST /openapi/stock/toolout/imports',
              'POST /openapi/stock/toolout/imports/excel',
              'POST /openapi/stock/toolout/transitions/approve',
              'POST /openapi/stock/toolout/transitions/delete',
              'POST /openapi/stock/toolout/transitions/post',
              'POST /openapi/stock/toolout/transitions/reverse',
              'POST /openapi/stock/toolout/transitions/unapprove',
              'POST /openapi/stock/toolout/transitions/void',
              'POST /openapi/stock/toolout/{id}/row-fields/import',
              'POST /openapi/stock/tooltransfer',
              'POST /openapi/stock/tooltransfer/imports',
              'POST /openapi/stock/tooltransfer/imports/excel',
              'POST /openapi/stock/tooltransfer/transitions/approve',
              'POST /openapi/stock/tooltransfer/transitions/delete',
              'POST /openapi/stock/tooltransfer/transitions/post',
              'POST /openapi/stock/tooltransfer/transitions/reverse',
              'POST /openapi/stock/tooltransfer/transitions/unapprove',
              'POST /openapi/stock/tooltransfer/transitions/void',
              'POST /openapi/stock/tooltransfer/{id}/row-fields/import',
              'POST /openapi/stock/transfer/transitions/forceapprove',
              'POST /openapi/stock/transport',
              'POST /openapi/stock/transport/{id}/row-fields/import',
              'POST /openapi/supply/AccessoryDelivery/delivery-barcodes',
              'POST /openapi/supply/AccessoryDelivery/delivery-cancellations',
              'POST /openapi/supply/AccessoryDelivery/delivery-signatures',
              'POST /openapi/supply/AccessoryDelivery/delivery-splits',
              'POST /openapi/supply/FabricDelivery/delivery-barcodes',
              'POST /openapi/supply/FabricDelivery/delivery-cancellations',
              'POST /openapi/supply/FabricDelivery/delivery-signatures',
              'POST /openapi/supply/FabricDelivery/delivery-splits',
              'POST /openapi/supply/FabricQuality/transitions/shortageCount',
              'POST /openapi/supply/Inbound/transitions/financeApprove',
              'POST /openapi/supply/Inbound/transitions/financeReverse',
              'POST /openapi/supply/Inbound/transitions/forceApprove',
              'POST /openapi/workpay/sheet',
              'POST /openapi/workpay/sheet/{id}/row-fields/import',
              'PUT /admin/accounting/book',
              'PUT /admin/accounting/book/disable',
              'PUT /admin/accounting/book/enable',
              'PUT /admin/accounting/subjects/parent',
              'PUT /admin/accounting/template',
              'PUT /admin/accounting/template/disable',
              'PUT /admin/accounting/template/enable',
              'PUT /admin/accounting/voucher',
              'PUT /admin/accounting/voucher/approve',
              'PUT /admin/accounting/voucher/batchApprove',
              'PUT /admin/accounting/voucher/batchUnapprove',
              'PUT /admin/accounting/voucher/retry',
              'PUT /admin/accounting/voucher/unapprove',
              'PUT /admin/accounting/voucher/upload',
              'PUT /admin/accounting/voucher/void',
              'PUT /admin/accounting/voucher/withdraw',
              'PUT /admin/attendance/record',
              'PUT /admin/attendance/record/approval',
              'PUT /admin/attendance/record/cancellation',
              'PUT /admin/attendance/record/rejection',
              'PUT /admin/attendance/record/restoration',
              'PUT /admin/attendance/record/reversal',
              'PUT /admin/attendance/rule',
              'PUT /admin/basic/agreement',
              'PUT /admin/basic/agreement/approve',
              'PUT /admin/basic/agreement/unapprove',
              'PUT /admin/basic/capacity',
              'PUT /admin/basic/contract-party',
              'PUT /admin/basic/contract-party/sharing',
              'PUT /admin/basic/contract-title',
              'PUT /admin/basic/delivery-address/default',
              'PUT /admin/basic/freight',
              'PUT /admin/basic/freight/approval',
              'PUT /admin/basic/freight/disabled',
              'PUT /admin/basic/freight/revocation',
              'PUT /admin/basic/pallet',
              'PUT /admin/basic/pay-method',
              'PUT /admin/basic/pay-method/position',
              'PUT /admin/basic/purpose',
              'PUT /admin/basic/trade',
              'PUT /admin/basic/trade/disabled',
              'PUT /admin/business/personnel/capacities',
              'PUT /admin/business/personnel/employees',
              'PUT /admin/business/personnel/teams',
              'PUT /admin/cooperation/outside/notes',
              'PUT /admin/cost/share',
              'PUT /admin/cost/share/adjustments',
              'PUT /admin/cost/share/approvals',
              'PUT /admin/cost/share/calculations',
              'PUT /admin/cost/share/cancellations',
              'PUT /admin/cost/share/postings',
              'PUT /admin/cost/share/projects',
              'PUT /admin/cost/share/reversals',
              'PUT /admin/cost/share/revocations',
              'PUT /admin/cutting/plan',
              'PUT /admin/cutting/plan/approve',
              'PUT /admin/cutting/plan/exception',
              'PUT /admin/cutting/plan/restore',
              'PUT /admin/cutting/plan/scan',
              'PUT /admin/cutting/plan/split',
              'PUT /admin/cutting/plan/unapprove',
              'PUT /admin/cutting/plan/unscan',
              'PUT /admin/cutting/plan/void',
              'PUT /admin/dispatch/jobs',
              'PUT /admin/dispatch/jobs/adjustment',
              'PUT /admin/dispatch/jobs/approval',
              'PUT /admin/dispatch/jobs/cancellation',
              'PUT /admin/dispatch/jobs/completion',
              'PUT /admin/dispatch/jobs/confirmation',
              'PUT /admin/dispatch/jobs/handover',
              'PUT /admin/dispatch/jobs/receipt',
              'PUT /admin/dispatch/jobs/repair',
              'PUT /admin/dispatch/jobs/reversal',
              'PUT /admin/dispatch/jobs/revocation',
              'PUT /admin/dispatch/jobs/rework',
              'PUT /admin/dispatch/jobs/start',
              'PUT /admin/dispatch/jobs/supplement',
              'PUT /admin/dispatch/jobs/withdrawal',
              'PUT /admin/finance/advance/closePool',
              'PUT /admin/finance/advance/financeApprove',
              'PUT /admin/finance/advance/financeRevoke',
              'PUT /admin/finance/advance/invoice',
              'PUT /admin/finance/advance/invoiceApprove',
              'PUT /admin/finance/advance/invoiceClear',
              'PUT /admin/finance/advance/invoiceRevoke',
              'PUT /admin/finance/advance/reject',
              'PUT /admin/finance/advance/reopenPool',
              'PUT /admin/finance/ledger/notes',
              'PUT /admin/finance/month-cost/notes',
              'PUT /admin/finance/month-cost/prices',
              'PUT /admin/finance/payableadjust/reviews/submit',
              'PUT /admin/finance/payableadjust/reviews/withdraw',
              'PUT /admin/finance/payableexpense/reviews/financeCheck',
              'PUT /admin/finance/payableexpense/reviews/financeUndo',
              'PUT /admin/finance/payableexpense/reviews/submit',
              'PUT /admin/finance/payableexpense/reviews/withdraw',
              'PUT /admin/finance/payablestatement/reviews/confirmLines',
              'PUT /admin/finance/payablestatement/reviews/financeCheck',
              'PUT /admin/finance/payablestatement/reviews/financeUndo',
              'PUT /admin/finance/payablestatement/reviews/invoice',
              'PUT /admin/finance/payablestatement/reviews/invoiceCheck',
              'PUT /admin/finance/payablestatement/reviews/invoiceUndo',
              'PUT /admin/finance/payablestatement/reviews/managerCheck',
              'PUT /admin/finance/payablestatement/reviews/managerUndo',
              'PUT /admin/finance/payablestatement/reviews/price',
              'PUT /admin/finance/payablestatement/reviews/resetLines',
              'PUT /admin/finance/payablestatement/reviews/submit',
              'PUT /admin/finance/payablestatement/reviews/withdraw',
              'PUT /admin/finance/payout/reviews/cashierCheck',
              'PUT /admin/finance/payout/reviews/cashierUndo',
              'PUT /admin/finance/payout/reviews/financeCheck',
              'PUT /admin/finance/payout/reviews/financeUndo',
              'PUT /admin/finance/payout/reviews/invoice',
              'PUT /admin/finance/payout/reviews/invoiceCheck',
              'PUT /admin/finance/payout/reviews/invoiceUndo',
              'PUT /admin/finance/payout/reviews/submit',
              'PUT /admin/finance/payout/reviews/withdraw',
              'PUT /admin/finance/prepayment/reviews/cashierCheck',
              'PUT /admin/finance/prepayment/reviews/cashierUndo',
              'PUT /admin/finance/prepayment/reviews/close',
              'PUT /admin/finance/prepayment/reviews/financeCheck',
              'PUT /admin/finance/prepayment/reviews/financeUndo',
              'PUT /admin/finance/prepayment/reviews/invoice',
              'PUT /admin/finance/prepayment/reviews/invoiceCheck',
              'PUT /admin/finance/prepayment/reviews/invoiceUndo',
              'PUT /admin/finance/prepayment/reviews/managerCheck',
              'PUT /admin/finance/prepayment/reviews/managerUndo',
              'PUT /admin/finance/prepayment/reviews/purchaseRequest',
              'PUT /admin/finance/prepayment/reviews/submit',
              'PUT /admin/finance/prepayment/reviews/withdraw',
              'PUT /admin/finance/receipt/financeApprove',
              'PUT /admin/finance/receipt/financeRevoke',
              'PUT /admin/finance/receipt/reject',
              'PUT /admin/finance/receivableexpense',
              'PUT /admin/finance/receivableexpense/financeApprove',
              'PUT /admin/finance/receivableexpense/financeRevoke',
              'PUT /admin/finance/receivableexpense/reject',
              'PUT /admin/finance/receivablestatement/financeApprove',
              'PUT /admin/finance/receivablestatement/financeRevoke',
              'PUT /admin/finance/receivablestatement/invoice',
              'PUT /admin/finance/receivablestatement/invoiceApprove',
              'PUT /admin/finance/receivablestatement/invoiceClear',
              'PUT /admin/finance/receivablestatement/invoiceRevoke',
              'PUT /admin/finance/receivablestatement/reject',
              'PUT /admin/finance/tradefee',
              'PUT /admin/finance/tradefee/reviews/approve',
              'PUT /admin/finance/tradefee/reviews/confirm',
              'PUT /admin/finance/tradefee/reviews/convert',
              'PUT /admin/finance/tradefee/reviews/finance',
              'PUT /admin/finance/tradefee/reviews/refresh',
              'PUT /admin/finance/tradefee/reviews/reject',
              'PUT /admin/finance/tradefee/reviews/submit',
              'PUT /admin/finance/tradefee/reviews/unapprove',
              'PUT /admin/finance/tradefee/reviews/unconfirm',
              'PUT /admin/finance/tradefee/reviews/unfinance',
              'PUT /admin/finance/tradefee/reviews/verify',
              'PUT /admin/finance/tradefee/reviews/void',
              'PUT /admin/finance/tradefee/reviews/withdraw',
              'PUT /admin/material/accessory/changes/approval',
              'PUT /admin/material/accessory/merger',
              'PUT /admin/material/category/position',
              'PUT /admin/material/conversion/position',
              'PUT /admin/material/development',
              'PUT /admin/material/development/approvals',
              'PUT /admin/material/development/closures',
              'PUT /admin/material/development/reopenings',
              'PUT /admin/material/development/revocations',
              'PUT /admin/material/item/changes/approval',
              'PUT /admin/material/item/merger',
              'PUT /admin/material/pricing/parts',
              'PUT /admin/material/pricing/refresh-colors',
              'PUT /admin/material/pricing/reviews/approve',
              'PUT /admin/material/pricing/reviews/finance',
              'PUT /admin/material/pricing/reviews/submit',
              'PUT /admin/material/pricing/reviews/sync',
              'PUT /admin/material/pricing/reviews/unapprove',
              'PUT /admin/material/pricing/reviews/unfinance',
              'PUT /admin/material/pricing/reviews/unsync',
              'PUT /admin/material/pricing/reviews/withdraw',
              'PUT /admin/mps/cost/notes',
              'PUT /admin/order/accessory-purchase/factoryFinance',
              'PUT /admin/order/accessory-purchase/prices',
              'PUT /admin/order/accessory-purchase/recheck',
              'PUT /admin/order/accessory-purchase/submit',
              'PUT /admin/order/accessory-purchase/unfactoryFinance',
              'PUT /admin/order/accessory-purchase/unrecheck',
              'PUT /admin/order/accessory-purchase/withdraw',
              'PUT /admin/order/accessory-requisition/finance',
              'PUT /admin/order/accessory-requisition/submit',
              'PUT /admin/order/accessory-requisition/unfinance',
              'PUT /admin/order/accessory-requisition/withdraw',
              'PUT /admin/order/custom',
              'PUT /admin/order/custom/approve',
              'PUT /admin/order/custom/cancel',
              'PUT /admin/order/custom/finance',
              'PUT /admin/order/custom/produce',
              'PUT /admin/order/custom/reverse',
              'PUT /admin/order/custom/submit',
              'PUT /admin/order/custom/unapprove',
              'PUT /admin/order/custom/unfinance',
              'PUT /admin/order/custom/withdraw',
              'PUT /admin/order/fabric-purchase/factoryFinance',
              'PUT /admin/order/fabric-purchase/prices',
              'PUT /admin/order/fabric-purchase/recheck',
              'PUT /admin/order/fabric-purchase/submit',
              'PUT /admin/order/fabric-purchase/unfactoryFinance',
              'PUT /admin/order/fabric-purchase/unrecheck',
              'PUT /admin/order/fabric-purchase/withdraw',
              'PUT /admin/order/fabric-requisition/finance',
              'PUT /admin/order/fabric-requisition/submit',
              'PUT /admin/order/fabric-requisition/unfinance',
              'PUT /admin/order/fabric-requisition/withdraw',
              'PUT /admin/order/production-order/bom/adjustments',
              'PUT /admin/order/production-order/bom/snapshots',
              'PUT /admin/order/production-order/finished-holds/releases',
              'PUT /admin/order/production-order/reviews/approveAccessory',
              'PUT /admin/order/production-order/reviews/approveColors',
              'PUT /admin/order/production-order/reviews/approveFabric',
              'PUT /admin/order/production-order/reviews/approveHours',
              'PUT /admin/order/production-order/reviews/approveInstructions',
              'PUT /admin/order/production-order/reviews/approvePacking',
              'PUT /admin/order/production-order/reviews/recall',
              'PUT /admin/order/production-order/reviews/release',
              'PUT /admin/order/production-order/reviews/submit',
              'PUT /admin/order/production-order/reviews/unapproveAccessory',
              'PUT /admin/order/production-order/reviews/unapproveColors',
              'PUT /admin/order/production-order/reviews/unapproveFabric',
              'PUT /admin/order/production-order/reviews/unapproveHours',
              'PUT /admin/order/production-order/reviews/unapproveInstructions',
              'PUT /admin/order/production-order/reviews/unapprovePacking',
              'PUT /admin/order/production-order/reviews/withdraw',
              'PUT /admin/order/purchase-progress/notes',
              'PUT /admin/order/task/approvals/agreements',
              'PUT /admin/order/task/approvals/copies',
              'PUT /admin/order/task/approvals/rejections',
              'PUT /admin/order/task/approvals/restarts',
              'PUT /admin/order/task/approvals/retries',
              'PUT /admin/order/task/batch/warehouses',
              'PUT /admin/order/track/notes',
              'PUT /admin/pageFields/financeReceivableexpense/values',
              'PUT /admin/pageFields/stockConsumecount/values',
              'PUT /admin/pageFields/stockConsumein/values',
              'PUT /admin/pageFields/stockConsumeout/values',
              'PUT /admin/pageFields/stockConsumetransfer/values',
              'PUT /admin/pageFields/stockFrame/values',
              'PUT /admin/pageFields/stockToolcount/values',
              'PUT /admin/pageFields/stockToolin/values',
              'PUT /admin/pageFields/stockToolout/values',
              'PUT /admin/pageFields/stockTooltransfer/values',
              'PUT /admin/partner/account-change',
              'PUT /admin/partner/account-change/approval',
              'PUT /admin/partner/account-change/revocation',
              'PUT /admin/performance/account',
              'PUT /admin/performance/account/approvals',
              'PUT /admin/performance/account/removals',
              'PUT /admin/performance/account/reopenings',
              'PUT /admin/performance/account/withdrawals',
              'PUT /admin/performance/rule',
              'PUT /admin/performance/rule/approvals',
              'PUT /admin/performance/rule/withdrawals',
              'PUT /admin/pieces/stock',
              'PUT /admin/pieces/stock/approve',
              'PUT /admin/pieces/stock/post',
              'PUT /admin/pieces/stock/reverse',
              'PUT /admin/pieces/stock/unapprove',
              'PUT /admin/pieces/stock/void',
              'PUT /admin/product/application',
              'PUT /admin/product/application/withdrawals',
              'PUT /admin/product/brand/position',
              'PUT /admin/product/craft-bank',
              'PUT /admin/product/craft-bank/approve',
              'PUT /admin/product/craft-bank/unapprove',
              'PUT /admin/product/customer-price/batch',
              'PUT /admin/product/item/approvals',
              'PUT /admin/product/item/attachments/approve',
              'PUT /admin/product/item/attachments/revoke',
              'PUT /admin/product/item/corrections',
              'PUT /admin/product/item/designs',
              'PUT /admin/product/item/formalizations',
              'PUT /admin/product/item/generated-colors',
              'PUT /admin/product/item/images/approve',
              'PUT /admin/product/item/images/revoke',
              'PUT /admin/product/item/material/approve',
              'PUT /admin/product/item/material/revoke',
              'PUT /admin/product/item/material/sample',
              'PUT /admin/product/item/parts/approve',
              'PUT /admin/product/item/parts/revoke',
              'PUT /admin/product/item/peers',
              'PUT /admin/product/item/quotation-withdrawals',
              'PUT /admin/product/item/quotations',
              'PUT /admin/product/item/revocations',
              'PUT /admin/product/item/volumes',
              'PUT /admin/product/label',
              'PUT /admin/product/label/approval',
              'PUT /admin/product/label/clearance',
              'PUT /admin/product/label/removal',
              'PUT /admin/product/label/reprint',
              'PUT /admin/product/label/revocation',
              'PUT /admin/product/label/simulation',
              'PUT /admin/product/pattern',
              'PUT /admin/product/pattern/applyBank',
              'PUT /admin/product/pattern/approve',
              'PUT /admin/product/pattern/approveIe',
              'PUT /admin/product/pattern/unapprove',
              'PUT /admin/product/pattern/unapproveIe',
              'PUT /admin/product/price-ratio',
              'PUT /admin/product/price-ratio/activation',
              'PUT /admin/product/price-ratio/suspension',
              'PUT /admin/product/price/batch',
              'PUT /admin/product/size-translate',
              'PUT /admin/production/schedule/groups/releases',
              'PUT /admin/production/schedule/groups/reversals',
              'PUT /admin/production/schedule/moves',
              'PUT /admin/production/schedule/workloads',
              'PUT /admin/project/bid',
              'PUT /admin/project/bid/approve',
              'PUT /admin/project/bid/archive',
              'PUT /admin/project/bid/award',
              'PUT /admin/project/bid/cancel',
              'PUT /admin/project/bid/confirm',
              'PUT /admin/project/bid/item',
              'PUT /admin/project/bid/reject',
              'PUT /admin/project/bid/reverse',
              'PUT /admin/project/bid/revoke',
              'PUT /admin/project/bid/submit',
              'PUT /admin/project/bid/transfer',
              'PUT /admin/project/bid/unarchive',
              'PUT /admin/project/bid/withdraw',
              'PUT /admin/project/design',
              'PUT /admin/project/design/approve',
              'PUT /admin/project/design/cancel',
              'PUT /admin/project/design/finish',
              'PUT /admin/project/design/item',
              'PUT /admin/project/design/reject',
              'PUT /admin/project/design/reverse',
              'PUT /admin/project/design/review',
              'PUT /admin/project/design/revoke',
              'PUT /admin/project/design/submit',
              'PUT /admin/project/design/transfer',
              'PUT /admin/project/design/withdraw',
              'PUT /admin/quality/criterion',
              'PUT /admin/quality/criterion/status',
              'PUT /admin/quality/physical',
              'PUT /admin/quality/physical/approve',
              'PUT /admin/quality/physical/cancelCount',
              'PUT /admin/quality/physical/close',
              'PUT /admin/quality/physical/count',
              'PUT /admin/quality/physical/generate',
              'PUT /admin/quality/physical/reject',
              'PUT /admin/quality/physical/reopen',
              'PUT /admin/quality/physical/restore',
              'PUT /admin/quality/physical/submit',
              'PUT /admin/quality/physical/unapprove',
              'PUT /admin/quality/physical/void',
              'PUT /admin/quality/physical/withdraw',
              'PUT /admin/quality/workshop',
              'PUT /admin/quality/workshop/assign',
              'PUT /admin/quality/workshop/confirm',
              'PUT /admin/quality/workshop/result',
              'PUT /admin/quality/workshop/reverse',
              'PUT /admin/quality/workshop/void',
              'PUT /admin/sales/packaging',
              'PUT /admin/sales/packaging/status',
              'PUT /admin/stock/consumecount',
              'PUT /admin/stock/consumein',
              'PUT /admin/stock/consumeout',
              'PUT /admin/stock/consumetransfer',
              'PUT /admin/stock/finished/batches',
              'PUT /admin/stock/finished/notes',
              'PUT /admin/stock/frame',
              'PUT /admin/stock/frame/bindings',
              'PUT /admin/stock/frame/releases',
              'PUT /admin/stock/incoming',
              'PUT /admin/stock/incoming/approval',
              'PUT /admin/stock/incoming/cancellation',
              'PUT /admin/stock/incoming/posting',
              'PUT /admin/stock/incoming/reversal',
              'PUT /admin/stock/incoming/withdrawal',
              'PUT /admin/stock/material-month/notes',
              'PUT /admin/stock/month/notes',
              'PUT /admin/stock/packing',
              'PUT /admin/stock/packing/actions/cancel',
              'PUT /admin/stock/packing/actions/inspect',
              'PUT /admin/stock/packing/actions/open',
              'PUT /admin/stock/packing/actions/post',
              'PUT /admin/stock/packing/actions/regroup',
              'PUT /admin/stock/packing/actions/resume',
              'PUT /admin/stock/packing/actions/reverse',
              'PUT /admin/stock/packing/actions/scan',
              'PUT /admin/stock/packing/actions/seal',
              'PUT /admin/stock/packing/actions/start',
              'PUT /admin/stock/packing/actions/stop',
              'PUT /admin/stock/packing/actions/suspend',
              'PUT /admin/stock/packing/actions/unpack',
              'PUT /admin/stock/report/notes',
              'PUT /admin/stock/summary/notes',
              'PUT /admin/stock/toolcount',
              'PUT /admin/stock/toolin',
              'PUT /admin/stock/toolout',
              'PUT /admin/stock/tooltransfer',
              'PUT /admin/stock/transport',
              'PUT /admin/stock/transport/approve',
              'PUT /admin/stock/transport/cancelConversion',
              'PUT /admin/stock/transport/convert',
              'PUT /admin/stock/transport/dispatch',
              'PUT /admin/stock/transport/finish',
              'PUT /admin/stock/transport/recall',
              'PUT /admin/stock/transport/reopen',
              'PUT /admin/stock/transport/submit',
              'PUT /admin/stock/transport/unapprove',
              'PUT /admin/stock/transport/void',
              'PUT /admin/stock/transport/withdraw',
              'PUT /admin/stock/warning/notes',
              'PUT /admin/workpay/sheet',
              'PUT /admin/workpay/sheet/adjust',
              'PUT /admin/workpay/sheet/approve',
              'PUT /admin/workpay/sheet/post',
              'PUT /admin/workpay/sheet/reverse',
              'PUT /admin/workpay/sheet/revoke',
              'PUT /admin/workpay/sheet/void',
              'PUT /openapi/accounting/book',
              'PUT /openapi/accounting/book/disable',
              'PUT /openapi/accounting/book/enable',
              'PUT /openapi/accounting/subjects/parent',
              'PUT /openapi/accounting/template',
              'PUT /openapi/accounting/template/disable',
              'PUT /openapi/accounting/template/enable',
              'PUT /openapi/accounting/voucher',
              'PUT /openapi/accounting/voucher/approve',
              'PUT /openapi/accounting/voucher/batchApprove',
              'PUT /openapi/accounting/voucher/batchUnapprove',
              'PUT /openapi/accounting/voucher/retry',
              'PUT /openapi/accounting/voucher/unapprove',
              'PUT /openapi/accounting/voucher/upload',
              'PUT /openapi/accounting/voucher/void',
              'PUT /openapi/accounting/voucher/withdraw',
              'PUT /openapi/attendance/record',
              'PUT /openapi/attendance/record/approval',
              'PUT /openapi/attendance/record/cancellation',
              'PUT /openapi/attendance/record/rejection',
              'PUT /openapi/attendance/record/restoration',
              'PUT /openapi/attendance/record/reversal',
              'PUT /openapi/attendance/rule',
              'PUT /openapi/basic/agreement',
              'PUT /openapi/basic/agreement/approve',
              'PUT /openapi/basic/agreement/unapprove',
              'PUT /openapi/basic/capacity',
              'PUT /openapi/basic/contract-party',
              'PUT /openapi/basic/contract-party/sharing',
              'PUT /openapi/basic/contract-title',
              'PUT /openapi/basic/delivery-address/default',
              'PUT /openapi/basic/freight',
              'PUT /openapi/basic/freight/approval',
              'PUT /openapi/basic/freight/disabled',
              'PUT /openapi/basic/freight/revocation',
              'PUT /openapi/basic/pallet',
              'PUT /openapi/basic/pay-method',
              'PUT /openapi/basic/pay-method/position',
              'PUT /openapi/basic/purpose',
              'PUT /openapi/basic/trade',
              'PUT /openapi/basic/trade/disabled',
              'PUT /openapi/business/personnel/capacities',
              'PUT /openapi/business/personnel/employees',
              'PUT /openapi/business/personnel/teams',
              'PUT /openapi/cooperation/outside/notes',
              'PUT /openapi/cost/share',
              'PUT /openapi/cost/share/adjustments',
              'PUT /openapi/cost/share/approvals',
              'PUT /openapi/cost/share/calculations',
              'PUT /openapi/cost/share/cancellations',
              'PUT /openapi/cost/share/postings',
              'PUT /openapi/cost/share/projects',
              'PUT /openapi/cost/share/reversals',
              'PUT /openapi/cost/share/revocations',
              'PUT /openapi/cutting/plan',
              'PUT /openapi/cutting/plan/approve',
              'PUT /openapi/cutting/plan/exception',
              'PUT /openapi/cutting/plan/restore',
              'PUT /openapi/cutting/plan/scan',
              'PUT /openapi/cutting/plan/split',
              'PUT /openapi/cutting/plan/unapprove',
              'PUT /openapi/cutting/plan/unscan',
              'PUT /openapi/cutting/plan/void',
              'PUT /openapi/dispatch/jobs',
              'PUT /openapi/dispatch/jobs/adjustment',
              'PUT /openapi/dispatch/jobs/approval',
              'PUT /openapi/dispatch/jobs/cancellation',
              'PUT /openapi/dispatch/jobs/completion',
              'PUT /openapi/dispatch/jobs/confirmation',
              'PUT /openapi/dispatch/jobs/handover',
              'PUT /openapi/dispatch/jobs/receipt',
              'PUT /openapi/dispatch/jobs/repair',
              'PUT /openapi/dispatch/jobs/reversal',
              'PUT /openapi/dispatch/jobs/revocation',
              'PUT /openapi/dispatch/jobs/rework',
              'PUT /openapi/dispatch/jobs/start',
              'PUT /openapi/dispatch/jobs/supplement',
              'PUT /openapi/dispatch/jobs/withdrawal',
              'PUT /openapi/finance/advance/closePool',
              'PUT /openapi/finance/advance/financeApprove',
              'PUT /openapi/finance/advance/financeRevoke',
              'PUT /openapi/finance/advance/invoice',
              'PUT /openapi/finance/advance/invoiceApprove',
              'PUT /openapi/finance/advance/invoiceClear',
              'PUT /openapi/finance/advance/invoiceRevoke',
              'PUT /openapi/finance/advance/reject',
              'PUT /openapi/finance/advance/reopenPool',
              'PUT /openapi/finance/ledger/notes',
              'PUT /openapi/finance/month-cost/notes',
              'PUT /openapi/finance/month-cost/prices',
              'PUT /openapi/finance/payableadjust/reviews/submit',
              'PUT /openapi/finance/payableadjust/reviews/withdraw',
              'PUT /openapi/finance/payableexpense/reviews/financeCheck',
              'PUT /openapi/finance/payableexpense/reviews/financeUndo',
              'PUT /openapi/finance/payableexpense/reviews/submit',
              'PUT /openapi/finance/payableexpense/reviews/withdraw',
              'PUT /openapi/finance/payablestatement/reviews/confirmLines',
              'PUT /openapi/finance/payablestatement/reviews/financeCheck',
              'PUT /openapi/finance/payablestatement/reviews/financeUndo',
              'PUT /openapi/finance/payablestatement/reviews/invoice',
              'PUT /openapi/finance/payablestatement/reviews/invoiceCheck',
              'PUT /openapi/finance/payablestatement/reviews/invoiceUndo',
              'PUT /openapi/finance/payablestatement/reviews/managerCheck',
              'PUT /openapi/finance/payablestatement/reviews/managerUndo',
              'PUT /openapi/finance/payablestatement/reviews/price',
              'PUT /openapi/finance/payablestatement/reviews/resetLines',
              'PUT /openapi/finance/payablestatement/reviews/submit',
              'PUT /openapi/finance/payablestatement/reviews/withdraw',
              'PUT /openapi/finance/payout/reviews/cashierCheck',
              'PUT /openapi/finance/payout/reviews/cashierUndo',
              'PUT /openapi/finance/payout/reviews/financeCheck',
              'PUT /openapi/finance/payout/reviews/financeUndo',
              'PUT /openapi/finance/payout/reviews/invoice',
              'PUT /openapi/finance/payout/reviews/invoiceCheck',
              'PUT /openapi/finance/payout/reviews/invoiceUndo',
              'PUT /openapi/finance/payout/reviews/submit',
              'PUT /openapi/finance/payout/reviews/withdraw',
              'PUT /openapi/finance/prepayment/reviews/cashierCheck',
              'PUT /openapi/finance/prepayment/reviews/cashierUndo',
              'PUT /openapi/finance/prepayment/reviews/close',
              'PUT /openapi/finance/prepayment/reviews/financeCheck',
              'PUT /openapi/finance/prepayment/reviews/financeUndo',
              'PUT /openapi/finance/prepayment/reviews/invoice',
              'PUT /openapi/finance/prepayment/reviews/invoiceCheck',
              'PUT /openapi/finance/prepayment/reviews/invoiceUndo',
              'PUT /openapi/finance/prepayment/reviews/managerCheck',
              'PUT /openapi/finance/prepayment/reviews/managerUndo',
              'PUT /openapi/finance/prepayment/reviews/purchaseRequest',
              'PUT /openapi/finance/prepayment/reviews/submit',
              'PUT /openapi/finance/prepayment/reviews/withdraw',
              'PUT /openapi/finance/receipt/financeApprove',
              'PUT /openapi/finance/receipt/financeRevoke',
              'PUT /openapi/finance/receipt/reject',
              'PUT /openapi/finance/receivableexpense',
              'PUT /openapi/finance/receivableexpense/financeApprove',
              'PUT /openapi/finance/receivableexpense/financeRevoke',
              'PUT /openapi/finance/receivableexpense/reject',
              'PUT /openapi/finance/receivablestatement/financeApprove',
              'PUT /openapi/finance/receivablestatement/financeRevoke',
              'PUT /openapi/finance/receivablestatement/invoice',
              'PUT /openapi/finance/receivablestatement/invoiceApprove',
              'PUT /openapi/finance/receivablestatement/invoiceClear',
              'PUT /openapi/finance/receivablestatement/invoiceRevoke',
              'PUT /openapi/finance/receivablestatement/reject',
              'PUT /openapi/finance/tradefee',
              'PUT /openapi/finance/tradefee/reviews/approve',
              'PUT /openapi/finance/tradefee/reviews/confirm',
              'PUT /openapi/finance/tradefee/reviews/convert',
              'PUT /openapi/finance/tradefee/reviews/finance',
              'PUT /openapi/finance/tradefee/reviews/refresh',
              'PUT /openapi/finance/tradefee/reviews/reject',
              'PUT /openapi/finance/tradefee/reviews/submit',
              'PUT /openapi/finance/tradefee/reviews/unapprove',
              'PUT /openapi/finance/tradefee/reviews/unconfirm',
              'PUT /openapi/finance/tradefee/reviews/unfinance',
              'PUT /openapi/finance/tradefee/reviews/verify',
              'PUT /openapi/finance/tradefee/reviews/void',
              'PUT /openapi/finance/tradefee/reviews/withdraw',
              'PUT /openapi/material/accessory/changes/approval',
              'PUT /openapi/material/accessory/merger',
              'PUT /openapi/material/category/position',
              'PUT /openapi/material/conversion/position',
              'PUT /openapi/material/development',
              'PUT /openapi/material/development/approvals',
              'PUT /openapi/material/development/closures',
              'PUT /openapi/material/development/reopenings',
              'PUT /openapi/material/development/revocations',
              'PUT /openapi/material/item/changes/approval',
              'PUT /openapi/material/item/merger',
              'PUT /openapi/material/pricing/parts',
              'PUT /openapi/material/pricing/refresh-colors',
              'PUT /openapi/material/pricing/reviews/approve',
              'PUT /openapi/material/pricing/reviews/finance',
              'PUT /openapi/material/pricing/reviews/submit',
              'PUT /openapi/material/pricing/reviews/sync',
              'PUT /openapi/material/pricing/reviews/unapprove',
              'PUT /openapi/material/pricing/reviews/unfinance',
              'PUT /openapi/material/pricing/reviews/unsync',
              'PUT /openapi/material/pricing/reviews/withdraw',
              'PUT /openapi/mps/cost/notes',
              'PUT /openapi/order/accessory-purchase/factoryFinance',
              'PUT /openapi/order/accessory-purchase/prices',
              'PUT /openapi/order/accessory-purchase/recheck',
              'PUT /openapi/order/accessory-purchase/submit',
              'PUT /openapi/order/accessory-purchase/unfactoryFinance',
              'PUT /openapi/order/accessory-purchase/unrecheck',
              'PUT /openapi/order/accessory-purchase/withdraw',
              'PUT /openapi/order/accessory-requisition/finance',
              'PUT /openapi/order/accessory-requisition/submit',
              'PUT /openapi/order/accessory-requisition/unfinance',
              'PUT /openapi/order/accessory-requisition/withdraw',
              'PUT /openapi/order/custom',
              'PUT /openapi/order/custom/approve',
              'PUT /openapi/order/custom/cancel',
              'PUT /openapi/order/custom/finance',
              'PUT /openapi/order/custom/produce',
              'PUT /openapi/order/custom/reverse',
              'PUT /openapi/order/custom/submit',
              'PUT /openapi/order/custom/unapprove',
              'PUT /openapi/order/custom/unfinance',
              'PUT /openapi/order/custom/withdraw',
              'PUT /openapi/order/fabric-purchase/factoryFinance',
              'PUT /openapi/order/fabric-purchase/prices',
              'PUT /openapi/order/fabric-purchase/recheck',
              'PUT /openapi/order/fabric-purchase/submit',
              'PUT /openapi/order/fabric-purchase/unfactoryFinance',
              'PUT /openapi/order/fabric-purchase/unrecheck',
              'PUT /openapi/order/fabric-purchase/withdraw',
              'PUT /openapi/order/fabric-requisition/finance',
              'PUT /openapi/order/fabric-requisition/submit',
              'PUT /openapi/order/fabric-requisition/unfinance',
              'PUT /openapi/order/fabric-requisition/withdraw',
              'PUT /openapi/order/production-order/bom/adjustments',
              'PUT /openapi/order/production-order/bom/snapshots',
              'PUT /openapi/order/production-order/finished-holds/releases',
              'PUT /openapi/order/production-order/reviews/approveAccessory',
              'PUT /openapi/order/production-order/reviews/approveColors',
              'PUT /openapi/order/production-order/reviews/approveFabric',
              'PUT /openapi/order/production-order/reviews/approveHours',
              'PUT /openapi/order/production-order/reviews/approveInstructions',
              'PUT /openapi/order/production-order/reviews/approvePacking',
              'PUT /openapi/order/production-order/reviews/recall',
              'PUT /openapi/order/production-order/reviews/release',
              'PUT /openapi/order/production-order/reviews/submit',
              'PUT /openapi/order/production-order/reviews/unapproveAccessory',
              'PUT /openapi/order/production-order/reviews/unapproveColors',
              'PUT /openapi/order/production-order/reviews/unapproveFabric',
              'PUT /openapi/order/production-order/reviews/unapproveHours',
              'PUT /openapi/order/production-order/reviews/unapproveInstructions',
              'PUT /openapi/order/production-order/reviews/unapprovePacking',
              'PUT /openapi/order/production-order/reviews/withdraw',
              'PUT /openapi/order/purchase-progress/notes',
              'PUT /openapi/order/task/approvals/agreements',
              'PUT /openapi/order/task/approvals/copies',
              'PUT /openapi/order/task/approvals/rejections',
              'PUT /openapi/order/task/approvals/restarts',
              'PUT /openapi/order/task/approvals/retries',
              'PUT /openapi/order/task/batch/warehouses',
              'PUT /openapi/order/track/notes',
              'PUT /openapi/pageFields/financeReceivableexpense/values',
              'PUT /openapi/pageFields/stockConsumecount/values',
              'PUT /openapi/pageFields/stockConsumein/values',
              'PUT /openapi/pageFields/stockConsumeout/values',
              'PUT /openapi/pageFields/stockConsumetransfer/values',
              'PUT /openapi/pageFields/stockFrame/values',
              'PUT /openapi/pageFields/stockToolcount/values',
              'PUT /openapi/pageFields/stockToolin/values',
              'PUT /openapi/pageFields/stockToolout/values',
              'PUT /openapi/pageFields/stockTooltransfer/values',
              'PUT /openapi/partner/account-change',
              'PUT /openapi/partner/account-change/approval',
              'PUT /openapi/partner/account-change/revocation',
              'PUT /openapi/performance/account',
              'PUT /openapi/performance/account/approvals',
              'PUT /openapi/performance/account/removals',
              'PUT /openapi/performance/account/reopenings',
              'PUT /openapi/performance/account/withdrawals',
              'PUT /openapi/performance/rule',
              'PUT /openapi/performance/rule/approvals',
              'PUT /openapi/performance/rule/withdrawals',
              'PUT /openapi/pieces/stock',
              'PUT /openapi/pieces/stock/approve',
              'PUT /openapi/pieces/stock/post',
              'PUT /openapi/pieces/stock/reverse',
              'PUT /openapi/pieces/stock/unapprove',
              'PUT /openapi/pieces/stock/void',
              'PUT /openapi/product/application',
              'PUT /openapi/product/application/withdrawals',
              'PUT /openapi/product/brand/position',
              'PUT /openapi/product/craft-bank',
              'PUT /openapi/product/craft-bank/approve',
              'PUT /openapi/product/craft-bank/unapprove',
              'PUT /openapi/product/customer-price/batch',
              'PUT /openapi/product/item/approvals',
              'PUT /openapi/product/item/attachments/approve',
              'PUT /openapi/product/item/attachments/revoke',
              'PUT /openapi/product/item/corrections',
              'PUT /openapi/product/item/designs',
              'PUT /openapi/product/item/formalizations',
              'PUT /openapi/product/item/generated-colors',
              'PUT /openapi/product/item/images/approve',
              'PUT /openapi/product/item/images/revoke',
              'PUT /openapi/product/item/material/approve',
              'PUT /openapi/product/item/material/revoke',
              'PUT /openapi/product/item/material/sample',
              'PUT /openapi/product/item/parts/approve',
              'PUT /openapi/product/item/parts/revoke',
              'PUT /openapi/product/item/peers',
              'PUT /openapi/product/item/quotation-withdrawals',
              'PUT /openapi/product/item/quotations',
              'PUT /openapi/product/item/revocations',
              'PUT /openapi/product/item/volumes',
              'PUT /openapi/product/label',
              'PUT /openapi/product/label/approval',
              'PUT /openapi/product/label/clearance',
              'PUT /openapi/product/label/removal',
              'PUT /openapi/product/label/reprint',
              'PUT /openapi/product/label/revocation',
              'PUT /openapi/product/label/simulation',
              'PUT /openapi/product/pattern',
              'PUT /openapi/product/pattern/applyBank',
              'PUT /openapi/product/pattern/approve',
              'PUT /openapi/product/pattern/approveIe',
              'PUT /openapi/product/pattern/unapprove',
              'PUT /openapi/product/pattern/unapproveIe',
              'PUT /openapi/product/price-ratio',
              'PUT /openapi/product/price-ratio/activation',
              'PUT /openapi/product/price-ratio/suspension',
              'PUT /openapi/product/price/batch',
              'PUT /openapi/product/size-translate',
              'PUT /openapi/production/schedule/groups/releases',
              'PUT /openapi/production/schedule/groups/reversals',
              'PUT /openapi/production/schedule/moves',
              'PUT /openapi/production/schedule/workloads',
              'PUT /openapi/project/bid',
              'PUT /openapi/project/bid/approve',
              'PUT /openapi/project/bid/archive',
              'PUT /openapi/project/bid/award',
              'PUT /openapi/project/bid/cancel',
              'PUT /openapi/project/bid/confirm',
              'PUT /openapi/project/bid/item',
              'PUT /openapi/project/bid/reject',
              'PUT /openapi/project/bid/reverse',
              'PUT /openapi/project/bid/revoke',
              'PUT /openapi/project/bid/submit',
              'PUT /openapi/project/bid/transfer',
              'PUT /openapi/project/bid/unarchive',
              'PUT /openapi/project/bid/withdraw',
              'PUT /openapi/project/design',
              'PUT /openapi/project/design/approve',
              'PUT /openapi/project/design/cancel',
              'PUT /openapi/project/design/finish',
              'PUT /openapi/project/design/item',
              'PUT /openapi/project/design/reject',
              'PUT /openapi/project/design/reverse',
              'PUT /openapi/project/design/review',
              'PUT /openapi/project/design/revoke',
              'PUT /openapi/project/design/submit',
              'PUT /openapi/project/design/transfer',
              'PUT /openapi/project/design/withdraw',
              'PUT /openapi/quality/criterion',
              'PUT /openapi/quality/criterion/status',
              'PUT /openapi/quality/physical',
              'PUT /openapi/quality/physical/approve',
              'PUT /openapi/quality/physical/cancelCount',
              'PUT /openapi/quality/physical/close',
              'PUT /openapi/quality/physical/count',
              'PUT /openapi/quality/physical/generate',
              'PUT /openapi/quality/physical/reject',
              'PUT /openapi/quality/physical/reopen',
              'PUT /openapi/quality/physical/restore',
              'PUT /openapi/quality/physical/submit',
              'PUT /openapi/quality/physical/unapprove',
              'PUT /openapi/quality/physical/void',
              'PUT /openapi/quality/physical/withdraw',
              'PUT /openapi/quality/workshop',
              'PUT /openapi/quality/workshop/assign',
              'PUT /openapi/quality/workshop/confirm',
              'PUT /openapi/quality/workshop/result',
              'PUT /openapi/quality/workshop/reverse',
              'PUT /openapi/quality/workshop/void',
              'PUT /openapi/sales/packaging',
              'PUT /openapi/sales/packaging/status',
              'PUT /openapi/stock/consumecount',
              'PUT /openapi/stock/consumein',
              'PUT /openapi/stock/consumeout',
              'PUT /openapi/stock/consumetransfer',
              'PUT /openapi/stock/finished/batches',
              'PUT /openapi/stock/finished/notes',
              'PUT /openapi/stock/frame',
              'PUT /openapi/stock/frame/bindings',
              'PUT /openapi/stock/frame/releases',
              'PUT /openapi/stock/incoming',
              'PUT /openapi/stock/incoming/approval',
              'PUT /openapi/stock/incoming/cancellation',
              'PUT /openapi/stock/incoming/posting',
              'PUT /openapi/stock/incoming/reversal',
              'PUT /openapi/stock/incoming/withdrawal',
              'PUT /openapi/stock/material-month/notes',
              'PUT /openapi/stock/month/notes',
              'PUT /openapi/stock/packing',
              'PUT /openapi/stock/packing/actions/cancel',
              'PUT /openapi/stock/packing/actions/inspect',
              'PUT /openapi/stock/packing/actions/open',
              'PUT /openapi/stock/packing/actions/post',
              'PUT /openapi/stock/packing/actions/regroup',
              'PUT /openapi/stock/packing/actions/resume',
              'PUT /openapi/stock/packing/actions/reverse',
              'PUT /openapi/stock/packing/actions/scan',
              'PUT /openapi/stock/packing/actions/seal',
              'PUT /openapi/stock/packing/actions/start',
              'PUT /openapi/stock/packing/actions/stop',
              'PUT /openapi/stock/packing/actions/suspend',
              'PUT /openapi/stock/packing/actions/unpack',
              'PUT /openapi/stock/report/notes',
              'PUT /openapi/stock/summary/notes',
              'PUT /openapi/stock/toolcount',
              'PUT /openapi/stock/toolin',
              'PUT /openapi/stock/toolout',
              'PUT /openapi/stock/tooltransfer',
              'PUT /openapi/stock/transport',
              'PUT /openapi/stock/transport/approve',
              'PUT /openapi/stock/transport/cancelConversion',
              'PUT /openapi/stock/transport/convert',
              'PUT /openapi/stock/transport/dispatch',
              'PUT /openapi/stock/transport/finish',
              'PUT /openapi/stock/transport/recall',
              'PUT /openapi/stock/transport/reopen',
              'PUT /openapi/stock/transport/submit',
              'PUT /openapi/stock/transport/unapprove',
              'PUT /openapi/stock/transport/void',
              'PUT /openapi/stock/transport/withdraw',
              'PUT /openapi/stock/warning/notes',
              'PUT /openapi/workpay/sheet',
              'PUT /openapi/workpay/sheet/adjust',
              'PUT /openapi/workpay/sheet/approve',
              'PUT /openapi/workpay/sheet/post',
              'PUT /openapi/workpay/sheet/reverse',
              'PUT /openapi/workpay/sheet/revoke',
              'PUT /openapi/workpay/sheet/void'))=0
);

SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调整上级',3,@m_supply_subject,50,'supply:subject:hierarchy','supply:subject:hierarchy',@m_supply_subject,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印科目树',3,@m_supply_subject,51,'supply:subject:print','supply:subject:print',@m_supply_subject,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_VOUCHER','记账凭证',2,@m_supply_settlement_root,200,'/business/finance/voucher/list','/business/finance/voucher/list.vue','AuditOutlined',1,1,1);
SET @m_finance_voucher = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_finance_voucher,1,'finance:voucher:query','finance:voucher:query',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_finance_voucher,2,'finance:voucher:add','finance:voucher:add',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_finance_voucher,3,'finance:voucher:update','finance:voucher:update',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_finance_voucher,4,'finance:voucher:approve','finance:voucher:approve',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@m_finance_voucher,5,'finance:voucher:unapprove','finance:voucher:unapprove',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量审核',3,@m_finance_voucher,6,'finance:voucher:batchApprove','finance:voucher:batchApprove',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量反审核',3,@m_finance_voucher,7,'finance:voucher:batchUnapprove','finance:voucher:batchUnapprove',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_finance_voucher,8,'finance:voucher:void','finance:voucher:void',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','模拟上传',3,@m_finance_voucher,9,'finance:voucher:upload','finance:voucher:upload',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','重试模拟上传',3,@m_finance_voucher,10,'finance:voucher:retry','finance:voucher:retry',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销模拟上传',3,@m_finance_voucher,11,'finance:voucher:withdraw','finance:voucher:withdraw',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成凭证',3,@m_finance_voucher,12,'finance:voucher:generate','finance:voucher:generate',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入外来凭证',3,@m_finance_voucher,13,'finance:voucher:external','finance:voucher:external',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出动态分录',3,@m_finance_voucher,14,'finance:voucher:export','finance:voucher:export',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入动态分录',3,@m_finance_voucher,15,'finance:voucher:import','finance:voucher:import',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_finance_voucher,200,'design:financeVoucher:edit','design:financeVoucher:edit',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_finance_voucher,201,'design:financeVoucher:fields','design:financeVoucher:fields',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_finance_voucher,202,'design:financeVoucher:layout','design:financeVoucher:layout',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_finance_voucher,203,'design:financeVoucher:required','design:financeVoucher:required',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_finance_voucher,204,'design:financeVoucher:buttons','design:financeVoucher:buttons',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_finance_voucher,205,'design:financeVoucher:rows','design:financeVoucher:rows',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_finance_voucher,206,'design:financeVoucher:remove','design:financeVoucher:remove',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_finance_voucher,207,'design:financeVoucher:publish','design:financeVoucher:publish',@m_finance_voucher,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_BOOK','财务账套',2,@m_supply_settlement_root,210,'/business/finance/book/list','/business/finance/book/list.vue','BookOutlined',1,1,1);
SET @m_finance_book = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_finance_book,1,'finance:book:query','finance:book:query',@m_finance_book,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_finance_book,2,'finance:book:add','finance:book:add',@m_finance_book,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_finance_book,3,'finance:book:update','finance:book:update',@m_finance_book,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启用',3,@m_finance_book,4,'finance:book:enable','finance:book:enable',@m_finance_book,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','停用',3,@m_finance_book,5,'finance:book:disable','finance:book:disable',@m_finance_book,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_finance_book,200,'design:financeBook:edit','design:financeBook:edit',@m_finance_book,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_finance_book,201,'design:financeBook:fields','design:financeBook:fields',@m_finance_book,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_finance_book,202,'design:financeBook:layout','design:financeBook:layout',@m_finance_book,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_finance_book,203,'design:financeBook:required','design:financeBook:required',@m_finance_book,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_finance_book,204,'design:financeBook:buttons','design:financeBook:buttons',@m_finance_book,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_finance_book,206,'design:financeBook:remove','design:financeBook:remove',@m_finance_book,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_finance_book,207,'design:financeBook:publish','design:financeBook:publish',@m_finance_book,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_TEMPLATE','制证模板',2,@m_supply_settlement_root,220,'/business/finance/template/list','/business/finance/template/list.vue','FileTextOutlined',1,1,1);
SET @m_finance_template = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_finance_template,1,'finance:template:query','finance:template:query',@m_finance_template,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_finance_template,2,'finance:template:add','finance:template:add',@m_finance_template,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_finance_template,3,'finance:template:update','finance:template:update',@m_finance_template,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启用',3,@m_finance_template,4,'finance:template:enable','finance:template:enable',@m_finance_template,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','停用',3,@m_finance_template,5,'finance:template:disable','finance:template:disable',@m_finance_template,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_finance_template,200,'design:financeTemplate:edit','design:financeTemplate:edit',@m_finance_template,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_finance_template,201,'design:financeTemplate:fields','design:financeTemplate:fields',@m_finance_template,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_finance_template,202,'design:financeTemplate:layout','design:financeTemplate:layout',@m_finance_template,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_finance_template,203,'design:financeTemplate:required','design:financeTemplate:required',@m_finance_template,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_finance_template,204,'design:financeTemplate:buttons','design:financeTemplate:buttons',@m_finance_template,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_finance_template,206,'design:financeTemplate:remove','design:financeTemplate:remove',@m_finance_template,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_finance_template,207,'design:financeTemplate:publish','design:financeTemplate:publish',@m_finance_template,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'ATTENDANCE_RULE','考勤规则',2,@m_basic_root,200,'/business/attendance/rule/list','/business/attendance/rule/list.vue','ClockCircleOutlined',1,1,1);
SET @m_attendance_rule = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_attendance_rule,1,'attendance:rule:query','attendance:rule:query',@m_attendance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_attendance_rule,2,'attendance:rule:add','attendance:rule:add',@m_attendance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_attendance_rule,3,'attendance:rule:update','attendance:rule:update',@m_attendance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_attendance_rule,200,'design:attendanceRule:edit','design:attendanceRule:edit',@m_attendance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_attendance_rule,201,'design:attendanceRule:fields','design:attendanceRule:fields',@m_attendance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_attendance_rule,202,'design:attendanceRule:layout','design:attendanceRule:layout',@m_attendance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_attendance_rule,203,'design:attendanceRule:required','design:attendanceRule:required',@m_attendance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_attendance_rule,204,'design:attendanceRule:buttons','design:attendanceRule:buttons',@m_attendance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_attendance_rule,206,'design:attendanceRule:remove','design:attendanceRule:remove',@m_attendance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_attendance_rule,207,'design:attendanceRule:publish','design:attendanceRule:publish',@m_attendance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'ATTENDANCE_RECORD','考勤与人事',2,@m_basic_root,210,'/business/attendance/record/list','/business/attendance/record/list.vue','ScheduleOutlined',1,1,1);
SET @m_attendance_record = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_attendance_record,1,'attendance:record:query','attendance:record:query',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_attendance_record,2,'attendance:record:add','attendance:record:add',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_attendance_record,3,'attendance:record:update','attendance:record:update',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_attendance_record,4,'attendance:record:approve','attendance:record:approve',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_attendance_record,5,'attendance:record:reverse','attendance:record:reverse',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','驳回',3,@m_attendance_record,6,'attendance:record:reject','attendance:record:reject',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_attendance_record,7,'attendance:record:cancel','attendance:record:cancel',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','恢复',3,@m_attendance_record,8,'attendance:record:restore','attendance:record:restore',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_attendance_record,200,'design:attendanceRecord:edit','design:attendanceRecord:edit',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_attendance_record,201,'design:attendanceRecord:fields','design:attendanceRecord:fields',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_attendance_record,202,'design:attendanceRecord:layout','design:attendanceRecord:layout',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_attendance_record,203,'design:attendanceRecord:required','design:attendanceRecord:required',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_attendance_record,204,'design:attendanceRecord:buttons','design:attendanceRecord:buttons',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_attendance_record,206,'design:attendanceRecord:remove','design:attendanceRecord:remove',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_attendance_record,207,'design:attendanceRecord:publish','design:attendanceRecord:publish',@m_attendance_record,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'ATTENDANCE_SUMMARY','日月考勤',2,@m_basic_root,220,'/business/attendance/summary/list','/business/attendance/summary/list.vue','CalendarOutlined',1,1,1);
SET @m_attendance_summary = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_attendance_summary,1,'attendance:summary:query','attendance:summary:query',@m_attendance_summary,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','考勤工资试算',3,@m_attendance_summary,2,'attendance:summary:salary','attendance:summary:salary',@m_attendance_summary,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PRODUCT_LABEL','条码打印单',2,@m_finished_barcode_root,200,'/business/product/label/list','/business/product/label/list.vue','PrinterOutlined',1,1,1);
SET @m_product_label = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_product_label,1,'product:label:query','product:label:query',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_product_label,2,'product:label:add','product:label:add',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_product_label,3,'product:label:update','product:label:update',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_product_label,4,'product:label:remove','product:label:remove',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_product_label,5,'product:label:approve','product:label:approve',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_product_label,6,'product:label:revoke','product:label:revoke',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','清量',3,@m_product_label,7,'product:label:clear','product:label:clear',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','模拟打印',3,@m_product_label,8,'product:label:print','product:label:print',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','模拟重打',3,@m_product_label,9,'product:label:reprint','product:label:reprint',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出明细动态列',3,@m_product_label,10,'product:label:export','product:label:export',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入明细动态列',3,@m_product_label,11,'product:label:import','product:label:import',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_product_label,200,'design:productLabel:edit','design:productLabel:edit',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_product_label,201,'design:productLabel:fields','design:productLabel:fields',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_product_label,202,'design:productLabel:layout','design:productLabel:layout',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_product_label,203,'design:productLabel:required','design:productLabel:required',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_product_label,204,'design:productLabel:buttons','design:productLabel:buttons',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_product_label,205,'design:productLabel:rows','design:productLabel:rows',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_product_label,206,'design:productLabel:remove','design:productLabel:remove',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_product_label,207,'design:productLabel:publish','design:productLabel:publish',@m_product_label,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_FRAME','辅料唯一码与装框',2,@m_material_stock_root,200,'/business/stock/frame/list','/business/stock/frame/list.vue','BarcodeOutlined',1,1,1);
SET @m_stock_frame = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_frame,1,'stock:frame:query','stock:frame:query',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_stock_frame,2,'stock:frame:add','stock:frame:add',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@m_stock_frame,3,'stock:frame:update','stock:frame:update',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_stock_frame,4,'stock:frame:delete','stock:frame:delete',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_stock_frame,5,'stock:frame:approve','stock:frame:approve',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@m_stock_frame,6,'stock:frame:unapprove','stock:frame:unapprove',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_stock_frame,7,'stock:frame:void','stock:frame:void',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@m_stock_frame,8,'stock:frame:post','stock:frame:post',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_stock_frame,9,'stock:frame:reverse','stock:frame:reverse',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','装框',3,@m_stock_frame,10,'stock:frame:pack','stock:frame:pack',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','清框',3,@m_stock_frame,11,'stock:frame:unpack','stock:frame:unpack',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@m_stock_frame,12,'stock:frame:import','stock:frame:import',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_stock_frame,13,'stock:frame:export','stock:frame:export',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量发码',3,@m_stock_frame,14,'stock:frame:generate','stock:frame:generate',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_frame,15,'stock:frame:print','stock:frame:print',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_frame,200,'design:stockFrame:edit','design:stockFrame:edit',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_frame,201,'design:stockFrame:fields','design:stockFrame:fields',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_frame,202,'design:stockFrame:layout','design:stockFrame:layout',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_frame,203,'design:stockFrame:required','design:stockFrame:required',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_frame,204,'design:stockFrame:buttons','design:stockFrame:buttons',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_stock_frame,205,'design:stockFrame:rows','design:stockFrame:rows',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_frame,206,'design:stockFrame:remove','design:stockFrame:remove',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_frame,207,'design:stockFrame:publish','design:stockFrame:publish',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@m_stock_frame,208,'design:stockFrame:webhook','design:stockFrame:webhook',@m_stock_frame,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'BASIC_CONTRACT_PARTY','合同主体',2,@m_basic_root,230,'/business/basic/contract-party/list','/business/basic/contract-party/list.vue','BankOutlined',1,1,1);
SET @m_basic_contract_party = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_basic_contract_party,1,'basic:contractParty:query','basic:contractParty:query',@m_basic_contract_party,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_basic_contract_party,2,'basic:contractParty:add','basic:contractParty:add',@m_basic_contract_party,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_basic_contract_party,3,'basic:contractParty:update','basic:contractParty:update',@m_basic_contract_party,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','共享主体',3,@m_basic_contract_party,4,'basic:contractParty:share','basic:contractParty:share',@m_basic_contract_party,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_basic_contract_party,200,'design:basicContractParty:edit','design:basicContractParty:edit',@m_basic_contract_party,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_basic_contract_party,201,'design:basicContractParty:fields','design:basicContractParty:fields',@m_basic_contract_party,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_basic_contract_party,202,'design:basicContractParty:layout','design:basicContractParty:layout',@m_basic_contract_party,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_basic_contract_party,203,'design:basicContractParty:required','design:basicContractParty:required',@m_basic_contract_party,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_basic_contract_party,204,'design:basicContractParty:buttons','design:basicContractParty:buttons',@m_basic_contract_party,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_basic_contract_party,206,'design:basicContractParty:remove','design:basicContractParty:remove',@m_basic_contract_party,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_basic_contract_party,207,'design:basicContractParty:publish','design:basicContractParty:publish',@m_basic_contract_party,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'BASIC_CONTRACT_TITLE','合同抬头',2,@m_basic_root,240,'/business/basic/contract-title/list','/business/basic/contract-title/list.vue','FileTextOutlined',1,1,1);
SET @m_basic_contract_title = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_basic_contract_title,1,'basic:contractTitle:query','basic:contractTitle:query',@m_basic_contract_title,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_basic_contract_title,2,'basic:contractTitle:add','basic:contractTitle:add',@m_basic_contract_title,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_basic_contract_title,3,'basic:contractTitle:update','basic:contractTitle:update',@m_basic_contract_title,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_basic_contract_title,200,'design:basicContractTitle:edit','design:basicContractTitle:edit',@m_basic_contract_title,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_basic_contract_title,201,'design:basicContractTitle:fields','design:basicContractTitle:fields',@m_basic_contract_title,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_basic_contract_title,202,'design:basicContractTitle:layout','design:basicContractTitle:layout',@m_basic_contract_title,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_basic_contract_title,203,'design:basicContractTitle:required','design:basicContractTitle:required',@m_basic_contract_title,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_basic_contract_title,204,'design:basicContractTitle:buttons','design:basicContractTitle:buttons',@m_basic_contract_title,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_basic_contract_title,206,'design:basicContractTitle:remove','design:basicContractTitle:remove',@m_basic_contract_title,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_basic_contract_title,207,'design:basicContractTitle:publish','design:basicContractTitle:publish',@m_basic_contract_title,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'BASIC_AGREEMENT','往来框架协议',2,@m_basic_root,250,'/business/basic/agreement/list','/business/basic/agreement/list.vue','SolutionOutlined',1,1,1);
SET @m_basic_agreement = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_basic_agreement,1,'basic:agreement:query','basic:agreement:query',@m_basic_agreement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_basic_agreement,2,'basic:agreement:add','basic:agreement:add',@m_basic_agreement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_basic_agreement,3,'basic:agreement:update','basic:agreement:update',@m_basic_agreement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','复制',3,@m_basic_agreement,4,'basic:agreement:copy','basic:agreement:copy',@m_basic_agreement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_basic_agreement,5,'basic:agreement:approve','basic:agreement:approve',@m_basic_agreement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_basic_agreement,6,'basic:agreement:unapprove','basic:agreement:unapprove',@m_basic_agreement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_basic_agreement,200,'design:basicAgreement:edit','design:basicAgreement:edit',@m_basic_agreement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_basic_agreement,201,'design:basicAgreement:fields','design:basicAgreement:fields',@m_basic_agreement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_basic_agreement,202,'design:basicAgreement:layout','design:basicAgreement:layout',@m_basic_agreement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_basic_agreement,203,'design:basicAgreement:required','design:basicAgreement:required',@m_basic_agreement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_basic_agreement,204,'design:basicAgreement:buttons','design:basicAgreement:buttons',@m_basic_agreement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_basic_agreement,206,'design:basicAgreement:remove','design:basicAgreement:remove',@m_basic_agreement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_basic_agreement,207,'design:basicAgreement:publish','design:basicAgreement:publish',@m_basic_agreement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'BASIC_CAPACITY','工厂产能计划',2,@m_basic_root,260,'/business/basic/capacity/list','/business/basic/capacity/list.vue','CalendarOutlined',1,1,1);
SET @m_basic_capacity = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_basic_capacity,1,'basic:capacity:query','basic:capacity:query',@m_basic_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_basic_capacity,2,'basic:capacity:add','basic:capacity:add',@m_basic_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_basic_capacity,3,'basic:capacity:update','basic:capacity:update',@m_basic_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成分期',3,@m_basic_capacity,4,'basic:capacity:generate','basic:capacity:generate',@m_basic_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_basic_capacity,200,'design:basicCapacity:edit','design:basicCapacity:edit',@m_basic_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_basic_capacity,201,'design:basicCapacity:fields','design:basicCapacity:fields',@m_basic_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_basic_capacity,202,'design:basicCapacity:layout','design:basicCapacity:layout',@m_basic_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_basic_capacity,203,'design:basicCapacity:required','design:basicCapacity:required',@m_basic_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_basic_capacity,204,'design:basicCapacity:buttons','design:basicCapacity:buttons',@m_basic_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_basic_capacity,206,'design:basicCapacity:remove','design:basicCapacity:remove',@m_basic_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_basic_capacity,207,'design:basicCapacity:publish','design:basicCapacity:publish',@m_basic_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'COST_SHARE','成本分摊',2,@m_supply_settlement_root,230,'/business/cost/share/list','/business/cost/share/list.vue','CalculatorOutlined',1,1,1);
SET @m_cost_share = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_cost_share,1,'cost:share:query','cost:share:query',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增待摊',3,@m_cost_share,2,'cost:share:add','cost:share:add',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改备注及扩展',3,@m_cost_share,3,'cost:share:update','cost:share:update',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','追加项目',3,@m_cost_share,4,'cost:share:append','cost:share:append',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','重算',3,@m_cost_share,5,'cost:share:recalculate','cost:share:recalculate',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','费用调账',3,@m_cost_share,6,'cost:share:adjust','cost:share:adjust',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_cost_share,7,'cost:share:approve','cost:share:approve',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_cost_share,8,'cost:share:revoke','cost:share:revoke',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结转',3,@m_cost_share,9,'cost:share:post','cost:share:post',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_cost_share,10,'cost:share:reverse','cost:share:reverse',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_cost_share,11,'cost:share:cancel','cost:share:cancel',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','引用制证',3,@m_cost_share,12,'cost:share:voucher','cost:share:voucher',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出项目动态列',3,@m_cost_share,13,'cost:share:export','cost:share:export',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入项目动态列',3,@m_cost_share,14,'cost:share:import','cost:share:import',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_cost_share,200,'design:costShare:edit','design:costShare:edit',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_cost_share,201,'design:costShare:fields','design:costShare:fields',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_cost_share,202,'design:costShare:layout','design:costShare:layout',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_cost_share,203,'design:costShare:required','design:costShare:required',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_cost_share,204,'design:costShare:buttons','design:costShare:buttons',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_cost_share,205,'design:costShare:rows','design:costShare:rows',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_cost_share,206,'design:costShare:remove','design:costShare:remove',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_cost_share,207,'design:costShare:publish','design:costShare:publish',@m_cost_share,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按条件建盘',3,@m_stock_count,50,'stock:count:collect','stock:count:collect',@m_stock_count,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','扫码盘点',3,@m_stock_count,51,'stock:count:scan','stock:count:scan',@m_stock_count,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','整框盘点',3,@m_stock_count,52,'stock:count:scanFrame','stock:count:scanFrame',@m_stock_count,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交盘点',3,@m_stock_count,53,'stock:count:submit','stock:count:submit',@m_stock_count,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回盘点',3,@m_stock_count,54,'stock:count:withdraw','stock:count:withdraw',@m_stock_count,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印盘点表',3,@m_stock_count,55,'stock:count:print','stock:count:print',@m_stock_count,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','回写实盘工作簿',3,@m_stock_count,56,'stock:count:workbook','stock:count:workbook',@m_stock_count,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','面料盘点',3,@m_stock_count,57,'stock:count:fabric','stock:count:fabric',@m_stock_count,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','辅料盘点',3,@m_stock_count,58,'stock:count:accessory','stock:count:accessory',@m_stock_count,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','成品盘点',3,@m_stock_count,59,'stock:count:finished','stock:count:finished',@m_stock_count,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'ORDER_CUSTOM','定制单与生产通知',2,@m_order_production_root,200,'/business/order/custom/list','/business/order/custom/list.vue','FileDoneOutlined',1,1,1);
SET @m_order_custom = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_order_custom,1,'order:custom:query','order:custom:query',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_order_custom,2,'order:custom:add','order:custom:add',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_order_custom,3,'order:custom:update','order:custom:update',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_order_custom,4,'order:custom:submit','order:custom:submit',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_order_custom,5,'order:custom:withdraw','order:custom:withdraw',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_order_custom,6,'order:custom:approve','order:custom:approve',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_order_custom,7,'order:custom:unapprove','order:custom:unapprove',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财审',3,@m_order_custom,8,'order:custom:finance','order:custom:finance',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_order_custom,9,'order:custom:unfinance','order:custom:unfinance',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','确认转生产',3,@m_order_custom,10,'order:custom:produce','order:custom:produce',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销转生产',3,@m_order_custom,11,'order:custom:reverse','order:custom:reverse',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_order_custom,12,'order:custom:cancel','order:custom:cancel',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','引入销售明细',3,@m_order_custom,13,'order:custom:importSales','order:custom:importSales',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入明细动态字段',3,@m_order_custom,14,'order:custom:import','order:custom:import',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_order_custom,15,'order:custom:export','order:custom:export',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_order_custom,200,'design:orderCustom:edit','design:orderCustom:edit',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_order_custom,201,'design:orderCustom:fields','design:orderCustom:fields',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_order_custom,202,'design:orderCustom:layout','design:orderCustom:layout',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_order_custom,203,'design:orderCustom:required','design:orderCustom:required',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_order_custom,204,'design:orderCustom:buttons','design:orderCustom:buttons',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_order_custom,205,'design:orderCustom:rows','design:orderCustom:rows',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_order_custom,206,'design:orderCustom:remove','design:orderCustom:remove',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_order_custom,207,'design:orderCustom:publish','design:orderCustom:publish',@m_order_custom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'BASIC_FREIGHT','分段运价',2,@m_basic_root,270,'/business/basic/freight/list','/business/basic/freight/list.vue','CarOutlined',1,1,1);
SET @m_basic_freight = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_basic_freight,1,'basic:freight:query','basic:freight:query',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_basic_freight,2,'basic:freight:add','basic:freight:add',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_basic_freight,3,'basic:freight:update','basic:freight:update',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_basic_freight,4,'basic:freight:delete','basic:freight:delete',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启停',3,@m_basic_freight,5,'basic:freight:disabled','basic:freight:disabled',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_basic_freight,6,'basic:freight:export','basic:freight:export',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@m_basic_freight,7,'basic:freight:import','basic:freight:import',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_basic_freight,8,'basic:freight:approve','basic:freight:approve',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_basic_freight,9,'basic:freight:revoke','basic:freight:revoke',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','匹配运价',3,@m_basic_freight,10,'basic:freight:match','basic:freight:match',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看历史运价',3,@m_basic_freight,11,'basic:freight:history','basic:freight:history',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调价',3,@m_basic_freight,12,'basic:freight:adjust','basic:freight:adjust',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_basic_freight,200,'design:basicFreight:edit','design:basicFreight:edit',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_basic_freight,201,'design:basicFreight:fields','design:basicFreight:fields',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_basic_freight,202,'design:basicFreight:layout','design:basicFreight:layout',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_basic_freight,203,'design:basicFreight:required','design:basicFreight:required',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_basic_freight,204,'design:basicFreight:buttons','design:basicFreight:buttons',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_basic_freight,206,'design:basicFreight:remove','design:basicFreight:remove',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_basic_freight,207,'design:basicFreight:publish','design:basicFreight:publish',@m_basic_freight,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'BASIC_TRADE','港口与进出口费用',2,@m_basic_root,280,'/business/basic/trade/list','/business/basic/trade/list.vue','GlobalOutlined',1,1,1);
SET @m_basic_trade = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_basic_trade,1,'basic:trade:query','basic:trade:query',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_basic_trade,2,'basic:trade:add','basic:trade:add',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_basic_trade,3,'basic:trade:update','basic:trade:update',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_basic_trade,4,'basic:trade:delete','basic:trade:delete',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启停',3,@m_basic_trade,5,'basic:trade:disabled','basic:trade:disabled',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_basic_trade,6,'basic:trade:export','basic:trade:export',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调价',3,@m_basic_trade,7,'basic:trade:adjust','basic:trade:adjust',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_basic_trade,200,'design:basicTrade:edit','design:basicTrade:edit',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_basic_trade,201,'design:basicTrade:fields','design:basicTrade:fields',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_basic_trade,202,'design:basicTrade:layout','design:basicTrade:layout',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_basic_trade,203,'design:basicTrade:required','design:basicTrade:required',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_basic_trade,204,'design:basicTrade:buttons','design:basicTrade:buttons',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_basic_trade,206,'design:basicTrade:remove','design:basicTrade:remove',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_basic_trade,207,'design:basicTrade:publish','design:basicTrade:publish',@m_basic_trade,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','设置默认地址',3,@m_basic_delivery_address,50,'basic:deliveryaddress:default','basic:deliveryaddress:default',@m_basic_delivery_address,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_basic_delivery_address,51,'basic:deliveryaddress:print','basic:deliveryaddress:print',@m_basic_delivery_address,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'CUTTING_PLAN','裁剪计划与工票',2,@m_supply_bom_root,200,'/business/cutting/plan/list','/business/cutting/plan/list.vue','ScissorOutlined',1,1,1);
SET @m_cutting_plan = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_cutting_plan,1,'cutting:plan:query','cutting:plan:query',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转裁剪计划',3,@m_cutting_plan,2,'cutting:plan:add','cutting:plan:add',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_cutting_plan,3,'cutting:plan:update','cutting:plan:update',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核并扎包',3,@m_cutting_plan,4,'cutting:plan:approve','cutting:plan:approve',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_cutting_plan,5,'cutting:plan:unapprove','cutting:plan:unapprove',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_cutting_plan,6,'cutting:plan:void','cutting:plan:void',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','拆扎',3,@m_cutting_plan,7,'cutting:plan:split','cutting:plan:split',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','工票扫码',3,@m_cutting_plan,8,'cutting:plan:scan','cutting:plan:scan',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销扫码',3,@m_cutting_plan,9,'cutting:plan:unscan','cutting:plan:unscan',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','登记异常卡',3,@m_cutting_plan,10,'cutting:plan:exception','cutting:plan:exception',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','恢复异常卡',3,@m_cutting_plan,11,'cutting:plan:restore','cutting:plan:restore',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_cutting_plan,200,'design:cuttingPlan:edit','design:cuttingPlan:edit',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_cutting_plan,201,'design:cuttingPlan:fields','design:cuttingPlan:fields',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_cutting_plan,202,'design:cuttingPlan:layout','design:cuttingPlan:layout',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_cutting_plan,203,'design:cuttingPlan:required','design:cuttingPlan:required',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_cutting_plan,204,'design:cuttingPlan:buttons','design:cuttingPlan:buttons',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_cutting_plan,206,'design:cuttingPlan:remove','design:cuttingPlan:remove',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_cutting_plan,207,'design:cuttingPlan:publish','design:cuttingPlan:publish',@m_cutting_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成送货条码',3,@m_supply_fabric_delivery,50,'supply:fabricdelivery:barcode','supply:fabricdelivery:barcode',@m_supply_fabric_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','拆码拆批',3,@m_supply_fabric_delivery,51,'supply:fabricdelivery:split','supply:fabricdelivery:split',@m_supply_fabric_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','签收送货',3,@m_supply_fabric_delivery,52,'supply:fabricdelivery:sign','supply:fabricdelivery:sign',@m_supply_fabric_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销签收',3,@m_supply_fabric_delivery,53,'supply:fabricdelivery:unsign','supply:fabricdelivery:unsign',@m_supply_fabric_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','代工直送发料',3,@m_supply_fabric_delivery,54,'supply:fabricdelivery:dispatch','supply:fabricdelivery:dispatch',@m_supply_fabric_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','超数送货审批',3,@m_supply_fabric_delivery,55,'supply:fabricdelivery:overage','supply:fabricdelivery:overage',@m_supply_fabric_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','采购分配',3,@m_supply_fabric_delivery,56,'supply:fabricdelivery:allocate','supply:fabricdelivery:allocate',@m_supply_fabric_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_fabric_delivery,57,'supply:fabricdelivery:print','supply:fabricdelivery:print',@m_supply_fabric_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成送货条码',3,@m_supply_accessory_delivery,50,'supply:accessorydelivery:barcode','supply:accessorydelivery:barcode',@m_supply_accessory_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','拆码拆批',3,@m_supply_accessory_delivery,51,'supply:accessorydelivery:split','supply:accessorydelivery:split',@m_supply_accessory_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','签收送货',3,@m_supply_accessory_delivery,52,'supply:accessorydelivery:sign','supply:accessorydelivery:sign',@m_supply_accessory_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销签收',3,@m_supply_accessory_delivery,53,'supply:accessorydelivery:unsign','supply:accessorydelivery:unsign',@m_supply_accessory_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','代工直送发料',3,@m_supply_accessory_delivery,54,'supply:accessorydelivery:dispatch','supply:accessorydelivery:dispatch',@m_supply_accessory_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','超数送货审批',3,@m_supply_accessory_delivery,55,'supply:accessorydelivery:overage','supply:accessorydelivery:overage',@m_supply_accessory_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','采购分配',3,@m_supply_accessory_delivery,56,'supply:accessorydelivery:allocate','supply:accessorydelivery:allocate',@m_supply_accessory_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_accessory_delivery,57,'supply:accessorydelivery:print','supply:accessorydelivery:print',@m_supply_accessory_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'DISPATCH_JOB','工序派工',2,@m_supply_bom_root,210,'/business/dispatch/list','/business/dispatch/list.vue','ScheduleOutlined',1,1,1);
SET @m_dispatch_job = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_dispatch_job,1,'dispatch:job:query','dispatch:job:query',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_dispatch_job,2,'dispatch:job:add','dispatch:job:add',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_dispatch_job,3,'dispatch:job:update','dispatch:job:update',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','派工审核',3,@m_dispatch_job,4,'dispatch:job:approve','dispatch:job:approve',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销审核',3,@m_dispatch_job,5,'dispatch:job:revoke','dispatch:job:revoke',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','主管确认',3,@m_dispatch_job,6,'dispatch:job:confirm','dispatch:job:confirm',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销主管确认',3,@m_dispatch_job,7,'dispatch:job:unconfirm','dispatch:job:unconfirm',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','扫码上线',3,@m_dispatch_job,8,'dispatch:job:online','dispatch:job:online',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','扫码下线',3,@m_dispatch_job,9,'dispatch:job:offline','dispatch:job:offline',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','补录上下线',3,@m_dispatch_job,10,'dispatch:job:supplement','dispatch:job:supplement',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','数量调整',3,@m_dispatch_job,11,'dispatch:job:adjust','dispatch:job:adjust',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','交接送出',3,@m_dispatch_job,12,'dispatch:job:handover','dispatch:job:handover',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','待收签收',3,@m_dispatch_job,13,'dispatch:job:receive','dispatch:job:receive',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发起返工',3,@m_dispatch_job,14,'dispatch:job:rework','dispatch:job:rework',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','完成返工',3,@m_dispatch_job,15,'dispatch:job:repair','dispatch:job:repair',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_dispatch_job,16,'dispatch:job:reverse','dispatch:job:reverse',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','取消派工',3,@m_dispatch_job,17,'dispatch:job:cancel','dispatch:job:cancel',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_dispatch_job,200,'design:dispatchJob:edit','design:dispatchJob:edit',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_dispatch_job,201,'design:dispatchJob:fields','design:dispatchJob:fields',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_dispatch_job,202,'design:dispatchJob:layout','design:dispatchJob:layout',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_dispatch_job,203,'design:dispatchJob:required','design:dispatchJob:required',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_dispatch_job,204,'design:dispatchJob:buttons','design:dispatchJob:buttons',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_dispatch_job,206,'design:dispatchJob:remove','design:dispatchJob:remove',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_dispatch_job,207,'design:dispatchJob:publish','design:dispatchJob:publish',@m_dispatch_job,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','SKC 看板',3,@m_stock_finished,50,'stock:finished:skc','stock:finished:skc',@m_stock_finished,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','占用及变更追溯',3,@m_stock_finished,51,'stock:finished:trace','stock:finished:trace',@m_stock_finished,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量改批',3,@m_stock_finished,52,'stock:finished:rebatch','stock:finished:rebatch',@m_stock_finished,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成合并调整单',3,@m_stock_finished,53,'stock:finished:merge','stock:finished:merge',@m_stock_finished,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增扩展备注',3,@m_stock_finished,54,'stock:finished:noteAdd','stock:finished:noteAdd',@m_stock_finished,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改扩展备注',3,@m_stock_finished,55,'stock:finished:noteUpdate','stock:finished:noteUpdate',@m_stock_finished,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_finished,200,'design:stockFinishedNote:edit','design:stockFinishedNote:edit',@m_stock_finished,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_finished,201,'design:stockFinishedNote:fields','design:stockFinishedNote:fields',@m_stock_finished,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_finished,202,'design:stockFinishedNote:layout','design:stockFinishedNote:layout',@m_stock_finished,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_finished,203,'design:stockFinishedNote:required','design:stockFinishedNote:required',@m_stock_finished,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_finished,204,'design:stockFinishedNote:buttons','design:stockFinishedNote:buttons',@m_stock_finished,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_finished,206,'design:stockFinishedNote:remove','design:stockFinishedNote:remove',@m_stock_finished,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_finished,207,'design:stockFinishedNote:publish','design:stockFinishedNote:publish',@m_stock_finished,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','登记回复超时',3,@m_purchase_progress,50,'order:purchaseprogress:reply','order:purchaseprogress:reply',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销超时登记',3,@m_purchase_progress,51,'order:purchaseprogress:cancelReply','order:purchaseprogress:cancelReply',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','站内催复',3,@m_purchase_progress,52,'order:purchaseprogress:remind','order:purchaseprogress:remind',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','采购行结案',3,@m_purchase_progress,53,'order:purchaseprogress:closeLine','order:purchaseprogress:closeLine',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','采购行反结案',3,@m_purchase_progress,54,'order:purchaseprogress:reopenLine','order:purchaseprogress:reopenLine',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增扩展备注',3,@m_purchase_progress,55,'order:purchaseprogress:noteAdd','order:purchaseprogress:noteAdd',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改扩展备注',3,@m_purchase_progress,56,'order:purchaseprogress:noteUpdate','order:purchaseprogress:noteUpdate',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_purchase_progress,200,'design:purchaseProgressNote:edit','design:purchaseProgressNote:edit',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_purchase_progress,201,'design:purchaseProgressNote:fields','design:purchaseProgressNote:fields',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_purchase_progress,202,'design:purchaseProgressNote:layout','design:purchaseProgressNote:layout',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_purchase_progress,203,'design:purchaseProgressNote:required','design:purchaseProgressNote:required',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_purchase_progress,204,'design:purchaseProgressNote:buttons','design:purchaseProgressNote:buttons',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_purchase_progress,206,'design:purchaseProgressNote:remove','design:purchaseProgressNote:remove',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_purchase_progress,207,'design:purchaseProgressNote:publish','design:purchaseProgressNote:publish',@m_purchase_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','制单并生成生产订单',3,@m_mps_order,50,'mps:order:reverseOrder','mps:order:reverseOrder',@m_mps_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','接收订单用料刷新',3,@m_mps_order,51,'mps:order:refreshBom','mps:order:refreshBom',@m_mps_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_mps_order,52,'mps:order:print','mps:order:print',@m_mps_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','用料审核',3,@m_product_item,50,'product:item:materialApprove','product:item:materialApprove',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','用料撤审',3,@m_product_item,51,'product:item:materialRevoke','product:item:materialRevoke',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','套装组成审核',3,@m_product_item,52,'product:item:partsApprove','product:item:partsApprove',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','套装组成撤审',3,@m_product_item,53,'product:item:partsRevoke','product:item:partsRevoke',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','款图审核',3,@m_product_item,54,'product:item:imagesApprove','product:item:imagesApprove',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','款图撤审',3,@m_product_item,55,'product:item:imagesRevoke','product:item:imagesRevoke',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','技术附件审核',3,@m_product_item,56,'product:item:attachmentsApprove','product:item:attachmentsApprove',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','技术附件撤审',3,@m_product_item,57,'product:item:attachmentsRevoke','product:item:attachmentsRevoke',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量导入技术附件',3,@m_product_item,58,'product:item:importAttachments','product:item:importAttachments',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','样单用料回拷',3,@m_product_item,59,'product:item:importSample','product:item:importSample',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','客户尺寸审核',3,@m_product_item,60,'product:item:customerApprove','product:item:customerApprove',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','客户尺寸撤审',3,@m_product_item,61,'product:item:customerRevoke','product:item:customerRevoke',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_product_item,62,'product:item:print','product:item:print',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','设计转正',3,@m_product_item,63,'product:item:formalize','product:item:formalize',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转设计款',3,@m_product_item,64,'product:item:design','product:item:design',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量审核',3,@m_product_item,65,'product:item:batchApprove','product:item:batchApprove',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量撤审',3,@m_product_item,66,'product:item:batchRevoke','product:item:batchRevoke',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','送审报价',3,@m_product_item,67,'product:item:quote','product:item:quote',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回报价',3,@m_product_item,68,'product:item:unquote','product:item:unquote',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','强制修改',3,@m_product_item,69,'product:item:force','product:item:force',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','同步同类款',3,@m_product_item,70,'product:item:syncPeers','product:item:syncPeers',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成款色',3,@m_product_item,71,'product:item:generateColors','product:item:generateColors',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','模拟发送款号',3,@m_product_item,72,'product:item:send','product:item:send',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','纸样审核',3,@m_product_item,73,'product:item:paperApprove','product:item:paperApprove',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','纸样撤审',3,@m_product_item,74,'product:item:paperRevoke','product:item:paperRevoke',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','纸样批量上传',3,@m_product_item,75,'product:item:paperBatch','product:item:paperBatch',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','销售交付跟踪',3,@m_sales_order,50,'sales:order:delivery','sales:order:delivery',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','手工转生产',3,@m_sales_order,51,'sales:order:produce','sales:order:produce',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_sales_order,52,'sales:order:print','sales:order:print',@m_sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财审',3,@m_sample_order,50,'sample:order:finance','sample:order:finance',@m_sample_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_sample_order,51,'sample:order:unfinance','sample:order:unfinance',@m_sample_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','登记送厂',3,@m_sample_order,52,'sample:order:sendFactory','sample:order:sendFactory',@m_sample_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销送厂',3,@m_sample_order,53,'sample:order:cancelFactory','sample:order:cancelFactory',@m_sample_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按样单建生产单',3,@m_sample_order,54,'sample:order:transferProduction','sample:order:transferProduction',@m_sample_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_sample_order,55,'sample:order:print','sample:order:print',@m_sample_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','样衣仓查询',3,@m_sample_order,56,'sample:order:stock','sample:order:stock',@m_sample_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','样衣入库过账',3,@m_sample_order,57,'sample:order:stockIn','sample:order:stockIn',@m_sample_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','样衣出库过账',3,@m_sample_order,58,'sample:order:stockOut','sample:order:stockOut',@m_sample_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','样衣收发冲销',3,@m_sample_order,59,'sample:order:stockReverse','sample:order:stockReverse',@m_sample_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','复议',3,@m_sample_review,50,'sample:review:reconsider','sample:review:reconsider',@m_sample_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_sample_review,51,'sample:review:print','sample:review:print',@m_sample_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','关闭',3,@m_sample_progress,50,'sample:progress:close','sample:progress:close',@m_sample_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','重开',3,@m_sample_progress,51,'sample:progress:reopen','sample:progress:reopen',@m_sample_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_sample_progress,52,'sample:progress:print','sample:progress:print',@m_sample_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','客户与等级批量调价',3,@m_product_price,50,'product:customerPrice:batchUpdate','product:customerPrice:batchUpdate',@m_product_price,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增扩展备注',3,@m_order_track,50,'order:track:noteAdd','order:track:noteAdd',@m_order_track,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改扩展备注',3,@m_order_track,51,'order:track:noteUpdate','order:track:noteUpdate',@m_order_track,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_order_track,200,'design:orderTrackNote:edit','design:orderTrackNote:edit',@m_order_track,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_order_track,201,'design:orderTrackNote:fields','design:orderTrackNote:fields',@m_order_track,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_order_track,202,'design:orderTrackNote:layout','design:orderTrackNote:layout',@m_order_track,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_order_track,203,'design:orderTrackNote:required','design:orderTrackNote:required',@m_order_track,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_order_track,204,'design:orderTrackNote:buttons','design:orderTrackNote:buttons',@m_order_track,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_order_track,206,'design:orderTrackNote:remove','design:orderTrackNote:remove',@m_order_track,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_order_track,207,'design:orderTrackNote:publish','design:orderTrackNote:publish',@m_order_track,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调整换算顺序',3,@m_material_conversion,50,'material:conversion:move','material:conversion:move',@m_material_conversion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看换算历史',3,@m_material_conversion,51,'material:conversion:history','material:conversion:history',@m_material_conversion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_material_conversion,52,'material:conversion:print','material:conversion:print',@m_material_conversion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PRODUCT_IMAGE_SEARCH','以图检索',2,@m_product_root,200,'/business/product/image-search/list','/business/product/image-search/list.vue','FileImageOutlined',1,1,1);
SET @m_product_image_search = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','以图检索',3,@m_product_image_search,1,'product:imageSearch:query','product:imageSearch:query',@m_product_image_search,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_INCOMING','客供来料加工',2,@m_material_stock_root,210,'/business/stock/incoming/list','/business/stock/incoming/list.vue','InboxOutlined',1,1,1);
SET @m_stock_incoming = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_incoming,1,'stock:incoming:query','stock:incoming:query',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','做板',3,@m_stock_incoming,2,'stock:incoming:add','stock:incoming:add',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改草稿',3,@m_stock_incoming,3,'stock:incoming:update','stock:incoming:update',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','收货',3,@m_stock_incoming,4,'stock:incoming:receive','stock:incoming:receive',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发货',3,@m_stock_incoming,5,'stock:incoming:ship','stock:incoming:ship',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','退货',3,@m_stock_incoming,6,'stock:incoming:return','stock:incoming:return',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结算',3,@m_stock_incoming,7,'stock:incoming:settle','stock:incoming:settle',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_stock_incoming,8,'stock:incoming:approve','stock:incoming:approve',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_stock_incoming,9,'stock:incoming:unapprove','stock:incoming:unapprove',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@m_stock_incoming,10,'stock:incoming:post','stock:incoming:post',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_stock_incoming,11,'stock:incoming:reverse','stock:incoming:reverse',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_stock_incoming,12,'stock:incoming:cancel','stock:incoming:cancel',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_stock_incoming,13,'stock:incoming:export','stock:incoming:export',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_incoming,200,'design:stockIncoming:edit','design:stockIncoming:edit',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_incoming,201,'design:stockIncoming:fields','design:stockIncoming:fields',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_incoming,202,'design:stockIncoming:layout','design:stockIncoming:layout',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_incoming,203,'design:stockIncoming:required','design:stockIncoming:required',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_incoming,204,'design:stockIncoming:buttons','design:stockIncoming:buttons',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_incoming,206,'design:stockIncoming:remove','design:stockIncoming:remove',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_incoming,207,'design:stockIncoming:publish','design:stockIncoming:publish',@m_stock_incoming,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量财审',3,@m_stock_selfin,50,'stock:selfin:financeApprove','stock:selfin:financeApprove',@m_stock_selfin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_stock_selfin,51,'stock:selfin:financeReverse','stock:selfin:financeReverse',@m_stock_selfin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','凭图审核',3,@m_stock_selfin,52,'stock:selfin:proofApprove','stock:selfin:proofApprove',@m_stock_selfin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','联动生成出库',3,@m_stock_selfin,53,'stock:selfin:autoSale','stock:selfin:autoSale',@m_stock_selfin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_selfin,54,'stock:selfin:print','stock:selfin:print',@m_stock_selfin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量财审',3,@m_cooperation_buyin,50,'cooperation:buyin:financeApprove','cooperation:buyin:financeApprove',@m_cooperation_buyin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_cooperation_buyin,51,'cooperation:buyin:financeReverse','cooperation:buyin:financeReverse',@m_cooperation_buyin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','凭图审核',3,@m_cooperation_buyin,52,'cooperation:buyin:proofApprove','cooperation:buyin:proofApprove',@m_cooperation_buyin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','联动生成出库',3,@m_cooperation_buyin,53,'cooperation:buyin:autoSale','cooperation:buyin:autoSale',@m_cooperation_buyin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_buyin,54,'cooperation:buyin:print','cooperation:buyin:print',@m_cooperation_buyin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量财审',3,@m_cooperation_processin,50,'cooperation:processin:financeApprove','cooperation:processin:financeApprove',@m_cooperation_processin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_cooperation_processin,51,'cooperation:processin:financeReverse','cooperation:processin:financeReverse',@m_cooperation_processin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','凭图审核',3,@m_cooperation_processin,52,'cooperation:processin:proofApprove','cooperation:processin:proofApprove',@m_cooperation_processin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','联动生成出库',3,@m_cooperation_processin,53,'cooperation:processin:autoSale','cooperation:processin:autoSale',@m_cooperation_processin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_processin,54,'cooperation:processin:print','cooperation:processin:print',@m_cooperation_processin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','退厂改价',3,@m_stock_factoryreject,50,'stock:factoryreject:price','stock:factoryreject:price',@m_stock_factoryreject,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_factoryreject,51,'stock:factoryreject:print','stock:factoryreject:print',@m_stock_factoryreject,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','拆批审核',3,@m_notice_fabric,50,'notice:fabric:split','notice:fabric:split',@m_notice_fabric,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销拆批',3,@m_notice_fabric,51,'notice:fabric:undoSplit','notice:fabric:undoSplit',@m_notice_fabric,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','自动配库发料',3,@m_notice_fabric,52,'notice:fabric:autoIssue','notice:fabric:autoIssue',@m_notice_fabric,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请强制出库',3,@m_notice_fabric,53,'notice:fabric:forceOut','notice:fabric:forceOut',@m_notice_fabric,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','复核并转领料',3,@m_notice_fabric,54,'notice:fabric:forceReview','notice:fabric:forceReview',@m_notice_fabric,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回强制出库',3,@m_notice_fabric,55,'notice:fabric:undoForce','notice:fabric:undoForce',@m_notice_fabric,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','余料转盘点',3,@m_notice_fabric,56,'notice:fabric:countResidue','notice:fabric:countResidue',@m_notice_fabric,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_notice_fabric,57,'notice:fabric:print','notice:fabric:print',@m_notice_fabric,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','拆批审核',3,@m_notice_accessory,50,'notice:accessory:split','notice:accessory:split',@m_notice_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销拆批',3,@m_notice_accessory,51,'notice:accessory:undoSplit','notice:accessory:undoSplit',@m_notice_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','自动配库发料',3,@m_notice_accessory,52,'notice:accessory:autoIssue','notice:accessory:autoIssue',@m_notice_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请强制出库',3,@m_notice_accessory,53,'notice:accessory:forceOut','notice:accessory:forceOut',@m_notice_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','复核并转领料',3,@m_notice_accessory,54,'notice:accessory:forceReview','notice:accessory:forceReview',@m_notice_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回强制出库',3,@m_notice_accessory,55,'notice:accessory:undoForce','notice:accessory:undoForce',@m_notice_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','余料转盘点',3,@m_notice_accessory,56,'notice:accessory:countResidue','notice:accessory:countResidue',@m_notice_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_notice_accessory,57,'notice:accessory:print','notice:accessory:print',@m_notice_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','锁月',3,@m_stock_month,50,'stock:month:lock','stock:month:lock',@m_stock_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','解锁月份',3,@m_stock_month,51,'stock:month:unlock','stock:month:unlock',@m_stock_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','重算月结',3,@m_stock_month,52,'stock:month:recalculate','stock:month:recalculate',@m_stock_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量月结',3,@m_stock_month,53,'stock:month:batchClose','stock:month:batchClose',@m_stock_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增扩展备注',3,@m_stock_month,54,'stock:month:noteAdd','stock:month:noteAdd',@m_stock_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改扩展备注',3,@m_stock_month,55,'stock:month:noteUpdate','stock:month:noteUpdate',@m_stock_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_month,200,'design:stockMonthNote:edit','design:stockMonthNote:edit',@m_stock_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_month,201,'design:stockMonthNote:fields','design:stockMonthNote:fields',@m_stock_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_month,202,'design:stockMonthNote:layout','design:stockMonthNote:layout',@m_stock_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_month,203,'design:stockMonthNote:required','design:stockMonthNote:required',@m_stock_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_month,204,'design:stockMonthNote:buttons','design:stockMonthNote:buttons',@m_stock_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_month,206,'design:stockMonthNote:remove','design:stockMonthNote:remove',@m_stock_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_month,207,'design:stockMonthNote:publish','design:stockMonthNote:publish',@m_stock_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','锁月',3,@m_stock_material_month,50,'stock:materialMonth:lock','stock:materialMonth:lock',@m_stock_material_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','解锁月份',3,@m_stock_material_month,51,'stock:materialMonth:unlock','stock:materialMonth:unlock',@m_stock_material_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','重算月结',3,@m_stock_material_month,52,'stock:materialMonth:recalculate','stock:materialMonth:recalculate',@m_stock_material_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量月结',3,@m_stock_material_month,53,'stock:materialMonth:batchClose','stock:materialMonth:batchClose',@m_stock_material_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增扩展备注',3,@m_stock_material_month,54,'stock:materialMonth:noteAdd','stock:materialMonth:noteAdd',@m_stock_material_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改扩展备注',3,@m_stock_material_month,55,'stock:materialMonth:noteUpdate','stock:materialMonth:noteUpdate',@m_stock_material_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_material_month,200,'design:stockMaterialMonthNote:edit','design:stockMaterialMonthNote:edit',@m_stock_material_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_material_month,201,'design:stockMaterialMonthNote:fields','design:stockMaterialMonthNote:fields',@m_stock_material_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_material_month,202,'design:stockMaterialMonthNote:layout','design:stockMaterialMonthNote:layout',@m_stock_material_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_material_month,203,'design:stockMaterialMonthNote:required','design:stockMaterialMonthNote:required',@m_stock_material_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_material_month,204,'design:stockMaterialMonthNote:buttons','design:stockMaterialMonthNote:buttons',@m_stock_material_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_material_month,206,'design:stockMaterialMonthNote:remove','design:stockMaterialMonthNote:remove',@m_stock_material_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_material_month,207,'design:stockMaterialMonthNote:publish','design:stockMaterialMonthNote:publish',@m_stock_material_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_DELIVERY_MONTH','送货月结',2,@m_material_stock_root,220,'/business/stock/delivery-month/list','/business/stock/delivery-month/list.vue','CalendarOutlined',1,1,1);
SET @m_stock_delivery_month = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_delivery_month,1,'stock:deliveryMonth:query','stock:deliveryMonth:query',@m_stock_delivery_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','月结',3,@m_stock_delivery_month,2,'stock:deliveryMonth:close','stock:deliveryMonth:close',@m_stock_delivery_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反月结',3,@m_stock_delivery_month,3,'stock:deliveryMonth:reopen','stock:deliveryMonth:reopen',@m_stock_delivery_month,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','同级上移下移',3,@m_material_category,50,'material:category:reorder','material:category:reorder',@m_material_category,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_material_category,51,'material:category:print','material:category:print',@m_material_category,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交变更申请',3,@m_material_item,50,'material:item:apply','material:item:apply',@m_material_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核变更',3,@m_material_item,51,'material:item:approve','material:item:approve',@m_material_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销变更',3,@m_material_item,52,'material:item:revoke','material:item:revoke',@m_material_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','合并物料',3,@m_material_item,53,'material:item:merge','material:item:merge',@m_material_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成规格条码',3,@m_material_item,54,'material:item:barcode','material:item:barcode',@m_material_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_material_item,55,'material:item:print','material:item:print',@m_material_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交变更申请',3,@m_material_accessory,50,'material:accessory:apply','material:accessory:apply',@m_material_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核变更',3,@m_material_accessory,51,'material:accessory:approve','material:accessory:approve',@m_material_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销变更',3,@m_material_accessory,52,'material:accessory:revoke','material:accessory:revoke',@m_material_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','合并物料',3,@m_material_accessory,53,'material:accessory:merge','material:accessory:merge',@m_material_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成规格条码',3,@m_material_accessory,54,'material:accessory:barcode','material:accessory:barcode',@m_material_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_material_accessory,55,'material:accessory:print','material:accessory:print',@m_material_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PRODUCT_PATTERN','版单与版型',2,@m_product_root,210,'/business/product/pattern/list','/business/product/pattern/list.vue','ProfileOutlined',1,1,1);
SET @m_product_pattern = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_product_pattern,1,'product:pattern:query','product:pattern:query',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_product_pattern,2,'product:pattern:add','product:pattern:add',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_product_pattern,3,'product:pattern:update','product:pattern:update',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','复制',3,@m_product_pattern,4,'product:pattern:copy','product:pattern:copy',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_product_pattern,5,'product:pattern:approve','product:pattern:approve',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_product_pattern,6,'product:pattern:unapprove','product:pattern:unapprove',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@m_product_pattern,7,'product:pattern:history','product:pattern:history',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_product_pattern,8,'product:pattern:export','product:pattern:export',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核工时',3,@m_product_pattern,9,'product:pattern:approveIe','product:pattern:approveIe',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审工时',3,@m_product_pattern,10,'product:pattern:unapproveIe','product:pattern:unapproveIe',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','引用工艺库',3,@m_product_pattern,11,'product:pattern:applyBank','product:pattern:applyBank',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入明细动态列',3,@m_product_pattern,12,'product:pattern:import','product:pattern:import',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_product_pattern,200,'design:productPattern:edit','design:productPattern:edit',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_product_pattern,201,'design:productPattern:fields','design:productPattern:fields',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_product_pattern,202,'design:productPattern:layout','design:productPattern:layout',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_product_pattern,203,'design:productPattern:required','design:productPattern:required',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_product_pattern,204,'design:productPattern:buttons','design:productPattern:buttons',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_product_pattern,205,'design:productPattern:rows','design:productPattern:rows',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_product_pattern,206,'design:productPattern:remove','design:productPattern:remove',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_product_pattern,207,'design:productPattern:publish','design:productPattern:publish',@m_product_pattern,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PRODUCT_CRAFT_BANK','工艺库',2,@m_product_root,220,'/business/product/craft-bank/list','/business/product/craft-bank/list.vue','ProfileOutlined',1,1,1);
SET @m_product_craft_bank = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_product_craft_bank,1,'product:craftBank:query','product:craftBank:query',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_product_craft_bank,2,'product:craftBank:add','product:craftBank:add',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_product_craft_bank,3,'product:craftBank:update','product:craftBank:update',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','复制',3,@m_product_craft_bank,4,'product:craftBank:copy','product:craftBank:copy',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_product_craft_bank,5,'product:craftBank:approve','product:craftBank:approve',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_product_craft_bank,6,'product:craftBank:unapprove','product:craftBank:unapprove',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@m_product_craft_bank,7,'product:craftBank:history','product:craftBank:history',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_product_craft_bank,8,'product:craftBank:export','product:craftBank:export',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入明细动态列',3,@m_product_craft_bank,9,'product:craftBank:import','product:craftBank:import',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_product_craft_bank,200,'design:productCraftBank:edit','design:productCraftBank:edit',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_product_craft_bank,201,'design:productCraftBank:fields','design:productCraftBank:fields',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_product_craft_bank,202,'design:productCraftBank:layout','design:productCraftBank:layout',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_product_craft_bank,203,'design:productCraftBank:required','design:productCraftBank:required',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_product_craft_bank,204,'design:productCraftBank:buttons','design:productCraftBank:buttons',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_product_craft_bank,205,'design:productCraftBank:rows','design:productCraftBank:rows',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_product_craft_bank,206,'design:productCraftBank:remove','design:productCraftBank:remove',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_product_craft_bank,207,'design:productCraftBank:publish','design:productCraftBank:publish',@m_product_craft_bank,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_MONTH_COST','成本盘点与金额月结',2,@m_supply_settlement_root,240,'/business/finance/month-cost/list','/business/finance/month-cost/list.vue','CalculatorOutlined',1,1,1);
SET @m_finance_month_cost = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_finance_month_cost,1,'finance:monthCost:query','finance:monthCost:query',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','月调价',3,@m_finance_month_cost,2,'finance:monthCost:adjust','finance:monthCost:adjust',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','盘点审核',3,@m_finance_month_cost,3,'finance:monthCost:approve','finance:monthCost:approve',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销审核',3,@m_finance_month_cost,4,'finance:monthCost:revoke','finance:monthCost:revoke',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','金额月结及重结',3,@m_finance_month_cost,5,'finance:monthCost:close','finance:monthCost:close',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反月结',3,@m_finance_month_cost,6,'finance:monthCost:reopen','finance:monthCost:reopen',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','锁期',3,@m_finance_month_cost,7,'finance:monthCost:lock','finance:monthCost:lock',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','解锁',3,@m_finance_month_cost,8,'finance:monthCost:unlock','finance:monthCost:unlock',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','强制反月结',3,@m_finance_month_cost,9,'finance:monthCost:force','finance:monthCost:force',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_finance_month_cost,10,'finance:monthCost:export','finance:monthCost:export',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增备注',3,@m_finance_month_cost,11,'finance:monthCost:noteAdd','finance:monthCost:noteAdd',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改备注',3,@m_finance_month_cost,12,'finance:monthCost:noteUpdate','finance:monthCost:noteUpdate',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_finance_month_cost,200,'design:financeMonthCost:edit','design:financeMonthCost:edit',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_finance_month_cost,201,'design:financeMonthCost:fields','design:financeMonthCost:fields',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_finance_month_cost,202,'design:financeMonthCost:layout','design:financeMonthCost:layout',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_finance_month_cost,203,'design:financeMonthCost:required','design:financeMonthCost:required',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_finance_month_cost,204,'design:financeMonthCost:buttons','design:financeMonthCost:buttons',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_finance_month_cost,206,'design:financeMonthCost:remove','design:financeMonthCost:remove',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_finance_month_cost,207,'design:financeMonthCost:publish','design:financeMonthCost:publish',@m_finance_month_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','预留成品',3,@m_production_order,50,'order:productionorder:holdFinished','order:productionorder:holdFinished',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','释放成品',3,@m_production_order,51,'order:productionorder:releaseFinished','order:productionorder:releaseFinished',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调整用料并刷新制单',3,@m_production_order,52,'order:productionorder:adjustBom','order:productionorder:adjustBom',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','刷新制单用料',3,@m_production_order,53,'order:productionorder:refreshBom','order:productionorder:refreshBom',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_production_order,54,'order:productionorder:print','order:productionorder:print',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交生产订单',3,@m_production_order,55,'order:productionorder:submit','order:productionorder:submit',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回生产订单',3,@m_production_order,56,'order:productionorder:withdraw','order:productionorder:withdraw',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','下发生产订单',3,@m_production_order,57,'order:productionorder:release','order:productionorder:release',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回下发',3,@m_production_order,58,'order:productionorder:recall','order:productionorder:recall',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核款色',3,@m_production_order,59,'order:productionorder:approveColors','order:productionorder:approveColors',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审款色',3,@m_production_order,60,'order:productionorder:unapproveColors','order:productionorder:unapproveColors',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核箱规配比',3,@m_production_order,61,'order:productionorder:approvePacking','order:productionorder:approvePacking',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审箱规配比',3,@m_production_order,62,'order:productionorder:unapprovePacking','order:productionorder:unapprovePacking',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核工时',3,@m_production_order,63,'order:productionorder:approveHours','order:productionorder:approveHours',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审工时',3,@m_production_order,64,'order:productionorder:unapproveHours','order:productionorder:unapproveHours',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核生产说明',3,@m_production_order,65,'order:productionorder:approveInstructions','order:productionorder:approveInstructions',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审生产说明',3,@m_production_order,66,'order:productionorder:unapproveInstructions','order:productionorder:unapproveInstructions',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核面料用料',3,@m_production_order,67,'order:productionorder:approveFabric','order:productionorder:approveFabric',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审面料用料',3,@m_production_order,68,'order:productionorder:unapproveFabric','order:productionorder:unapproveFabric',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核辅料用料',3,@m_production_order,69,'order:productionorder:approveAccessory','order:productionorder:approveAccessory',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审辅料用料',3,@m_production_order,70,'order:productionorder:unapproveAccessory','order:productionorder:unapproveAccessory',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','模拟 ERP 下载',3,@m_production_order,71,'order:productionorder:sandboxImport','order:productionorder:sandboxImport',@m_production_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量转出',3,@m_stock_allocate,50,'stock:allocate:ship','stock:allocate:ship',@m_stock_allocate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按箱转出',3,@m_stock_allocate,51,'stock:allocate:pack','stock:allocate:pack',@m_stock_allocate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','配货跨仓调拨',3,@m_stock_allocate,52,'stock:allocate:relocate','stock:allocate:relocate',@m_stock_allocate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_allocate,53,'stock:allocate:print','stock:allocate:print',@m_stock_allocate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审价',3,@m_stock_sale,50,'stock:sale:priceReview','stock:sale:priceReview',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销审价',3,@m_stock_sale,51,'stock:sale:undoPriceReview','stock:sale:undoPriceReview',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财审',3,@m_stock_sale,52,'stock:sale:financeReview','stock:sale:financeReview',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_stock_sale,53,'stock:sale:undoFinanceReview','stock:sale:undoFinanceReview',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','收货确认',3,@m_stock_sale,54,'stock:sale:receive','stock:sale:receive',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销收货确认',3,@m_stock_sale,55,'stock:sale:undoReceive','stock:sale:undoReceive',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_sale,56,'stock:sale:print','stock:sale:print',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','出货结算',3,@m_stock_sale,57,'stock:sale:settlement','stock:sale:settlement',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','关闭待结',3,@m_stock_sale,58,'stock:sale:closeSettlement','stock:sale:closeSettlement',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','恢复待结',3,@m_stock_sale,59,'stock:sale:reopenSettlement','stock:sale:reopenSettlement',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批转结算',3,@m_stock_sale,60,'stock:sale:transferSettlement','stock:sale:transferSettlement',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结算财审',3,@m_stock_sale,61,'stock:sale:reviewSettlement','stock:sale:reviewSettlement',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销结算财审',3,@m_stock_sale,62,'stock:sale:unreviewSettlement','stock:sale:unreviewSettlement',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','取消结算',3,@m_stock_sale,63,'stock:sale:cancelSettlement','stock:sale:cancelSettlement',@m_stock_sale,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SALES_PACKAGING','客户包装与短溢',2,@m_order_root,200,'/business/sales/packaging/list','/business/sales/packaging/list.vue','InboxOutlined',1,1,1);
SET @m_sales_packaging = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_sales_packaging,1,'sales:packaging:query','sales:packaging:query',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_sales_packaging,2,'sales:packaging:add','sales:packaging:add',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_sales_packaging,3,'sales:packaging:update','sales:packaging:update',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','复制方案',3,@m_sales_packaging,4,'sales:packaging:copy','sales:packaging:copy',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启停',3,@m_sales_packaging,5,'sales:packaging:disabled','sales:packaging:disabled',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_sales_packaging,6,'sales:packaging:delete','sales:packaging:delete',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','订单试算',3,@m_sales_packaging,7,'sales:packaging:quote','sales:packaging:quote',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','历史快照',3,@m_sales_packaging,8,'sales:packaging:history','sales:packaging:history',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入包装物动态列',3,@m_sales_packaging,9,'sales:packaging:import','sales:packaging:import',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出包装物动态列',3,@m_sales_packaging,10,'sales:packaging:export','sales:packaging:export',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_sales_packaging,200,'design:salesPackaging:edit','design:salesPackaging:edit',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_sales_packaging,201,'design:salesPackaging:fields','design:salesPackaging:fields',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_sales_packaging,202,'design:salesPackaging:layout','design:salesPackaging:layout',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_sales_packaging,203,'design:salesPackaging:required','design:salesPackaging:required',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_sales_packaging,204,'design:salesPackaging:buttons','design:salesPackaging:buttons',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_sales_packaging,205,'design:salesPackaging:rows','design:salesPackaging:rows',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_sales_packaging,206,'design:salesPackaging:remove','design:salesPackaging:remove',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_sales_packaging,207,'design:salesPackaging:publish','design:salesPackaging:publish',@m_sales_packaging,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_PACKING','成品装箱与稽查',2,@m_finished_barcode_root,210,'/business/stock/packing/list','/business/stock/packing/list.vue','BarcodeOutlined',1,1,1);
SET @m_stock_packing = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_packing,1,'stock:packing:query','stock:packing:query',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成装箱计划及单件码',3,@m_stock_packing,2,'stock:packing:add','stock:packing:add',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改唛头及扩展',3,@m_stock_packing,3,'stock:packing:update','stock:packing:update',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','挂起装箱',3,@m_stock_packing,4,'stock:packing:suspend','stock:packing:suspend',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','恢复装箱',3,@m_stock_packing,5,'stock:packing:resume','stock:packing:resume',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','停用单件码',3,@m_stock_packing,6,'stock:packing:stop','stock:packing:stop',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启用单件码',3,@m_stock_packing,7,'stock:packing:start','stock:packing:start',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','扫码装箱',3,@m_stock_packing,8,'stock:packing:scan','stock:packing:scan',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','拆件',3,@m_stock_packing,9,'stock:packing:unpack','stock:packing:unpack',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','拆箱重组',3,@m_stock_packing,10,'stock:packing:regroup','stock:packing:regroup',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','称重封箱',3,@m_stock_packing,11,'stock:packing:seal','stock:packing:seal',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','开箱',3,@m_stock_packing,12,'stock:packing:open','stock:packing:open',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','稽查复核',3,@m_stock_packing,13,'stock:packing:inspect','stock:packing:inspect',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','扫码入库或发货过账',3,@m_stock_packing,14,'stock:packing:post','stock:packing:post',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销过账',3,@m_stock_packing,15,'stock:packing:reverse','stock:packing:reverse',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销计划',3,@m_stock_packing,16,'stock:packing:cancel','stock:packing:cancel',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印箱单及条码',3,@m_stock_packing,17,'stock:packing:print','stock:packing:print',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入箱贴动态列',3,@m_stock_packing,18,'stock:packing:import','stock:packing:import',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出箱贴动态列',3,@m_stock_packing,19,'stock:packing:export','stock:packing:export',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_packing,200,'design:stockPacking:edit','design:stockPacking:edit',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_packing,201,'design:stockPacking:fields','design:stockPacking:fields',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_packing,202,'design:stockPacking:layout','design:stockPacking:layout',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_packing,203,'design:stockPacking:required','design:stockPacking:required',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_packing,204,'design:stockPacking:buttons','design:stockPacking:buttons',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_stock_packing,205,'design:stockPacking:rows','design:stockPacking:rows',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_packing,206,'design:stockPacking:remove','design:stockPacking:remove',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_packing,207,'design:stockPacking:publish','design:stockPacking:publish',@m_stock_packing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'BASIC_PALLET','托盘档案',2,@m_basic_root,290,'/business/basic/pallet/list','/business/basic/pallet/list.vue','InboxOutlined',1,1,1);
SET @m_basic_pallet = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_basic_pallet,1,'basic:pallet:query','basic:pallet:query',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_basic_pallet,2,'basic:pallet:add','basic:pallet:add',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_basic_pallet,3,'basic:pallet:update','basic:pallet:update',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_basic_pallet,4,'basic:pallet:delete','basic:pallet:delete',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','装盘',3,@m_basic_pallet,5,'basic:pallet:load','basic:pallet:load',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','卸盘',3,@m_basic_pallet,6,'basic:pallet:unload','basic:pallet:unload',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','仓位报表',3,@m_basic_pallet,7,'basic:pallet:report','basic:pallet:report',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_basic_pallet,8,'basic:pallet:export','basic:pallet:export',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','预览明细动态列导入',3,@m_basic_pallet,9,'basic:pallet:import','basic:pallet:import',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_basic_pallet,200,'design:basicPallet:edit','design:basicPallet:edit',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_basic_pallet,201,'design:basicPallet:fields','design:basicPallet:fields',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_basic_pallet,202,'design:basicPallet:layout','design:basicPallet:layout',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_basic_pallet,203,'design:basicPallet:required','design:basicPallet:required',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_basic_pallet,204,'design:basicPallet:buttons','design:basicPallet:buttons',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_basic_pallet,205,'design:basicPallet:rows','design:basicPallet:rows',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_basic_pallet,206,'design:basicPallet:remove','design:basicPallet:remove',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_basic_pallet,207,'design:basicPallet:publish','design:basicPallet:publish',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@m_basic_pallet,208,'design:basicPallet:webhook','design:basicPallet:webhook',@m_basic_pallet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_finance_payableadjust,50,'finance:payableadjust:submit','finance:payableadjust:submit',@m_finance_payableadjust,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回提交',3,@m_finance_payableadjust,51,'finance:payableadjust:withdraw','finance:payableadjust:withdraw',@m_finance_payableadjust,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_finance_payableadjust,52,'finance:payableadjust:print','finance:payableadjust:print',@m_finance_payableadjust,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_finance_payableexpense,50,'finance:payableexpense:submit','finance:payableexpense:submit',@m_finance_payableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回提交',3,@m_finance_payableexpense,51,'finance:payableexpense:withdraw','finance:payableexpense:withdraw',@m_finance_payableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财审',3,@m_finance_payableexpense,52,'finance:payableexpense:financeCheck','finance:payableexpense:financeCheck',@m_finance_payableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_finance_payableexpense,53,'finance:payableexpense:financeUndo','finance:payableexpense:financeUndo',@m_finance_payableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_finance_payableexpense,54,'finance:payableexpense:print','finance:payableexpense:print',@m_finance_payableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_finance_payablestatement,50,'finance:payablestatement:submit','finance:payablestatement:submit',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回提交',3,@m_finance_payablestatement,51,'finance:payablestatement:withdraw','finance:payablestatement:withdraw',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财审',3,@m_finance_payablestatement,52,'finance:payablestatement:financeCheck','finance:payablestatement:financeCheck',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_finance_payablestatement,53,'finance:payablestatement:financeUndo','finance:payablestatement:financeUndo',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','主管审批',3,@m_finance_payablestatement,54,'finance:payablestatement:managerCheck','finance:payablestatement:managerCheck',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销主管审批',3,@m_finance_payablestatement,55,'finance:payablestatement:managerUndo','finance:payablestatement:managerUndo',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','登记发票',3,@m_finance_payablestatement,56,'finance:payablestatement:invoice','finance:payablestatement:invoice',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发票审核',3,@m_finance_payablestatement,57,'finance:payablestatement:invoiceCheck','finance:payablestatement:invoiceCheck',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销发票审核',3,@m_finance_payablestatement,58,'finance:payablestatement:invoiceUndo','finance:payablestatement:invoiceUndo',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','确认明细',3,@m_finance_payablestatement,59,'finance:payablestatement:confirmLines','finance:payablestatement:confirmLines',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销明细确认',3,@m_finance_payablestatement,60,'finance:payablestatement:resetLines','finance:payablestatement:resetLines',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量调价',3,@m_finance_payablestatement,61,'finance:payablestatement:price','finance:payablestatement:price',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量组单',3,@m_finance_payablestatement,62,'finance:payablestatement:group','finance:payablestatement:group',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_finance_payablestatement,63,'finance:payablestatement:print','finance:payablestatement:print',@m_finance_payablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_finance_prepayment,50,'finance:prepayment:submit','finance:prepayment:submit',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回提交',3,@m_finance_prepayment,51,'finance:prepayment:withdraw','finance:prepayment:withdraw',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财审',3,@m_finance_prepayment,52,'finance:prepayment:financeCheck','finance:prepayment:financeCheck',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_finance_prepayment,53,'finance:prepayment:financeUndo','finance:prepayment:financeUndo',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','主管审批',3,@m_finance_prepayment,54,'finance:prepayment:managerCheck','finance:prepayment:managerCheck',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销主管审批',3,@m_finance_prepayment,55,'finance:prepayment:managerUndo','finance:prepayment:managerUndo',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','出纳复核',3,@m_finance_prepayment,56,'finance:prepayment:cashierCheck','finance:prepayment:cashierCheck',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销出纳复核',3,@m_finance_prepayment,57,'finance:prepayment:cashierUndo','finance:prepayment:cashierUndo',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','登记发票',3,@m_finance_prepayment,58,'finance:prepayment:invoice','finance:prepayment:invoice',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发票审核',3,@m_finance_prepayment,59,'finance:prepayment:invoiceCheck','finance:prepayment:invoiceCheck',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销发票审核',3,@m_finance_prepayment,60,'finance:prepayment:invoiceUndo','finance:prepayment:invoiceUndo',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','工厂批量预付',3,@m_finance_prepayment,61,'finance:prepayment:factoryBatch','finance:prepayment:factoryBatch',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','关单',3,@m_finance_prepayment,62,'finance:prepayment:close','finance:prepayment:close',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','采购付款申请',3,@m_finance_prepayment,63,'finance:prepayment:purchaseRequest','finance:prepayment:purchaseRequest',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_finance_prepayment,64,'finance:prepayment:print','finance:prepayment:print',@m_finance_prepayment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_finance_payout,50,'finance:payout:submit','finance:payout:submit',@m_finance_payout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回提交',3,@m_finance_payout,51,'finance:payout:withdraw','finance:payout:withdraw',@m_finance_payout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财审',3,@m_finance_payout,52,'finance:payout:financeCheck','finance:payout:financeCheck',@m_finance_payout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_finance_payout,53,'finance:payout:financeUndo','finance:payout:financeUndo',@m_finance_payout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','出纳复核',3,@m_finance_payout,54,'finance:payout:cashierCheck','finance:payout:cashierCheck',@m_finance_payout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销出纳复核',3,@m_finance_payout,55,'finance:payout:cashierUndo','finance:payout:cashierUndo',@m_finance_payout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','登记发票',3,@m_finance_payout,56,'finance:payout:invoice','finance:payout:invoice',@m_finance_payout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发票审核',3,@m_finance_payout,57,'finance:payout:invoiceCheck','finance:payout:invoiceCheck',@m_finance_payout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销发票审核',3,@m_finance_payout,58,'finance:payout:invoiceUndo','finance:payout:invoiceUndo',@m_finance_payout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_finance_payout,59,'finance:payout:print','finance:payout:print',@m_finance_payout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'BASIC_PURPOSE','结算用途',2,@m_basic_root,300,'/business/basic/purpose/list','/business/basic/purpose/list.vue','BookOutlined',1,1,1);
SET @m_basic_purpose = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_basic_purpose,1,'basic:purpose:query','basic:purpose:query',@m_basic_purpose,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_basic_purpose,2,'basic:purpose:add','basic:purpose:add',@m_basic_purpose,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_basic_purpose,3,'basic:purpose:update','basic:purpose:update',@m_basic_purpose,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_basic_purpose,4,'basic:purpose:delete','basic:purpose:delete',@m_basic_purpose,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_basic_purpose,200,'design:basicPurpose:edit','design:basicPurpose:edit',@m_basic_purpose,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_basic_purpose,201,'design:basicPurpose:fields','design:basicPurpose:fields',@m_basic_purpose,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_basic_purpose,202,'design:basicPurpose:layout','design:basicPurpose:layout',@m_basic_purpose,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_basic_purpose,203,'design:basicPurpose:required','design:basicPurpose:required',@m_basic_purpose,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_basic_purpose,204,'design:basicPurpose:buttons','design:basicPurpose:buttons',@m_basic_purpose,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_basic_purpose,206,'design:basicPurpose:remove','design:basicPurpose:remove',@m_basic_purpose,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_basic_purpose,207,'design:basicPurpose:publish','design:basicPurpose:publish',@m_basic_purpose,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'BASIC_PAY_METHOD','付款方式',2,@m_basic_root,310,'/business/basic/pay-method/list','/business/basic/pay-method/list.vue','CreditCardOutlined',1,1,1);
SET @m_basic_pay_method = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_basic_pay_method,1,'basic:payMethod:query','basic:payMethod:query',@m_basic_pay_method,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_basic_pay_method,2,'basic:payMethod:add','basic:payMethod:add',@m_basic_pay_method,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_basic_pay_method,3,'basic:payMethod:update','basic:payMethod:update',@m_basic_pay_method,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_basic_pay_method,4,'basic:payMethod:delete','basic:payMethod:delete',@m_basic_pay_method,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','移动',3,@m_basic_pay_method,5,'basic:payMethod:move','basic:payMethod:move',@m_basic_pay_method,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_basic_pay_method,200,'design:basicPayMethod:edit','design:basicPayMethod:edit',@m_basic_pay_method,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_basic_pay_method,201,'design:basicPayMethod:fields','design:basicPayMethod:fields',@m_basic_pay_method,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_basic_pay_method,202,'design:basicPayMethod:layout','design:basicPayMethod:layout',@m_basic_pay_method,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_basic_pay_method,203,'design:basicPayMethod:required','design:basicPayMethod:required',@m_basic_pay_method,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_basic_pay_method,204,'design:basicPayMethod:buttons','design:basicPayMethod:buttons',@m_basic_pay_method,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_basic_pay_method,206,'design:basicPayMethod:remove','design:basicPayMethod:remove',@m_basic_pay_method,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_basic_pay_method,207,'design:basicPayMethod:publish','design:basicPayMethod:publish',@m_basic_pay_method,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PARTNER_ACCOUNT_CHANGE','收款账户变更',2,@m_partner_root,200,'/business/partner/account-change/list','/business/partner/account-change/list.vue','AuditOutlined',1,1,1);
SET @m_partner_account_change = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_partner_account_change,1,'partner:accountChange:query','partner:accountChange:query',@m_partner_account_change,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_partner_account_change,2,'partner:accountChange:add','partner:accountChange:add',@m_partner_account_change,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_partner_account_change,3,'partner:accountChange:update','partner:accountChange:update',@m_partner_account_change,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_partner_account_change,4,'partner:accountChange:delete','partner:accountChange:delete',@m_partner_account_change,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_partner_account_change,5,'partner:accountChange:approve','partner:accountChange:approve',@m_partner_account_change,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_partner_account_change,6,'partner:accountChange:revoke','partner:accountChange:revoke',@m_partner_account_change,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_partner_account_change,200,'design:partnerAccountChange:edit','design:partnerAccountChange:edit',@m_partner_account_change,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_partner_account_change,201,'design:partnerAccountChange:fields','design:partnerAccountChange:fields',@m_partner_account_change,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_partner_account_change,202,'design:partnerAccountChange:layout','design:partnerAccountChange:layout',@m_partner_account_change,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_partner_account_change,203,'design:partnerAccountChange:required','design:partnerAccountChange:required',@m_partner_account_change,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_partner_account_change,204,'design:partnerAccountChange:buttons','design:partnerAccountChange:buttons',@m_partner_account_change,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_partner_account_change,206,'design:partnerAccountChange:remove','design:partnerAccountChange:remove',@m_partner_account_change,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_partner_account_change,207,'design:partnerAccountChange:publish','design:partnerAccountChange:publish',@m_partner_account_change,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PERFORMANCE_ACCOUNT','绩效与额外奖励',2,@m_supply_settlement_root,250,'/business/performance/account/list','/business/performance/account/list.vue','CalculatorOutlined',1,1,1);
SET @m_performance_account = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_performance_account,1,'performance:account:query','performance:account:query',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增额外奖励',3,@m_performance_account,2,'performance:account:add','performance:account:add',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_performance_account,3,'performance:account:update','performance:account:update',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_performance_account,4,'performance:account:approve','performance:account:approve',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_performance_account,5,'performance:account:unapprove','performance:account:unapprove',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@m_performance_account,6,'performance:account:history','performance:account:history',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_performance_account,7,'performance:account:export','performance:account:export',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','待核算',3,@m_performance_account,8,'performance:account:pending','performance:account:pending',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成绩效',3,@m_performance_account,9,'performance:account:generate','performance:account:generate',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','关单',3,@m_performance_account,10,'performance:account:close','performance:account:close',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','恢复',3,@m_performance_account,11,'performance:account:reopen','performance:account:reopen',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_performance_account,12,'performance:account:remove','performance:account:remove',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除日志',3,@m_performance_account,13,'performance:account:deleted','performance:account:deleted',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_performance_account,200,'design:performanceAccount:edit','design:performanceAccount:edit',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_performance_account,201,'design:performanceAccount:fields','design:performanceAccount:fields',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_performance_account,202,'design:performanceAccount:layout','design:performanceAccount:layout',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_performance_account,203,'design:performanceAccount:required','design:performanceAccount:required',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_performance_account,204,'design:performanceAccount:buttons','design:performanceAccount:buttons',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_performance_account,206,'design:performanceAccount:remove','design:performanceAccount:remove',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_performance_account,207,'design:performanceAccount:publish','design:performanceAccount:publish',@m_performance_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PERFORMANCE_RULE','岗位绩效与工龄奖',2,@m_basic_root,320,'/business/performance/rule/list','/business/performance/rule/list.vue','CalculatorOutlined',1,1,1);
SET @m_performance_rule = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_performance_rule,1,'performance:rule:query','performance:rule:query',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_performance_rule,2,'performance:rule:add','performance:rule:add',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_performance_rule,3,'performance:rule:update','performance:rule:update',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_performance_rule,4,'performance:rule:approve','performance:rule:approve',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_performance_rule,5,'performance:rule:unapprove','performance:rule:unapprove',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@m_performance_rule,6,'performance:rule:history','performance:rule:history',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_performance_rule,7,'performance:rule:export','performance:rule:export',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_performance_rule,200,'design:performanceRule:edit','design:performanceRule:edit',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_performance_rule,201,'design:performanceRule:fields','design:performanceRule:fields',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_performance_rule,202,'design:performanceRule:layout','design:performanceRule:layout',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_performance_rule,203,'design:performanceRule:required','design:performanceRule:required',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_performance_rule,204,'design:performanceRule:buttons','design:performanceRule:buttons',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_performance_rule,206,'design:performanceRule:remove','design:performanceRule:remove',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_performance_rule,207,'design:performanceRule:publish','design:performanceRule:publish',@m_performance_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PERSONNEL_EMPLOYEE','业务员工',2,@m_basic_root,330,'/business/personnel/employee/list','/business/personnel/employee/list.vue','UserOutlined',1,1,1);
SET @m_personnel_employee = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_personnel_employee,1,'personnel:employee:query','personnel:employee:query',@m_personnel_employee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_personnel_employee,2,'personnel:employee:add','personnel:employee:add',@m_personnel_employee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_personnel_employee,3,'personnel:employee:update','personnel:employee:update',@m_personnel_employee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_personnel_employee,200,'design:personnelEmployee:edit','design:personnelEmployee:edit',@m_personnel_employee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_personnel_employee,201,'design:personnelEmployee:fields','design:personnelEmployee:fields',@m_personnel_employee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_personnel_employee,202,'design:personnelEmployee:layout','design:personnelEmployee:layout',@m_personnel_employee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_personnel_employee,203,'design:personnelEmployee:required','design:personnelEmployee:required',@m_personnel_employee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_personnel_employee,204,'design:personnelEmployee:buttons','design:personnelEmployee:buttons',@m_personnel_employee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_personnel_employee,206,'design:personnelEmployee:remove','design:personnelEmployee:remove',@m_personnel_employee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_personnel_employee,207,'design:personnelEmployee:publish','design:personnelEmployee:publish',@m_personnel_employee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PERSONNEL_TEAM','生产班组',2,@m_basic_root,340,'/business/personnel/team/list','/business/personnel/team/list.vue','TeamOutlined',1,1,1);
SET @m_personnel_team = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_personnel_team,1,'personnel:team:query','personnel:team:query',@m_personnel_team,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_personnel_team,2,'personnel:team:add','personnel:team:add',@m_personnel_team,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_personnel_team,3,'personnel:team:update','personnel:team:update',@m_personnel_team,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_personnel_team,200,'design:personnelTeam:edit','design:personnelTeam:edit',@m_personnel_team,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_personnel_team,201,'design:personnelTeam:fields','design:personnelTeam:fields',@m_personnel_team,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_personnel_team,202,'design:personnelTeam:layout','design:personnelTeam:layout',@m_personnel_team,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_personnel_team,203,'design:personnelTeam:required','design:personnelTeam:required',@m_personnel_team,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_personnel_team,204,'design:personnelTeam:buttons','design:personnelTeam:buttons',@m_personnel_team,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_personnel_team,206,'design:personnelTeam:remove','design:personnelTeam:remove',@m_personnel_team,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_personnel_team,207,'design:personnelTeam:publish','design:personnelTeam:publish',@m_personnel_team,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PERSONNEL_CAPACITY','班组日人力',2,@m_basic_root,350,'/business/personnel/capacity/list','/business/personnel/capacity/list.vue','CalendarOutlined',1,1,1);
SET @m_personnel_capacity = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_personnel_capacity,1,'personnel:capacity:query','personnel:capacity:query',@m_personnel_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_personnel_capacity,2,'personnel:capacity:add','personnel:capacity:add',@m_personnel_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_personnel_capacity,3,'personnel:capacity:update','personnel:capacity:update',@m_personnel_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_personnel_capacity,200,'design:personnelCapacity:edit','design:personnelCapacity:edit',@m_personnel_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_personnel_capacity,201,'design:personnelCapacity:fields','design:personnelCapacity:fields',@m_personnel_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_personnel_capacity,202,'design:personnelCapacity:layout','design:personnelCapacity:layout',@m_personnel_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_personnel_capacity,203,'design:personnelCapacity:required','design:personnelCapacity:required',@m_personnel_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_personnel_capacity,204,'design:personnelCapacity:buttons','design:personnelCapacity:buttons',@m_personnel_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_personnel_capacity,206,'design:personnelCapacity:remove','design:personnelCapacity:remove',@m_personnel_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_personnel_capacity,207,'design:personnelCapacity:publish','design:personnelCapacity:publish',@m_personnel_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'QUALITY_PHYSICAL','理化待转与物测单',2,@m_quality_inspection_root,200,'/business/quality/physical/list','/business/quality/physical/list.vue','ExperimentOutlined',1,1,1);
SET @m_quality_physical = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_quality_physical,1,'quality:physical:query','quality:physical:query',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','送检',3,@m_quality_physical,2,'quality:physical:add','quality:physical:add',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@m_quality_physical,3,'quality:physical:update','quality:physical:update',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转物测',3,@m_quality_physical,4,'quality:physical:generate','quality:physical:generate',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','关闭待转',3,@m_quality_physical,5,'quality:physical:close','quality:physical:close',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反关闭',3,@m_quality_physical,6,'quality:physical:reopen','quality:physical:reopen',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','退回待转',3,@m_quality_physical,7,'quality:physical:reject','quality:physical:reject',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销退回',3,@m_quality_physical,8,'quality:physical:restore','quality:physical:restore',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_quality_physical,9,'quality:physical:submit','quality:physical:submit',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤交',3,@m_quality_physical,10,'quality:physical:withdraw','quality:physical:withdraw',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_quality_physical,11,'quality:physical:approve','quality:physical:approve',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审',3,@m_quality_physical,12,'quality:physical:unapprove','quality:physical:unapprove',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','预缩盘点',3,@m_quality_physical,13,'quality:physical:count','quality:physical:count',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','解除盘点',3,@m_quality_physical,14,'quality:physical:cancelCount','quality:physical:cancelCount',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印',3,@m_quality_physical,15,'quality:physical:print','quality:physical:print',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_quality_physical,16,'quality:physical:export','quality:physical:export',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_quality_physical,17,'quality:physical:void','quality:physical:void',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看变更记录',3,@m_quality_physical,18,'quality:physical:history','quality:physical:history',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入检测明细动态列',3,@m_quality_physical,19,'quality:physical:import','quality:physical:import',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_quality_physical,200,'design:qualityPhysical:edit','design:qualityPhysical:edit',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_quality_physical,201,'design:qualityPhysical:fields','design:qualityPhysical:fields',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_quality_physical,202,'design:qualityPhysical:layout','design:qualityPhysical:layout',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_quality_physical,203,'design:qualityPhysical:required','design:qualityPhysical:required',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_quality_physical,204,'design:qualityPhysical:buttons','design:qualityPhysical:buttons',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_quality_physical,205,'design:qualityPhysical:rows','design:qualityPhysical:rows',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_quality_physical,206,'design:qualityPhysical:remove','design:qualityPhysical:remove',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_quality_physical,207,'design:qualityPhysical:publish','design:qualityPhysical:publish',@m_quality_physical,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PIECE_STOCK','裁片与半成品专账',2,@m_finished_stock_root,200,'/business/pieces/stock/list','/business/pieces/stock/list.vue','InboxOutlined',1,1,1);
SET @m_piece_stock = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_piece_stock,1,'pieces:stock:query','pieces:stock:query',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','半成品入库',3,@m_piece_stock,2,'pieces:stock:semiIn','pieces:stock:semiIn',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','半成品出库',3,@m_piece_stock,3,'pieces:stock:semiOut','pieces:stock:semiOut',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','半成品调拨',3,@m_piece_stock,4,'pieces:stock:semiTransfer','pieces:stock:semiTransfer',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','半成品盘点',3,@m_piece_stock,5,'pieces:stock:semiCount','pieces:stock:semiCount',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','半成品调整',3,@m_piece_stock,6,'pieces:stock:semiAdjust','pieces:stock:semiAdjust',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','裁片入库',3,@m_piece_stock,7,'pieces:stock:cutIn','pieces:stock:cutIn',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','裁片出库',3,@m_piece_stock,8,'pieces:stock:cutOut','pieces:stock:cutOut',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','裁片红单退仓',3,@m_piece_stock,9,'pieces:stock:cutReturn','pieces:stock:cutReturn',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','裁片调拨',3,@m_piece_stock,10,'pieces:stock:cutTransfer','pieces:stock:cutTransfer',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','委外领裁片',3,@m_piece_stock,11,'pieces:stock:cutIssue','pieces:stock:cutIssue',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_piece_stock,12,'pieces:stock:update','pieces:stock:update',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_piece_stock,13,'pieces:stock:approve','pieces:stock:approve',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_piece_stock,14,'pieces:stock:unapprove','pieces:stock:unapprove',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@m_piece_stock,15,'pieces:stock:post','pieces:stock:post',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_piece_stock,16,'pieces:stock:reverse','pieces:stock:reverse',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_piece_stock,17,'pieces:stock:void','pieces:stock:void',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询库存流水',3,@m_piece_stock,18,'pieces:stock:stock','pieces:stock:stock',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','半成品齐套',3,@m_piece_stock,19,'pieces:stock:kits','pieces:stock:kits',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_piece_stock,20,'pieces:stock:export','pieces:stock:export',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_piece_stock,200,'design:pieceStock:edit','design:pieceStock:edit',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_piece_stock,201,'design:pieceStock:fields','design:pieceStock:fields',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_piece_stock,202,'design:pieceStock:layout','design:pieceStock:layout',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_piece_stock,203,'design:pieceStock:required','design:pieceStock:required',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_piece_stock,204,'design:pieceStock:buttons','design:pieceStock:buttons',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_piece_stock,206,'design:pieceStock:remove','design:pieceStock:remove',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_piece_stock,207,'design:pieceStock:publish','design:pieceStock:publish',@m_piece_stock,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审批记录',3,@m_order_task,50,'order:task:approval','order:task:approval',@m_order_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','同意审批',3,@m_order_task,51,'order:task:approve','order:task:approve',@m_order_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','驳回审批',3,@m_order_task,52,'order:task:reject','order:task:reject',@m_order_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','重启审批',3,@m_order_task,53,'order:task:restart','order:task:restart',@m_order_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','重试审核写回',3,@m_order_task,54,'order:task:retry','order:task:retry',@m_order_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审批抄送',3,@m_order_task,55,'order:task:copy','order:task:copy',@m_order_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量设置任务仓库',3,@m_order_task,56,'order:task:warehouse','order:task:warehouse',@m_order_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','任务转出料',3,@m_order_task,57,'order:task:issue','order:task:issue',@m_order_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','任务转入库',3,@m_order_task,58,'order:task:receipt','order:task:receipt',@m_order_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_order_task,59,'order:task:print','order:task:print',@m_order_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','跨线优化排产',3,@m_supply_schedule,50,'supply:schedule:optimize','supply:schedule:optimize',@m_supply_schedule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','甘特调整排产',3,@m_supply_schedule,51,'supply:schedule:move','supply:schedule:move',@m_supply_schedule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','分组下达',3,@m_supply_schedule,52,'supply:schedule:releaseGroup','supply:schedule:releaseGroup',@m_supply_schedule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','分组冲销',3,@m_supply_schedule,53,'supply:schedule:reverseGroup','supply:schedule:reverseGroup',@m_supply_schedule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按工时设置产能',3,@m_supply_schedule,54,'supply:schedule:workload','supply:schedule:workload',@m_supply_schedule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_schedule,55,'supply:schedule:print','supply:schedule:print',@m_supply_schedule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'QUALITY_CRITERION','检验项目与工艺不良',2,@m_quality_root,200,'/business/quality/criterion/list','/business/quality/criterion/list.vue','ExperimentOutlined',1,1,1);
SET @m_quality_criterion = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_quality_criterion,1,'quality:criterion:query','quality:criterion:query',@m_quality_criterion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增与复制',3,@m_quality_criterion,2,'quality:criterion:add','quality:criterion:add',@m_quality_criterion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改与移动',3,@m_quality_criterion,3,'quality:criterion:update','quality:criterion:update',@m_quality_criterion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启停',3,@m_quality_criterion,4,'quality:criterion:status','quality:criterion:status',@m_quality_criterion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_quality_criterion,5,'quality:criterion:export','quality:criterion:export',@m_quality_criterion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@m_quality_criterion,6,'quality:criterion:history','quality:criterion:history',@m_quality_criterion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_quality_criterion,200,'design:qualityCriterion:edit','design:qualityCriterion:edit',@m_quality_criterion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_quality_criterion,201,'design:qualityCriterion:fields','design:qualityCriterion:fields',@m_quality_criterion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_quality_criterion,202,'design:qualityCriterion:layout','design:qualityCriterion:layout',@m_quality_criterion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_quality_criterion,203,'design:qualityCriterion:required','design:qualityCriterion:required',@m_quality_criterion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_quality_criterion,204,'design:qualityCriterion:buttons','design:qualityCriterion:buttons',@m_quality_criterion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_quality_criterion,206,'design:qualityCriterion:remove','design:qualityCriterion:remove',@m_quality_criterion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_quality_criterion,207,'design:qualityCriterion:publish','design:qualityCriterion:publish',@m_quality_criterion,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_product_category,50,'product:category:print','product:category:print',@m_product_category,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','模拟同步分类',3,@m_product_category,51,'product:category:sync','product:category:sync',@m_product_category,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','模拟发送分类',3,@m_product_category,52,'product:category:send','product:category:send',@m_product_category,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_product_style,50,'product:style:print','product:style:print',@m_product_style,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_product_brand,50,'product:brand:print','product:brand:print',@m_product_brand,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','模拟同步品牌',3,@m_product_brand,51,'product:brand:sync','product:brand:sync',@m_product_brand,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_product_color,50,'product:color:print','product:color:print',@m_product_color,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','模拟同步颜色',3,@m_product_color,51,'product:color:sync','product:color:sync',@m_product_color,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','模拟发送颜色',3,@m_product_color,52,'product:color:send','product:color:send',@m_product_color,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','模拟发送分类',3,@m_product_color,53,'product:color:sendCategory','product:color:sendCategory',@m_product_color,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_product_size_group,50,'product:sizeGroup:print','product:sizeGroup:print',@m_product_size_group,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','模拟发送尺码组',3,@m_product_size_group,51,'product:sizeGroup:send','product:sizeGroup:send',@m_product_size_group,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','模拟发送尺码',3,@m_product_size_group,52,'product:sizeGroup:sendSize','product:sizeGroup:sendSize',@m_product_size_group,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_basic_currency,50,'basic:currency:print','basic:currency:print',@m_basic_currency,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_basic_country,50,'basic:country:print','basic:country:print',@m_basic_country,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_basic_company,50,'basic:company:print','basic:company:print',@m_basic_company,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_basic_transport,50,'basic:transport:print','basic:transport:print',@m_basic_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_basic_warehouse_rule,50,'basic:warehouseRule:print','basic:warehouseRule:print',@m_basic_warehouse_rule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_basic_delivery_category,50,'basic:deliverycategory:print','basic:deliverycategory:print',@m_basic_delivery_category,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_basic_delivery_company,50,'basic:deliverycompany:print','basic:deliverycompany:print',@m_basic_delivery_company,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_basic_covenant,50,'basic:covenant:print','basic:covenant:print',@m_basic_covenant,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_basic_bank_account,50,'basic:bankaccount:print','basic:bankaccount:print',@m_basic_bank_account,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_product_standard,50,'product:standard:print','product:standard:print',@m_product_standard,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_fabric_purchase,50,'order:fabricpurchase:print','order:fabricpurchase:print',@m_fabric_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_accessory_purchase,50,'order:accessorypurchase:print','order:accessorypurchase:print',@m_accessory_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_fabric_requisition,50,'order:fabricrequisition:print','order:fabricrequisition:print',@m_fabric_requisition,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_fabric_requisition,51,'order:fabricrequisition:submit','order:fabricrequisition:submit',@m_fabric_requisition,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回提交',3,@m_fabric_requisition,52,'order:fabricrequisition:withdraw','order:fabricrequisition:withdraw',@m_fabric_requisition,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财审',3,@m_fabric_requisition,53,'order:fabricrequisition:finance','order:fabricrequisition:finance',@m_fabric_requisition,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反财审',3,@m_fabric_requisition,54,'order:fabricrequisition:unfinance','order:fabricrequisition:unfinance',@m_fabric_requisition,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_accessory_requisition,50,'order:accessoryrequisition:print','order:accessoryrequisition:print',@m_accessory_requisition,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_accessory_requisition,51,'order:accessoryrequisition:submit','order:accessoryrequisition:submit',@m_accessory_requisition,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回提交',3,@m_accessory_requisition,52,'order:accessoryrequisition:withdraw','order:accessoryrequisition:withdraw',@m_accessory_requisition,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财审',3,@m_accessory_requisition,53,'order:accessoryrequisition:finance','order:accessoryrequisition:finance',@m_accessory_requisition,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反财审',3,@m_accessory_requisition,54,'order:accessoryrequisition:unfinance','order:accessoryrequisition:unfinance',@m_accessory_requisition,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_receipt,50,'supply:receipt:print','supply:receipt:print',@m_supply_receipt,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_quality,50,'supply:quality:print','supply:quality:print',@m_supply_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_fabric_quality,50,'supply:fabricquality:print','supply:fabricquality:print',@m_supply_fabric_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转短码盘点',3,@m_supply_fabric_quality,51,'supply:fabricquality:shortageCount','supply:fabricquality:shortageCount',@m_supply_fabric_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_accessory_quality,50,'supply:accessoryquality:print','supply:accessoryquality:print',@m_supply_accessory_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_inbound,50,'supply:inbound:print','supply:inbound:print',@m_supply_inbound,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','强制审批入库',3,@m_supply_inbound,51,'supply:inbound:forceApprove','supply:inbound:forceApprove',@m_supply_inbound,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','入库财审',3,@m_supply_inbound,52,'supply:inbound:financeApprove','supply:inbound:financeApprove',@m_supply_inbound,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销入库财审',3,@m_supply_inbound,53,'supply:inbound:financeReverse','supply:inbound:financeReverse',@m_supply_inbound,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_reject,50,'supply:reject:print','supply:reject:print',@m_supply_reject,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_return,50,'supply:return:print','supply:return:print',@m_supply_return,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_hold,50,'supply:hold:print','supply:hold:print',@m_supply_hold,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_transit,50,'supply:transit:print','supply:transit:print',@m_supply_transit,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_issue,50,'supply:issue:print','supply:issue:print',@m_supply_issue,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_extra,50,'supply:extra:print','supply:extra:print',@m_supply_extra,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_refund,50,'supply:refund:print','supply:refund:print',@m_supply_refund,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_bom,50,'supply:bom:print','supply:bom:print',@m_supply_bom,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_substitute,50,'supply:substitute:print','supply:substitute:print',@m_supply_substitute,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_rate,50,'supply:rate:print','supply:rate:print',@m_supply_rate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_progress,50,'supply:progress:print','supply:progress:print',@m_supply_progress,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_outsource,50,'supply:outsource:print','supply:outsource:print',@m_supply_outsource,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_accept,50,'supply:accept:print','supply:accept:print',@m_supply_accept,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_settlement,50,'supply:settlement:print','supply:settlement:print',@m_supply_settlement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_supply_payment,50,'supply:payment:print','supply:payment:print',@m_supply_payment,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_material_pricing,50,'material:pricing:print','material:pricing:print',@m_material_pricing,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_quality_plan,50,'quality:plan:print','quality:plan:print',@m_quality_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_sample_quote,50,'sample:quote:print','sample:quote:print',@m_sample_quote,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财审',3,@m_sample_quote,51,'sample:quote:finance','sample:quote:finance',@m_sample_quote,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_sample_quote,52,'sample:quote:unfinance','sample:quote:unfinance',@m_sample_quote,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','报价签名',3,@m_sample_quote,53,'sample:quote:sign','sample:quote:sign',@m_sample_quote,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销签名',3,@m_sample_quote,54,'sample:quote:unsign','sample:quote:unsign',@m_sample_quote,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','重算料价',3,@m_sample_quote,55,'sample:quote:reprice','sample:quote:reprice',@m_sample_quote,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','复制工序',3,@m_sample_quote,56,'sample:quote:copyCrafts','sample:quote:copyCrafts',@m_sample_quote,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_sample_schedule,50,'sample:schedule:print','sample:schedule:print',@m_sample_schedule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_sample_loan,50,'sample:loan:print','sample:loan:print',@m_sample_loan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','借还库存过账',3,@m_sample_loan,51,'sample:loan:stockPost','sample:loan:stockPost',@m_sample_loan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','借出库存冲销',3,@m_sample_loan,52,'sample:loan:stockReverse','sample:loan:stockReverse',@m_sample_loan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_sample_capacity,50,'sample:capacity:print','sample:capacity:print',@m_sample_capacity,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_sample_wage,50,'sample:wage:print','sample:wage:print',@m_sample_wage,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生产单批量转工资',3,@m_sample_wage,51,'sample:wage:batch','sample:wage:batch',@m_sample_wage,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_buy,50,'cooperation:buy:print','cooperation:buy:print',@m_cooperation_buy,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_buyreturn,50,'cooperation:buyreturn:print','cooperation:buyreturn:print',@m_cooperation_buyreturn,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_process,50,'cooperation:process:print','cooperation:process:print',@m_cooperation_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_fabricpick,50,'cooperation:fabricpick:print','cooperation:fabricpick:print',@m_cooperation_fabricpick,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_accessorypick,50,'cooperation:accessorypick:print','cooperation:accessorypick:print',@m_cooperation_accessorypick,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_processreturn,50,'cooperation:processreturn:print','cooperation:processreturn:print',@m_cooperation_processreturn,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_settle,50,'cooperation:settle:print','cooperation:settle:print',@m_cooperation_settle,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结算复核',3,@m_cooperation_settle,51,'cooperation:settle:settlement','cooperation:settle:settlement',@m_cooperation_settle,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成核销扣费',3,@m_cooperation_settle,52,'cooperation:settle:generateFee','cooperation:settle:generateFee',@m_cooperation_settle,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结算调整',3,@m_cooperation_settle,53,'cooperation:settle:adjustSettlement','cooperation:settle:adjustSettlement',@m_cooperation_settle,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结算财审',3,@m_cooperation_settle,54,'cooperation:settle:reviewSettlement','cooperation:settle:reviewSettlement',@m_cooperation_settle,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销结算财审',3,@m_cooperation_settle,55,'cooperation:settle:unreviewSettlement','cooperation:settle:unreviewSettlement',@m_cooperation_settle,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','内部支付登记',3,@m_cooperation_settle,56,'cooperation:settle:paySettlement','cooperation:settle:paySettlement',@m_cooperation_settle,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销内部支付',3,@m_cooperation_settle,57,'cooperation:settle:reversePayment','cooperation:settle:reversePayment',@m_cooperation_settle,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','取消结算调整',3,@m_cooperation_settle,58,'cooperation:settle:cancelSettlement','cooperation:settle:cancelSettlement',@m_cooperation_settle,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_material,50,'cooperation:material:print','cooperation:material:print',@m_cooperation_material,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_fabricissue,50,'cooperation:fabricissue:print','cooperation:fabricissue:print',@m_cooperation_fabricissue,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_accessoryissue,50,'cooperation:accessoryissue:print','cooperation:accessoryissue:print',@m_cooperation_accessoryissue,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_fabricin,50,'cooperation:fabricin:print','cooperation:fabricin:print',@m_cooperation_fabricin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_accessoryin,50,'cooperation:accessoryin:print','cooperation:accessoryin:print',@m_cooperation_accessoryin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_refund,50,'cooperation:refund:print','cooperation:refund:print',@m_cooperation_refund,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_cooperation_consume,50,'cooperation:consume:print','cooperation:consume:print',@m_cooperation_consume,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_transfer,50,'stock:transfer:print','stock:transfer:print',@m_stock_transfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','面料调拨',3,@m_stock_transfer,51,'stock:transfer:fabric','stock:transfer:fabric',@m_stock_transfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','辅料调拨',3,@m_stock_transfer,52,'stock:transfer:accessory','stock:transfer:accessory',@m_stock_transfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','色系记录',3,@m_stock_transfer,53,'stock:transfer:color','stock:transfer:color',@m_stock_transfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量换色规',3,@m_stock_transfer,54,'stock:transfer:reclassify','stock:transfer:reclassify',@m_stock_transfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','同仓变更批次',3,@m_stock_transfer,55,'stock:transfer:rebatch','stock:transfer:rebatch',@m_stock_transfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','解锁跟单库存',3,@m_stock_transfer,56,'stock:transfer:release','stock:transfer:release',@m_stock_transfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','回退跟单解锁',3,@m_stock_transfer,57,'stock:transfer:restore','stock:transfer:restore',@m_stock_transfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','条码调拨',3,@m_stock_transfer,58,'stock:transfer:scan','stock:transfer:scan',@m_stock_transfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','强制审核',3,@m_stock_transfer,59,'stock:transfer:forceapprove','stock:transfer:forceapprove',@m_stock_transfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_adjust,50,'stock:adjust:print','stock:adjust:print',@m_stock_adjust,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_otherin,50,'stock:otherin:print','stock:otherin:print',@m_stock_otherin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','期初条码建账',3,@m_stock_otherin,51,'stock:otherin:opening','stock:otherin:opening',@m_stock_otherin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','停用条码',3,@m_stock_otherin,52,'stock:otherin:stopcode','stock:otherin:stopcode',@m_stock_otherin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启用条码',3,@m_stock_otherin,53,'stock:otherin:startcode','stock:otherin:startcode',@m_stock_otherin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_otherout,50,'stock:otherout:print','stock:otherout:print',@m_stock_otherout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_roll,50,'stock:roll:print','stock:roll:print',@m_stock_roll,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','停用条码',3,@m_stock_roll,51,'stock:roll:stopcode','stock:roll:stopcode',@m_stock_roll,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启用条码',3,@m_stock_roll,52,'stock:roll:startcode','stock:roll:startcode',@m_stock_roll,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_safety,50,'stock:safety:print','stock:safety:print',@m_stock_safety,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_salereturn,50,'stock:salereturn:print','stock:salereturn:print',@m_stock_salereturn,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_finance_receivablestatement,50,'finance:receivablestatement:print','finance:receivablestatement:print',@m_finance_receivablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财务驳回',3,@m_finance_receivablestatement,51,'finance:receivablestatement:reject','finance:receivablestatement:reject',@m_finance_receivablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量财审',3,@m_finance_receivablestatement,52,'finance:receivablestatement:financeApprove','finance:receivablestatement:financeApprove',@m_finance_receivablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_finance_receivablestatement,53,'finance:receivablestatement:financeRevoke','finance:receivablestatement:financeRevoke',@m_finance_receivablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量开票登记',3,@m_finance_receivablestatement,54,'finance:receivablestatement:invoice','finance:receivablestatement:invoice',@m_finance_receivablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发票审核',3,@m_finance_receivablestatement,55,'finance:receivablestatement:invoiceApprove','finance:receivablestatement:invoiceApprove',@m_finance_receivablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销发票审核',3,@m_finance_receivablestatement,56,'finance:receivablestatement:invoiceRevoke','finance:receivablestatement:invoiceRevoke',@m_finance_receivablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销开票登记',3,@m_finance_receivablestatement,57,'finance:receivablestatement:invoiceClear','finance:receivablestatement:invoiceClear',@m_finance_receivablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按来源组单',3,@m_finance_receivablestatement,58,'finance:receivablestatement:group','finance:receivablestatement:group',@m_finance_receivablestatement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_finance_receipt,50,'finance:receipt:print','finance:receipt:print',@m_finance_receipt,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财务驳回',3,@m_finance_receipt,51,'finance:receipt:reject','finance:receipt:reject',@m_finance_receipt,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量财审',3,@m_finance_receipt,52,'finance:receipt:financeApprove','finance:receipt:financeApprove',@m_finance_receipt,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_finance_receipt,53,'finance:receipt:financeRevoke','finance:receipt:financeRevoke',@m_finance_receipt,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_finance_payableopening,50,'finance:payableopening:print','finance:payableopening:print',@m_finance_payableopening,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_finance_receivableopening,50,'finance:receivableopening:print','finance:receivableopening:print',@m_finance_receivableopening,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_finance_advance,50,'finance:advance:print','finance:advance:print',@m_finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财务驳回',3,@m_finance_advance,51,'finance:advance:reject','finance:advance:reject',@m_finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量财审',3,@m_finance_advance,52,'finance:advance:financeApprove','finance:advance:financeApprove',@m_finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_finance_advance,53,'finance:advance:financeRevoke','finance:advance:financeRevoke',@m_finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量开票登记',3,@m_finance_advance,54,'finance:advance:invoice','finance:advance:invoice',@m_finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发票审核',3,@m_finance_advance,55,'finance:advance:invoiceApprove','finance:advance:invoiceApprove',@m_finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销发票审核',3,@m_finance_advance,56,'finance:advance:invoiceRevoke','finance:advance:invoiceRevoke',@m_finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销开票登记',3,@m_finance_advance,57,'finance:advance:invoiceClear','finance:advance:invoiceClear',@m_finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','待预收查询',3,@m_finance_advance,58,'finance:advance:pool','finance:advance:pool',@m_finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','从销售合同生成预收',3,@m_finance_advance,59,'finance:advance:generate','finance:advance:generate',@m_finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','关闭待预收',3,@m_finance_advance,60,'finance:advance:closePool','finance:advance:closePool',@m_finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','恢复待预收',3,@m_finance_advance,61,'finance:advance:reopenPool','finance:advance:reopenPool',@m_finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_finance_receivableadjust,50,'finance:receivableadjust:print','finance:receivableadjust:print',@m_finance_receivableadjust,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_material_overage_control,50,'material:control:print','material:control:print',@m_material_overage_control,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_RECEIVABLEEXPENSE','应收异常费用单',2,@m_finance_receivable_root,200,'/business/finance/receivableexpense/list','/business/finance/receivableexpense/list.vue','AccountBookOutlined',1,1,1);
SET @m_finance_receivableexpense = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_finance_receivableexpense,1,'finance:receivableexpense:print','finance:receivableexpense:print',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_finance_receivableexpense,2,'finance:receivableexpense:query','finance:receivableexpense:query',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_finance_receivableexpense,3,'finance:receivableexpense:add','finance:receivableexpense:add',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_finance_receivableexpense,4,'finance:receivableexpense:update','finance:receivableexpense:update',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_finance_receivableexpense,5,'finance:receivableexpense:approve','finance:receivableexpense:approve',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@m_finance_receivableexpense,6,'finance:receivableexpense:unapprove','finance:receivableexpense:unapprove',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@m_finance_receivableexpense,7,'finance:receivableexpense:post','finance:receivableexpense:post',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_finance_receivableexpense,8,'finance:receivableexpense:reverse','finance:receivableexpense:reverse',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_finance_receivableexpense,9,'finance:receivableexpense:void','finance:receivableexpense:void',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@m_finance_receivableexpense,10,'finance:receivableexpense:import','finance:receivableexpense:import',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_finance_receivableexpense,11,'finance:receivableexpense:export','finance:receivableexpense:export',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询核销',3,@m_finance_receivableexpense,12,'finance:receivableexpense:matchQuery','finance:receivableexpense:matchQuery',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财务驳回',3,@m_finance_receivableexpense,13,'finance:receivableexpense:reject','finance:receivableexpense:reject',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量财审',3,@m_finance_receivableexpense,14,'finance:receivableexpense:financeApprove','finance:receivableexpense:financeApprove',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销财审',3,@m_finance_receivableexpense,15,'finance:receivableexpense:financeRevoke','finance:receivableexpense:financeRevoke',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_finance_receivableexpense,200,'design:financeReceivableexpense:edit','design:financeReceivableexpense:edit',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_finance_receivableexpense,201,'design:financeReceivableexpense:fields','design:financeReceivableexpense:fields',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_finance_receivableexpense,202,'design:financeReceivableexpense:layout','design:financeReceivableexpense:layout',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_finance_receivableexpense,203,'design:financeReceivableexpense:required','design:financeReceivableexpense:required',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_finance_receivableexpense,204,'design:financeReceivableexpense:buttons','design:financeReceivableexpense:buttons',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_finance_receivableexpense,205,'design:financeReceivableexpense:rows','design:financeReceivableexpense:rows',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_finance_receivableexpense,206,'design:financeReceivableexpense:remove','design:financeReceivableexpense:remove',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_finance_receivableexpense,207,'design:financeReceivableexpense:publish','design:financeReceivableexpense:publish',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@m_finance_receivableexpense,208,'design:financeReceivableexpense:webhook','design:financeReceivableexpense:webhook',@m_finance_receivableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_CONSUMECOUNT','易耗品盘点单',2,@m_material_stock_root,300,'/business/stock/consumecount/list','/business/stock/consumecount/list.vue','ContainerOutlined',1,1,1);
SET @m_stock_consumecount = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_consumecount,1,'stock:consumecount:print','stock:consumecount:print',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_consumecount,2,'stock:consumecount:query','stock:consumecount:query',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_stock_consumecount,3,'stock:consumecount:add','stock:consumecount:add',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@m_stock_consumecount,4,'stock:consumecount:update','stock:consumecount:update',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_stock_consumecount,5,'stock:consumecount:delete','stock:consumecount:delete',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_stock_consumecount,6,'stock:consumecount:approve','stock:consumecount:approve',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@m_stock_consumecount,7,'stock:consumecount:unapprove','stock:consumecount:unapprove',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_stock_consumecount,8,'stock:consumecount:void','stock:consumecount:void',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@m_stock_consumecount,9,'stock:consumecount:import','stock:consumecount:import',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_stock_consumecount,10,'stock:consumecount:export','stock:consumecount:export',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@m_stock_consumecount,11,'stock:consumecount:post','stock:consumecount:post',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_stock_consumecount,12,'stock:consumecount:reverse','stock:consumecount:reverse',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_consumecount,200,'design:stockConsumecount:edit','design:stockConsumecount:edit',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_consumecount,201,'design:stockConsumecount:fields','design:stockConsumecount:fields',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_consumecount,202,'design:stockConsumecount:layout','design:stockConsumecount:layout',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_consumecount,203,'design:stockConsumecount:required','design:stockConsumecount:required',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_consumecount,204,'design:stockConsumecount:buttons','design:stockConsumecount:buttons',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_stock_consumecount,205,'design:stockConsumecount:rows','design:stockConsumecount:rows',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_consumecount,206,'design:stockConsumecount:remove','design:stockConsumecount:remove',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_consumecount,207,'design:stockConsumecount:publish','design:stockConsumecount:publish',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@m_stock_consumecount,208,'design:stockConsumecount:webhook','design:stockConsumecount:webhook',@m_stock_consumecount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_CONSUMEIN','易耗品入库单',2,@m_material_stock_root,270,'/business/stock/consumein/list','/business/stock/consumein/list.vue','ContainerOutlined',1,1,1);
SET @m_stock_consumein = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_consumein,1,'stock:consumein:print','stock:consumein:print',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_consumein,2,'stock:consumein:query','stock:consumein:query',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_stock_consumein,3,'stock:consumein:add','stock:consumein:add',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@m_stock_consumein,4,'stock:consumein:update','stock:consumein:update',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_stock_consumein,5,'stock:consumein:delete','stock:consumein:delete',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_stock_consumein,6,'stock:consumein:approve','stock:consumein:approve',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@m_stock_consumein,7,'stock:consumein:unapprove','stock:consumein:unapprove',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_stock_consumein,8,'stock:consumein:void','stock:consumein:void',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@m_stock_consumein,9,'stock:consumein:import','stock:consumein:import',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_stock_consumein,10,'stock:consumein:export','stock:consumein:export',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@m_stock_consumein,11,'stock:consumein:post','stock:consumein:post',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_stock_consumein,12,'stock:consumein:reverse','stock:consumein:reverse',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_consumein,200,'design:stockConsumein:edit','design:stockConsumein:edit',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_consumein,201,'design:stockConsumein:fields','design:stockConsumein:fields',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_consumein,202,'design:stockConsumein:layout','design:stockConsumein:layout',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_consumein,203,'design:stockConsumein:required','design:stockConsumein:required',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_consumein,204,'design:stockConsumein:buttons','design:stockConsumein:buttons',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_stock_consumein,205,'design:stockConsumein:rows','design:stockConsumein:rows',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_consumein,206,'design:stockConsumein:remove','design:stockConsumein:remove',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_consumein,207,'design:stockConsumein:publish','design:stockConsumein:publish',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@m_stock_consumein,208,'design:stockConsumein:webhook','design:stockConsumein:webhook',@m_stock_consumein,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_CONSUMEOUT','易耗品出库单',2,@m_material_stock_root,280,'/business/stock/consumeout/list','/business/stock/consumeout/list.vue','ContainerOutlined',1,1,1);
SET @m_stock_consumeout = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_consumeout,1,'stock:consumeout:print','stock:consumeout:print',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_consumeout,2,'stock:consumeout:query','stock:consumeout:query',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_stock_consumeout,3,'stock:consumeout:add','stock:consumeout:add',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@m_stock_consumeout,4,'stock:consumeout:update','stock:consumeout:update',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_stock_consumeout,5,'stock:consumeout:delete','stock:consumeout:delete',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_stock_consumeout,6,'stock:consumeout:approve','stock:consumeout:approve',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@m_stock_consumeout,7,'stock:consumeout:unapprove','stock:consumeout:unapprove',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_stock_consumeout,8,'stock:consumeout:void','stock:consumeout:void',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@m_stock_consumeout,9,'stock:consumeout:import','stock:consumeout:import',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_stock_consumeout,10,'stock:consumeout:export','stock:consumeout:export',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@m_stock_consumeout,11,'stock:consumeout:post','stock:consumeout:post',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_stock_consumeout,12,'stock:consumeout:reverse','stock:consumeout:reverse',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_consumeout,200,'design:stockConsumeout:edit','design:stockConsumeout:edit',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_consumeout,201,'design:stockConsumeout:fields','design:stockConsumeout:fields',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_consumeout,202,'design:stockConsumeout:layout','design:stockConsumeout:layout',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_consumeout,203,'design:stockConsumeout:required','design:stockConsumeout:required',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_consumeout,204,'design:stockConsumeout:buttons','design:stockConsumeout:buttons',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_stock_consumeout,205,'design:stockConsumeout:rows','design:stockConsumeout:rows',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_consumeout,206,'design:stockConsumeout:remove','design:stockConsumeout:remove',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_consumeout,207,'design:stockConsumeout:publish','design:stockConsumeout:publish',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@m_stock_consumeout,208,'design:stockConsumeout:webhook','design:stockConsumeout:webhook',@m_stock_consumeout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_CONSUMETRANSFER','易耗品调拨单',2,@m_material_stock_root,290,'/business/stock/consumetransfer/list','/business/stock/consumetransfer/list.vue','ContainerOutlined',1,1,1);
SET @m_stock_consumetransfer = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_consumetransfer,1,'stock:consumetransfer:print','stock:consumetransfer:print',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_consumetransfer,2,'stock:consumetransfer:query','stock:consumetransfer:query',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_stock_consumetransfer,3,'stock:consumetransfer:add','stock:consumetransfer:add',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@m_stock_consumetransfer,4,'stock:consumetransfer:update','stock:consumetransfer:update',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_stock_consumetransfer,5,'stock:consumetransfer:delete','stock:consumetransfer:delete',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_stock_consumetransfer,6,'stock:consumetransfer:approve','stock:consumetransfer:approve',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@m_stock_consumetransfer,7,'stock:consumetransfer:unapprove','stock:consumetransfer:unapprove',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_stock_consumetransfer,8,'stock:consumetransfer:void','stock:consumetransfer:void',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@m_stock_consumetransfer,9,'stock:consumetransfer:import','stock:consumetransfer:import',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_stock_consumetransfer,10,'stock:consumetransfer:export','stock:consumetransfer:export',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@m_stock_consumetransfer,11,'stock:consumetransfer:post','stock:consumetransfer:post',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_stock_consumetransfer,12,'stock:consumetransfer:reverse','stock:consumetransfer:reverse',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_consumetransfer,200,'design:stockConsumetransfer:edit','design:stockConsumetransfer:edit',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_consumetransfer,201,'design:stockConsumetransfer:fields','design:stockConsumetransfer:fields',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_consumetransfer,202,'design:stockConsumetransfer:layout','design:stockConsumetransfer:layout',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_consumetransfer,203,'design:stockConsumetransfer:required','design:stockConsumetransfer:required',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_consumetransfer,204,'design:stockConsumetransfer:buttons','design:stockConsumetransfer:buttons',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_stock_consumetransfer,205,'design:stockConsumetransfer:rows','design:stockConsumetransfer:rows',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_consumetransfer,206,'design:stockConsumetransfer:remove','design:stockConsumetransfer:remove',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_consumetransfer,207,'design:stockConsumetransfer:publish','design:stockConsumetransfer:publish',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@m_stock_consumetransfer,208,'design:stockConsumetransfer:webhook','design:stockConsumetransfer:webhook',@m_stock_consumetransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_TOOLCOUNT','工具盘点单',2,@m_material_stock_root,260,'/business/stock/toolcount/list','/business/stock/toolcount/list.vue','ContainerOutlined',1,1,1);
SET @m_stock_toolcount = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_toolcount,1,'stock:toolcount:print','stock:toolcount:print',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_toolcount,2,'stock:toolcount:query','stock:toolcount:query',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_stock_toolcount,3,'stock:toolcount:add','stock:toolcount:add',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@m_stock_toolcount,4,'stock:toolcount:update','stock:toolcount:update',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_stock_toolcount,5,'stock:toolcount:delete','stock:toolcount:delete',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_stock_toolcount,6,'stock:toolcount:approve','stock:toolcount:approve',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@m_stock_toolcount,7,'stock:toolcount:unapprove','stock:toolcount:unapprove',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_stock_toolcount,8,'stock:toolcount:void','stock:toolcount:void',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@m_stock_toolcount,9,'stock:toolcount:import','stock:toolcount:import',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_stock_toolcount,10,'stock:toolcount:export','stock:toolcount:export',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@m_stock_toolcount,11,'stock:toolcount:post','stock:toolcount:post',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_stock_toolcount,12,'stock:toolcount:reverse','stock:toolcount:reverse',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_toolcount,200,'design:stockToolcount:edit','design:stockToolcount:edit',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_toolcount,201,'design:stockToolcount:fields','design:stockToolcount:fields',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_toolcount,202,'design:stockToolcount:layout','design:stockToolcount:layout',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_toolcount,203,'design:stockToolcount:required','design:stockToolcount:required',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_toolcount,204,'design:stockToolcount:buttons','design:stockToolcount:buttons',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_stock_toolcount,205,'design:stockToolcount:rows','design:stockToolcount:rows',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_toolcount,206,'design:stockToolcount:remove','design:stockToolcount:remove',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_toolcount,207,'design:stockToolcount:publish','design:stockToolcount:publish',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@m_stock_toolcount,208,'design:stockToolcount:webhook','design:stockToolcount:webhook',@m_stock_toolcount,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_TOOLIN','工具入库单',2,@m_material_stock_root,230,'/business/stock/toolin/list','/business/stock/toolin/list.vue','ContainerOutlined',1,1,1);
SET @m_stock_toolin = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_toolin,1,'stock:toolin:print','stock:toolin:print',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_toolin,2,'stock:toolin:query','stock:toolin:query',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_stock_toolin,3,'stock:toolin:add','stock:toolin:add',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@m_stock_toolin,4,'stock:toolin:update','stock:toolin:update',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_stock_toolin,5,'stock:toolin:delete','stock:toolin:delete',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_stock_toolin,6,'stock:toolin:approve','stock:toolin:approve',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@m_stock_toolin,7,'stock:toolin:unapprove','stock:toolin:unapprove',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_stock_toolin,8,'stock:toolin:void','stock:toolin:void',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@m_stock_toolin,9,'stock:toolin:import','stock:toolin:import',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_stock_toolin,10,'stock:toolin:export','stock:toolin:export',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@m_stock_toolin,11,'stock:toolin:post','stock:toolin:post',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_stock_toolin,12,'stock:toolin:reverse','stock:toolin:reverse',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_toolin,200,'design:stockToolin:edit','design:stockToolin:edit',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_toolin,201,'design:stockToolin:fields','design:stockToolin:fields',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_toolin,202,'design:stockToolin:layout','design:stockToolin:layout',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_toolin,203,'design:stockToolin:required','design:stockToolin:required',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_toolin,204,'design:stockToolin:buttons','design:stockToolin:buttons',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_stock_toolin,205,'design:stockToolin:rows','design:stockToolin:rows',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_toolin,206,'design:stockToolin:remove','design:stockToolin:remove',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_toolin,207,'design:stockToolin:publish','design:stockToolin:publish',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@m_stock_toolin,208,'design:stockToolin:webhook','design:stockToolin:webhook',@m_stock_toolin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_TOOLOUT','工具出库单',2,@m_material_stock_root,240,'/business/stock/toolout/list','/business/stock/toolout/list.vue','ContainerOutlined',1,1,1);
SET @m_stock_toolout = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_toolout,1,'stock:toolout:print','stock:toolout:print',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_toolout,2,'stock:toolout:query','stock:toolout:query',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_stock_toolout,3,'stock:toolout:add','stock:toolout:add',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@m_stock_toolout,4,'stock:toolout:update','stock:toolout:update',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_stock_toolout,5,'stock:toolout:delete','stock:toolout:delete',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_stock_toolout,6,'stock:toolout:approve','stock:toolout:approve',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@m_stock_toolout,7,'stock:toolout:unapprove','stock:toolout:unapprove',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_stock_toolout,8,'stock:toolout:void','stock:toolout:void',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@m_stock_toolout,9,'stock:toolout:import','stock:toolout:import',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_stock_toolout,10,'stock:toolout:export','stock:toolout:export',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@m_stock_toolout,11,'stock:toolout:post','stock:toolout:post',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_stock_toolout,12,'stock:toolout:reverse','stock:toolout:reverse',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_toolout,200,'design:stockToolout:edit','design:stockToolout:edit',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_toolout,201,'design:stockToolout:fields','design:stockToolout:fields',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_toolout,202,'design:stockToolout:layout','design:stockToolout:layout',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_toolout,203,'design:stockToolout:required','design:stockToolout:required',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_toolout,204,'design:stockToolout:buttons','design:stockToolout:buttons',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_stock_toolout,205,'design:stockToolout:rows','design:stockToolout:rows',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_toolout,206,'design:stockToolout:remove','design:stockToolout:remove',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_toolout,207,'design:stockToolout:publish','design:stockToolout:publish',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@m_stock_toolout,208,'design:stockToolout:webhook','design:stockToolout:webhook',@m_stock_toolout,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_TOOLTRANSFER','工具调拨单',2,@m_material_stock_root,250,'/business/stock/tooltransfer/list','/business/stock/tooltransfer/list.vue','ContainerOutlined',1,1,1);
SET @m_stock_tooltransfer = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_stock_tooltransfer,1,'stock:tooltransfer:print','stock:tooltransfer:print',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_tooltransfer,2,'stock:tooltransfer:query','stock:tooltransfer:query',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_stock_tooltransfer,3,'stock:tooltransfer:add','stock:tooltransfer:add',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@m_stock_tooltransfer,4,'stock:tooltransfer:update','stock:tooltransfer:update',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_stock_tooltransfer,5,'stock:tooltransfer:delete','stock:tooltransfer:delete',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_stock_tooltransfer,6,'stock:tooltransfer:approve','stock:tooltransfer:approve',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@m_stock_tooltransfer,7,'stock:tooltransfer:unapprove','stock:tooltransfer:unapprove',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_stock_tooltransfer,8,'stock:tooltransfer:void','stock:tooltransfer:void',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@m_stock_tooltransfer,9,'stock:tooltransfer:import','stock:tooltransfer:import',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_stock_tooltransfer,10,'stock:tooltransfer:export','stock:tooltransfer:export',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@m_stock_tooltransfer,11,'stock:tooltransfer:post','stock:tooltransfer:post',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@m_stock_tooltransfer,12,'stock:tooltransfer:reverse','stock:tooltransfer:reverse',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_tooltransfer,200,'design:stockTooltransfer:edit','design:stockTooltransfer:edit',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_tooltransfer,201,'design:stockTooltransfer:fields','design:stockTooltransfer:fields',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_tooltransfer,202,'design:stockTooltransfer:layout','design:stockTooltransfer:layout',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_tooltransfer,203,'design:stockTooltransfer:required','design:stockTooltransfer:required',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_tooltransfer,204,'design:stockTooltransfer:buttons','design:stockTooltransfer:buttons',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_stock_tooltransfer,205,'design:stockTooltransfer:rows','design:stockTooltransfer:rows',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_tooltransfer,206,'design:stockTooltransfer:remove','design:stockTooltransfer:remove',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_tooltransfer,207,'design:stockTooltransfer:publish','design:stockTooltransfer:publish',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@m_stock_tooltransfer,208,'design:stockTooltransfer:webhook','design:stockTooltransfer:webhook',@m_stock_tooltransfer,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PRINT_WORKBENCH','打印工作台',2,@m_data_center_root,200,'/business/print/workbench/list','/business/print/workbench/list.vue','PrinterOutlined',1,1,1);
SET @m_print_workbench = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_print_workbench,1,'print:workbench:query','print:workbench:query',@m_print_workbench,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'DESIGN_TASK','设计师任务',2,@m_development_root,200,'/business/project/design/list','/business/project/design/list.vue','FormOutlined',1,1,1);
SET @m_design_task = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_design_task,1,'project:design:query','project:design:query',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_design_task,2,'project:design:add','project:design:add',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_design_task,3,'project:design:update','project:design:update',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_design_task,4,'project:design:submit','project:design:submit',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_design_task,5,'project:design:withdraw','project:design:withdraw',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_design_task,6,'project:design:approve','project:design:approve',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','驳回',3,@m_design_task,7,'project:design:reject','project:design:reject',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_design_task,8,'project:design:revoke','project:design:revoke',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成款号',3,@m_design_task,9,'project:design:item','project:design:item',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成样品订单',3,@m_design_task,10,'project:design:transfer','project:design:transfer',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销转单',3,@m_design_task,11,'project:design:reverse','project:design:reverse',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','完成打样',3,@m_design_task,12,'project:design:finish','project:design:finish',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','样衣评审',3,@m_design_task,13,'project:design:review','project:design:review',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_design_task,14,'project:design:cancel','project:design:cancel',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_design_task,15,'project:design:export','project:design:export',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入动态明细',3,@m_design_task,16,'project:design:import','project:design:import',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_design_task,200,'design:designTask:edit','design:designTask:edit',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_design_task,201,'design:designTask:fields','design:designTask:fields',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_design_task,202,'design:designTask:layout','design:designTask:layout',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_design_task,203,'design:designTask:required','design:designTask:required',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_design_task,204,'design:designTask:buttons','design:designTask:buttons',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_design_task,205,'design:designTask:rows','design:designTask:rows',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_design_task,206,'design:designTask:remove','design:designTask:remove',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_design_task,207,'design:designTask:publish','design:designTask:publish',@m_design_task,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'BID_PROJECT','招投标项目',2,@m_development_root,210,'/business/project/bid/list','/business/project/bid/list.vue','ProjectOutlined',1,1,1);
SET @m_bid_project = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_bid_project,1,'project:bid:query','project:bid:query',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_bid_project,2,'project:bid:add','project:bid:add',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_bid_project,3,'project:bid:update','project:bid:update',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_bid_project,4,'project:bid:submit','project:bid:submit',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_bid_project,5,'project:bid:withdraw','project:bid:withdraw',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_bid_project,6,'project:bid:approve','project:bid:approve',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','驳回',3,@m_bid_project,7,'project:bid:reject','project:bid:reject',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_bid_project,8,'project:bid:revoke','project:bid:revoke',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成款号',3,@m_bid_project,9,'project:bid:item','project:bid:item',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成报价单',3,@m_bid_project,10,'project:bid:transfer','project:bid:transfer',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销转单',3,@m_bid_project,11,'project:bid:reverse','project:bid:reverse',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','确认投标',3,@m_bid_project,12,'project:bid:confirm','project:bid:confirm',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','登记结果',3,@m_bid_project,13,'project:bid:award','project:bid:award',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','归档',3,@m_bid_project,14,'project:bid:archive','project:bid:archive',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销归档',3,@m_bid_project,15,'project:bid:unarchive','project:bid:unarchive',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_bid_project,16,'project:bid:cancel','project:bid:cancel',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_bid_project,17,'project:bid:export','project:bid:export',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入动态明细',3,@m_bid_project,18,'project:bid:import','project:bid:import',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_bid_project,200,'design:bidProject:edit','design:bidProject:edit',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_bid_project,201,'design:bidProject:fields','design:bidProject:fields',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_bid_project,202,'design:bidProject:layout','design:bidProject:layout',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_bid_project,203,'design:bidProject:required','design:bidProject:required',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_bid_project,204,'design:bidProject:buttons','design:bidProject:buttons',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_bid_project,205,'design:bidProject:rows','design:bidProject:rows',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_bid_project,206,'design:bidProject:remove','design:bidProject:remove',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_bid_project,207,'design:bidProject:publish','design:bidProject:publish',@m_bid_project,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增扩展备注',3,@m_mps_cost,50,'mps:cost:noteAdd','mps:cost:noteAdd',@m_mps_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改扩展备注',3,@m_mps_cost,51,'mps:cost:noteUpdate','mps:cost:noteUpdate',@m_mps_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_mps_cost,200,'design:mpsCostNote:edit','design:mpsCostNote:edit',@m_mps_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_mps_cost,201,'design:mpsCostNote:fields','design:mpsCostNote:fields',@m_mps_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_mps_cost,202,'design:mpsCostNote:layout','design:mpsCostNote:layout',@m_mps_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_mps_cost,203,'design:mpsCostNote:required','design:mpsCostNote:required',@m_mps_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_mps_cost,204,'design:mpsCostNote:buttons','design:mpsCostNote:buttons',@m_mps_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_mps_cost,206,'design:mpsCostNote:remove','design:mpsCostNote:remove',@m_mps_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_mps_cost,207,'design:mpsCostNote:publish','design:mpsCostNote:publish',@m_mps_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增扩展备注',3,@m_cooperation_outside,50,'cooperation:outside:noteAdd','cooperation:outside:noteAdd',@m_cooperation_outside,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改扩展备注',3,@m_cooperation_outside,51,'cooperation:outside:noteUpdate','cooperation:outside:noteUpdate',@m_cooperation_outside,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_cooperation_outside,200,'design:cooperationOutsideNote:edit','design:cooperationOutsideNote:edit',@m_cooperation_outside,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_cooperation_outside,201,'design:cooperationOutsideNote:fields','design:cooperationOutsideNote:fields',@m_cooperation_outside,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_cooperation_outside,202,'design:cooperationOutsideNote:layout','design:cooperationOutsideNote:layout',@m_cooperation_outside,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_cooperation_outside,203,'design:cooperationOutsideNote:required','design:cooperationOutsideNote:required',@m_cooperation_outside,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_cooperation_outside,204,'design:cooperationOutsideNote:buttons','design:cooperationOutsideNote:buttons',@m_cooperation_outside,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_cooperation_outside,206,'design:cooperationOutsideNote:remove','design:cooperationOutsideNote:remove',@m_cooperation_outside,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_cooperation_outside,207,'design:cooperationOutsideNote:publish','design:cooperationOutsideNote:publish',@m_cooperation_outside,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增扩展备注',3,@m_finance_ledger,50,'finance:ledger:noteAdd','finance:ledger:noteAdd',@m_finance_ledger,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改扩展备注',3,@m_finance_ledger,51,'finance:ledger:noteUpdate','finance:ledger:noteUpdate',@m_finance_ledger,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_finance_ledger,200,'design:financeLedgerNote:edit','design:financeLedgerNote:edit',@m_finance_ledger,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_finance_ledger,201,'design:financeLedgerNote:fields','design:financeLedgerNote:fields',@m_finance_ledger,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_finance_ledger,202,'design:financeLedgerNote:layout','design:financeLedgerNote:layout',@m_finance_ledger,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_finance_ledger,203,'design:financeLedgerNote:required','design:financeLedgerNote:required',@m_finance_ledger,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_finance_ledger,204,'design:financeLedgerNote:buttons','design:financeLedgerNote:buttons',@m_finance_ledger,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_finance_ledger,206,'design:financeLedgerNote:remove','design:financeLedgerNote:remove',@m_finance_ledger,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_finance_ledger,207,'design:financeLedgerNote:publish','design:financeLedgerNote:publish',@m_finance_ledger,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增扩展备注',3,@m_stock_summary,50,'stock:summary:noteAdd','stock:summary:noteAdd',@m_stock_summary,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改扩展备注',3,@m_stock_summary,51,'stock:summary:noteUpdate','stock:summary:noteUpdate',@m_stock_summary,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_summary,200,'design:stockSummaryNote:edit','design:stockSummaryNote:edit',@m_stock_summary,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_summary,201,'design:stockSummaryNote:fields','design:stockSummaryNote:fields',@m_stock_summary,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_summary,202,'design:stockSummaryNote:layout','design:stockSummaryNote:layout',@m_stock_summary,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_summary,203,'design:stockSummaryNote:required','design:stockSummaryNote:required',@m_stock_summary,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_summary,204,'design:stockSummaryNote:buttons','design:stockSummaryNote:buttons',@m_stock_summary,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_summary,206,'design:stockSummaryNote:remove','design:stockSummaryNote:remove',@m_stock_summary,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_summary,207,'design:stockSummaryNote:publish','design:stockSummaryNote:publish',@m_stock_summary,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增扩展备注',3,@m_stock_report,50,'stock:report:noteAdd','stock:report:noteAdd',@m_stock_report,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改扩展备注',3,@m_stock_report,51,'stock:report:noteUpdate','stock:report:noteUpdate',@m_stock_report,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_report,200,'design:stockReportNote:edit','design:stockReportNote:edit',@m_stock_report,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_report,201,'design:stockReportNote:fields','design:stockReportNote:fields',@m_stock_report,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_report,202,'design:stockReportNote:layout','design:stockReportNote:layout',@m_stock_report,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_report,203,'design:stockReportNote:required','design:stockReportNote:required',@m_stock_report,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_report,204,'design:stockReportNote:buttons','design:stockReportNote:buttons',@m_stock_report,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_report,206,'design:stockReportNote:remove','design:stockReportNote:remove',@m_stock_report,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_report,207,'design:stockReportNote:publish','design:stockReportNote:publish',@m_stock_report,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增扩展备注',3,@m_stock_warning,50,'stock:warning:noteAdd','stock:warning:noteAdd',@m_stock_warning,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改扩展备注',3,@m_stock_warning,51,'stock:warning:noteUpdate','stock:warning:noteUpdate',@m_stock_warning,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_warning,200,'design:stockWarningNote:edit','design:stockWarningNote:edit',@m_stock_warning,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_warning,201,'design:stockWarningNote:fields','design:stockWarningNote:fields',@m_stock_warning,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_warning,202,'design:stockWarningNote:layout','design:stockWarningNote:layout',@m_stock_warning,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_warning,203,'design:stockWarningNote:required','design:stockWarningNote:required',@m_stock_warning,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_warning,204,'design:stockWarningNote:buttons','design:stockWarningNote:buttons',@m_stock_warning,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_warning,206,'design:stockWarningNote:remove','design:stockWarningNote:remove',@m_stock_warning,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_warning,207,'design:stockWarningNote:publish','design:stockWarningNote:publish',@m_stock_warning,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_MOVEMENT','收发单据分析',2,@m_finished_stock_root,210,'/business/stock/movement/list','/business/stock/movement/list.vue','BarChartOutlined',1,1,1);
SET @m_stock_movement = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_movement,1,'stock:movement:query','stock:movement:query',@m_stock_movement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_stock_movement,2,'stock:movement:export','stock:movement:export',@m_stock_movement,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PRODUCT_PRICE_RATIO','价格系数',2,@m_product_root,230,'/business/product/price-ratio/list','/business/product/price-ratio/list.vue','CalculatorOutlined',1,1,1);
SET @m_product_price_ratio = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_product_price_ratio,1,'product:priceRatio:query','product:priceRatio:query',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_product_price_ratio,2,'product:priceRatio:add','product:priceRatio:add',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_product_price_ratio,3,'product:priceRatio:update','product:priceRatio:update',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_product_price_ratio,4,'product:priceRatio:delete','product:priceRatio:delete',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_product_price_ratio,5,'product:priceRatio:export','product:priceRatio:export',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启用',3,@m_product_price_ratio,6,'product:priceRatio:enable','product:priceRatio:enable',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','停用',3,@m_product_price_ratio,7,'product:priceRatio:disable','product:priceRatio:disable',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','规格价格试算',3,@m_product_price_ratio,8,'product:priceRatio:quote','product:priceRatio:quote',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','确认派工计价',3,@m_product_price_ratio,9,'product:priceRatio:charge','product:priceRatio:charge',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销派工计价',3,@m_product_price_ratio,10,'product:priceRatio:uncharge','product:priceRatio:uncharge',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_product_price_ratio,200,'design:productPriceRatio:edit','design:productPriceRatio:edit',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_product_price_ratio,201,'design:productPriceRatio:fields','design:productPriceRatio:fields',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_product_price_ratio,202,'design:productPriceRatio:layout','design:productPriceRatio:layout',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_product_price_ratio,203,'design:productPriceRatio:required','design:productPriceRatio:required',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_product_price_ratio,204,'design:productPriceRatio:buttons','design:productPriceRatio:buttons',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_product_price_ratio,206,'design:productPriceRatio:remove','design:productPriceRatio:remove',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_product_price_ratio,207,'design:productPriceRatio:publish','design:productPriceRatio:publish',@m_product_price_ratio,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PRODUCT_SIZE_TRANSLATE','码制翻译',2,@m_product_root,240,'/business/product/size-translate/list','/business/product/size-translate/list.vue','TranslationOutlined',1,1,1);
SET @m_product_size_translate = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_product_size_translate,1,'product:sizeTranslate:query','product:sizeTranslate:query',@m_product_size_translate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_product_size_translate,2,'product:sizeTranslate:add','product:sizeTranslate:add',@m_product_size_translate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_product_size_translate,3,'product:sizeTranslate:update','product:sizeTranslate:update',@m_product_size_translate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_product_size_translate,4,'product:sizeTranslate:delete','product:sizeTranslate:delete',@m_product_size_translate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_product_size_translate,5,'product:sizeTranslate:export','product:sizeTranslate:export',@m_product_size_translate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看条码译文',3,@m_product_size_translate,6,'product:sizeTranslate:resolve','product:sizeTranslate:resolve',@m_product_size_translate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_product_size_translate,200,'design:productSizeTranslate:edit','design:productSizeTranslate:edit',@m_product_size_translate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_product_size_translate,201,'design:productSizeTranslate:fields','design:productSizeTranslate:fields',@m_product_size_translate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_product_size_translate,202,'design:productSizeTranslate:layout','design:productSizeTranslate:layout',@m_product_size_translate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_product_size_translate,203,'design:productSizeTranslate:required','design:productSizeTranslate:required',@m_product_size_translate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_product_size_translate,204,'design:productSizeTranslate:buttons','design:productSizeTranslate:buttons',@m_product_size_translate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_product_size_translate,206,'design:productSizeTranslate:remove','design:productSizeTranslate:remove',@m_product_size_translate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_product_size_translate,207,'design:productSizeTranslate:publish','design:productSizeTranslate:publish',@m_product_size_translate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PRODUCT_APPLICATION','款号申请',2,@m_archive_root,200,'/business/product/application/list','/business/product/application/list.vue','FormOutlined',1,1,1);
SET @m_product_application = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_product_application,1,'product:application:query','product:application:query',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_product_application,2,'product:application:add','product:application:add',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_product_application,3,'product:application:update','product:application:update',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_product_application,4,'product:application:withdraw','product:application:withdraw',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成款号',3,@m_product_application,5,'product:application:generate','product:application:generate',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@m_product_application,6,'product:application:delete','product:application:delete',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_product_application,200,'design:productApplication:edit','design:productApplication:edit',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_product_application,201,'design:productApplication:fields','design:productApplication:fields',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_product_application,202,'design:productApplication:layout','design:productApplication:layout',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_product_application,203,'design:productApplication:required','design:productApplication:required',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_product_application,204,'design:productApplication:buttons','design:productApplication:buttons',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_product_application,206,'design:productApplication:remove','design:productApplication:remove',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_product_application,207,'design:productApplication:publish','design:productApplication:publish',@m_product_application,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'MATERIAL_DEVELOPMENT','面料开发单',2,@m_material_fabric_root,200,'/business/material/development/list','/business/material/development/list.vue','ExperimentOutlined',1,1,1);
SET @m_material_development = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_material_development,1,'material:development:query','material:development:query',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_material_development,2,'material:development:add','material:development:add',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_material_development,3,'material:development:update','material:development:update',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_material_development,4,'material:development:approve','material:development:approve',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_material_development,5,'material:development:revoke','material:development:revoke',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结案',3,@m_material_development,6,'material:development:close','material:development:close',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','重开',3,@m_material_development,7,'material:development:reopen','material:development:reopen',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_material_development,8,'material:development:export','material:development:export',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@m_material_development,9,'material:development:history','material:development:history',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_material_development,200,'design:materialDevelopment:edit','design:materialDevelopment:edit',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_material_development,201,'design:materialDevelopment:fields','design:materialDevelopment:fields',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_material_development,202,'design:materialDevelopment:layout','design:materialDevelopment:layout',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_material_development,203,'design:materialDevelopment:required','design:materialDevelopment:required',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_material_development,204,'design:materialDevelopment:buttons','design:materialDevelopment:buttons',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_material_development,206,'design:materialDevelopment:remove','design:materialDevelopment:remove',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_material_development,207,'design:materialDevelopment:publish','design:materialDevelopment:publish',@m_material_development,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_TOOL','工具库存台账',2,@m_material_stock_root,310,'/business/stock/tool/list','/business/stock/tool/list.vue','ContainerOutlined',1,1,1);
SET @m_stock_tool = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_tool,1,'stock:tool:query','stock:tool:query',@m_stock_tool,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_stock_tool,2,'stock:tool:export','stock:tool:export',@m_stock_tool,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_CONSUME','易耗品库存台账',2,@m_material_stock_root,320,'/business/stock/consume/list','/business/stock/consume/list.vue','ContainerOutlined',1,1,1);
SET @m_stock_consume = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_consume,1,'stock:consume:query','stock:consume:query',@m_stock_consume,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_stock_consume,2,'stock:consume:export','stock:consume:export',@m_stock_consume,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_TRADE_FEE','进出口发票与费用申请',2,@m_supply_settlement_root,260,'/business/finance/tradefee/list','/business/finance/tradefee/list.vue','FileTextOutlined',1,1,1);
SET @m_finance_trade_fee = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_finance_trade_fee,1,'finance:tradefee:query','finance:tradefee:query',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@m_finance_trade_fee,2,'finance:tradefee:add','finance:tradefee:add',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_finance_trade_fee,3,'finance:tradefee:update','finance:tradefee:update',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','选择来源',3,@m_finance_trade_fee,4,'finance:tradefee:source','finance:tradefee:source',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_finance_trade_fee,5,'finance:tradefee:submit','finance:tradefee:submit',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_finance_trade_fee,6,'finance:tradefee:withdraw','finance:tradefee:withdraw',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_finance_trade_fee,7,'finance:tradefee:approve','finance:tradefee:approve',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_finance_trade_fee,8,'finance:tradefee:unapprove','finance:tradefee:unapprove',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','确认申请',3,@m_finance_trade_fee,9,'finance:tradefee:confirm','finance:tradefee:confirm',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','取消确认',3,@m_finance_trade_fee,10,'finance:tradefee:unconfirm','finance:tradefee:unconfirm',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','退回',3,@m_finance_trade_fee,11,'finance:tradefee:reject','finance:tradefee:reject',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财审',3,@m_finance_trade_fee,12,'finance:tradefee:finance','finance:tradefee:finance',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','取消财审',3,@m_finance_trade_fee,13,'finance:tradefee:unfinance','finance:tradefee:unfinance',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','刷新申报价',3,@m_finance_trade_fee,14,'finance:tradefee:refresh','finance:tradefee:refresh',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','核价',3,@m_finance_trade_fee,15,'finance:tradefee:verify','finance:tradefee:verify',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转异常费用',3,@m_finance_trade_fee,16,'finance:tradefee:convert','finance:tradefee:convert',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_finance_trade_fee,17,'finance:tradefee:void','finance:tradefee:void',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@m_finance_trade_fee,18,'finance:tradefee:history','finance:tradefee:history',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_finance_trade_fee,19,'finance:tradefee:export','finance:tradefee:export',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_finance_trade_fee,200,'design:financeTradeFee:edit','design:financeTradeFee:edit',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_finance_trade_fee,201,'design:financeTradeFee:fields','design:financeTradeFee:fields',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_finance_trade_fee,202,'design:financeTradeFee:layout','design:financeTradeFee:layout',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_finance_trade_fee,203,'design:financeTradeFee:required','design:financeTradeFee:required',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_finance_trade_fee,204,'design:financeTradeFee:buttons','design:financeTradeFee:buttons',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_finance_trade_fee,206,'design:financeTradeFee:remove','design:financeTradeFee:remove',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_finance_trade_fee,207,'design:financeTradeFee:publish','design:financeTradeFee:publish',@m_finance_trade_fee,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_TRANSPORT','预约与装运',2,@m_finished_out_root,200,'/business/stock/transport/list','/business/stock/transport/list.vue','CarOutlined',1,1,1);
SET @m_stock_transport = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_stock_transport,1,'stock:transport:query','stock:transport:query',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_stock_transport,2,'stock:transport:add','stock:transport:add',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_stock_transport,3,'stock:transport:update','stock:transport:update',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@m_stock_transport,4,'stock:transport:submit','stock:transport:submit',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_stock_transport,5,'stock:transport:withdraw','stock:transport:withdraw',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_stock_transport,6,'stock:transport:approve','stock:transport:approve',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_stock_transport,7,'stock:transport:unapprove','stock:transport:unapprove',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','派工',3,@m_stock_transport,8,'stock:transport:dispatch','stock:transport:dispatch',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销派工',3,@m_stock_transport,9,'stock:transport:recall','stock:transport:recall',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','完结',3,@m_stock_transport,10,'stock:transport:finish','stock:transport:finish',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销完结',3,@m_stock_transport,11,'stock:transport:reopen','stock:transport:reopen',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转自制入库',3,@m_stock_transport,12,'stock:transport:convert','stock:transport:convert',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销转入库',3,@m_stock_transport,13,'stock:transport:cancelConversion','stock:transport:cancelConversion',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_stock_transport,14,'stock:transport:void','stock:transport:void',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预约票',3,@m_stock_transport,15,'stock:transport:ticket','stock:transport:ticket',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入货品动态列',3,@m_stock_transport,16,'stock:transport:import','stock:transport:import',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出货品动态列',3,@m_stock_transport,17,'stock:transport:export','stock:transport:export',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_stock_transport,200,'design:stockTransport:edit','design:stockTransport:edit',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_stock_transport,201,'design:stockTransport:fields','design:stockTransport:fields',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_stock_transport,202,'design:stockTransport:layout','design:stockTransport:layout',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_stock_transport,203,'design:stockTransport:required','design:stockTransport:required',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_stock_transport,204,'design:stockTransport:buttons','design:stockTransport:buttons',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_stock_transport,205,'design:stockTransport:rows','design:stockTransport:rows',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_stock_transport,206,'design:stockTransport:remove','design:stockTransport:remove',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_stock_transport,207,'design:stockTransport:publish','design:stockTransport:publish',@m_stock_transport,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'WORKPAY_SHEET','工票计件与工资月结',2,@m_supply_bom_root,220,'/business/workpay/sheet/list','/business/workpay/sheet/list.vue','AccountBookOutlined',1,1,1);
SET @m_workpay_sheet = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_workpay_sheet,1,'workpay:sheet:query','workpay:sheet:query',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_workpay_sheet,2,'workpay:sheet:add','workpay:sheet:add',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_workpay_sheet,3,'workpay:sheet:update','workpay:sheet:update',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','计件调价',3,@m_workpay_sheet,4,'workpay:sheet:adjust','workpay:sheet:adjust',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@m_workpay_sheet,5,'workpay:sheet:approve','workpay:sheet:approve',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@m_workpay_sheet,6,'workpay:sheet:revoke','workpay:sheet:revoke',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','月结过账',3,@m_workpay_sheet,7,'workpay:sheet:post','workpay:sheet:post',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销月结',3,@m_workpay_sheet,8,'workpay:sheet:reverse','workpay:sheet:reverse',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_workpay_sheet,9,'workpay:sheet:void','workpay:sheet:void',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_workpay_sheet,10,'workpay:sheet:export','workpay:sheet:export',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入明细动态列',3,@m_workpay_sheet,11,'workpay:sheet:import','workpay:sheet:import',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_workpay_sheet,200,'design:workpaySheet:edit','design:workpaySheet:edit',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_workpay_sheet,201,'design:workpaySheet:fields','design:workpaySheet:fields',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_workpay_sheet,202,'design:workpaySheet:layout','design:workpaySheet:layout',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_workpay_sheet,203,'design:workpaySheet:required','design:workpaySheet:required',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_workpay_sheet,204,'design:workpaySheet:buttons','design:workpaySheet:buttons',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_workpay_sheet,205,'design:workpaySheet:rows','design:workpaySheet:rows',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_workpay_sheet,206,'design:workpaySheet:remove','design:workpaySheet:remove',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_workpay_sheet,207,'design:workpaySheet:publish','design:workpaySheet:publish',@m_workpay_sheet,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'QUALITY_WORKSHOP','车间质检任务',2,@m_quality_inspection_root,210,'/business/quality/workshop/list','/business/quality/workshop/list.vue','ExperimentOutlined',1,1,1);
SET @m_quality_workshop = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_quality_workshop,1,'quality:workshop:query','quality:workshop:query',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','扫码建单',3,@m_quality_workshop,2,'quality:workshop:add','quality:workshop:add',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_quality_workshop,3,'quality:workshop:update','quality:workshop:update',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','委派',3,@m_quality_workshop,4,'quality:workshop:assign','quality:workshop:assign',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','确认',3,@m_quality_workshop,5,'quality:workshop:confirm','quality:workshop:confirm',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成结果',3,@m_quality_workshop,6,'quality:workshop:result','quality:workshop:result',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回上一步',3,@m_quality_workshop,7,'quality:workshop:reverse','quality:workshop:reverse',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_quality_workshop,8,'quality:workshop:void','quality:workshop:void',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','制单汇总',3,@m_quality_workshop,9,'quality:workshop:summary','quality:workshop:summary',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_quality_workshop,10,'quality:workshop:export','quality:workshop:export',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@m_quality_workshop,11,'quality:workshop:history','quality:workshop:history',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_quality_workshop,200,'design:qualityWorkshop:edit','design:qualityWorkshop:edit',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_quality_workshop,201,'design:qualityWorkshop:fields','design:qualityWorkshop:fields',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_quality_workshop,202,'design:qualityWorkshop:layout','design:qualityWorkshop:layout',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_quality_workshop,203,'design:qualityWorkshop:required','design:qualityWorkshop:required',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_quality_workshop,204,'design:qualityWorkshop:buttons','design:qualityWorkshop:buttons',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_quality_workshop,206,'design:qualityWorkshop:remove','design:qualityWorkshop:remove',@m_quality_workshop,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_quality_workshop,207,'design:qualityWorkshop:publish','design:qualityWorkshop:publish',@m_quality_workshop,1,1,1);
COMMIT;
