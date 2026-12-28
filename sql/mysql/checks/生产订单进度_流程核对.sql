-- 只读核对。MySQL 8，供有权核验来源的开发人员在隔离库执行。只取明确的演示来源；
-- 受限用户的页面/Excel/API 还要独立验证过滤结果，不以这些全来源数字推断其可见范围。
-- 1. 新样例首次导入应为 1 单、2 行、2 项 BOM、3 件。重跑脚本返回 0 新增。
SELECT COUNT(*) AS order_count,
       (SELECT COUNT(*) FROM trade_order_line WHERE order_id=862812560000001 AND deleted=0) AS line_count,
       (SELECT COUNT(*) FROM trade_order_bom WHERE order_id=862812560000001 AND deleted=0) AS bom_count,
       (SELECT SUM(quantity) FROM trade_order_line WHERE order_id=862812560000001 AND deleted=0) AS total_qty
FROM trade_order WHERE id=862812560000001 AND order_no='DEMO-MO-TRACK'
    AND kind='PRODUCTION_ORDER' AND deleted=0;

-- 2. 先分来源按生产行汇总。报工数不增加入库数，自制入库和外协退货只计过账项。
-- DEMO-MO-TRACK 初始淘宝 1、海外 2，两个 PO 都逾期未完。DEMO-MO-MPS 首批草稿不计，
-- 审核后下达 3 和 2。DEMO-MO-WMS 初始报工合格 58，外协单和自制入库草稿不计完工。
WITH styles AS (
    SELECT h.id AS order_id,h.order_no,h.delivery_date,l.id AS line_id,l.position_no,l.po,l.color,l.size_name,
           CAST(l.quantity AS DECIMAL(38,8)) AS ordered
    FROM trade_order h JOIN trade_order_line l ON l.order_id=h.id AND l.deleted=0
    WHERE h.kind='PRODUCTION_ORDER' AND h.deleted=0 AND h.status IN ('APPROVED','FINANCED','CLOSED')
        AND (h.id,h.order_no) IN ((862812560000001,'DEMO-MO-TRACK'),(862812430000001,'DEMO-MO-MPS'),
                                  (860724000003300,'DEMO-MO-WMS'),(860724000002400,'DEMO-MO-PLAN'))
), issued AS (
    SELECT s.line_id,SUM(m.quantity) AS qty
    FROM styles s JOIN mps_line m ON m.production_line_id=s.line_id AND m.deleted=0
    JOIN mps_order h ON h.id=m.order_id AND h.production_id=s.order_id AND h.status='APPROVED' AND h.deleted=0
    GROUP BY s.line_id
), reported AS (
    SELECT s.line_id,r.id,CAST(r.quantity AS DECIMAL(36,10))-COALESCE(r.rejected,0) AS good_qty
    FROM styles s JOIN supply_record r ON r.production_id=s.line_id AND r.order_id=s.order_id
        AND r.kind='Progress' AND r.status='APPROVED' AND r.deleted=0
), self_received AS (
    SELECT r.line_id,SUM(l.quantity) AS qty
    FROM reported r JOIN stock_line l ON l.progress_id=r.id AND l.deleted=0
    JOIN stock_document d ON d.id=l.document_id AND d.kind='selfin' AND d.status='POSTED' AND d.deleted=0
    GROUP BY r.line_id
), process_received AS (
    SELECT s.line_id,i.id,i.quantity
    FROM styles s JOIN cooperation_line a ON a.production_line_id=s.line_id AND a.line_type='OUTPUT' AND a.deleted=0
    JOIN cooperation_document h ON h.id=a.document_id AND h.kind='process' AND h.production_id=s.order_id AND h.deleted=0
    JOIN cooperation_line i ON i.source_line_id=a.id AND i.deleted=0
    JOIN cooperation_document d ON d.id=i.document_id AND d.kind='processin' AND d.status='POSTED' AND d.deleted=0
), process_net AS (
    SELECT line_id,SUM(qty) AS qty FROM (
        SELECT line_id,CAST(quantity AS DECIMAL(38,8)) AS qty FROM process_received
        UNION ALL
        SELECT i.line_id,-CAST(l.quantity AS DECIMAL(38,8))
        FROM process_received i JOIN cooperation_line l ON l.source_line_id=i.id AND l.deleted=0
        JOIN cooperation_document d ON d.id=l.document_id AND d.kind='processreturn' AND d.status='POSTED' AND d.deleted=0
    ) AS movements GROUP BY line_id
), summary AS (
    SELECT s.*,COALESCE(i.qty,0) AS issued_qty,COALESCE(r.qty,0) AS reported_qty,
           COALESCE(p.qty,0) AS outsourced_qty,COALESCE(f.qty,0)+COALESCE(p.qty,0) AS stock_in_qty
    FROM styles s LEFT JOIN issued i ON i.line_id=s.line_id
    LEFT JOIN (SELECT line_id,SUM(good_qty) AS qty FROM reported GROUP BY line_id) r ON r.line_id=s.line_id
    LEFT JOIN self_received f ON f.line_id=s.line_id
    LEFT JOIN process_net p ON p.line_id=s.line_id
)
SELECT order_no,position_no,po,color,size_name,ordered,issued_qty,reported_qty,outsourced_qty,stock_in_qty,
       GREATEST(0,ordered-stock_in_qty) AS pending_qty,
       (stock_in_qty>=ordered) AS completed,
       (delivery_date<CURRENT_DATE AND stock_in_qty<ordered) AS overdue
FROM summary ORDER BY order_no,position_no;

-- 3. 仅核对示例中不限定款色和款码的 BOM。按 PO 和生产行匹配，绝不跨行、跨单位相加。
-- DEMO-MO-TRACK 初始共 3 项需求，淘宝 1 米、海外 2 米及 4 粒。先审核淘宝 1 米库存
-- 抵扣，该行齐料。再关联抵扣领 1 米并过账，仍为 1 米。退回后重新出现缺口。
-- DEMO-MO-WMS 初始面料已满足 27 米（库存抵扣 30 减转领 20，再加领用 20 减退回 3）。
-- 在途 5、补料 1、申购和采购分摊不得叠加。DEMO-MO-PLAN 淘宝 S 需 61.8 米，303 粒。
WITH demand AS (
    SELECT h.order_no,h.id AS order_id,l.position_no,l.id AS line_id,l.po,l.size_name,b.id AS bom_id,
           b.material_code,b.unit_name,ROUND(l.quantity*b.quantity*(1+COALESCE(b.loss_rate,0)/100),8) AS needed
    FROM trade_order h JOIN trade_order_line l ON l.order_id=h.id AND l.deleted=0
    JOIN trade_order_bom b ON b.order_id=h.id AND b.item_id=l.item_id AND b.deleted=0
        AND (COALESCE(b.po,'')='' OR b.po=l.po) AND COALESCE(b.style_color,'')='' AND COALESCE(b.style_size,'')=''
    WHERE h.kind='PRODUCTION_ORDER' AND h.deleted=0 AND h.status IN ('APPROVED','FINANCED','CLOSED')
        AND (h.id,h.order_no) IN ((862812560000001,'DEMO-MO-TRACK'),(862812430000001,'DEMO-MO-MPS'),
                                  (860724000003300,'DEMO-MO-WMS'),(860724000002400,'DEMO-MO-PLAN'))
), uses_by_hold AS (
    SELECT i.reservation_id,SUM(i.quantity) AS reserved
    FROM demand d JOIN supply_record i ON i.order_id=d.order_id AND i.bom_id=d.bom_id AND i.style_line_id=d.line_id
        AND i.kind='Issue' AND i.reservation_id IS NOT NULL AND i.status IN ('DRAFT','APPROVED','POSTED') AND i.deleted=0
    GROUP BY i.reservation_id
), availability AS (
    SELECT d.line_id,d.bom_id,SUM(CASE
        WHEN s.kind='Hold' THEN GREATEST(0,CAST(s.quantity AS DECIMAL(36,10))-COALESCE(u.reserved,0))
        WHEN s.kind='Issue' THEN s.quantity
        WHEN s.kind='Refund' AND original.id IS NOT NULL THEN -CAST(s.quantity AS DECIMAL(36,10))
        ELSE 0 END) AS supplied
    FROM demand d JOIN supply_record s ON s.order_id=d.order_id AND s.bom_id=d.bom_id AND s.style_line_id=d.line_id
        AND s.deleted=0 AND ((s.kind='Hold' AND s.status='APPROVED') OR (s.kind IN ('Issue','Refund') AND s.status='POSTED'))
    LEFT JOIN uses_by_hold u ON u.reservation_id=s.id
    LEFT JOIN supply_record original ON original.id=s.source_id AND original.kind='Issue' AND original.status='POSTED'
        AND original.deleted=0 AND original.order_id=d.order_id AND original.bom_id=d.bom_id AND original.style_line_id=d.line_id
    GROUP BY d.line_id,d.bom_id
)
SELECT d.order_no,d.position_no,d.po,d.size_name,d.material_code,d.unit_name,d.needed,COALESCE(a.supplied,0) AS supplied_qty,
       GREATEST(0,d.needed-COALESCE(a.supplied,0)) AS shortage_qty,COALESCE(a.supplied,0)>=d.needed AS ready
FROM demand d LEFT JOIN availability a ON a.line_id=d.line_id AND a.bom_id=d.bom_id
ORDER BY d.order_no,d.position_no,d.bom_id;
