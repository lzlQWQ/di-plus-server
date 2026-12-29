-- 仅查询。14 表应全部 ok=1，合计 120，页面 29 项均有两条或以上可区分样本。
-- 应在验收前检查，按业务日期 2026-12-29、月结 2026-12。权限过滤会改变页面可见行数。
WITH counts AS (
    SELECT 'basic_warehouse_rule' AS target, 2 AS expected, COUNT(*) AS actual FROM basic_warehouse_rule
        WHERE id BETWEEN 862912290000001 AND 862912290000002 AND create_by=860723000000030 AND name LIKE 'DEMO-T29-%' AND disabled_flag=1
    UNION ALL
    SELECT 'trade_order_task' AS target, 2 AS expected, COUNT(*) AS actual FROM trade_order_task
        WHERE id BETWEEN 862912290000011 AND 862912290000012 AND create_by=860723000000030 AND number=CONCAT('DEMO-T29-T',id-(862912290000000+10)) AND production_id=862812610000001
    UNION ALL
    SELECT 'finished_inspection' AS target, 2 AS expected, COUNT(*) AS actual FROM finished_inspection
        WHERE id BETWEEN 862912290000021 AND 862912290000022 AND create_by=860723000000030 AND number=CONCAT('DEMO-T29-I',id-(862912290000000+20)) AND mps_line_id=862812610000021
    UNION ALL
    SELECT 'finished_inspection_line' AS target, 8 AS expected, COUNT(*) AS actual FROM finished_inspection_line
        WHERE id BETWEEN 862912290000031 AND 862912290000038 AND create_by=860723000000030 AND inspection_id=862912290000000+21+FLOOR((id-(862912290000000+31))/4)
    UNION ALL
    SELECT 'sample_document' AS target, 16 AS expected, COUNT(*) AS actual FROM sample_document
        WHERE id BETWEEN 862912290000101 AND 862912290000128 AND create_by=860723000000030 AND MOD(id-862912290000000,20) BETWEEN 1 AND 8 AND number=CONCAT('DEMO-T29-S',MOD(id-862912290000000,20),IF(id<=862912290000000+108,1,2))
    UNION ALL
    SELECT 'sample_line' AS target, 18 AS expected, COUNT(*) AS actual FROM sample_line
        WHERE id BETWEEN 862912290000111 AND 862912290000139 AND create_by=860723000000030 AND MOD(id-862912290000000,20) BETWEEN 11 AND 19 AND document_id=id-IF(MOD(id-862912290000000,20)<=12,10,11)
    UNION ALL
    SELECT 'supply_record' AS target, 8 AS expected, COUNT(*) AS actual FROM supply_record
        WHERE id BETWEEN 862912290000201 AND 862912290000214 AND create_by=860723000000031 AND MOD(id-862912290000000,10) BETWEEN 1 AND 4 AND number=CONCAT(IF(id<=862912290000000+204,'DEMO-T29-D','DEMO-T29-Q'),MOD(id-862912290000000,10))
    UNION ALL
    SELECT 'supply_inspection_detail' AS target, 4 AS expected, COUNT(*) AS actual FROM supply_inspection_detail
        WHERE id BETWEEN 862912290000221 AND 862912290000224 AND create_by=860723000000031 AND inspection_id=id-10
    UNION ALL
    SELECT 'supply_event' AS target, 8 AS expected, COUNT(*) AS actual FROM supply_event
        WHERE id BETWEEN 862912290000231 AND 862912290000238 AND operator_id=860723000000031 AND record_id=id-IF(id<=862912290000000+234,30,24) AND delta=0 AND action_name='add'
    UNION ALL
    SELECT 'stock_document' AS target, 6 AS expected, COUNT(*) AS actual FROM stock_document
        WHERE id BETWEEN 862912290000301 AND 862912290000306 AND create_by=860723000000031 AND number=CONCAT('DEMO-T29-K',id-(862912290000000+300))
    UNION ALL
    SELECT 'stock_line' AS target, 6 AS expected, COUNT(*) AS actual FROM stock_line
        WHERE id BETWEEN 862912290000311 AND 862912290000316 AND create_by=860723000000031 AND document_id=id-10
    UNION ALL
    SELECT 'finance_document' AS target, 18 AS expected, COUNT(*) AS actual FROM finance_document
        WHERE id BETWEEN 862912290000401 AND 862912290000418 AND create_by=860723000000031 AND number=CONCAT('DEMO-T29-F',LPAD(id-(862912290000000+400),2,'0'))
    UNION ALL
    SELECT 'finance_line' AS target, 18 AS expected, COUNT(*) AS actual FROM finance_line
        WHERE id BETWEEN 862912290000431 AND 862912290000448 AND create_by=860723000000031 AND document_id=id-30
    UNION ALL
    SELECT 'finance_entry' AS target, 4 AS expected, COUNT(*) AS actual FROM finance_entry
        WHERE id BETWEEN 862912290000461 AND 862912290000464 AND create_by=860723000000031 AND document_id=id-60 AND event_type='POSTED' AND amount=base_amount AND amount>0
)
SELECT target,expected,actual,expected=actual AS ok FROM counts
UNION ALL SELECT 'TOTAL',120,SUM(actual),SUM(actual)=120 AND MIN(actual=expected)=1 FROM counts;

-- 页面核对以实际号段和来源为准。月结复用仓库内已有两组批次，不插入或改写月结状态。
WITH pages AS (
    SELECT 'basic_warehouse_rule' COLLATE utf8mb4_0900_as_cs AS kind,name COLLATE utf8mb4_0900_as_cs AS label FROM basic_warehouse_rule
        WHERE id BETWEEN 862912290000001 AND 862912290000002 AND deleted=0
    UNION ALL SELECT 'trade_order_task',number FROM trade_order_task
        WHERE id BETWEEN 862912290000011 AND 862912290000012 AND deleted=0
    UNION ALL SELECT 'finished_inspection',number FROM finished_inspection
        WHERE id BETWEEN 862912290000021 AND 862912290000022 AND deleted=0
    UNION ALL SELECT kind,number FROM sample_document
        WHERE id BETWEEN 862912290000101 AND 862912290000128 AND deleted=0
    UNION ALL SELECT kind,number FROM supply_record
        WHERE id BETWEEN 862912290000201 AND 862912290000214 AND deleted=0
    UNION ALL SELECT kind,number FROM stock_document
        WHERE id BETWEEN 862912290000301 AND 862912290000306 AND deleted=0
    UNION ALL SELECT kind,number FROM finance_document
        WHERE id BETWEEN 862912290000401 AND 862912290000418 AND kind<>'receivableadjust' AND deleted=0
    UNION ALL SELECT 'ledger',d.number FROM finance_document d JOIN finance_entry e ON e.document_id=d.id
        WHERE d.id BETWEEN 862912290000401 AND 862912290000404 AND e.event_type='POSTED'
            AND e.create_time>='2026-12-29' AND e.create_time<'2026-12-30' AND e.amount=d.total_amount AND d.deleted=0
    UNION ALL SELECT 'stockMaterialMonth',r.batch FROM supply_record r JOIN supply_event e ON e.lot_id=r.id
        WHERE r.id IN (862812470000005,862812470000006) AND r.warehouse_id=862812470000001
            AND r.kind='StockLot' AND r.deleted=0 AND e.event_time<'2027-01-01'
        GROUP BY r.id,r.batch HAVING SUM(e.delta)=IF(r.batch='DEMO-MON-F',10,80)
    UNION ALL SELECT 'stockMonth',l.biz_size FROM cooperation_document d JOIN cooperation_line l ON d.id=l.document_id
        JOIN supply_event e ON e.lot_id=l.id
        WHERE d.kind IN ('buyin','processin') AND d.status='POSTED' AND d.warehouse_id=860724000003405 AND d.deleted=0
            AND l.deleted=0 AND l.style_id=860723000000303 AND l.color='焦糖' AND l.biz_size IN ('S','M') AND e.event_time<'2027-01-01'
        GROUP BY l.id,l.biz_size HAVING SUM(e.delta)=IF(l.biz_size='S',4,3)
), expected AS (
    SELECT kind COLLATE utf8mb4_0900_as_cs AS kind FROM (VALUES ROW('basic_warehouse_rule'),ROW('trade_order_task'),ROW('finished_inspection'),
        ROW('quote'),ROW('order'),ROW('schedule'),ROW('review'),ROW('loan'),ROW('progress'),ROW('capacity'),ROW('wage'),
        ROW('FabricDelivery'),ROW('AccessoryDelivery'),ROW('FabricQuality'),ROW('AccessoryQuality'),
        ROW('factoryreject'),ROW('allocate'),ROW('salereturn'),ROW('stockMaterialMonth'),ROW('stockMonth'),
        ROW('advance'),ROW('ledger'),ROW('payableadjust'),ROW('payableopening'),ROW('payablestatement'),ROW('payout'),
        ROW('receipt'),ROW('receivableopening'),ROW('receivablestatement')) AS v(kind)
)
SELECT x.kind,COUNT(DISTINCT p.label) AS distinct_rows,MIN(p.label) AS first_label,MAX(p.label) AS last_label,
    COUNT(DISTINCT p.label)=IF(x.kind='ledger',4,2) AS ok
FROM expected x LEFT JOIN pages p ON p.kind=x.kind GROUP BY x.kind ORDER BY x.kind;

-- 核对来源、金额、数量以及对存量业务的影响。每项应为 1。
SELECT
    (SELECT COUNT(*) FROM supply_event WHERE record_id BETWEEN 862912290000001 AND 862912290000999)=8
        AND NOT EXISTS (SELECT 1 FROM supply_event WHERE record_id BETWEEN 862912290000001 AND 862912290000999
            AND (delta<>0 OR lot_id IS NOT NULL OR action_name<>'add')) AS no_stock_movements,
    (SELECT COUNT(*) FROM supply_record d JOIN supply_record i ON i.id=d.id+10 AND i.purchase_id=d.purchase_id
        JOIN supply_inspection_detail j ON j.inspection_id=i.id AND j.deleted=0
        WHERE d.id BETWEEN 862912290000201 AND 862912290000204 AND d.status='DRAFT' AND i.status='DRAFT'
            AND i.source_type='PURCHASE' AND i.source_id=d.purchase_id AND d.quantity=i.quantity AND i.submitted=0)=4 AS purchase_origin,
    (SELECT COUNT(*) FROM stock_document d JOIN stock_line s ON s.document_id=d.id
        WHERE d.id BETWEEN 862912290000301 AND 862912290000306 AND d.status IN ('VOID','DRAFT')
            AND d.total_quantity=s.quantity AND s.quantity=1 AND s.lot_id IS NOT NULL)=6 AS stock_drafts_or_void,
    (SELECT COUNT(*) FROM finance_line l JOIN finance_document d ON l.document_id=d.id
        WHERE d.id BETWEEN 862912290000401 AND 862912290000418 AND d.total_amount=l.amount AND d.base_amount=l.amount)=18 AS amount_match,
    (SELECT SUM(amount) FROM finance_entry WHERE id BETWEEN 862912290000461 AND 862912290000462)=230 AS payable,
    (SELECT SUM(amount) FROM finance_entry WHERE id BETWEEN 862912290000463 AND 862912290000464)=430 AS receivable;
