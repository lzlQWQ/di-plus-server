-- C4~C5 参数、采购历史、在途和预警。先在停写且已备份的 di_plus_p1first 执行 demo-p1-production.sql。
-- MySQL 8.4，同一连接遇错即停并回滚。首次增加 13 行，重跑保留办理结果。无收货、过账、通知或权限写入。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_p1_parameters_guard (
    ok tinyint unsigned NOT NULL,
    CONSTRAINT chk_demo_p1_parameters CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;

START TRANSACTION;
SET @q = 862812650000000;
SET @stamp = NOW();
SET @db_ok = CAST(DATABASE() AS BINARY)=CAST('di_plus_p1first' AS BINARY);
SET @done = EXISTS (SELECT 1 FROM trade_order WHERE id=@q+1 AND order_no='DEMO-P1-FC' AND kind='FABRIC_PURCHASE')
    AND EXISTS (SELECT 1 FROM stock_document WHERE id=@q+3 AND number='DEMO-P1-SAFE' AND kind='safety')
    AND (SELECT COUNT(*) FROM material_pricing WHERE id BETWEEN @q+11 AND @q+14)=4
    AND (SELECT COUNT(*) FROM quality_plan WHERE id BETWEEN @q+21 AND @q+24)=4;
SET @fc_ref = (SELECT t.id FROM trade_order t
    JOIN partner_archive a ON a.id=t.party_id AND a.status=1 AND a.deleted=0 AND a.code='DEMO-PS-01'
    JOIN partner_supplier s ON s.id=a.id AND s.deleted=0
    JOIN `user` u ON u.id=t.create_by AND u.disabled_flag=1 AND u.administrator_flag=0 AND u.deleted=0
    WHERE t.order_no='DEMO-FC-WMS' AND t.kind='FABRIC_PURCHASE' AND t.deleted=0);
SET @customer = (SELECT c.id FROM customer_archive c JOIN trade_order t ON t.party_id=c.id
    WHERE c.code='DEMO-CU-02' AND c.status=1 AND c.deleted=0 AND t.id=862812610000001
        AND t.kind='PRODUCTION_ORDER' AND t.order_no='DEMO-P1-MO' AND t.deleted=0);
SET @warehouse = (SELECT id FROM basic_warehouse WHERE code='DEMO-WMS-WH-01' AND type=9 AND enabled=1 AND deleted=0);
SET @cloth = (SELECT m.id FROM material_item m JOIN dict_data d ON d.id=m.purchase_unit_id AND d.data_value='米'
    WHERE m.code='DEMO-ML-01' AND m.accessory_flag=0 AND m.disabled_flag=0 AND m.deleted=0);
SET @button = (SELECT m.id FROM material_item m JOIN dict_data d ON d.id=m.purchase_unit_id AND d.data_value='粒'
    WHERE m.code='DEMO-FL-01' AND m.accessory_flag=1 AND m.disabled_flag=0 AND m.deleted=0);
SET @ready = @fc_ref IS NOT NULL AND @customer IS NOT NULL AND @warehouse IS NOT NULL
    AND @cloth IS NOT NULL AND @button IS NOT NULL;
SET @clear = NOT EXISTS (SELECT 1 FROM trade_order WHERE id=@q+1 OR order_no='DEMO-P1-FC')
    AND NOT EXISTS (SELECT 1 FROM trade_order_line WHERE id=@q+2 OR order_id=@q+1)
    AND NOT EXISTS (SELECT 1 FROM stock_document WHERE id=@q+3 OR number='DEMO-P1-SAFE')
    AND NOT EXISTS (SELECT 1 FROM stock_line WHERE id IN (@q+4,@q+5) OR document_id=@q+3)
    AND NOT EXISTS (SELECT 1 FROM stock_document d JOIN stock_line l ON l.document_id=d.id
        WHERE d.kind='safety' AND d.status<>'VOID' AND d.warehouse_id=@warehouse AND d.deleted=0
            AND l.deleted=0 AND l.material_id IN (@cloth,@button))
    AND NOT EXISTS (SELECT 1 FROM material_pricing WHERE id BETWEEN @q+11 AND @q+14
        OR (status='APPROVED' AND material_id=@cloth AND unit_name='米' AND valid_from='2026-01-01'
            AND spec='' AND color_code='' AND min_qty IN (0,20) AND currency_id IS NULL
            AND (supplier_id IS NULL OR supplier_id=(SELECT party_id FROM trade_order WHERE id=@fc_ref))))
    AND NOT EXISTS (SELECT 1 FROM quality_plan WHERE id BETWEEN @q+21 AND @q+24
        OR (published=1 AND ((effective_date='2026-12-01' AND ((kind IN ('FABRIC','ACCESSORY') AND customer_id IS NULL)
            OR (kind='FINISHED' AND customer_id=@customer))) OR (kind='AQL' AND effective_date='2028-01-01'
            AND sampling_level='II' AND quality_level='2.5' AND first_qty<=90 AND last_qty>=51))));
SET @seed = @db_ok AND @ready AND @clear;
INSERT INTO demo_p1_parameters_guard (ok) VALUES (@db_ok AND (@done OR @seed));

-- 保留旧价 22；后续同条件 30 米命中 20。按原采购页使用仓库编码与名称快照。
INSERT INTO trade_order(id,kind,department_id,order_date,delivery_date,party_id,party_name,company_id,company_name,
    order_no,status,total_qty,total_amount,local_amount,warehouse,external_no,remark,version,create_by,create_time,approved_by,approved_at)
SELECT @q+1,t.kind,t.department_id,DATE(@stamp),DATE(@stamp)+INTERVAL 7 DAY,t.party_id,t.party_name,t.company_id,t.company_name,
    'DEMO-P1-FC','APPROVED',30,660,660,CONCAT(w.code,' · ',w.name),'DEMO-P1-FC-EXT','历史采购未收货，保留原单价。',
    1,t.create_by,@stamp,t.create_by,@stamp
FROM trade_order t JOIN basic_warehouse w ON w.id=@warehouse WHERE @seed AND t.id=@fc_ref;

INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,spec,color,color_code,
    quantity,unit_name,price,amount,due_date,create_by,create_time)
SELECT @q+2,t.id,1,m.id,m.code,m.name,'150cm','焦糖','DEMO-02',t.total_qty,'米',22,t.total_amount,t.delivery_date,t.create_by,@stamp
FROM trade_order t JOIN material_item m ON m.id=@cloth WHERE @seed AND t.id=@q+1;

INSERT INTO stock_document(id,number,kind,status,department_id,biz_date,warehouse_id,reason,total_quantity,
    version,create_by,create_time,update_by,update_time)
SELECT @q+3,'DEMO-P1-SAFE','safety','APPROVED',t.department_id,DATE(@stamp),@warehouse,'面辅料补货测算',5500,
    2,t.create_by,@stamp,t.create_by,@stamp
FROM trade_order t WHERE @seed AND t.id=@q+1;

INSERT INTO stock_line(id,document_id,biz_seq,material_id,unit,quantity,upper_quantity,create_by,create_time)
SELECT @q+3+r.n,d.id,r.n,IF(r.n=1,@cloth,@button),r.unit_name,r.low_qty,r.high_qty,d.create_by,@stamp
FROM stock_document d CROSS JOIN (VALUES ROW(1,'米',500,600),ROW(2,'粒',5000,6000)) AS r(n,unit_name,low_qty,high_qty)
WHERE @seed AND d.id=@q+3;

INSERT INTO material_pricing(id,material_id,supplier_id,unit_name,min_qty,loss_rate,price,valid_from,remark,status,
    version,create_by,create_time,update_by,update_time)
SELECT @q+10+r.n,@cloth,IF(r.price IS NULL,NULL,t.party_id),'米',r.min_qty,r.loss_rate,r.price,
    '2026-01-01',r.note,'APPROVED',1,t.create_by,@stamp,t.create_by,@stamp
FROM trade_order t CROSS JOIN (VALUES ROW(1,0,5,NULL,'DEMO-P1 小批损耗'),ROW(2,20,3,NULL,'DEMO-P1 大批损耗'),
    ROW(3,0,NULL,22,'DEMO-P1 小批采购价'),ROW(4,20,NULL,20,'DEMO-P1 大批采购价')) AS r(n,min_qty,loss_rate,price,note)
WHERE @seed AND t.id=@q+1;

-- AQL 覆盖故意选未来日期，便于对照基准表。客户专属成品检验方案与制单所用订单一致。
INSERT INTO quality_plan(id,name,kind,effective_date,customer_id,requirement,tolerance,sampling_level,quality_level,
    first_qty,last_qty,sample_qty,accept_limit,reject_limit,published,version,create_by,create_time,update_by,update_time)
SELECT @q+20+r.n,r.plan_name,r.kind,IF(r.kind='AQL','2028-01-01','2026-12-01'),IF(r.kind='FINISHED',@customer,NULL),
    r.instruction,r.tolerance,r.sampling_level,r.quality_level,r.first_qty,r.last_qty,r.sample_qty,r.ac,r.re,
    1,1,t.create_by,@stamp,t.create_by,@stamp
FROM trade_order t CROSS JOIN (VALUES
    ROW(1,'DEMO-P1 面料色差','FABRIC','分缸记录色组和色差，核对缩水率。',0.8,NULL,NULL,NULL,NULL,NULL,NULL,NULL),
    ROW(2,'DEMO-P1 辅料抽检','ACCESSORY','抽检纽扣孔距和外观。',NULL,'II','2.5',NULL,NULL,NULL,NULL,NULL),
    ROW(3,'DEMO-P1 秋岚成品','FINISHED','胸围按平量尺寸核验，前幅应平整。',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL),
    ROW(4,'DEMO-P1 未来档位','AQL',NULL,NULL,'II','2.5',51,90,13,1,2))
    AS r(n,plan_name,kind,instruction,tolerance,sampling_level,quality_level,first_qty,last_qty,sample_qty,ac,re)
WHERE @seed AND t.id=@q+1;

INSERT INTO demo_p1_parameters_guard (ok)
SELECT @done OR (@seed
    AND (SELECT COUNT(*) FROM trade_order WHERE id=@q+1)=1
    AND (SELECT COUNT(*) FROM trade_order_line WHERE order_id=@q+1 AND amount=660)=1
    AND (SELECT COUNT(*) FROM stock_document WHERE id=@q+3 AND warehouse_id=@warehouse)=1
    AND (SELECT COUNT(*) FROM stock_line WHERE document_id=@q+3 AND quantity<upper_quantity)=2
    AND (SELECT COUNT(*) FROM material_pricing WHERE id BETWEEN @q+11 AND @q+14 AND status='APPROVED')=4
    AND (SELECT COUNT(*) FROM quality_plan WHERE id BETWEEN @q+21 AND @q+24 AND published=1)=4);
COMMIT;
DROP TEMPORARY TABLE demo_p1_parameters_guard;
SELECT IF(@done,'已存在，保留办理结果','新增历史采购及安全库存各一张，计价和品质参数各四条') AS result;
