-- 仅供获准开发库及隔离副本。先安装 V20261229.161 及此前相关增量和基础 demo.sql。
-- 同连接先设 @actor 为本次获准的在职演示负责人 ID，仅用于草稿负责人，不创建待办或授权。
-- 先核对备份、停写。遇错立即停止并 ROLLBACK，断开连接。首次 11 表 21 行，完整重跑新增 0 行。
-- 不引用停用规格，不发起审批、条码核准、报价生效、生产通知、预留、库存或外部发送。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_o16_guard (
    ok tinyint unsigned NOT NULL CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
SET @o16=860729000160000;
SET @o16_customer=860724000002030;
SET @o16_maker=860723000000030;
SET @o16_dept=860723000000011;
SET @o16_mat=860723000000220;
SET @o16_time=NOW();
SET @o16_due=CURRENT_DATE + INTERVAL 30 DAY;
SET @o16_mark='DEMO · 春山工装试单，仅供演示';
INSERT INTO demo_o16_guard (ok)
SELECT DATABASE() IN ('di_plus','di_plus_rehearsal')
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@actor AND disabled_flag=0 AND deleted=0 AND user_uid NOT LIKE 'open:%' AND real_name<>'')
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@o16_maker AND username='demo.archive.1' AND department_id=@o16_dept
        AND disabled_flag=1 AND deleted=0 AND administrator_flag=0)
    AND EXISTS (SELECT 1 FROM customer_archive WHERE id=@o16_customer AND code='DEMO-CU-01' AND status=1 AND deleted=0)
    AND EXISTS (SELECT 1 FROM material_item WHERE id=@o16_mat AND code='DEMO-ML-01' AND disabled_flag=0 AND deleted=0)
    AND EXISTS (SELECT 1 FROM product_category WHERE id=860723000000101 AND code='DEMO-C1' AND deleted=0)
    AND EXISTS (SELECT 1 FROM product_color WHERE id=860723000000116 AND code='DEMO-NV' AND name='藏青' AND deleted=0)
    AND (SELECT COUNT(*) FROM product_size WHERE group_id=860723000000120 AND deleted=0
        AND (id,code) IN ((860723000000121,'S'),(860723000000122,'M')))=2;

-- 只接受整组首次创建或原样核对。业务键冲突由唯一索引拒绝，任何专用键部分占用均中止。
SET @o16_existing=(SELECT COUNT(*) FROM product_item WHERE id=@o16+1)
    + (SELECT COUNT(*) FROM product_item_color WHERE id=@o16+2)
    + (SELECT COUNT(*) FROM product_item_size WHERE id IN (@o16+3,@o16+4))
    + (SELECT COUNT(*) FROM product_sku WHERE id IN (@o16+5,@o16+6))
    + (SELECT COUNT(*) FROM sales_order WHERE id=@o16+10)
    + (SELECT COUNT(*) FROM sales_order_line WHERE id IN (@o16+11,@o16+12))
    + (SELECT COUNT(*) FROM sales_order_cost WHERE id IN (@o16+13,@o16+14))
    + (SELECT COUNT(*) FROM order_custom WHERE id IN (@o16+20,@o16+21))
    + (SELECT COUNT(*) FROM order_custom_line WHERE id IN (@o16+22,@o16+23))
    + (SELECT COUNT(*) FROM order_project WHERE id IN (@o16+30,@o16+31))
    + (SELECT COUNT(*) FROM order_project_line WHERE id BETWEEN @o16+32 AND @o16+35);
INSERT INTO demo_o16_guard (ok)
SELECT @o16_existing=21 OR (@o16_existing=0
    AND NOT EXISTS (SELECT 1 FROM product_sku WHERE item_id=@o16+1)
    AND NOT EXISTS (SELECT 1 FROM product_item_size WHERE item_id=@o16+1)
    AND NOT EXISTS (SELECT 1 FROM product_item_color WHERE item_id=@o16+1)
    AND NOT EXISTS (SELECT 1 FROM sales_order_line WHERE order_id=@o16+10)
    AND NOT EXISTS (SELECT 1 FROM sales_order_cost WHERE order_id=@o16+10)
    AND NOT EXISTS (SELECT 1 FROM order_custom_line WHERE order_id IN (@o16+20,@o16+21))
    AND NOT EXISTS (SELECT 1 FROM order_project_line WHERE document_id IN (@o16+30,@o16+31)));

-- 专用款色码仅作为三种订单的可选来源。旧款及既有停用规格不动。
INSERT INTO product_item (id,code,name,category_id,size_group_id,design_description,department_id,create_by,create_time)
SELECT @o16+1,'DEMO-O16-K01','DEMO · 春山工装夹克',860723000000101,860723000000120,@o16_mark,@o16_dept,@o16_maker,@o16_time
WHERE @o16_existing=0;
INSERT INTO product_item_color (id,item_id,color_id,code,name,sort_order,create_by,create_time)
SELECT @o16+2,@o16+1,860723000000116,'DEMO-NV','藏青',1,@o16_maker,@o16_time WHERE @o16_existing=0;
INSERT INTO product_item_size (id,item_id,size_id,code,name,sort_order,create_by,create_time)
SELECT @o16+3,@o16+1,860723000000121,'S','S',1,@o16_maker,@o16_time WHERE @o16_existing=0
UNION ALL SELECT @o16+4,@o16+1,860723000000122,'M','M',2,@o16_maker,@o16_time WHERE @o16_existing=0;
INSERT INTO product_sku (id,item_id,item_color_id,item_size_id,barcode,disabled_flag,create_by,create_time)
SELECT @o16+5,@o16+1,@o16+2,@o16+3,'DEMO-O16-SKU-S',0,@o16_maker,@o16_time WHERE @o16_existing=0
UNION ALL SELECT @o16+6,@o16+1,@o16+2,@o16+4,'DEMO-O16-SKU-M',0,@o16_maker,@o16_time WHERE @o16_existing=0;

-- 销售订单共 20 件，手工单价 180 元，材料及加工成本共 1,550 元。
INSERT INTO sales_order (id,number,status,department_id,biz_date,customer_id,shop,due_date,remark,total_quantity,total_amount,create_by,create_time)
SELECT @o16+10,'DEMO-O16-S01','DRAFT',@o16_dept,CURRENT_DATE,@o16_customer,'DEMO · 春山展示店',@o16_due,@o16_mark,20,3600,@o16_maker,@o16_time
WHERE @o16_existing=0;
INSERT INTO sales_order_line (id,order_id,seq,sku_id,po,quantity,price,amount,line_remark,create_by,create_time)
SELECT @o16+11,@o16+10,1,@o16+5,'DEMO-O16-PO1',8,180,1440,'藏青 S 码',@o16_maker,@o16_time WHERE @o16_existing=0
UNION ALL SELECT @o16+12,@o16+10,2,@o16+6,'DEMO-O16-PO1',12,180,2160,'藏青 M 码',@o16_maker,@o16_time WHERE @o16_existing=0;
INSERT INTO sales_order_cost (id,order_id,seq,cost_material_id,cost_item,cost_quantity,cost_price,cost_amount,cost_remark,create_by,create_time)
SELECT @o16+13,@o16+10,1,@o16_mat,'衣身斜纹布',25,22,550,'按 25 米试算',@o16_maker,@o16_time WHERE @o16_existing=0
UNION ALL SELECT @o16+14,@o16+10,2,NULL,'车缝加工',20,50,1000,'按件试算',@o16_maker,@o16_time WHERE @o16_existing=0;

-- 独立定制及生产定制，均不占用销售行。
INSERT INTO order_custom (id,number,kind,status,department_id,customer_id,due_date,remark,create_by,create_time)
SELECT @o16+20,'DEMO-O16-C01','CUSTOM','DRAFT',@o16_dept,@o16_customer,@o16_due,'DEMO · 试穿样衣，左袖缩短 1 cm',@o16_maker,@o16_time WHERE @o16_existing=0
UNION ALL SELECT @o16+21,'DEMO-O16-P01','PRODUCTION','DRAFT',@o16_dept,@o16_customer,@o16_due,'DEMO · 小批试制，门襟加固',@o16_maker,@o16_time WHERE @o16_existing=0;
INSERT INTO order_custom_line (id,order_id,seq,sku_id,quantity,reserved,line_remark,create_by,create_time)
SELECT @o16+22,@o16+20,1,@o16+5,2,0,'两件分别试穿',@o16_maker,@o16_time WHERE @o16_existing=0
UNION ALL SELECT @o16+23,@o16+21,1,@o16+6,10,0,'首件确认后再复核',@o16_maker,@o16_time WHERE @o16_existing=0;

-- 企划待分配，投标按标段试算。没有登记中标、保证金、合同或下游单据。
INSERT INTO order_project (id,kind,department_id,number,status,name,due_date,employee_id,customer_id,remark,create_by,create_time)
SELECT @o16+30,'design',@o16_dept,'DEMO-O16-D01','DRAFT','DEMO · 春山工装企划',@o16_due,@actor,@o16_customer,@o16_mark,@o16_maker,@o16_time WHERE @o16_existing=0
UNION ALL SELECT @o16+31,'bid',@o16_dept,'DEMO-O16-B01','DRAFT','DEMO · 春山两批工装比选',@o16_due,@actor,@o16_customer,@o16_mark,@o16_maker,@o16_time WHERE @o16_existing=0;
INSERT INTO order_project_line (id,document_id,seq,item_name,style_id,color,size,quantity,line_remark,create_by,create_time)
SELECT @o16+32,@o16+30,1,'春山工装夹克',@o16+1,'藏青','M',2,'延续款，调整袖口',@o16_maker,@o16_time WHERE @o16_existing=0
UNION ALL SELECT @o16+33,@o16+30,2,'春山轻便马甲',NULL,'焦糖','S',1,'新款，待确认口袋位置',@o16_maker,@o16_time WHERE @o16_existing=0;
INSERT INTO order_project_line (id,document_id,seq,item_name,style_id,quantity,material_id,consumption,price,bid_price,amount,line_remark,create_by,create_time)
SELECT @o16+34,@o16+31,1,'春山工装夹克',@o16+1,20,@o16_mat,1.25,22,180,3600,'首批标段',@o16_maker,@o16_time WHERE @o16_existing=0
UNION ALL SELECT @o16+35,@o16+31,2,'春山工装夹克',@o16+1,30,@o16_mat,1.25,22,175,5250,'追加标段',@o16_maker,@o16_time WHERE @o16_existing=0;

INSERT INTO demo_o16_guard (ok)
SELECT (SELECT COUNT(*) FROM product_sku s JOIN product_item i ON i.id=s.item_id AND i.id=@o16+1 AND i.code='DEMO-O16-K01'
            AND i.deleted=0 AND i.disabled_flag=0 AND i.create_by=@o16_maker
        JOIN product_item_color c ON c.id=s.item_color_id AND c.item_id=i.id AND c.id=@o16+2 AND c.deleted=0
        JOIN product_item_size z ON z.id=s.item_size_id AND z.item_id=i.id AND z.deleted=0
        WHERE (s.id,z.id,s.barcode) IN ((@o16+5,@o16+3,'DEMO-O16-SKU-S'),(@o16+6,@o16+4,'DEMO-O16-SKU-M'))
        AND s.price_approved_flag=0 AND s.barcode_approved_flag=0 AND s.deleted=0 AND s.disabled_flag=0)=2
    AND EXISTS (SELECT 1 FROM sales_order WHERE id=@o16+10 AND number='DEMO-O16-S01' AND status='DRAFT' AND deleted=0
        AND customer_id=@o16_customer AND create_by=@o16_maker AND total_quantity=20 AND total_amount=3600)
    AND (SELECT COUNT(*)=2 AND SUM(amount)=3600 AND SUM(quantity)=20 FROM sales_order_line WHERE order_id=@o16+10
        AND deleted=0 AND (id,sku_id) IN ((@o16+11,@o16+5),(@o16+12,@o16+6)) AND amount=quantity*price)
    AND (SELECT COUNT(*)=2 AND SUM(cost_amount)=1550 FROM sales_order_cost WHERE order_id=@o16+10 AND deleted=0
        AND id IN (@o16+13,@o16+14) AND cost_amount=cost_quantity*cost_price)
    AND (SELECT COUNT(*) FROM order_custom h JOIN order_custom_line l ON l.order_id=h.id AND l.reserved=0 AND l.deleted=0
        WHERE h.status='DRAFT' AND h.customer_id=@o16_customer AND h.create_by=@o16_maker AND h.deleted=0
        AND (h.id,h.kind,h.number,l.id,l.sku_id) IN ((@o16+20,'CUSTOM','DEMO-O16-C01',@o16+22,@o16+5),
            (@o16+21,'PRODUCTION','DEMO-O16-P01',@o16+23,@o16+6)))=2
    AND (SELECT COUNT(*)=4 AND SUM(l.amount)=8850 FROM order_project h JOIN order_project_line l ON l.document_id=h.id
        WHERE h.status='DRAFT' AND h.employee_id=@actor AND h.customer_id=@o16_customer AND h.create_by=@o16_maker
        AND h.deleted=0 AND l.deleted=0 AND l.target_id IS NULL
        AND ((h.id=@o16+30 AND h.kind='design' AND h.number='DEMO-O16-D01' AND l.id IN (@o16+32,@o16+33))
          OR (h.id=@o16+31 AND h.kind='bid' AND h.number='DEMO-O16-B01' AND l.id IN (@o16+34,@o16+35)
              AND l.amount=l.quantity*l.bid_price)))=1;
COMMIT;
DROP TEMPORARY TABLE demo_o16_guard;
