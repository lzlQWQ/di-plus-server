-- 只读。隔离库 di_plus_p0second 执行 demo-mps-cost.sql 后核对，确认与撤销各重跑一次。
-- 只有成本版本和确认状态随办理变化。源业务未变更时应为 47.60 元、23.80 元/件，批次余量 2 米与 4 粒。
WITH chosen AS (
    SELECT h.id, h.number, h.total_quantity, h.production_id
    FROM mps_order h JOIN trade_order t ON t.id=h.production_id AND t.deleted=0
    WHERE BINARY DATABASE()='di_plus_p0second' AND h.id=862812590000030 AND h.number='DEMO-MPS-COST'
        AND h.status='APPROVED' AND h.deleted=0 AND t.order_no='DEMO-COST-MO'
), actual AS (
    SELECT s.mps_id, m.accessory_flag,
        SUM(IF(s.kind='Refund',-s.quantity,s.quantity)*s.unit_cost*p.exchange_rate) AS amount,
        SUM(s.unit_cost IS NULL OR p.exchange_rate IS NULL OR p.exchange_rate<=0) AS missing_prices,
        SUM(IF(s.kind='Refund',-s.quantity,s.quantity)) AS net_quantity
    FROM chosen h JOIN supply_record s ON s.mps_id=h.id AND s.kind IN ('Issue','Extra','Refund')
        AND s.deleted=0 AND s.status='POSTED'
    JOIN material_item m ON m.id=s.material_id AND m.deleted=0
    JOIN trade_order p ON p.id=s.purchase_order_id AND p.deleted=0
    GROUP BY s.mps_id,m.accessory_flag
), progress AS (
    SELECT h.id, SUM(s.quantity-s.rejected) AS accepted
    FROM chosen h JOIN mps_line l ON l.order_id=h.id AND l.deleted=0
    JOIN supply_record s ON s.mps_line_id=l.id AND s.production_id=l.production_line_id
        AND s.kind='Progress' AND s.status='APPROVED' AND s.deleted=0
    GROUP BY h.id
), labor AS (
    SELECT p.id,p.accepted*SUM(s.price) AS amount
    FROM progress p JOIN mps_step s ON s.order_id=p.id AND s.deleted=0
    GROUP BY p.id,p.accepted HAVING COUNT(s.price)=COUNT(*)
), totals AS (
    SELECT h.number,h.total_quantity,f.net_quantity AS fabric_quantity,a.net_quantity AS accessory_quantity,
        f.amount AS fabric_cost,a.amount AS accessory_cost,l.amount AS labor_cost,
        IF(f.missing_prices+a.missing_prices=0,f.amount+a.amount+l.amount,NULL) AS expected_total
    FROM chosen h LEFT JOIN actual f ON f.mps_id=h.id AND f.accessory_flag=0
    LEFT JOIN actual a ON a.mps_id=h.id AND a.accessory_flag=1
    LEFT JOIN labor l ON l.id=h.id
)
SELECT t.number,t.total_quantity,t.fabric_quantity,t.accessory_quantity,t.fabric_cost,t.accessory_cost,
       t.labor_cost,t.expected_total,t.expected_total/t.total_quantity AS expected_unit_cost,
       IF(t.expected_total=47.60 AND t.total_quantity=2 AND t.fabric_quantity=2
          AND t.accessory_quantity=4,'通过','请核对源单、价格与业务状态') AS verification
FROM totals t;

-- 应存在两条原批次、5 条过账流水。领取负数、退料正数，合计后回查当前余额。
SELECT s.number, s.batch, COUNT(*) AS posted_movements, SUM(e.delta) AS balance,
       IF(SUM(e.delta)=IF(s.id=862812590000042,2,4),'通过','请核对后续库存操作') AS verification
FROM supply_record s JOIN supply_event e ON e.lot_id=s.id AND e.delta<>0
WHERE BINARY DATABASE()='di_plus_p0second' AND s.id IN (862812590000042,862812590000047)
    AND s.kind='Inbound' AND s.deleted=0
GROUP BY s.id,s.number,s.batch ORDER BY s.id;

-- 首次试算无行，确认后 1 行，撤销后 2 行。事件序号连续，固化依据中 3 条领退料和 1 条报工。
SELECT e.revision,e.confirmed,e.create_time,JSON_LENGTH(e.result,'$.sources') AS source_rows,
       IF(e.revision=ROW_NUMBER() OVER (ORDER BY e.revision) AND e.confirmed=MOD(e.revision,2)
          AND JSON_LENGTH(e.result,'$.sources')=4 AND CHAR_LENGTH(e.fingerprint)=64,'通过','请复核核算历史') AS verification
FROM mps_cost e JOIN mps_order h ON h.id=e.mps_id AND h.deleted=0
WHERE BINARY DATABASE()='di_plus_p0second' AND h.id=862812590000030 AND h.number='DEMO-MPS-COST'
ORDER BY e.revision DESC;
