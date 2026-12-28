-- V20261228.42 业务菜单分组，依赖 .41。仅限未改动以下原位置的菜单，保留页面、功能点和授权。
-- 同一会话、严格模式，备份并暂停菜单及授权修改后执行。遇错即停，在本连接回滚，禁止强制继续。
START TRANSACTION;
-- 每行依次为菜单编码、类型、原父编码、原顺序、新父编码、新顺序。
SET @nav42_map = '[
  ["MATERIAL_OVERAGE_CONTROL",2,"ARCHIVE_ROOT",35,"ARCHIVE_ROOT",40],
  ["PARTNER_FACTORY",2,"PARTNER_ROOT",30,"ARCHIVE_ROOT",50],
  ["CUSTOMER_ARCHIVE",2,"PARTNER_ROOT",10,"ARCHIVE_ROOT",60],
  ["PARTNER_SUPPLIER",2,"PARTNER_ROOT",50,"ARCHIVE_ROOT",70],
  ["PARTNER_ROOT",1,"ARCHIVE_ROOT",70,"ARCHIVE_ROOT",80],
  ["BASIC_ROOT",1,"ARCHIVE_ROOT",40,"ARCHIVE_ROOT",90],
  ["PRODUCT_ROOT",1,"ARCHIVE_ROOT",50,"ARCHIVE_ROOT",100],
  ["ARCHIVE_PROCESS_ROOT",1,"ARCHIVE_ROOT",60,"ARCHIVE_ROOT",110],
  ["SUPPLY_WAREHOUSE_ROOT",1,"ARCHIVE_ROOT",80,"ARCHIVE_ROOT",120],
  ["PARTNER_FACTORY_CATEGORY",2,"PARTNER_ROOT",20,"PARTNER_ROOT",10],
  ["PARTNER_SUPPLIER_CATEGORY",2,"PARTNER_ROOT",40,"PARTNER_ROOT",20],
  ["PARTNER_SUPPLIER_ADDRESS",2,"PARTNER_ROOT",60,"PARTNER_ROOT",30],
  ["BASIC_WAREHOUSE",2,"BASIC_ROOT",8,"BASIC_ROOT",40],
  ["BASIC_WAREHOUSE_RULE",2,"BASIC_ROOT",9,"BASIC_ROOT",50],
  ["PRODUCT_ITEM_ROUTE",2,"BASIC_ROOT",140,"BASIC_ROOT",60],
  ["BASIC_COUNTRY",2,"BASIC_ROOT",50,"BASIC_ROOT",70],
  ["BASIC_TRANSPORT",2,"BASIC_ROOT",100,"BASIC_ROOT",80],
  ["BASIC_BANK_ACCOUNT",2,"BASIC_ROOT",80,"BASIC_ROOT",90],
  ["BASIC_COMPANY",2,"BASIC_ROOT",70,"BASIC_ROOT",100],
  ["BASIC_CURRENCY",2,"BASIC_ROOT",60,"BASIC_ROOT",110],
  ["MATERIAL_CONVERSION",2,"BASIC_ROOT",40,"BASIC_ROOT",120],
  ["BASIC_COVENANT",2,"BASIC_ROOT",90,"BASIC_ROOT",130],
  ["BASIC_DELIVERY_ADDRESS",2,"BASIC_ROOT",110,"BASIC_ROOT",140],
  ["BASIC_DELIVERY_CATEGORY",2,"BASIC_ROOT",120,"BASIC_ROOT",150],
  ["BASIC_DELIVERY_COMPANY",2,"BASIC_ROOT",130,"BASIC_ROOT",160],
  ["PRODUCT_SUIT_PART",2,"PRODUCT_ROOT",60,"PRODUCT_ROOT",50],
  ["PRODUCT_SIZE_PART",2,"PRODUCT_ROOT",70,"PRODUCT_ROOT",60],
  ["PRODUCT_STANDARD",2,"PRODUCT_ROOT",50,"PRODUCT_ROOT",70],
  ["SAMPLE_QUOTE",2,"ORDER_ROOT",50,"DEVELOPMENT_ROOT",10],
  ["SAMPLE_ORDER",2,"ORDER_ROOT",60,"SAMPLE_ROOT",10],
  ["SAMPLE_SCHEDULE",2,"ORDER_ROOT",70,"SAMPLE_ROOT",20],
  ["SAMPLE_REVIEW",2,"ORDER_ROOT",80,"SAMPLE_ROOT",30],
  ["SAMPLE_LOAN",2,"ORDER_ROOT",90,"SAMPLE_ROOT",40],
  ["SAMPLE_PROGRESS",2,"ORDER_ROOT",100,"SAMPLE_ROOT",50],
  ["SAMPLE_CAPACITY",2,"ORDER_ROOT",110,"SAMPLE_ROOT",60],
  ["SAMPLE_WAGE",2,"SUPPLY_SETTLEMENT_ROOT",120,"SAMPLE_ROOT",70],
  ["SALES_ORDER",2,"ORDER_ROOT",5,"ORDER_ROOT",10],
  ["PRODUCTION_ORDER",2,"ORDER_ROOT",10,"ORDER_PRODUCTION_ROOT",10],
  ["MATERIAL_PLAN",2,"ORDER_ROOT",20,"ORDER_PRODUCTION_ROOT",20],
  ["SUPPLY_BOM",2,"ORDER_ROOT",30,"ORDER_PRODUCTION_ROOT",30],
  ["SUPPLY_SUBSTITUTE",2,"ORDER_ROOT",40,"ORDER_PRODUCTION_ROOT",40],
  ["SUPPLY_FABRIC_DELIVERY",2,"SUPPLY_RECEIPT_ROOT",5,"MATERIAL_FABRIC_ROOT",30],
  ["STOCK_ROLL",2,"MATERIAL_STOCK_ROOT",130,"MATERIAL_FABRIC_ROOT",40],
  ["SUPPLY_ACCESSORY_DELIVERY",2,"SUPPLY_RECEIPT_ROOT",6,"MATERIAL_ACCESSORY_ROOT",30],
  ["SUPPLY_INBOUND",2,"SUPPLY_RECEIPT_ROOT",30,"SUPPLY_RECEIPT_ROOT",20],
  ["SUPPLY_REJECT",2,"SUPPLY_RECEIPT_ROOT",40,"SUPPLY_RECEIPT_ROOT",30],
  ["SUPPLY_RETURN",2,"SUPPLY_RECEIPT_ROOT",50,"SUPPLY_RECEIPT_ROOT",40],
  ["STOCK_SUMMARY",2,"MATERIAL_STOCK_ROOT",160,"MATERIAL_STOCK_ROOT",20],
  ["STOCK_REPORT",2,"MATERIAL_STOCK_ROOT",170,"MATERIAL_STOCK_ROOT",30],
  ["STOCK_WARNING",2,"MATERIAL_STOCK_ROOT",180,"MATERIAL_STOCK_ROOT",40],
  ["STOCK_SAFETY",2,"MATERIAL_STOCK_ROOT",140,"MATERIAL_STOCK_ROOT",50],
  ["SUPPLY_HOLD",2,"MATERIAL_STOCK_ROOT",20,"MATERIAL_STOCK_ROOT",60],
  ["SUPPLY_TRANSIT",2,"MATERIAL_STOCK_ROOT",30,"MATERIAL_STOCK_ROOT",70],
  ["SUPPLY_ISSUE",2,"MATERIAL_STOCK_ROOT",40,"MATERIAL_STOCK_ROOT",80],
  ["SUPPLY_EXTRA",2,"MATERIAL_STOCK_ROOT",50,"MATERIAL_STOCK_ROOT",90],
  ["SUPPLY_REFUND",2,"MATERIAL_STOCK_ROOT",60,"MATERIAL_STOCK_ROOT",100],
  ["STOCK_TRANSFER",2,"MATERIAL_STOCK_ROOT",70,"MATERIAL_STOCK_ROOT",110],
  ["STOCK_COUNT",2,"MATERIAL_STOCK_ROOT",80,"MATERIAL_STOCK_ROOT",120],
  ["STOCK_ADJUST",2,"MATERIAL_STOCK_ROOT",90,"MATERIAL_STOCK_ROOT",130],
  ["STOCK_OTHERIN",2,"MATERIAL_STOCK_ROOT",100,"MATERIAL_STOCK_ROOT",140],
  ["STOCK_OTHEROUT",2,"MATERIAL_STOCK_ROOT",110,"MATERIAL_STOCK_ROOT",150],
  ["SUPPLY_FABRIC_QUALITY",2,"SUPPLY_RECEIPT_ROOT",21,"QUALITY_INSPECTION_ROOT",10],
  ["SUPPLY_ACCESSORY_QUALITY",2,"SUPPLY_RECEIPT_ROOT",22,"QUALITY_INSPECTION_ROOT",20],
  ["SUPPLY_QUALITY",2,"SUPPLY_RECEIPT_ROOT",20,"QUALITY_INSPECTION_ROOT",30],
  ["PRODUCT_BARCODE",2,"PRODUCT_ROOT",90,"FINISHED_BARCODE_ROOT",10],
  ["STOCK_SELFIN",2,"MATERIAL_STOCK_ROOT",99,"FINISHED_IN_ROOT",10],
  ["STOCK_FACTORYREJECT",2,"MATERIAL_STOCK_ROOT",115,"FINISHED_IN_ROOT",20],
  ["STOCK_ALLOCATE",2,"MATERIAL_STOCK_ROOT",119,"FINISHED_OUT_ROOT",10],
  ["STOCK_SALE",2,"MATERIAL_STOCK_ROOT",120,"FINISHED_OUT_ROOT",20],
  ["STOCK_SALERETURN",2,"MATERIAL_STOCK_ROOT",121,"FINISHED_OUT_ROOT",30],
  ["STOCK_FINISHED",2,"MATERIAL_STOCK_ROOT",150,"FINISHED_STOCK_ROOT",10],
  ["STOCK_MONTH",2,"MATERIAL_STOCK_ROOT",175,"FINISHED_STOCK_ROOT",20],
  ["PRODUCT_PRICE",2,"PRODUCT_ROOT",100,"SUPPLY_SETTLEMENT_ROOT",10],
  ["SUPPLY_SUBJECT",2,"SUPPLY_SETTLEMENT_ROOT",10,"SUPPLY_SETTLEMENT_ROOT",40],
  ["FINANCE_PAYABLEOPENING",2,"SUPPLY_SETTLEMENT_ROOT",40,"FINANCE_PAYABLE_ROOT",10],
  ["FINANCE_PAYABLEADJUST",2,"SUPPLY_SETTLEMENT_ROOT",50,"FINANCE_PAYABLE_ROOT",20],
  ["FINANCE_PAYABLEEXPENSE",2,"SUPPLY_SETTLEMENT_ROOT",60,"FINANCE_PAYABLE_ROOT",30],
  ["SUPPLY_SETTLEMENT",2,"SUPPLY_SETTLEMENT_ROOT",20,"FINANCE_PAYABLE_ROOT",40],
  ["FINANCE_PAYABLESTATEMENT",2,"SUPPLY_SETTLEMENT_ROOT",61,"FINANCE_PAYABLE_ROOT",50],
  ["FINANCE_PAYOUT",2,"SUPPLY_SETTLEMENT_ROOT",62,"FINANCE_PAYABLE_ROOT",60],
  ["SUPPLY_PAYMENT",2,"SUPPLY_SETTLEMENT_ROOT",30,"FINANCE_PAYABLE_ROOT",70],
  ["FINANCE_RECEIVABLEOPENING",2,"SUPPLY_SETTLEMENT_ROOT",70,"FINANCE_RECEIVABLE_ROOT",10],
  ["FINANCE_ADVANCE",2,"SUPPLY_SETTLEMENT_ROOT",80,"FINANCE_RECEIVABLE_ROOT",20],
  ["FINANCE_RECEIVABLEADJUST",2,"SUPPLY_SETTLEMENT_ROOT",90,"FINANCE_RECEIVABLE_ROOT",30],
  ["FINANCE_RECEIVABLESTATEMENT",2,"SUPPLY_SETTLEMENT_ROOT",91,"FINANCE_RECEIVABLE_ROOT",40],
  ["FINANCE_RECEIPT",2,"SUPPLY_SETTLEMENT_ROOT",92,"FINANCE_RECEIVABLE_ROOT",50]
]';

-- 先锁定菜单，原始位置、父目录、新目录编码及待分配主键均须匹配。
SELECT id FROM menu WHERE menu_type IN (1,2) ORDER BY id FOR UPDATE;
SET @nav42_base = (SELECT COALESCE(MAX(id),0) FROM menu);
SET @nav42_ok = (
    (SELECT COUNT(*)=86 AND COUNT(DISTINCT x.code)=86
     FROM JSON_TABLE(@nav42_map, '$[*]' COLUMNS (
        code VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[0]',
        kind INT PATH '$[1]',
        before_parent VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[2]',
        before_sort INT PATH '$[3]',
        target_parent VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[4]',
        target_sort INT PATH '$[5]'
    )) x
     JOIN menu a ON a.menu_no=x.code AND a.menu_type=x.kind AND a.deleted=0
     JOIN menu p ON p.id=a.parent_id AND p.menu_no=x.before_parent AND p.menu_type=1 AND p.deleted=0
     WHERE a.sort=x.before_sort)
    AND (SELECT COUNT(*)=86 FROM menu a JOIN JSON_TABLE(@nav42_map, '$[*]' COLUMNS (
        code VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[0]',
        kind INT PATH '$[1]',
        before_parent VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[2]',
        before_sort INT PATH '$[3]',
        target_parent VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[4]',
        target_sort INT PATH '$[5]'
    )) x
         ON a.menu_no=x.code WHERE a.deleted=0)
    AND (SELECT COUNT(*)=10 AND COUNT(DISTINCT menu_no)=10
         FROM menu WHERE menu_no IN ('ARCHIVE_ROOT','BASIC_ROOT','MATERIAL_ACCESSORY_ROOT','MATERIAL_FABRIC_ROOT','MATERIAL_STOCK_ROOT','ORDER_ROOT','PARTNER_ROOT','PRODUCT_ROOT','SUPPLY_RECEIPT_ROOT','SUPPLY_SETTLEMENT_ROOT')
         AND deleted=0 AND menu_type=1 AND visible_flag=1 AND disabled_flag=0)
    AND NOT EXISTS (SELECT 1 FROM menu WHERE menu_no IN ('DEVELOPMENT_ROOT','SAMPLE_ROOT','ORDER_PRODUCTION_ROOT','QUALITY_ROOT','QUALITY_INSPECTION_ROOT','FINISHED_ROOT','FINISHED_BARCODE_ROOT','FINISHED_IN_ROOT','FINISHED_OUT_ROOT','FINISHED_STOCK_ROOT','FINANCE_PAYABLE_ROOT','FINANCE_RECEIVABLE_ROOT'))
    AND NOT EXISTS (SELECT 1 FROM menu WHERE parent_id BETWEEN @nav42_base+1 AND @nav42_base+12
                    OR context_menu_id BETWEEN @nav42_base+1 AND @nav42_base+12)
    AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id BETWEEN @nav42_base+1 AND @nav42_base+12)
    AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id BETWEEN @nav42_base+1 AND @nav42_base+12)
);
-- 冲突或重放时主键为空，首条新增即失败，后面的移动语句另有保护。
SET @menu_id = IF(@nav42_ok, @nav42_base, NULL);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'DEVELOPMENT_ROOT','研发管理',1,0,15,'ExperimentOutlined',1,1,1);
SET @nav42_development_root = (SELECT id FROM menu WHERE menu_no='DEVELOPMENT_ROOT' AND menu_type=1 AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SAMPLE_ROOT','样品管理',1,@nav42_development_root,20,'SkinOutlined',1,1,1);
SET @nav42_order_root = (SELECT id FROM menu WHERE menu_no='ORDER_ROOT' AND menu_type=1 AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'ORDER_PRODUCTION_ROOT','生产订单',1,@nav42_order_root,20,'ProfileOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'QUALITY_ROOT','品质管理',1,0,46,'SafetyCertificateOutlined',1,1,1);
SET @nav42_quality_root = (SELECT id FROM menu WHERE menu_no='QUALITY_ROOT' AND menu_type=1 AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'QUALITY_INSPECTION_ROOT','检验管理',1,@nav42_quality_root,10,'FileSearchOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINISHED_ROOT','成品管理',1,0,47,'ShoppingOutlined',1,1,1);
SET @nav42_finished_root = (SELECT id FROM menu WHERE menu_no='FINISHED_ROOT' AND menu_type=1 AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINISHED_BARCODE_ROOT','成品条码',1,@nav42_finished_root,10,'BarcodeOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINISHED_IN_ROOT','成品入库',1,@nav42_finished_root,20,'ImportOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINISHED_OUT_ROOT','成品出库',1,@nav42_finished_root,30,'ExportOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINISHED_STOCK_ROOT','成品库存',1,@nav42_finished_root,40,'DatabaseOutlined',1,1,1);
SET @nav42_supply_settlement_root = (SELECT id FROM menu WHERE menu_no='SUPPLY_SETTLEMENT_ROOT' AND menu_type=1 AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_PAYABLE_ROOT','应付管理',1,@nav42_supply_settlement_root,20,'PayCircleOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_RECEIVABLE_ROOT','应收管理',1,@nav42_supply_settlement_root,30,'AccountBookOutlined',1,1,1);

-- 仅变更 86 个目录和页面的位置，操作点始终跟随原页面。
UPDATE menu a
JOIN JSON_TABLE(@nav42_map, '$[*]' COLUMNS (
        code VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[0]',
        kind INT PATH '$[1]',
        before_parent VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[2]',
        before_sort INT PATH '$[3]',
        target_parent VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[4]',
        target_sort INT PATH '$[5]'
    )) x ON a.menu_no=x.code AND a.menu_type=x.kind
JOIN menu p ON p.menu_no=x.target_parent AND p.menu_type=1 AND p.deleted=0 AND p.visible_flag=1 AND p.disabled_flag=0
SET a.parent_id=p.id, a.sort=x.target_sort
WHERE @nav42_ok=1 AND a.deleted=0;
SET @nav42_moved=ROW_COUNT();
-- 有缺项、移动行数异常或新位置与其他目录/页面重名重序时，标量子查询返回多行，阻止提交。
SET @nav42_verified = (SELECT 1 UNION ALL SELECT 0 WHERE
    @nav42_moved<>86 OR
    (SELECT COUNT(*) FROM menu a JOIN JSON_TABLE(@nav42_map, '$[*]' COLUMNS (
        code VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[0]',
        kind INT PATH '$[1]',
        before_parent VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[2]',
        before_sort INT PATH '$[3]',
        target_parent VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[4]',
        target_sort INT PATH '$[5]'
    )) x ON a.menu_no=x.code AND a.menu_type=x.kind
     JOIN menu p ON a.parent_id=p.id AND p.menu_no=x.target_parent
     WHERE a.deleted=0 AND a.sort=x.target_sort)<>86 OR
    EXISTS (SELECT 1 FROM menu a JOIN menu b
            ON a.id<>b.id AND a.parent_id=b.parent_id AND (a.sort=b.sort OR a.menu_name=b.menu_name)
            WHERE a.deleted=0 AND b.deleted=0 AND a.menu_type IN (1,2) AND b.menu_type IN (1,2)
              AND (a.id BETWEEN @nav42_base+1 AND @nav42_base+12
                   OR a.menu_no IN (SELECT code FROM JSON_TABLE(@nav42_map, '$[*]' COLUMNS (
        code VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[0]',
        kind INT PATH '$[1]',
        before_parent VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[2]',
        before_sort INT PATH '$[3]',
        target_parent VARCHAR(50) COLLATE utf8mb4_0900_as_cs PATH '$[4]',
        target_sort INT PATH '$[5]'
    )) m)))
);
SELECT @nav42_moved AS moved_nodes, 86 AS expected_nodes;
COMMIT;
