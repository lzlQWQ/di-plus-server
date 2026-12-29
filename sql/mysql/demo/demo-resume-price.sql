-- 在专用款 DEMO-O16-K01 及其两个有效规格建好后执行，依赖 V20261228.19、V20261229.27 和 V20261229.98。
-- 仅限获准开发库及其隔离副本。两条未审客户价和一条试算调整前的历史价，不审核、不登记等级价或有效报价。
-- 同一连接逐句执行，遇错立即回滚并断开。首次新增三行，完整重跑零行。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_r14_price_guard (
    ok tinyint unsigned NOT NULL CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
SET @r14_user=860723000000030;
SET @r14_customer=860724000002030;
SET @r14_s=860729000160005;
SET @r14_m=860729000160006;
SET @r14_price=860729000141011;
SET @r14_price_time=CURRENT_TIMESTAMP;
INSERT INTO demo_r14_price_guard (ok)
SELECT DATABASE() IN ('di_plus','di_plus_rehearsal')
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@r14_user AND username='demo.archive.1'
        AND disabled_flag=1 AND deleted=0 AND administrator_flag=0)
    AND EXISTS (SELECT 1 FROM customer_archive WHERE id=@r14_customer AND code='DEMO-CU-01' AND status=1 AND deleted=0)
    AND (SELECT COUNT(*) FROM product_sku s
        JOIN product_item p ON p.id=s.item_id AND p.deleted=0 AND p.disabled_flag=0 AND p.split_brand_flag=0 AND p.owner_set_id IS NULL
        JOIN product_item_color c ON c.id=s.item_color_id AND c.item_id=p.id AND c.deleted=0 AND c.disabled_flag=0
        JOIN product_item_size z ON z.id=s.item_size_id AND z.item_id=p.id AND z.deleted=0 AND z.disabled_flag=0
        WHERE p.id=860729000160001 AND p.code='DEMO-O16-K01' AND s.item_brand_id IS NULL AND s.deleted=0
            AND s.disabled_flag=0 AND (s.id,z.code) IN ((@r14_s,'S'),(@r14_m,'M')))=2
    AND NOT EXISTS (SELECT 1 FROM product_customer_price WHERE sku_id IN (@r14_s,@r14_m)
        AND customer_id=@r14_customer AND id NOT IN (@r14_price,@r14_price+1) AND deleted=0);
SET @r14_price_used=(SELECT COUNT(*) FROM product_customer_price WHERE id IN (@r14_price,@r14_price+1))
    +(SELECT COUNT(*) FROM product_price_history WHERE id=@r14_price+2 OR customer_price_id IN (@r14_price,@r14_price+1));
INSERT INTO demo_r14_price_guard (ok) SELECT @r14_price_used IN (0,3);
INSERT INTO product_customer_price
    (id,sku_id,customer_id,po,price,effective_from,effective_to,remark,approved_flag,version,create_by,create_time,update_by,update_time)
SELECT @r14_price,@r14_s,@r14_customer,NULL,186,'2027-01-01','2027-06-30','DEMO · 春季供货试算，待复核',0,1,
       @r14_user,@r14_price_time - INTERVAL 15 MINUTE,@r14_user,@r14_price_time WHERE @r14_price_used=0;
INSERT INTO product_customer_price
    (id,sku_id,customer_id,po,price,effective_from,effective_to,remark,approved_flag,version,create_by,create_time)
SELECT @r14_price+1,@r14_m,@r14_customer,'DEMO-O16-PO1',182,'2027-01-01','2027-03-31','DEMO · 限定订单试算，待复核',0,0,
       @r14_user,@r14_price_time WHERE @r14_price_used=0;
INSERT INTO product_price_history
    (id,customer_price_id,source_version,price,effective_from,effective_to,create_by,create_time)
SELECT @r14_price+2,@r14_price,0,190,'2027-01-01','2027-06-30',@r14_user,@r14_price_time WHERE @r14_price_used=0;
INSERT INTO demo_r14_price_guard (ok)
SELECT (SELECT COUNT(*) FROM product_customer_price WHERE deleted=0 AND approved_flag=0 AND customer_id=@r14_customer
        AND create_by=@r14_user AND (id,sku_id,price,version,COALESCE(po,'')) IN
            ((@r14_price,@r14_s,186,1,''),(@r14_price+1,@r14_m,182,0,'DEMO-O16-PO1')))=2
    AND EXISTS (SELECT 1 FROM product_price_history WHERE id=@r14_price+2 AND customer_price_id=@r14_price
        AND create_by=@r14_user AND source_version=0 AND price=190 AND po IS NULL);
COMMIT;
DROP TEMPORARY TABLE demo_r14_price_guard;
