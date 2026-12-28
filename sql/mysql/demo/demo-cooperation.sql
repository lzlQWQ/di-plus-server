-- 外协管理，限本机 di_plus_coop_qa 隔离副本。先执行外协增量和完整 demo.sql。
-- 关闭并发写入，使用支持 DELIMITER 的 MySQL 8.4 客户端，遇错停止。准备前保留可恢复副本。
-- 首次 11 单。通过业务页面分别审核、过账 DEMO-COOP-BUYIN 和 DEMO-COOP-PROCESSIN 后，
-- 再次运行补 3 张草稿。两阶段均不写库存、流水、应付、角色、授权或既有记录。
DELIMITER $$
CREATE PROCEDURE di_plus_coop_qa.demo_cooperation_1228(IN chosen_db VARCHAR(64))
demo: BEGIN
    DECLARE designer BIGINT DEFAULT 860723000000030;
    DECLARE buyer BIGINT DEFAULT 860723000000031;
    DECLARE dev_dept BIGINT DEFAULT 860723000000011;
    DECLARE buy_dept BIGINT DEFAULT 860723000000012;
    DECLARE factory BIGINT DEFAULT 860723000000611;
    DECLARE supplier BIGINT DEFAULT 860723000000613;
    DECLARE operation_id BIGINT DEFAULT 860724000003016;
    DECLARE style BIGINT DEFAULT 860723000000303;
    DECLARE cloth BIGINT DEFAULT 860723000000220;
    DECLARE button_id BIGINT DEFAULT 860723000000222;
    DECLARE store BIGINT DEFAULT 860724000003401;
    DECLARE finished_store BIGINT DEFAULT 860724000003405;
    DECLARE cloth_lot BIGINT DEFAULT 860724000003412;
    DECLARE button_lot BIGINT DEFAULT 860724000003422;
    DECLARE mo BIGINT DEFAULT 860724000003300;
    DECLARE mo_line BIGINT DEFAULT 860724000003310;
    DECLARE buy_receipt BIGINT;
    DECLARE process_receipt BIGINT;
    DECLARE seeded INT;
    DECLARE stamp DATETIME DEFAULT CURRENT_TIMESTAMP;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;

    IF chosen_db IS NULL OR CAST(chosen_db AS BINARY) <> CAST('di_plus_coop_qa' AS BINARY) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='外协样本仅允许在本机 di_plus_coop_qa 隔离副本执行';
    END IF;
    START TRANSACTION;
    SELECT COUNT(*) INTO seeded FROM cooperation_document WHERE number LIKE 'DEMO-COOP-%';
    IF seeded NOT IN (0,11,14) OR EXISTS (
        SELECT 1 FROM cooperation_document WHERE number LIKE 'DEMO-COOP-%'
        AND (deleted<>0 OR number<>CONCAT('DEMO-COOP-',UPPER(kind))
             OR kind NOT IN ('buy','buyin','buyreturn','process','processin','processreturn','settle',
                             'fabricpick','accessorypick','material','fabricissue','accessoryissue','fabricin','accessoryin')
             OR create_by<>IF(kind IN ('buy','buyin','buyreturn'),buyer,designer))) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='外协演示单号冲突或样本不完整，请恢复演示前的隔离副本';
    END IF;
    IF seeded=14 THEN
        COMMIT;
        SELECT '14 类外协样本已存在，保留原单及后续操作' AS result;
        LEAVE demo;
    END IF;

    SET @coop_doc=(SELECT COALESCE(MAX(id),0) FROM cooperation_document);
    SET @coop_line=(SELECT COALESCE(MAX(id),0) FROM cooperation_line);
    IF seeded=0 THEN
        IF NOT EXISTS (SELECT 1 FROM config WHERE config_key='demo.execution.1224')
           OR (SELECT COUNT(*) FROM `user` WHERE disabled_flag=1 AND administrator_flag=0 AND deleted=0
               AND (id,username,department_id) IN ((buyer,'demo.archive.2',buy_dept),(designer,'demo.archive.1',dev_dept)))<>2
           OR NOT EXISTS (SELECT 1 FROM partner_archive a JOIN partner_factory f ON f.id=a.id AND f.deleted=0
               WHERE a.id=factory AND a.code='DEMO-PF-01' AND a.status=1 AND a.deleted=0)
           OR NOT EXISTS (SELECT 1 FROM partner_archive a JOIN partner_supplier p ON p.id=a.id AND p.deleted=0
               WHERE a.id=supplier AND a.code='DEMO-PS-01' AND a.status=1 AND a.deleted=0)
           OR NOT EXISTS (SELECT 1 FROM process_outsource WHERE id=operation_id AND code='DEMO-OS-01' AND status=1 AND deleted=0)
           OR NOT EXISTS (SELECT 1 FROM product_item WHERE id=style AND code='DEMO-KH-04' AND disabled_flag=0 AND deleted=0)
           OR NOT EXISTS (SELECT 1 FROM product_item_color WHERE item_id=style AND name='焦糖' AND deleted=0)
           OR (SELECT COUNT(DISTINCT name) FROM product_item_size WHERE item_id=style AND name IN ('S','M') AND deleted=0)<>2
           OR (SELECT COUNT(*) FROM material_item WHERE disabled_flag=0 AND deleted=0
               AND (id,code,accessory_flag) IN ((cloth,'DEMO-ML-01',0),(button_id,'DEMO-FL-01',1)))<>2
           OR (SELECT COUNT(*) FROM basic_warehouse WHERE enabled=1 AND deleted=0
               AND (id,code) IN ((store,'DEMO-WMS-WH-01'),(finished_store,'DEMO-WMS-WH-02')))<>2 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='缺少原始演示人员、往来单位、工序、款色款码、物料或仓库，请核对 demo.sql';
        END IF;
        IF NOT EXISTS (SELECT 1 FROM trade_order h JOIN trade_order_line l ON l.order_id=h.id AND l.deleted=0
               WHERE h.id=mo AND h.order_no='DEMO-MO-WMS' AND h.kind='PRODUCTION_ORDER'
               AND h.status='APPROVED' AND h.deleted=0 AND l.id=mo_line AND l.item_id=style
               AND l.color='焦糖' AND l.size_name='M' AND l.po='淘宝' AND l.quantity=100)
           OR EXISTS (SELECT 1 FROM cooperation_document WHERE production_id=mo AND deleted=0 AND status<>'VOID') THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='生产样本 DEMO-MO-WMS 不符或已用于外协，请使用原始隔离副本';
        END IF;
        -- 原仓储样本尚余 50 米（另有预留）和 640 粒。非初始批次不补种，不调整可用数。
        IF (SELECT COUNT(*) FROM supply_record WHERE warehouse_id=store AND kind='Inbound' AND status='POSTED'
              AND deleted=0 AND id=lot_id AND (id,material_id,spec,batch) IN
              ((cloth_lot,cloth,'150cm','DEMO-M01'),(button_lot,button_id,'15mm','DEMO-K01')))<>2
           OR (SELECT COALESCE(SUM(delta),0) FROM supply_event WHERE lot_id=cloth_lot)<>50
           OR (SELECT COALESCE(SUM(delta),0) FROM supply_event WHERE lot_id=button_lot)<>640
           OR EXISTS (SELECT 1 FROM supply_record WHERE lot_id IN (cloth_lot,button_lot)
                      AND id NOT BETWEEN 860724000003410 AND 860724000003424 AND deleted=0)
           OR EXISTS (SELECT 1 FROM cooperation_line WHERE stock_id IN (cloth_lot,button_lot) AND deleted=0) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='演示批次 DEMO-M01、DEMO-K01 不处于初始状态，请核对仓储样本';
        END IF;

        SET @coop_buy=@coop_doc+1;
        SET @coop_buyin=@coop_buy+1;
        SET @coop_process=@coop_buyin+1;
        SET @coop_fabricpick=@coop_process+1;
        SET @coop_accessorypick=@coop_fabricpick+1;
        SET @coop_processin=@coop_accessorypick+1;
        SET @coop_material=@coop_processin+1;
        SET @coop_fabricissue=@coop_material+1;
        SET @coop_accessoryissue=@coop_fabricissue+1;
        SET @coop_fabricin=@coop_accessoryissue+1;
        SET @coop_accessoryin=@coop_fabricin+1;
        INSERT INTO cooperation_document(id,number,kind,status,department_id,biz_date,due_date,source_id,
            supplier_id,factory_id,process_id,production_id,warehouse_id,total_quantity,total_amount,
            remark,version,create_by,create_time,update_by,update_time)
        SELECT n,CONCAT('DEMO-COOP-',UPPER(k)),k,IF(parent IS NULL,'APPROVED','DRAFT'),
            IF(maker=buyer,buy_dept,dev_dept),DATE(stamp),IF(parent IS NULL,DATE(stamp)+INTERVAL 7 DAY,NULL),parent,
            IF(k='buy',supplier,NULL),IF(k IN ('process','material'),factory,NULL),
            IF(k='process',operation_id,NULL),IF(k='process',mo,NULL),wh,qty,amt,note,
            IF(parent IS NULL,2,1),maker,stamp,IF(parent IS NULL,maker,0),IF(parent IS NULL,stamp,NULL)
        FROM (VALUES
            ROW(@coop_buy,'buy',NULL,NULL,16,1920,buyer,'秋岚夹克外购，S 码 10 件、M 码 6 件'),
            ROW(@coop_buyin,'buyin',@coop_buy,finished_store,6,720,buyer,'首批 S 码入库，审核过账后可退货'),
            ROW(@coop_process,'process',NULL,NULL,10,52,designer,'淘宝 M 码夹克 10 件，工价每件 5.20 元'),
            ROW(@coop_fabricpick,'fabricpick',@coop_process,store,6.5,143,designer,'首批领用大身用布'),
            ROW(@coop_accessorypick,'accessorypick',@coop_process,store,30,9,designer,'首批领用门襟扣'),
            ROW(@coop_processin,'processin',@coop_process,finished_store,6,31.2,designer,'首批入库 6 件，过账后可退货、结算'),
            ROW(@coop_material,'material',NULL,NULL,60,29,designer,'预缩整理 10 米、分拣 50 粒，费用按产出计'),
            ROW(@coop_fabricissue,'fabricissue',@coop_material,store,5.25,115.5,designer,'预缩整理首批发料'),
            ROW(@coop_accessoryissue,'accessoryissue',@coop_material,store,26,7.8,designer,'分拣首批发料'),
            ROW(@coop_fabricin,'fabricin',@coop_material,store,5,12.5,designer,'预缩整理首批验收入库'),
            ROW(@coop_accessoryin,'accessoryin',@coop_material,store,25,2,designer,'分拣合格首批入库')
        ) AS docs(n,k,parent,wh,qty,amt,maker,note);

        SET @coop_s=@coop_line+1;
        SET @coop_m=@coop_s+1;
        SET @coop_received=@coop_m+1;
        SET @coop_style=@coop_received+1;
        SET @coop_cloth=@coop_style+1;
        SET @coop_button=@coop_cloth+1;
        SET @coop_pick_cloth=@coop_button+1;
        SET @coop_pick_button=@coop_pick_cloth+1;
        SET @coop_received_style=@coop_pick_button+1;
        SET @coop_done_cloth=@coop_received_style+1;
        SET @coop_done_button=@coop_done_cloth+1;
        SET @coop_raw_cloth=@coop_done_button+1;
        SET @coop_raw_button=@coop_raw_cloth+1;
        SET @coop_issue_cloth=@coop_raw_button+1;
        SET @coop_issue_button=@coop_issue_cloth+1;
        SET @coop_in_cloth=@coop_issue_button+1;
        SET @coop_in_button=@coop_in_cloth+1;
        INSERT INTO cooperation_line(id,document_id,biz_seq,line_type,source_line_id,production_line_id,
            style_id,po,color,biz_size,material_id,spec,stock_id,quantity,price,amount,create_by,create_time)
        SELECT n,doc,pos,t,src,IF(n=@coop_style,mo_line,NULL),IF(mid IS NULL,style,NULL),
            IF(mid IS NULL,IF(doc IN (@coop_buy,@coop_buyin),'官方','淘宝'),NULL),
            IF(mid IS NULL,'焦糖',NULL),sz,mid,IF(mid=cloth,'150cm',IF(mid=button_id,'15mm',NULL)),
            lot,qty,cost,qty*cost,IF(doc IN (@coop_buy,@coop_buyin),buyer,designer),stamp
        FROM (VALUES
            ROW(@coop_s,@coop_buy,1,'OUTPUT',NULL,'S',NULL,NULL,10,120),
            ROW(@coop_m,@coop_buy,2,'OUTPUT',NULL,'M',NULL,NULL,6,120),
            ROW(@coop_received,@coop_buyin,1,'OUTPUT',@coop_s,'S',NULL,NULL,6,120),
            ROW(@coop_style,@coop_process,1,'OUTPUT',NULL,'M',NULL,NULL,10,5.2),
            ROW(@coop_cloth,@coop_process,2,'BOM',NULL,NULL,cloth,NULL,13,22),
            ROW(@coop_button,@coop_process,3,'BOM',NULL,NULL,button_id,NULL,60,0.3),
            ROW(@coop_pick_cloth,@coop_fabricpick,1,'OUTPUT',@coop_cloth,NULL,cloth,cloth_lot,6.5,22),
            ROW(@coop_pick_button,@coop_accessorypick,1,'OUTPUT',@coop_button,NULL,button_id,button_lot,30,0.3),
            ROW(@coop_received_style,@coop_processin,1,'OUTPUT',@coop_style,'M',NULL,NULL,6,5.2),
            ROW(@coop_done_cloth,@coop_material,1,'OUTPUT',NULL,NULL,cloth,NULL,10,2.5),
            ROW(@coop_done_button,@coop_material,2,'OUTPUT',NULL,NULL,button_id,NULL,50,0.08),
            ROW(@coop_raw_cloth,@coop_material,3,'BOM',NULL,NULL,cloth,NULL,10.5,22),
            ROW(@coop_raw_button,@coop_material,4,'BOM',NULL,NULL,button_id,NULL,52,0.3),
            ROW(@coop_issue_cloth,@coop_fabricissue,1,'OUTPUT',@coop_raw_cloth,NULL,cloth,cloth_lot,5.25,22),
            ROW(@coop_issue_button,@coop_accessoryissue,1,'OUTPUT',@coop_raw_button,NULL,button_id,button_lot,26,0.3),
            ROW(@coop_in_cloth,@coop_fabricin,1,'OUTPUT',@coop_done_cloth,NULL,cloth,NULL,5,2.5),
            ROW(@coop_in_button,@coop_accessoryin,1,'OUTPUT',@coop_done_button,NULL,button_id,NULL,25,0.08)
        ) AS rows_of_docs(n,doc,pos,t,src,sz,mid,lot,qty,cost);
    ELSE
        -- 只在两单确已过账、原始明细未改且没有其他占用时补齐。严禁直接改状态或填造过账事件。
        SELECT id INTO buy_receipt FROM cooperation_document WHERE number='DEMO-COOP-BUYIN' FOR UPDATE;
        SELECT id INTO process_receipt FROM cooperation_document WHERE number='DEMO-COOP-PROCESSIN' FOR UPDATE;
        IF buy_receipt IS NULL OR process_receipt IS NULL OR EXISTS (
            SELECT 1 FROM cooperation_document WHERE number LIKE 'DEMO-COOP-%' AND kind IN ('buyreturn','processreturn','settle')) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='外协样本不是初始 11 类，停止补种';
        END IF;
        IF EXISTS (SELECT 1 FROM cooperation_document WHERE id IN (buy_receipt,process_receipt) AND status<>'POSTED') THEN
            COMMIT;
            SELECT '保留原始样本。请先在系统审核、过账 DEMO-COOP-BUYIN 及 DEMO-COOP-PROCESSIN，再运行本脚本' AS result;
            LEAVE demo;
        END IF;
        IF EXISTS (SELECT 1 FROM cooperation_document WHERE source_id IN (buy_receipt,process_receipt))
           OR (SELECT COUNT(*) FROM cooperation_line WHERE document_id IN (buy_receipt,process_receipt) AND deleted=0)<>2
           OR (SELECT COUNT(DISTINCT h.id) FROM cooperation_document h
                JOIN cooperation_line l ON l.document_id=h.id AND l.deleted=0
                JOIN cooperation_document p ON p.id=h.source_id AND p.deleted=0 AND p.status='APPROVED'
                JOIN cooperation_line pl ON pl.id=l.source_line_id AND pl.document_id=p.id AND pl.deleted=0
                WHERE h.warehouse_id=finished_store AND l.line_type='OUTPUT' AND l.quantity=6 AND l.style_id=style
                  AND (SELECT COALESCE(SUM(e.delta),0) FROM supply_event e WHERE e.lot_id=l.id
                       AND e.record_id=l.id AND e.action_name IN ('coop-post','coop-reverse'))=l.quantity
                  AND l.color='焦糖' AND (h.id,p.number,l.biz_size,l.po,l.price) IN
                  ((buy_receipt,'DEMO-COOP-BUY','S','官方',120),(process_receipt,'DEMO-COOP-PROCESS','M','淘宝',5.2)))<>2 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='演示入库单已被引用、明细已变更或过账流水不符，停止补种';
        END IF;
        SET @coop_buyreturn=@coop_doc+1;
        SET @coop_processreturn=@coop_buyreturn+1;
        SET @coop_settle=@coop_processreturn+1;
        INSERT INTO cooperation_document(id,number,kind,status,department_id,biz_date,source_id,
            warehouse_id,total_quantity,total_amount,remark,create_by,create_time)
        VALUES (@coop_buyreturn,'DEMO-COOP-BUYRETURN','buyreturn','DRAFT',buy_dept,DATE(stamp),
                buy_receipt,finished_store,1,120,'外购 S 码退回 1 件',buyer,stamp),
               (@coop_processreturn,'DEMO-COOP-PROCESSRETURN','processreturn','DRAFT',dev_dept,DATE(stamp),
                process_receipt,finished_store,1,5.2,'外协 M 码退回 1 件',designer,stamp),
               (@coop_settle,'DEMO-COOP-SETTLE','settle','DRAFT',dev_dept,DATE(stamp),
                process_receipt,NULL,4,20.8,'首批结算 4 件，剩余 1 件待核对，仅记内部台账',designer,stamp);
        SET @coop_return_s=@coop_line+1;
        SET @coop_return_m=@coop_return_s+1;
        SET @coop_paid_m=@coop_return_m+1;
        INSERT INTO cooperation_line(id,document_id,biz_seq,line_type,source_line_id,style_id,po,color,biz_size,
            quantity,price,amount,create_by,create_time)
        SELECT CASE h.kind WHEN 'buyreturn' THEN @coop_return_s WHEN 'processreturn' THEN @coop_return_m ELSE @coop_paid_m END,
            h.id,1,'OUTPUT',l.id,l.style_id,l.po,l.color,l.biz_size,h.total_quantity,l.price,h.total_amount,h.create_by,stamp
        FROM cooperation_document h JOIN cooperation_line l ON l.document_id=h.source_id AND l.deleted=0
        WHERE h.id IN (@coop_buyreturn,@coop_processreturn,@coop_settle);
    END IF;
    COMMIT;
END$$
DELIMITER ;
CALL di_plus_coop_qa.demo_cooperation_1228(DATABASE());
DROP PROCEDURE di_plus_coop_qa.demo_cooperation_1228;

-- 每行按 OUTPUT 核算本次单据，全链未修改时分别为 11 单 17 行、14 单 20 行。
SELECT h.number,h.status,p.number AS source_number,COUNT(*) AS line_count,
       SUM(IF(l.line_type='OUTPUT',l.quantity,0)) AS output_qty,
       SUM(IF(l.line_type='OUTPUT',l.amount,0)) AS output_amount
FROM cooperation_document h JOIN cooperation_line l ON l.document_id=h.id AND l.deleted=0
LEFT JOIN cooperation_document p ON p.id=h.source_id
WHERE h.number LIKE 'DEMO-COOP-%' AND h.deleted=0
GROUP BY h.id,h.number,h.status,p.number ORDER BY h.id;
