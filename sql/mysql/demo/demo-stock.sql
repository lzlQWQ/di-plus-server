-- 隔离演示，禁止在共享开发库执行。需要 MySQL 8、库存增量、完整 demo.sql、停写和可恢复副本。
-- 首轮只有两张其他入库草稿。经页面审核并过账这两张后重跑，再补七类草稿。
-- 不执行审核和过账，不修改已有数据、流水、库存、角色或授权。使用支持 DELIMITER 的客户端，遇错即停。
DELIMITER $$
CREATE PROCEDURE di_plus_coop_qa.demo_stock_1228(IN chosen_db VARCHAR(64))
demo: BEGIN
    DECLARE doc_base BIGINT DEFAULT 860728000004000;
    DECLARE line_base BIGINT DEFAULT 860728000004100;
    DECLARE buyer BIGINT DEFAULT 860723000000031;
    DECLARE designer BIGINT DEFAULT 860723000000030;
    DECLARE buy_dept BIGINT DEFAULT 860723000000012;
    DECLARE dev_dept BIGINT DEFAULT 860723000000011;
    DECLARE cloth BIGINT DEFAULT 860723000000220;
    DECLARE style BIGINT DEFAULT 860723000000303;
    DECLARE cust BIGINT DEFAULT 860724000003101;
    DECLARE store BIGINT DEFAULT 860724000003401;
    DECLARE rack BIGINT DEFAULT 860724000003402;
    DECLARE finished_store BIGINT DEFAULT 860724000003405;
    DECLARE stamp DATETIME DEFAULT CURRENT_TIMESTAMP;
    DECLARE seeded INT;
    DECLARE count_mark BIGINT;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;

    IF chosen_db IS NULL OR CAST(chosen_db AS BINARY)<>CAST('di_plus_coop_qa' AS BINARY)
       OR SUBSTRING_INDEX(USER(),'@',-1) NOT IN ('localhost','127.0.0.1','::1') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='库存演示仅限本机 di_plus_coop_qa 隔离副本';
    END IF;
    START TRANSACTION;
    SELECT COUNT(*) INTO seeded FROM stock_document WHERE number LIKE 'DEMO-STOCK-%';
    IF seeded NOT IN (0,2,9) OR EXISTS (
        SELECT 1 FROM stock_document WHERE number LIKE 'DEMO-STOCK-%'
        AND (deleted<>0 OR id NOT BETWEEN doc_base+1 AND doc_base+seeded
            OR number<>CONCAT('DEMO-STOCK-',ELT(id-doc_base,'FABRIC','STYLE','TRANSFER','COUNT',
                'ADJUST','OTHEROUT','SALE','ROLL','SAFETY'))
            OR kind<>ELT(id-doc_base,'otherin','otherin','transfer','count','adjust','otherout','sale','roll','safety')
            OR create_by<>IF(id-doc_base IN (2,3,7,9),designer,buyer))) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='库存样本单号冲突或不完整，请核对隔离副本';
    END IF;
    IF seeded=9 THEN
        COMMIT;
        SELECT '9 张演示单已存在，保留后续操作' AS result;
        LEAVE demo;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM config WHERE config_key='demo.execution.1224')
       OR (SELECT COUNT(*) FROM `user` WHERE disabled_flag=1 AND administrator_flag=0 AND deleted=0
           AND (id,username,department_id) IN ((buyer,'demo.archive.2',buy_dept),(designer,'demo.archive.1',dev_dept)))<>2
       OR NOT EXISTS (SELECT 1 FROM customer_archive WHERE id=cust AND code='DEMO-CU-02' AND deleted=0 AND status=1)
       OR NOT EXISTS (SELECT 1 FROM product_item WHERE id=style AND code='DEMO-KH-04' AND disabled_flag=0 AND deleted=0)
       OR NOT EXISTS (SELECT 1 FROM product_item_color WHERE item_id=style AND name='焦糖' AND deleted=0)
       OR NOT EXISTS (SELECT 1 FROM product_item_size WHERE item_id=style AND name='M' AND deleted=0)
       OR NOT EXISTS (SELECT 1 FROM material_item m JOIN dict_data u ON u.id=m.purchase_unit_id AND u.deleted=0
           WHERE m.id=cloth AND m.code='DEMO-ML-01' AND m.accessory_flag=0 AND m.disabled_flag=0 AND m.deleted=0 AND u.data_label='米')
       OR (SELECT COUNT(*) FROM basic_warehouse WHERE enabled=1 AND deleted=0
           AND (id,code) IN ((store,'DEMO-WMS-WH-01'),(finished_store,'DEMO-WMS-WH-02')))<>2
       OR NOT EXISTS (SELECT 1 FROM basic_location WHERE id=rack AND warehouse_id=store AND code='DEMO-WMS-BN-01' AND deleted=0 AND enabled=1) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请先核实 demo.sql 演示人员、客户、款色款码、面料、仓库及货位';
    END IF;
    -- 批次主键贯穿库存、供货、外协和流水。所有待插入的行号必须空闲。
    IF EXISTS (SELECT 1 FROM stock_document WHERE id BETWEEN doc_base+seeded+1 AND doc_base+9)
       OR EXISTS (SELECT 1 FROM stock_line WHERE id BETWEEN line_base+IF(seeded=0,1,4) AND line_base+11
           OR barcode IN ('DEMO-STOCK-R01','DEMO-STOCK-R02'))
       OR EXISTS (SELECT 1 FROM cooperation_line WHERE id BETWEEN line_base+1 AND line_base+11)
       OR EXISTS (SELECT 1 FROM supply_record WHERE id BETWEEN line_base+IF(seeded=0,1,3) AND line_base+11)
       OR EXISTS (SELECT 1 FROM supply_event WHERE record_id BETWEEN line_base+IF(seeded=0,1,4) AND line_base+11
           OR lot_id BETWEEN line_base+IF(seeded=0,1,4) AND line_base+11) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='库存样本号段或卷号已占用，请核对隔离副本';
    END IF;

    IF seeded=0 THEN
        INSERT INTO stock_document(id,number,kind,status,department_id,biz_date,warehouse_id,reason,
            total_quantity,total_amount,create_by,create_time)
        VALUES (doc_base+1,'DEMO-STOCK-FABRIC','otherin','DRAFT',buy_dept,DATE(stamp),store,'样布分批入仓',38,836,buyer,stamp),
               (doc_base+2,'DEMO-STOCK-STYLE','otherin','DRAFT',dev_dept,DATE(stamp),finished_store,'样衣回仓',10,1250,designer,stamp);
        INSERT INTO stock_line(id,document_id,biz_seq,material_id,style_id,bin_id,po,color,biz_size,spec,batch,unit,
            quantity,price,amount,create_by,create_time)
        VALUES (line_base+1,doc_base+1,1,cloth,NULL,rack,NULL,'藏青',NULL,'150cm','DEMO-STOCK-F01','米',30,22,660,buyer,stamp),
               (line_base+2,doc_base+1,2,cloth,NULL,rack,NULL,'藏青',NULL,'150cm','DEMO-STOCK-F02','米',8,22,176,buyer,stamp),
               (line_base+3,doc_base+2,1,NULL,style,NULL,'官方','焦糖','M',NULL,'DEMO-STOCK-S01','件',10,125,1250,designer,stamp);
    ELSE
        IF EXISTS (SELECT 1 FROM stock_document WHERE id IN (doc_base+1,doc_base+2) AND status<>'POSTED') THEN
            COMMIT;
            SELECT '请通过业务页面审核并过账两张演示入库单，再运行此脚本' AS result;
            LEAVE demo;
        END IF;
        -- 不在已有下游、领用、预留、冲销或已变更的批次上创建预占。两张入库必须保持原样。
        IF (SELECT COUNT(*) FROM stock_line WHERE document_id IN (doc_base+1,doc_base+2) AND deleted=0)<>3
           OR (SELECT COUNT(*) FROM stock_line l JOIN stock_document d ON d.id=l.document_id
               WHERE l.deleted=0 AND (l.id,l.document_id,d.warehouse_id,l.batch,l.quantity,l.unit) IN
                 ((line_base+1,doc_base+1,store,'DEMO-STOCK-F01',30,'米'),
                  (line_base+2,doc_base+1,store,'DEMO-STOCK-F02',8,'米'),
                  (line_base+3,doc_base+2,finished_store,'DEMO-STOCK-S01',10,'件'))
               AND ((l.material_id=cloth AND l.style_id IS NULL AND l.bin_id=rack AND l.color='藏青' AND l.spec='150cm' AND l.unit='米')
                 OR (l.style_id=style AND l.material_id IS NULL AND l.color='焦糖' AND l.biz_size='M' AND l.po='官方' AND l.unit='件'))
               AND (SELECT COUNT(*) FROM supply_event e WHERE e.lot_id=l.id AND e.delta<>0)=1
               AND EXISTS (SELECT 1 FROM supply_event e WHERE e.lot_id=l.id AND e.record_id=l.id
                   AND e.delta=l.quantity AND e.action_name='stock-in'))<>3
           OR (SELECT COUNT(*) FROM supply_record WHERE id IN (line_base+1,line_base+2) AND id=lot_id AND id=source_id
               AND kind='StockLot' AND warehouse_id=store AND material_id=cloth AND deleted=0 AND status='POSTED')<>2
           OR EXISTS (SELECT 1 FROM stock_line WHERE lot_id BETWEEN line_base+1 AND line_base+3)
           OR EXISTS (SELECT 1 FROM supply_record WHERE source_id IN (line_base+1,line_base+2) AND id<>source_id)
           OR EXISTS (SELECT 1 FROM cooperation_line WHERE stock_id IN (line_base+1,line_base+2))
           OR EXISTS (SELECT 1 FROM stock_document d JOIN stock_line l ON l.document_id=d.id AND l.deleted=0
               WHERE d.kind='safety' AND d.deleted=0 AND d.status<>'VOID' AND d.warehouse_id=store AND l.style_id=style) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='来源入库单或流水已变化、存在下游占用或安全库存冲突，停止补单';
        END IF;
        -- 与 StockLotDao 保持一致，按非零流水条数识别盘点期间的变动。
        SELECT COUNT(*) INTO count_mark FROM supply_event WHERE lot_id=line_base+2 AND delta<>0;
        INSERT INTO stock_document(id,number,kind,status,department_id,biz_date,warehouse_id,target_warehouse_id,
            customer_id,reason,total_quantity,total_amount,create_by,create_time)
        VALUES (doc_base+3,'DEMO-STOCK-TRANSFER','transfer','DRAFT',dev_dept,DATE(stamp),finished_store,store,NULL,'备料仓留样',2,NULL,designer,stamp),
               (doc_base+4,'DEMO-STOCK-COUNT','count','DRAFT',buy_dept,DATE(stamp),store,NULL,NULL,'复测短少半米',7.5,NULL,buyer,stamp),
               (doc_base+5,'DEMO-STOCK-ADJUST','adjust','DRAFT',buy_dept,DATE(stamp),store,NULL,NULL,'余料复尺补登',2,NULL,buyer,stamp),
               (doc_base+6,'DEMO-STOCK-OTHEROUT','otherout','DRAFT',buy_dept,DATE(stamp),store,NULL,NULL,'面料寄样',1.5,33,buyer,stamp),
               (doc_base+7,'DEMO-STOCK-SALE','sale','DRAFT',dev_dept,DATE(stamp),finished_store,NULL,cust,'秋岚服饰样衣出库',3,600,designer,stamp),
               (doc_base+8,'DEMO-STOCK-ROLL','roll','DRAFT',buy_dept,DATE(stamp),store,NULL,NULL,'整批拆两卷',10,NULL,buyer,stamp),
               (doc_base+9,'DEMO-STOCK-SAFETY','safety','DRAFT',dev_dept,DATE(stamp),store,NULL,NULL,'检查备料仓留样下限',3,NULL,designer,stamp);
        INSERT INTO stock_line(id,document_id,biz_seq,lot_id,material_id,style_id,bin_id,target_bin_id,po,color,biz_size,spec,
            batch,barcode,unit,quantity,price,amount,book_quantity,difference,upper_quantity,event_mark,create_by,create_time)
        SELECT line_base+t.n,doc_base+t.doc_no,t.seq,l.id,l.material_id,l.style_id,l.bin_id,IF(t.n=4,rack,NULL),
            l.po,l.color,l.biz_size,l.spec,t.new_batch,IF(t.doc_no=8,t.new_batch,NULL),l.unit,t.qty,t.price,t.qty*t.price,
            IF(t.n=5,l.quantity,NULL),IF(t.n=5,t.qty-l.quantity,NULL),NULL,IF(t.n=5,count_mark,NULL),d.create_by,stamp
        FROM (
            SELECT 4 n,3 doc_no,1 seq,3 src,2 qty,NULL price,'DEMO-STOCK-T01' new_batch
            UNION ALL SELECT 5,4,1,2,7.5,NULL,NULL
            UNION ALL SELECT 6,5,1,1,2,NULL,NULL
            UNION ALL SELECT 7,6,1,1,1.5,22,NULL
            UNION ALL SELECT 8,7,1,3,3,200,NULL
            UNION ALL SELECT 9,8,1,1,4,NULL,'DEMO-STOCK-R01'
            UNION ALL SELECT 10,8,2,1,6,NULL,'DEMO-STOCK-R02'
        ) t JOIN stock_line l ON l.id=line_base+t.src JOIN stock_document d ON d.id=doc_base+t.doc_no;
        IF ROW_COUNT()<>7 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='库存演示下游行数不符，已回滚';
        END IF;
        INSERT INTO stock_line(id,document_id,biz_seq,style_id,unit,quantity,upper_quantity,create_by,create_time)
        VALUES (line_base+11,doc_base+9,1,style,'件',3,12,designer,stamp);
    END IF;
    COMMIT;
END$$
DELIMITER ;
CALL di_plus_coop_qa.demo_stock_1228(DATABASE());
DROP PROCEDURE di_plus_coop_qa.demo_stock_1228;

SELECT h.number,h.status,COUNT(*) AS line_count,h.total_quantity,h.total_amount
FROM stock_document h JOIN stock_line l ON l.document_id=h.id AND l.deleted=0
WHERE h.number LIKE 'DEMO-STOCK-%' AND h.deleted=0
GROUP BY h.id,h.number,h.status,h.total_quantity,h.total_amount ORDER BY h.id;
