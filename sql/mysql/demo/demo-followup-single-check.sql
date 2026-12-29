-- 只读复核。目标为隔离副本 di_plus_p1ext，重复演练前后均应每项 ok=1。
SELECT t.item,t.actual,t.expected,t.actual=t.expected AS ok
FROM (
    SELECT 'database' AS item,CAST(DATABASE() AS BINARY)='di_plus_p1ext' AND @@port=3306 AS actual,1 AS expected
    UNION ALL SELECT 'cooperation',COUNT(*),11 FROM cooperation_document d JOIN cooperation_line l
        ON l.document_id=d.id AND l.id=d.id+100 AND l.deleted=0 AND d.total_quantity=l.quantity+COALESCE(l.loss_quantity,0)
        WHERE d.id BETWEEN 862912291000001 AND 862912291000011 AND d.number LIKE 'DEMO-S29-C%'
            AND d.deleted=0 AND d.status='VOID' AND d.auto_trigger_id IS NULL
    UNION ALL SELECT 'stock',COUNT(DISTINCT d.kind),6 FROM stock_document d JOIN stock_line l
        ON l.document_id=d.id AND l.deleted=0 AND l.event_mark IS NULL
        WHERE d.id BETWEEN 862912291000021 AND 862912291000026 AND d.number LIKE 'DEMO-S29-K%'
            AND d.deleted=0 AND d.status='VOID'
    UNION ALL SELECT 'stock_roll_barcode',COUNT(*),2 FROM stock_line
        WHERE document_id=862912291000023 AND barcode IN ('DEMO-S29-R1','DEMO-S29-R2') AND deleted=0
    UNION ALL SELECT 'supply',COUNT(DISTINCT kind),9 FROM supply_record
        WHERE id BETWEEN 862912291000031 AND 862912291000039 AND number LIKE 'DEMO-S29-W%'
            AND deleted=0 AND status='VOID' AND schedule_locked=0 AND auto_return_of IS NULL
    UNION ALL SELECT 'finance',COUNT(*),3 FROM finance_document d JOIN finance_line l
        ON l.document_id=d.id AND l.id=d.id+100 AND l.deleted=0 AND l.amount=d.total_amount
        WHERE d.id BETWEEN 862912291000041 AND 862912291000043 AND d.number LIKE 'DEMO-S29-F%'
            AND d.deleted=0 AND d.status='VOID' AND d.post_time IS NULL AND d.approve_time IS NULL
    UNION ALL SELECT 'notice',COUNT(*),2 FROM notice_document d JOIN notice_line l
        ON l.document_id=d.id AND l.id=d.id+100 AND l.quantity=d.total_quantity
        WHERE d.id IN (862912291000051,862912291000052) AND d.number LIKE 'DEMO-S29-N%'
            AND d.deleted=0 AND d.status='VOID' AND d.source_id=860724000003300
    UNION ALL SELECT 'sales',COUNT(*),1 FROM sales_order d JOIN sales_order_line l
        ON l.order_id=d.id AND l.id=d.id+100 AND l.deleted=0 AND l.quantity=d.total_quantity AND l.amount=d.total_amount
        WHERE d.id=862912291000061 AND d.number='DEMO-S29-S61' AND d.deleted=0 AND d.status='VOID'
    UNION ALL SELECT 'outside_events',COUNT(*),0 FROM cooperation_outside_event
        WHERE document_id BETWEEN 862912291000001 AND 862912291000999
    UNION ALL SELECT 'supply_events',COUNT(*),0 FROM supply_event
        WHERE record_id BETWEEN 862912291000001 AND 862912291000999
    UNION ALL SELECT 'finance_entries',COUNT(*),0 FROM finance_entry
        WHERE document_id BETWEEN 862912291000001 AND 862912291000999
    UNION ALL SELECT 'notice_allocations',COUNT(*),0 FROM notice_allocation
        WHERE document_id BETWEEN 862912291000001 AND 862912291000999
    UNION ALL SELECT 'all_rows',(
    (SELECT COUNT(*) FROM cooperation_document WHERE id BETWEEN 862912291000000+1 AND 862912291000000+999 OR number LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM cooperation_line WHERE id BETWEEN 862912291000000+1 AND 862912291000000+999 OR document_id BETWEEN 862912291000000+1 AND 862912291000000+999)
  + (SELECT COUNT(*) FROM stock_document WHERE id BETWEEN 862912291000000+1 AND 862912291000000+999 OR number LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM stock_line WHERE id BETWEEN 862912291000000+1 AND 862912291000000+999 OR document_id BETWEEN 862912291000000+1 AND 862912291000000+999
        OR barcode LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM supply_record WHERE id BETWEEN 862912291000000+1 AND 862912291000000+999 OR number LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM finance_document WHERE id BETWEEN 862912291000000+1 AND 862912291000000+999 OR number LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM finance_line WHERE id BETWEEN 862912291000000+1 AND 862912291000000+999 OR document_id BETWEEN 862912291000000+1 AND 862912291000000+999)
  + (SELECT COUNT(*) FROM notice_document WHERE id BETWEEN 862912291000000+1 AND 862912291000000+999 OR number LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM notice_line WHERE id BETWEEN 862912291000000+1 AND 862912291000000+999 OR document_id BETWEEN 862912291000000+1 AND 862912291000000+999)
  + (SELECT COUNT(*) FROM sales_order WHERE id BETWEEN 862912291000000+1 AND 862912291000000+999 OR number LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM sales_order_line WHERE id BETWEEN 862912291000000+1 AND 862912291000000+999 OR order_id BETWEEN 862912291000000+1 AND 862912291000000+999)
),56
) t;
