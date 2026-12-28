-- 仅用于本机空库初始化的 di_plus_cross_qa。依次完成本轮结构、demo.sql、demo-cross.sql，停写并备份。
-- 使用 860728000008001 至 860728000008080 段内编号。仅新增未审资料、草稿及四条零变动创建事件。
-- 不导入审批、占库流水、核销、逐件借还、调度或授权。支持 DELIMITER 的 MySQL 8.4 客户端遇错即停。
SET NAMES utf8mb4;
DELIMITER $$
CREATE PROCEDURE di_plus_cross_qa.demo_flow_1228(IN chosen_db VARCHAR(64))
seed: BEGIN
    DECLARE b BIGINT DEFAULT 860728000008000;
    DECLARE owner_key BIGINT DEFAULT 860723000000030;
    DECLARE buyer_key BIGINT DEFAULT 860723000000031;
    DECLARE customer_key BIGINT DEFAULT 860728000007002;
    DECLARE sku_key BIGINT DEFAULT 860728000007020;
    DECLARE item_key BIGINT DEFAULT 860723000000303;
    DECLARE inspector_key BIGINT;
    DECLARE stamp DATETIME DEFAULT CURRENT_TIMESTAMP;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    IF chosen_db IS NULL OR CAST(chosen_db AS BINARY)<>CAST('di_plus_cross_qa' AS BINARY)
       OR SUBSTRING_INDEX(USER(),'@',-1) NOT IN ('localhost','127.0.0.1','::1') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='仅限本机 di_plus_cross_qa 隔离副本';
    END IF;
    START TRANSACTION;
    IF (SELECT COUNT(*) FROM `user` WHERE disabled_flag=1 AND administrator_flag=0 AND deleted=0
        AND (id,username,department_id) IN ((owner_key,'demo.archive.1',860723000000011),(buyer_key,'demo.archive.2',860723000000012)))<>2
       OR NOT EXISTS (SELECT 1 FROM config WHERE id=860724000003999 AND config_key='demo.execution.1224' AND deleted=0) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请核对 demo.sql 演示账号、仓储样本';
    END IF;
    -- 原子写入的销售订单作为整组标记。已办理的业务不重置，删除后不补造。
    IF EXISTS (SELECT 1 FROM sales_order WHERE id=b+1 AND number='DEMO-FLOW-SO' AND create_by=owner_key) THEN
        IF (SELECT COUNT(*) FROM sample_document WHERE (id,number,kind) IN
             ((b+41,'DEMO-FLOW-QUOTE','quote'),(b+42,'DEMO-FLOW-SAMPLE','order')) AND create_by=owner_key)<>2
           OR (SELECT COUNT(*) FROM supply_record WHERE (id,number,kind) IN
             ((b+11,'DEMO-FLOW-DF','FabricDelivery'),(b+12,'DEMO-FLOW-DA','AccessoryDelivery'),
              (b+13,'DEMO-FLOW-QF','FabricQuality'),(b+14,'DEMO-FLOW-QA','AccessoryQuality')) AND create_by=buyer_key)<>4 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='演示业务键冲突或身份不符，请对照备份核实';
        END IF;
        COMMIT;
        SELECT '已生成整组样本，保留当前办理状态' AS result;
        LEAVE seed;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM customer_archive WHERE id=customer_key AND code='DEMO-CROSS-CU' AND status=1 AND deleted=0)
       OR NOT EXISTS (SELECT 1 FROM product_sku s JOIN product_item i ON s.item_id=i.id
           JOIN product_item_color c ON c.id=s.item_color_id AND c.item_id=i.id AND c.deleted=0 AND c.disabled_flag=0
           JOIN product_item_size z ON z.id=s.item_size_id AND z.item_id=i.id AND z.deleted=0 AND z.disabled_flag=0
           WHERE i.id=item_key AND i.code='DEMO-KH-04' AND i.disabled_flag=0 AND i.deleted=0
             AND s.id=sku_key AND s.barcode='DEMO-CROSS-SKU' AND s.disabled_flag=0 AND s.deleted=0
             AND c.code='DEMO-BR' AND c.name='焦糖' AND z.code='M' AND z.name='M')
       OR (SELECT COUNT(*) FROM product_item_size WHERE item_id=item_key AND code IN ('S','M','L') AND disabled_flag=0 AND deleted=0)<>3
       OR NOT EXISTS (SELECT 1 FROM material_item_spec WHERE item_id=860723000000220 AND name='150cm' AND deleted=0)
       OR EXISTS (SELECT 1 FROM product_item_tech_version WHERE item_id=item_key AND group_code IN ('grade','fitting','fill','box'))
       OR EXISTS (SELECT 1 FROM product_item_tech_line WHERE item_id=item_key AND group_code IN ('grade','fitting','fill','box')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请核对演示客户、款色码、用料、技术分组和 demo-cross.sql';
    END IF;
    IF EXISTS (SELECT 1 FROM sales_order_line WHERE order_id=b+1)
       OR EXISTS (SELECT 1 FROM stock_line WHERE sales_line_id=b+2 OR id BETWEEN b+11 AND b+14 OR lot_id BETWEEN b+11 AND b+14)
       OR EXISTS (SELECT 1 FROM cooperation_line WHERE id BETWEEN b+11 AND b+14)
       OR EXISTS (SELECT 1 FROM supply_event WHERE record_id BETWEEN b+11 AND b+14 OR lot_id BETWEEN b+11 AND b+14)
       OR EXISTS (SELECT 1 FROM supply_record WHERE source_id BETWEEN b+11 AND b+14 OR batch IN ('DEMO-FLOW-M','DEMO-FLOW-K'))
       OR EXISTS (SELECT 1 FROM sample_line WHERE document_id IN (b+41,b+42))
       OR EXISTS (SELECT 1 FROM sample_document WHERE source_id IN (b+41,b+42)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='演示关联键、批次或流水编号已被占用';
    END IF;

    INSERT INTO sales_order(id,number,status,department_id,biz_date,customer_id,shop,due_date,remark,total_quantity,total_amount,create_by,create_time)
    VALUES (b+1,'DEMO-FLOW-SO','DRAFT',860723000000011,DATE(stamp),customer_key,'秋日商行 · 中心店',DATE(stamp)+INTERVAL 14 DAY,
        '分两次配货，核对原订单未配量',4,800,owner_key,stamp);
    INSERT INTO sales_order_line(id,order_id,seq,sku_id,po,quantity,price,amount,line_remark,create_by,create_time)
    VALUES (b+2,b+1,1,sku_key,'淘宝',4,200,800,'先按手填单价，审批定价后再尝试手工取价',owner_key,stamp);

    -- 两类送货均引用独立采购行，不填仓库。核验未关联送货的收货、在途及已占送货量。
    INSERT INTO supply_record(id,number,kind,status,department_id,biz_date,purchase_order_id,purchase_id,
        material_id,spec,color,unit,unit_cost,party_id,currency_id,batch,quantity,roll_number,supplier_no,due_date,
        gross_weight,net_weight,remark,create_by,create_time)
    SELECT b+10+v.n,v.bill,v.delivery,'DRAFT',860723000000012,DATE(stamp),h.id,l.id,l.item_id,l.spec,
        COALESCE(NULLIF(l.color_code,''),l.color),l.unit_name,l.price,h.party_id,h.currency_id,v.lot,v.qty,
        IF(v.n=1,'DEMO-R01',NULL),CONCAT('DEMO-SHIP-',v.n),DATE(stamp)+INTERVAL 2 DAY,v.gross,v.net,'按批次送货，收货时再选仓',buyer_key,stamp
    FROM (VALUES ROW(1,'DEMO-FLOW-DF','FabricDelivery','DEMO-FC-WMS','FABRIC_PURCHASE',860723000000220,'DEMO-ML-01','DEMO-FLOW-M',10,3.5,3.3),
                 ROW(2,'DEMO-FLOW-DA','AccessoryDelivery','DEMO-AC-WMS','ACCESSORY_PURCHASE',860723000000222,'DEMO-FL-01','DEMO-FLOW-K',100,0.4,0.3))
      AS v(n,bill,delivery,order_number,order_kind,material,material_code,lot,qty,gross,net)
    JOIN trade_order h ON h.id=860724000003300+v.n AND h.order_no=v.order_number COLLATE utf8mb4_0900_as_cs
        AND h.kind=v.order_kind COLLATE utf8mb4_0900_as_cs AND h.status='APPROVED' AND h.deleted=0
        AND h.party_id=860723000000613 AND h.currency_id=860723000001001 AND COALESCE(h.adjustment_status,'')<>'PENDING'
    JOIN trade_order_line l ON l.id=860724000003310+v.n AND l.order_id=h.id AND l.item_id=v.material AND l.deleted=0
    JOIN material_item m ON m.id=l.item_id AND m.code=v.material_code COLLATE utf8mb4_0900_as_cs
        AND m.accessory_flag=v.n-1 AND m.disabled_flag=0 AND m.deleted=0
    WHERE l.quantity>=v.qty+(SELECT COALESCE(SUM(r.quantity),0) FROM supply_record r
            WHERE r.purchase_id=l.id AND r.deleted=0 AND r.status IN ('DRAFT','APPROVED','POSTED')
            AND (r.kind IN ('FabricDelivery','AccessoryDelivery','Transit') OR (r.kind='Receipt' AND r.source_id IS NULL)));
    IF ROW_COUNT()<>2 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='采购来源或剩余数量不足，整组回滚'; END IF;

    -- 仅采购行前检。逐卷数量与缺陷实测不形成任何收货或入退库额度。
    SELECT MIN(id) INTO inspector_key FROM `user` WHERE disabled_flag=0 AND deleted=0 AND real_name<>'' AND user_uid NOT LIKE 'open:%';
    IF inspector_key IS NULL OR NOT EXISTS (SELECT 1 FROM supply_aql_band a JOIN supply_aql_rule r ON r.sample_code=a.sample_code
            WHERE a.sampling_level='II' AND 100 BETWEEN a.first_qty AND a.last_qty AND r.quality_level='2.5'
              AND r.sample_qty=20 AND r.accept_limit=1 AND r.reject_limit=2) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='缺少启用检验员或 AQL 规则与预期不符';
    END IF;
    INSERT INTO supply_record(id,number,kind,status,department_id,biz_date,source_type,source_id,purchase_order_id,purchase_id,
        material_id,spec,color,unit,unit_cost,party_id,currency_id,quantity,inspector_id,inspection_type,sample_quantity,
        sampling_level,quality_level,aql_sample,aql_ac,aql_re,rejected,defect,inspection_items,remark,create_by,create_time)
    SELECT id+2,IF(id=b+11,'DEMO-FLOW-QF','DEMO-FLOW-QA'),IF(id=b+11,'FabricQuality','AccessoryQuality'),'DRAFT',
        department_id,biz_date,'PURCHASE',purchase_id,purchase_order_id,purchase_id,material_id,spec,color,unit,unit_cost,party_id,currency_id,
        quantity,inspector_key,IF(id=b+11,'FULL','SAMPLE'),IF(id=b+12,20,NULL),IF(id=b+12,'II',NULL),IF(id=b+12,'2.5',NULL),
        IF(id=b+12,20,NULL),IF(id=b+12,1,NULL),IF(id=b+12,2,NULL),IF(id=b+11,1,2),IF(id=b+11,'污迹','孔距偏差'),
        IF(id=b+11,'布面实测','四眼扣抽检'),'采购前检，仅作质量追踪',buyer_key,stamp
    FROM supply_record WHERE id IN (b+11,b+12);
    INSERT INTO supply_inspection_detail(id,inspection_id,rolls,flaws,create_by,create_time) VALUES
        (b+31,b+13,JSON_ARRAY(JSON_OBJECT('rollNo','DEMO-R01','rollQuantity','10','rollRejected','1')),
            JSON_ARRAY(JSON_OBJECT('flawRollNo','DEMO-R01','flawName','污迹','flawPosition','2米','flawPoints','2','flawQuantity','1')),buyer_key,stamp),
        (b+32,b+14,JSON_ARRAY(),JSON_ARRAY(JSON_OBJECT('flawName','孔距偏差','flawQuantity','2')),buyer_key,stamp);
    INSERT INTO supply_event(id,record_id,record_version,action_name,delta,operator_id,event_time)
    SELECT id+10,id,0,'add',0,buyer_key,stamp FROM supply_record WHERE id BETWEEN b+11 AND b+14;
    IF ROW_COUNT()<>4 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='创建事件不完整'; END IF;

    INSERT INTO sample_document(id,number,kind,status,department_id,biz_date,style_id,customer_id,quote_color,quote_size,
        labor_cost,other_cost,profit_rate,amount,due_date,sample_type,remark,create_by,create_time) VALUES
        (b+41,'DEMO-FLOW-QUOTE','quote','DRAFT',860723000000011,DATE(stamp),item_key,customer_key,'焦糖','M',
            20,5,10,58.96,NULL,NULL,'主料单耗 1.3 米，人工 20，其他 5，利润率 10%',owner_key,stamp),
        (b+42,'DEMO-FLOW-SAMPLE','order','DRAFT',860723000000011,DATE(stamp),item_key,customer_key,NULL,NULL,
            NULL,NULL,NULL,NULL,DATE(stamp)+INTERVAL 7 DAY,'初样','按件借还、图片评审与返修排期',owner_key,stamp);
    INSERT INTO sample_line(id,document_id,biz_seq,material_id,spec,quantity,price,line_amount,color,biz_size,create_by,create_time) VALUES
        (b+43,b+41,1,860723000000220,'150cm',1.3,22,28.6,NULL,NULL,owner_key,stamp),
        (b+44,b+42,1,NULL,NULL,2,NULL,NULL,'焦糖','M',owner_key,stamp),
        (b+45,b+42,2,NULL,NULL,1,NULL,NULL,'焦糖','L',owner_key,stamp);

    INSERT INTO product_item_tech_version(id,item_id,group_code,version,create_by,create_time)
    SELECT b+50+n,item_key,g,1,owner_key,stamp FROM (VALUES ROW(1,'grade'),ROW(2,'fitting'),ROW(3,'fill'),ROW(4,'box')) AS v(n,g);
    INSERT INTO product_item_tech_line(id,item_id,group_code,sort_order,name,style_size,measure_unit,measure_value,
        positive_error,negative_error,wash_value,original_value,customer_value,step_before,step_after,create_by,create_time)
    SELECT b+60+n,item_key,'grade',n,'后中衣长',sz,'cm',cm,0.5,0.5,cm-0.5,cm,cm,2,2,owner_key,stamp
    FROM (VALUES ROW(1,'S',64),ROW(2,'M',66),ROW(3,'L',68)) AS v(n,sz,cm);
    INSERT INTO product_item_tech_line(id,item_id,group_code,sort_order,name,person_name,person_code,department_name,
        measure_unit,measure_value,create_by,create_time)
    VALUES (b+64,item_key,'fitting',1,'胸围','演示试衣员','DEMO-FIT-01','试衣组','cm',94,owner_key,stamp);
    INSERT INTO product_item_tech_line(id,item_id,group_code,sort_order,name,style_size,fill_area,fill_rate,create_by,create_time)
    VALUES (b+65,item_key,'fill',1,'前片','M',0.5,160,owner_key,stamp);
    INSERT INTO product_item_tech_line(id,item_id,group_code,sort_order,name,scheme_name,style_size,pieces,
        box_length,box_width,box_height,box_weight,net_weight,create_by,create_time)
    VALUES (b+66,item_key,'box',1,'中号箱','秋日夹克单码装','M',12,60,40,30,0.8,7.2,owner_key,stamp);

    COMMIT;
    SELECT '已生成销售、送货、前检、报价和样品草稿，以及四组未审技术资料' AS result;
END$$
DELIMITER ;
CALL di_plus_cross_qa.demo_flow_1228(DATABASE());
DROP PROCEDURE di_plus_cross_qa.demo_flow_1228;
