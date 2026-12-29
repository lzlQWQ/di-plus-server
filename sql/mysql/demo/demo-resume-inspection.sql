-- 仅供获准开发库和演练副本使用。依赖 V20261229.30、demo.sql 中的物料分类、客户及停用员工。
-- 四条草稿均不发布，不生成送检或质检单。整份在同一连接中执行，遇错立即回滚并断开。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_quality_plan_guard (
    ok tinyint unsigned NOT NULL CHECK (ok = 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
SET @qp_base = 860729000155000;
SET @qp_maker = 860723000000030;
SET @qp_fabric = 860723000000201;
SET @qp_button = 860723000000203;
SET @qp_customer = 860724000002030;
SET @qp_day = '2027-01-01';
SET @qp_now = CURRENT_TIMESTAMP;
INSERT INTO demo_quality_plan_guard (ok)
SELECT DATABASE() IN ('di_plus','di_plus_rehearsal')
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@qp_maker AND username='demo.archive.1'
        AND disabled_flag=1 AND administrator_flag=0 AND deleted=0)
    AND EXISTS (SELECT 1 FROM customer_archive WHERE id=@qp_customer AND code='DEMO-CU-01' AND status=1 AND deleted=0)
    AND (SELECT COUNT(*) FROM material_category m
        JOIN dict_data v ON v.id=m.kind_id AND v.deleted=0 AND v.disabled_flag=0
        JOIN dict d ON d.id=v.dict_id AND d.dict_code='material_kind' AND d.deleted=0 AND d.disabled_flag=0
        WHERE m.disabled_flag=0 AND m.deleted=0 AND (m.id,m.code,v.data_value) IN
            ((@qp_fabric,'DEMO-F1','面料'),(@qp_button,'DEMO-A1','车缝辅料')))=2;
SET @qp_existing = (SELECT COUNT(*) FROM quality_plan
    WHERE id BETWEEN @qp_base+1 AND @qp_base+4 OR name LIKE 'DEMO-Q15-%');
INSERT INTO demo_quality_plan_guard (ok) SELECT @qp_existing IN (0,4);
INSERT INTO quality_plan (id,name,kind,effective_date,material_category_id,min_qty,max_qty,inspection_method,
    inspection_rate,flaw_standard,sort_order,requirement,tolerance,published,create_by,create_time)
SELECT @qp_base+1,'DEMO-Q15-01 棉布分缸抽检','FABRIC',@qp_day,@qp_fabric,100,500,'RATE',
    10,'逐卷记录疵点位置和长度',10,'同一缸号抽检到货米数的 10%，分别核对头尾色差与有效门幅。',0.8,0,@qp_maker,@qp_now
WHERE @qp_existing=0;
INSERT INTO quality_plan (id,name,kind,effective_date,material_category_id,min_qty,max_qty,inspection_method,
    sampling_level,quality_level,flaw_standard,sort_order,requirement,published,create_by,create_time)
SELECT @qp_base+2,'DEMO-Q15-02 纽扣外观与孔距','ACCESSORY',@qp_day,@qp_button,51,90,'AQL',
    'II','2.5','记录缺口、划痕与堵孔',20,'同款同色为一批，按封样核对直径、孔距与表面光泽。',0,@qp_maker,@qp_now
WHERE @qp_existing=0;
INSERT INTO quality_plan (id,name,kind,effective_date,customer_id,requirement,published,create_by,create_time)
SELECT @qp_base+3,'DEMO-Q15-03 夹克尾期检验','FINISHED',@qp_day,@qp_customer,
    '平铺量取胸围与后衣长，对照尺寸表记录偏差，检查门襟对齐及缝线牢度。',0,@qp_maker,@qp_now
WHERE @qp_existing=0;
INSERT INTO quality_plan (id,name,kind,effective_date,sampling_level,quality_level,first_qty,last_qty,
    sample_qty,accept_limit,reject_limit,published,create_by,create_time)
SELECT @qp_base+4,'DEMO-Q15-04 纽扣抽检档位示例','AQL',@qp_day,'II','2.5',51,90,13,1,2,0,@qp_maker,@qp_now
WHERE @qp_existing=0;
INSERT INTO demo_quality_plan_guard (ok)
SELECT COUNT(*)=4 FROM quality_plan WHERE published=0 AND deleted=0 AND version=0
    AND create_by=@qp_maker AND effective_date=@qp_day AND (
        (id=@qp_base+1 AND name='DEMO-Q15-01 棉布分缸抽检' AND kind='FABRIC'
            AND material_category_id=@qp_fabric AND inspection_method='RATE' AND inspection_rate=10)
        OR (id=@qp_base+2 AND name='DEMO-Q15-02 纽扣外观与孔距' AND kind='ACCESSORY'
            AND material_category_id=@qp_button AND inspection_method='AQL' AND sampling_level='II' AND quality_level='2.5')
        OR (id=@qp_base+3 AND name='DEMO-Q15-03 夹克尾期检验' AND kind='FINISHED' AND customer_id=@qp_customer)
        OR (id=@qp_base+4 AND name='DEMO-Q15-04 纽扣抽检档位示例' AND kind='AQL'
            AND sampling_level='II' AND quality_level='2.5' AND first_qty=51 AND last_qty=90
            AND sample_qty=13 AND accept_limit=1 AND reject_limit=2));
COMMIT;
DROP TEMPORARY TABLE demo_quality_plan_guard;
