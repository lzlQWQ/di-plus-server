-- 只读，MySQL 8。停写后先执行第 1 组并保留结果，执行 V20261228.47 后再运行 1、2 组。
-- 仅在演示库完成 demo-material-month.sql 后运行 3、4 组。不要对既有业务仓试结账。

-- 1. 原状态、已结数、版本合计与流水数不变。新增列及已启用约束各由 0 变 1。
SELECT DATABASE() AS db_name,
       (SELECT COUNT(*) FROM stock_month) AS states,
       (SELECT COUNT(*) FROM stock_month WHERE closed=1) AS closed_states,
       (SELECT COALESCE(SUM(version),0) FROM stock_month) AS revision_sum,
       (SELECT COUNT(*) FROM supply_event) AS events,
       (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema=DATABASE() AND table_name='stock_month' AND column_name='stock_type'
          AND column_type='varchar(16)' AND is_nullable='NO' AND column_default='finished'
          AND collation_name='utf8mb4_0900_as_cs') AS type_columns,
       (SELECT COUNT(*) FROM information_schema.table_constraints
        WHERE table_schema=DATABASE() AND table_name='stock_month' AND constraint_name='ck_stock_month_type'
          AND constraint_type='CHECK' AND enforced='YES') AS type_checks;
-- uk_stock_month 唯一索引从 warehouse_id,period_start 变为 warehouse_id,stock_type,period_start。
SELECT index_name,non_unique,GROUP_CONCAT(column_name ORDER BY seq_in_index) AS key_columns
FROM information_schema.statistics
WHERE table_schema=DATABASE() AND table_name='stock_month'
GROUP BY index_name,non_unique ORDER BY index_name;

-- 2. 升级刚结束时物料状态为 0，原成品各项与第 1 组一致。之后任何类别都不应有断月或孤仓。
SELECT COUNT(CASE WHEN stock_type='material' THEN 1 END) AS material_states,
       COUNT(CASE WHEN stock_type='finished' THEN 1 END) AS finished_states,
       COUNT(CASE WHEN stock_type='finished' AND closed=1 THEN 1 END) AS finished_closed,
       COALESCE(SUM(CASE WHEN stock_type='finished' THEN version END),0) AS finished_revision_sum
FROM stock_month;
SELECT COUNT(*) AS invalid_period_groups
FROM (
    SELECT s.warehouse_id,s.stock_type
    FROM stock_month s LEFT JOIN basic_warehouse w ON w.id=s.warehouse_id AND w.deleted=0
    GROUP BY s.warehouse_id,s.stock_type
    HAVING COUNT(w.id)<>COUNT(*) OR COUNT(CASE WHEN s.closed=1 THEN 1 END)
       <>COALESCE(TIMESTAMPDIFF(MONTH,MIN(s.period_start),MAX(CASE WHEN s.closed=1 THEN s.period_start END))+1,0)
) bad;

-- 3. 初始 2 张已过账单、3 行；各行过账后净变化依次为 +12.5 米、+80 粒、-2.5 米。
-- 冲销、再过账可能多于一笔流水，净额应始终与当前单据状态、方向一致。
WITH movements AS (
    SELECT d.id,d.number,d.status,d.kind,l.biz_seq,l.unit,l.quantity,
           COUNT(e.id) AS event_count,COALESCE(SUM(e.delta),0) AS net
    FROM stock_document d JOIN stock_line l ON l.document_id=d.id AND l.deleted=0
    LEFT JOIN supply_event e ON e.record_id=l.id AND e.lot_id=COALESCE(l.lot_id,l.id) AND e.delta<>0
    WHERE d.deleted=0 AND d.warehouse_id=862812470000001
      AND (d.id,d.number) IN ((862812470000003,'DEMO-MON-IN'),(862812470000004,'DEMO-MON-OUT'))
    GROUP BY d.id,d.number,d.status,d.kind,l.id,l.biz_seq,l.unit,l.quantity
)
SELECT number,status,biz_seq,quantity,unit,event_count,net,
       IF(net=CASE WHEN status<>'POSTED' THEN 0 WHEN kind='otherin' THEN quantity ELSE -quantity END,'符合','请复核') AS result
FROM movements ORDER BY id,biz_seq;

-- 4. 以首笔实际流水月份为起点，同时核对下月承接、后续操作月和当前月。
-- 首月面料 0+12.5-2.5=10 米，辅料 0+80-0=80 粒；初始下月期初分别 10 米和 80 粒，未发生额外出入时结余不变。
-- 月结与反结仅更改 material 的状态和版本，不改流水、数量或同仓 finished 状态。
WITH lots AS (
    SELECT r.id,r.warehouse_id,r.batch,r.unit
    FROM supply_record r
    WHERE r.deleted=0 AND r.kind='StockLot' AND r.id=r.lot_id AND r.warehouse_id=862812470000001
      AND (r.id,r.batch) IN ((862812470000005,'DEMO-MON-F'),(862812470000006,'DEMO-MON-A'))
), movements AS (
    SELECT l.id,e.delta,CAST(DATE_FORMAT(e.event_time,'%Y-%m-01') AS DATE) AS period_start
    FROM lots l JOIN supply_event e ON e.lot_id=l.id AND e.delta<>0
), periods AS (
    SELECT period_start FROM movements
    UNION SELECT DATE_ADD(MIN(period_start),INTERVAL 1 MONTH) FROM movements
    UNION SELECT CAST(DATE_FORMAT(UTC_TIMESTAMP()+INTERVAL 8 HOUR,'%Y-%m-01') AS DATE)
), ledger AS (
    SELECT l.warehouse_id,p.period_start,l.batch,l.unit,
           SUM(IF(m.period_start<p.period_start,m.delta,0)) AS opening,
           SUM(IF(m.period_start=p.period_start AND m.delta>0,m.delta,0)) AS inbound,
           SUM(IF(m.period_start=p.period_start AND m.delta<0,-m.delta,0)) AS outbound,
           SUM(m.delta) AS closing
    FROM lots l CROSS JOIN periods p JOIN movements m ON m.id=l.id AND m.period_start<=p.period_start
    GROUP BY l.id,l.warehouse_id,p.period_start,l.batch,l.unit
)
SELECT l.period_start,l.batch,l.unit,l.opening,l.inbound,l.outbound,l.closing,
       IF(s.closed=1,'已月结','试算') AS month_status,COALESCE(s.version,0) AS state_version
FROM ledger l LEFT JOIN stock_month s
  ON s.warehouse_id=l.warehouse_id AND s.stock_type='material' AND s.period_start=l.period_start
ORDER BY l.period_start,l.batch;
