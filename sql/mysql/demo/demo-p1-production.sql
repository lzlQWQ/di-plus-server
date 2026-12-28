-- C1~C3 生产样例。仅限已停写并备份的 di_plus_p1first 隔离副本，MySQL 8.4，同一连接遇错即停并回滚。
-- 来源为 demo.sql。保留号段 862812610000001~862812610000033，首次增加 16 行。重跑不更改已办理结果。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_p1_production_guard (
    ok tinyint unsigned NOT NULL,
    CONSTRAINT chk_demo_p1_production CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;

START TRANSACTION;
SET @p = 862812610000000;
SET @stamp = NOW();
SET @db_ok = CAST(DATABASE() AS BINARY)=CAST('di_plus_p1first' AS BINARY);
SET @done = (SELECT COUNT(*) FROM trade_order WHERE kind='PRODUCTION_ORDER'
    AND (id,order_no) IN ((@p+1,'DEMO-P1-MO'),(@p+2,'DEMO-P1-PENDING')))=2
    AND EXISTS (SELECT 1 FROM mps_order WHERE id=@p+20 AND number='DEMO-P1-MPS')
    AND EXISTS (SELECT 1 FROM cooperation_document WHERE id=@p+30 AND number='DEMO-P1-XP' AND kind='process');
SET @clear = NOT EXISTS (SELECT 1 FROM trade_order WHERE id IN (@p+1,@p+2) OR order_no IN ('DEMO-P1-MO','DEMO-P1-PENDING'))
    AND NOT EXISTS (SELECT 1 FROM trade_order_line WHERE order_id IN (@p+1,@p+2) OR id IN (@p+3,@p+4))
    AND NOT EXISTS (SELECT 1 FROM trade_order_bom WHERE order_id IN (@p+1,@p+2) OR id IN (@p+5,@p+6))
    AND NOT EXISTS (SELECT 1 FROM trade_order_measurement WHERE order_id IN (@p+1,@p+2) OR id=@p+7)
    AND NOT EXISTS (SELECT 1 FROM trade_order_milestone WHERE order_id IN (@p+1,@p+2) OR id=@p+8)
    AND NOT EXISTS (SELECT 1 FROM mps_order WHERE id=@p+20 OR number='DEMO-P1-MPS' OR production_id IN (@p+1,@p+2))
    AND NOT EXISTS (SELECT 1 FROM mps_line WHERE order_id=@p+20 OR id=@p+21)
    AND NOT EXISTS (SELECT 1 FROM mps_step WHERE order_id=@p+20 OR id IN (@p+22,@p+23))
    AND NOT EXISTS (SELECT 1 FROM cooperation_document WHERE id=@p+30 OR number='DEMO-P1-XP' OR production_id IN (@p+1,@p+2))
    AND NOT EXISTS (SELECT 1 FROM cooperation_line WHERE document_id=@p+30 OR id BETWEEN @p+31 AND @p+33);

SET @mo_ref = (SELECT t.id FROM trade_order t
    JOIN customer_archive c ON c.id=t.party_id AND c.code='DEMO-CU-02' AND c.status=1 AND c.deleted=0
    JOIN `user` u ON u.id=t.create_by AND u.disabled_flag=1 AND u.administrator_flag=0 AND u.deleted=0
    WHERE t.order_no='DEMO-MO-WMS' AND t.kind='PRODUCTION_ORDER' AND t.deleted=0);
SET @style = (SELECT id FROM product_item WHERE code='DEMO-KH-04' AND disabled_flag=0 AND deleted=0);
SET @factory = (SELECT a.id FROM partner_archive a JOIN partner_factory f ON f.id=a.id AND f.deleted=0
    WHERE a.code='DEMO-PF-01' AND a.status=1 AND a.deleted=0);
SET @process = (SELECT id FROM process_outsource WHERE code='DEMO-OS-01' AND status=1 AND deleted=0);
SET @ready = @mo_ref IS NOT NULL AND @style IS NOT NULL AND @factory IS NOT NULL AND @process IS NOT NULL
    AND EXISTS (SELECT 1 FROM product_item_color WHERE item_id=@style AND code='DEMO-BR' AND name='焦糖' AND deleted=0)
    AND EXISTS (SELECT 1 FROM product_item_size WHERE item_id=@style AND name='M' AND deleted=0)
    AND (SELECT COUNT(*) FROM material_item WHERE (code,accessory_flag) IN (('DEMO-ML-01',0),('DEMO-FL-01',1))
        AND disabled_flag=0 AND deleted=0)=2
    AND (SELECT COUNT(*) FROM process_operation WHERE code IN ('DEMO-OP-01','DEMO-OP-02')
        AND check_state=1 AND status=1 AND deleted=0)=2;
SET @seed = @db_ok AND @clear AND @ready;
INSERT INTO demo_p1_production_guard (ok) VALUES (@db_ok AND (@done OR @seed));

-- 第二张单用于原单审批；首张单的节点仅为订单快照，不生成档案、任务或通知。
INSERT INTO trade_order(id,kind,department_id,order_date,delivery_date,party_id,party_name,company_id,company_name,
    order_no,status,total_qty,total_amount,local_amount,external_no,remark,production_remark,packing_remark,
    version,create_by,create_time,approved_by,approved_at)
SELECT @p+r.n,t.kind,t.department_id,DATE(@stamp),DATE(@stamp)+INTERVAL 14 DAY,t.party_id,t.party_name,t.company_id,t.company_name,
    r.bill,r.state,r.qty,125*r.qty,125*r.qty,CONCAT(r.bill,'-EXT'),r.note,'前幅平整，按样板确定扣位。','按 PO 分装。',
    IF(r.n=1,1,0),t.create_by,@stamp,IF(r.n=1,t.create_by,NULL),IF(r.n=1,@stamp,NULL)
FROM trade_order t CROSS JOIN (VALUES ROW(1,'DEMO-P1-MO','APPROVED',20,'首件确认及分批下达'),
    ROW(2,'DEMO-P1-PENDING','DRAFT',5,'审批待办演示')) AS r(n,bill,state,qty,note)
WHERE @seed AND t.id=@mo_ref;

INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,po,color,color_code,size_name,
    quantity,price,amount,unit_name,due_date,create_by,create_time)
SELECT t.id+2,t.id,1,i.id,i.code,i.name,'淘宝','焦糖','DEMO-BR','M',
    t.total_qty,125,t.total_amount,'件',t.delivery_date,t.create_by,@stamp
FROM trade_order t JOIN product_item i ON i.id=@style
WHERE @seed AND t.id IN (@p+1,@p+2);

INSERT INTO trade_order_bom(id,order_id,position_no,item_id,item_code,material_id,material_code,material_name,
    source_version,accessory_flag,usage_name,spec_name,color_number,unit_name,quantity,loss_rate,price,create_by,create_time)
SELECT @p+4+r.n,t.id,r.n,@style,'DEMO-KH-04',m.id,m.code,m.name,m.version,m.accessory_flag,
    r.part_name,r.spec,'焦糖 (DEMO-02)',r.unit_name,r.qty,r.loss,r.price,t.create_by,@stamp
FROM trade_order t CROSS JOIN (VALUES ROW(1,'DEMO-ML-01','大身','150cm','米',1.3,3,22),
    ROW(2,'DEMO-FL-01','门襟','15mm','粒',6,1,0.30)) AS r(n,code,part_name,spec,unit_name,qty,loss,price)
JOIN material_item m ON m.code=r.code AND m.disabled_flag=0 AND m.deleted=0
WHERE @seed AND t.id=@p+1;

INSERT INTO trade_order_measurement(id,order_id,position_no,item_id,item_code,measure_position,measure_method,
    size_code,measure_value,tolerance,create_by,create_time)
SELECT @p+7,t.id,1,@style,'DEMO-KH-04','胸围','平量','M',40,1,t.create_by,@stamp
FROM trade_order t WHERE @seed AND t.id=@p+1;

INSERT INTO trade_order_milestone(id,order_id,position_no,node_name,planned_date,create_by,create_time)
SELECT @p+8,t.id,1,'首件确认',t.order_date+INTERVAL 2 DAY,t.create_by,@stamp
FROM trade_order t WHERE @seed AND t.id=@p+1;

-- 制单配码、尺寸、用料分配逐项指向首单。工艺为演示快照，不修改款号工艺。
INSERT INTO mps_order(id,number,status,department_id,production_id,production_version,biz_date,due_date,
    total_quantity,production_remark,packing_remark,production_data,remark,version,create_by,create_time,update_by,update_time)
SELECT @p+20,'DEMO-P1-MPS','APPROVED',t.department_id,t.id,t.version,t.order_date,
    t.delivery_date-INTERVAL 3 DAY,10,t.production_remark,t.packing_remark,
    JSON_OBJECT('measurements',JSON_ARRAY(JSON_OBJECT('position',s.measure_position,'method',s.measure_method,
        'sizeCode',s.size_code,'value',s.measure_value,'tolerance',s.tolerance)),
        'crafts',JSON_ARRAY(JSON_OBJECT('position','前幅','instruction','平整')),'routes',JSON_ARRAY(),'packs',JSON_ARRAY(),
        'materials',(SELECT JSON_ARRAYAGG(JSON_OBJECT(
            'bomId',CAST(b.id AS CHAR),'materialId',CAST(b.material_id AS CHAR),
            'accessoryFlag',CAST(IF(b.accessory_flag=1,'true','false') AS JSON),
            'materialCode',b.material_code,'materialName',b.material_name,'specName',b.spec_name,
            'unitName',b.unit_name,'usageName',b.usage_name,'colorNumber',b.color_number,
            'styleColor',b.style_color,'styleSize',b.style_size,'po',b.po,
            'singleQty',CAST(b.quantity AS CHAR),'lossRate',CAST(b.loss_rate AS CHAR),
            'productionLines',JSON_ARRAY(CAST(l.id AS CHAR))))
            FROM trade_order_bom b WHERE b.order_id=t.id AND b.deleted=0)),
    '首批 10 件，胸围平量，前幅平整。',1,t.create_by,@stamp,t.create_by,@stamp
FROM trade_order t JOIN trade_order_measurement s ON s.order_id=t.id JOIN trade_order_line l ON l.order_id=t.id
WHERE @seed AND t.id=@p+1;

INSERT INTO mps_line(id,order_id,production_line_id,seq,item_id,item_code,item_name,po,color,size_name,
    quantity,create_by,create_time)
SELECT @p+21,h.id,l.id,1,l.item_id,l.item_code,l.item_name,l.po,l.color,l.size_name,h.total_quantity,h.create_by,@stamp
FROM mps_order h JOIN trade_order_line l ON l.order_id=h.production_id WHERE @seed AND h.id=@p+20;

INSERT INTO mps_step(id,order_id,seq,operation_id,operation_code,operation_name,work_hours,price,create_by,create_time)
SELECT @p+21+r.n,h.id,r.n,o.id,o.code,o.name,o.work_hours,o.price,h.create_by,@stamp
FROM mps_order h CROSS JOIN (VALUES ROW(1,'DEMO-OP-01'),ROW(2,'DEMO-OP-02')) AS r(n,code)
JOIN process_operation o ON o.code=r.code AND o.check_state=1 AND o.status=1 AND o.deleted=0
WHERE @seed AND h.id=@p+20;

INSERT INTO cooperation_document(id,number,kind,status,department_id,biz_date,due_date,factory_id,process_id,
    production_id,mps_id,extra_fee,total_quantity,total_amount,remark,version,create_by,create_time,update_by,update_time)
SELECT @p+30,'DEMO-P1-XP','process','APPROVED',h.department_id,h.biz_date,h.due_date,@factory,@process,
    h.production_id,h.id,0,h.total_quantity,h.total_quantity*5.2,'首批锁眼钉扣，未领料、未入库。',2,h.create_by,@stamp,h.create_by,@stamp
FROM mps_order h WHERE @seed AND h.id=@p+20;

INSERT INTO cooperation_line(id,document_id,biz_seq,line_type,production_line_id,mps_line_id,
    style_id,po,color,biz_size,quantity,price,amount,create_by,create_time)
SELECT @p+31,d.id,1,'OUTPUT',l.production_line_id,l.id,l.item_id,l.po,l.color,l.size_name,
    l.quantity,5.2,d.total_amount,d.create_by,@stamp
FROM cooperation_document d JOIN mps_line l ON l.order_id=d.mps_id WHERE @seed AND d.id=@p+30;

INSERT INTO cooperation_line(id,document_id,biz_seq,line_type,material_id,spec,quantity,price,amount,create_by,create_time)
SELECT @p+31+b.position_no,d.id,1+b.position_no,'BOM',b.material_id,b.spec_name,b.quantity*d.total_quantity,b.price,
    b.quantity*d.total_quantity*b.price,d.create_by,@stamp
FROM cooperation_document d JOIN trade_order_bom b ON b.order_id=d.production_id WHERE @seed AND d.id=@p+30;

INSERT INTO demo_p1_production_guard (ok)
SELECT @done OR (@seed
    AND (SELECT COUNT(*) FROM trade_order WHERE id IN (@p+1,@p+2))=2
    AND (SELECT COUNT(*) FROM trade_order_line WHERE order_id IN (@p+1,@p+2))=2
    AND (SELECT COUNT(*) FROM trade_order_bom WHERE order_id=@p+1)=2
    AND (SELECT COUNT(*) FROM trade_order_measurement WHERE order_id=@p+1)=1
    AND (SELECT COUNT(*) FROM trade_order_milestone WHERE order_id=@p+1)=1
    AND (SELECT COUNT(*) FROM mps_order WHERE id=@p+20 AND production_id=@p+1
        AND JSON_LENGTH(production_data,'$.materials')=2)=1
    AND (SELECT COUNT(*) FROM mps_line WHERE order_id=@p+20 AND production_line_id=@p+3)=1
    AND (SELECT COUNT(*) FROM mps_step WHERE order_id=@p+20)=2
    AND (SELECT COUNT(*) FROM cooperation_document WHERE id=@p+30 AND mps_id=@p+20)=1
    AND (SELECT COUNT(*) FROM cooperation_line WHERE document_id=@p+30)=3);
COMMIT;
DROP TEMPORARY TABLE demo_p1_production_guard;
SELECT IF(@done,'已存在，保留办理结果','新增生产订单两张、制单和外协加工单各一张') AS result;
