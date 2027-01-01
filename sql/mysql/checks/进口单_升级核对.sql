-- 全部只读。每个阶段仅执行适用的语句。V20261231.20 前应无目标表，之后应分别有 21、6、6 个字段。
SELECT table_name, COUNT(*) AS columns_found
FROM information_schema.columns
WHERE table_schema=DATABASE() AND table_name IN ('finance_import_bill','finance_import_bill_claim','finance_import_bill_fee')
GROUP BY table_name ORDER BY table_name;

-- 升级前确认财务目录、进出口费用页和查询操作均为启用可见的唯一入口，应为 1。
SELECT COUNT(*) AS roots_expect_1
FROM menu r JOIN menu p ON p.parent_id=r.id JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
WHERE r.menu_no='SUPPLY_SETTLEMENT_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
  AND p.menu_no='FINANCE_TRADE_FEE' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
  AND p.path='/business/finance/tradefee/list' AND p.component='/business/finance/tradefee/list.vue'
  AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
  AND a.api_perms='finance:tradefee:query' AND a.web_perms=a.api_perms;

-- V20261231.20 前记录两个起始主键。后两列均应为零。
SELECT m.last_id+1 AS next_menu_id, (SELECT COALESCE(MAX(id),0)+1 FROM support_page_design) AS next_layout_id,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+17) AS role_grants,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+17) AS direct_grants
FROM (SELECT COALESCE(MAX(id),0) AS last_id FROM menu) m;

-- V20261231.20 前三个计数均为 0。完成结构及空布局后依次为 0、0、1。完成 V20261231.21 后依次为 17、1、1。
SELECT
    (SELECT COUNT(*) FROM menu WHERE LOWER(menu_no)='finance_import_bill' OR LOWER(path)='/business/finance/importbill/list'
        OR LOWER(component)='/business/finance/importbill/list.vue'
        OR LOWER(api_perms) LIKE 'finance:importbill:%' OR LOWER(web_perms) LIKE 'finance:importbill:%'
        OR LOWER(api_perms) LIKE 'design:financeimportbill:%' OR LOWER(web_perms) LIKE 'design:financeimportbill:%') AS all_targets,
    (SELECT COUNT(*) FROM menu c JOIN menu r ON c.parent_id=r.id
        WHERE r.menu_no='SUPPLY_SETTLEMENT_ROOT' AND c.sort=35 AND c.deleted=0) AS slot_count,
    (SELECT COUNT(*) FROM support_page_design WHERE LOWER(resource_code)='financeimportbill') AS layouts;

-- V20261231.20 完成后以 SHOW CREATE TABLE 核对四项约束的大小写、括号与逻辑顺序。
-- information_schema 可能为字符串字面量加上字符集前缀，不按原始字符串机械比较。
SHOW CREATE TABLE finance_import_bill;
SHOW CREATE TABLE finance_import_bill_claim;
SHOW CREATE TABLE finance_import_bill_fee;

-- V20261231.20 已完成后复核主、唯一与辅助索引，三张表应分别 6、2、2 个索引。
SELECT table_name, index_name, non_unique, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS indexed_columns
FROM information_schema.statistics
WHERE table_schema=DATABASE() AND table_name IN ('finance_import_bill','finance_import_bill_claim','finance_import_bill_fee')
GROUP BY table_name, index_name, non_unique ORDER BY table_name, index_name;

-- 开放写入前须全部为 0。上线后分别表示主单、有效批次占用和累计关联费用的笔数。
SELECT (SELECT COUNT(*) FROM finance_import_bill) AS bills,
       (SELECT COUNT(*) FROM finance_import_bill_claim) AS claims,
       (SELECT COUNT(*) FROM finance_import_bill_fee) AS links;

-- V20261231.20 后恰一条布局，首次发布前两个判断值均为 1。
SELECT id, (revision=0 AND update_by=0) AS initial_revision, (layout_text='{"fields":[],"actions":[]}') AS empty_layout
FROM support_page_design WHERE resource_code='financeImportBill';

-- V20261231.21 后恰一页，16 个不同操作、操作名与位置一一对应。无残留授权。
SELECT p.id, COUNT(*) AS actions_expect_16, COUNT(DISTINCT a.api_perms) AS unique_expect_16,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN p.id AND p.id+16) AS role_expect_0,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN p.id AND p.id+16) AS direct_expect_0
FROM menu p JOIN menu r ON p.parent_id=r.id
JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
JOIN (
    SELECT 'finance:importbill:query' AS operation_key, '查询' AS action_name, 1 AS action_sort
    UNION ALL SELECT 'finance:importbill:add' AS operation_key, '新增' AS action_name, 2 AS action_sort
    UNION ALL SELECT 'finance:importbill:update' AS operation_key, '修改' AS action_name, 3 AS action_sort
    UNION ALL SELECT 'finance:importbill:source' AS operation_key, '选择入库来源' AS action_name, 4 AS action_sort
    UNION ALL SELECT 'finance:importbill:approve' AS operation_key, '审核' AS action_name, 5 AS action_sort
    UNION ALL SELECT 'finance:importbill:unapprove' AS operation_key, '反审' AS action_name, 6 AS action_sort
    UNION ALL SELECT 'finance:importbill:void' AS operation_key, '作废' AS action_name, 7 AS action_sort
    UNION ALL SELECT 'finance:importbill:charge' AS operation_key, '转进口费用' AS action_name, 8 AS action_sort
    UNION ALL SELECT 'finance:importbill:history' AS operation_key, '操作历史' AS action_name, 9 AS action_sort
    UNION ALL SELECT 'design:financeImportBill:edit' AS operation_key, '编辑页面' AS action_name, 200 AS action_sort
    UNION ALL SELECT 'design:financeImportBill:fields' AS operation_key, '字段管理' AS action_name, 201 AS action_sort
    UNION ALL SELECT 'design:financeImportBill:layout' AS operation_key, '布局管理' AS action_name, 202 AS action_sort
    UNION ALL SELECT 'design:financeImportBill:required' AS operation_key, '必填管理' AS action_name, 203 AS action_sort
    UNION ALL SELECT 'design:financeImportBill:buttons' AS operation_key, '按钮管理' AS action_name, 204 AS action_sort
    UNION ALL SELECT 'design:financeImportBill:remove' AS operation_key, '删除动态字段' AS action_name, 206 AS action_sort
    UNION ALL SELECT 'design:financeImportBill:publish' AS operation_key, '发布页面' AS action_name, 207 AS action_sort
) expected ON expected.operation_key=a.api_perms AND expected.action_name=a.menu_name AND expected.action_sort=a.sort
WHERE p.menu_no='FINANCE_IMPORT_BILL' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
  AND p.path='/business/finance/importbill/list' AND p.component='/business/finance/importbill/list.vue'
  AND p.sort=35 AND r.menu_no='SUPPLY_SETTLEMENT_ROOT'
  AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
  AND a.api_perms=a.web_perms AND a.id BETWEEN p.id+1 AND p.id+16
GROUP BY p.id;

-- 业务验证后复核占用和费用引用，每项期望为零。只返回数量，不输出申报和收款内容。
SELECT
    (SELECT COUNT(*) FROM finance_import_bill b LEFT JOIN
        (SELECT import_bill_id, COUNT(*) AS n FROM finance_import_bill_claim GROUP BY import_bill_id) c ON c.import_bill_id=b.id
        WHERE b.deleted=0 AND COALESCE(c.n,0)<>IF(b.status='已作废',0,JSON_LENGTH(b.declarations))) AS invalid_claim_counts,
    (SELECT COUNT(*) FROM finance_import_bill_claim c LEFT JOIN finance_import_bill b ON b.id=c.import_bill_id
        LEFT JOIN supply_record s ON s.id=c.id
        WHERE b.id IS NULL OR b.status='已作废' OR b.deleted<>0 OR s.id IS NULL OR s.deleted<>0
            OR s.kind<>'Inbound' OR s.status<>'POSTED'
            OR NOT EXISTS (SELECT 1 FROM JSON_TABLE(b.declarations,'$[*]' COLUMNS (
                source_id BIGINT UNSIGNED PATH '$.sourceId')) j WHERE j.source_id=c.id)) AS invalid_claims,
    (SELECT COUNT(*) FROM finance_import_bill_fee l LEFT JOIN finance_import_bill b ON b.id=l.import_bill_id
        LEFT JOIN finance_trade_fee f ON f.id=l.id
        WHERE b.id IS NULL OR b.deleted<>0 OR f.id IS NULL OR f.deleted<>0 OR f.kind<>'进口费用'
            OR (f.status<>'已作废' AND (b.status<>'已审核' OR f.claim_key IS NULL OR NOT EXISTS (
                SELECT 1 FROM finance_import_bill_claim c WHERE c.import_bill_id=b.id AND c.id=f.source_id)))) AS invalid_links;
