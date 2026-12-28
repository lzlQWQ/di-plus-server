-- V20261228.10 至 .16 停写期间，在升级前和恢复业务前各执行一次。任一冲突或数量不符应停下核实。
-- 1. 前置目录 4 行、销售出库页面 1 行，均启用且未删除。
SELECT menu_no, menu_type, disabled_flag, deleted
FROM menu
WHERE menu_no IN ('SUPPLY_SETTLEMENT_ROOT','MATERIAL_STOCK_ROOT','SUPPLY_RECEIPT_ROOT','PRODUCT_ROOT','STOCK_SALE')
ORDER BY menu_no;

-- 2. 新表、新列、强制检查约束预期从 0/0/0 变为 4/8/4。四张改造表和原库存流水行数保持不变。
SELECT
    (SELECT COUNT(*) FROM information_schema.tables
     WHERE table_schema=DATABASE() AND table_name IN ('finance_document','finance_line','finance_entry','stock_month')) AS new_tables,
    (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND
        ((table_name='stock_document' AND column_name='factory_id')
         OR (table_name='stock_line' AND column_name='source_line_id')
         OR (table_name='product_sku' AND column_name IN ('effective_from','effective_to'))
         OR (table_name='supply_record' AND column_name IN ('inspector_id','inspection_type','sample_quantity','inspection_items')))) AS new_columns,
    (SELECT COUNT(*) FROM information_schema.table_constraints
     WHERE table_schema=DATABASE() AND constraint_type='CHECK' AND enforced='YES'
       AND constraint_name IN ('ck_stock_line_source','ck_product_sku_effective_period','ck_stock_month_period','ck_stock_month_closed')) AS new_checks,
    (SELECT COUNT(*) FROM stock_document) AS stock_documents,
    (SELECT COUNT(*) FROM stock_line) AS stock_lines,
    (SELECT COUNT(*) FROM product_sku) AS sku_rows,
    (SELECT COUNT(*) FROM supply_record) AS supply_records,
    (SELECT COUNT(*) FROM supply_event) AS supply_events;

-- 3. 库存行原报工索引 idx_stock_progress 改为 idx_stock_source，首项合并报工行与配货或退货来源行。
-- 核对原商品、条码、供货流水索引未变，财务单号、有效期初、过账与冲销事件、仓库月份分别有唯一约束。
SELECT table_name, index_name, non_unique, seq_in_index, column_name, expression
FROM information_schema.statistics
WHERE table_schema=DATABASE() AND index_name<>'PRIMARY'
    AND table_name IN ('stock_line','supply_event','finance_document','finance_line','finance_entry','stock_month')
ORDER BY table_name, index_name, seq_in_index;

-- 4. 菜单、布局、销售转单权限从 0/0/0 变为 240/11/1。历史已删除键也视为冲突。
SELECT COUNT(*) AS menu_keys,
    (SELECT COUNT(*) FROM support_page_design WHERE resource_code IN
      ('financePayableopening','financePayableadjust','financePayableexpense','financeReceivableopening','financeAdvance','financeReceivableadjust',
       'stockFactoryreject','stockAllocate','stockSalereturn','supplyFabricQuality','supplyAccessoryQuality')) AS layouts,
    COUNT(CASE WHEN api_perms='stock:sale:transfer' AND web_perms=api_perms AND menu_type=3 AND deleted=0
                     AND parent_id=context_menu_id AND parent_id IN (SELECT id FROM menu WHERE menu_no='STOCK_SALE' AND deleted=0) THEN 1 END) AS sale_transfer
FROM menu
WHERE menu_no IN (
       'FINANCE_PAYABLEOPENING','FINANCE_PAYABLEADJUST','FINANCE_PAYABLEEXPENSE','FINANCE_RECEIVABLEOPENING','FINANCE_ADVANCE','FINANCE_RECEIVABLEADJUST',
       'STOCK_FACTORYREJECT','STOCK_ALLOCATE','STOCK_SALERETURN','STOCK_MONTH','SUPPLY_FABRIC_QUALITY','SUPPLY_ACCESSORY_QUALITY','PRODUCT_BARCODE','PRODUCT_PRICE')
   OR path REGEXP '^/business/(finance/(payableopening|payableadjust|payableexpense|receivableopening|advance|receivableadjust)|stock/(factoryreject|allocate|salereturn|month)|supply/(fabric-quality|accessory-quality)|product/(barcode|price))(/|$)'
   OR component REGEXP '^/business/(finance/(payableopening|payableadjust|payableexpense|receivableopening|advance|receivableadjust)|stock/(factoryreject|allocate|salereturn|month)|supply/(fabric-quality|accessory-quality)|product/(barcode|price))(/|$)'
   OR web_perms='stock:sale:transfer' OR api_perms='stock:sale:transfer'
   OR web_perms REGEXP '^(finance:(payableopening|payableadjust|payableexpense|receivableopening|advance|receivableadjust)|stock:(factoryreject|allocate|salereturn|month)|supply:(fabricquality|accessoryquality)|product:(barcode|price)|design:(finance(Payableopening|Payableadjust|Payableexpense|Receivableopening|Advance|Receivableadjust)|stock(Factoryreject|Allocate|Salereturn)|supply(FabricQuality|AccessoryQuality))):'
   OR api_perms REGEXP '^(finance:(payableopening|payableadjust|payableexpense|receivableopening|advance|receivableadjust)|stock:(factoryreject|allocate|salereturn|month)|supply:(fabricquality|accessoryquality)|product:(barcode|price)|design:(finance(Payableopening|Payableadjust|Payableexpense|Receivableopening|Advance|Receivableadjust)|stock(Factoryreject|Allocate|Salereturn)|supply(FabricQuality|AccessoryQuality))):';

-- 5. .15 由应付款期初开始顺排 240 个主键。升级前按最大主键推算，升级后按第一个新页面复查。
-- 所有冲突都应为 0。只读投影共用的原授权不计入，销售出库单新增来源字段单独核对。
WITH first_menu AS (
    SELECT COALESCE(MIN(CASE WHEN menu_no='FINANCE_PAYABLEOPENING' THEN id END),MAX(id)+1) AS first_id FROM menu
), assigned_fields AS (
    SELECT resource_code,field_code FROM role_field_permission WHERE deleted=0
    UNION ALL
    SELECT resource_code,field_code FROM user_direct_permission WHERE deleted=0
)
SELECT
    (SELECT COUNT(*) FROM role_menu,first_menu WHERE deleted=0 AND menu_id BETWEEN first_id AND first_id+239) AS role_grants,
    (SELECT COUNT(*) FROM role_data_scope WHERE deleted=0 AND data_scope_type IN (730,731,732,741,742,743,744,745,746,751,752)) AS role_scopes,
    (SELECT COUNT(*) FROM user_direct_permission,first_menu WHERE deleted=0 AND
        (menu_id BETWEEN first_id AND first_id+239 OR data_scope_type IN (730,731,732,741,742,743,744,745,746,751,752))) AS direct_grants,
    (SELECT COUNT(*) FROM assigned_fields
     WHERE resource_code REGEXP '^(finance(Payableopening|Payableadjust|Payableexpense|Receivableopening|Advance|Receivableadjust)|stock(Factoryreject|Allocate|Salereturn|Month)|supply(FabricQuality|AccessoryQuality)|product(Barcode|Price))'
        OR (resource_code IN ('stockSale','stockSaleCreate') AND field_code='sourceLineId')) AS field_grants,
    (SELECT COUNT(*) FROM open_endpoint
     WHERE route REGEXP '/openapi/(finance|stock/(factoryreject|allocate|salereturn|month|sale/transfer)|supply/(FabricQuality|AccessoryQuality)|product/(barcode|price))(/|$)'
        OR route REGEXP '/openapi/pageFields/(finance(Payableopening|Payableadjust|Payableexpense|Receivableopening|Advance|Receivableadjust)|stock(Factoryreject|Allocate|Salereturn)|supply(FabricQuality|AccessoryQuality)|product(Barcode|Price))(/|$)') AS application_grants;

-- 6. 升级前为空，升级后 14 页。每页分别核对业务与设计调用权限。
-- 财务各 10/9，退厂与退货各 12/9，配货 11/9，月结 4/0，检验各 9/8，条码 5/0，价格 6/0。
SELECT p.menu_no, p.path, r.menu_no AS parent_no,
    COUNT(DISTINCT CASE WHEN a.web_perms NOT LIKE 'design:%' THEN a.web_perms END) AS business_actions,
    COUNT(DISTINCT CASE WHEN a.web_perms LIKE 'design:%' THEN a.web_perms END) AS design_actions
FROM menu p
JOIN menu r ON r.id=p.parent_id AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0
LEFT JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.api_perms=a.web_perms
WHERE p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0
    AND p.menu_no IN ('FINANCE_PAYABLEOPENING','FINANCE_PAYABLEADJUST','FINANCE_PAYABLEEXPENSE','FINANCE_RECEIVABLEOPENING','FINANCE_ADVANCE','FINANCE_RECEIVABLEADJUST',
                      'STOCK_FACTORYREJECT','STOCK_ALLOCATE','STOCK_SALERETURN','STOCK_MONTH','SUPPLY_FABRIC_QUALITY','SUPPLY_ACCESSORY_QUALITY','PRODUCT_BARCODE','PRODUCT_PRICE')
GROUP BY p.id,p.menu_no,p.path,r.menu_no ORDER BY p.menu_no;
