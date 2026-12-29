-- V20261229.85 后执行，仅查看对象和计数，不读取审批意见、姓名或单号。
SELECT table_name, column_name, column_type, is_nullable
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND (table_name = 'trade_order_approval' OR (table_name = 'trade_order_task' AND column_name = 'warehouse_id'))
ORDER BY table_name, ordinal_position;

SELECT index_name, non_unique, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS columns_in_order
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'trade_order_approval'
GROUP BY index_name, non_unique;

-- 首序号应为一，事件按原单连续，抄送动作与收件人应一一对应。
SELECT COUNT(*) AS orders_with_gaps
FROM (SELECT order_id FROM trade_order_approval GROUP BY order_id
      HAVING MIN(revision) <> 1 OR MAX(revision) <> COUNT(*)) AS inconsistent;

SELECT COUNT(*) AS invalid_events
FROM trade_order_approval a LEFT JOIN trade_order o ON o.id = a.order_id
WHERE o.id IS NULL OR a.order_version > o.version
   OR a.action NOT IN ('APPROVE', 'REJECT', 'RESTART', 'RETRY', 'FAILED', 'COPY')
   OR ((a.action = 'COPY') <> (a.copy_user_id IS NOT NULL))
   OR (a.action = 'REJECT' AND COALESCE(TRIM(a.opinion), '') = '');

SELECT COUNT(*) AS tasks_with_warehouse
FROM trade_order_task
WHERE deleted = 0 AND warehouse_id IS NOT NULL;
