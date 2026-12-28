-- V20261228.16 后的本机演示。先核对地址和库名、停写、备份，按 demo.md 在同一副本办理。
-- 仅新增 DEMO 草稿及收货、检验的零变动创建事件。审核、过账、转销售、冲销、月结由业务入口完成。
DELIMITER $$
CREATE PROCEDURE di_plus_coop_qa.demo_business_1228(IN chosen_db VARCHAR(64))
BEGIN
    DECLARE base_id BIGINT DEFAULT 860728000006000;
    DECLARE buyer BIGINT DEFAULT 860723000000031;
    DECLARE designer BIGINT DEFAULT 860723000000030;
    DECLARE buy_dept BIGINT DEFAULT 860723000000012;
    DECLARE dev_dept BIGINT DEFAULT 860723000000011;
    DECLARE customer BIGINT DEFAULT 860724000003101;
    DECLARE supplier BIGINT DEFAULT 860723000000613;
    DECLARE factory BIGINT DEFAULT 860723000000611;
    DECLARE currency_key BIGINT DEFAULT 860723000001001;
    DECLARE store BIGINT DEFAULT 860724000003401;
    DECLARE finished_store BIGINT DEFAULT 860724000003405;
    DECLARE inspector BIGINT;
    DECLARE origin_lot BIGINT;
    DECLARE sold_line BIGINT;
    DECLARE fin_count, supply_count, stock_count INT;
    DECLARE stamp DATETIME DEFAULT CURRENT_TIMESTAMP;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    IF chosen_db IS NULL OR CAST(chosen_db AS BINARY)<>CAST('di_plus_coop_qa' AS BINARY)
       OR SUBSTRING_INDEX(USER(),'@',-1) NOT IN ('localhost','127.0.0.1','::1') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='仅限本机 di_plus_coop_qa 隔离副本';
    END IF;

    START TRANSACTION;
    IF NOT EXISTS (SELECT 1 FROM config WHERE config_key='demo.execution.1224' AND deleted=0)
       OR (SELECT COUNT(*) FROM `user` WHERE deleted=0 AND disabled_flag=1 AND administrator_flag=0
           AND (id,username,department_id) IN ((buyer,'demo.archive.2',buy_dept),(designer,'demo.archive.1',dev_dept)))<>2
       OR NOT EXISTS (SELECT 1 FROM partner_archive a JOIN partner_supplier s ON s.id=a.id AND s.deleted=0
           WHERE a.id=supplier AND a.code='DEMO-PS-01' AND a.status=1 AND a.deleted=0)
       OR NOT EXISTS (SELECT 1 FROM partner_archive a JOIN partner_factory f ON f.id=a.id AND f.deleted=0
           WHERE a.id=factory AND a.code='DEMO-PF-01' AND a.status=1 AND a.deleted=0)
       OR NOT EXISTS (SELECT 1 FROM customer_archive WHERE id=customer AND code='DEMO-CU-02'
           AND status=1 AND deleted=0 AND warehouse_id=finished_store)
       OR (SELECT COUNT(*) FROM basic_warehouse WHERE deleted=0 AND enabled=1 AND (id,code,type) IN
           ((store,'DEMO-WMS-WH-01',9),(finished_store,'DEMO-WMS-WH-02',1)))<>2 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请核对演示账号、往来档案、备料仓和成品仓';
    END IF;

    -- 已经办理的整组只核对身份和完整性，不重置状态或覆盖修改。
    SELECT COUNT(*) INTO fin_count FROM finance_document WHERE number LIKE 'DEMO-BIZ-%';
    SELECT COUNT(*) INTO supply_count FROM supply_record WHERE number LIKE 'DEMO-BIZ-%';
    SELECT COUNT(*) INTO stock_count FROM stock_document WHERE number LIKE 'DEMO-BIZ-%';
    IF fin_count NOT IN (0,6) OR supply_count NOT IN (0,2,4) OR stock_count NOT IN (0,2,3)
       OR (fin_count=0)<>(supply_count=0)
       OR EXISTS (SELECT 1 FROM finance_document d WHERE d.number LIKE 'DEMO-BIZ-%' AND
           (d.deleted<>0 OR d.create_by<>buyer OR d.id NOT BETWEEN base_id+1 AND base_id+6
            OR d.number<>CONCAT('DEMO-BIZ-',ELT(d.id-base_id,'AP','PA','PE','AR','ADV','RAJ'))
            OR d.kind<>ELT(d.id-base_id,'payableopening','payableadjust','payableexpense','receivableopening','advance','receivableadjust')
            OR NOT EXISTS (SELECT 1 FROM finance_line l WHERE l.document_id=d.id AND l.deleted=0)))
       OR EXISTS (SELECT 1 FROM supply_record r WHERE r.number LIKE 'DEMO-BIZ-%' AND
           (r.deleted<>0 OR r.create_by<>buyer OR r.id NOT BETWEEN base_id+21 AND base_id+20+supply_count
            OR r.number<>CONCAT('DEMO-BIZ-',ELT(r.id-base_id-20,'RF','RA','QF','QA'))
            OR r.kind<>ELT(r.id-base_id-20,'Receipt','Receipt','FabricQuality','AccessoryQuality')
            OR NOT EXISTS (SELECT 1 FROM supply_event e WHERE e.record_id=r.id AND e.record_version=0 AND e.action_name='add')))
       OR EXISTS (SELECT 1 FROM stock_document d WHERE d.number LIKE 'DEMO-BIZ-%' AND
           (d.deleted<>0 OR d.create_by<>designer OR d.id NOT BETWEEN base_id+41 AND base_id+40+stock_count
            OR d.number<>CONCAT('DEMO-BIZ-',ELT(d.id-base_id-40,'REJECT','ALLOC','RETURN'))
            OR d.kind<>ELT(d.id-base_id-40,'factoryreject','allocate','salereturn')
            OR NOT EXISTS (SELECT 1 FROM stock_line l WHERE l.document_id=d.id AND l.deleted=0))) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='DEMO-BIZ 样本不完整或同号冲突，请核对副本';
    END IF;
    -- 成品批次、收货和检验共用事件表，保留所有待写行的身份，冲突整批中止。
    IF EXISTS (SELECT 1 FROM cooperation_line WHERE id BETWEEN base_id+21 AND base_id+53)
       OR EXISTS (SELECT 1 FROM supply_record WHERE id BETWEEN base_id+21+supply_count AND base_id+53)
       OR EXISTS (SELECT 1 FROM stock_line WHERE id BETWEEN base_id+21 AND base_id+50
                  OR id BETWEEN base_id+51+stock_count AND base_id+53)
       OR EXISTS (SELECT 1 FROM supply_event WHERE id BETWEEN base_id+31+supply_count AND base_id+34
                  OR record_id BETWEEN base_id+21+supply_count AND base_id+24
                  OR record_id BETWEEN base_id+51+stock_count AND base_id+53
                  OR lot_id BETWEEN base_id+21 AND base_id+53) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='收货、检验、成品行号或事件号冲突';
    END IF;

    IF fin_count=0 THEN
        IF NOT EXISTS (SELECT 1 FROM basic_currency WHERE id=currency_key AND code='DEMO-CNY' AND deleted=0
            AND exchange_rate=1 AND (begin_date IS NULL OR begin_date<=DATE(stamp)) AND (end_date IS NULL OR end_date>=DATE(stamp)))
           OR NOT EXISTS (SELECT 1 FROM basic_bank_account WHERE id=860724000002010 AND bank_account='DEMO-ACCOUNT-01'
               AND deleted=0 AND disabled_flag=0)
           OR (SELECT COUNT(*) FROM supply_record WHERE kind='Subject' AND status='APPROVED' AND deleted=0
               AND (id,number) IN ((860724000003404,'DEMO-WMS-GL-01'),(860724000003406,'DEMO-WMS-GL-02')))<>2
           OR EXISTS (SELECT 1 FROM finance_document WHERE currency_code='DEMO-CNY' AND deleted=0 AND status<>'VOID'
               AND (partner_type,partner_id) IN (('CUSTOMER',customer),('SUPPLIER',supplier)))
           OR EXISTS (SELECT 1 FROM finance_line WHERE document_id BETWEEN base_id+1 AND base_id+6)
           OR EXISTS (SELECT 1 FROM finance_entry WHERE document_id BETWEEN base_id+1 AND base_id+6) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='演示财务档案不符或已有往来记录';
        END IF;
        INSERT INTO finance_document(id,number,kind,status,department_id,biz_date,partner_type,partner_id,currency_id,
            currency_code,exchange_rate,account_id,receipt_no,remark,total_amount,base_amount,create_by,create_time)
        SELECT base_id+n,CONCAT('DEMO-BIZ-',suffix),k,'DRAFT',buy_dept,DATE(stamp),
            IF(n<=3,'SUPPLIER','CUSTOMER'),IF(n<=3,supplier,customer),currency_key,'DEMO-CNY',1,
            IF(n=5,860724000002010,NULL),IF(n=5,'DEMO-BIZ-ADV-01',NULL),note,amt,amt,buyer,stamp
        FROM (VALUES ROW(1,'AP','payableopening',1200,'晴川纺织上期未付货款'),
                     ROW(2,'PA','payableadjust',-60,'对账确认上期折让'),
                     ROW(3,'PE','payableexpense',35,'补计加急送样运费'),
                     ROW(4,'AR','receivableopening',2000,'秋岚服饰上期未收货款'),
                     ROW(5,'ADV','advance',500,'秋岚服饰预付订金'),
                     ROW(6,'RAJ','receivableadjust',80,'补计客户承担的运费')) AS v(n,suffix,k,amt,note);
        INSERT INTO finance_line(id,document_id,seq,subject_id,amount,reason,create_by,create_time)
        SELECT id+10,id,1,IF(partner_type='SUPPLIER',860724000003404,860724000003406),total_amount,remark,buyer,stamp
        FROM finance_document WHERE id BETWEEN base_id+1 AND base_id+6;
        IF ROW_COUNT()<>6 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='财务样本明细不完整'; END IF;

        -- 既有首批收货已全数送检。使用采购剩余额度，保留原有在途抵扣及第二批纽扣草稿。
        INSERT INTO supply_record(id,number,kind,status,department_id,biz_date,warehouse_id,purchase_order_id,purchase_id,
            material_id,spec,color,unit,unit_cost,party_id,currency_id,batch,quantity,remark,create_by,create_time)
        SELECT base_id+20+v.n,v.bill,'Receipt','DRAFT',buy_dept,DATE(stamp),store,h.id,l.id,l.item_id,l.spec,
            l.color_code,l.unit_name,l.price,h.party_id,h.currency_id,v.lot,v.qty,'DEMO-BIZ-分批送检',buyer,stamp
        FROM (VALUES ROW(1,'DEMO-BIZ-RF','DEMO-FC-WMS','FABRIC_PURCHASE',860723000000220,'DEMO-BIZ-M',10),
                     ROW(2,'DEMO-BIZ-RA','DEMO-AC-WMS','ACCESSORY_PURCHASE',860723000000222,'DEMO-BIZ-K',50))
             AS v(n,bill,order_number,order_kind,material,lot,qty)
        JOIN trade_order h ON h.id=860724000003300+v.n AND h.order_no=v.order_number COLLATE utf8mb4_0900_as_cs
            AND h.kind=v.order_kind COLLATE utf8mb4_0900_as_cs
            AND h.status='APPROVED' AND h.deleted=0 AND h.party_id=supplier AND h.currency_id=currency_key
        JOIN trade_order_line l ON l.id=860724000003310+v.n AND l.order_id=h.id AND l.item_id=v.material AND l.deleted=0
        JOIN material_item m ON m.id=l.item_id AND m.accessory_flag=v.n-1 AND m.disabled_flag=0 AND m.deleted=0
        WHERE l.quantity>=v.qty+(SELECT COALESCE(SUM(r.quantity),0) FROM supply_record r
             WHERE r.purchase_id=l.id AND r.deleted=0 AND r.kind IN ('Receipt','Transit') AND r.status IN ('DRAFT','APPROVED','POSTED'))
          AND NOT EXISTS (SELECT 1 FROM supply_record r WHERE r.batch=v.lot COLLATE utf8mb4_0900_as_cs AND r.deleted=0);
        IF ROW_COUNT()<>2 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='采购行、收货余额或批次不符'; END IF;
    END IF;

    -- 收货都已审核才建检验草稿。检验员须为隔离库中启用、有姓名的业务人员，不改其授权。
    IF supply_count=2 AND (SELECT COUNT(*) FROM supply_record WHERE id IN (base_id+21,base_id+22) AND status='APPROVED')=2 THEN
        SELECT MIN(id) INTO inspector FROM `user` WHERE disabled_flag=0 AND deleted=0 AND real_name<>'' AND user_uid NOT LIKE 'open:%';
        IF inspector IS NULL THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请核对隔离库中可选的检验员'; END IF;
        INSERT INTO supply_record(id,number,kind,status,department_id,biz_date,source_id,warehouse_id,bin_id,
            purchase_order_id,purchase_id,material_id,spec,color,unit,unit_cost,party_id,currency_id,batch,quantity,
            inspector_id,inspection_type,sample_quantity,rejected,defect,inspection_items,remark,create_by,create_time)
        SELECT r.id+2,IF(m.accessory_flag,'DEMO-BIZ-QA','DEMO-BIZ-QF'),IF(m.accessory_flag,'AccessoryQuality','FabricQuality'),
            'DRAFT',buy_dept,DATE(stamp),r.id,r.warehouse_id,r.bin_id,r.purchase_order_id,r.purchase_id,r.material_id,
            r.spec,r.color,r.unit,r.unit_cost,r.party_id,r.currency_id,r.batch,r.quantity,inspector,
            IF(m.accessory_flag,'SAMPLE','FULL'),IF(m.accessory_flag,10,NULL),IF(m.accessory_flag,1,0.5),
            IF(m.accessory_flag,'扣眼毛刺','布边破损'),IF(m.accessory_flag,'抽查 10 粒，1 粒有毛刺','逐米检查，布尾 0.5 米破损'),
            'DEMO-BIZ-到货检验',buyer,stamp
        FROM supply_record r
        JOIN trade_order h ON h.id=r.purchase_order_id AND h.deleted=0 AND h.status IN ('APPROVED','FINANCED')
        JOIN trade_order_line l ON l.id=r.purchase_id AND l.order_id=h.id AND l.item_id=r.material_id AND l.deleted=0
        JOIN material_item m ON m.id=r.material_id AND m.deleted=0 AND m.disabled_flag=0
        WHERE r.warehouse_id=store AND r.party_id=supplier AND r.currency_id=currency_key
          AND (r.id,r.purchase_id,m.id,m.accessory_flag,r.batch,r.quantity,h.kind) IN
            ((base_id+21,860724000003311,860723000000220,0,'DEMO-BIZ-M',10,'FABRIC_PURCHASE'),
             (base_id+22,860724000003312,860723000000222,1,'DEMO-BIZ-K',50,'ACCESSORY_PURCHASE'))
          AND NOT EXISTS (SELECT 1 FROM supply_record q WHERE q.source_id=r.id AND q.deleted=0 AND q.status<>'VOID');
        IF ROW_COUNT()<>2 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='收货来源已修改或已送检'; END IF;
    END IF;
    -- 对应 SupplyService 的 add 事件，初始版本 0，无库存差额。只取本次新增的记录。
    INSERT INTO supply_event(id,record_id,record_version,action_name,delta,operator_id,event_time)
    SELECT id+10,id,0,'add',0,buyer,stamp FROM supply_record WHERE id BETWEEN base_id+21+supply_count AND base_id+24;

    -- 外协入库行就是成品批次。仅允许原演示入库 6 件，可兼容外协脚本已预占的 1 件退货。
    IF stock_count=0 AND EXISTS (SELECT 1 FROM cooperation_document WHERE number='DEMO-COOP-PROCESSIN'
        AND status='POSTED' AND deleted=0) THEN
        SELECT l.id INTO origin_lot FROM cooperation_document d
        JOIN cooperation_document p ON p.id=d.source_id AND p.number='DEMO-COOP-PROCESS' AND p.kind='process'
            AND p.status='APPROVED' AND p.factory_id=factory AND p.deleted=0
        JOIN cooperation_line l ON l.document_id=d.id AND l.deleted=0 AND l.line_type='OUTPUT'
        JOIN cooperation_line orig ON orig.id=l.source_line_id AND orig.document_id=p.id AND orig.deleted=0
            AND orig.style_id=l.style_id AND orig.po=l.po AND orig.color=l.color AND orig.biz_size=l.biz_size
        JOIN product_item i ON i.id=l.style_id AND i.code='DEMO-KH-04' AND i.disabled_flag=0 AND i.deleted=0
        WHERE d.number='DEMO-COOP-PROCESSIN' AND d.kind='processin' AND d.status='POSTED' AND d.deleted=0
          AND d.warehouse_id=finished_store AND d.create_by=designer AND d.total_quantity=6 AND l.quantity=6
          AND l.style_id=860723000000303 AND l.po='淘宝' AND l.color='焦糖' AND l.biz_size='M'
          AND (l.bin_id IS NULL OR EXISTS (SELECT 1 FROM basic_location b WHERE b.id=l.bin_id
              AND b.warehouse_id=d.warehouse_id AND b.enabled=1 AND b.deleted=0))
          AND (SELECT SUM(e.delta) FROM supply_event e WHERE e.lot_id=l.id AND e.record_id=l.id
               AND e.action_name IN ('coop-post','coop-reverse'))=6;
        IF origin_lot IS NULL OR (SELECT SUM(delta) FROM supply_event WHERE lot_id=origin_lot)<>6
           OR EXISTS (SELECT 1 FROM stock_line WHERE lot_id=origin_lot AND deleted=0)
           OR EXISTS (SELECT 1 FROM supply_record WHERE id=origin_lot OR source_id=origin_lot)
           OR (SELECT COALESCE(SUM(l.quantity),0) FROM cooperation_line l
               JOIN cooperation_document d ON d.id=l.document_id AND d.deleted=0 AND d.status IN ('DRAFT','APPROVED')
               WHERE l.deleted=0 AND ((l.source_line_id=origin_lot AND d.kind IN ('processreturn','buyreturn'))
                   OR l.stock_id=origin_lot))>1 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='外协入库来源、余额或下游预占不符';
        END IF;
        INSERT INTO stock_document(id,number,kind,status,department_id,biz_date,warehouse_id,factory_id,customer_id,
                                   reason,total_quantity,version,create_by,create_time)
        VALUES (base_id+41,'DEMO-BIZ-REJECT','factoryreject','DRAFT',dev_dept,DATE(stamp),finished_store,
                factory,NULL,'袖口脱线退回原厂',1,0,designer,stamp),
               (base_id+42,'DEMO-BIZ-ALLOC','allocate','DRAFT',dev_dept,DATE(stamp),finished_store,
                NULL,customer,'秋岚门店首批配货',2,0,designer,stamp);
        INSERT INTO stock_line(id,document_id,biz_seq,lot_id,style_id,bin_id,po,color,biz_size,unit,quantity,version,create_by,create_time)
        SELECT d.id+10,d.id,1,l.id,l.style_id,l.bin_id,l.po,l.color,l.biz_size,'件',d.total_quantity,0,designer,stamp
        FROM cooperation_line l CROSS JOIN stock_document d WHERE l.id=origin_lot AND d.id IN (base_id+41,base_id+42);
        IF ROW_COUNT()<>2 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='退厂、配货明细不完整'; END IF;
    END IF;

    -- 仅取同一客户、同仓、同批且确实承接了本次配货的已过账销售行，不按最后一张销售单猜测。
    IF stock_count=2 THEN
        SELECT s.id INTO sold_line FROM stock_line s
        JOIN stock_document d ON d.id=s.document_id AND d.kind='sale' AND d.deleted=0 AND d.status='POSTED'
        JOIN stock_line a ON a.id=s.source_line_id AND a.deleted=0 AND a.quantity=2 AND a.lot_id=s.lot_id
        JOIN stock_document h ON h.id=a.document_id AND h.status='POSTED' AND h.id=base_id+42
            AND h.customer_id=d.customer_id AND h.warehouse_id=d.warehouse_id
        WHERE s.deleted=0 AND d.customer_id=customer AND d.warehouse_id=finished_store AND s.quantity=2
          AND s.style_id=a.style_id AND s.po=a.po AND s.color=a.color AND s.biz_size=a.biz_size
          AND s.bin_id<=>a.bin_id AND s.unit='件' AND s.price>0 AND s.amount=s.price*s.quantity
          AND (SELECT SUM(e.delta) FROM supply_event e WHERE e.record_id=s.id AND e.lot_id=s.lot_id
               AND e.action_name IN ('stock-out','stock-revout'))=-s.quantity;
        IF sold_line IS NOT NULL THEN
            IF EXISTS (SELECT 1 FROM stock_line l JOIN stock_document d ON d.id=l.document_id AND d.deleted=0
                       WHERE l.source_line_id=sold_line AND l.deleted=0 AND d.status<>'VOID') THEN
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='原销售行已有下游，请核对客户退货单';
            END IF;
            INSERT INTO stock_document(id,number,kind,status,department_id,biz_date,warehouse_id,customer_id,
                                       reason,total_quantity,total_amount,version,create_by,create_time)
            SELECT base_id+43,'DEMO-BIZ-RETURN','salereturn','DRAFT',dev_dept,DATE(stamp),finished_store,customer,
                   '门店退回一件未拆封样衣',1,price,0,designer,stamp FROM stock_line WHERE id=sold_line;
            INSERT INTO stock_line(id,document_id,biz_seq,source_line_id,lot_id,style_id,bin_id,po,color,biz_size,unit,
                                   quantity,price,amount,version,create_by,create_time)
            SELECT base_id+53,base_id+43,1,id,lot_id,style_id,bin_id,po,color,biz_size,unit,1,price,price,0,designer,stamp
            FROM stock_line WHERE id=sold_line;
            IF ROW_COUNT()<>1 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='客户退货明细不完整'; END IF;
        END IF;
    END IF;
    COMMIT;
END$$
DELIMITER ;
CALL di_plus_coop_qa.demo_business_1228(DATABASE());
DROP PROCEDURE di_plus_coop_qa.demo_business_1228;

-- 结果依次为财务 6、收货 2、检验 2、退厂及配货 2、退货 1。未满足上游条件时保留已完成阶段。
SELECT kind,number,status FROM finance_document WHERE number LIKE 'DEMO-BIZ-%'
UNION ALL SELECT kind COLLATE utf8mb4_0900_as_cs,number COLLATE utf8mb4_0900_as_cs,status COLLATE utf8mb4_0900_as_cs
    FROM supply_record WHERE number LIKE 'DEMO-BIZ-%'
UNION ALL SELECT kind,number,status FROM stock_document WHERE number LIKE 'DEMO-BIZ-%'
ORDER BY number;
