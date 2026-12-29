-- 供应商管理与面辅料联动演示，MySQL 8.4。仅限获准开发库和隔离副本，禁止生产执行。
-- 同一连接先明确 SET @actor=测试经办人的数字主键、SET @uploader=收款变更经办人主键、SET @account_image=其上传的专用凭据文件主键。
-- 首次新增 118 条，整组重复执行 0 条。任何报错或检查失败立即 ROLLBACK 并断开，禁止强制继续。
-- 不变更已有资料、真实授权、公司开关和启用中的评分规则。无收发货、库存、发薪、付款、外部通知。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_srm_guard (
    ok tinyint unsigned NOT NULL CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
-- 按往来单位档案上传契约先锁定文件，再核对全部历史绑定，包括已删除记录。
SET @srm_proof=(SELECT id FROM `file` WHERE id=@account_image AND folder_type=13 AND create_by=@uploader
    AND deleted=0 AND file_key LIKE 'private/partner/archive/%' AND file_type='png'
    AND file_name='DEMO-SRM-AC01.png' AND file_size=49032 FOR UPDATE);
SET @dept=(SELECT department_id FROM `user` WHERE id=@actor AND disabled_flag=0 AND deleted=0);
SET @account_dept=(SELECT department_id FROM `user` WHERE id=@uploader AND disabled_flag=0 AND deleted=0);
SET @stamp=CURRENT_TIMESTAMP;
SET @designer=860723000000030;
SET @buyer=860723000000031;
SET @vendor1=860729000001001;
SET @vendor2=860729000001002;
SET @factory=860729000001003;
SET @fabric=860729000002001;
SET @accessory=860729000002002;
SET @mat_fabric=860729000002004;
SET @mat_acc=860729000002005;
SET @fabric_cat=860729000003001;
SET @acc_cat=860729000003002;
SET @factory_cat=860729000003003;
SET @rel1=860729000003011;
SET @rel2=860729000003012;
SET @rel3=860729000003013;
SET @rel4=860729000003014;

-- 只接受原始演示人员、单位、颜色和文件。所有停用人员仅作虚构历史署名。
INSERT INTO demo_srm_guard (ok)
SELECT DATABASE()='di_plus' AND @@version LIKE '8.4.%' AND @@session.sql_mode LIKE '%STRICT%'
    AND EXISTS (SELECT 1 FROM config WHERE id=860723000000001 AND config_key='demo.archive.v7' AND deleted=0)
    AND EXISTS (SELECT 1 FROM department WHERE id=@dept AND deleted=0)
    AND (SELECT COUNT(*) FROM `user` WHERE (id,username) IN ((@designer,'demo.archive.1'),(@buyer,'demo.archive.2'))
        AND disabled_flag=1 AND deleted=0 AND administrator_flag=0)=2
    AND EXISTS (SELECT 1 FROM department WHERE id=@account_dept AND deleted=0)
    AND EXISTS (SELECT 1 FROM product_item WHERE id=860723000000300 AND code='DEMO-KH-01' AND deleted=0)
    AND EXISTS (SELECT 1 FROM customer_archive WHERE id=860724000002030 AND code='DEMO-CU-01' AND deleted=0)
    AND EXISTS (SELECT 1 FROM basic_currency WHERE id=860723000001001 AND code='DEMO-CNY' AND exchange_rate=1 AND deleted=0)
    AND (SELECT COUNT(*) FROM material_category WHERE (id,code,kind_id) IN ((860723000000200,'DEMO-F',79),(860723000000202,'DEMO-A',80))
        AND deleted=0 AND disabled_flag=0 AND parent_id IS NULL)=2
    AND (SELECT COUNT(*) FROM dict_data d JOIN dict t ON t.id=d.dict_id AND t.deleted=0 AND t.disabled_flag=0
        WHERE d.deleted=0 AND d.disabled_flag=0 AND (d.id,t.dict_code,d.data_value,d.data_label) IN (
            (79,'material_kind','面料','面料'),(80,'material_kind','车缝辅料','车缝辅料'),
            (55,'product_unit','米','米'),(66,'product_unit','粒','粒'),
            (860723000000210,'material_color','DEMO-01','藏青'),(860723000000211,'material_color','DEMO-02','焦糖')))=6;
INSERT INTO demo_srm_guard (ok)
SELECT (SELECT COUNT(*) FROM `file` WHERE deleted=0 AND folder_type=1 AND file_type='png' AND (id,file_key) IN (
           (860723000000133,'private/common/di-plus-demo/4.png'),(860723000000134,'private/common/di-plus-demo/5.png'),
           (860723000000135,'private/common/di-plus-demo/6.png')))=3
    AND @srm_proof IS NOT NULL
    AND NOT EXISTS (SELECT 1 FROM partner_supplier WHERE attachment_file_id=@account_image)
    AND NOT EXISTS (SELECT 1 FROM partner_attachment WHERE file_id=@account_image)
    AND NOT EXISTS (SELECT 1 FROM partner_account_change WHERE image_id=@account_image AND id<>860729000001041)
    AND NOT EXISTS (SELECT 1 FROM partner_archive WHERE @account_image IN (image_file_id_1,image_file_id_2,image_file_id_3))
    AND NOT EXISTS (SELECT 1 FROM partner_srm_profile WHERE @account_image IN (license_file_id,invoice_file_id))
    AND NOT EXISTS (SELECT 1 FROM partner_srm_profile_change WHERE @account_image IN (attachment_id,license_file_id,invoice_file_id))
    AND NOT EXISTS (SELECT 1 FROM partner_srm_relation_change WHERE attachment_id=@account_image)
    AND NOT EXISTS (SELECT 1 FROM partner_srm_bid_quote WHERE proof_id=@account_image);

-- 专用号段整组检查，部分存在时中止。唯一键冲突直接回滚，不忽略或覆盖。
SET @present=(
    (SELECT COUNT(*) FROM material_category WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_category WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_category_node WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_archive WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_supplier WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_factory WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_supplier_address WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_profile WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_profile_change WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_profile_event WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_account WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_account_change WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_relation WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_relation_change WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_relation_decision WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_rule WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_score_application WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_score_assignment WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_score_item WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_score WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_score_history WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_review WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_review_result WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM material_item WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM material_item_spec WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM material_item_file_note WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM material_item_element WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM material_item_attribute WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM material_item_supplier_history WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM material_pricing WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM material_pricing_part WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM trade_order WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM trade_order_line WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM sample_document WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM sample_line WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM sample_detail WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_bid WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_bid_line WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_bid_assignment WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_bid_quote WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_bid_event WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_migration WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_migration_line WHERE id BETWEEN 860729000001001 AND 860729000006099) +
    (SELECT COUNT(*) FROM partner_srm_selection WHERE id BETWEEN 860729000001001 AND 860729000006099)
);
SET @seed=(@present=0);
INSERT INTO demo_srm_guard (ok) SELECT @seed OR @present=118;

-- 专用子节点仅引用基础演示根分类，原树下既有物料和供货分类对应关系保持原样。
INSERT INTO material_category (id,code,name,parent_id,kind_id,sort_order,remark,create_by,create_time)
SELECT @mat_fabric,'DEMO-SRM-M1','DEMO · 全棉斜纹',860723000000200,79,950,'DEMO · 春季工装面料',@actor,@stamp - INTERVAL 62 DAY WHERE @seed=1;
INSERT INTO material_category (id,code,name,parent_id,kind_id,sort_order,remark,create_by,create_time)
SELECT @mat_acc,'DEMO-SRM-M2','DEMO · 四眼扣',860723000000202,80,951,'DEMO · 春季工装辅料',@actor,@stamp - INTERVAL 62 DAY WHERE @seed=1;
INSERT INTO partner_srm_category (id,code,main_name,first_name,name,importance,material_category_id,remark,create_by,create_time)
SELECT @fabric_cat,'DEMO-SRM-C01','面料','DEMO · 梭织面料','全棉斜纹',1,@mat_fabric,'夹克主体及领口包边',@actor,@stamp - INTERVAL 62 DAY WHERE @seed=1;
INSERT INTO partner_srm_category (id,code,main_name,first_name,name,importance,material_category_id,remark,create_by,create_time)
SELECT @acc_cat,'DEMO-SRM-C02','辅料','DEMO · 车缝辅料','四眼扣',2,@mat_acc,'夹克门襟配件',@actor,@stamp - INTERVAL 62 DAY WHERE @seed=1;
INSERT INTO partner_srm_category (id,code,main_name,first_name,name,importance,material_category_id,remark,create_by,create_time)
SELECT @factory_cat,'DEMO-SRM-C03','加工厂','DEMO · 成衣加工','夹克车缝',2,NULL,'试单与整烫',@actor,@stamp - INTERVAL 62 DAY WHERE @seed=1;
INSERT INTO partner_srm_category_node (id,category_id,material_category_id,alias_name,create_by,create_time)
SELECT 860729000003004,@fabric_cat,@mat_fabric,NULL,@actor,@stamp - INTERVAL 62 DAY WHERE @seed=1;
INSERT INTO partner_srm_category_node (id,category_id,material_category_id,alias_name,create_by,create_time)
SELECT 860729000003005,@acc_cat,@mat_acc,NULL,@actor,@stamp - INTERVAL 62 DAY WHERE @seed=1;
INSERT INTO partner_srm_category_node (id,category_id,material_category_id,alias_name,create_by,create_time)
SELECT 860729000003006,@fabric_cat,NULL,'DEMO · 旧称棉斜布',@actor,@stamp - INTERVAL 62 DAY WHERE @seed=1;
INSERT INTO partner_srm_category_node (id,category_id,material_category_id,alias_name,create_by,create_time)
SELECT 860729000003007,@acc_cat,NULL,'DEMO · 旧称门襟扣',@actor,@stamp - INTERVAL 62 DAY WHERE @seed=1;

-- 供方准入。原档与身份、准入扩展共用主键，原普审财审保持初始状态。
INSERT INTO partner_archive
    (id,archive_type,code,name,short_name,email,contact_name,contact_phone,address,credit_code,
     is_invoice,invoice_tax,remark,create_by,create_time)
SELECT @vendor1,1,'DEMO-SRM-V01','DEMO · 云棉织造','云棉织造','yunmian@example.invalid',
     '演示员甲','00000000001','示例园区一号楼','DEMOCREDIT00000001',1,13,'演示档案，禁止实际交易',@actor,@stamp - INTERVAL 60 DAY WHERE @seed=1;
INSERT INTO partner_archive
    (id,archive_type,code,name,short_name,email,contact_name,contact_phone,address,credit_code,
     is_invoice,invoice_tax,remark,create_by,create_time)
SELECT @vendor2,1,'DEMO-SRM-V02','DEMO · 海棠纺配','海棠纺配','haitang@example.invalid',
     '演示员乙','00000000002','示例园区二号楼','DEMOCREDIT00000002',1,13,'演示档案，禁止实际交易',@actor,@stamp - INTERVAL 60 DAY WHERE @seed=1;
INSERT INTO partner_archive
    (id,archive_type,code,name,short_name,email,contact_name,contact_phone,address,credit_code,
     is_invoice,invoice_tax,remark,create_by,create_time)
SELECT @factory,2,'DEMO-SRM-F01','DEMO · 青禾制衣厂','青禾制衣','qinghe@example.invalid',
     '演示员丙','00000000003','示例园区三号楼','DEMOCREDIT00000003',1,6,'演示档案，禁止实际交易',@actor,@stamp - INTERVAL 60 DAY WHERE @seed=1;
INSERT INTO partner_supplier
    (id,supplier_type,purchase_period,minimum_order_quantity,delivery_type,create_by,create_time)
SELECT @vendor1,1,7,'100 米','送货到仓',@actor,@stamp - INTERVAL 60 DAY WHERE @seed=1;
INSERT INTO partner_supplier
    (id,supplier_type,purchase_period,minimum_order_quantity,delivery_type,create_by,create_time)
SELECT @vendor2,3,5,'按不同品类确认','送货到仓',@actor,@stamp - INTERVAL 60 DAY WHERE @seed=1;
INSERT INTO partner_factory
    (id,produce_efficiency,schedule_count,is_auto_aps,create_by,create_time)
SELECT @factory,86,24,0,@actor,@stamp - INTERVAL 60 DAY WHERE @seed=1;
INSERT INTO partner_supplier_address
    (id,supplier_id,name,link_address,link_name,link_tel,email,purchase_period,delivery_type,invoice_type,tax_rate,
     remark,create_by,create_time)
SELECT 860729000001010,@vendor1,'DEMO · 云棉发货仓','示例园区一号楼','演示员甲','00000000001',
     'yunmian@example.invalid',7,'送货到仓','专票',13,'虚拟地址，禁止实际发货',@actor,@stamp - INTERVAL 60 DAY WHERE @seed=1;
INSERT INTO partner_supplier_address
    (id,supplier_id,name,link_address,link_name,link_tel,email,purchase_period,delivery_type,invoice_type,tax_rate,
     remark,create_by,create_time)
SELECT 860729000001011,@vendor2,'DEMO · 海棠发货仓','示例园区二号楼','演示员乙','00000000002',
     'haitang@example.invalid',5,'送货到仓','专票',13,'虚拟地址，禁止实际发货',@actor,@stamp - INTERVAL 60 DAY WHERE @seed=1;
INSERT INTO partner_srm_profile
    (id,archive_id,supply_type,process_type,process_craft,invoice_ability,invoice_kind,invoice_rate,actual_rate,
     development,source_process,introducer_id,owner_id,create_by,create_time)
SELECT @vendor1,@vendor1,'FABRIC',NULL,NULL,'YES','SPECIAL',13,13,
     '梭织面料常规色备货，补单交期七天','DEMO · 供方准入',@actor,@actor,@actor,@stamp - INTERVAL 60 DAY WHERE @seed=1;
INSERT INTO partner_srm_profile
    (id,archive_id,supply_type,process_type,process_craft,invoice_ability,invoice_kind,invoice_rate,actual_rate,
     development,source_process,introducer_id,owner_id,create_by,create_time)
SELECT @vendor2,@vendor2,'BOTH',NULL,NULL,'YES','SPECIAL',13,13,
     '辅料配套供应，可同步提供配色面料','DEMO · 供方准入',@actor,@actor,@actor,@stamp - INTERVAL 60 DAY WHERE @seed=1;
INSERT INTO partner_srm_profile
    (id,archive_id,supply_type,process_type,process_craft,invoice_ability,invoice_kind,invoice_rate,actual_rate,
     development,source_process,introducer_id,owner_id,create_by,create_time)
SELECT @factory,@factory,'FACTORY','成衣加工','车缝、整烫','YES','NORMAL',6,6,
     '小批量试制与成衣加工','DEMO · 供方准入',@actor,@actor,@actor,@stamp - INTERVAL 60 DAY WHERE @seed=1;

-- 仅展示申请人撤回的历史，不分派待办，不占用有效档案的在审名额。
SET @srm_admit_path=(SELECT CONCAT_WS(' / ',main_name,first_name,name)
    FROM partner_srm_category WHERE id=@fabric_cat AND enabled=1 AND main_name='面料');
SET @srm_before_vendor=JSON_OBJECT(
    'archiveId',CAST(@vendor1 AS CHAR),'archiveType',1,'archiveVersion',0,'version',1,
    'code','DEMO-SRM-V01','name','DEMO · 云棉织造','shortName','云棉织造',
    'email','yunmian@example.invalid','contactName','演示员甲','contactPhone','00000000001',
    'address','示例园区一号楼','creditCode','DEMOCREDIT00000001','remark','演示档案，禁止实际交易',
    'status',1,'supplyType','FABRIC','invoiceAbility','YES','invoiceKind','SPECIAL','invoiceRate',13,'actualRate',13,
    'development','梭织面料常规色备货，补单交期七天','sourceProcess','DEMO · 供方准入',
    'introducerId',CAST(@actor AS CHAR),'ownerId',CAST(@actor AS CHAR),'relationCount',1,'admitted',TRUE,'exited',FALSE);
SET @srm_before_factory=JSON_OBJECT(
    'archiveId',CAST(@factory AS CHAR),'archiveType',2,'archiveVersion',0,'version',1,
    'code','DEMO-SRM-F01','name','DEMO · 青禾制衣厂','shortName','青禾制衣',
    'email','qinghe@example.invalid','contactName','演示员丙','contactPhone','00000000003',
    'address','示例园区三号楼','creditCode','DEMOCREDIT00000003','remark','演示档案，禁止实际交易',
    'status',1,'supplyType','FACTORY','processType','成衣加工','processCraft','车缝、整烫',
    'invoiceAbility','YES','invoiceKind','NORMAL','invoiceRate',6,'actualRate',6,
    'development','小批量试制与成衣加工','sourceProcess','DEMO · 供方准入',
    'introducerId',CAST(@actor AS CHAR),'ownerId',CAST(@actor AS CHAR),'relationCount',1,'admitted',TRUE,'exited',FALSE);
INSERT INTO partner_srm_profile_change
    (id,number,archive_id,archive_type,archive_version,extension_version,profile_version,department_id,
     action,status,stage,reason,first_director,second_director,finance_id,previous,proposed,profile_extensions,
     pending_code,version,create_by,create_time,update_by,update_time)
SELECT 860729000001020,'DEMO-SRM-SV01',NULL,1,NULL,NULL,NULL,@dept,
     'ADMIT','WITHDRAWN','DIRECTOR1','DEMO · 补充棉布备选供方，重新核对色卡后再提交',@designer,@buyer,NULL,NULL,
     JSON_OBJECT('archiveType',1,'code','DEMO-SRM-V03','name','DEMO · 溪岸布业','shortName','溪岸布业',
       'status',1,'supplyType','FABRIC','invoiceAbility','UNKNOWN','admitted',TRUE,
       'development','试样色卡待核对','introducerId',CAST(@actor AS CHAR),'ownerId',CAST(@actor AS CHAR),
       'categoryIds',JSON_ARRAY(CAST(@fabric_cat AS CHAR)),'primaryCategoryId',CAST(@fabric_cat AS CHAR),
       'categoryPaths',JSON_ARRAY(@srm_admit_path),'primaryCategoryPath',@srm_admit_path),
     JSON_OBJECT('values',JSON_OBJECT()),'DEMO-SRM-V03',2,@actor,@stamp - INTERVAL 5 DAY,@actor,@stamp - INTERVAL 4 DAY WHERE @seed=1;
INSERT INTO partner_srm_profile_change
    (id,number,archive_id,archive_type,archive_version,extension_version,profile_version,department_id,
     action,status,stage,reason,first_director,second_director,finance_id,previous,proposed,profile_extensions,
     pending_code,version,create_by,create_time,update_by,update_time)
SELECT 860729000001021,'DEMO-SRM-SV02',@vendor1,1,0,0,1,@dept,
     'CHANGE','WITHDRAWN','FINANCE','DEMO · 复核新报价中的实收税点',NULL,NULL,@buyer,
     @srm_before_vendor,JSON_SET(@srm_before_vendor,'$.actualRate',11),JSON_OBJECT('values',JSON_OBJECT()),
     NULL,2,@actor,@stamp - INTERVAL 3 DAY,@actor,@stamp - INTERVAL 2 DAY WHERE @seed=1;
INSERT INTO partner_srm_profile_change
    (id,number,archive_id,archive_type,archive_version,extension_version,profile_version,department_id,
     action,status,stage,reason,first_director,second_director,finance_id,previous,proposed,profile_extensions,
     pending_code,version,create_by,create_time,update_by,update_time)
SELECT 860729000001022,'DEMO-SRM-SV03',@factory,2,0,0,1,@dept,
     'CHANGE','WITHDRAWN','FINANCE','DEMO · 新增绣花工艺，待样衣复核',NULL,NULL,@buyer,
     @srm_before_factory,JSON_SET(@srm_before_factory,'$.processCraft','车缝、整烫、绣花'),JSON_OBJECT('values',JSON_OBJECT()),
     NULL,2,@actor,@stamp - INTERVAL 1 DAY,@actor,@stamp - INTERVAL 12 HOUR WHERE @seed=1;
INSERT INTO partner_srm_profile_event (id,change_id,stage,decision,change_version,create_by,create_time)
SELECT 860729000001030,860729000001020,'DIRECTOR1','PENDING',1,@actor,@stamp - INTERVAL 5 DAY WHERE @seed=1;
INSERT INTO partner_srm_profile_event (id,change_id,stage,decision,change_version,create_by,create_time)
SELECT 860729000001031,860729000001020,'DIRECTOR1','WITHDRAWN',2,@actor,@stamp - INTERVAL 4 DAY WHERE @seed=1;
INSERT INTO partner_srm_profile_event (id,change_id,stage,decision,change_version,create_by,create_time)
SELECT 860729000001032,860729000001021,'FINANCE','PENDING',1,@actor,@stamp - INTERVAL 3 DAY WHERE @seed=1;
INSERT INTO partner_srm_profile_event (id,change_id,stage,decision,change_version,create_by,create_time)
SELECT 860729000001033,860729000001021,'FINANCE','WITHDRAWN',2,@actor,@stamp - INTERVAL 2 DAY WHERE @seed=1;
INSERT INTO partner_srm_profile_event (id,change_id,stage,decision,change_version,create_by,create_time)
SELECT 860729000001034,860729000001022,'FINANCE','PENDING',1,@actor,@stamp - INTERVAL 1 DAY WHERE @seed=1;
INSERT INTO partner_srm_profile_event (id,change_id,stage,decision,change_version,create_by,create_time)
SELECT 860729000001035,860729000001022,'FINANCE','WITHDRAWN',2,@actor,@stamp - INTERVAL 12 HOUR WHERE @seed=1;

-- 独立收款变更样本。@account_image 必须是测试经办人通过往来单位档案私有目录新上传的专用核对单。
-- 账户与申请均为停用公账，申请未审，不生成支付或结算凭证。
INSERT INTO partner_account
    (id,archive_id,payee,receiving_bank,bank_name,bank_account,account_type,status,invoice_type,invoice_tax_rate,
     actual_tax_rate,remark,create_by,create_time)
SELECT 860729000001040,@vendor1,'DEMO · 云棉织造','演示银行','演示银行南区支行','DEMOVOID0001',2,0,'SPECIAL',13,
     13,'DEMO · 虚拟停用账户，禁止付款',@uploader,@stamp - INTERVAL 30 DAY WHERE @seed=1;
INSERT INTO partner_account_change
    (id,number,supplier,archive_id,account_id,account_version,source_version,before_payee,payee,
     before_bank_account,bank_account,before_receiving_bank,receiving_bank,before_bank_name,bank_name,
     before_status,status,before_account_type,account_type,before_invoice_type,invoice_type,
     before_invoice_tax_rate,invoice_tax_rate,before_actual_tax_rate,actual_tax_rate,
     image_id,remark,approved,department_id,create_by,create_time)
SELECT 860729000001041,'DEMO-SRM-AC01',1,@vendor1,860729000001040,0,0,'DEMO · 云棉织造','DEMO · 云棉织造',
     'DEMOVOID0001','DEMOVOID0002','演示银行','演示银行','演示银行南区支行','演示银行北区支行',
     0,0,2,2,'SPECIAL','SPECIAL',13,13,13,13,
     @account_image,'DEMO · 核对开户行与账号变更，两者均为演示资料，禁止付款',0,@account_dept,@uploader,@stamp WHERE @seed=1;

-- 两个正式合作组合，一个兼供试单和一个加工厂试单。每家档案仅一个主要分类。
INSERT INTO partner_srm_relation
    (id,archive_id,category_id,primary_flag,cooperation_state,owner_id,enabled,formal_round,formal_time,state_time,version,create_by,create_time)
SELECT @rel1,@vendor1,@fabric_cat,1,'FORMAL',@actor,1,1,@stamp - INTERVAL 35 DAY,@stamp - INTERVAL 35 DAY,3,@actor,@stamp - INTERVAL 35 DAY WHERE @seed=1;
INSERT INTO partner_srm_relation
    (id,archive_id,category_id,primary_flag,cooperation_state,owner_id,enabled,formal_round,formal_time,state_time,version,create_by,create_time)
SELECT @rel2,@vendor2,@acc_cat,1,'FORMAL',@actor,1,1,@stamp - INTERVAL 4 DAY,@stamp - INTERVAL 4 DAY,1,@actor,@stamp - INTERVAL 4 DAY WHERE @seed=1;
INSERT INTO partner_srm_relation
    (id,archive_id,category_id,primary_flag,cooperation_state,owner_id,enabled,formal_round,formal_time,state_time,version,create_by,create_time)
SELECT @rel3,@vendor2,@fabric_cat,0,'TRIAL',@actor,1,0,NULL,@stamp - INTERVAL 3 DAY,1,@actor,@stamp - INTERVAL 3 DAY WHERE @seed=1;
INSERT INTO partner_srm_relation
    (id,archive_id,category_id,primary_flag,cooperation_state,owner_id,enabled,formal_round,formal_time,state_time,version,create_by,create_time)
SELECT @rel4,@factory,@factory_cat,1,'TRIAL',@actor,1,0,NULL,@stamp - INTERVAL 3 DAY,1,@actor,@stamp - INTERVAL 3 DAY WHERE @seed=1;
INSERT INTO partner_srm_relation_change
    (id,archive_id,department_id,relation_id,category_ids,category_path,action,status,previous_state,target_state,previous_owner_id,
     reason,opinion,approver_id,impact,relation_version,route,stage,primary_id,primary_version,number,version,create_by,create_time,update_by,update_time)
SELECT 860729000003021,@vendor2,@dept,@rel3,JSON_ARRAY(CAST(@fabric_cat AS CHAR)),@srm_admit_path,'STATE','RETURNED','TRIAL','FORMAL',@actor,
     'DEMO · 已收到加急面料小样，申请转正式','请先补齐洗水测试结果',@buyer,'申请时尚无未结业务',1,JSON_ARRAY(CAST(@buyer AS CHAR)),1,
     @rel2,1,'DEMO-SRM-R01',1,@actor,@stamp - INTERVAL 2 DAY,@buyer,@stamp - INTERVAL 1 DAY WHERE @seed=1;
INSERT INTO partner_srm_relation_decision (id,change_id,stage,decision,opinion,create_by,create_time)
SELECT 860729000003022,860729000003021,0,'RETURNED','请先补齐洗水测试结果',@buyer,@stamp - INTERVAL 1 DAY WHERE @seed=1;

-- 分类评分。仅引用归档样本，不发布规则，不设置中心权限或提醒。
SET @ss_rule = 860729000004001;
SET @ss_rule_no = (SELECT COALESCE(MAX(version_no),0) + 1 FROM partner_srm_rule);
SET @ss_items = '[
  {"code":"ypjq","center":"DEV","name":"样品交期","description":"按约定日期交样，核对延误和改样次数。","sort":1,"weight":30,"required":true},
  {"code":"sjjg","center":"DEV","name":"价格（设计）","description":"相同规格和起订量下对比打样费用。","sort":2,"weight":15,"required":true},
  {"code":"pz","center":"DEV","name":"品质","description":"核对手感、色差及样品一次合格情况。","sort":3,"weight":35,"required":true},
  {"code":"kfnl","center":"DEV","name":"开发能力","description":"评估新材料打样与修改建议的可行性。","sort":4,"weight":20,"required":true},
  {"code":"zl","center":"SUPPLY","name":"质量","description":"按到货检验与退货记录核对合格率。","sort":5,"weight":33,"required":true},
  {"code":"jq","center":"SUPPLY","name":"交期","description":"核对承诺交期内足量到货情况。","sort":6,"weight":27,"required":true},
  {"code":"scjg","center":"SUPPLY","name":"价格（生产）","description":"按相同数量、币种和含税条件比较大货单价。","sort":7,"weight":15,"required":false},
  {"code":"cnbz","center":"SUPPLY","name":"产能保障","description":"核对旺季可用产能和交付计划。","sort":8,"weight":10,"required":false},
  {"code":"xyph","center":"SUPPLY","name":"响应与配合","description":"核对异常反馈及补货处理时效。","sort":9,"weight":8,"required":false},
  {"code":"sclhx","center":"SUPPLY","name":"生产灵活性","description":"评估小批补单与临时调整的完成情况。","sort":10,"weight":7,"required":false}
]';
SET @ss_grades = '[
  {"grade":"S","total":9,"dev":8,"supply":8.5},
  {"grade":"A","total":8,"dev":7,"supply":7.5},
  {"grade":"B","total":7,"dev":6,"supply":6.5},
  {"grade":"C","total":6,"dev":5,"supply":5.5},
  {"grade":"D","total":5,"dev":4,"supply":4.5},
  {"grade":"E","total":0,"dev":0,"supply":0}
]';
INSERT INTO partner_srm_rule
    (id,name,scope,effective_date,dev_weight,supply_weight,min_coverage,items,grades,version_no,status,reason,published_time,version,create_by,create_time)
SELECT @ss_rule,'DEMO · 双中心首评（历史样本）','COMPANY',DATE(@stamp) - INTERVAL 60 DAY,40,60,60,@ss_items,@ss_grades,@ss_rule_no,'ARCHIVED',
     '仅供核对演示档案的评分历史，不影响现行规则。',@stamp - INTERVAL 60 DAY,2,@actor,@stamp - INTERVAL 61 DAY WHERE @seed=1;
INSERT INTO partner_srm_rule
    (id,name,scope,effective_date,dev_weight,supply_weight,min_coverage,items,grades,version_no,status,reason,published_time,version,create_by,create_time)
SELECT 860729000004002,'DEMO · 开发与供应链各占一半（试算）','SUPPLIER',DATE(@stamp),50,50,60,@ss_items,@ss_grades,@ss_rule_no + 1,'DRAFT',
     NULL,NULL,0,@actor,@stamp WHERE @seed=1;

-- 与组合、主档共用时间和展示名称。首评完成前综合暂定为 6，申请试算用实际分项。
SET @ss_init = JSON_SET(JSON_REMOVE(@ss_items,
    '$[0].sort','$[1].sort','$[2].sort','$[3].sort','$[4].sort','$[5].sort','$[6].sort','$[7].sort','$[8].sort','$[9].sort'),
    '$[0].score',6,'$[1].score',6,'$[2].score',6,'$[3].score',6,'$[4].score',6,
    '$[5].score',6,'$[6].score',6,'$[7].score',6,'$[8].score',6,'$[9].score',6);
SET @ss_dev = JSON_SET(@ss_init,
    '$[0].oldScore',6,'$[0].score',9,'$[1].oldScore',6,'$[1].score',8,
    '$[2].oldScore',6,'$[2].score',8,'$[3].oldScore',6,'$[3].score',9);
SET @ss_final = JSON_SET(@ss_dev,
    '$[4].oldScore',6,'$[4].score',8,'$[5].oldScore',6,'$[5].score',8,
    '$[6].oldScore',6,'$[6].score',8,'$[7].oldScore',6,'$[7].score',9,
    '$[8].oldScore',6,'$[8].score',7,'$[9].oldScore',6,'$[9].score',8);
SET @ss_name1 = (SELECT name FROM partner_archive WHERE id=@vendor1 AND deleted=0);
SET @ss_name2 = (SELECT name FROM partner_archive WHERE id=@vendor2 AND deleted=0);
SET @ss_name4 = (SELECT name FROM partner_archive WHERE id=@factory AND deleted=0);
SET @ss_dept = (SELECT department_name FROM department WHERE id=@dept AND deleted=0);
SET @ss_fabric = (SELECT CONCAT_WS(' / ',main_name,first_name,name) FROM partner_srm_category WHERE id=@fabric_cat);
SET @ss_acc = (SELECT CONCAT_WS(' / ',main_name,first_name,name) FROM partner_srm_category WHERE id=@acc_cat);
SET @ss_factory = (SELECT CONCAT_WS(' / ',main_name,first_name,name) FROM partner_srm_category WHERE id=@factory_cat);
SET @ss_t1 = (SELECT create_time FROM partner_srm_relation WHERE id=@rel1);
SET @ss_t2 = (SELECT create_time FROM partner_srm_relation WHERE id=@rel2);
SET @ss_t3 = (SELECT create_time FROM partner_srm_relation WHERE id=@rel3);
SET @ss_t4 = (SELECT create_time FROM partner_srm_relation WHERE id=@rel4);
SET @ss_start1 = (SELECT formal_time FROM partner_srm_relation WHERE id=@rel1);
SET @ss_start2 = (SELECT formal_time FROM partner_srm_relation WHERE id=@rel2);
SET @ss_done1 = @ss_start1 + INTERVAL 2 DAY;
SET @ss_done2 = @ss_start1 + INTERVAL 4 DAY;
SET @ss_app1 = 860729000004021;
SET @ss_app2 = 860729000004022;
SET @ss_remark1 = '样品按时送达，手感符合要求，可提高首样对色准确度。';
SET @ss_remark2 = '按期交货，旺季备机充足，补单反馈仍需提速。';
SET @ss_pending = '初始化，待双中心首次评分';
SET @ss_reason = '升 S 还差综合 0.8 分、供应链 0.5 分';

INSERT INTO partner_srm_score_application
    (id,relation_id,archive_id,archive_name,category_name,application_no,department_name,rule_id,center,center_version,other_version,
     remark,status,opinion,dev_score,supply_score,total_score,effective_grade,decision_time,application_type,score_version,version,
     approver_id,department_id,decision_by,create_by,create_time,update_by,update_time)
SELECT @ss_app1,@rel1,@vendor1,@ss_name1,@ss_fabric,'DEMO-SRM-SC01',@ss_dept,@ss_rule,'DEV',0,0,
     @ss_remark1,'APPROVED','DEMO · 样品与开发记录一致，同意首评。',8.5,6,7,'C',@ss_done1,'FIRST',1,2,
     @designer,@dept,@designer,@actor,@ss_start1 + INTERVAL 1 DAY,@designer,@ss_done1 WHERE @seed=1;
INSERT INTO partner_srm_score_application
    (id,relation_id,archive_id,archive_name,category_name,application_no,department_name,rule_id,center,center_version,other_version,
     remark,status,opinion,dev_score,supply_score,total_score,effective_grade,decision_time,application_type,score_version,version,
     approver_id,department_id,decision_by,create_by,create_time,update_by,update_time)
SELECT @ss_app2,@rel1,@vendor1,@ss_name1,@ss_fabric,'DEMO-SRM-SC02',@ss_dept,@ss_rule,'SUPPLY',0,1,
     @ss_remark2,'APPROVED','DEMO · 已核对交付与质量记录，同意首评。',8.5,8,8.2,'A',@ss_done2,'FIRST',2,3,
     @buyer,@dept,@buyer,@actor,@ss_start1 + INTERVAL 3 DAY,@buyer,@ss_done2 WHERE @seed=1;
INSERT INTO partner_srm_score_assignment
    (id,application_id,previous_approver_id,approver_id,opinion,version,create_by,create_time)
SELECT 860729000004023,@ss_app2,@designer,@buyer,'DEMO · 供应链中心负责人调整，转交新负责人复核。',2,@buyer,@ss_start1 + INTERVAL 78 HOUR WHERE @seed=1;
INSERT INTO partner_srm_score_item
    (id,code,name,description,weight,center,required,old_score,score,application_id,create_by,create_time)
SELECT 860729000004031,'ypjq','样品交期',JSON_UNQUOTE(JSON_EXTRACT(@ss_items,'$[0].description')),30,'DEV',1,6,9,@ss_app1,@actor,@ss_start1 + INTERVAL 1 DAY WHERE @seed=1;
INSERT INTO partner_srm_score_item
    (id,code,name,description,weight,center,required,old_score,score,application_id,create_by,create_time)
SELECT 860729000004032,'sjjg','价格（设计）',JSON_UNQUOTE(JSON_EXTRACT(@ss_items,'$[1].description')),15,'DEV',1,6,8,@ss_app1,@actor,@ss_start1 + INTERVAL 1 DAY WHERE @seed=1;
INSERT INTO partner_srm_score_item
    (id,code,name,description,weight,center,required,old_score,score,application_id,create_by,create_time)
SELECT 860729000004033,'pz','品质',JSON_UNQUOTE(JSON_EXTRACT(@ss_items,'$[2].description')),35,'DEV',1,6,8,@ss_app1,@actor,@ss_start1 + INTERVAL 1 DAY WHERE @seed=1;
INSERT INTO partner_srm_score_item
    (id,code,name,description,weight,center,required,old_score,score,application_id,create_by,create_time)
SELECT 860729000004034,'kfnl','开发能力',JSON_UNQUOTE(JSON_EXTRACT(@ss_items,'$[3].description')),20,'DEV',1,6,9,@ss_app1,@actor,@ss_start1 + INTERVAL 1 DAY WHERE @seed=1;
INSERT INTO partner_srm_score_item
    (id,code,name,description,weight,center,required,old_score,score,application_id,create_by,create_time)
SELECT 860729000004035,'zl','质量',JSON_UNQUOTE(JSON_EXTRACT(@ss_items,'$[4].description')),33,'SUPPLY',1,6,8,@ss_app2,@actor,@ss_start1 + INTERVAL 3 DAY WHERE @seed=1;
INSERT INTO partner_srm_score_item
    (id,code,name,description,weight,center,required,old_score,score,application_id,create_by,create_time)
SELECT 860729000004036,'jq','交期',JSON_UNQUOTE(JSON_EXTRACT(@ss_items,'$[5].description')),27,'SUPPLY',1,6,8,@ss_app2,@actor,@ss_start1 + INTERVAL 3 DAY WHERE @seed=1;
INSERT INTO partner_srm_score_item
    (id,code,name,description,weight,center,required,old_score,score,application_id,create_by,create_time)
SELECT 860729000004037,'scjg','价格（生产）',JSON_UNQUOTE(JSON_EXTRACT(@ss_items,'$[6].description')),15,'SUPPLY',0,6,8,@ss_app2,@actor,@ss_start1 + INTERVAL 3 DAY WHERE @seed=1;
INSERT INTO partner_srm_score_item
    (id,code,name,description,weight,center,required,old_score,score,application_id,create_by,create_time)
SELECT 860729000004038,'cnbz','产能保障',JSON_UNQUOTE(JSON_EXTRACT(@ss_items,'$[7].description')),10,'SUPPLY',0,6,9,@ss_app2,@actor,@ss_start1 + INTERVAL 3 DAY WHERE @seed=1;
INSERT INTO partner_srm_score_item
    (id,code,name,description,weight,center,required,old_score,score,application_id,create_by,create_time)
SELECT 860729000004039,'xyph','响应与配合',JSON_UNQUOTE(JSON_EXTRACT(@ss_items,'$[8].description')),8,'SUPPLY',0,6,7,@ss_app2,@actor,@ss_start1 + INTERVAL 3 DAY WHERE @seed=1;
INSERT INTO partner_srm_score_item
    (id,code,name,description,weight,center,required,old_score,score,application_id,create_by,create_time)
SELECT 860729000004040,'sclhx','生产灵活性',JSON_UNQUOTE(JSON_EXTRACT(@ss_items,'$[9].description')),7,'SUPPLY',0,6,8,@ss_app2,@actor,@ss_start1 + INTERVAL 3 DAY WHERE @seed=1;

INSERT INTO partner_srm_score
    (id,relation_id,rule_id,dev_version,supply_version,dev_manual,supply_manual,dev_score,supply_score,total_score,dev_coverage,supply_coverage,
     dev_remark,supply_remark,auto_grade,effective_grade,grade_source,grade_reason,effective_time,application_id,operation,version,
     item_values,create_by,create_time,update_by,update_time)
SELECT 860729000004011,@rel1,@ss_rule,1,1,1,1,8.5,8,8.2,100,100,@ss_remark1,@ss_remark2,'A','A','AUTO',@ss_reason,@ss_done2,@ss_app2,'APPROVED',3,
     @ss_final,@actor,@ss_t1,@buyer,@ss_done2 WHERE @seed=1;
INSERT INTO partner_srm_score
    (id,relation_id,rule_id,dev_version,supply_version,dev_manual,supply_manual,dev_score,supply_score,total_score,dev_coverage,supply_coverage,
     dev_remark,supply_remark,auto_grade,effective_grade,grade_source,grade_reason,effective_time,application_id,operation,version,
     item_values,create_by,create_time,update_by,update_time)
SELECT 860729000004012,@rel2,@ss_rule,0,0,0,0,6,6,6,100,100,NULL,NULL,'C','C','INITIAL',@ss_pending,@ss_t2,NULL,'INIT',1,@ss_init,@actor,@ss_t2,@actor,@ss_t2 WHERE @seed=1;
INSERT INTO partner_srm_score
    (id,relation_id,rule_id,dev_version,supply_version,dev_manual,supply_manual,dev_score,supply_score,total_score,dev_coverage,supply_coverage,
     dev_remark,supply_remark,auto_grade,effective_grade,grade_source,grade_reason,effective_time,application_id,operation,version,
     item_values,create_by,create_time,update_by,update_time)
SELECT 860729000004013,@rel3,@ss_rule,0,0,0,0,6,6,6,100,100,NULL,NULL,'C','C','INITIAL',@ss_pending,@ss_t3,NULL,'INIT',1,@ss_init,@actor,@ss_t3,@actor,@ss_t3 WHERE @seed=1;
INSERT INTO partner_srm_score
    (id,relation_id,rule_id,dev_version,supply_version,dev_manual,supply_manual,dev_score,supply_score,total_score,dev_coverage,supply_coverage,
     dev_remark,supply_remark,auto_grade,effective_grade,grade_source,grade_reason,effective_time,application_id,operation,version,
     item_values,create_by,create_time,update_by,update_time)
SELECT 860729000004014,@rel4,@ss_rule,0,0,0,0,6,6,6,100,100,NULL,NULL,'C','C','INITIAL',@ss_pending,@ss_t4,NULL,'INIT',1,@ss_init,@actor,@ss_t4,@actor,@ss_t4 WHERE @seed=1;
INSERT INTO partner_srm_score_history
    (id,relation_id,rule_id,dev_version,supply_version,dev_manual,supply_manual,dev_score,supply_score,total_score,dev_coverage,supply_coverage,
     dev_remark,supply_remark,auto_grade,effective_grade,grade_source,grade_reason,effective_time,application_id,operation,version,
     item_values,archive_id,category_id,archive_name,category_name,cooperation_state,primary_flag,create_by,create_time)
SELECT 860729000004051,@rel1,@ss_rule,0,0,0,0,6,6,6,100,100,NULL,NULL,'C','C','INITIAL',@ss_pending,@ss_t1,NULL,'INIT',1,
     @ss_init,@vendor1,@fabric_cat,@ss_name1,@ss_fabric,'FORMAL',1,@actor,@ss_t1 WHERE @seed=1;
INSERT INTO partner_srm_score_history
    (id,relation_id,rule_id,dev_version,supply_version,dev_manual,supply_manual,dev_score,supply_score,total_score,dev_coverage,supply_coverage,
     dev_remark,supply_remark,auto_grade,effective_grade,grade_source,grade_reason,effective_time,application_id,operation,version,
     item_values,archive_id,category_id,archive_name,category_name,cooperation_state,primary_flag,create_by,create_time)
SELECT 860729000004052,@rel1,@ss_rule,1,0,1,0,8.5,6,6,100,100,@ss_remark1,NULL,'C','C','INITIAL',@ss_pending,@ss_done1,@ss_app1,'APPROVED',2,
     @ss_dev,@vendor1,@fabric_cat,@ss_name1,@ss_fabric,'FORMAL',1,@designer,@ss_done1 WHERE @seed=1;
INSERT INTO partner_srm_score_history
    (id,relation_id,rule_id,dev_version,supply_version,dev_manual,supply_manual,dev_score,supply_score,total_score,dev_coverage,supply_coverage,
     dev_remark,supply_remark,auto_grade,effective_grade,grade_source,grade_reason,effective_time,application_id,operation,version,
     item_values,archive_id,category_id,archive_name,category_name,cooperation_state,primary_flag,create_by,create_time)
SELECT 860729000004053,@rel1,@ss_rule,1,1,1,1,8.5,8,8.2,100,100,@ss_remark1,@ss_remark2,'A','A','AUTO',@ss_reason,@ss_done2,@ss_app2,'APPROVED',3,
     @ss_final,@vendor1,@fabric_cat,@ss_name1,@ss_fabric,'FORMAL',1,@buyer,@ss_done2 WHERE @seed=1;
INSERT INTO partner_srm_score_history
    (id,relation_id,rule_id,dev_version,supply_version,dev_manual,supply_manual,dev_score,supply_score,total_score,dev_coverage,supply_coverage,
     dev_remark,supply_remark,auto_grade,effective_grade,grade_source,grade_reason,effective_time,application_id,operation,version,
     item_values,archive_id,category_id,archive_name,category_name,cooperation_state,primary_flag,create_by,create_time)
SELECT 860729000004054,@rel2,@ss_rule,0,0,0,0,6,6,6,100,100,NULL,NULL,'C','C','INITIAL',@ss_pending,@ss_t2,NULL,'INIT',1,
     @ss_init,@vendor2,@acc_cat,@ss_name2,@ss_acc,'FORMAL',1,@actor,@ss_t2 WHERE @seed=1;
INSERT INTO partner_srm_score_history
    (id,relation_id,rule_id,dev_version,supply_version,dev_manual,supply_manual,dev_score,supply_score,total_score,dev_coverage,supply_coverage,
     dev_remark,supply_remark,auto_grade,effective_grade,grade_source,grade_reason,effective_time,application_id,operation,version,
     item_values,archive_id,category_id,archive_name,category_name,cooperation_state,primary_flag,create_by,create_time)
SELECT 860729000004055,@rel3,@ss_rule,0,0,0,0,6,6,6,100,100,NULL,NULL,'C','C','INITIAL',@ss_pending,@ss_t3,NULL,'INIT',1,
     @ss_init,@vendor2,@fabric_cat,@ss_name2,@ss_fabric,'TRIAL',0,@actor,@ss_t3 WHERE @seed=1;
INSERT INTO partner_srm_score_history
    (id,relation_id,rule_id,dev_version,supply_version,dev_manual,supply_manual,dev_score,supply_score,total_score,dev_coverage,supply_coverage,
     dev_remark,supply_remark,auto_grade,effective_grade,grade_source,grade_reason,effective_time,application_id,operation,version,
     item_values,archive_id,category_id,archive_name,category_name,cooperation_state,primary_flag,create_by,create_time)
SELECT 860729000004056,@rel4,@ss_rule,0,0,0,0,6,6,6,100,100,NULL,NULL,'C','C','INITIAL',@ss_pending,@ss_t4,NULL,'INIT',1,
     @ss_init,@factory,@factory_cat,@ss_name4,@ss_factory,'TRIAL',1,@actor,@ss_t4 WHERE @seed=1;

-- 没有配置统一天数时不推算截止日，待办按本轮转正式的日期、当前维护人和引入人归属。
INSERT INTO partner_srm_review
    (id,relation_id,archive_id,archive_type,archive_name,category_path,formal_round,kind,center,period_start,status,
     owner_id,receiver_id,score_version,version,create_by,create_time,update_by,update_time)
SELECT 860729000004061,@rel1,@vendor1,1,@ss_name1,@ss_fabric,1,'FIRST','DEV',DATE(@ss_start1),'APPROVED',
     @actor,@actor,0,1,@actor,@ss_start1,@designer,@ss_done1 WHERE @seed=1;
INSERT INTO partner_srm_review
    (id,relation_id,archive_id,archive_type,archive_name,category_path,formal_round,kind,center,period_start,status,
     owner_id,receiver_id,score_version,version,create_by,create_time,update_by,update_time)
SELECT 860729000004062,@rel1,@vendor1,1,@ss_name1,@ss_fabric,1,'FIRST','SUPPLY',DATE(@ss_start1),'APPROVED',
     @actor,@actor,0,1,@actor,@ss_start1,@buyer,@ss_done2 WHERE @seed=1;
INSERT INTO partner_srm_review
    (id,relation_id,archive_id,archive_type,archive_name,category_path,formal_round,kind,center,period_start,status,
     owner_id,receiver_id,score_version,version,create_by,create_time,update_by,update_time)
SELECT 860729000004063,@rel2,@vendor2,1,@ss_name2,@ss_acc,1,'FIRST','DEV',DATE(@ss_start2),'PENDING',
     @actor,@actor,0,0,@actor,@ss_start2,0,NULL WHERE @seed=1;
INSERT INTO partner_srm_review
    (id,relation_id,archive_id,archive_type,archive_name,category_path,formal_round,kind,center,period_start,status,
     owner_id,receiver_id,score_version,version,create_by,create_time,update_by,update_time)
SELECT 860729000004064,@rel2,@vendor2,1,@ss_name2,@ss_acc,1,'FIRST','SUPPLY',DATE(@ss_start2),'PENDING',
     @actor,@actor,0,0,@actor,@ss_start2,0,NULL WHERE @seed=1;
INSERT INTO partner_srm_review_result
    (id,review_id,application_id,score_version,completed_time,completed_by,create_by,create_time)
SELECT 860729000004071,860729000004061,@ss_app1,1,@ss_done1,@designer,@designer,@ss_done1 WHERE @seed=1;
INSERT INTO partner_srm_review_result
    (id,review_id,application_id,score_version,completed_time,completed_by,create_by,create_time)
SELECT 860729000004072,860729000004062,@ss_app2,1,@ss_done2,@buyer,@buyer,@ss_done2 WHERE @seed=1;

-- 三个独立物料档案只复用基础 DEMO 图片和字典。供货分类取原节点的唯一映射。
SET @srm_meter = (SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id
    WHERE t.dict_code='product_unit' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='米');
SET @srm_piece = (SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id
    WHERE t.dict_code='product_unit' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='粒');
SET @srm_item_time = @stamp - INTERVAL 65 MINUTE;
SET @srm_transfer_time = @stamp - INTERVAL 20 MINUTE;
SET @srm_purchase_time = @stamp - INTERVAL 5 MINUTE;

INSERT INTO material_item
    (id,code,name,category_id,accessory_flag,specifications,colors,purchase_unit_id,process_unit_id,composition,
     gram_weight,fabric_width,purchase_price,net_price,cost_price,supplier_id,supplier_name,supplier_code,
     min_order,lead_days,loss_rate,image_ids,remark,version,department_id,create_by,create_time,update_by,update_time)
SELECT @fabric,'DEMO-SRM-ML01','DEMO · 全棉斜纹布',@mat_fabric,0,'["150cm"]','["DEMO-01"]',@srm_meter,@srm_meter,
     '棉100%',220,150,24,21.2389,21.60,@vendor1,'DEMO · 云棉织造','YM-150',
     50,7,3,'["860723000000133"]','DEMO · 同缸采购，转供后按藏青样卡复核色差。',1,@dept,@actor,@srm_item_time,@actor,@srm_transfer_time WHERE @seed=1;
INSERT INTO material_item
    (id,code,name,category_id,accessory_flag,specifications,colors,purchase_unit_id,process_unit_id,composition,
     gram_weight,fabric_width,purchase_price,net_price,cost_price,supplier_id,supplier_name,supplier_code,
     min_order,lead_days,loss_rate,image_ids,remark,version,department_id,create_by,create_time,update_by,update_time)
SELECT @accessory,'DEMO-SRM-FL01','DEMO · 哑光四眼扣',@mat_acc,1,'["15mm"]','["DEMO-01"]',@srm_piece,@srm_piece,
     '树脂',NULL,NULL,0.35,0.3097,0.315,@vendor2,'DEMO · 海棠纺配','HT-15',
     500,5,2,'["860723000000135"]','DEMO · 大货前核对孔距与色样。',0,@dept,@actor,@srm_item_time,0,NULL WHERE @seed=1;
INSERT INTO material_item
    (id,code,name,category_id,accessory_flag,specifications,colors,purchase_unit_id,process_unit_id,composition,
     gram_weight,fabric_width,purchase_price,net_price,cost_price,supplier_id,supplier_name,supplier_code,
     min_order,lead_days,loss_rate,image_ids,remark,version,department_id,create_by,create_time,update_by,update_time)
SELECT 860729000002003,'DEMO-SRM-ML02','DEMO · 棉布试样',@mat_fabric,0,'["145cm"]','["DEMO-02"]',@srm_meter,@srm_meter,
     '棉100%',180,145,NULL,NULL,NULL,NULL,NULL,NULL,
     NULL,NULL,NULL,'["860723000000134"]','DEMO · 主供待定，试样通过后补充供应商及采购价。',0,@dept,@actor,@srm_item_time,0,NULL WHERE @seed=1;

INSERT INTO material_item_spec
    (id,item_id,sort_order,name,code,default_spec,spec_price,spec_weight,spec_width,spec_diameter,remark,create_by,create_time)
SELECT 860729000002011,@fabric,0,'150cm','ML150',1,24,220,'150cm',NULL,'有效门幅',@actor,@srm_item_time WHERE @seed=1;
INSERT INTO material_item_spec
    (id,item_id,sort_order,name,code,default_spec,spec_price,spec_weight,spec_width,spec_diameter,remark,create_by,create_time)
SELECT 860729000002012,@accessory,0,'15mm','FL15',1,0.35,NULL,NULL,'15mm','纽扣外径',@actor,@srm_item_time WHERE @seed=1;
INSERT INTO material_item_spec
    (id,item_id,sort_order,name,code,default_spec,spec_price,spec_weight,spec_width,spec_diameter,remark,create_by,create_time)
SELECT 860729000002019,860729000002003,0,'145cm','ML145',1,NULL,180,'145cm',NULL,'试样门幅',@actor,@srm_item_time WHERE @seed=1;
INSERT INTO material_item_file_note (id,item_id,sort_order,image_flag,file_id,name,remark,create_by,create_time)
SELECT 860729000002013,@fabric,0,1,860723000000133,'藏青斜纹样卡','自然光下核色',@actor,@srm_item_time WHERE @seed=1;
INSERT INTO material_item_file_note (id,item_id,sort_order,image_flag,file_id,name,remark,create_by,create_time)
SELECT 860729000002014,@accessory,0,1,860723000000135,'四眼树脂扣','哑光表面',@actor,@srm_item_time WHERE @seed=1;
INSERT INTO material_item_file_note (id,item_id,sort_order,image_flag,file_id,name,remark,create_by,create_time)
SELECT 860729000002020,860729000002003,0,1,860723000000134,'焦糖色棉布','试样待确认',@actor,@srm_item_time WHERE @seed=1;
INSERT INTO material_item_element (id,item_id,sort_order,level_name,name,name_en,ratio,create_by,create_time)
SELECT 860729000002015,@fabric,0,'面层','棉','Cotton',100,@actor,@srm_item_time WHERE @seed=1;
INSERT INTO material_item_attribute (id,item_id,sort_order,name,value_text,create_by,create_time)
SELECT 860729000002016,@fabric,0,'织法','斜纹',@actor,@srm_item_time WHERE @seed=1;
INSERT INTO material_item_attribute (id,item_id,sort_order,name,value_text,create_by,create_time)
SELECT 860729000002017,@accessory,0,'孔数','四孔',@actor,@srm_item_time WHERE @seed=1;
INSERT INTO material_item_supplier_history
    (id,material_id,previous_supplier_id,next_supplier_id,material_version,create_by,create_time)
SELECT 860729000002018,@fabric,@vendor2,@vendor1,1,@actor,@srm_transfer_time WHERE @seed=1;

-- 仅供本批 DEMO 物料与供方使用。价档与询价单独维护，没有调用定标转价或调整其他物料。
INSERT INTO material_pricing
    (id,material_id,supplier_id,currency_id,unit_name,spec,color_code,supplier_color_code,supplier_color,
     min_qty,price,valid_from,remark,status,version,create_by,create_time,update_by,update_time)
SELECT 860729000002031,@fabric,@vendor1,860723000001001,'米','150cm','DEMO-01','YM-N01','藏青',
     50,24,DATE(@srm_item_time),'DEMO · 常规交期，全棉斜纹布','APPROVED',1,@actor,@srm_item_time,@actor,@srm_transfer_time WHERE @seed=1;
INSERT INTO material_pricing
    (id,material_id,supplier_id,currency_id,unit_name,spec,color_code,supplier_color_code,supplier_color,
     min_qty,price,valid_from,remark,status,version,create_by,create_time,update_by,update_time)
SELECT 860729000002032,@accessory,@vendor2,860723000001001,'粒','15mm','DEMO-01','HT-N15','藏青',
     500,0.35,DATE(@srm_item_time),'DEMO · 现模四眼扣','APPROVED',1,@actor,@srm_item_time,@actor,@srm_transfer_time WHERE @seed=1;
INSERT INTO material_pricing
    (id,material_id,supplier_id,currency_id,unit_name,spec,color_code,supplier_color_code,supplier_color,
     min_qty,price,valid_from,remark,status,version,create_by,create_time,update_by,update_time)
SELECT 860729000002033,@fabric,@vendor2,860723000001001,'米','150cm','DEMO-01','HT-N01','藏青',
     50,24.60,DATE(@srm_item_time),'DEMO · 加急备选价','APPROVED',1,@actor,@srm_item_time,@actor,@srm_transfer_time WHERE @seed=1;
INSERT INTO material_pricing_part (id,pricing_id,position_no,kind,code,name,quantity,price,remark,create_by,create_time)
SELECT 860729000002041,860729000002031,1,'FACE','YM-C32','精梳棉纱',0.33,40,'每米用纱 0.33 千克',@actor,@srm_item_time WHERE @seed=1;
INSERT INTO material_pricing_part (id,pricing_id,position_no,kind,code,name,quantity,price,remark,create_by,create_time)
SELECT 860729000002042,860729000002031,2,'OTHER',NULL,'织染及整理',NULL,10.80,'每米计价',@actor,@srm_item_time WHERE @seed=1;

-- 两张独立采购草稿只用于联查，不审核、不占用申购额度、不产生应付或库存流水。
INSERT INTO trade_order
    (id,kind,department_id,order_date,delivery_date,party_id,party_name,order_no,status,total_qty,total_amount,
     local_amount,currency_id,currency_name,exchange_rate,remark,create_by,create_time)
SELECT 860729000002051,'FABRIC_PURCHASE',@dept,DATE(@srm_purchase_time),DATE(@srm_purchase_time)+INTERVAL 7 DAY,
     @vendor1,'DEMO · 云棉织造','DEMO-SRM-FC01','DRAFT',100,2400,2400,860723000001001,'人民币（示例）',1,
     'DEMO · 确认同缸供货后再下单。',@actor,@srm_purchase_time WHERE @seed=1;
INSERT INTO trade_order
    (id,kind,department_id,order_date,delivery_date,party_id,party_name,order_no,status,total_qty,total_amount,
     local_amount,currency_id,currency_name,exchange_rate,remark,create_by,create_time)
SELECT 860729000002052,'ACCESSORY_PURCHASE',@dept,DATE(@srm_purchase_time),DATE(@srm_purchase_time)+INTERVAL 5 DAY,
     @vendor2,'DEMO · 海棠纺配','DEMO-SRM-AC01','DRAFT',1000,350,350,860723000001001,'人民币（示例）',1,
     'DEMO · 大货前核对扣样。',@actor,@srm_purchase_time WHERE @seed=1;
INSERT INTO trade_order_line
    (id,order_id,position_no,item_id,item_code,item_name,spec,color,color_code,unit_name,quantity,price,amount,due_date,create_by,create_time)
SELECT 860729000002061,860729000002051,1,@fabric,'DEMO-SRM-ML01','DEMO · 全棉斜纹布','150cm','藏青','DEMO-01',
     '米',100,24,2400,DATE(@srm_purchase_time)+INTERVAL 7 DAY,@actor,@srm_purchase_time WHERE @seed=1;
INSERT INTO trade_order_line
    (id,order_id,position_no,item_id,item_code,item_name,spec,color,color_code,unit_name,quantity,price,amount,due_date,create_by,create_time)
SELECT 860729000002062,860729000002052,1,@accessory,'DEMO-SRM-FL01','DEMO · 哑光四眼扣','15mm','藏青','DEMO-01',
     '粒',1000,0.35,350,DATE(@srm_purchase_time)+INTERVAL 5 DAY,@actor,@srm_purchase_time WHERE @seed=1;

-- 工装夹克样单只用于本次内部询价，不送厂、不财审、不生成采购或库存流水。
INSERT INTO sample_document
    (id,number,kind,status,department_id,biz_date,style_id,customer_id,due_date,sample_type,remark,version,create_by,create_time)
SELECT 860729000005061,'DEMO-SRM-S01','order','APPROVED',@dept,DATE(@stamp - INTERVAL 1 HOUR),860723000000300,860724000002030,
     DATE(@stamp) + INTERVAL 14 DAY,'初样','DEMO · 工装夹克试制，核对门襟压条和纽扣两种方案',1,@actor,@stamp - INTERVAL 1 HOUR WHERE @seed=1;

INSERT INTO sample_line
    (id,document_id,biz_seq,quantity,color,biz_size,create_by,create_time)
SELECT 860729000005062,860729000005061,1,2,'藏青','M',@actor,@stamp - INTERVAL 1 HOUR WHERE @seed=1;

INSERT INTO sample_detail
    (id,document_id,detail_group,biz_seq,material_id,quantity,spec,usage_name,loss_rate,create_by,create_time)
SELECT 860729000005063,860729000005061,'materials',1,@fabric,1.95,'150cm','衣身及门襟压条',3,@actor,@stamp - INTERVAL 1 HOUR WHERE @seed=1;
INSERT INTO sample_detail
    (id,document_id,detail_group,biz_seq,material_id,quantity,spec,usage_name,loss_rate,create_by,create_time)
SELECT 860729000005064,860729000005061,'materials',2,@accessory,6,'15mm','门襟纽扣',0,@actor,@stamp - INTERVAL 1 HOUR WHERE @seed=1;

-- 第一单两家含税报价，换标后关闭。第二单留一行待报价和一行待分配，沿用公司内部询价开关。
INSERT INTO partner_srm_bid
    (id,bid_no,department_id,sample_id,designer_id,team_name,process_no,description,need_sample,sample_date,deadline,
     status,version,create_by,create_time,update_by,update_time)
SELECT 860729000005001,'DEMO-SRM-B01',@dept,860729000005061,@actor,'DEMO · 夹克开发组','01',
     '藏青门襟压条比价，核对定标及交期调整后的换标结果',1,DATE(@stamp) + INTERVAL 8 DAY,@stamp - INTERVAL 30 MINUTE,
     'CLOSED',9,@actor,@stamp - INTERVAL 50 MINUTE,@actor,@stamp - INTERVAL 10 MINUTE WHERE @seed=1;
INSERT INTO partner_srm_bid
    (id,bid_no,department_id,sample_id,designer_id,team_name,process_no,description,need_sample,sample_date,deadline,
     status,version,create_by,create_time,update_by,update_time)
SELECT 860729000005002,'DEMO-SRM-B02',@dept,860729000005061,@actor,'DEMO · 夹克开发组','02',
     '核价哑光四眼扣金属替代方案和领口包边用布',1,DATE(@stamp) + INTERVAL 12 DAY,@stamp + INTERVAL 7 DAY,
     'OPEN',1,@actor,@stamp - INTERVAL 5 MINUTE,@actor,@stamp - INTERVAL 2 MINUTE WHERE @seed=1;

INSERT INTO partner_srm_bid_line
    (id,bid_id,kind,category_id,quantity,unit_name,spec,material,mold,width,technique,round_no,deadline,
     status,award_id,approver_id,create_by,create_time,update_by,update_time)
SELECT 860729000005011,860729000005001,'TRIM',@fabric_cat,100,'米',NULL,NULL,NULL,15,'150cm 全棉斜纹布斜裁，双折压条',1,
     @stamp - INTERVAL 30 MINUTE,'AWARDED',860729000005032,860723000000031,@actor,@stamp - INTERVAL 50 MINUTE,
     860723000000031,@stamp - INTERVAL 15 MINUTE WHERE @seed=1;
INSERT INTO partner_srm_bid_line
    (id,bid_id,kind,category_id,quantity,unit_name,spec,material,mold,width,technique,round_no,deadline,
     status,award_id,approver_id,create_by,create_time,update_by,update_time)
SELECT 860729000005012,860729000005002,'METAL',@acc_cat,1000,'粒','15mm 哑光四眼扣','锌合金','沿用现模',NULL,NULL,1,
     @stamp + INTERVAL 7 DAY,'WAITING',NULL,NULL,@actor,@stamp - INTERVAL 5 MINUTE,@actor,@stamp - INTERVAL 2 MINUTE WHERE @seed=1;
INSERT INTO partner_srm_bid_line
    (id,bid_id,kind,category_id,quantity,unit_name,spec,material,mold,width,technique,round_no,deadline,
     status,award_id,approver_id,create_by,create_time,update_by,update_time)
SELECT 860729000005013,860729000005002,'TRIM',@fabric_cat,50,'米',NULL,NULL,NULL,12,'全棉斜纹布斜裁，领口包边',1,
     @stamp + INTERVAL 7 DAY,'OPEN',NULL,NULL,@actor,@stamp - INTERVAL 5 MINUTE,0,NULL WHERE @seed=1;

INSERT INTO partner_srm_bid_assignment
    (id,bid_id,line_id,archive_id,round_no,withdrawn,reason,confirmed,create_by,create_time)
SELECT 860729000005021,860729000005001,860729000005011,@vendor1,1,0,'常规布料供应商，核对同色压条工艺',1,@actor,@stamp - INTERVAL 48 MINUTE WHERE @seed=1;
INSERT INTO partner_srm_bid_assignment
    (id,bid_id,line_id,archive_id,round_no,withdrawn,reason,confirmed,create_by,create_time)
SELECT 860729000005022,860729000005001,860729000005011,@vendor2,1,0,'补充快速出样方案，单独核对色差',1,@actor,@stamp - INTERVAL 47 MINUTE WHERE @seed=1;
INSERT INTO partner_srm_bid_assignment
    (id,bid_id,line_id,archive_id,round_no,withdrawn,reason,confirmed,create_by,create_time)
SELECT 860729000005023,860729000005002,860729000005012,@vendor2,1,0,'核对现模供货周期与表面处理',1,@actor,@stamp - INTERVAL 2 MINUTE WHERE @seed=1;

-- 凭证仅复用通用文件目录中的演示色样图，价格为虚构值。
INSERT INTO partner_srm_bid_quote
    (id,bid_id,line_id,assignment_id,archive_id,round_no,price,quantity,unit_name,currency_id,tax_included,tax_fee,
     mold_fee,allocated,delivery_date,proof_id,quality_note,remark,first_quote,total,source,create_by,create_time)
SELECT 860729000005031,860729000005001,860729000005011,860729000005021,@vendor1,1,24,100,'米',860723000001001,1,0,
     0,0,DATE(@stamp) + INTERVAL 7 DAY,860723000000133,'藏青同缸布，压条平整','常规交期，附演示色样',1,2400,'INTERNAL',@actor,@stamp - INTERVAL 40 MINUTE WHERE @seed=1;
INSERT INTO partner_srm_bid_quote
    (id,bid_id,line_id,assignment_id,archive_id,round_no,price,quantity,unit_name,currency_id,tax_included,tax_fee,
     mold_fee,allocated,delivery_date,proof_id,quality_note,remark,first_quote,total,source,create_by,create_time)
SELECT 860729000005032,860729000005001,860729000005011,860729000005022,@vendor2,1,24.60,100,'米',860723000001001,1,0,
     0,0,DATE(@stamp) + INTERVAL 3 DAY,860723000000133,'按同一藏青色样复核','含加急费用，附演示色样',1,2460,'INTERNAL',@actor,@stamp - INTERVAL 36 MINUTE WHERE @seed=1;

-- 两次申请与审批都归属既有禁用演示账号，仅留演示历史。没有待办、联动转价或外协引用。
INSERT INTO partner_srm_bid_event
    (id,bid_id,line_id,action,quote_id,old_quote_id,request_id,applicant_id,approver_id,reason,previous_status,confirmed,create_by,create_time)
SELECT 860729000005041,860729000005001,860729000005011,'AWARD',860729000005031,NULL,NULL,860723000000030,860723000000031,
     '按原交样日，两家均可按时交样，选含税总价较低的云棉织造','QUOTED',1,860723000000030,@stamp - INTERVAL 28 MINUTE WHERE @seed=1;
INSERT INTO partner_srm_bid_event
    (id,bid_id,line_id,action,quote_id,old_quote_id,request_id,applicant_id,approver_id,reason,previous_status,confirmed,create_by,create_time)
SELECT 860729000005042,860729000005001,860729000005011,'APPROVE',860729000005031,NULL,860729000005041,860723000000030,860723000000031,
     '比价口径一致，同意定标','PENDING',NULL,860723000000031,@stamp - INTERVAL 25 MINUTE WHERE @seed=1;
INSERT INTO partner_srm_bid_event
    (id,bid_id,line_id,action,quote_id,old_quote_id,request_id,applicant_id,approver_id,reason,previous_status,confirmed,create_by,create_time)
SELECT 860729000005043,860729000005001,860729000005011,'CHANGE',860729000005032,860729000005031,NULL,860723000000030,860723000000031,
     '评审提前四天，海棠纺配可在三天内出样，申请增加含税费用 60 元','AWARDED',1,860723000000030,@stamp - INTERVAL 20 MINUTE WHERE @seed=1;
INSERT INTO partner_srm_bid_event
    (id,bid_id,line_id,action,quote_id,old_quote_id,request_id,applicant_id,approver_id,reason,previous_status,confirmed,create_by,create_time)
SELECT 860729000005044,860729000005001,860729000005011,'APPROVE',860729000005032,860729000005031,860729000005043,860723000000030,860723000000031,
     '已核对提前交样安排，同意换标','PENDING',NULL,860723000000031,@stamp - INTERVAL 15 MINUTE WHERE @seed=1;
INSERT INTO partner_srm_bid_event
    (id,bid_id,line_id,action,quote_id,old_quote_id,request_id,applicant_id,approver_id,reason,previous_status,confirmed,create_by,create_time)
SELECT 860729000005045,860729000005001,NULL,'CLOSE',NULL,NULL,NULL,NULL,NULL,
     'DEMO · 比价演示结束，不转采购价或外协加工单',NULL,NULL,@actor,@stamp - INTERVAL 10 MINUTE WHERE @seed=1;

-- 监控按首存、后续改选、采购草稿分别留痕。采购未生效，不计入采购未选比例。
INSERT INTO partner_srm_selection
    (id,scene,event,source_id,source_no,line_id,item_id,item_code,item_name,archive_id,archive_code,archive_name,category_id,
     main_name,first_name,category_name,grade,state,operator_id,operator_name,department_name,occur_time,reason,confirmed,
     quality_count,exception,rule_id,score_version,department_id,source_department_id,source_creator_id,accessory_flag,
     source_version,relation_version,price,version,create_by,create_time)
SELECT s.event_id,s.scene,s.event,COALESCE(o.id,i.id),COALESCE(o.order_no,i.code),COALESCE(l.id,i.id),i.id,i.code,i.name,
       a.id,a.code,a.name,c.id,c.main_name,c.first_name,c.name,g.effective_grade,r.cooperation_state,@actor,u.real_name,@ss_dept,
       s.occur_time,s.reason,IF(a.id IS NULL,NULL,1),s.quality_count,IF(a.id IS NULL,'未选择供方',NULL),g.rule_id,g.version,
       @dept,@dept,@actor,i.accessory_flag,s.source_version,r.version,l.price,0,@actor,s.occur_time
FROM (
    SELECT 860729000006001 AS event_id,'MATERIAL' AS scene,'FIRST' AS event,@fabric AS item_id,@rel3 AS relation_id,
           NULL AS order_line_id,@srm_item_time AS occur_time,0 AS source_version,1 AS quality_count,'交样时间缩短，先试海棠加急布' AS reason
    UNION ALL SELECT 860729000006002,'MATERIAL','CHANGE',@fabric,@rel1,NULL,@srm_transfer_time,1,1,'大货转回常规供方，统一缸号'
    UNION ALL SELECT 860729000006003,'MATERIAL','FIRST',@accessory,@rel2,NULL,@srm_item_time,0,0,'沿用原模具，待首评'
    UNION ALL SELECT 860729000006004,'MATERIAL','FIRST',860729000002003,NULL,NULL,@srm_item_time,0,NULL,NULL
    UNION ALL SELECT 860729000006005,'PURCHASE','DRAFT',@fabric,@rel1,860729000002061,@srm_purchase_time,0,1,'常规交期整批采购'
    UNION ALL SELECT 860729000006006,'PURCHASE','DRAFT',@accessory,@rel2,860729000002062,@srm_purchase_time,0,0,'按原模具核对纽扣规格'
) s
JOIN material_item i ON i.id=s.item_id AND i.deleted=0
JOIN partner_srm_category_node n ON n.material_category_id=i.category_id
JOIN partner_srm_category c ON c.id=n.category_id AND c.enabled=1
JOIN `user` u ON u.id=@actor AND u.deleted=0
LEFT JOIN partner_srm_relation r ON r.id=s.relation_id AND r.category_id=c.id AND r.enabled=1
LEFT JOIN partner_archive a ON a.id=r.archive_id AND a.deleted=0
LEFT JOIN partner_srm_score g ON g.relation_id=r.id
LEFT JOIN trade_order_line l ON l.id=s.order_line_id AND l.deleted=0
LEFT JOIN trade_order o ON o.id=l.order_id AND o.deleted=0
WHERE @seed=1;

-- 虚构分类预检，一条路径匹配、一条名称缺层。仅预检，未接触外部系统，未生成成功映射。
SET @srm_old_time = DATE_FORMAT(@stamp - INTERVAL 2 HOUR,'%Y-%m-%d %H:%i:%s');
SET @srm_old1 = JSON_OBJECT('sourceId','DEMO-SRM-OLD01','sourceTime',@srm_old_time,'targetId',CAST(@fabric_cat AS CHAR),
    'code','DEMO-SRM-C01','mainName','面料','firstName','DEMO · 梭织面料','name','全棉斜纹');
SET @srm_old2 = JSON_OBJECT('sourceId','DEMO-SRM-OLD02','sourceTime',@srm_old_time,'targetId',CAST(@acc_cat AS CHAR),
    'code','DEMO-SRM-C02','mainName','辅料','name','旧版钮扣');
INSERT INTO partner_srm_migration
    (id,batch_no,source_system,object_type,template_version,cutoff_time,state,total_count,success_count,skip_count,fail_count,
     department_id,request_digest,version,create_by,create_time)
SELECT 860729000006011,'DEMO-SRM-MIG01','WEAVER','CATEGORY','SRM-1',@stamp,'CHECKED',2,0,0,1,
     @dept,SHA2(CONCAT('DEMO-SRM-MIG01',@stamp,@srm_old1,@srm_old2),256),0,@actor,@stamp WHERE @seed=1;
INSERT INTO partner_srm_migration_line
    (id,batch_id,line_no,source_system,object_type,source_id,source_time,source,resolved_id,target_version,result,difference,create_by,create_time)
SELECT 860729000006012,860729000006011,1,'WEAVER','CATEGORY','DEMO-SRM-OLD01',@srm_old_time,@srm_old1,@fabric_cat,0,'READY','映射已核对',@actor,@stamp WHERE @seed=1;
INSERT INTO partner_srm_migration_line
    (id,batch_id,line_no,source_system,object_type,source_id,source_time,source,resolved_id,target_version,result,difference,create_by,create_time)
SELECT 860729000006013,860729000006011,2,'WEAVER','CATEGORY','DEMO-SRM-OLD02',@srm_old_time,@srm_old2,NULL,NULL,'FAILED',
     '分类缺层、停用或路径不符，需核对规范目录和别名',@actor,@stamp WHERE @seed=1;

-- 核对每个主键，并验证同档唯一主要组合、当前评分、询价、账户凭据及选商事件。
INSERT INTO demo_srm_guard (ok)
SELECT (SELECT COUNT(*) FROM material_category WHERE id IN (860729000002004,860729000002005))=2
    AND (SELECT COUNT(*) FROM partner_srm_category WHERE id IN (860729000003001,860729000003002,860729000003003))=3
    AND (SELECT COUNT(*) FROM partner_srm_category_node WHERE id IN (860729000003004,860729000003005,860729000003006,860729000003007))=4
    AND (SELECT COUNT(*) FROM partner_archive WHERE id IN (860729000001001,860729000001002,860729000001003))=3
    AND (SELECT COUNT(*) FROM partner_supplier WHERE id IN (860729000001001,860729000001002))=2
    AND (SELECT COUNT(*) FROM partner_factory WHERE id IN (860729000001003))=1
    AND (SELECT COUNT(*) FROM partner_supplier_address WHERE id IN (860729000001010,860729000001011))=2
    AND (SELECT COUNT(*) FROM partner_srm_profile WHERE id IN (860729000001001,860729000001002,860729000001003))=3
    AND (SELECT COUNT(*) FROM partner_srm_profile_change WHERE id IN (860729000001020,860729000001021,860729000001022))=3
    AND (SELECT COUNT(*) FROM partner_srm_profile_event WHERE id IN (860729000001030,860729000001031,860729000001032,860729000001033,860729000001034,860729000001035))=6
    AND (SELECT COUNT(*) FROM partner_account WHERE id IN (860729000001040))=1
    AND (SELECT COUNT(*) FROM partner_account_change WHERE id IN (860729000001041))=1
    AND (SELECT COUNT(*) FROM partner_srm_relation WHERE id IN (860729000003011,860729000003012,860729000003013,860729000003014))=4
    AND (SELECT COUNT(*) FROM partner_srm_relation_change WHERE id IN (860729000003021))=1
    AND (SELECT COUNT(*) FROM partner_srm_relation_decision WHERE id IN (860729000003022))=1
    AND (SELECT COUNT(*) FROM partner_srm_rule WHERE id IN (860729000004001,860729000004002))=2
    AND (SELECT COUNT(*) FROM partner_srm_score_application WHERE id IN (860729000004021,860729000004022))=2
    AND (SELECT COUNT(*) FROM partner_srm_score_assignment WHERE id IN (860729000004023))=1
    AND (SELECT COUNT(*) FROM partner_srm_score_item WHERE id IN (860729000004031,860729000004032,860729000004033,860729000004034,860729000004035,860729000004036,860729000004037,860729000004038,860729000004039,860729000004040))=10
    AND (SELECT COUNT(*) FROM partner_srm_score WHERE id IN (860729000004011,860729000004012,860729000004013,860729000004014))=4
    AND (SELECT COUNT(*) FROM partner_srm_score_history WHERE id IN (860729000004051,860729000004052,860729000004053,860729000004054,860729000004055,860729000004056))=6
    AND (SELECT COUNT(*) FROM partner_srm_review WHERE id IN (860729000004061,860729000004062,860729000004063,860729000004064))=4
    AND (SELECT COUNT(*) FROM partner_srm_review_result WHERE id IN (860729000004071,860729000004072))=2
    AND (SELECT COUNT(*) FROM material_item WHERE id IN (860729000002001,860729000002002,860729000002003))=3
    AND (SELECT COUNT(*) FROM material_item_spec WHERE id IN (860729000002011,860729000002012,860729000002019))=3
    AND (SELECT COUNT(*) FROM material_item_file_note WHERE id IN (860729000002013,860729000002014,860729000002020))=3
    AND (SELECT COUNT(*) FROM material_item_element WHERE id IN (860729000002015))=1
    AND (SELECT COUNT(*) FROM material_item_attribute WHERE id IN (860729000002016,860729000002017))=2
    AND (SELECT COUNT(*) FROM material_item_supplier_history WHERE id IN (860729000002018))=1
    AND (SELECT COUNT(*) FROM material_pricing WHERE id IN (860729000002031,860729000002032,860729000002033))=3
    AND (SELECT COUNT(*) FROM material_pricing_part WHERE id IN (860729000002041,860729000002042))=2
    AND (SELECT COUNT(*) FROM trade_order WHERE id IN (860729000002051,860729000002052))=2
    AND (SELECT COUNT(*) FROM trade_order_line WHERE id IN (860729000002061,860729000002062))=2
    AND (SELECT COUNT(*) FROM sample_document WHERE id IN (860729000005061))=1
    AND (SELECT COUNT(*) FROM sample_line WHERE id IN (860729000005062))=1
    AND (SELECT COUNT(*) FROM sample_detail WHERE id IN (860729000005063,860729000005064))=2
    AND (SELECT COUNT(*) FROM partner_srm_bid WHERE id IN (860729000005001,860729000005002))=2
    AND (SELECT COUNT(*) FROM partner_srm_bid_line WHERE id IN (860729000005011,860729000005012,860729000005013))=3
    AND (SELECT COUNT(*) FROM partner_srm_bid_assignment WHERE id IN (860729000005021,860729000005022,860729000005023))=3
    AND (SELECT COUNT(*) FROM partner_srm_bid_quote WHERE id IN (860729000005031,860729000005032))=2
    AND (SELECT COUNT(*) FROM partner_srm_bid_event WHERE id IN (860729000005041,860729000005042,860729000005043,860729000005044,860729000005045))=5
    AND (SELECT COUNT(*) FROM partner_srm_migration WHERE id IN (860729000006011))=1
    AND (SELECT COUNT(*) FROM partner_srm_migration_line WHERE id IN (860729000006012,860729000006013))=2
    AND (SELECT COUNT(*) FROM partner_srm_selection WHERE id IN (860729000006001,860729000006002,860729000006003,860729000006004,860729000006005,860729000006006))=6;
INSERT INTO demo_srm_guard (ok)
SELECT (SELECT COUNT(*) FROM partner_archive WHERE deleted=0 AND create_by=@actor AND
        (id,code) IN ((@vendor1,'DEMO-SRM-V01'),(@vendor2,'DEMO-SRM-V02'),(@factory,'DEMO-SRM-F01')))=3
    AND (SELECT COUNT(*) FROM partner_srm_relation r JOIN partner_srm_score g ON g.relation_id=r.id
        WHERE r.enabled=1 AND (r.id,r.archive_id,r.category_id,r.primary_flag,g.effective_grade) IN
        ((@rel1,@vendor1,@fabric_cat,1,'A'),(@rel2,@vendor2,@acc_cat,1,'C'),
         (@rel3,@vendor2,@fabric_cat,0,'C'),(@rel4,@factory,@factory_cat,1,'C')))=4
    AND (SELECT COUNT(*) FROM partner_srm_review WHERE id IN (860729000004063,860729000004064)
        AND relation_id=@rel2 AND receiver_id=@actor AND status='PENDING')=2
    AND (SELECT COUNT(*) FROM partner_srm_rule WHERE id IN (860729000004001,860729000004002)
        AND status IN ('DRAFT','ARCHIVED'))=2
    AND EXISTS (SELECT 1 FROM partner_account_change c JOIN partner_account a ON a.id=c.account_id
        WHERE c.id=860729000001041 AND c.number='DEMO-SRM-AC01' AND c.image_id=@account_image
          AND c.create_by=@uploader AND c.department_id=@account_dept AND c.approved=0 AND c.status=0 AND a.status=0 AND a.archive_id=@vendor1)
    AND EXISTS (SELECT 1 FROM partner_srm_bid_line l JOIN partner_srm_bid_quote q ON q.id=l.award_id
        WHERE l.id=860729000005011 AND l.status='AWARDED' AND q.line_id=l.id AND q.archive_id=@vendor2 AND q.total=2460)
    AND (SELECT COUNT(*) FROM partner_srm_selection WHERE event='FIRST' AND grade='C' AND exception IS NULL
        AND id IN (860729000006001,860729000006003))=2
    AND (SELECT COUNT(*) FROM partner_srm_selection e JOIN trade_order o ON o.id=e.source_id AND o.deleted=0
        JOIN trade_order_line l ON l.id=e.line_id AND l.order_id=o.id AND l.deleted=0
        WHERE e.id IN (860729000006005,860729000006006) AND e.event='DRAFT' AND o.status='DRAFT'
        AND e.archive_id=o.party_id AND e.item_id=l.item_id AND l.amount=o.total_amount AND e.price=l.price)=2;
COMMIT;
DROP TEMPORARY TABLE demo_srm_guard;
SELECT @seed AS first_run, IF(@seed,118,0) AS inserted_rows;
