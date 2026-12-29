-- 单行列表的第二个编号。仅限本机隔离副本 127.0.0.1:45719 / di_plus_p1ext，MySQL 8.4。
-- 依赖已办过流程的 DEMO 副本。核对实例、停写并备份后单连接逐句执行，遇错立即回滚退出。
-- 32 张已作废演示单、24 条明细。无审核、库存流水、财务分录或授权。外发工序切换到外发加工验证。
-- 只接受整组首次新增或整组复核。来源缺失、号段冲突、半组、状态或关联不符时中止，禁止跳过断言。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_s29_guard (
    ok tinyint unsigned NOT NULL CHECK (ok = 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_s29_source (
    n int NOT NULL PRIMARY KEY,
    kind varchar(32) NOT NULL,
    origin_id bigint NOT NULL UNIQUE,
    origin_no varchar(40) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;

START TRANSACTION;
SET @b = 862912291000000;
SET @stamp = '2026-12-29 08:15:00';
SET @day = DATE(@stamp);
SET @maker = 860723000000030;
SET @dept = 860723000000011;
SET @tag = 'DEMO-S29-表格验收（模拟作废）';

INSERT INTO demo_s29_guard (ok)
SELECT CAST(DATABASE() AS BINARY)='di_plus_p1ext' AND @@port=3306
    AND EXISTS (SELECT 1 FROM config WHERE config_key='demo.execution.1224' AND deleted=0)
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@maker AND username='demo.archive.1' AND department_id=@dept
        AND deleted=0 AND disabled_flag=1 AND administrator_flag=0)
    AND EXISTS (SELECT 1 FROM customer_archive WHERE id=860724000003101 AND code='DEMO-CU-02' AND deleted=0)
    AND EXISTS (SELECT 1 FROM partner_archive WHERE id=860723000000613 AND code='DEMO-PS-01' AND deleted=0)
    AND EXISTS (SELECT 1 FROM product_sku WHERE id=860723000000360 AND barcode='DEMO-SKU-111' AND deleted=0)
    AND EXISTS (SELECT 1 FROM basic_currency WHERE id=860723000001001 AND code='DEMO-CNY' AND deleted=0 AND exchange_rate=1)
    AND EXISTS (SELECT 1 FROM basic_bank_account WHERE id=860724000002010 AND bank_account='DEMO-ACCOUNT-01' AND deleted=0)
    AND (SELECT COUNT(*) FROM supply_record WHERE kind='Subject' AND deleted=0 AND status='APPROVED'
        AND (id,number) IN ((860724000003404,'DEMO-WMS-GL-01'),(860724000003406,'DEMO-WMS-GL-02')))=2
    AND (SELECT COUNT(*) FROM basic_warehouse WHERE deleted=0
        AND (id,code) IN ((860724000003401,'DEMO-WMS-WH-01'),(860724000003405,'DEMO-WMS-WH-02')))=2
    AND (SELECT COUNT(*) FROM trade_order o
        JOIN trade_order_line l ON l.order_id=o.id AND l.id=860724000003310 AND l.deleted=0
        JOIN trade_order_bom b ON b.order_id=o.id AND b.item_id=l.item_id AND b.deleted=0
        WHERE o.id=860724000003300 AND o.order_no='DEMO-MO-WMS' AND o.deleted=0 AND o.status='APPROVED'
        AND (b.id,b.material_id) IN ((860724000003320,860723000000220),(860724000003321,860723000000222)))=2;

-- 仅使用固定的历史 DEMO 业务来源。只读取显示所需的业务列，不复制状态、操作者、附件、审批或触发记录。
INSERT INTO demo_s29_source (n,kind,origin_id,origin_no) VALUES
    (1,'accessoryin',2137378486325608450,'AI2612281041563428'),
    (2,'accessoryissue',2137378368016875522,'MA2612281041289183'),
    (3,'accessorypick',2137378655196676097,'XA2612281042366342'),
    (4,'buyreturn',2137377952776585217,'WR2612281039498169'),
    (5,'consume',2137402230716760066,'XH2612281216174912'),
    (6,'fabricin',2137378426665828354,'FI2612281041420546'),
    (7,'fabricissue',2137378303776915458,'MF2612281041131459'),
    (8,'fabricpick',2137378587068596225,'XF2612281042200778'),
    (9,'processreturn',2137378773622849537,'XR2612281043053568'),
    (10,'refund',2137402128694509569,'XT2612281215556761'),
    (11,'settle',2137378828291407874,'XS2612281043181619'),
    (21,'adjust',2137388568274796545,'KJ2612281122008820'),
    (22,'count',2137388509546151937,'KP2612281121468371'),
    (23,'roll',2137388451845111809,'KX2612281121328050'),
    (24,'sale',2137388752706732034,'KS2612281122449633'),
    (25,'selfin',2137402461021798401,'KZ2612281217128756'),
    (26,'transfer',2137388388435623938,'KT2612281121176123'),
    (31,'Accept',860724000003436,'DEMO-WMS-AC-01'),
    (32,'Bom',860724000003430,'DEMO-WMS-BV-01'),
    (33,'Extra',860724000003418,'DEMO-WMS-EX-01'),
    (34,'Hold',860724000003415,'DEMO-WMS-HD-01'),
    (35,'Outsource',860724000003435,'DEMO-WMS-OS-01'),
    (36,'Rate',860724000003432,'DEMO-WMS-PR-01'),
    (37,'Return',860724000003414,'DEMO-WMS-RT-01'),
    (38,'Substitute',860724000003431,'DEMO-WMS-SB-01'),
    (39,'Transit',860724000003416,'DEMO-WMS-TR-01');

SET @existing = (
    (SELECT COUNT(*) FROM cooperation_document WHERE id BETWEEN @b+1 AND @b+999 OR number LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM cooperation_line WHERE id BETWEEN @b+1 AND @b+999 OR document_id BETWEEN @b+1 AND @b+999)
  + (SELECT COUNT(*) FROM stock_document WHERE id BETWEEN @b+1 AND @b+999 OR number LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM stock_line WHERE id BETWEEN @b+1 AND @b+999 OR document_id BETWEEN @b+1 AND @b+999
        OR barcode LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM supply_record WHERE id BETWEEN @b+1 AND @b+999 OR number LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM finance_document WHERE id BETWEEN @b+1 AND @b+999 OR number LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM finance_line WHERE id BETWEEN @b+1 AND @b+999 OR document_id BETWEEN @b+1 AND @b+999)
  + (SELECT COUNT(*) FROM notice_document WHERE id BETWEEN @b+1 AND @b+999 OR number LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM notice_line WHERE id BETWEEN @b+1 AND @b+999 OR document_id BETWEEN @b+1 AND @b+999)
  + (SELECT COUNT(*) FROM sales_order WHERE id BETWEEN @b+1 AND @b+999 OR number LIKE 'DEMO-S29-%')
  + (SELECT COUNT(*) FROM sales_order_line WHERE id BETWEEN @b+1 AND @b+999 OR order_id BETWEEN @b+1 AND @b+999)
);
INSERT INTO demo_s29_guard (ok)
SELECT @existing IN (0,56)
    AND NOT EXISTS (SELECT 1 FROM cooperation_outside_event WHERE document_id BETWEEN @b+1 AND @b+999)
    AND NOT EXISTS (SELECT 1 FROM notice_allocation WHERE document_id BETWEEN @b+1 AND @b+999)
    AND NOT EXISTS (SELECT 1 FROM finance_entry WHERE document_id BETWEEN @b+1 AND @b+999)
    AND NOT EXISTS (SELECT 1 FROM supply_event WHERE record_id BETWEEN @b+1 AND @b+999);
SET @seed = (@existing=0);

-- 外购、外协。作废单不生成调拨或收发记录。
INSERT INTO cooperation_document (id,number,kind,status,department_id,biz_date,due_date,source_id,warehouse_id,
    extra_fee,total_quantity,total_amount,remark,version,create_by,create_time)
SELECT @b+m.n,CONCAT('DEMO-S29-C',m.n),m.kind,'VOID',@dept,@day,d.due_date,d.source_id,d.warehouse_id,
    d.extra_fee,d.total_quantity,d.total_amount,@tag,1,@maker,@stamp
FROM demo_s29_source m JOIN cooperation_document d ON d.id=m.origin_id AND d.number=m.origin_no AND d.kind=m.kind
WHERE @seed AND m.n BETWEEN 1 AND 11 AND d.deleted=0 AND d.remark LIKE 'DEMO%';

INSERT INTO cooperation_line (id,document_id,biz_seq,line_type,source_line_id,production_line_id,mps_line_id,style_id,
    sku_id,po,color,biz_size,material_id,spec,stock_id,bin_id,quantity,loss_quantity,price,amount,line_remark,create_by,create_time)
SELECT @b+100+m.n,@b+m.n,l.biz_seq,l.line_type,l.source_line_id,l.production_line_id,l.mps_line_id,l.style_id,
    l.sku_id,l.po,l.color,l.biz_size,l.material_id,l.spec,l.stock_id,l.bin_id,l.quantity,l.loss_quantity,l.price,l.amount,@tag,@maker,@stamp
FROM demo_s29_source m JOIN cooperation_line l ON l.document_id=m.origin_id AND l.deleted=0
WHERE @seed AND m.n BETWEEN 1 AND 11;

-- 库存。开卷两行另取唯一条码，盘点不复制过账标记。
INSERT INTO stock_document (id,number,kind,status,department_id,biz_date,warehouse_id,target_warehouse_id,
    customer_id,factory_id,reason,remark,total_quantity,total_amount,version,create_by,create_time)
SELECT @b+m.n,CONCAT('DEMO-S29-K',m.n),m.kind,'VOID',@dept,@day,d.warehouse_id,d.target_warehouse_id,
    d.customer_id,d.factory_id,'表格验收',@tag,d.total_quantity,d.total_amount,1,@maker,@stamp
FROM demo_s29_source m JOIN stock_document d ON d.id=m.origin_id AND d.number=m.origin_no AND d.kind=m.kind
WHERE @seed AND m.n BETWEEN 21 AND 26 AND d.deleted=0 AND d.remark LIKE 'DEMO%';

INSERT INTO stock_line (id,document_id,biz_seq,lot_id,progress_id,mps_line_id,source_line_id,sales_line_id,
    material_id,style_id,sku_id,bin_id,target_bin_id,po,color,biz_size,spec,batch,barcode,unit,quantity,price,amount,
    book_quantity,difference,upper_quantity,line_remark,create_by,create_time)
SELECT @b+200+10*m.n+l.biz_seq,@b+m.n,l.biz_seq,l.lot_id,l.progress_id,l.mps_line_id,l.source_line_id,l.sales_line_id,
    l.material_id,l.style_id,l.sku_id,l.bin_id,l.target_bin_id,l.po,l.color,l.biz_size,l.spec,l.batch,
    IF(m.kind='roll',CONCAT('DEMO-S29-R',l.biz_seq),NULL),l.unit,l.quantity,l.price,l.amount,
    l.book_quantity,l.difference,l.upper_quantity,@tag,@maker,@stamp
FROM demo_s29_source m JOIN stock_line l ON l.document_id=m.origin_id AND l.deleted=0
WHERE @seed AND m.n BETWEEN 21 AND 26 AND (l.biz_seq=1 OR (m.n=23 AND l.biz_seq=2));

-- 物料及加工。保留 DEMO 供查询的原批次和版本快照，不写事件、不锁定或占用原批次。
INSERT INTO supply_record (id,kind,number,status,department_id,biz_date,warehouse_id,bin_id,purchase_order_id,purchase_id,
    batch,quantity,source_id,source_type,rejected,production_id,order_id,bom_id,style_line_id,reason,style_id,original_id,
    material_id,process_id,factory_id,price,due_date,amount,remark,unit,spec,color,party_id,currency_id,unit_cost,
    lot_id,revision,version,create_by,create_time)
SELECT @b+m.n,m.kind,CONCAT('DEMO-S29-W',m.n),'VOID',@dept,@day,s.warehouse_id,s.bin_id,s.purchase_order_id,s.purchase_id,
    s.batch,s.quantity,s.source_id,s.source_type,s.rejected,s.production_id,s.order_id,s.bom_id,s.style_line_id,'表格验收',
    s.style_id,s.original_id,s.material_id,s.process_id,s.factory_id,s.price,s.due_date,s.amount,@tag,s.unit,s.spec,s.color,
    s.party_id,s.currency_id,s.unit_cost,s.lot_id,s.revision,1,@maker,@stamp
FROM demo_s29_source m JOIN supply_record s ON s.id=m.origin_id AND CAST(s.number AS BINARY)=m.origin_no
    AND CAST(s.kind AS BINARY)=m.kind
WHERE @seed AND m.n BETWEEN 31 AND 39 AND s.deleted=0 AND s.status IN ('APPROVED','POSTED');

-- 财务仅作废单及明细，预付不关联任何采购单。
INSERT INTO finance_document (id,number,kind,status,department_id,biz_date,partner_type,partner_id,currency_id,
    currency_code,exchange_rate,account_id,receipt_no,remark,total_amount,base_amount,version,create_by,create_time)
SELECT @b+n,CONCAT('DEMO-S29-F',n),k,'VOID',@dept,@day,IF(n=43,'CUSTOMER','SUPPLIER'),
    IF(n=43,860724000003101,860723000000613),860723000001001,'DEMO-CNY',1,
    IF(n=42,860724000002010,NULL),IF(n=42,'DEMO-S29-REF42',NULL),@tag,amt,amt,1,@maker,@stamp
FROM (VALUES ROW(41,'payableexpense',36),ROW(42,'prepayment',80),ROW(43,'receivableadjust',-12)) AS v(n,k,amt)
WHERE @seed;

INSERT INTO finance_line (id,document_id,seq,subject_id,amount,reason,create_by,create_time)
SELECT id+100,id,1,IF(kind='receivableadjust',860724000003406,860724000003404),total_amount,@tag,@maker,@stamp
FROM finance_document WHERE @seed AND id BETWEEN @b+41 AND @b+43;

-- 两种计划用料，不关联正在办理的通知单。
INSERT INTO notice_document (id,number,kind,status,department_id,biz_date,source_type,source_id,warehouse_id,due_date,
    total_quantity,remark,version,create_by,create_time)
SELECT @b+n,CONCAT('DEMO-S29-N',n),k,'VOID',@dept,@day,'plan',860724000003300,860724000003401,
    @day+INTERVAL 2 DAY,qty,@tag,1,@maker,@stamp
FROM (VALUES ROW(51,'fabric',1.3),ROW(52,'accessory',6)) AS v(n,k,qty) WHERE @seed;

INSERT INTO notice_line (id,document_id,sort_order,bom_id,style_line_id,material_id,quantity,line_remark,create_by,create_time)
SELECT id+100,id,1,IF(kind='fabric',860724000003320,860724000003321),860724000003310,
    IF(kind='fabric',860723000000220,860723000000222),total_quantity,@tag,@maker,@stamp
FROM notice_document WHERE @seed AND id IN (@b+51,@b+52);

-- 销售采用独立 PO，无销售发货或生产指令。
INSERT INTO sales_order (id,number,status,department_id,biz_date,customer_id,due_date,remark,total_quantity,total_amount,
    version,create_by,create_time)
SELECT @b+61,'DEMO-S29-S61','VOID',@dept,@day,860724000003101,@day+INTERVAL 3 DAY,@tag,2,240,1,@maker,@stamp
WHERE @seed;

INSERT INTO sales_order_line (id,order_id,seq,sku_id,po,quantity,price,amount,line_remark,create_by,create_time)
SELECT @b+161,@b+61,1,860723000000360,'DEMO-S29-PO',2,120,240,@tag,@maker,@stamp WHERE @seed;

-- 各段主从数量、编号、状态、创建人和关键关联必须逐项匹配。每条语句只读取一次同一临时表。
INSERT INTO demo_s29_guard (ok)
SELECT COUNT(*)=11 AND COUNT(DISTINCT d.kind)=11
FROM demo_s29_source m JOIN cooperation_document d ON d.id=@b+m.n AND d.kind=m.kind AND d.number=CONCAT('DEMO-S29-C',m.n)
JOIN cooperation_line l ON l.document_id=d.id AND l.id=d.id+100 AND l.biz_seq=1 AND l.deleted=0 AND l.create_by=@maker
WHERE m.n BETWEEN 1 AND 11 AND d.deleted=0 AND d.status='VOID' AND d.create_by=@maker AND d.remark=@tag
    AND d.auto_trigger_id IS NULL AND d.source_id IS NOT NULL AND d.total_quantity=l.quantity+COALESCE(l.loss_quantity,0);

INSERT INTO demo_s29_guard (ok)
SELECT COUNT(*)=7 AND COUNT(DISTINCT d.kind)=6
FROM demo_s29_source m JOIN stock_document d ON d.id=@b+m.n AND d.kind=m.kind AND d.number=CONCAT('DEMO-S29-K',m.n)
JOIN stock_line l ON l.document_id=d.id AND l.id=@b+200+10*m.n+l.biz_seq AND l.deleted=0 AND l.create_by=@maker
WHERE m.n BETWEEN 21 AND 26 AND d.deleted=0 AND d.status='VOID' AND d.create_by=@maker AND d.remark=@tag
    AND ((m.n=23 AND l.biz_seq IN (1,2) AND l.barcode=CONCAT('DEMO-S29-R',l.biz_seq))
        OR (m.n<>23 AND l.biz_seq=1 AND l.barcode IS NULL));

INSERT INTO demo_s29_guard (ok)
SELECT COUNT(*)=9 AND COUNT(DISTINCT s.kind)=9
FROM demo_s29_source m JOIN supply_record s ON s.id=@b+m.n AND CAST(s.kind AS BINARY)=m.kind
    AND CAST(s.number AS BINARY)=CONCAT('DEMO-S29-W',m.n)
WHERE m.n BETWEEN 31 AND 39 AND s.deleted=0 AND s.status='VOID' AND s.create_by=@maker AND CAST(s.remark AS BINARY)=@tag
    AND s.auto_return_of IS NULL AND s.schedule_locked=0;

INSERT INTO demo_s29_guard (ok)
SELECT (SELECT COUNT(*) FROM finance_document d JOIN finance_line l ON l.document_id=d.id AND l.id=d.id+100
        AND l.create_by=@maker AND l.deleted=0 AND l.seq=1 AND l.amount=d.total_amount
        WHERE (d.id,d.number,d.kind) IN ((@b+41,'DEMO-S29-F41','payableexpense'),
            (@b+42,'DEMO-S29-F42','prepayment'),(@b+43,'DEMO-S29-F43','receivableadjust'))
        AND d.deleted=0 AND d.status='VOID' AND d.create_by=@maker AND d.remark=@tag AND d.post_time IS NULL)=3
    AND (SELECT COUNT(*) FROM notice_document d JOIN notice_line l ON l.document_id=d.id AND l.id=d.id+100
        AND l.create_by=@maker AND l.sort_order=1 AND l.quantity=d.total_quantity
        WHERE (d.id,d.number,d.kind) IN ((@b+51,'DEMO-S29-N51','fabric'),(@b+52,'DEMO-S29-N52','accessory'))
        AND d.deleted=0 AND d.status='VOID' AND d.create_by=@maker AND d.remark=@tag AND d.source_id=860724000003300)=2
    AND EXISTS (SELECT 1 FROM sales_order d JOIN sales_order_line l ON l.order_id=d.id AND l.id=d.id+100
        AND l.create_by=@maker AND l.deleted=0 AND l.po='DEMO-S29-PO' AND l.quantity=d.total_quantity AND l.amount=d.total_amount
        WHERE d.id=@b+61 AND d.number='DEMO-S29-S61' AND d.deleted=0 AND d.status='VOID' AND d.create_by=@maker AND d.remark=@tag);

COMMIT;
DROP TEMPORARY TABLE demo_s29_source;
DROP TEMPORARY TABLE demo_s29_guard;
SELECT IF(@seed,56,0) AS inserted_rows;
