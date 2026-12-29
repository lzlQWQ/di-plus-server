-- 仅供授权的开发库和隔离副本，依赖 V20261229.65、.66 以及 demo.sql 的客户与备料仓。
-- 同一连接整份执行，遇错立即回滚并断开。首次新增 3 行，完整重跑 0 行。
-- 两张客供做板草稿和一张仓储派工申请草稿，不占用货品、框码或产能，不生成收货、库存和结算流水。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_stock_extra_guard (
    ok tinyint unsigned NOT NULL CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
SET @w17_base=860729000171000;
SET @w17_maker=860723000000030;
SET @w17_dept=860723000000011;
SET @w17_customer=860724000002030;
SET @w17_warehouse=860724000003401;
SET @w17_now=CURRENT_TIMESTAMP;
INSERT INTO demo_stock_extra_guard (ok)
SELECT DATABASE() IN ('di_plus','di_plus_rehearsal')
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@w17_maker AND username='demo.archive.1'
        AND department_id=@w17_dept AND disabled_flag=1 AND administrator_flag=0 AND deleted=0)
    AND EXISTS (SELECT 1 FROM customer_archive WHERE id=@w17_customer AND code='DEMO-CU-01'
        AND name='DEMO · 春山服饰' AND status=1 AND deleted=0)
    AND EXISTS (SELECT 1 FROM basic_warehouse WHERE id=@w17_warehouse AND code='DEMO-WMS-WH-01'
        AND name='DEMO · 备料仓' AND parent_id IS NOT NULL AND type=9 AND enabled=1 AND deleted=0);

SET @w17_count=(SELECT COUNT(*) FROM stock_incoming WHERE id IN (@w17_base+1,@w17_base+2)
        OR number IN ('DEMO-W17-01','DEMO-W17-02'))
    + (SELECT COUNT(*) FROM stock_transport WHERE id=@w17_base+3 OR number='DEMO-W17-03');
INSERT INTO demo_stock_extra_guard (ok)
SELECT @w17_count IN (0,3)
    AND NOT EXISTS (SELECT 1 FROM stock_incoming_event WHERE document_id IN (@w17_base+1,@w17_base+2))
    AND NOT EXISTS (SELECT 1 FROM stock_transport_line WHERE transport_id=@w17_base+3);

INSERT INTO stock_incoming (id,number,kind,status,department_id,owner_id,customer_id,customer_name,
    warehouse_id,warehouse_name,biz_date,customer_item,unit,contract_no,process_remark,part,
    quantity,price,amount,reserved,used,available,return_reserved,returned,remark,create_by,create_time)
SELECT @w17_base+x.seq,x.doc_no,'BOARD','DRAFT',@w17_dept,@w17_maker,c.id,c.name,
    w.id,w.name,DATE(@w17_now),x.item,'件','DEMO-W17-HT',x.craft,x.part,
    x.qty,x.price,x.qty*x.price,0,0,x.qty,0,0,'DEMO · 客供样件，待核对工艺和加工单价',@w17_maker,@w17_now
FROM (
    SELECT 1 AS seq,'DEMO-W17-01' AS doc_no,'DEMO-夹克01' AS item,'门襟压线，核对线迹宽度' AS craft,'门襟' AS part,20 AS qty,3.50 AS price
    UNION ALL SELECT 2,'DEMO-W17-02','DEMO-衬衫02','袖口锁边，核对止口尺寸','袖口',12,2.25
) x
JOIN customer_archive c ON c.id=@w17_customer AND c.deleted=0 AND c.status=1
JOIN basic_warehouse w ON w.id=@w17_warehouse AND w.deleted=0 AND w.enabled=1
WHERE @w17_count=0;
INSERT INTO stock_transport (id,number,department_id,kind,status,`date`,destination,crew,remark,create_by,create_time)
SELECT @w17_base+3,'DEMO-W17-03',@w17_dept,'DISPATCH','DRAFT',DATE(@w17_now)+INTERVAL 2 DAY,
    'DEMO · 样品整理区','早班，手推车一台','DEMO · 核对样箱标签与包装清单，尚未派工',@w17_maker,@w17_now
WHERE @w17_count=0;

INSERT INTO demo_stock_extra_guard (ok)
SELECT (SELECT COUNT(*) FROM stock_incoming WHERE
        (id,number,quantity,price,amount) IN ((@w17_base+1,'DEMO-W17-01',20,3.50,70),(@w17_base+2,'DEMO-W17-02',12,2.25,27))
        AND customer_id=@w17_customer AND warehouse_id=@w17_warehouse AND department_id=@w17_dept
        AND create_by=@w17_maker AND owner_id=@w17_maker AND kind='BOARD' AND status='DRAFT'
        AND source_id IS NULL AND board_id IS NULL AND barcode IS NULL AND available=quantity
        AND reserved=0 AND used=0 AND return_reserved=0 AND returned=0 AND version=0 AND deleted=0)=2
    AND EXISTS (SELECT 1 FROM stock_transport WHERE id=@w17_base+3 AND number='DEMO-W17-03'
        AND department_id=@w17_dept AND create_by=@w17_maker AND kind='DISPATCH' AND status='DRAFT'
        AND warehouse_id IS NULL AND stock_document_id IS NULL AND version=0 AND deleted=0);
COMMIT;
DROP TEMPORARY TABLE demo_stock_extra_guard;
