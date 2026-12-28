-- 只读核对，使用已执行 demo-mps-cost.sql 的隔离库。
-- 初始应有排产和报工各一条，同一制单同一配码行各 2 件。报工不再次占用下达量。
SELECT h.number AS mps_number, l.seq, l.quantity AS issued, r.kind, r.number, r.status,
       r.quantity, r.rejected, r.production_id = l.production_line_id AS same_production_line
FROM mps_order h
JOIN mps_line l ON l.order_id = h.id AND l.deleted = 0
JOIN supply_record r ON r.mps_line_id = l.id AND r.deleted = 0
WHERE h.number = 'DEMO-MPS-COST' AND h.deleted = 0
ORDER BY l.seq,r.id;

-- 预期空集。排产及外发加工分别核量，外发按工序区分。作废和冲销已释放。
SELECT r.kind,r.process_id,r.mps_line_id
FROM supply_record r
LEFT JOIN mps_line l ON l.id = r.mps_line_id AND l.deleted = 0 AND l.production_line_id = r.production_id
LEFT JOIN mps_order h ON h.id = l.order_id AND h.deleted = 0 AND h.status = 'APPROVED'
    AND h.production_id = r.order_id
WHERE r.deleted = 0 AND r.status IN ('DRAFT','APPROVED') AND r.kind IN ('Schedule','Outsource')
    AND r.mps_line_id IS NOT NULL
GROUP BY r.kind,r.process_id,r.mps_line_id
HAVING COUNT(*) <> COUNT(h.id) OR SUM(r.quantity) > MAX(l.quantity);

-- 预期空集。报工与验收必须沿用对应上游的制单行和生产明细，不能超出已审来源。
SELECT c.kind,c.source_id
FROM supply_record c
LEFT JOIN supply_record p ON p.id = c.source_id AND p.deleted = 0 AND p.status = 'APPROVED'
    AND p.kind = IF(c.kind = 'Progress','Schedule','Outsource')
    AND p.mps_line_id = c.mps_line_id AND p.production_id = c.production_id
WHERE c.deleted = 0 AND c.status IN ('DRAFT','APPROVED') AND c.kind IN ('Progress','Accept')
    AND (c.mps_line_id IS NOT NULL OR EXISTS (
        SELECT 1 FROM supply_record s WHERE s.id = c.source_id AND s.deleted = 0 AND s.mps_line_id IS NOT NULL
    ))
GROUP BY c.kind,c.source_id
HAVING COUNT(*) <> COUNT(p.id) OR SUM(c.quantity) > MAX(p.quantity);
