-- V20261228.47 物料月结演示。先核实连接为已授权开发库或隔离库，安装 demo.sql，停写并备份。
-- 同一连接整段执行，遇错立即 ROLLBACK 并停止。只新增独立演示仓与库位、2 单 3 行、2 个物料批次、3 笔流水。
-- 不写月结状态，不改现有仓、流水、记录或授权。重跑保留办理结果，不自动修补不完整的样本。
SET NAMES utf8mb4;
START TRANSACTION;
SET @mon_base = 862812470000000;
SET @mon_buyer = 860723000000031;
SET @mon_dept = 860723000000012;
SET @mon_in = CAST(DATE_FORMAT(UTC_TIMESTAMP() + INTERVAL 8 HOUR - INTERVAL 1 MONTH, '%Y-%m-10 10:00:00') AS DATETIME);
SET @mon_out = DATE_ADD(@mon_in, INTERVAL 5 DAY);
SET @mon_root = (SELECT id FROM basic_warehouse WHERE parent_id IS NULL AND enabled=1 AND deleted=0);
SET @mon_sort = (SELECT COALESCE(MAX(sort_order),0)+1 FROM basic_warehouse WHERE parent_id=@mon_root AND deleted=0);
-- 物料、公司及制单人须为原有演示档案。只校验演示账号身份，不启用该账号。
SET @mon_ready = (
    CAST(DATABASE() AS BINARY) IN ('di_plus','di_plus_p0qa') AND @mon_root IS NOT NULL
    AND EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='stock_month'
                AND column_name='stock_type' AND column_default='finished')
    AND EXISTS (SELECT 1 FROM config WHERE id=860724000003999 AND config_key='demo.execution.1224' AND deleted=0)
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@mon_buyer AND username='demo.archive.2' AND department_id=@mon_dept
                AND deleted=0 AND disabled_flag=1 AND administrator_flag=0)
    AND EXISTS (SELECT 1 FROM basic_company WHERE id=860723000001021 AND code='DEMO-GS-01' AND deleted=0 AND disabled_flag=0)
    AND (SELECT COUNT(*) FROM material_item m JOIN dict_data u ON u.id=m.purchase_unit_id AND u.deleted=0
         WHERE m.deleted=0 AND m.disabled_flag=0 AND (m.id,m.code,m.accessory_flag,u.data_label) IN
         ((860723000000220,'DEMO-ML-01',0,'米'),(860723000000222,'DEMO-FL-01',1,'粒')))=2
);
-- 库存行、外协行和供货批次共用流转标识。包括已删除、已作废的历史行，任一冲突整组跳过。
SET @mon_seed = (
    @mon_ready=1
    AND NOT EXISTS (SELECT 1 FROM basic_warehouse WHERE id=@mon_base+1 OR code='DEMO-MON-WH' OR name='DEMO · 物料月结仓'
                    OR parent_id=@mon_base+1 OR warehouse_in_id=@mon_base+1 OR location_in_id=@mon_base+2)
    AND NOT EXISTS (SELECT 1 FROM basic_location WHERE id=@mon_base+2 OR code='DEMO-MON-BIN' OR warehouse_id=@mon_base+1)
    AND NOT EXISTS (SELECT 1 FROM basic_warehouse_rule WHERE warehouse_id=@mon_base+1)
    AND NOT EXISTS (SELECT 1 FROM material_item_location WHERE location_id=@mon_base+2)
    AND NOT EXISTS (SELECT 1 FROM customer_archive WHERE warehouse_id=@mon_base+1)
    AND NOT EXISTS (SELECT 1 FROM cooperation_document WHERE warehouse_id=@mon_base+1)
    AND NOT EXISTS (SELECT 1 FROM notice_document WHERE warehouse_id=@mon_base+1)
    AND NOT EXISTS (SELECT 1 FROM notice_allocation WHERE lot_id IN (@mon_base+5,@mon_base+6))
    AND NOT EXISTS (SELECT 1 FROM stock_month WHERE warehouse_id=@mon_base+1)
    AND NOT EXISTS (SELECT 1 FROM stock_document WHERE id IN (@mon_base+3,@mon_base+4) OR number IN ('DEMO-MON-IN','DEMO-MON-OUT')
                    OR warehouse_id=@mon_base+1 OR target_warehouse_id=@mon_base+1)
    AND NOT EXISTS (SELECT 1 FROM stock_line WHERE id BETWEEN @mon_base+5 AND @mon_base+7 OR document_id IN (@mon_base+3,@mon_base+4)
                    OR bin_id=@mon_base+2 OR target_bin_id=@mon_base+2 OR lot_id IN (@mon_base+5,@mon_base+6)
                    OR batch IN ('DEMO-MON-F','DEMO-MON-A'))
    AND NOT EXISTS (SELECT 1 FROM cooperation_line WHERE id BETWEEN @mon_base+5 AND @mon_base+7 OR bin_id=@mon_base+2
                    OR stock_id IN (@mon_base+5,@mon_base+6))
    AND NOT EXISTS (SELECT 1 FROM supply_record WHERE id BETWEEN @mon_base+5 AND @mon_base+7 OR warehouse_id=@mon_base+1 OR bin_id=@mon_base+2
                    OR lot_id IN (@mon_base+5,@mon_base+6) OR number IN ('DEMO-MON-LOT-F','DEMO-MON-LOT-A'))
    AND NOT EXISTS (SELECT 1 FROM supply_event WHERE id BETWEEN @mon_base+8 AND @mon_base+10
                    OR record_id BETWEEN @mon_base+5 AND @mon_base+7 OR lot_id IN (@mon_base+5,@mon_base+6))
);
INSERT INTO basic_warehouse(id,parent_id,sort_order,code,name,type,company_id,remark,create_by,create_time)
SELECT @mon_base+1,@mon_root,@mon_sort,'DEMO-MON-WH','DEMO · 物料月结仓',7,860723000001021,
       '仅用于演示按仓试算、月结与反月结',@mon_buyer,@mon_in - INTERVAL 1 DAY WHERE @mon_seed=1;
INSERT INTO basic_location(id,warehouse_id,code,name,natural_code_key,create_by,create_time)
SELECT @mon_base+2,@mon_base+1,'DEMO-MON-BIN','月结样品区','DEMO-MON-BIN',@mon_buyer,@mon_in - INTERVAL 1 DAY WHERE @mon_seed=1;

-- 对齐 StockService。建档版本 0，审核、过账后单头版本 2，行版本 0。入库混合米与粒，单头不相加。
INSERT INTO stock_document(id,number,kind,status,department_id,biz_date,warehouse_id,reason,total_quantity,total_amount,
                           version,create_by,create_time,update_by,update_time)
SELECT @mon_base+n,bill,kind,'POSTED',@mon_dept,DATE(posted),@mon_base+1,reason,qty,amount,
       2,@mon_buyer,posted - INTERVAL 10 MINUTE,@mon_buyer,posted
FROM (VALUES ROW(3,'DEMO-MON-IN','otherin',@mon_in,'样布与纽扣入仓',NULL,299),
             ROW(4,'DEMO-MON-OUT','otherout',@mon_out,'面料寄样',2.5,55)) AS t(n,bill,kind,posted,reason,qty,amount)
WHERE @mon_seed=1;
INSERT INTO stock_line(id,document_id,biz_seq,lot_id,material_id,bin_id,color,spec,batch,unit,quantity,price,amount,
                       version,create_by,create_time)
SELECT @mon_base+n,@mon_base+doc,seq,@mon_base+source_lot,material,@mon_base+2,color,spec,batch,unit,qty,price,qty*price,
       0,@mon_buyer,IF(doc=3,@mon_in,@mon_out) - INTERVAL 10 MINUTE
FROM (VALUES ROW(5,3,1,NULL,860723000000220,'藏青','150cm','DEMO-MON-F','米',12.5,22),
             ROW(6,3,2,NULL,860723000000222,'焦糖','15mm','DEMO-MON-A','粒',80,0.3),
             ROW(7,4,1,5,860723000000220,'藏青','150cm',NULL,'米',2.5,22))
     AS t(n,doc,seq,source_lot,material,color,spec,batch,unit,qty,price)
WHERE @mon_seed=1;

-- 对齐 StockEngine.materialReceipt 和 record。批次主键等于入库行主键，出库流水指向该原批次。
INSERT INTO supply_record(id,kind,number,status,department_id,biz_date,warehouse_id,bin_id,material_id,
                          spec,color,unit,quantity,batch,source_id,lot_id,version,create_by,create_time)
SELECT l.id,'StockLot',IF(l.biz_seq=1,'DEMO-MON-LOT-F','DEMO-MON-LOT-A'),'POSTED',@mon_dept,DATE(@mon_in),
       @mon_base+1,l.bin_id,l.material_id,l.spec,l.color,l.unit,l.quantity,l.batch,l.id,l.id,1,@mon_buyer,@mon_in
FROM stock_line l WHERE @mon_seed=1 AND l.id IN (@mon_base+5,@mon_base+6) AND l.document_id=@mon_base+3 AND l.deleted=0;
INSERT INTO supply_event(id,record_id,record_version,action_name,lot_id,delta,operator_id,event_time)
SELECT l.id+3,l.id,d.version,IF(d.kind='otherin','stock-in','stock-out'),COALESCE(l.lot_id,l.id),
       IF(d.kind='otherin',l.quantity,-l.quantity),@mon_buyer,d.update_time
FROM stock_line l JOIN stock_document d ON d.id=l.document_id AND d.deleted=0 AND d.status='POSTED'
WHERE @mon_seed=1 AND l.id BETWEEN @mon_base+5 AND @mon_base+7 AND d.id IN (@mon_base+3,@mon_base+4) AND l.deleted=0;

-- 只认专用仓、单、批次、首笔流水的完整身份，重复执行不覆盖已发生的冲销或反月结。
SET @mon_complete = (
    EXISTS (SELECT 1 FROM basic_warehouse w JOIN basic_location b ON b.warehouse_id=w.id AND b.deleted=0
            WHERE w.id=@mon_base+1 AND w.code='DEMO-MON-WH' AND w.deleted=0 AND b.id=@mon_base+2 AND b.code='DEMO-MON-BIN')
    AND (SELECT COUNT(*) FROM stock_document d JOIN stock_line l ON l.document_id=d.id AND l.deleted=0
         JOIN supply_event e ON e.record_id=l.id AND e.id=l.id+3 AND e.record_version=2 AND e.operator_id=@mon_buyer
         JOIN supply_record r ON r.id=e.lot_id AND r.id=r.lot_id AND r.id=r.source_id AND r.kind='StockLot' AND r.deleted=0
         WHERE d.warehouse_id=@mon_base+1 AND d.deleted=0 AND d.create_by=@mon_buyer AND r.warehouse_id=d.warehouse_id
           AND r.bin_id=@mon_base+2 AND l.bin_id=r.bin_id AND l.material_id=r.material_id AND e.lot_id=COALESCE(l.lot_id,l.id)
           AND (d.id,d.number,l.id,r.id,r.batch,e.action_name,e.delta) IN
           ((@mon_base+3,'DEMO-MON-IN',@mon_base+5,@mon_base+5,'DEMO-MON-F','stock-in',12.5),
            (@mon_base+3,'DEMO-MON-IN',@mon_base+6,@mon_base+6,'DEMO-MON-A','stock-in',80),
            (@mon_base+4,'DEMO-MON-OUT',@mon_base+7,@mon_base+5,'DEMO-MON-F','stock-out',-2.5)))=3
);
SET @mon_end = IF(@mon_seed=1 AND @mon_complete=1,'COMMIT','ROLLBACK');
PREPARE mon_finish FROM @mon_end;
EXECUTE mon_finish;
DEALLOCATE PREPARE mon_finish;
SELECT CASE WHEN @mon_ready<>1 THEN 'MISSING_SOURCE'
            WHEN @mon_complete<>1 THEN 'CHECK_CONFLICT'
            WHEN @mon_seed=1 THEN 'INSERTED'
            ELSE 'ALREADY_PRESENT' END AS material_month_demo;
