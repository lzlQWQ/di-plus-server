-- 仅限已授权的本机隔离库，完成 demo.sql 和 V20261228.57 后，同一连接执行，遇错停止并回滚。
-- 新增独立生产订单 20 件、1 个配码行、3 天产能。通过拆分排期页面产生草稿和状态事件。
-- 不设置公司休息日，不改已有排产或订单。重跑保留已办状态，编号冲突、依赖不足或没有空档即停止。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_schedule_guard (
    ok tinyint unsigned NOT NULL,
    CONSTRAINT chk_demo_schedule_only CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;

START TRANSACTION;
INSERT INTO demo_schedule_guard (ok) VALUES (BINARY DATABASE()='di_plus_p0second');
SET @sc_base=862812570000000;
SET @sc_now=NOW();
SET @sc_factory=860723000000611;
SET @sc_line=860723000000631;
SET @sc_ready=EXISTS (
    SELECT 1 FROM trade_order t
    JOIN trade_order_line l ON l.order_id=t.id AND l.id=860724000003310 AND l.deleted=0
    JOIN product_item i ON i.id=l.item_id AND i.code='DEMO-KH-04' AND i.deleted=0 AND i.disabled_flag=0
    JOIN customer_archive c ON c.id=t.party_id AND c.code='DEMO-CU-02' AND c.deleted=0 AND c.status=1
    JOIN `user` u ON u.id=t.create_by AND u.username='demo.archive.1' AND u.department_id=t.department_id
        AND u.disabled_flag=1 AND u.administrator_flag=0 AND u.deleted=0
    WHERE t.id=860724000003300 AND t.order_no='DEMO-MO-WMS' AND t.kind='PRODUCTION_ORDER' AND t.deleted=0
) AND EXISTS (
    SELECT 1 FROM partner_archive a JOIN partner_factory_line f ON f.factory_id=a.id
    WHERE a.id=@sc_factory AND a.code='DEMO-PF-01' AND a.status=1 AND a.deleted=0
        AND f.id=@sc_line AND f.deleted=0
);
SET @sc_done=EXISTS (
    SELECT 1 FROM trade_order t JOIN trade_order_line l ON l.order_id=t.id
    WHERE t.id=@sc_base+1 AND t.order_no='DEMO-MO-SPLIT' AND t.kind='PRODUCTION_ORDER'
        AND t.create_by=860723000000030 AND l.id=@sc_base+2
) AND (SELECT COUNT(*) FROM supply_schedule_capacity
       WHERE id BETWEEN @sc_base+3 AND @sc_base+5 AND line_id=@sc_line AND factory_id=@sc_factory)=3;
SET @sc_clear=NOT EXISTS (SELECT 1 FROM trade_order WHERE id=@sc_base+1 OR order_no='DEMO-MO-SPLIT')
    AND NOT EXISTS (SELECT 1 FROM trade_order_line WHERE id=@sc_base+2 OR order_id=@sc_base+1)
    AND NOT EXISTS (SELECT 1 FROM supply_schedule_capacity WHERE id BETWEEN @sc_base+3 AND @sc_base+5);

-- 选未来六周内连续三个可排且未使用的日期，避免当前日已有演示排产干扰试算。
SET @sc_first=(
    WITH RECURSIVE candidates AS (
        SELECT DATE(@sc_now)+INTERVAL 1 DAY AS d
        UNION ALL SELECT d+INTERVAL 1 DAY FROM candidates WHERE d<DATE(@sc_now)+INTERVAL 40 DAY
    )
    SELECT MIN(d) FROM candidates
    WHERE NOT EXISTS (SELECT 1 FROM basic_workday WHERE work_date BETWEEN d AND d+INTERVAL 2 DAY
                        AND kind IN ('REST','HOLIDAY'))
      AND NOT EXISTS (SELECT 1 FROM supply_schedule_capacity WHERE line_id=@sc_line
                        AND biz_date BETWEEN d AND d+INTERVAL 2 DAY)
      AND NOT EXISTS (SELECT 1 FROM supply_record WHERE line_id=@sc_line AND kind='Schedule' AND deleted=0
                        AND status IN ('DRAFT','APPROVED','POSTED') AND biz_date BETWEEN d AND d+INTERVAL 2 DAY)
);
SET @sc_insert=@sc_ready AND @sc_clear AND @sc_first IS NOT NULL;
INSERT INTO demo_schedule_guard (ok) VALUES (@sc_done OR @sc_insert);

INSERT INTO trade_order(id,kind,department_id,order_date,delivery_date,party_id,party_name,order_no,status,
    total_qty,total_amount,local_amount,external_no,remark,create_by,create_time,approved_by,approved_at)
SELECT @sc_base+1,'PRODUCTION_ORDER',t.department_id,DATE(@sc_now),DATE(@sc_first)+INTERVAL 14 DAY,
    t.party_id,t.party_name,'DEMO-MO-SPLIT','APPROVED',20,2500,2500,'DEMO-SPLIT','DEMO · 跨停产日拆分排期',
    t.create_by,@sc_now,t.create_by,@sc_now
FROM trade_order t WHERE @sc_insert AND t.id=860724000003300;

INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,po,color,color_code,size_name,
    quantity,price,amount,unit_name,due_date,create_by,create_time)
SELECT @sc_base+2,t.id,1,l.item_id,l.item_code,l.item_name,l.po,l.color,l.color_code,l.size_name,
    20,125,2500,l.unit_name,t.delivery_date,t.create_by,@sc_now
FROM trade_order t JOIN trade_order_line l ON l.id=860724000003310 WHERE @sc_insert AND t.id=@sc_base+1;

INSERT INTO supply_schedule_capacity(id,factory_id,line_id,biz_date,capacity,create_by,create_time)
SELECT @sc_base+3+n,@sc_factory,@sc_line,DATE_ADD(DATE(@sc_first),INTERVAL n DAY),qty,t.create_by,@sc_now
FROM trade_order t CROSS JOIN (VALUES ROW(0,5),ROW(1,0),ROW(2,10)) AS days_to_set(n,qty)
WHERE @sc_insert AND t.id=@sc_base+1;

INSERT INTO demo_schedule_guard (ok)
SELECT @sc_done OR (@sc_insert
    AND (SELECT COUNT(*) FROM trade_order_line WHERE order_id=@sc_base+1 AND quantity=20)=1
    AND (SELECT COUNT(*) FROM supply_schedule_capacity WHERE id BETWEEN @sc_base+3 AND @sc_base+5)=3);
COMMIT;
DROP TEMPORARY TABLE demo_schedule_guard;
SELECT IF(@sc_done,'保留已办状态','已添加排期样本') AS result, t.order_no, l.quantity, c.biz_date, c.capacity
FROM trade_order t JOIN trade_order_line l ON l.order_id=t.id AND l.id=@sc_base+2
CROSS JOIN supply_schedule_capacity c
WHERE t.id=@sc_base+1 AND c.id BETWEEN @sc_base+3 AND @sc_base+5 ORDER BY c.biz_date;
