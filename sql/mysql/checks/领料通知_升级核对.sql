-- 只读核对 V20261228.44。前三列应分别为 notice_document 19/5、notice_line 13/4、notice_allocation 11/4。
SELECT c.table_name,COUNT(*) AS columns_in_table,
       (SELECT COUNT(DISTINCT s.index_name) FROM information_schema.statistics s
        WHERE s.table_schema=DATABASE() AND s.table_name=c.table_name AND s.index_name<>'PRIMARY') AS extra_indexes,
       SUM(c.column_comment='') AS missing_comments
FROM information_schema.columns c
WHERE c.table_schema=DATABASE() AND c.table_name IN ('notice_document','notice_line','notice_allocation')
GROUP BY c.table_name ORDER BY c.table_name;

-- 仅列出本次两张演示及备注以 DEMO-NOTICE- 开头的浏览器核对单。首次应为 2 米、12 粒，两行均未占批次。
-- 通知配库占用与下游单占用互斥。下游作废、冲销后保留转单关系，不能根据关系行数推断可用库存。
SELECT d.number,d.kind,d.status,d.deleted,d.source_type,d.total_quantity,l.sort_order,l.quantity,
       COALESCE(SUM(IF(d.status='ALLOCATED' AND d.deleted=0 AND a.target_id IS NULL,a.quantity,0)),0) AS notice_reserved,
       COALESCE(SUM(IF(a.target_id IS NOT NULL,a.quantity,0)),0) AS transferred_ever
FROM notice_document d
LEFT JOIN notice_line l ON l.document_id=d.id
LEFT JOIN notice_allocation a ON a.line_id=l.id AND a.document_id=d.id
WHERE d.number IN ('DEMO-NOTICE-F','DEMO-NOTICE-A') OR d.remark LIKE 'DEMO-NOTICE-%'
GROUP BY d.id,l.id ORDER BY d.number,l.sort_order LIMIT 100;

-- 所有异常计数应为零。逐行核对完整配库，不用整单相抵；已转出后作废的通知可以保留历史关联。
SELECT
    (SELECT COUNT(*) FROM notice_document d WHERE d.deleted=0 AND
        d.total_quantity<>COALESCE((SELECT SUM(l.quantity) FROM notice_line l WHERE l.document_id=d.id),0)) AS bad_total,
    (SELECT COUNT(*) FROM notice_line l LEFT JOIN notice_document d ON d.id=l.document_id
        WHERE d.id IS NULL OR ((d.source_type='plan')<>(l.bom_id IS NOT NULL))) AS bad_source,
    (SELECT COUNT(*) FROM notice_line l JOIN notice_document d ON d.id=l.document_id
        WHERE d.deleted=0 AND d.status IN ('ALLOCATED','TRANSFERRED') AND
          l.quantity<>COALESCE((SELECT SUM(a.quantity) FROM notice_allocation a WHERE a.line_id=l.id),0)) AS bad_allocation,
    (SELECT COUNT(*) FROM notice_allocation a
        LEFT JOIN notice_line l ON l.id=a.line_id AND l.document_id=a.document_id
        LEFT JOIN notice_document d ON d.id=a.document_id
        LEFT JOIN supply_record r ON r.id=a.lot_id AND r.warehouse_id=d.warehouse_id AND r.material_id=l.material_id
        WHERE l.id IS NULL OR d.id IS NULL OR r.id IS NULL
           OR (a.target_id IS NULL AND (d.status<>'ALLOCATED' OR d.deleted<>0))
           OR (a.target_id IS NOT NULL AND d.status NOT IN ('TRANSFERRED','VOID'))) AS bad_batch;

-- 生产领料流水归入单头，外协领料流水归入用料行。配库转单不记账，过账后净变动为负，冲销后归零。
-- 仅看本批演示单据自身的净变动，不混入同批次其他单据。下游数量、批次、净变动检查应为 OK。
WITH target AS (
    SELECT d.number,a.id,a.lot_id,a.quantity,a.target_kind,a.target_id,
           COALESCE(s.number COLLATE utf8mb4_0900_as_cs,c.number) AS target_number,
           COALESCE(s.status COLLATE utf8mb4_0900_as_cs,c.status) AS target_status,
           COALESCE(s.quantity,l.quantity) AS target_qty,COALESCE(s.lot_id,l.stock_id) AS target_lot,
           COALESCE(s.id,l.id) AS event_record
    FROM notice_document d JOIN notice_allocation a ON a.document_id=d.id AND a.target_id IS NOT NULL
    LEFT JOIN supply_record s ON a.target_kind='Issue' AND s.id=a.target_id AND s.kind='Issue'
    LEFT JOIN cooperation_document c ON a.target_kind<>'Issue' AND c.id=a.target_id AND c.kind=a.target_kind
    LEFT JOIN cooperation_line l ON l.document_id=c.id AND l.deleted=0 AND l.stock_id=a.lot_id
    WHERE d.number IN ('DEMO-NOTICE-F','DEMO-NOTICE-A') OR d.remark LIKE 'DEMO-NOTICE-%'
), movement AS (
    SELECT t.*,COALESCE((SELECT SUM(e.delta) FROM supply_event e
        WHERE e.record_id=t.event_record AND e.lot_id=t.lot_id),0) AS net_movement
    FROM target t
)
SELECT number,lot_id,quantity,target_kind,target_number,target_status,target_qty,net_movement,
       IF(target_lot=lot_id AND target_qty=quantity AND net_movement=IF(target_status='POSTED',0-CAST(quantity AS DECIMAL(24,8)),0),
          'OK','CHECK') AS accounting_result
FROM movement ORDER BY number,id LIMIT 100;

-- 分别在审核、配库、转单、过账、冲销后执行。实存为完整流水合计。这里只列通知预占，不包含其他业务预占。
SELECT r.batch,r.unit,
       (SELECT COALESCE(SUM(e.delta),0) FROM supply_event e WHERE e.lot_id=r.id) AS on_hand,
       (SELECT COALESCE(SUM(a.quantity),0) FROM notice_allocation a
        JOIN notice_document d ON d.id=a.document_id AND d.deleted=0 AND d.status='ALLOCATED'
        WHERE a.lot_id=r.id AND a.target_id IS NULL) AS notice_reserved
FROM supply_record r
WHERE (r.id,r.batch) IN ((860724000003412,'DEMO-M01'),(860724000003422,'DEMO-K01'))
ORDER BY r.id;
