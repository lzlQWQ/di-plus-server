-- 29 个表格页面验收，MySQL 8.4。本机停写、备份后，仅限 127.0.0.1:45719 的 di_plus_p1ext 已办理副本。
-- 同一连接逐句执行，遇错停止并回滚。首次 14 表 120 行，重复执行仅验组，不改既有记录。
-- 批次、原销售和历史来源必须满足断言；无匹配、部分写入或同号冲突须先核对，不得删除断言。
-- 无库存流水变动，不写月结、核销、人员、授权或消息。财务四笔正数调账为封闭演示台账的历史样本。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_t29_guard (
    ok tinyint unsigned NOT NULL,
    CONSTRAINT chk_t29_complete CHECK (ok = 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;

START TRANSACTION;
SET @b = 862912290000000;
SET @stamp = '2026-12-29 08:00:00';
SET @day = DATE(@stamp);
SET @maker = 860723000000030;
SET @buyer = 860723000000031;
SET @dev = 860723000000011;
SET @buy = 860723000000012;
SET @customer = 860724000003101;
SET @factory = 860723000000611;
SET @supplier = 860723000000613;
SET @cloth = 860724000003401;
SET @finished = 860724000003405;
SET @currency = 860723000001001;
SET @account = 860724000002010;
SET @receivable = 860724000003406;
SET @payable = 860724000003404;
SET @node = (SELECT v.id FROM dict_data v JOIN dict d ON d.id=v.dict_id AND d.deleted=0
    WHERE d.dict_code='sample_node' AND v.data_value='1' AND v.deleted=0);

-- 检查隔离样本标志及一组固定演示员工。旧样例员工均不得启用，历史记录不派发给实际用户。
INSERT INTO demo_t29_guard (ok)
SELECT CAST(DATABASE() AS BINARY)='di_plus_p1ext'
    AND EXISTS (SELECT 1 FROM config WHERE config_key='demo.execution.1224' AND deleted=0)
    AND (SELECT COUNT(*) FROM `user` WHERE deleted=0 AND disabled_flag=1 AND administrator_flag=0
        AND (id,username,department_id) IN ((@maker,'demo.archive.1',@dev),(@buyer,'demo.archive.2',@buy)))=2
    AND @node IS NOT NULL
    AND (SELECT COUNT(*) FROM basic_warehouse WHERE enabled=1 AND deleted=0
        AND (id,code,type) IN ((@cloth,'DEMO-WMS-WH-01',9),(@finished,'DEMO-WMS-WH-02',1)))=2
    AND (SELECT COUNT(*) FROM customer_archive WHERE deleted=0 AND status=1
        AND (id,code) IN ((@customer,'DEMO-CU-02'),(860724000002030,'DEMO-CU-01')))=2
    AND (SELECT COUNT(*) FROM partner_archive WHERE deleted=0 AND status=1
        AND (id,code) IN ((@supplier,'DEMO-PS-01'),(@factory,'DEMO-PF-01')))=2
    AND EXISTS (SELECT 1 FROM partner_supplier WHERE id=@supplier AND deleted=0)
    AND EXISTS (SELECT 1 FROM partner_factory WHERE id=@factory AND deleted=0)
    AND EXISTS (SELECT 1 FROM product_item WHERE id=860723000000300 AND code='DEMO-KH-01' AND deleted=0)
    AND (SELECT COUNT(*) FROM material_item WHERE deleted=0 AND disabled_flag=0
        AND (id,code,category_id) IN ((860723000000220,'DEMO-ML-01',860723000000201),(860723000000222,'DEMO-FL-01',860723000000203)))=2
    AND EXISTS (SELECT 1 FROM basic_currency WHERE id=@currency AND code='DEMO-CNY' AND deleted=0 AND base_flag=1
        AND exchange_rate=1 AND (begin_date IS NULL OR begin_date<=@day) AND (end_date IS NULL OR end_date>=@day))
    AND EXISTS (SELECT 1 FROM basic_bank_account WHERE id=@account AND bank_account='DEMO-ACCOUNT-01' AND disabled_flag=0 AND deleted=0)
    AND (SELECT COUNT(*) FROM supply_record WHERE kind='Subject' AND status='APPROVED' AND deleted=0
        AND (id,number) IN ((@payable,'DEMO-WMS-GL-01'),(@receivable,'DEMO-WMS-GL-02')))=2;

-- 主记录使用独立前缀，所属明细、事件均使用独立号段。半组、附属记录占位、同前缀占用必须拦截。
SET @existing = (
    (SELECT COUNT(*) FROM basic_warehouse_rule WHERE id BETWEEN @b+1 AND @b+999 OR name LIKE 'DEMO-T29-%')
  + (SELECT COUNT(*) FROM trade_order_task WHERE id BETWEEN @b+1 AND @b+999 OR number LIKE 'DEMO-T29-%')
  + (SELECT COUNT(*) FROM finished_inspection WHERE id BETWEEN @b+1 AND @b+999 OR number LIKE 'DEMO-T29-%')
  + (SELECT COUNT(*) FROM finished_inspection_line WHERE id BETWEEN @b+1 AND @b+999 OR inspection_id BETWEEN @b+1 AND @b+999)
  + (SELECT COUNT(*) FROM sample_document WHERE id BETWEEN @b+1 AND @b+999 OR number LIKE 'DEMO-T29-%')
  + (SELECT COUNT(*) FROM sample_line WHERE id BETWEEN @b+1 AND @b+999 OR document_id BETWEEN @b+1 AND @b+999)
  + (SELECT COUNT(*) FROM supply_record WHERE id BETWEEN @b+1 AND @b+999 OR number LIKE 'DEMO-T29-%')
  + (SELECT COUNT(*) FROM supply_inspection_detail WHERE id BETWEEN @b+1 AND @b+999 OR inspection_id BETWEEN @b+1 AND @b+999)
  + (SELECT COUNT(*) FROM supply_event WHERE id BETWEEN @b+1 AND @b+999)
  + (SELECT COUNT(*) FROM stock_document WHERE id BETWEEN @b+1 AND @b+999 OR number LIKE 'DEMO-T29-%')
  + (SELECT COUNT(*) FROM stock_line WHERE id BETWEEN @b+1 AND @b+999 OR document_id BETWEEN @b+1 AND @b+999)
  + (SELECT COUNT(*) FROM finance_document WHERE id BETWEEN @b+1 AND @b+999 OR number LIKE 'DEMO-T29-%')
  + (SELECT COUNT(*) FROM finance_line WHERE id BETWEEN @b+1 AND @b+999 OR document_id BETWEEN @b+1 AND @b+999)
  + (SELECT COUNT(*) FROM finance_entry WHERE id BETWEEN @b+1 AND @b+999)
);
SET @seed = @existing=0;
INSERT INTO demo_t29_guard (ok)
SELECT @existing IN (0,120)
    AND NOT EXISTS (SELECT 1 FROM cooperation_line WHERE id BETWEEN @b+1 AND @b+999)
    AND (NOT @seed OR (
        NOT EXISTS (SELECT 1 FROM supply_event WHERE record_id BETWEEN @b+1 AND @b+999 OR lot_id BETWEEN @b+1 AND @b+999)
        AND NOT EXISTS (SELECT 1 FROM finance_entry WHERE document_id BETWEEN @b+1 AND @b+999)
        AND NOT EXISTS (SELECT 1 FROM finance_match WHERE source_id BETWEEN @b+1 AND @b+999 OR target_id BETWEEN @b+1 AND @b+999)));

-- 默认规则保持停用，两项历史任务已完成。均不改变现有自动执行或待办。
INSERT INTO basic_warehouse_rule (id,name,business,category_id,warehouse_id,priority,remark,disabled_flag,create_by,create_time)
SELECT @b+n,CONCAT('DEMO-T29-',label),business,category_id,warehouse_id,n*10,'表格验收，保持停用',1,@maker,@stamp
FROM (VALUES ROW(1,'A自制成品','selfin',NULL,@finished),ROW(2,'B棉布收货','receipt',860723000000201,@cloth))
    AS v(n,label,business,category_id,warehouse_id) WHERE @seed;

INSERT INTO trade_order_task (id,number,production_id,production_no,title,assignee_id,due_date,status,received_at,completed_at,
    result,department_id,version,create_by,create_time,update_by,update_time)
SELECT @b+10+n,CONCAT('DEMO-T29-T',n),h.id,h.order_no,title,@buyer,DATE_ADD(@day,INTERVAL n DAY),'COMPLETED',
    @stamp+INTERVAL 1 MINUTE,@stamp+INTERVAL 2 MINUTE,'演示完成',h.department_id,2,@maker,@stamp,@buyer,@stamp+INTERVAL 2 MINUTE
FROM trade_order h CROSS JOIN (VALUES ROW(1,'核对送检配码'),ROW(2,'核对面辅料清单')) AS v(n,title)
WHERE @seed AND h.id=862812610000001 AND h.order_no='DEMO-P1-MO' AND h.kind='PRODUCTION_ORDER'
    AND h.deleted=0 AND h.status='APPROVED';

INSERT INTO demo_t29_guard (ok)
SELECT NOT @seed OR (SELECT COALESCE(SUM(batch_qty),0) FROM finished_inspection
    WHERE mps_line_id=862812610000021 AND status<>'VOID' AND parent_id IS NULL AND deleted=0)<=9;

-- 采用 DEMO-P1-MPS 的原始冻结配码，首张历史作废，第二张仅占 1 件送检量。
INSERT INTO finished_inspection (id,number,status,department_id,biz_date,mps_id,mps_line_id,mps_no,production_no,
    item_code,item_name,po,color,size_name,line_quantity,batch_qty,inspection_qty,bad_qty,good_qty,passed,remark,version,create_by,create_time)
SELECT @b+20+n,CONCAT('DEMO-T29-I',n),st,m.department_id,@day,m.id,l.id,m.number,h.order_no,l.item_code,
    l.item_name,l.po,l.color,l.size_name,l.quantity,1,1,0,1,1,'表格验收，按原制单配码',IF(n=1,1,0),@maker,@stamp
FROM mps_order m JOIN mps_line l ON l.order_id=m.id AND l.deleted=0
JOIN trade_order h ON h.id=m.production_id AND h.deleted=0
CROSS JOIN (VALUES ROW(1,'VOID'),ROW(2,'DRAFT')) AS v(n,st)
WHERE @seed AND m.id=862812610000020 AND m.number='DEMO-P1-MPS' AND m.status='APPROVED' AND m.deleted=0
    AND l.id=862812610000021 AND l.quantity=10 AND l.item_code='DEMO-KH-04' AND l.size_name='M'
    AND m.production_data->>'$.measurements[0].position'='胸围' AND m.production_data->>'$.measurements[0].sizeCode'='M'
    AND m.production_data->>'$.measurements[0].method'='平量' AND m.production_data->>'$.measurements[0].value'=40
    AND m.production_data->>'$.measurements[0].tolerance'=1 AND JSON_LENGTH(m.production_data,'$.measurements')=1
    AND JSON_LENGTH(m.production_data,'$.materials')=2 AND JSON_LENGTH(m.production_data,'$.crafts')=1
    AND m.production_data->>'$.materials[0].materialId'='860723000000220' AND m.production_data->>'$.materials[0].singleQty'=1.3
    AND m.production_data->>'$.materials[1].materialId'='860723000000222' AND m.production_data->>'$.materials[1].singleQty'=6
    AND m.production_data->>'$.crafts[0].position'='前幅' AND m.production_data->>'$.crafts[0].instruction'='平整';

INSERT INTO finished_inspection_line (id,inspection_id,seq,source_key,kind,label,standard,tolerance,actual,
    qualified,material_id,accessory_flag,create_by,create_time)
SELECT @b+30+4*(f.id-(@b+21))+n,f.id,n,CONCAT(k,'-',n),k,label,standard_val,tol,actual_val,1,material,accessory,@maker,@stamp
FROM finished_inspection f CROSS JOIN (VALUES
    ROW(1,'SIZE','胸围 · 平量 · M','40',1,40,NULL,NULL),
    ROW(2,'MATERIAL','DEMO-ML-01 · 全棉斜纹布','大身 单耗 1.3',NULL,NULL,860723000000220,0),
    ROW(3,'MATERIAL','DEMO-FL-01 · 哑光四眼扣','门襟 单耗 6',NULL,NULL,860723000000222,1),
    ROW(4,'CRAFT','前幅','平整',NULL,NULL,NULL,NULL)) AS v(n,k,label,standard_val,tol,actual_val,material,accessory)
WHERE @seed AND f.id IN (@b+21,@b+22);

-- 两组独立闭环样衣，报价金额 (58.5+20+5)×1.1，工资金额 3×40。借样草稿不产生已借未还。
INSERT INTO sample_document (id,number,kind,status,department_id,biz_date,style_id,customer_id,quote_color,quote_size,
    labor_cost,other_cost,profit_rate,due_date,sample_type,source_id,employee_id,biz_result,remark,amount,version,create_by,create_time)
SELECT @b+base_id+n,CONCAT('DEMO-T29-S',n,grp),k,IF(n=2,'APPROVED','DRAFT'),@dev,@day,
    IF(n<=2,860723000000300,NULL),IF(n<=2,@customer,NULL),IF(n=1,'藏青',NULL),IF(n=1,'M',NULL),
    IF(n=1,20,NULL),IF(n=1,5,NULL),IF(n=1,10,NULL),IF(n IN (2,5),@day+INTERVAL 14 DAY,NULL),IF(n=2,'初样',NULL),
    IF(n BETWEEN 3 AND 7,@b+base_id+2,NULL),IF(n IN (4,5,8),@maker,NULL),IF(n=4,'返修',NULL),
    CONCAT('样衣验收组',grp),CASE n WHEN 1 THEN 91.85 WHEN 8 THEN 120 END,IF(n=2,1,0),@maker,@stamp
FROM (VALUES ROW(1,'quote'),ROW(2,'order'),ROW(3,'schedule'),ROW(4,'review'),ROW(5,'loan'),ROW(6,'progress'),
    ROW(7,'capacity'),ROW(8,'wage')) AS v(n,k)
CROSS JOIN (VALUES ROW(100,1),ROW(120,2)) AS g(base_id,grp) WHERE @seed;

INSERT INTO sample_line (id,document_id,biz_seq,material_id,spec,quantity,price,color,biz_size,employee_id,node_id,start_date,end_date,
    part,issue,suggestion,progress,hours,source_id,work_name,line_amount,create_by,create_time)
SELECT @b+base_id+10+n,@b+base_id+parent,pos,IF(parent=1,860723000000220,NULL),IF(parent=1,'150cm',NULL),
    qty,CASE parent WHEN 1 THEN 30 WHEN 8 THEN 40 END,c,s,IF(parent IN (3,6,7),@maker,NULL),IF(parent IN (3,6),@node,NULL),
    IF(parent=3,@day,NULL),IF(parent=3,@day+INTERVAL 2 DAY,NULL),IF(parent=4,'袖口',NULL),IF(parent=4,'袖口偏紧',NULL),
    IF(parent=4,'放宽 1 cm',NULL),IF(parent=6,70,NULL),IF(parent=7,6,NULL),IF(parent=8,@b+base_id+2,NULL),
    IF(parent=8,'样衣车缝',NULL),CASE parent WHEN 1 THEN 58.5 WHEN 8 THEN 120 END,@maker,@stamp
FROM (VALUES ROW(1,1,1,1.95,NULL,NULL),ROW(2,2,1,3,'藏青','M'),ROW(3,2,2,2,'焦糖','S'),ROW(4,3,1,5,NULL,NULL),
    ROW(5,4,1,NULL,NULL,NULL),ROW(6,5,1,1,'藏青','M'),ROW(7,6,1,3,NULL,NULL),ROW(8,7,1,3,NULL,NULL),
    ROW(9,8,1,3,NULL,NULL)) AS v(n,parent,pos,qty,c,s)
CROSS JOIN (VALUES ROW(100),ROW(120)) AS g(base_id) WHERE @seed;

-- 仅选择原演示采购行。为后续办理保留面料 10 米、辅料 100 粒的可送货量。
SET @inspector = (SELECT MIN(id) FROM `user` WHERE disabled_flag=0 AND deleted=0 AND TRIM(real_name)<>'' AND LOWER(user_uid) NOT LIKE 'open:%');
INSERT INTO demo_t29_guard (ok)
SELECT NOT @seed OR (@inspector IS NOT NULL AND (SELECT COUNT(*) FROM trade_order_line l JOIN trade_order h ON h.id=l.order_id
    WHERE h.deleted=0 AND h.status='APPROVED' AND h.party_id=@supplier AND h.currency_id=@currency AND COALESCE(h.adjustment_status,'')<>'PENDING'
    AND l.deleted=0 AND (h.id,h.kind,h.order_no,l.id,l.item_id,l.price) IN (
        (860724000003301,'FABRIC_PURCHASE','DEMO-FC-WMS',860724000003311,860723000000220,22),
        (860724000003302,'ACCESSORY_PURCHASE','DEMO-AC-WMS',860724000003312,860723000000222,0.3))
    AND l.quantity>=IF(l.item_id=860723000000220,13,107)+(SELECT COALESCE(SUM(r.quantity),0) FROM supply_record r
        WHERE r.purchase_id=l.id AND r.deleted=0 AND r.status IN ('DRAFT','APPROVED','POSTED')
        AND (r.kind IN ('FabricDelivery','AccessoryDelivery','Transit') OR (r.kind='Receipt' AND r.source_id IS NULL))))=2);

INSERT INTO supply_record (id,number,kind,status,department_id,biz_date,purchase_order_id,purchase_id,material_id,spec,color,unit,
    unit_cost,party_id,currency_id,batch,quantity,roll_number,supplier_no,due_date,gross_weight,net_weight,remark,create_by,create_time)
SELECT @b+200+n,CONCAT('DEMO-T29-D',n),IF(n<=2,'FabricDelivery','AccessoryDelivery'),'DRAFT',@buy,@day,l.order_id,l.id,l.item_id,
    l.spec,COALESCE(NULLIF(l.color_code,''),l.color),l.unit_name,l.price,@supplier,@currency,CONCAT('DEMO-T29-B',n),n,
    IF(n<=2,CONCAT('DEMO-T29-R',n),NULL),CONCAT('DEMO-T29-Ship',n),@day+INTERVAL 2 DAY,n*0.12,n*0.10,'送货草稿，未收货',@buyer,@stamp
FROM (VALUES ROW(1),ROW(2),ROW(3),ROW(4)) AS v(n)
JOIN trade_order_line l ON l.id=IF(n<=2,860724000003311,860724000003312) WHERE @seed;

INSERT INTO supply_record (id,number,kind,status,department_id,biz_date,source_type,source_id,purchase_order_id,purchase_id,
    material_id,spec,color,unit,unit_cost,party_id,currency_id,quantity,inspector_id,inspection_type,submitted,rejected,
    inspection_items,remark,create_by,create_time)
SELECT id+10,CONCAT('DEMO-T29-Q',id-(@b+200)),IF(kind='FabricDelivery','FabricQuality','AccessoryQuality'),'DRAFT',
    department_id,biz_date,'PURCHASE',purchase_id,purchase_order_id,purchase_id,material_id,spec,color,unit,unit_cost,
    party_id,currency_id,quantity,@inspector,'FULL',0,0,IF(kind='FabricDelivery','布面实测','四眼扣全检'),
    '采购前检，不生成收发',@buyer,@stamp
FROM supply_record WHERE @seed AND id BETWEEN @b+201 AND @b+204;

INSERT INTO supply_inspection_detail (id,inspection_id,rolls,flaws,create_by,create_time)
SELECT id+10,id,IF(kind='FabricQuality',JSON_ARRAY(JSON_OBJECT('rollNo',CONCAT('DEMO-T29-R',id-(@b+210)),
    'rollQuantity',CAST(CAST(quantity AS UNSIGNED) AS CHAR),'rollRejected','0')),JSON_ARRAY()),JSON_ARRAY(),@buyer,@stamp
FROM supply_record WHERE @seed AND id BETWEEN @b+211 AND @b+214;

INSERT INTO supply_event (id,record_id,record_version,action_name,delta,operator_id,event_time)
SELECT IF(id<=@b+204,id+30,id+24),id,0,'add',0,@buyer,@stamp FROM supply_record
WHERE @seed AND (id BETWEEN @b+201 AND @b+204 OR id BETWEEN @b+211 AND @b+214);

-- 取已过账加工入库批次和销售行，按演示来源身份唯一解析，不抄录环境自增号。
SET @lot = (SELECT l.id FROM cooperation_document d JOIN cooperation_document h ON h.id=d.source_id
    JOIN cooperation_line l ON l.document_id=d.id AND l.deleted=0
    WHERE d.kind='processin' AND d.status='POSTED' AND d.deleted=0 AND d.warehouse_id=@finished
    AND h.kind='process' AND h.deleted=0 AND h.factory_id=@factory AND l.style_id=860723000000303
    AND l.line_type='OUTPUT' AND l.po='淘宝' AND l.color='焦糖' AND l.biz_size='M' AND l.quantity=4 AND l.price=38.5);
SET @sale = (SELECT s.id FROM stock_document d JOIN stock_line s ON s.document_id=d.id AND s.deleted=0
    JOIN stock_line l ON s.lot_id=l.id AND l.deleted=0 AND l.batch='U28-C'
    WHERE d.kind='sale' AND d.status='POSTED' AND d.deleted=0 AND d.warehouse_id=@cloth AND d.customer_id=@customer
    AND d.total_quantity=3 AND d.total_amount=807 AND s.style_id=860723000000300 AND s.po='冬季现货'
    AND s.color='藏青' AND s.biz_size='S' AND s.quantity=3 AND s.price=269 AND s.amount=807);

INSERT INTO demo_t29_guard (ok)
SELECT NOT @seed OR (@lot IS NOT NULL AND @sale IS NOT NULL
    AND (SELECT SUM(delta) FROM supply_event WHERE lot_id=@lot)>=2
    AND NOT EXISTS (SELECT 1 FROM stock_line l JOIN stock_document d ON d.id=l.document_id
        WHERE d.deleted=0 AND l.deleted=0 AND ((l.source_line_id=@sale AND d.kind='salereturn' AND d.status IN ('DRAFT','APPROVED','POSTED'))
        OR (l.lot_id=@lot AND d.kind IN ('allocate','factoryreject') AND d.status IN ('DRAFT','APPROVED'))))
    AND (SELECT COUNT(*) FROM supply_record WHERE kind='Settlement' AND status='POSTED' AND deleted=0
        AND (id,number,COALESCE(party_id,factory_id),amount) IN (
            (860724000003437,'DEMO-WMS-ST-01',@supplier,1100),(860724000003439,'DEMO-WMS-ST-02',@factory,98.8)))=2
    AND (SELECT COALESCE(SUM(amount),0) FROM supply_record WHERE kind='Payment' AND status IN ('DRAFT','APPROVED','POSTED')
        AND deleted=0 AND source_id=860724000003437)=700
    AND NOT EXISTS (SELECT 1 FROM supply_record WHERE kind='Payment' AND status IN ('DRAFT','APPROVED','POSTED')
        AND deleted=0 AND source_id=860724000003439));

-- 三对单据各一张作废、一张草稿，不写库存事件。
INSERT INTO stock_document (id,number,kind,status,department_id,biz_date,warehouse_id,factory_id,customer_id,reason,
    total_quantity,total_amount,version,create_by,create_time)
SELECT @b+300+n,CONCAT('DEMO-T29-K',n),k,IF(MOD(n,2)=1,'VOID','DRAFT'),@buy,@day,IF(n<=4,@finished,@cloth),
    IF(n<=2,@factory,NULL),IF(n>2,@customer,NULL),'成品表格验收',1,IF(n>4,269,NULL),MOD(n,2),@buyer,@stamp
FROM (VALUES ROW(1,'factoryreject'),ROW(2,'factoryreject'),ROW(3,'allocate'),ROW(4,'allocate'),
    ROW(5,'salereturn'),ROW(6,'salereturn')) AS v(n,k) WHERE @seed;

INSERT INTO stock_line (id,document_id,biz_seq,lot_id,source_line_id,style_id,sku_id,bin_id,mps_line_id,po,color,biz_size,unit,
    quantity,price,amount,create_by,create_time)
SELECT d.id+10,d.id,1,l.id,NULL,l.style_id,l.sku_id,l.bin_id,l.mps_line_id,l.po,l.color,l.biz_size,'件',1,NULL,NULL,@buyer,@stamp
FROM stock_document d JOIN cooperation_line l ON l.id=@lot WHERE @seed AND d.id BETWEEN @b+301 AND @b+304
UNION ALL
SELECT d.id+10,d.id,1,l.lot_id,l.id,l.style_id,l.sku_id,l.bin_id,l.mps_line_id,l.po,l.color,l.biz_size,l.unit,1,l.price,l.price,@buyer,@stamp
FROM stock_document d JOIN stock_line l ON l.id=@sale WHERE @seed AND d.id BETWEEN @b+305 AND @b+306;

-- 4 张历史调账与 4 笔台账事件，收付只生成草稿。4 张对账单使用历史作废状态，不占用旧销售和结算额度。
INSERT INTO finance_document (id,number,kind,status,department_id,biz_date,partner_type,partner_id,currency_id,currency_code,
    exchange_rate,account_id,receipt_no,remark,total_amount,base_amount,approve_time,post_time,version,create_by,create_time,update_by,update_time)
SELECT @b+400+n,CONCAT('DEMO-T29-F',LPAD(n,2,'0')),k,
    CASE WHEN n<=4 THEN 'POSTED' WHEN n>=15 THEN 'VOID' ELSE 'DRAFT' END,@buy,@day,party,partner,@currency,'DEMO-CNY',1,
    IF(n BETWEEN 5 AND 10,@account,NULL),IF(n BETWEEN 5 AND 10,CONCAT('DEMO-T29-REF',n),NULL),
    '表格验收演示',amt,amt,IF(n<=4,@stamp+INTERVAL 1 MINUTE,NULL),IF(n<=4,@stamp+INTERVAL 2 MINUTE,NULL),
    CASE WHEN n<=4 THEN 2 WHEN n>=15 THEN 1 ELSE 0 END,@buyer,@stamp,@buyer,@stamp+INTERVAL 2 MINUTE
FROM (VALUES
    ROW(1,'payableadjust','SUPPLIER',@supplier,110),ROW(2,'payableadjust','SUPPLIER',@supplier,120),
    ROW(3,'receivableadjust','CUSTOMER',@customer,210),ROW(4,'receivableadjust','CUSTOMER',@customer,220),
    ROW(5,'payout','SUPPLIER',@supplier,10),ROW(6,'payout','SUPPLIER',@supplier,20),
    ROW(7,'receipt','CUSTOMER',@customer,30),ROW(8,'receipt','CUSTOMER',@customer,40),
    ROW(9,'advance','CUSTOMER',@customer,50),ROW(10,'advance','CUSTOMER',@customer,60),
    ROW(11,'payableopening','SUPPLIER',@supplier,130),ROW(12,'payableopening','FACTORY',@factory,140),
    ROW(13,'receivableopening','CUSTOMER',@customer,230),ROW(14,'receivableopening','CUSTOMER',860724000002030,240),
    ROW(15,'payablestatement','SUPPLIER',@supplier,400),ROW(16,'payablestatement','FACTORY',@factory,98.8),
    ROW(17,'receivablestatement','CUSTOMER',@customer,807),ROW(18,'receivablestatement','CUSTOMER',@customer,807)
) AS v(n,k,party,partner,amt) WHERE @seed;

INSERT INTO finance_line (id,document_id,seq,source_type,source_id,subject_id,amount,reason,create_by,create_time)
SELECT id+30,id,1,CASE kind WHEN 'payout' THEN 'payableadjust' WHEN 'receipt' THEN 'receivableadjust'
    WHEN 'payablestatement' THEN 'SUPPLY' WHEN 'receivablestatement' THEN 'SALE' END,
    CASE WHEN id BETWEEN @b+405 AND @b+408 THEN id-4 WHEN id=@b+415 THEN 860724000003437
    WHEN id=@b+416 THEN 860724000003439 WHEN id IN (@b+417,@b+418) THEN @sale END,
    IF(partner_type='CUSTOMER',@receivable,@payable),total_amount,'演示运费及往来',@buyer,@stamp
FROM finance_document WHERE @seed AND id BETWEEN @b+401 AND @b+418;

INSERT INTO finance_entry (id,document_id,event_type,amount,base_amount,create_by,create_time)
SELECT id+60,id,'POSTED',total_amount,base_amount,@buyer,post_time FROM finance_document
WHERE @seed AND id BETWEEN @b+401 AND @b+404 AND status='POSTED';

-- 首跑和复跑都核对各表精确号段、归属、数量。已有完整组不重建，也不回写用户后续办理状态。
INSERT INTO demo_t29_guard (ok)
SELECT (SELECT COUNT(*) FROM basic_warehouse_rule WHERE id BETWEEN @b+1 AND @b+2
        AND create_by=@maker AND name LIKE 'DEMO-T29-%' AND disabled_flag=1)=2
    AND (SELECT COUNT(*) FROM trade_order_task WHERE id BETWEEN @b+11 AND @b+12
        AND create_by=@maker AND number=CONCAT('DEMO-T29-T',id-(@b+10)) AND production_id=862812610000001)=2
    AND (SELECT COUNT(*) FROM finished_inspection WHERE id BETWEEN @b+21 AND @b+22
        AND create_by=@maker AND number=CONCAT('DEMO-T29-I',id-(@b+20)) AND mps_line_id=862812610000021)=2
    AND (SELECT COUNT(*) FROM finished_inspection_line WHERE id BETWEEN @b+31 AND @b+38
        AND create_by=@maker AND inspection_id=@b+21+FLOOR((id-(@b+31))/4))=8
    AND (SELECT COUNT(*) FROM sample_document WHERE id BETWEEN @b+101 AND @b+128
        AND create_by=@maker AND MOD(id-@b,20) BETWEEN 1 AND 8 AND number=CONCAT('DEMO-T29-S',MOD(id-@b,20),IF(id<=@b+108,1,2)))=16
    AND (SELECT COUNT(*) FROM sample_line WHERE id BETWEEN @b+111 AND @b+139
        AND create_by=@maker AND MOD(id-@b,20) BETWEEN 11 AND 19 AND document_id=id-IF(MOD(id-@b,20)<=12,10,11))=18
    AND (SELECT COUNT(*) FROM supply_record WHERE id BETWEEN @b+201 AND @b+214
        AND create_by=@buyer AND MOD(id-@b,10) BETWEEN 1 AND 4 AND number=CONCAT(IF(id<=@b+204,'DEMO-T29-D','DEMO-T29-Q'),MOD(id-@b,10)))=8
    AND (SELECT COUNT(*) FROM supply_inspection_detail WHERE id BETWEEN @b+221 AND @b+224
        AND create_by=@buyer AND inspection_id=id-10)=4
    AND (SELECT COUNT(*) FROM supply_event WHERE id BETWEEN @b+231 AND @b+238
        AND operator_id=@buyer AND record_id=id-IF(id<=@b+234,30,24) AND delta=0 AND action_name='add')=8
    AND (SELECT COUNT(*) FROM stock_document WHERE id BETWEEN @b+301 AND @b+306
        AND create_by=@buyer AND number=CONCAT('DEMO-T29-K',id-(@b+300)))=6
    AND (SELECT COUNT(*) FROM stock_line WHERE id BETWEEN @b+311 AND @b+316
        AND create_by=@buyer AND document_id=id-10)=6
    AND (SELECT COUNT(*) FROM finance_document WHERE id BETWEEN @b+401 AND @b+418
        AND create_by=@buyer AND number=CONCAT('DEMO-T29-F',LPAD(id-(@b+400),2,'0')))=18
    AND (SELECT COUNT(*) FROM finance_line WHERE id BETWEEN @b+431 AND @b+448
        AND create_by=@buyer AND document_id=id-30)=18
    AND (SELECT COUNT(*) FROM finance_entry WHERE id BETWEEN @b+461 AND @b+464
        AND create_by=@buyer AND document_id=id-60 AND event_type='POSTED' AND amount=base_amount AND amount>0)=4;

COMMIT;
DROP TEMPORARY TABLE demo_t29_guard;
SELECT IF(@seed,'已新增 120 行','已保留 120 行') AS demo_t29;
