-- A1 生产制单演示。MySQL 8.4，同一连接、遇错即停回滚，禁止 --force。
-- 仅限获准的隔离副本或共享开发库，先核对地址、备份、完成 .43 和 demo.sql。
-- 保留号段 862812430000001 至 862812430000022。独立生产订单 10 件，首批制单 5 件。
-- 首次至多插入 10 行，重跑不重置编辑、审核、删除等业务状态。无权限、库存及流水写入。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_mps_guard (
    ok tinyint unsigned NOT NULL,
    CONSTRAINT chk_demo_mps_seed CHECK (ok = 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;

START TRANSACTION;
SET @mps_base = 862812430000000;
SET @mps_now = NOW();
SET @mps_db_ok = BINARY DATABASE() IN ('di_plus_p0qa','di_plus');
SET @mps_done = EXISTS (
    SELECT 1 FROM trade_order t JOIN mps_order h ON h.production_id=t.id
    WHERE t.id=@mps_base+1 AND t.kind='PRODUCTION_ORDER' AND t.order_no='DEMO-MO-MPS'
      AND h.id=@mps_base+10 AND h.number='DEMO-MPS-01' AND h.create_by=t.create_by
);
SET @mps_clear = NOT EXISTS (SELECT 1 FROM trade_order WHERE id=@mps_base+1 OR order_no='DEMO-MO-MPS')
    AND NOT EXISTS (SELECT 1 FROM trade_order_line WHERE order_id=@mps_base+1 OR id IN (@mps_base+2,@mps_base+3))
    AND NOT EXISTS (SELECT 1 FROM trade_order_bom WHERE order_id=@mps_base+1 OR id IN (@mps_base+4,@mps_base+5))
    AND NOT EXISTS (SELECT 1 FROM mps_order WHERE id=@mps_base+10 OR number='DEMO-MPS-01' OR production_id=@mps_base+1)
    AND NOT EXISTS (SELECT 1 FROM mps_line WHERE order_id=@mps_base+10 OR id IN (@mps_base+11,@mps_base+12))
    AND NOT EXISTS (SELECT 1 FROM mps_step WHERE order_id=@mps_base+10 OR id IN (@mps_base+21,@mps_base+22));

-- 只借用原样本的建档人、部门和档案引用，不占用原生产行或复制其采购、排产、发料关系。
SET @mps_ref = (
    SELECT t.id FROM trade_order t
    JOIN customer_archive c ON c.id=t.party_id AND c.code='DEMO-CU-02' AND c.status=1 AND c.deleted=0
    JOIN `user` u ON u.id=t.create_by AND u.disabled_flag=1 AND u.administrator_flag=0 AND u.deleted=0
    WHERE t.order_no='DEMO-MO-WMS' AND t.kind='PRODUCTION_ORDER' AND t.deleted=0
);
SET @mps_style = (SELECT id FROM product_item WHERE code='DEMO-KH-04' AND disabled_flag=0 AND deleted=0);
SET @mps_ready = @mps_ref IS NOT NULL AND @mps_style IS NOT NULL
    AND EXISTS (SELECT 1 FROM product_item_color WHERE item_id=@mps_style AND code='DEMO-BR' AND name='焦糖' AND deleted=0)
    AND EXISTS (SELECT 1 FROM product_item_size WHERE item_id=@mps_style AND name='M' AND deleted=0)
    AND (SELECT COUNT(*) FROM material_item WHERE (code,accessory_flag) IN (('DEMO-ML-01',0),('DEMO-FL-01',1))
        AND disabled_flag=0 AND deleted=0)=2
    AND (SELECT COUNT(*) FROM process_operation WHERE code IN ('DEMO-OP-01','DEMO-OP-02')
        AND check_state=1 AND status=1 AND deleted=0)=2;
SET @mps_insert = @mps_db_ok AND @mps_clear AND @mps_ready;
INSERT INTO demo_mps_guard (ok) VALUES (@mps_db_ok AND (@mps_done OR @mps_insert));

INSERT INTO trade_order(id,kind,department_id,order_date,delivery_date,party_id,party_name,order_no,
    status,total_qty,total_amount,local_amount,external_no,remark,production_remark,packing_remark,
    create_by,create_time,approved_by,approved_at)
SELECT @mps_base+1,'PRODUCTION_ORDER',t.department_id,DATE(@mps_now),DATE(@mps_now)+INTERVAL 14 DAY,
    t.party_id,t.party_name,'DEMO-MO-MPS','APPROVED',10,1250,1250,'DEMO-MPS-EXT','两组 PO 分批下达',
    '门襟明线等宽，按样板确定扣位。','不同 PO 分开装箱。',t.create_by,@mps_now,t.create_by,@mps_now
FROM trade_order t WHERE @mps_insert AND t.id=@mps_ref;

INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,po,color,color_code,size_name,
    quantity,price,amount,unit_name,due_date,create_by,create_time)
SELECT @mps_base+1+r.n,t.id,r.n,i.id,i.code,i.name,r.po,'焦糖','DEMO-BR','M',
    r.qty,125,r.qty*125,'件',t.delivery_date,t.create_by,@mps_now
FROM trade_order t JOIN product_item i ON i.id=@mps_style
CROSS JOIN (VALUES ROW(1,'淘宝',6),ROW(2,'海外',4)) AS r(n,po,qty)
WHERE @mps_insert AND t.id=@mps_base+1;

INSERT INTO trade_order_bom(id,order_id,position_no,item_id,item_code,material_id,material_code,material_name,
    source_version,accessory_flag,usage_name,spec_name,color_number,unit_name,quantity,loss_rate,price,create_by,create_time)
SELECT @mps_base+3+r.n,t.id,r.n,@mps_style,'DEMO-KH-04',m.id,m.code,m.name,m.version,m.accessory_flag,
    r.part_name,r.spec,'焦糖 (DEMO-02)',r.unit_name,r.qty,r.loss,r.price,t.create_by,@mps_now
FROM trade_order t CROSS JOIN (VALUES ROW(1,'DEMO-ML-01','大身','150cm','米',1.3,3,22),
    ROW(2,'DEMO-FL-01','门襟','15mm','粒',6,1,0.30)) AS r(n,code,part_name,spec,unit_name,qty,loss,price)
JOIN material_item m ON m.code=r.code AND m.disabled_flag=0 AND m.deleted=0
WHERE @mps_insert AND t.id=@mps_base+1;

INSERT INTO mps_order(id,number,status,department_id,production_id,production_version,biz_date,due_date,
    total_quantity,production_remark,packing_remark,production_data,remark,create_by,create_time)
SELECT @mps_base+10,'DEMO-MPS-01','DRAFT',t.department_id,t.id,t.version,t.order_date,
    t.delivery_date-INTERVAL 3 DAY,5,t.production_remark,t.packing_remark,
    JSON_OBJECT('measurements',JSON_ARRAY(),'crafts',JSON_ARRAY(),'routes',JSON_ARRAY(),'packs',JSON_ARRAY(),
        'materials',(SELECT JSON_ARRAYAGG(JSON_OBJECT(
            'bomId',CAST(b.id AS CHAR),'materialId',CAST(b.material_id AS CHAR),
            'accessoryFlag',CAST(IF(b.accessory_flag=1,'true','false') AS JSON),
            'materialCode',b.material_code,'materialName',b.material_name,'specName',b.spec_name,
            'unitName',b.unit_name,'usageName',b.usage_name,'colorNumber',b.color_number,
            'styleColor',b.style_color,'styleSize',b.style_size,'po',b.po,
            'singleQty',CAST(b.quantity AS CHAR),'lossRate',CAST(b.loss_rate AS CHAR)))
            FROM trade_order_bom b WHERE b.order_id=t.id AND b.deleted=0)),
    '首批下达，保留两组 PO 各半数供下批制单。',t.create_by,@mps_now
FROM trade_order t WHERE @mps_insert AND t.id=@mps_base+1;

INSERT INTO mps_line(id,order_id,production_line_id,seq,item_id,item_code,item_name,po,color,size_name,
    quantity,create_by,create_time)
SELECT h.id+l.position_no,h.id,l.id,l.position_no,l.item_id,l.item_code,l.item_name,l.po,l.color,l.size_name,
    l.quantity/2,h.create_by,@mps_now
FROM mps_order h JOIN trade_order_line l ON l.order_id=h.production_id
WHERE @mps_insert AND h.id=@mps_base+10;

INSERT INTO mps_step(id,order_id,seq,operation_id,operation_code,operation_name,work_hours,price,create_by,create_time)
SELECT @mps_base+20+r.n,h.id,r.n,p.id,p.code,p.name,p.work_hours,p.price,h.create_by,@mps_now
FROM mps_order h CROSS JOIN (VALUES ROW(1,'DEMO-OP-01'),ROW(2,'DEMO-OP-02')) AS r(n,code)
JOIN process_operation p ON p.code=r.code AND p.check_state=1 AND p.status=1 AND p.deleted=0
WHERE @mps_insert AND h.id=@mps_base+10;

INSERT INTO demo_mps_guard (ok)
SELECT @mps_done OR (@mps_insert
    AND (SELECT COUNT(*) FROM trade_order WHERE id=@mps_base+1)=1
    AND (SELECT COUNT(*) FROM trade_order_line WHERE order_id=@mps_base+1)=2
    AND (SELECT COUNT(*) FROM trade_order_bom WHERE order_id=@mps_base+1)=2
    AND (SELECT COUNT(*) FROM mps_order WHERE id=@mps_base+10 AND production_id=@mps_base+1)=1
    AND (SELECT COUNT(*) FROM mps_line WHERE order_id=@mps_base+10)=2
    AND (SELECT COUNT(*) FROM mps_step WHERE order_id=@mps_base+10)=2);
COMMIT;
DROP TEMPORARY TABLE demo_mps_guard;
SELECT IF(@mps_done,'已存在，保留当前办理状态','新增演示生产订单和制单各一张') AS result;
