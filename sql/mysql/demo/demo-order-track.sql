-- 生产订单进度。仅用于已安装 demo.sql 的本机隔离库 di_plus_p0second。
-- 使用同一 MySQL 8 会话，先备份、停止并发写入，遇错立即停止并回滚，不使用 --force。
-- 保留号段 862812560000001 至 862812560000005。只建 1 个生产单、2 行配码和 2 项用料。
-- 不补发制单、不写抵扣或库存流水、不授权。已办理、作废或删除的样例均不重置。
-- 错误 1242 表示目标库、来源、保留号段或插入数量不符合预期。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
START TRANSACTION;
SET @track_seed = 0;
SET @track_target = (BINARY DATABASE()='di_plus_p0second');
SET @track_id = 862812560000001;
SET @track_exists = EXISTS (
    SELECT 1 FROM trade_order
    WHERE id=@track_id AND order_no='DEMO-MO-TRACK' AND kind='PRODUCTION_ORDER'
      AND create_by=860723000000030 AND department_id=860723000000011
);
SET @track_free = NOT EXISTS (
    SELECT 1 FROM trade_order WHERE id=@track_id OR order_no='DEMO-MO-TRACK'
) AND NOT EXISTS (
    SELECT 1 FROM trade_order_line WHERE order_id=@track_id OR id IN (@track_id+1,@track_id+2)
) AND NOT EXISTS (
    SELECT 1 FROM trade_order_bom WHERE order_id=@track_id OR id IN (@track_id+3,@track_id+4)
);
-- 仅借用已有仓储演示的客户、款色码、物料等档案，订单和用料保留各自的来源标识。
SET @track_source = (
    SELECT h.id FROM trade_order h
    JOIN customer_archive c ON c.id=h.party_id AND c.code='DEMO-CU-02' AND c.deleted=0 AND c.status=1
    JOIN `user` u ON u.id=h.create_by AND u.username='demo.archive.1' AND u.department_id=h.department_id
        AND u.disabled_flag=1 AND u.administrator_flag=0 AND u.deleted=0
    JOIN trade_order_line l ON l.id=860724000003310 AND l.order_id=h.id AND l.deleted=0
        AND l.color_code='DEMO-BR' AND l.color='焦糖' AND l.size_name='M' AND l.unit_name='件'
    JOIN product_item i ON i.id=l.item_id AND i.code='DEMO-KH-04' AND i.deleted=0 AND i.disabled_flag=0
    WHERE h.id=860724000003300 AND h.order_no='DEMO-MO-WMS' AND h.kind='PRODUCTION_ORDER' AND h.deleted=0
      AND h.create_by=860723000000030 AND h.department_id=860723000000011
      AND (SELECT COUNT(*) FROM material_item m WHERE m.deleted=0 AND m.disabled_flag=0
          AND (m.id,m.code,m.accessory_flag) IN ((860723000000220,'DEMO-ML-01',0),(860723000000222,'DEMO-FL-01',1)))=2
);
SET @track_seed = (@track_target AND @track_free AND @track_source IS NOT NULL);
SET @track_guard = (SELECT 1 UNION ALL SELECT 0
    WHERE COALESCE(@track_target,0)<>1 OR (@track_exists=0 AND @track_seed<>1));
SET @track_now = CURRENT_TIMESTAMP;
INSERT INTO trade_order(id,kind,department_id,order_date,delivery_date,party_id,party_name,order_no,status,
                        total_qty,total_amount,local_amount,external_no,remark,create_by,create_time,approved_by,approved_at)
SELECT @track_id,h.kind,h.department_id,DATE(@track_now)-INTERVAL 8 DAY,DATE(@track_now)-INTERVAL 1 DAY,
       h.party_id,h.party_name,'DEMO-MO-TRACK','APPROVED',3,375,375,'DEMO-TRACK-EXT',
       '同款同色同码分两组 PO，海外单另配门襟扣。',h.create_by,@track_now,h.create_by,@track_now
FROM trade_order h WHERE h.id=@track_source AND @track_guard=1 AND @track_seed=1;
SET @track_heads = ROW_COUNT();

INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,po,color,color_code,
                             size_name,quantity,price,amount,unit_name,due_date,create_by,create_time)
SELECT @track_id+v.n,h.id,v.n,l.item_id,l.item_code,l.item_name,v.po,l.color,l.color_code,
       l.size_name,v.qty,125,v.qty*125,l.unit_name,h.delivery_date,h.create_by,@track_now
FROM trade_order h JOIN trade_order_line l ON l.id=860724000003310 AND l.order_id=@track_source AND l.deleted=0
CROSS JOIN (VALUES ROW(1,'淘宝',1),ROW(2,'海外',2)) AS v(n,po,qty)
WHERE h.id=@track_id AND @track_seed=1 AND @track_heads=1;
SET @track_lines = ROW_COUNT();

INSERT INTO trade_order_bom(id,order_id,position_no,item_id,item_code,material_id,material_code,material_name,
                            source_version,accessory_flag,po,usage_name,spec_name,color_number,unit_name,
                            quantity,loss_rate,price,create_by,create_time)
SELECT @track_id+2+v.n,l.order_id,v.n,l.item_id,l.item_code,m.id,m.code,m.name,m.version,m.accessory_flag,
       v.po,v.part_name,v.spec,'焦糖 (DEMO-02)',v.unit_name,v.qty,0,v.price,l.create_by,@track_now
FROM trade_order_line l CROSS JOIN (VALUES
    ROW(1,860723000000220,NULL,'大身','150cm','米',1,22),
    ROW(2,860723000000222,'海外','门襟','15mm','粒',2,0.30)
) AS v(n,material_id,po,part_name,spec,unit_name,qty,price)
JOIN material_item m ON m.id=v.material_id AND m.disabled_flag=0 AND m.deleted=0
WHERE l.id=@track_id+1 AND l.order_id=@track_id AND @track_seed=1 AND @track_lines=2;
SET @track_materials = ROW_COUNT();
SET @track_check = (SELECT 1 UNION ALL SELECT 0
    WHERE @track_heads<>@track_seed OR @track_lines<>2*@track_seed OR @track_materials<>2*@track_seed);
COMMIT;
SELECT @track_heads AS new_orders,@track_lines AS new_lines,@track_materials AS new_materials;
