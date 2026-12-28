-- P1 追加：套装子款自动下达。仅在停写、已备份的 di_plus_p1ext 副本执行，MySQL 8.4 逐句遇错即停并回滚。
-- 依赖 demo.sql、.86 和 .87。首次增加 53 行，仅准备专属档案及生产草稿，禁止在这里修改公司开关、审核或生成制单。
-- 保留 862812870000001~862812870000206。既有演示款所有 SKU 均停用，保留其原状，按真实配码对照独立派生。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_ext_guard (
    ok tinyint unsigned NOT NULL,
    CONSTRAINT chk_demo_ext_seed CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;

START TRANSACTION;
SET @b = 862812870000000;
SET @src = 860723000000299;
SET @shift = @b-@src;
SET @stamp = NOW();
SET @db_ok = CAST(DATABASE() AS BINARY)=CAST('di_plus_p1ext' AS BINARY);
SET @done = EXISTS (SELECT 1 FROM customer_archive WHERE id=@b+7 AND code='DEMO-EXT-CU')
    AND (SELECT COUNT(*) FROM product_item WHERE (id,code) IN (
        (@b+1,'DEMO-EXT-01'),(@b+2,'DEMO-EXT-02'),(@b+3,'DEMO-EXT-SET')))=3
    AND (SELECT COUNT(*) FROM trade_order WHERE kind='PRODUCTION_ORDER' AND (id,order_no) IN (
        (@b+101,'DEMO-EXT-BASE'),(@b+102,'DEMO-EXT-CODE'),(@b+103,'DEMO-EXT-SEQ'),
        (@b+104,'DEMO-EXT-OFF'),(@b+105,'DEMO-EXT-FAIL')))=5;

-- 仅借用原演示部门、停用演示建档人、公司和关闭按子款功能的对照客户。先验证公司默认配置为空。
SET @ref = (SELECT t.id FROM trade_order t
    JOIN customer_archive c ON c.id=t.party_id AND c.code='DEMO-CU-02' AND c.is_sub_gen_mps=0 AND c.status=1 AND c.deleted=0
    JOIN `user` u ON u.id=t.create_by AND u.username='demo.archive.1' AND u.disabled_flag=1
        AND u.administrator_flag=0 AND u.deleted=0 AND u.department_id=t.department_id
    WHERE t.order_no='DEMO-MO-WMS' AND t.kind='PRODUCTION_ORDER' AND t.deleted=0);
SET @ready = @ref IS NOT NULL
    AND EXISTS (SELECT 1 FROM business_automation WHERE id=1 AND version=1 AND JSON_LENGTH(settings)=0)
    AND (SELECT COUNT(*) FROM product_item WHERE owner_set_id IS NULL AND disabled_flag=0 AND deleted=0
        AND (id,code,set_flag) IN ((@src+1,'DEMO-KH-01',0),(@src+2,'DEMO-KH-02',0),(@src+3,'DEMO-KH-03',1)))=3
    AND (SELECT COUNT(*) FROM product_item_brand WHERE item_id BETWEEN @src+1 AND @src+3
        AND brand_id=860723000000110 AND primary_flag=1 AND deleted=0)=3
    AND (SELECT COUNT(*) FROM product_set_part WHERE set_item_id=@src+3 AND deleted=0
        AND (id,child_item_id,primary_flag,sort_order) IN ((@src+91,@src+1,1,1),(@src+92,@src+2,0,2)))=2
    AND (SELECT COUNT(*) FROM product_set_sku x JOIN product_sku s ON s.id=x.set_sku_id AND s.item_id=@src+3
        JOIN product_set_part p ON p.id=x.part_id AND p.set_item_id=s.item_id AND p.deleted=0
        JOIN product_sku c ON c.id=x.child_sku_id AND c.item_id=p.child_item_id
        JOIN product_item_size z ON z.id=s.item_size_id AND z.item_id=s.item_id
        JOIN product_item_size v ON v.id=c.item_size_id AND v.item_id=c.item_id AND v.code=z.code
        WHERE x.deleted=0 AND s.deleted=0 AND c.deleted=0 AND x.id BETWEEN @src+101 AND @src+106
            AND s.id BETWEEN @src+73 AND @src+75 AND c.id IN (@src+61,@src+62,@src+63,@src+67,@src+68,@src+69))=6;
SET @clear = NOT EXISTS (SELECT 1 FROM customer_archive WHERE id=@b+7 OR code='DEMO-EXT-CU' OR name='DEMO · 云杉套装客户')
    AND NOT EXISTS (SELECT 1 FROM customer_brand WHERE id=@b+8 OR customer_id=@b+7)
    AND NOT EXISTS (SELECT 1 FROM product_item_customer WHERE id=@b+9 OR customer_id=@b+7 OR item_id BETWEEN @b+1 AND @b+3)
    AND NOT EXISTS (SELECT 1 FROM product_item WHERE id BETWEEN @b+1 AND @b+3 OR code IN ('DEMO-EXT-01','DEMO-EXT-02','DEMO-EXT-SET'))
    AND NOT EXISTS (SELECT 1 FROM product_item_brand WHERE id BETWEEN @b+11 AND @b+13 OR item_id BETWEEN @b+1 AND @b+3)
    AND NOT EXISTS (SELECT 1 FROM product_item_color WHERE id IN (@b+21,@b+24,@b+27) OR item_id BETWEEN @b+1 AND @b+3)
    AND NOT EXISTS (SELECT 1 FROM product_item_size WHERE id BETWEEN @b+41 AND @b+49 OR item_id BETWEEN @b+1 AND @b+3)
    AND NOT EXISTS (SELECT 1 FROM product_sku WHERE id BETWEEN @b+61 AND @b+75 OR item_id BETWEEN @b+1 AND @b+3
        OR barcode LIKE 'DEMO-EXT-%')
    AND NOT EXISTS (SELECT 1 FROM product_set_part WHERE id IN (@b+91,@b+92) OR set_item_id=@b+3)
    AND NOT EXISTS (SELECT 1 FROM product_set_sku WHERE id BETWEEN @b+201 AND @b+206 OR part_id IN (@b+91,@b+92)
        OR set_sku_id BETWEEN @b+73 AND @b+75)
    AND NOT EXISTS (SELECT 1 FROM trade_order WHERE id BETWEEN @b+101 AND @b+105 OR order_no LIKE 'DEMO-EXT-%')
    AND NOT EXISTS (SELECT 1 FROM trade_order_line WHERE id BETWEEN @b+111 AND @b+120 OR order_id BETWEEN @b+101 AND @b+105)
    AND NOT EXISTS (SELECT 1 FROM mps_order WHERE production_id BETWEEN @b+101 AND @b+105);
SET @seed = @db_ok AND @ready AND @clear;
INSERT INTO demo_ext_guard (ok) VALUES (@db_ok AND (@done OR @seed));

-- 新客户仅使用客户档案自身的按子款开关。公司配置必须经管理端授权变更。
INSERT INTO customer_archive(id,code,name,historical_name,is_sub_gen_mps,status,create_by,create_time)
SELECT @b+7,'DEMO-EXT-CU','DEMO · 云杉套装客户','DEMO · 云杉套装客户',1,1,t.create_by,@stamp
FROM trade_order t WHERE @seed AND t.id=@ref;

INSERT INTO product_item(id,code,name,category_id,style_id,unit_id,product_year,season_id,series_id,
    gender_id,wave_id,fabric_series_id,sample_stage_id,size_group_id,tag_price,out_price,cost_price,
    set_flag,department_id,create_by,create_time)
SELECT @b+r.n,r.new_code,r.new_name,i.category_id,i.style_id,i.unit_id,i.product_year,i.season_id,i.series_id,
    i.gender_id,i.wave_id,i.fabric_series_id,i.sample_stage_id,i.size_group_id,i.tag_price,i.out_price,i.cost_price,
    i.set_flag,t.department_id,t.create_by,@stamp
FROM product_item i JOIN trade_order t ON t.id=@ref
JOIN (VALUES ROW(1,'DEMO-EXT-01','DEMO · 云杉夹克'),ROW(2,'DEMO-EXT-02','DEMO · 云杉工装裤'),
    ROW(3,'DEMO-EXT-SET','DEMO · 云杉三件套')) AS r(n,new_code,new_name) ON i.id=@src+r.n
WHERE @seed;

INSERT INTO product_item_brand(id,item_id,brand_id,primary_flag,create_by,create_time)
SELECT i.id+10,i.id,b.brand_id,1,i.create_by,@stamp
FROM product_item i JOIN product_item_brand b ON i.id=b.item_id+@shift AND b.primary_flag=1 AND b.deleted=0
WHERE @seed AND i.id BETWEEN @b+1 AND @b+3;

INSERT INTO customer_brand(id,customer_id,brand_id,sort_order,create_by,create_time)
SELECT @b+8,@b+7,brand_id,1,create_by,@stamp FROM product_item_brand WHERE @seed AND id=@b+13;

INSERT INTO product_item_customer(id,item_id,customer_id,customer_item_code,customer_item_name,primary_flag,create_by,create_time)
SELECT @b+9,id,@b+7,'DEMO-EXT-SUIT',name,1,create_by,@stamp FROM product_item WHERE @seed AND id=@b+3;

-- 只复制对照用到的颜色。夹克和套装为藏青，裤为橄榄绿，不能沿用套装色代替裤色。
INSERT INTO product_item_color(id,item_id,color_id,code,name,sort_order,create_by,create_time)
SELECT c.id+@shift,i.id,c.color_id,c.code,c.name,c.sort_order,i.create_by,@stamp
FROM product_item_color c JOIN product_item i ON i.id=c.item_id+@shift
WHERE @seed AND c.disabled_flag=0 AND c.deleted=0 AND (c.id,c.item_id,c.code) IN (
    (@src+21,@src+1,'DEMO-NV'),(@src+24,@src+2,'DEMO-GN'),(@src+27,@src+3,'DEMO-NV'));

INSERT INTO product_item_size(id,item_id,size_id,code,name,sort_order,create_by,create_time)
SELECT s.id+@shift,i.id,s.size_id,s.code,s.name,s.sort_order,i.create_by,@stamp
FROM product_item_size s JOIN product_item i ON i.id=s.item_id+@shift
WHERE @seed AND s.id BETWEEN @src+41 AND @src+49 AND s.item_id BETWEEN @src+1 AND @src+3
    AND s.disabled_flag=0 AND s.deleted=0 AND s.code IN ('S','M','L') AND s.code=s.name;

-- 专属条码与价格快照。只停用套装 L 码，供审批回滚及停用规格的对照编辑、工作簿测试。
INSERT INTO product_sku(id,item_id,item_color_id,item_size_id,barcode,tag_price,out_price,cost_price,
    price_approved_flag,barcode_approved_flag,barcode_approver_id,barcode_approve_time,disabled_flag,create_by,create_time)
SELECT s.id+@shift,i.id,c.id,z.id,CONCAT('DEMO-EXT-',RIGHT(s.barcode,3)),s.tag_price,s.out_price,s.cost_price,
    1,1,i.create_by,@stamp,IF(i.id=@b+3 AND z.code='L',1,0),i.create_by,@stamp
FROM product_sku s JOIN product_item i ON i.id=s.item_id+@shift
JOIN product_item_color c ON c.id=s.item_color_id+@shift AND c.item_id=i.id
JOIN product_item_size z ON z.id=s.item_size_id+@shift AND z.item_id=i.id
WHERE @seed AND s.deleted=0 AND s.id IN (@src+61,@src+62,@src+63,@src+67,@src+68,@src+69,@src+73,@src+74,@src+75);

INSERT INTO product_set_part(id,set_item_id,child_item_id,quantity,primary_flag,sort_order,create_by,create_time)
SELECT p.id+@shift,i.id,p.child_item_id+@shift,IF(p.primary_flag=1,1,2),p.primary_flag,p.sort_order,i.create_by,@stamp
FROM product_set_part p JOIN product_item i ON i.id=@b+3 WHERE @seed AND p.id IN (@src+91,@src+92);

INSERT INTO product_set_sku(id,set_sku_id,part_id,child_sku_id,create_by,create_time)
SELECT x.id+@shift+100,s.id,p.id,c.id,s.create_by,@stamp
FROM product_set_sku x JOIN product_sku s ON s.id=x.set_sku_id+@shift
JOIN product_set_part p ON p.id=x.part_id+@shift AND p.set_item_id=s.item_id
JOIN product_sku c ON c.id=x.child_sku_id+@shift AND c.item_id=p.child_item_id
WHERE @seed AND x.id BETWEEN @src+101 AND @src+106;

INSERT INTO trade_order(id,kind,department_id,order_date,delivery_date,party_id,party_name,company_id,company_name,
    order_no,status,total_qty,total_amount,local_amount,external_no,remark,create_by,create_time)
SELECT @b+100+r.n,t.kind,t.department_id,DATE(@stamp),DATE(@stamp)+INTERVAL 14 DAY,
    IF(r.n=4,t.party_id,c.id),IF(r.n=4,t.party_name,c.name),t.company_id,t.company_name,
    r.bill,'DRAFT',5,1790,1790,CONCAT(r.bill,'-EXT'),r.note,t.create_by,@stamp
FROM trade_order t JOIN customer_archive c ON c.id=@b+7 CROSS JOIN (VALUES
    ROW(1,'DEMO-EXT-BASE','公司默认关闭及手工下达'),ROW(2,'DEMO-EXT-CODE','子款编码后缀，生成草稿'),
    ROW(3,'DEMO-EXT-SEQ','序号后缀，另启自动审核'),ROW(4,'DEMO-EXT-OFF','客户关闭按子款生成制单'),
    ROW(5,'DEMO-EXT-FAIL','套装 L 码停用，核验整单回滚')) AS r(n,bill,note)
WHERE @seed AND t.id=@ref;

INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,po,color,color_code,size_name,
    quantity,price,amount,unit_name,due_date,create_by,create_time)
SELECT @b+110+2*(t.id-(@b+101))+r.n,t.id,r.n,i.id,i.code,i.name,'淘宝',c.name,c.code,
    IF(r.n=1,'S',IF(t.id=@b+105,'L','M')),r.qty,358,r.qty*358,'套',t.delivery_date,t.create_by,@stamp
FROM trade_order t JOIN product_item i ON i.id=@b+3 JOIN product_item_color c ON c.item_id=i.id
CROSS JOIN (VALUES ROW(1,3),ROW(2,2)) AS r(n,qty)
WHERE @seed AND t.id BETWEEN @b+101 AND @b+105;

INSERT INTO demo_ext_guard (ok)
SELECT @done OR (@seed
    AND (SELECT COUNT(*) FROM customer_archive WHERE id=@b+7 AND is_sub_gen_mps=1)=1
    AND (SELECT COUNT(*) FROM customer_brand WHERE customer_id=@b+7)=1
    AND (SELECT COUNT(*) FROM product_item_customer WHERE item_id=@b+3 AND customer_id=@b+7)=1
    AND (SELECT COUNT(*) FROM product_item WHERE id BETWEEN @b+1 AND @b+3)=3
    AND (SELECT COUNT(*) FROM product_item_brand WHERE item_id BETWEEN @b+1 AND @b+3)=3
    AND (SELECT COUNT(*) FROM product_item_color WHERE item_id BETWEEN @b+1 AND @b+3)=3
    AND (SELECT COUNT(*) FROM product_item_size WHERE item_id BETWEEN @b+1 AND @b+3)=9
    AND (SELECT COUNT(*) FROM product_sku WHERE item_id BETWEEN @b+1 AND @b+3)=9
    AND (SELECT COUNT(*) FROM product_set_part WHERE set_item_id=@b+3)=2
    AND (SELECT COUNT(*) FROM product_set_sku WHERE part_id IN (@b+91,@b+92))=6
    AND (SELECT COUNT(*) FROM trade_order WHERE id BETWEEN @b+101 AND @b+105 AND status='DRAFT')=5
    AND (SELECT COUNT(*) FROM trade_order_line WHERE order_id BETWEEN @b+101 AND @b+105)=10);
COMMIT;
DROP TEMPORARY TABLE demo_ext_guard;
SELECT IF(@done,'已存在，保留办理结果','新增专属套装与客户及五张生产订单草稿，公司配置不变') AS result;
