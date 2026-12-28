-- V20261228.57 后只读检查。前两组适用于已升级的开发库，最后两组仅核对隔离示例。
-- 结构核对。依次应为 1 个锁定列、1 个锁定约束、10 列、1 个复合唯一键。
SELECT
    (SELECT COUNT(*) FROM information_schema.columns
      WHERE table_schema=DATABASE() AND table_name='supply_record' AND column_name='schedule_locked'
        AND column_type='tinyint unsigned' AND is_nullable='NO' AND column_default='0') AS lock_columns,
    (SELECT COUNT(*) FROM information_schema.table_constraints
      WHERE constraint_schema=DATABASE() AND table_name='supply_record'
        AND constraint_name='chk_supply_schedule_locked' AND enforced='YES') AS lock_checks,
    (SELECT COUNT(*) FROM information_schema.columns
      WHERE table_schema=DATABASE() AND table_name='supply_schedule_capacity') AS capacity_columns,
    (SELECT COUNT(*) FROM (
        SELECT index_name FROM information_schema.statistics
         WHERE table_schema=DATABASE() AND table_name='supply_schedule_capacity' AND non_unique=0
           AND index_name='uk_schedule_line_day'
         GROUP BY index_name HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index)='line_id,biz_date'
    ) AS unique_keys) AS line_day_keys;

-- 每组异常数量应为 0。若有历史异常，与升级前留档核实，不自动改写。
WITH active_plans AS (
    SELECT line_id,biz_date,capacity,quantity,factory_id,production_id,order_id
      FROM supply_record WHERE deleted=0 AND kind='Schedule' AND status IN ('DRAFT','APPROVED','POSTED')
), daily AS (
    SELECT line_id,biz_date,MIN(capacity) AS lowest,MAX(capacity) AS highest,SUM(quantity) AS planned
      FROM active_plans GROUP BY line_id,biz_date
), assigned AS (
    SELECT production_id,SUM(quantity) AS planned FROM active_plans GROUP BY production_id
)
SELECT
    (SELECT COUNT(*) FROM supply_schedule_capacity c
     LEFT JOIN partner_factory_line f ON f.id=c.line_id AND f.factory_id=c.factory_id AND f.deleted=0
     WHERE f.id IS NULL) AS bad_line,
    (SELECT COUNT(*) FROM daily d LEFT JOIN supply_schedule_capacity c
       ON c.line_id=d.line_id AND c.biz_date=d.biz_date
     WHERE d.lowest<>d.highest OR d.planned>d.lowest OR c.capacity<>d.lowest) AS bad_capacity,
    (SELECT COUNT(*) FROM active_plans p
     LEFT JOIN trade_order_line l ON l.id=p.production_id AND l.order_id=p.order_id AND l.deleted=0
     LEFT JOIN partner_factory_line f ON f.id=p.line_id AND f.factory_id=p.factory_id AND f.deleted=0
     WHERE l.id IS NULL OR f.id IS NULL OR p.capacity IS NULL OR p.quantity IS NULL
        OR p.quantity<=0 OR p.capacity<=0) AS bad_source,
    (SELECT COUNT(*) FROM assigned a JOIN trade_order_line l ON a.production_id=l.id
     WHERE a.planned>l.quantity) AS over_assigned;

-- 隔离样例。输入 15 件，预期第一天 5 件，第二天停产，第三天 10 件。
SELECT c.biz_date,c.capacity,COALESCE(SUM(r.quantity),0) AS occupied,
       c.capacity-COALESCE(SUM(r.quantity),0) AS available,
       COALESCE(SUM(IF(r.schedule_locked=1,r.quantity,0)),0) AS locked_quantity
  FROM supply_schedule_capacity c LEFT JOIN supply_record r
    ON r.line_id=c.line_id AND r.biz_date=c.biz_date AND r.kind='Schedule' AND r.deleted=0
   AND r.status IN ('DRAFT','APPROVED','POSTED')
 WHERE BINARY DATABASE()='di_plus_p0second' AND c.id BETWEEN 862812570000003 AND 862812570000005
 GROUP BY c.id,c.biz_date,c.capacity ORDER BY c.biz_date;

-- 锁排、解锁或顺延后检查日期、状态和版本；每笔库存变动应为 0，订单行已排总量不得超过 20。
SELECT r.number,r.biz_date,r.quantity,r.schedule_locked,r.status,r.version,
       SUM(r.quantity) OVER () AS planned_total,
       (SELECT COALESCE(SUM(e.delta),0) FROM supply_event e WHERE e.record_id=r.id) AS stock_delta
  FROM supply_record r JOIN trade_order t ON t.id=r.order_id AND t.order_no='DEMO-MO-SPLIT'
 WHERE BINARY DATABASE()='di_plus_p0second' AND t.id=862812570000001 AND r.production_id=862812570000002
   AND r.kind='Schedule' AND r.deleted=0 AND r.status IN ('DRAFT','APPROVED','POSTED')
 ORDER BY r.biz_date,r.id LIMIT 100;
