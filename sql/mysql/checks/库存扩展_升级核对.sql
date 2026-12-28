-- 只读。分别在 V20261228.06 完成时和 .09 完成且业务未恢复时运行。结果与备份同时保留。
-- 1. 三项各有一行、均启用，仓库档案还须有所属的有效目录。发现缺失、停用或同号时停止。
SELECT p.menu_no, p.menu_type, p.disabled_flag, p.parent_id, r.menu_no AS parent_no
FROM menu p LEFT JOIN menu r ON r.id=p.parent_id AND r.menu_type=1 AND r.deleted=0
WHERE p.deleted=0 AND p.menu_no IN ('BASIC_WAREHOUSE','COOPERATION_PROCESS_ROOT','MATERIAL_STOCK_ROOT')
ORDER BY p.menu_no;

-- 2. 新表、新字段、新约束预期 0/0/0 → 2/3/1。冲突商品始终为 0，历史单据行数和批次流水笔数不变。
SELECT
  (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
      AND table_name IN ('cooperation_outside_event','basic_warehouse_rule')) AS new_tables,
  (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE()
      AND ((table_name='cooperation_line' AND column_name IN ('bin_id','loss_quantity'))
        OR (table_name='stock_line' AND column_name='progress_id'))) AS new_columns,
  (SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema=DATABASE()
      AND table_name='stock_line' AND constraint_name='ck_stock_line_goods' AND enforced='YES') AS new_checks,
  (SELECT COUNT(*) FROM stock_line WHERE style_id IS NOT NULL AND material_id IS NOT NULL) AS conflicting_goods,
  (SELECT COUNT(*) FROM stock_line) AS stock_rows,
  (SELECT COUNT(*) FROM cooperation_line) AS cooperation_rows,
  (SELECT COUNT(*) FROM supply_event) AS supply_events;

-- 3. 旧款号、物料索引由商品函数索引和报工索引替换。两张明细表各保留五个非主键索引。
SELECT table_name, index_name, non_unique, seq_in_index, column_name, expression
FROM information_schema.statistics
WHERE table_schema=DATABASE()
  AND table_name IN ('cooperation_line','stock_line','cooperation_outside_event','basic_warehouse_rule')
  AND index_name <> 'PRIMARY'
ORDER BY table_name, index_name, seq_in_index;

-- 4. 菜单业务键、路由、组件、权限及布局预期 0/0 → 86/4。含已删除历史键，防止复用。
SELECT COUNT(*) AS menu_keys,
  (SELECT COUNT(*) FROM support_page_design WHERE resource_code IN
    ('cooperationRefund','cooperationConsume','stockSelfin','basicWarehouseRule')) AS layouts
FROM menu
WHERE menu_no IN ('COOPERATION_REFUND','COOPERATION_CONSUME','COOPERATION_OUTSIDE','STOCK_SELFIN','BASIC_WAREHOUSE_RULE')
   OR path REGEXP '^/business/(cooperation/(refund|consume|outside)|stock/selfin|basic/warehouse-rule)/'
   OR component REGEXP '^/business/(cooperation/(refund|consume|outside)|stock/selfin|basic/warehouse-rule)/'
   OR web_perms REGEXP '^(cooperation:(refund|consume|outside)|stock:selfin|basic:warehouseRule|design:(cooperationRefund|cooperationConsume|stockSelfin|basicWarehouseRule)):'
   OR api_perms REGEXP '^(cooperation:(refund|consume|outside)|stock:selfin|basic:warehouseRule|design:(cooperationRefund|cooperationConsume|stockSelfin|basicWarehouseRule)):';

-- 5. .08 首条为在外台账。升级前模拟在当前最大菜单号后顺排，升级后按实际新页首号核对。
-- 任一非零均须停止并逐项核清。新字段授权还要检查原四个入库资源的库位。
WITH menu_start AS (
  SELECT COALESCE(MIN(CASE WHEN menu_no='COOPERATION_OUTSIDE' THEN id END),MAX(id)+1) AS first_id FROM menu
), assigned_fields AS (
  SELECT resource_code, field_code FROM role_field_permission WHERE deleted=0
  UNION ALL
  SELECT resource_code, field_code FROM user_direct_permission WHERE deleted=0
)
SELECT
  (SELECT COUNT(*) FROM role_menu,menu_start WHERE deleted=0 AND menu_id BETWEEN first_id AND first_id+85) AS role_grants,
  (SELECT COUNT(*) FROM role_data_scope WHERE deleted=0 AND data_scope_type IN (715,716,729)) AS role_scopes,
  (SELECT COUNT(*) FROM user_direct_permission,menu_start WHERE deleted=0 AND
      (menu_id BETWEEN first_id AND first_id+85 OR data_scope_type IN (715,716,729))) AS direct_grants,
  (SELECT COUNT(*) FROM assigned_fields
    WHERE resource_code REGEXP '^(cooperationRefund|cooperationConsume|cooperationOutside|stockSelfin|basicWarehouseRule)'
       OR (resource_code REGEXP '^cooperation(Buyin|Processin|Fabricin|Accessoryin)(Create)?$' AND field_code='binId')) AS field_grants,
  (SELECT COUNT(*) FROM open_endpoint
   WHERE route REGEXP '/openapi/(cooperation/(refund|consume|outside)|stock/selfin|basic/warehouse-rule)(/|$)'
      OR route REGEXP '/openapi/pageFields/(cooperationRefund|cooperationConsume|stockSelfin|basicWarehouseRule)(/|$)') AS application_grants;

-- 6. 升级前为空，完成后 5 页。业务/设计操作数量为单据 12/9、默认规则 8/8、在外台账 2/0。
SELECT p.menu_no, p.path, COUNT(DISTINCT CASE WHEN a.web_perms NOT LIKE 'design:%' THEN a.web_perms END) AS business_actions,
       COUNT(DISTINCT CASE WHEN a.web_perms LIKE 'design:%' THEN a.web_perms END) AS design_actions
FROM menu p
LEFT JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id AND a.menu_type=3 AND a.deleted=0 AND a.api_perms=a.web_perms
WHERE p.menu_type=2 AND p.deleted=0
  AND p.menu_no IN ('COOPERATION_REFUND','COOPERATION_CONSUME','COOPERATION_OUTSIDE','STOCK_SELFIN','BASIC_WAREHOUSE_RULE')
GROUP BY p.id,p.menu_no,p.path ORDER BY p.menu_no;
