-- 仅限获准开发库及其隔离副本。依赖 V20261229.79、.105、.141 及 demo.sql 中的演示设计员、分类和备料仓。
-- 同一连接逐句执行，遇错立即回滚并断开。首次新增六行，完整重跑零行，不自动修复冲突。
-- 不转款或报价，不写入派工价格和打印记录，不启用系数。专用尺码不匹配现有款号。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_r14_guard (
    ok tinyint unsigned NOT NULL CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
SET @r14_base=860729000141000;
SET @r14_maker=860723000000030;
SET @r14_dept=860723000000011;
SET @r14_class=860723000000101;
SET @r14_store=860724000003401;
SET @r14_time=CURRENT_TIMESTAMP;
SET @r14_unit=(SELECT v.id FROM dict_data v JOIN dict d ON d.id=v.dict_id AND d.deleted=0 AND d.disabled_flag=0
    WHERE d.dict_code='product_unit' AND v.data_value='件' AND v.deleted=0 AND v.disabled_flag=0);
INSERT INTO demo_r14_guard (ok)
SELECT DATABASE() IN ('di_plus','di_plus_rehearsal') AND @r14_unit IS NOT NULL
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@r14_maker AND username='demo.archive.1' AND department_id=@r14_dept
        AND deleted=0 AND disabled_flag=1 AND administrator_flag=0)
    AND EXISTS (SELECT 1 FROM department WHERE id=@r14_dept AND deleted=0)
    AND EXISTS (SELECT 1 FROM product_category WHERE id=@r14_class AND code='DEMO-C1' AND deleted=0)
    AND EXISTS (SELECT 1 FROM basic_warehouse WHERE id=@r14_store AND code='DEMO-WMS-WH-01'
        AND parent_id IS NOT NULL AND deleted=0 AND enabled=1)
    AND NOT EXISTS (SELECT 1 FROM product_item_size WHERE code IN ('DEMO-R14-M','DEMO-R14-L') AND deleted=0)
    AND NOT EXISTS (SELECT 1 FROM product_price_ratio WHERE warehouse_id=@r14_store AND category_id=@r14_class
        AND dispatch_type='DEMO · 夹克车缝' AND min_qty<1000 AND max_qty>0 AND deleted=0
        AND id NOT IN (@r14_base+3,@r14_base+4));
SET @r14_existing=(SELECT COUNT(*) FROM product_application WHERE id BETWEEN @r14_base+1 AND @r14_base+2)
    +(SELECT COUNT(*) FROM product_price_ratio WHERE id BETWEEN @r14_base+3 AND @r14_base+4)
    +(SELECT COUNT(*) FROM product_size_translate WHERE id BETWEEN @r14_base+5 AND @r14_base+6);
INSERT INTO demo_r14_guard (ok) SELECT @r14_existing IN (0,6);

INSERT INTO product_application
    (id,department_id,number,name,design_description,unit_id,estimate_qty,create_by,create_time)
SELECT @r14_base+1,@r14_dept,'DEMO-R14-A01','DEMO · 短款工装夹克','藏青斜纹布，前身双贴袋，门襟用哑光四眼扣。',
       @r14_unit,80,@r14_maker,@r14_time WHERE @r14_existing=0
UNION ALL
SELECT @r14_base+2,@r14_dept,'DEMO-R14-A02','DEMO · 轻量连帽夹克','可拆帽，袖口调节袢，内里增加收纳袋。',
       @r14_unit,360,@r14_maker,@r14_time WHERE @r14_existing=0;
INSERT INTO product_price_ratio
    (id,code,link,dispatch_type,warehouse_id,category_id,multiple,min_qty,max_qty,effective_date,special_type,state,auto_code,create_by,create_time)
SELECT @r14_base+3,'DEMO-R14-P01','车缝','DEMO · 夹克车缝',@r14_store,@r14_class,0.15,0,100,CURRENT_DATE,0,0,0,@r14_maker,@r14_time
WHERE @r14_existing=0
UNION ALL
SELECT @r14_base+4,'DEMO-R14-P02','车缝','DEMO · 夹克车缝',@r14_store,@r14_class,0.08,100,1000,CURRENT_DATE,0,0,0,@r14_maker,@r14_time
WHERE @r14_existing=0;
INSERT INTO product_size_translate
    (id,size_code,translation,add_number,add_clothing_notes,create_by,create_time)
SELECT @r14_base+5,'DEMO-R14-M','中码',0,0,@r14_maker,@r14_time WHERE @r14_existing=0
UNION ALL
SELECT @r14_base+6,'DEMO-R14-L','大码',1,1,@r14_maker,@r14_time WHERE @r14_existing=0;

INSERT INTO demo_r14_guard (ok)
SELECT (SELECT COUNT(*) FROM product_application WHERE create_by=@r14_maker AND department_id=@r14_dept
        AND unit_id=@r14_unit AND deleted=0 AND version=0 AND withdrawn_flag=0 AND item_id IS NULL AND quote_id IS NULL
        AND (id,number,estimate_qty) IN ((@r14_base+1,'DEMO-R14-A01',80),(@r14_base+2,'DEMO-R14-A02',360)))=2
    AND (SELECT COUNT(*) FROM product_price_ratio WHERE create_by=@r14_maker AND deleted=0 AND state=0 AND version=0
        AND warehouse_id=@r14_store AND category_id=@r14_class AND dispatch_type='DEMO · 夹克车缝'
        AND (id,code,min_qty,max_qty,multiple) IN ((@r14_base+3,'DEMO-R14-P01',0,100,0.15),(@r14_base+4,'DEMO-R14-P02',100,1000,0.08)))=2
    AND (SELECT COUNT(*) FROM product_size_translate WHERE create_by=@r14_maker AND deleted=0 AND version=0
        AND (id,size_code,translation,add_number,add_clothing_notes) IN
            ((@r14_base+5,'DEMO-R14-M','中码',0,0),(@r14_base+6,'DEMO-R14-L','大码',1,1)))=2;
COMMIT;
DROP TEMPORARY TABLE demo_r14_guard;
