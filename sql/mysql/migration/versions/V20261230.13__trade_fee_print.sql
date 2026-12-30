-- V20261230.13 依赖 V20261229.92 的进出口发票与费用申请页面和 V20261230.11 的逐行快照。
-- 只登记一项打印预览，不写角色、个人、字段或应用权限。先停写并备份，按 checks/进出口发票_打印核对.sql 核验。
-- 同一连接开启严格模式，遇错立即停止并回滚。已存在完全匹配的操作时不重复插入。
START TRANSACTION;
SET @m_finance_trade_fee = (
    SELECT p.id FROM menu p JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    WHERE p.menu_no='FINANCE_TRADE_FEE' AND p.menu_type=2 AND p.deleted=0 AND p.visible_flag=1 AND p.disabled_flag=0
      AND p.path='/business/finance/tradefee/list' AND p.component='/business/finance/tradefee/list.vue'
      AND q.menu_type=3 AND q.perms_type=1 AND q.deleted=0 AND q.visible_flag=1 AND q.disabled_flag=0
      AND q.api_perms='finance:tradefee:query' AND q.web_perms=q.api_perms
    FOR UPDATE
);
SET @trade_fee_print = (
    SELECT id FROM menu
    WHERE parent_id=@m_finance_trade_fee AND context_menu_id=@m_finance_trade_fee
      AND menu_type=3 AND perms_type=1 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
      AND menu_name='打印预览' AND sort=20 AND api_perms='finance:tradefee:print' AND web_perms=api_perms
    FOR UPDATE
);
-- 锁住主键末项再分配，包含已删除记录。校验重名、排序、其他菜单中的复合操作及历史孤儿授权。
SET @menu_id = (SELECT id+1 FROM menu ORDER BY id DESC LIMIT 1 FOR UPDATE);
SET @trade_fee_guard = (
    SELECT 1 UNION ALL SELECT 0 WHERE NOT (
        @m_finance_trade_fee IS NOT NULL AND @menu_id IS NOT NULL
        AND NOT EXISTS (
            SELECT 1 FROM menu WHERE (@trade_fee_print IS NULL OR id<>@trade_fee_print)
              AND ((parent_id=@m_finance_trade_fee AND (sort=20 OR menu_name='打印预览'))
                OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*finance:tradefee:print[[:space:]]*(,|$)')
        )
        AND (@trade_fee_print IS NOT NULL OR (
            NOT EXISTS (SELECT 1 FROM menu WHERE parent_id=@menu_id OR context_menu_id=@menu_id)
            AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id=@menu_id)
            AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id=@menu_id)
            AND NOT EXISTS (SELECT 1 FROM open_endpoint WHERE route IN (
                'GET /admin/pageFields/financeTradeFee/print-preview','GET /openapi/pageFields/financeTradeFee/print-preview'))
        ))
    )
);
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','打印预览',3,@m_finance_trade_fee,20,'finance:tradefee:print','finance:tradefee:print',@m_finance_trade_fee,1,1,1
WHERE @trade_fee_guard=1 AND @trade_fee_print IS NULL;
COMMIT;
