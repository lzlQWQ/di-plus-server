-- 仅供 DI Plus 开发库和本机验证副本。需先执行 .38、.39、.40、.41、.97、.183 和基础演示档案。
-- 同一连接逐句执行，遇错立即中止并回滚。首次最多插入 22 行，重跑不覆盖任何记录。
-- 固定专用号段 860729000183001 至 860729000183099。仅使用停用的演示经办人，不添加授权。
-- 不更改原档，不启用包装计价、不审核报价或协议、不占用仓位、不写库存流水或真实账款。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_basic_guard (
    ok tinyint unsigned NOT NULL CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
SET @ba_base = 860729000183000;
SET @ba_staff = 860723000000031;
SET @ba_dept = 860723000000012;
SET @ba_supplier = 860723000000613;
SET @ba_factory = 860723000000611;
SET @ba_line = 860723000000631;
SET @ba_company = 860723000001021;
SET @ba_road = 860724000001002;
SET @ba_cny = 860723000001001;
SET @ba_mark = 'DEMO · 基础商务演示';
SET @ba_time = CURRENT_TIMESTAMP;
SET @ba_ok = DATABASE() IN ('di_plus','di_plus_rehearsal')
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@ba_staff AND username='demo.archive.2' AND department_id=@ba_dept
        AND deleted=0 AND disabled_flag=1 AND administrator_flag=0)
    AND EXISTS (SELECT 1 FROM partner_archive a JOIN partner_supplier s ON s.id=a.id AND s.deleted=0
        WHERE a.id=@ba_supplier AND a.code='DEMO-PS-01' AND a.archive_type=1 AND a.status=1 AND a.deleted=0)
    AND EXISTS (SELECT 1 FROM partner_archive a JOIN partner_factory_line l ON l.factory_id=a.id AND l.deleted=0
        WHERE a.id=@ba_factory AND a.code='DEMO-PF-01' AND a.archive_type=2 AND a.status=1 AND a.deleted=0 AND l.id=@ba_line)
    AND EXISTS (SELECT 1 FROM basic_company WHERE id=@ba_company AND code='DEMO-GS-01' AND disabled_flag=0 AND deleted=0)
    AND EXISTS (SELECT 1 FROM basic_currency WHERE id=@ba_cny AND code='DEMO-CNY' AND deleted=0)
    AND EXISTS (SELECT 1 FROM basic_transport WHERE id=@ba_road AND name='DEMO · 公路零担' AND disabled_flag=0 AND deleted=0);
SET @ba_used = (SELECT COUNT(*) FROM basic_purpose WHERE id IN (@ba_base+1,@ba_base+2))
    + (SELECT COUNT(*) FROM basic_pay_method WHERE id BETWEEN @ba_base+3 AND @ba_base+6)
    + (SELECT COUNT(*) FROM basic_trade WHERE id BETWEEN @ba_base+7 AND @ba_base+13)
    + (SELECT COUNT(*) FROM basic_freight WHERE id IN (@ba_base+14,@ba_base+15))
    + (SELECT COUNT(*) FROM sales_packaging WHERE id IN (@ba_base+16,@ba_base+17))
    + (SELECT COUNT(*) FROM basic_contract_party WHERE id=@ba_base+18)
    + (SELECT COUNT(*) FROM basic_contract_title WHERE id=@ba_base+19)
    + (SELECT COUNT(*) FROM basic_agreement WHERE id=@ba_base+20)
    + (SELECT COUNT(*) FROM basic_capacity WHERE id=@ba_base+21)
    + (SELECT COUNT(*) FROM basic_pallet WHERE id=@ba_base+22);
INSERT INTO demo_basic_guard (ok) SELECT @ba_ok AND @ba_used IN (0,22);
SET @ba_seed = @ba_ok AND @ba_used=0;

INSERT INTO basic_purpose(id,code,name,purpose_type,business_type,include_current,enabled,remark,create_by,create_time)
SELECT @ba_base+1,'DEMO-JP-01','DEMO · 样衣款结算',1,'样衣',1,0,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed
UNION ALL SELECT @ba_base+2,'DEMO-JP-02','DEMO · 面料款结算',2,'采购',0,0,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed;
INSERT INTO basic_pay_method(id,code,name,category,parent_id,sort_order,nc_code,nc_name,remark,create_by,create_time)
SELECT @ba_base+3,'DEMO-PX-01','DEMO · 国内结算',1,NULL,10,NULL,NULL,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed
UNION ALL SELECT @ba_base+4,'DEMO-PX-02','DEMO · 跨境结算',1,NULL,20,NULL,NULL,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed
UNION ALL SELECT @ba_base+5,'DEMO-PX-03','DEMO · 对公转账',0,@ba_base+3,10,'DEMO-NC-01','示例转账',@ba_mark,@ba_staff,@ba_time WHERE @ba_seed
UNION ALL SELECT @ba_base+6,'DEMO-PX-04','DEMO · 远期信用证',0,@ba_base+4,10,'DEMO-NC-02','示例信用证',@ba_mark,@ba_staff,@ba_time WHERE @ba_seed;

INSERT INTO basic_trade(id,name,trade_kind,parent_id,price,unit,sort_order,remark,create_by,create_time)
SELECT @ba_base+7,'DEMO · 东湾港','港口',NULL,NULL,NULL,10,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed
UNION ALL SELECT @ba_base+8,'DEMO · 集装箱装卸','港杂费',@ba_base+7,160,'箱',10,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed
UNION ALL SELECT @ba_base+9,'DEMO · 蓝帆海运','船东',NULL,NULL,NULL,20,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed
UNION ALL SELECT @ba_base+10,'DEMO · 海运拼箱','运费',NULL,85,'立方米',30,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed
UNION ALL SELECT @ba_base+11,'DEMO · 换单服务','进口费用',NULL,100,'票',40,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed
UNION ALL SELECT @ba_base+12,'DEMO · 报关服务','出口费用',NULL,120,'票',50,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed
UNION ALL SELECT @ba_base+13,'DEMO · 单证服务','外贸费用',NULL,25,'单',60,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed;
INSERT INTO basic_freight(id,name,supplier_id,transport_id,depart,destination,begin_date,end_date,min_qty,max_qty,unit,
    price,currency_id,arrival_days,remark,approved_flag,create_by,create_time)
SELECT @ba_base+14,'DEMO · 公路零担小批量',@ba_supplier,@ba_road,'演示市北仓','演示市南仓','2026-12-01','2027-06-30',
    1,50,'箱',12.5,NULL,3,'DEMO · 旧报价未标币种',0,@ba_staff,@ba_time WHERE @ba_seed
UNION ALL SELECT @ba_base+15,'DEMO · 公路零担整批',@ba_supplier,@ba_road,'演示市北仓','演示市南仓','2026-12-01','2027-06-30',
    51,500,'箱',10.25,@ba_cny,3,@ba_mark,0,@ba_staff,@ba_time WHERE @ba_seed;

INSERT INTO sales_packaging(id,code,name,pack_method,qty_start,qty_end,low_limit,up_limit,capacity,box_type,unit,
    length,width,height,base_price,formula,parts,disabled_flag,remark,create_by,create_time)
SELECT @ba_base+16,'DEMO-PW-01','DEMO · 单色小箱',4,1,100,3,2,20,1,'cm',40,30,25,1.25,'BasePrice',
    JSON_ARRAY(),1,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed
UNION ALL SELECT @ba_base+17,'DEMO-PW-02','DEMO · 混码大箱',2,101,500,3,3,40,1,'cm',60,45,30,2.5,
    '(Length+Wide)*2*(Wide+High)/10000*BasePrice',JSON_ARRAY(),1,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed;
INSERT INTO basic_contract_party(id,number,company_id,name,short_name,shared_ids,remark,create_by,create_time)
SELECT @ba_base+18,'DEMO-CP-01',@ba_company,'DEMO · 云梭采购中心','云梭示例',JSON_ARRAY(),@ba_mark,@ba_staff,@ba_time WHERE @ba_seed;
INSERT INTO basic_contract_title(id,number,party_id,name,short_name,remark,create_by,create_time)
SELECT @ba_base+19,'DEMO-CT-01',@ba_base+18,'DEMO · 云梭面料采购抬头','采购示例',@ba_mark,@ba_staff,@ba_time WHERE @ba_seed;
INSERT INTO basic_agreement(id,number,department_id,name,party_id,supplier_id,begin_date,end_date,terms,approved,remark,create_by,create_time)
SELECT @ba_base+20,'DEMO-AG-01',@ba_dept,'DEMO · 晴川面料框架协议',@ba_base+18,@ba_supplier,'2027-01-01','2027-06-30',
    '仅供演示。按批次核对色号、数量及送货日期。',0,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed;
INSERT INTO basic_capacity(id,number,department_id,factory_id,line_id,period_start,people_qty,hours,days,attendance,efficiency,smv,
    capacity_qty,remark,create_by,create_time)
SELECT @ba_base+21,'DEMO-CAP-01',@ba_dept,@ba_factory,@ba_line,'2027-01-01',18,8,22,95,80,12,12038,@ba_mark,@ba_staff,@ba_time
WHERE @ba_seed;
INSERT INTO basic_pallet(id,code,auto_code,name,department_id,remark,create_by,create_time)
SELECT @ba_base+22,'DEMO-TP-01',0,'DEMO · 周转空托盘',@ba_dept,@ba_mark,@ba_staff,@ba_time WHERE @ba_seed;
INSERT INTO demo_basic_guard (ok)
SELECT (SELECT COUNT(*) FROM basic_purpose WHERE id IN (@ba_base+1,@ba_base+2) AND enabled=0 AND remark=@ba_mark)=2
    AND (SELECT COUNT(*) FROM basic_pay_method WHERE id BETWEEN @ba_base+3 AND @ba_base+6 AND remark=@ba_mark)=4
    AND (SELECT COUNT(*) FROM basic_trade WHERE id BETWEEN @ba_base+7 AND @ba_base+13 AND remark=@ba_mark)=7
    AND (SELECT COUNT(*) FROM basic_freight WHERE id IN (@ba_base+14,@ba_base+15) AND approved_flag=0 AND create_by=@ba_staff AND supplier_id=@ba_supplier)=2
    AND (SELECT COUNT(*) FROM sales_packaging WHERE id IN (@ba_base+16,@ba_base+17) AND disabled_flag=1 AND remark=@ba_mark)=2
    AND EXISTS (SELECT 1 FROM basic_contract_party WHERE id=@ba_base+18 AND number='DEMO-CP-01' AND remark=@ba_mark)
    AND EXISTS (SELECT 1 FROM basic_contract_title WHERE id=@ba_base+19 AND party_id=@ba_base+18 AND number='DEMO-CT-01' AND remark=@ba_mark)
    AND EXISTS (SELECT 1 FROM basic_agreement WHERE id=@ba_base+20 AND party_id=@ba_base+18 AND approved=0 AND remark=@ba_mark)
    AND EXISTS (SELECT 1 FROM basic_capacity WHERE id=@ba_base+21 AND factory_id=@ba_factory AND line_id=@ba_line AND remark=@ba_mark)
    AND EXISTS (SELECT 1 FROM basic_pallet WHERE id=@ba_base+22 AND code='DEMO-TP-01' AND remark=@ba_mark);
COMMIT;
DROP TEMPORARY TABLE demo_basic_guard;
