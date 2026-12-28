-- V20261228.44，依赖 demo.sql 的 DEMO-MO-WMS、备料仓及面辅料入库批次。
-- 核对目标并备份、暂停写入。以同一 MySQL 8 会话执行，遇错立即停止并回滚，禁止使用 --force。
-- 首次只加两张草稿、两行用料，不配库、不改权限、不写流水。已存在的演示即使作废或删除也不重置。
-- 错误 1242 表示目标库、原始样本、可用来源或本组编号不符。核对后再试，勿强行跳过校验。
SET NAMES utf8mb4;
START TRANSACTION;
SET @notice44_write = 0;
SET @notice44_scope = (CAST(DATABASE() AS BINARY) IN ('di_plus_p0qa','di_plus'));
SET @notice44_existing = (
    SELECT COUNT(*) FROM notice_document
    WHERE (id,number,kind) IN ((862812440000001,'DEMO-NOTICE-F','fabric'),
                               (862812440000002,'DEMO-NOTICE-A','accessory'))
      AND create_by=860723000000030
);
SET @notice44_free = (
    NOT EXISTS (SELECT 1 FROM notice_document WHERE id IN (862812440000001,862812440000002)
        OR number IN ('DEMO-NOTICE-F','DEMO-NOTICE-A'))
    AND NOT EXISTS (SELECT 1 FROM notice_line WHERE id IN (862812440000011,862812440000012)
        OR document_id IN (862812440000001,862812440000002))
    AND NOT EXISTS (SELECT 1 FROM notice_allocation WHERE document_id IN (862812440000001,862812440000002))
);
SET @notice44_sources = (
    SELECT COUNT(*) FROM trade_order h
    JOIN trade_order_line l ON l.order_id=h.id AND l.id=860724000003310 AND l.deleted=0
        AND l.item_id=860723000000303 AND l.quantity=100 AND l.po='淘宝' AND l.color='焦糖' AND l.size_name='M'
    JOIN trade_order_bom b ON b.order_id=h.id AND b.item_id=l.item_id AND b.deleted=0
    JOIN material_item m ON m.id=b.material_id AND m.deleted=0 AND m.disabled_flag=0 AND m.accessory_flag=b.accessory_flag
    JOIN basic_warehouse w ON w.id=860724000003401 AND w.code='DEMO-WMS-WH-01' AND w.enabled=1 AND w.deleted=0
    JOIN supply_record r ON r.warehouse_id=w.id AND r.id=r.lot_id AND r.kind='Inbound' AND r.status='POSTED'
        AND r.deleted=0 AND r.material_id=m.id AND r.spec COLLATE utf8mb4_0900_as_cs=b.spec_name
        AND r.unit COLLATE utf8mb4_0900_as_cs=b.unit_name AND r.color='DEMO-02'
    WHERE h.id=860724000003300 AND h.order_no='DEMO-MO-WMS' AND h.kind='PRODUCTION_ORDER'
      AND h.status='APPROVED' AND h.deleted=0 AND COALESCE(h.adjustment_status,'')<>'PENDING'
      AND h.create_by=860723000000030 AND h.department_id=860723000000011
      AND (b.id,m.id,m.code,b.accessory_flag,b.quantity,b.spec_name,r.id,r.batch) IN (
        (860724000003320,860723000000220,'DEMO-ML-01',0,1.3,'150cm',860724000003412,'DEMO-M01'),
        (860724000003321,860723000000222,'DEMO-FL-01',1,6,'15mm',860724000003422,'DEMO-K01'))
      AND (SELECT COALESCE(SUM(e.delta),0) FROM supply_event e WHERE e.lot_id=r.id)>=IF(b.accessory_flag=0,2,12)
      AND (SELECT COALESCE(SUM(i.quantity),0) FROM supply_record i WHERE i.order_id=h.id
            AND i.bom_id=b.id AND i.style_line_id=l.id AND i.kind='Issue'
            AND i.status IN ('DRAFT','APPROVED','POSTED') AND i.deleted=0)
          + (SELECT COALESCE(SUM(n.quantity),0) FROM notice_line n JOIN notice_document d ON d.id=n.document_id
            WHERE n.bom_id=b.id AND n.style_line_id=l.id AND d.status IN ('DRAFT','APPROVED','ALLOCATED') AND d.deleted=0)
          + IF(b.accessory_flag=0,2,12)<=l.quantity*b.quantity
);
SET @notice44_write = (@notice44_scope=1 AND @notice44_free=1 AND @notice44_existing=0 AND @notice44_sources=2
    AND EXISTS (SELECT 1 FROM `user` WHERE id=860723000000030 AND username='demo.archive.1'
        AND department_id=860723000000011 AND disabled_flag=1 AND administrator_flag=0 AND deleted=0));
SET @notice44_check = (SELECT 1 UNION ALL SELECT 0 WHERE COALESCE(@notice44_scope,0)<>1
    OR (@notice44_existing<>2 AND @notice44_write<>1));

INSERT INTO notice_document
    (id,number,kind,status,department_id,biz_date,source_type,source_id,warehouse_id,due_date,
     total_quantity,remark,create_by,create_time)
SELECT d.doc_id,d.number,d.kind,'DRAFT',860723000000011,CURRENT_DATE,'plan',860724000003300,860724000003401,
       CURRENT_DATE + INTERVAL 2 DAY,d.qty,d.memo,860723000000030,NOW()
FROM (VALUES
    ROW(862812440000001,'DEMO-NOTICE-F','fabric',2,'DEMO · 短款猎装夹克大身用布'),
    ROW(862812440000002,'DEMO-NOTICE-A','accessory',12,'DEMO · 短款猎装夹克门襟用扣')
) AS d(doc_id,number,kind,qty,memo)
WHERE @notice44_write=1 AND @notice44_check=1;
SET @notice44_heads = ROW_COUNT();

INSERT INTO notice_line
    (id,document_id,sort_order,bom_id,style_line_id,material_id,quantity,line_remark,create_by,create_time)
SELECT d.id+10,d.id,1,b.id,860724000003310,b.material_id,d.total_quantity,b.usage_name,d.create_by,d.create_time
FROM notice_document d JOIN trade_order_bom b ON b.id=IF(d.kind='fabric',860724000003320,860724000003321)
    AND b.order_id=d.source_id AND b.deleted=0
WHERE d.id IN (862812440000001,862812440000002) AND @notice44_write=1 AND @notice44_heads=2;
SET @notice44_rows = ROW_COUNT();
SET @notice44_verified = (SELECT 1 UNION ALL SELECT 0 WHERE @notice44_heads<>2*@notice44_write
    OR @notice44_rows<>@notice44_heads);
COMMIT;
SELECT @notice44_heads AS new_notices,@notice44_rows AS new_lines;
