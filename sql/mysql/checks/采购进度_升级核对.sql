-- V20261228.46 只读核对。先核结构和历史连续性，再按演示采购行核对实收、合格、入退库及过账流水。
-- 1. 新表应有 17 列、主键、采购行修订号唯一键、采购单索引及两个检查约束。首次升级后尚无记录。
SELECT COUNT(*) AS column_count, SUM(column_comment='') AS missing_comments
FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='purchase_progress_event';
SELECT constraint_name,constraint_type,enforced FROM information_schema.table_constraints
WHERE table_schema=DATABASE() AND table_name='purchase_progress_event' ORDER BY constraint_name;
SELECT index_name,non_unique,GROUP_CONCAT(column_name ORDER BY seq_in_index) AS indexed_columns
FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='purchase_progress_event'
GROUP BY index_name,non_unique ORDER BY index_name;
SELECT COUNT(*) AS progress_records FROM purchase_progress_event;

-- 2. 应为空。历史订单即使后续停用或逻辑删除，也必须能找到原始单头和采购行。
-- 行修订号从 1 连续增长，复核后只能撤销，撤销后方可再改备注。复核、撤销均不改备注。
WITH history AS (
    SELECT e.*,
        ROW_NUMBER() OVER w AS expected_revision,
        LAG(reviewed,1,0) OVER w AS was_reviewed,
        LAG(remark1) OVER w AS previous1,LAG(remark2) OVER w AS previous2,
        LAG(remark3) OVER w AS previous3,LAG(remark4) OVER w AS previous4,LAG(remark5) OVER w AS previous5
    FROM purchase_progress_event e
    WINDOW w AS (PARTITION BY purchase_id ORDER BY revision)
)
SELECT e.id,e.order_id,e.purchase_id,e.revision,e.`action`
FROM history e
LEFT JOIN trade_order h ON h.id=e.order_id AND h.kind IN ('FABRIC_PURCHASE','ACCESSORY_PURCHASE')
LEFT JOIN trade_order_line l ON l.id=e.purchase_id AND l.order_id=e.order_id
WHERE h.id IS NULL OR l.id IS NULL OR e.expected_revision<>e.revision
   OR e.was_reviewed<>(e.`action`='UNREVIEW')
   OR (e.`action`<>'NOTE' AND e.revision>1 AND NOT (
       e.remark1<=>e.previous1 AND e.remark2<=>e.previous2 AND e.remark3<=>e.previous3
       AND e.remark4<=>e.previous4 AND e.remark5<=>e.previous5));

-- 3. demo.sql 和 demo-purchase-progress.sql 初始应有两行，seeded=1、最新修订号 1、未复核。
-- 经页面操作后修订号按办理次数递增。两行若已由业务人员维护，演示脚本不会覆盖，seeded 可为 0。
SELECT h.order_no,l.id AS purchase_id,
       IF(first_note.id=862812460000001+(l.id-860724000003311) AND first_note.`action`='NOTE'
          AND first_note.create_by=860723000000031 AND first_note.remark5='DEMO · 采购进度跟进',1,0) AS seeded,
       last_change.revision AS latest_revision,last_change.reviewed
FROM trade_order h JOIN trade_order_line l ON l.order_id=h.id AND l.deleted=0
LEFT JOIN purchase_progress_event first_note ON first_note.purchase_id=l.id AND first_note.revision=1
LEFT JOIN purchase_progress_event last_change ON last_change.purchase_id=l.id
    AND last_change.revision=(SELECT MAX(e.revision) FROM purchase_progress_event e WHERE e.purchase_id=l.id)
WHERE h.deleted=0 AND (h.order_no,l.id) IN (('DEMO-FC-WMS',860724000003311),('DEMO-AC-WMS',860724000003312));

-- 4. 初始面料订 100、收 75、合格 70、净入 68、尚欠 32。辅料订 1000、收 650、合格及净入 640、尚欠 360。
-- 草稿送货和收货不计实绩，采购前检及复检不重复计量。净入与入退库流水应始终相等，variance=0。
-- 此处不计领补退料等其他出入库，故采购净入量与仓库当前实存可以不同。
WITH purchases AS (
    SELECT h.order_no,l.id AS purchase_id,l.order_id,l.quantity
    FROM trade_order h JOIN trade_order_line l ON l.order_id=h.id AND l.deleted=0
    WHERE h.deleted=0 AND (h.order_no,l.id) IN (('DEMO-FC-WMS',860724000003311),('DEMO-AC-WMS',860724000003312))
), progress_docs AS (
    SELECT r.id,r.purchase_id,r.kind,r.status,r.quantity,r.rejected,r.source_type
    FROM purchases p JOIN supply_record r ON r.purchase_id=p.purchase_id AND r.purchase_order_id=p.order_id AND r.deleted=0
), totals AS (
    SELECT purchase_id,
           SUM(IF(kind IN ('FabricDelivery','AccessoryDelivery') AND status='APPROVED',quantity,0)) AS delivered,
           SUM(IF(kind='Receipt' AND status='APPROVED',quantity,0)) AS received,
           SUM(IF(kind IN ('Quality','FabricQuality','AccessoryQuality') AND status='APPROVED'
                  AND COALESCE(source_type,'RECEIPT')='RECEIPT',quantity-COALESCE(rejected,0),0)) AS qualified,
           SUM(IF(kind='Inbound' AND status='POSTED',quantity,0)) AS inbound,
           SUM(IF(kind='Return' AND status='POSTED',quantity,0)) AS returned
    FROM progress_docs GROUP BY purchase_id
), movements AS (
    SELECT r.purchase_id,SUM(e.delta) AS event_net FROM progress_docs r JOIN supply_event e ON e.record_id=r.id
    WHERE r.kind IN ('Inbound','Return') GROUP BY r.purchase_id
)
SELECT p.order_no,p.quantity,t.delivered,t.received,t.qualified,t.inbound,t.returned,
       t.inbound-t.returned AS net_qty,p.quantity-t.inbound+t.returned AS pending_qty,
       m.event_net,t.inbound-t.returned-COALESCE(m.event_net,0) AS variance
FROM purchases p LEFT JOIN totals t ON t.purchase_id=p.purchase_id LEFT JOIN movements m ON m.purchase_id=p.purchase_id
ORDER BY p.purchase_id;
