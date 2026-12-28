-- 仅限已装 V20261228.59 与 demo.sql 的本机隔离库 di_plus_p0second。
-- 同一连接、停止并发写入、遇错回滚，禁止 --force。目标库错误、依赖缺失、主键冲突时停止。
-- 一张自制 2 件的已审制单，面料领 2.5 退 0.5、辅料领 4，2 件合格报工。
-- 独立订单、批次和流水，不动已有单据、角色和授权。重复执行不重置办理状态。
-- 不直接写入成本结果。通过制单成本核算页面试算、确认、撤销，再执行 demo-mps-cost-check.sql。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_mps_cost_guard (
    ok tinyint unsigned NOT NULL,
    CONSTRAINT chk_demo_cost_safe CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
INSERT INTO demo_mps_cost_guard VALUES (BINARY DATABASE()='di_plus_p0second');
SET @mc=862812590000000;
SET @mc_src=860724000003300;
SET @mc_wh=860724000003401;
SET @mc_now=NOW()-INTERVAL 6 MINUTE;
SET @mc_today=DATE(@mc_now);
SET @mc_done=EXISTS (
    SELECT 1 FROM mps_order h JOIN trade_order t ON t.id=h.production_id
    WHERE h.id=@mc+30 AND h.number='DEMO-MPS-COST' AND t.id=@mc
      AND t.order_no='DEMO-COST-MO' AND t.create_by=860723000000030
) AND (SELECT COUNT(*) FROM supply_record WHERE id BETWEEN @mc+40 AND @mc+50
        AND number LIKE 'DEMO-COST-%')=11;
SET @mc_clear=NOT EXISTS (SELECT 1 FROM trade_order WHERE id BETWEEN @mc AND @mc+2 OR order_no LIKE 'DEMO-COST-%')
    AND NOT EXISTS (SELECT 1 FROM trade_order_line WHERE id BETWEEN @mc+10 AND @mc+12 OR order_id BETWEEN @mc AND @mc+2)
    AND NOT EXISTS (SELECT 1 FROM trade_order_bom WHERE id IN (@mc+21,@mc+22) OR order_id=@mc)
    AND NOT EXISTS (SELECT 1 FROM mps_order WHERE id=@mc+30 OR number='DEMO-MPS-COST' OR production_id=@mc)
    AND NOT EXISTS (SELECT 1 FROM mps_line WHERE id=@mc+31 OR order_id=@mc+30)
    AND NOT EXISTS (SELECT 1 FROM mps_step WHERE id=@mc+32 OR order_id=@mc+30)
    AND NOT EXISTS (SELECT 1 FROM mps_cost WHERE mps_id=@mc+30)
    AND NOT EXISTS (SELECT 1 FROM supply_record WHERE id BETWEEN @mc+40 AND @mc+50 OR number LIKE 'DEMO-COST-%')
    AND NOT EXISTS (SELECT 1 FROM supply_event WHERE id BETWEEN @mc+100 AND @mc+132
                    OR record_id BETWEEN @mc+40 AND @mc+50 OR lot_id IN (@mc+42,@mc+47));
SET @mc_ready=(SELECT COUNT(*) FROM trade_order t
    JOIN trade_order_line l ON l.order_id=t.id AND l.id=t.id+10 AND l.deleted=0
    JOIN `user` u ON u.id=t.create_by AND u.department_id=t.department_id AND u.disabled_flag=1
        AND u.administrator_flag=0 AND u.deleted=0 AND u.username IN ('demo.archive.1','demo.archive.2')
    WHERE t.deleted=0 AND t.currency_id=860723000001001 AND t.exchange_rate=1 AND
        (t.id,t.order_no,t.kind,l.item_code,l.item_id) IN (
            (@mc_src,'DEMO-MO-WMS','PRODUCTION_ORDER','DEMO-KH-04',860723000000303),
            (@mc_src+1,'DEMO-FC-WMS','FABRIC_PURCHASE','DEMO-ML-01',860723000000220),
            (@mc_src+2,'DEMO-AC-WMS','ACCESSORY_PURCHASE','DEMO-FL-01',860723000000222)))=3
    AND EXISTS (SELECT 1 FROM process_operation WHERE code='DEMO-OP-01' AND price=1.2
                AND status=1 AND check_state=1 AND deleted=0)
    AND EXISTS (SELECT 1 FROM partner_factory_line WHERE id=860723000000631 AND factory_id=860723000000611 AND deleted=0)
    AND (SELECT COUNT(*) FROM basic_location WHERE warehouse_id=@mc_wh
        AND id IN (860724000003402,860724000003408) AND deleted=0)=2
    AND NOT EXISTS (SELECT 1 FROM stock_month WHERE warehouse_id=@mc_wh AND closed=1
                     AND stock_type='material' AND LAST_DAY(period_start)>=@mc_today)
    AND NOT EXISTS (SELECT 1 FROM supply_record WHERE kind='Schedule' AND line_id=860723000000631
        AND biz_date=@mc_today AND deleted=0 AND status IN ('DRAFT','APPROVED') AND capacity<>120)
    AND (SELECT COALESCE(SUM(quantity),0) FROM supply_record WHERE kind='Schedule' AND line_id=860723000000631
        AND biz_date=@mc_today AND deleted=0 AND status IN ('DRAFT','APPROVED'))<=118
    AND NOT EXISTS (SELECT 1 FROM supply_schedule_capacity WHERE line_id=860723000000631
        AND biz_date=@mc_today AND capacity<>120);
SET @mc_seed=(@mc_ready AND @mc_clear);
INSERT INTO demo_mps_cost_guard VALUES (@mc_done OR @mc_seed);

-- 沿用客户、供应商和档案，只为本制单新增独立采购来源及用料。
INSERT INTO trade_order(id,kind,department_id,order_date,delivery_date,party_id,party_name,company_id,company_name,
    order_no,status,total_qty,total_amount,local_amount,currency_id,currency_name,exchange_rate,
    external_no,remark,create_by,create_time,approved_by,approved_at)
SELECT @mc+v.n,t.kind,t.department_id,@mc_today,@mc_today+INTERVAL 5 DAY,t.party_id,t.party_name,t.company_id,t.company_name,
    v.bill,'APPROVED',v.qty,v.amt,v.amt,t.currency_id,t.currency_name,t.exchange_rate,
    CONCAT(v.bill,'-EXT'),'DEMO · 制单实际净耗与工价核对',t.create_by,@mc_now,t.create_by,@mc_now
FROM (VALUES ROW(0,'DEMO-COST-MO',2,250),ROW(1,'DEMO-COST-FC',4,88),ROW(2,'DEMO-COST-AC',8,2.4)) AS v(n,bill,qty,amt)
JOIN trade_order t ON t.id=@mc_src+v.n WHERE @mc_seed;

INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,spec,color,color_code,size_name,
    quantity,price,amount,unit_name,po,create_by,create_time)
SELECT t.id+10,t.id,1,l.item_id,l.item_code,l.item_name,l.spec,l.color,l.color_code,l.size_name,
    t.total_qty,t.total_amount/t.total_qty,t.total_amount,l.unit_name,l.po,t.create_by,@mc_now
FROM trade_order t JOIN trade_order_line l ON l.id=@mc_src+(t.id-@mc)+10
WHERE @mc_seed AND t.id BETWEEN @mc AND @mc+2;

INSERT INTO trade_order_bom(id,order_id,position_no,item_id,item_code,material_id,material_code,material_name,
    source_version,accessory_flag,usage_name,spec_name,color_number,unit_name,quantity,loss_rate,price,create_by,create_time)
SELECT l.id+10,@mc,m.accessory_flag+1,p.item_id,p.item_code,m.id,m.code,m.name,m.version,m.accessory_flag,
    IF(m.accessory_flag,'门襟','大身'),l.spec,'焦糖 (DEMO-02)',l.unit_name,IF(m.accessory_flag,2,1.25),0,l.price,p.create_by,@mc_now
FROM trade_order_line l JOIN material_item m ON m.id=l.item_id AND m.deleted=0 AND m.disabled_flag=0
JOIN trade_order_line p ON p.id=@mc+10
WHERE @mc_seed AND l.id IN (@mc+11,@mc+12);

INSERT INTO mps_order(id,number,status,department_id,production_id,production_version,biz_date,due_date,
    total_quantity,production_data,remark,version,create_by,create_time)
SELECT @mc+30,'DEMO-MPS-COST','APPROVED',t.department_id,t.id,t.version,t.order_date,t.delivery_date,t.total_qty,
    JSON_OBJECT('measurements',JSON_ARRAY(),'crafts',JSON_ARRAY(),'routes',JSON_ARRAY(),'packs',JSON_ARRAY(),
        'materials',(SELECT JSON_ARRAYAGG(JSON_OBJECT(
            'bomId',CAST(b.id AS CHAR),'materialId',CAST(b.material_id AS CHAR),
            'accessoryFlag',CAST(IF(b.accessory_flag=1,'true','false') AS JSON),
            'materialCode',b.material_code,'materialName',b.material_name,'specName',b.spec_name,
            'unitName',b.unit_name,'usageName',b.usage_name,'colorNumber',b.color_number,
            'singleQty',CAST(b.quantity AS CHAR),'lossRate',CAST(b.loss_rate AS CHAR)))
            FROM trade_order_bom b WHERE b.order_id=t.id AND b.deleted=0)),
    'DEMO · 领退净耗与实际报工核算',1,t.create_by,@mc_now
FROM trade_order t WHERE @mc_seed AND t.id=@mc;

INSERT INTO mps_line(id,order_id,production_line_id,seq,item_id,item_code,item_name,po,color,size_name,quantity,create_by,create_time)
SELECT @mc+31,@mc+30,l.id,1,l.item_id,l.item_code,l.item_name,l.po,l.color,l.size_name,l.quantity,l.create_by,@mc_now
FROM trade_order_line l WHERE @mc_seed AND l.id=@mc+10;

INSERT INTO mps_step(id,order_id,seq,operation_id,operation_code,operation_name,work_hours,price,create_by,create_time)
SELECT @mc+32,h.id,1,p.id,p.code,p.name,p.work_hours,p.price,h.create_by,@mc_now
FROM mps_order h JOIN process_operation p ON p.code='DEMO-OP-01' AND p.deleted=0 WHERE @mc_seed AND h.id=@mc+30;

-- 两张采购单各一批，收货、质检、入库、领料依序建立，退料只回原面料批次。
INSERT INTO supply_record(id,kind,number,status,department_id,biz_date,warehouse_id,bin_id,
    purchase_order_id,purchase_id,source_id,lot_id,batch,quantity,rejected,unit_cost,
    material_id,spec,color,unit,currency_id,party_id,order_id,bom_id,style_line_id,mps_id,
    version,create_by,create_time,update_by,update_time)
SELECT @mc+v.n,v.k,CONCAT('DEMO-COST-',v.tag),IF(v.ver=2,'POSTED','APPROVED'),
    actor.department_id,@mc_today,@mc_wh,IF(v.ver=2,IF(v.p=1,860724000003402,860724000003408),NULL),
    t.id,l.id,@mc+v.parent_n,IF(v.ver=2,IF(v.p=1,@mc+42,@mc+47),NULL),
    IF(v.p=1,'DEMO-COST-F','DEMO-COST-A'),v.qty,IF(v.k='Quality',0,NULL),l.price,
    l.item_id,l.spec,l.color_code,l.unit_name,t.currency_id,t.party_id,IF(v.n IN (43,44,48),@mc,NULL),
    IF(v.n IN (43,44,48),@mc+20+v.p,NULL),IF(v.n IN (43,44,48),@mc+10,NULL),IF(v.n IN (43,44,48),@mc+30,NULL),
    v.ver,actor.create_by,TIMESTAMPADD(SECOND,v.n*5,@mc_now),actor.create_by,TIMESTAMPADD(SECOND,v.n*5+v.ver,@mc_now)
FROM (VALUES ROW(40,1,'Receipt','F-RC',4,NULL,1),ROW(41,1,'Quality','F-QC',4,40,1),
    ROW(42,1,'Inbound','F-IN',4,41,2),ROW(43,1,'Issue','F-IS',2.5,42,2),ROW(44,1,'Refund','F-RF',0.5,43,2),
    ROW(45,2,'Receipt','A-RC',8,NULL,1),ROW(46,2,'Quality','A-QC',8,45,1),
    ROW(47,2,'Inbound','A-IN',8,46,2),ROW(48,2,'Issue','A-IS',4,47,2)) AS v(n,p,k,tag,qty,parent_n,ver)
JOIN trade_order t ON t.id=@mc+v.p JOIN trade_order_line l ON l.order_id=t.id
JOIN trade_order actor ON actor.id=IF(v.n IN (43,44,48),@mc,t.id) WHERE @mc_seed;

INSERT INTO supply_record(id,kind,number,status,department_id,biz_date,factory_id,line_id,capacity,source_id,
    production_id,order_id,style_id,mps_line_id,quantity,rejected,version,create_by,create_time,update_by,update_time)
SELECT @mc+v.n,v.k,v.bill,'APPROVED',t.department_id,@mc_today,860723000000611,
    IF(v.n=49,860723000000631,NULL),IF(v.n=49,120,NULL),IF(v.n=49,NULL,@mc+49),
    @mc+10,t.id,860723000000303,@mc+31,2,IF(v.n=50,0,NULL),1,t.create_by,
    TIMESTAMPADD(SECOND,v.n*5,@mc_now),t.create_by,TIMESTAMPADD(SECOND,v.n*5+1,@mc_now)
FROM trade_order t CROSS JOIN (VALUES ROW(49,'Schedule','DEMO-COST-SC'),ROW(50,'Progress','DEMO-COST-PG')) AS v(n,k,bill)
WHERE @mc_seed AND t.id=@mc;

INSERT INTO supply_event(id,record_id,record_version,action_name,lot_id,delta,operator_id,event_time)
SELECT @mc+100+(r.id-(@mc+40))*3+v.ver,r.id,v.ver,v.act,r.lot_id,
    CASE WHEN v.ver=2 AND r.kind='Issue' THEN -r.quantity WHEN v.ver=2 THEN r.quantity ELSE 0 END,
    r.create_by,TIMESTAMPADD(SECOND,v.ver,r.create_time)
FROM supply_record r JOIN (VALUES ROW(0,'add'),ROW(1,'approve'),ROW(2,'post')) AS v(ver,act) ON v.ver<=r.version
WHERE @mc_seed AND r.id BETWEEN @mc+40 AND @mc+50;

INSERT INTO demo_mps_cost_guard
SELECT @mc_done OR (@mc_seed
    AND (SELECT COUNT(*) FROM trade_order_bom WHERE order_id=@mc)=2
    AND (SELECT COUNT(*) FROM mps_step WHERE order_id=@mc+30 AND price=1.2)=1
    AND (SELECT COUNT(*) FROM mps_line WHERE order_id=@mc+30 AND quantity=2)=1
    AND (SELECT COUNT(*) FROM supply_event WHERE record_id BETWEEN @mc+40 AND @mc+50)=27
    AND (SELECT SUM(delta) FROM supply_event WHERE lot_id=@mc+42)=2
    AND (SELECT SUM(delta) FROM supply_event WHERE lot_id=@mc+47)=4);
COMMIT;
DROP TEMPORARY TABLE demo_mps_cost_guard;
SELECT IF(@mc_seed,'新增制单成本样例','保留原办理状态') AS result, 'DEMO-MPS-COST' AS mps_number;
