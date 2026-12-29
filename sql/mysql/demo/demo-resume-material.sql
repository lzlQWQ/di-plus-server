-- 仅供已获准的开发库及其隔离副本，依赖基础演示档案、V20261224.03、V20261228.24、V20261229.86。
-- 同一连接执行，遇错停止并回滚。新增两张面料开发草稿、两条非默认收货地址、一处停用库位及两项关联。
-- 不更改客户主档、原仓库和库位，不写库存、审批、分配或权限。首次 7 行，完整重跑 0 行。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_material_extra_guard (
    ok tinyint unsigned NOT NULL CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
SET @dm_base=860729000149000;
SET @dm_staff=860723000000030;
SET @dm_dept=860723000000011;
SET @dm_customer=860724000002030;
SET @dm_warehouse=860724000003401;
SET @dm_fabric=860723000000220;
SET @dm_button=860723000000222;
SET @dm_time=CURRENT_TIMESTAMP;
SET @dm_code='DEMO-M149-L01';
SET @dm_location=@dm_base+5;

INSERT INTO demo_material_extra_guard (ok)
SELECT DATABASE() IN ('di_plus','di_plus_rehearsal')
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@dm_staff AND username='demo.archive.1'
        AND department_id=@dm_dept AND disabled_flag=1 AND administrator_flag=0 AND deleted=0)
    AND EXISTS (SELECT 1 FROM material_item WHERE id=@dm_fabric AND code='DEMO-ML-01'
        AND accessory_flag=0 AND disabled_flag=0 AND deleted=0)
    AND EXISTS (SELECT 1 FROM material_item WHERE id=@dm_button AND code='DEMO-FL-01'
        AND accessory_flag=1 AND disabled_flag=0 AND deleted=0)
    AND EXISTS (SELECT 1 FROM basic_warehouse WHERE id=@dm_warehouse AND code='DEMO-WMS-WH-01'
        AND enabled=1 AND deleted=0 AND parent_id IS NOT NULL)
    AND EXISTS (SELECT 1 FROM customer_archive WHERE id=@dm_customer AND code='DEMO-CU-01'
        AND create_by=@dm_staff AND deleted=0 AND status=1 AND check_state=0 AND finance_state=0
        AND COALESCE(source_id,'')='' AND COALESCE(source_tenant_id,'')='');

-- 只向没有既存收货地址的固定演示客户添加明细。历史占号、半组或已有其他绑定时停止。
SET @dm_used=(SELECT COUNT(*) FROM material_development WHERE id IN (@dm_base+1,@dm_base+2)
                  OR number IN ('DEMO-M149-D01','DEMO-M149-D02'))
    + (SELECT COUNT(*) FROM customer_address WHERE id IN (@dm_base+3,@dm_base+4) OR customer_id=@dm_customer)
    + (SELECT COUNT(*) FROM basic_location WHERE id=@dm_location OR code=@dm_code)
    + (SELECT COUNT(*) FROM basic_location_customer WHERE id=@dm_base+6 OR location_id=@dm_location)
    + (SELECT COUNT(*) FROM basic_location_accessory WHERE id=@dm_base+7 OR location_id=@dm_location);
INSERT INTO demo_material_extra_guard (ok) SELECT @dm_used IN (0,7);
SET @dm_seed=(@dm_used=0);

INSERT INTO material_development
    (id,number,department_id,name,fill_date,material_id,composition,spec,yarn_count,density,weight,technique,demand,
     remark,status,create_by,create_time)
SELECT @dm_base+1,'DEMO-M149-D01',@dm_dept,'DEMO · 工装斜纹布预缩试样',DATE(@dm_time),@dm_fabric,
       '棉100%','150cm','32支双股','108 × 58 根/英寸','220 g/㎡','预缩整理并记录洗前、洗后门幅。',
       '藏青色先打样两米，复核经纬向缩水率和接缝平整度。','演示草稿，不下采购单','DRAFT',@dm_staff,@dm_time
WHERE @dm_seed;
INSERT INTO material_development
    (id,number,department_id,name,fill_date,material_id,composition,spec,weight,technique,demand,
     remark,status,create_by,create_time)
SELECT @dm_base+2,'DEMO-M149-D02',@dm_dept,'DEMO · 夏季轻薄里布',DATE(@dm_time),NULL,
       '涤纶65% 棉35%','145cm','105 g/㎡','柔软整理，浅色对比透光度。',
       '提供本白和浅灰色样各一份，确认手感后再关联档案。','演示草稿，暂未指定面料','DRAFT',@dm_staff,@dm_time
WHERE @dm_seed;
INSERT INTO customer_address (id,customer_id,address,preferred,sort_order,create_by,create_time)
SELECT @dm_base+3,@dm_customer,'DEMO · 春山服饰样衣室（虚构地址，禁止寄送）',0,1,@dm_staff,@dm_time WHERE @dm_seed
UNION ALL
SELECT @dm_base+4,@dm_customer,'DEMO · 春山服饰面料收样台（虚构地址，禁止寄送）',0,2,@dm_staff,@dm_time WHERE @dm_seed;

-- 自然排序按编码中每段连续数字分别补齐 50 位。库位停用，客户与辅料只用作库位详情标签。
INSERT INTO basic_location (id,warehouse_id,code,name,natural_code_key,enabled,create_by,create_time)
SELECT @dm_location,@dm_warehouse,@dm_code,'DEMO · 春山纽扣样品位',
       CONCAT('DEMO-M',LPAD('149',50,'0'),'-L',LPAD('01',50,'0')),0,@dm_staff,@dm_time WHERE @dm_seed;
INSERT INTO basic_location_customer (id,location_id,customer_id,create_by,create_time)
SELECT @dm_base+6,@dm_location,@dm_customer,@dm_staff,@dm_time WHERE @dm_seed;
INSERT INTO basic_location_accessory (id,location_id,item_id,create_by,create_time)
SELECT @dm_base+7,@dm_location,@dm_button,@dm_staff,@dm_time WHERE @dm_seed;

INSERT INTO demo_material_extra_guard (ok)
SELECT (SELECT COUNT(*) FROM material_development WHERE status='DRAFT' AND version=0
            AND create_by=@dm_staff AND department_id=@dm_dept
            AND ((id=@dm_base+1 AND number='DEMO-M149-D01' AND material_id=@dm_fabric)
              OR (id=@dm_base+2 AND number='DEMO-M149-D02' AND material_id IS NULL)))=2
    AND (SELECT COUNT(*) FROM customer_address WHERE customer_id=@dm_customer AND create_by=@dm_staff
            AND preferred=0 AND version=0 AND deleted=0
            AND (id,sort_order,address) IN (
                (@dm_base+3,1,'DEMO · 春山服饰样衣室（虚构地址，禁止寄送）'),
                (@dm_base+4,2,'DEMO · 春山服饰面料收样台（虚构地址，禁止寄送）')))=2
    AND EXISTS (SELECT 1 FROM basic_location l
        JOIN basic_location_customer c ON c.location_id=l.id AND c.id=@dm_base+6 AND c.deleted=0
        JOIN basic_location_accessory a ON a.location_id=l.id AND a.id=@dm_base+7 AND a.deleted=0
        WHERE l.id=@dm_location AND l.code=@dm_code AND l.warehouse_id=@dm_warehouse AND l.enabled=0 AND l.deleted=0
          AND l.create_by=@dm_staff AND c.create_by=@dm_staff AND a.create_by=@dm_staff
          AND c.customer_id=@dm_customer AND a.item_id=@dm_button);
COMMIT;
DROP TEMPORARY TABLE demo_material_extra_guard;
