-- 仅供本机隔离副本，MySQL 8.4，先备份停写，确认连接与 DATABASE()，完成 V20261228.09 和 demo.sql。
-- 首次生成直属库位、默认仓库规则及自制入库草稿。办理演示外协领面料单后重跑，补退料与核销草稿。
-- 不改已有数据、状态、流水或授权。后续操作见 demo.md。使用支持 DELIMITER 的客户端，遇错停止。
DELIMITER $$
CREATE PROCEDURE demo_stock_extension_1228()
sample: BEGIN
    DECLARE base_id BIGINT DEFAULT 860728000005000;
    DECLARE maker BIGINT DEFAULT 860723000000030;
    DECLARE dept BIGINT DEFAULT 860723000000011;
    DECLARE finished_store BIGINT DEFAULT 860724000003405;
    DECLARE cloth_store BIGINT DEFAULT 860724000003401;
    DECLARE cloth_lot BIGINT DEFAULT 860724000003412;
    DECLARE pg BIGINT DEFAULT 860724000003434;
    DECLARE prod_line BIGINT DEFAULT 860724000003310;
    DECLARE pick_id BIGINT;
    DECLARE pick_row BIGINT;
    DECLARE stamp DATETIME DEFAULT CURRENT_TIMESTAMP;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;

    IF DATABASE() IS NULL OR CAST(DATABASE() AS BINARY) NOT IN ('di_plus_coop_qa','di_plus_ext_qa')
       OR SUBSTRING_INDEX(USER(),'@',-1) NOT IN ('localhost','127.0.0.1','::1') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='仅限本机 di_plus_coop_qa 或 di_plus_ext_qa 隔离副本';
    END IF;
    START TRANSACTION;
    IF NOT EXISTS (SELECT 1 FROM config WHERE config_key='demo.execution.1224' AND deleted=0)
       OR NOT EXISTS (SELECT 1 FROM `user` WHERE id=maker AND username='demo.archive.1'
                      AND department_id=dept AND deleted=0 AND disabled_flag=1 AND administrator_flag=0)
       OR (SELECT COUNT(*) FROM basic_warehouse WHERE deleted=0 AND enabled=1
           AND (id,code,type) IN ((finished_store,'DEMO-WMS-WH-02',1),(cloth_store,'DEMO-WMS-WH-01',9)))<>2
       OR NOT EXISTS (SELECT 1 FROM material_category WHERE id=860723000000201 AND code='DEMO-F1'
                      AND deleted=0 AND disabled_flag=0) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请核实仓储基础样本、示例人员、成品仓、备料仓和面料分类';
    END IF;

    -- 每阶段保留专用号段。已有完整标记时不恢复或重写用户办理结果。
    IF NOT EXISTS (SELECT 1 FROM stock_document WHERE number='DEMO-EXT-SELF') THEN
        IF EXISTS (SELECT 1 FROM basic_location WHERE id=base_id+1 OR code='DEMO-EXT-F-01')
           OR EXISTS (SELECT 1 FROM basic_warehouse_rule WHERE id IN (base_id+2,base_id+3) OR name LIKE 'DEMO-EXT-%')
           OR EXISTS (SELECT 1 FROM stock_document WHERE id=base_id+4)
           OR EXISTS (SELECT 1 FROM stock_line WHERE id=base_id+5 OR batch='DEMO-EXT-S01')
           OR EXISTS (SELECT 1 FROM supply_record WHERE id=base_id+5)
           OR EXISTS (SELECT 1 FROM cooperation_line WHERE id=base_id+5)
           OR EXISTS (SELECT 1 FROM supply_event WHERE record_id=base_id+5 OR lot_id=base_id+5) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='演示库位、规则、单号或批次冲突，停止补样';
        END IF;
        -- 指定生产行只有原始 100 件，报工 60 件中合格 58 件。其他入库已占用时不追加草稿。
        IF NOT EXISTS (
            SELECT 1 FROM supply_record r
            JOIN supply_record s ON s.id=r.source_id AND s.kind='Schedule' AND s.status='APPROVED' AND s.deleted=0
                AND s.production_id=r.production_id AND s.style_id=r.style_id AND s.order_id=r.order_id
            JOIN trade_order_line p ON p.id=r.production_id AND p.item_id=r.style_id AND p.order_id=r.order_id AND p.deleted=0
            JOIN trade_order h ON h.id=p.order_id AND h.kind='PRODUCTION_ORDER' AND h.status='APPROVED' AND h.deleted=0
            JOIN product_item i ON i.id=p.item_id AND i.code='DEMO-KH-04' AND i.disabled_flag=0 AND i.deleted=0
            WHERE r.id=pg AND r.number='DEMO-WMS-PG-01' AND r.kind='Progress' AND r.status='APPROVED' AND r.deleted=0
                AND r.quantity=60 AND r.rejected=2 AND h.order_no='DEMO-MO-WMS' AND p.id=prod_line
                AND p.po='淘宝' AND p.color='焦糖' AND p.size_name='M' AND p.quantity=100
        ) OR EXISTS (
            SELECT 1 FROM stock_line l JOIN stock_document d ON d.id=l.document_id AND d.deleted=0
            JOIN supply_record r ON r.id=l.progress_id AND r.deleted=0
            WHERE l.deleted=0 AND r.production_id=prod_line AND d.status<>'VOID'
        ) OR (SELECT COALESCE(SUM(l.quantity),0) FROM cooperation_line l
            JOIN cooperation_document d ON d.id=l.document_id AND d.deleted=0
            JOIN cooperation_line p ON p.id=l.source_line_id AND p.deleted=0
            WHERE l.deleted=0 AND d.kind='processin' AND p.production_line_id=prod_line AND d.status<>'VOID')>92 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='报工或生产行不符、已领用入库额度，请使用初始隔离样本';
        END IF;
        INSERT INTO basic_location(id,warehouse_id,code,name,natural_code_key,create_by,create_time)
        VALUES (base_id+1,finished_store,'DEMO-EXT-F-01','成品 F-01',CONCAT('DEMO-EXT-F-',LPAD('01',50,'0')),maker,stamp);
        INSERT INTO basic_warehouse_rule(id,name,business,category_id,warehouse_id,priority,create_by,create_time)
        VALUES (base_id+2,'DEMO-EXT-自制成品','selfin',NULL,finished_store,100,maker,stamp),
               (base_id+3,'DEMO-EXT-棉布收货','receipt',860723000000201,cloth_store,10,maker,stamp);
        INSERT INTO stock_document(id,number,kind,status,department_id,biz_date,warehouse_id,total_quantity,remark,create_by,create_time)
        VALUES (base_id+4,'DEMO-EXT-SELF','selfin','DRAFT',dept,DATE(stamp),finished_store,8,'DEMO-EXT-首批自制入库',maker,stamp);
        INSERT INTO stock_line(id,document_id,biz_seq,progress_id,style_id,bin_id,po,color,biz_size,batch,unit,quantity,create_by,create_time)
        SELECT base_id+5,base_id+4,1,pg,p.item_id,base_id+1,p.po,p.color,p.size_name,'DEMO-EXT-S01','件',8,maker,stamp
        FROM trade_order_line p WHERE p.id=prod_line AND p.deleted=0;
        IF ROW_COUNT()<>1 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='自制入库明细写入不完整'; END IF;
    ELSEIF NOT EXISTS (SELECT 1 FROM stock_document WHERE id=base_id+4 AND number='DEMO-EXT-SELF'
                       AND kind='selfin' AND create_by=maker AND deleted=0)
       OR NOT EXISTS (SELECT 1 FROM stock_line WHERE document_id=base_id+4 AND deleted=0 AND progress_id IS NOT NULL)
       OR NOT EXISTS (SELECT 1 FROM basic_location WHERE id=base_id+1 AND warehouse_id=finished_store AND deleted=0)
       OR (SELECT COUNT(*) FROM basic_warehouse_rule WHERE id IN (base_id+2,base_id+3) AND deleted=0 AND create_by=maker)<>2 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='首阶段演示数据不完整或存在同号单据，请核对副本';
    END IF;

    IF EXISTS (SELECT 1 FROM cooperation_document WHERE number IN ('DEMO-EXT-REFUND','DEMO-EXT-CONSUME')) THEN
        IF (SELECT COUNT(*) FROM cooperation_document d WHERE d.deleted=0 AND d.create_by=maker
            AND (d.id,d.number,d.kind) IN ((base_id+6,'DEMO-EXT-REFUND','refund'),(base_id+7,'DEMO-EXT-CONSUME','consume'))
            AND EXISTS (SELECT 1 FROM cooperation_line l WHERE l.document_id=d.id AND l.deleted=0 AND l.source_line_id IS NOT NULL))<>2 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='核销、退料样本不完整或存在同号单据，请核对副本';
        END IF;
        COMMIT;
        SELECT '两阶段样本已存在，保留现有单据和后续操作' AS result;
        LEAVE sample;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM cooperation_document WHERE number='DEMO-COOP-FABRICPICK'
                   AND deleted=0 AND kind='fabricpick' AND status='POSTED') THEN
        COMMIT;
        SELECT '首阶段就绪。请从业务页面审核并过账 DEMO-COOP-FABRICPICK 后重跑' AS result;
        LEAVE sample;
    END IF;
    -- 只取经业务过账、未被退料或核销占用的原演示领料行。原仓、物料、规格、批次均来自领料。
    SELECT d.id,l.id INTO pick_id,pick_row
    FROM cooperation_document d
    JOIN cooperation_document h ON h.id=d.source_id AND h.deleted=0 AND h.number='DEMO-COOP-PROCESS'
        AND h.kind='process' AND h.status='APPROVED' AND h.factory_id=860723000000611
    JOIN cooperation_line l ON l.document_id=d.id AND l.deleted=0
    JOIN supply_record r ON r.id=l.stock_id AND r.deleted=0 AND r.warehouse_id=d.warehouse_id
        AND r.id=r.lot_id AND r.status='POSTED' AND r.material_id=l.material_id AND r.batch='DEMO-M01' AND r.unit='米'
    WHERE d.number='DEMO-COOP-FABRICPICK' AND d.kind='fabricpick' AND d.status='POSTED' AND d.deleted=0
        AND d.warehouse_id=cloth_store AND l.stock_id=cloth_lot AND l.quantity=6.5 AND l.spec='150cm'
        AND l.material_id=860723000000220 AND l.line_type='OUTPUT'
        AND (SELECT SUM(e.delta) FROM supply_event e WHERE e.record_id=l.id AND e.lot_id=r.id
             AND e.action_name IN ('coop-post','coop-reverse'))=-6.5;
    IF pick_row IS NULL OR EXISTS (SELECT 1 FROM cooperation_document WHERE source_id=pick_id AND deleted=0 AND status<>'VOID')
       OR EXISTS (SELECT 1 FROM cooperation_document WHERE id IN (base_id+6,base_id+7))
       OR EXISTS (SELECT 1 FROM cooperation_line WHERE id IN (base_id+8,base_id+9))
       OR EXISTS (SELECT 1 FROM stock_line WHERE id IN (base_id+8,base_id+9))
       OR EXISTS (SELECT 1 FROM supply_record WHERE id IN (base_id+8,base_id+9))
       OR EXISTS (SELECT 1 FROM supply_event WHERE record_id IN (base_id+8,base_id+9))
       OR EXISTS (SELECT 1 FROM cooperation_outside_event WHERE line_id IN (base_id+8,base_id+9)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='领料来源不符、已有下游或编号冲突，停止补样';
    END IF;
    INSERT INTO cooperation_document(id,number,kind,status,department_id,biz_date,source_id,warehouse_id,total_quantity,
                                     remark,create_by,create_time)
    VALUES (base_id+6,'DEMO-EXT-REFUND','refund','DRAFT',dept,DATE(stamp),pick_id,cloth_store,1,'DEMO-EXT-退回原批次',maker,stamp),
           (base_id+7,'DEMO-EXT-CONSUME','consume','DRAFT',dept,DATE(stamp),pick_id,cloth_store,4.5,'DEMO-EXT-实耗与损耗',maker,stamp);
    INSERT INTO cooperation_line(id,document_id,biz_seq,line_type,source_line_id,material_id,spec,stock_id,quantity,
                                 loss_quantity,create_by,create_time)
    SELECT base_id+8+n,base_id+6+n,1,'OUTPUT',l.id,l.material_id,l.spec,l.stock_id,qty,waste,maker,stamp
    FROM cooperation_line l CROSS JOIN (VALUES ROW(0,1,NULL),ROW(1,4,0.5)) AS inputs(n,qty,waste)
    WHERE l.id=pick_row AND l.document_id=pick_id AND l.deleted=0;
    IF ROW_COUNT()<>2 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='退料或核销明细写入不完整'; END IF;
    COMMIT;
    SELECT '退料 1 米、实耗 4 米、损耗 0.5 米已保存为草稿，请从页面审核、过账' AS result;
END$$
DELIMITER ;
CALL demo_stock_extension_1228();
DROP PROCEDURE demo_stock_extension_1228;
