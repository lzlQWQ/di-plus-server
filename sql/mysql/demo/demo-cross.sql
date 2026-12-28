-- V20261228.30、demo.sql 后，仅限本机空库初始化的 di_plus_cross_qa。核对端口，停写并备份。
-- 保留 860728000007001 至 860728000007054 中的演示编号。仅追加档案和草稿，不分配权限、审核或记账。
-- 使用支持 DELIMITER、遇错停止的 MySQL 8.4 客户端。异常回滚整组，重置演示须恢复原副本。步骤见 demo.md。
SET NAMES utf8mb4;
DELIMITER $$
CREATE PROCEDURE di_plus_cross_qa.demo_cross_1228(IN chosen_db VARCHAR(64))
seed: BEGIN
    DECLARE base_id BIGINT DEFAULT 860728000007000;
    DECLARE designer BIGINT DEFAULT 860723000000030;
    DECLARE buyer BIGINT DEFAULT 860723000000031;
    DECLARE style_key BIGINT DEFAULT 860723000000303;
    DECLARE supplier_key BIGINT DEFAULT 860723000000613;
    DECLARE price_dict BIGINT;
    DECLARE stamp DATETIME DEFAULT CURRENT_TIMESTAMP;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    IF chosen_db IS NULL OR CAST(chosen_db AS BINARY)<>CAST('di_plus_cross_qa' AS BINARY)
       OR SUBSTRING_INDEX(USER(),'@',-1) NOT IN ('localhost','127.0.0.1','::1') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='仅限本机 di_plus_cross_qa 隔离副本';
    END IF;
    START TRANSACTION;
    SET price_dict=(SELECT id FROM dict WHERE dict_code='customer_price_type' AND deleted=0 AND disabled_flag=0);
    IF price_dict IS NULL OR NOT EXISTS (SELECT 1 FROM config WHERE id=860724000003999 AND config_key='demo.execution.1224' AND deleted=0)
       OR (SELECT COUNT(*) FROM `user` WHERE disabled_flag=1 AND administrator_flag=0 AND deleted=0
           AND (id,username,department_id) IN ((designer,'demo.archive.1',860723000000011),(buyer,'demo.archive.2',860723000000012)))<>2 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请先核实 demo.sql 的演示账号、仓储样本和客户价格类型字典';
    END IF;
    -- 同事务创建的专用价格类型标识整组。业务已编辑或删除时也不再次写入。
    IF EXISTS (SELECT 1 FROM dict_data WHERE id=base_id+1 AND dict_id=price_dict AND data_value='DEMO-CROSS-B' AND create_by=designer) THEN
        IF NOT EXISTS (SELECT 1 FROM customer_archive WHERE id=base_id+2 AND code='DEMO-CROSS-CU' AND create_by=designer)
           OR NOT EXISTS (SELECT 1 FROM material_item WHERE id=base_id+10 AND code='DEMO-CROSS-FL' AND create_by=designer)
           OR NOT EXISTS (SELECT 1 FROM product_sku WHERE id=base_id+20 AND item_id=style_key AND create_by=designer)
           OR (SELECT COUNT(*) FROM finance_document WHERE id BETWEEN base_id+41 AND base_id+44 AND create_by=buyer
               AND number=CONCAT('DEMO-CROSS-',ELT(id-base_id-40,'PA','PE','RA','ADV')))<>4 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='跨模块样本身份不符，未重写，请对照备份核实';
        END IF;
        COMMIT;
        SELECT '跨模块样本已生成，保留全部办理状态，请运行 demo-cross-check.sql' AS result;
        LEAVE seed;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM product_item i JOIN product_category c ON c.id=i.category_id AND c.deleted=0
            JOIN dict_data dd ON dd.id=i.series_id AND dd.deleted=0 AND dd.disabled_flag=0
            JOIN dict d ON d.id=dd.dict_id AND d.dict_code='product_series' AND d.deleted=0 AND d.disabled_flag=0
            WHERE i.id=style_key AND i.code='DEMO-KH-04' AND i.split_brand_flag=0 AND i.deleted=0 AND i.disabled_flag=0
              AND c.id=860723000000101 AND c.code='DEMO-C1' AND dd.id=860723000000050 AND dd.data_value='DEMO-1')
       OR NOT EXISTS (SELECT 1 FROM product_item_color WHERE id=860723000000329 AND item_id=style_key
            AND code='DEMO-BR' AND disabled_flag=0 AND deleted=0)
       OR NOT EXISTS (SELECT 1 FROM product_item_size WHERE id=860723000000350 AND item_id=style_key
            AND code='M' AND disabled_flag=0 AND deleted=0)
       OR NOT EXISTS (SELECT 1 FROM product_item_material m JOIN material_item f ON f.id=m.material_id
            WHERE m.id=860723000000439 AND m.item_id=style_key AND m.deleted=0 AND m.spec_name='150cm'
              AND m.style_color='DEMO-BR' AND m.style_size='M' AND m.color_number='焦糖 (DEMO-02)'
              AND f.id=860723000000220 AND f.code='DEMO-ML-01' AND f.disabled_flag=0 AND f.deleted=0)
       OR NOT EXISTS (SELECT 1 FROM material_item WHERE id=860723000000222 AND code='DEMO-FL-01' AND category_id=860723000000203
            AND accessory_flag=1 AND disabled_flag=0 AND deleted=0)
       OR EXISTS (SELECT 1 FROM product_item_tech_version WHERE item_id=style_key)
       OR EXISTS (SELECT 1 FROM product_item_tech_line WHERE item_id=style_key) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='款色尺码或原用料不符，或该款已有技术资料，请使用干净副本';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM partner_archive a JOIN partner_supplier s ON s.id=a.id AND s.deleted=0
           WHERE a.id=supplier_key AND a.code='DEMO-PS-01' AND a.status=1 AND a.deleted=0)
       OR NOT EXISTS (SELECT 1 FROM basic_covenant WHERE id=860724000002001 AND name='面料验收约定' AND deleted=0 AND disabled_flag=0)
       OR NOT EXISTS (SELECT 1 FROM basic_currency WHERE id=860723000001001 AND code='DEMO-CNY' AND exchange_rate=1 AND deleted=0
           AND (begin_date IS NULL OR begin_date<=DATE(stamp)) AND (end_date IS NULL OR end_date>=DATE(stamp)))
       OR (SELECT COUNT(*) FROM supply_record WHERE kind='Subject' AND status='APPROVED' AND deleted=0
           AND (id,number,name) IN ((860724000003404,'DEMO-WMS-GL-01','DEMO · 应付账款'),
               (860724000003406,'DEMO-WMS-GL-02','DEMO · 应收账款'),(860724000003407,'DEMO-WMS-GL-03','DEMO · 银行存款')))<>3 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请核对示例供应商、合同条款、币种及三个已审科目';
    END IF;
    -- 主键及唯一键冲突由数据库回滚。另查无唯一约束的业务键，以及可能被错误挂接的子记录和流水。
    IF EXISTS (SELECT 1 FROM dict_data WHERE dict_id=price_dict AND data_value='DEMO-CROSS-B')
       OR EXISTS (SELECT 1 FROM customer_archive WHERE code='DEMO-CROSS-CU' OR price_type='DEMO-CROSS-B')
       OR EXISTS (SELECT 1 FROM customer_address WHERE customer_id=base_id+2)
       OR EXISTS (SELECT 1 FROM basic_bank_account WHERE bank_account='DEMO-CROSS-BANK')
       OR EXISTS (SELECT 1 FROM partner_supplier_address WHERE supplier_id=supplier_key AND name='DEMO · 联动收货点')
       OR EXISTS (SELECT 1 FROM material_item WHERE code='DEMO-CROSS-FL')
       OR EXISTS (SELECT 1 FROM material_item_customer WHERE material_id=base_id+10 OR customer_id=base_id+2)
       OR EXISTS (SELECT 1 FROM material_item_spec WHERE item_id=base_id+10)
       OR EXISTS (SELECT 1 FROM product_customer_price WHERE sku_id=base_id+20 OR customer_id=base_id+2 OR price_type='DEMO-CROSS-B')
       OR EXISTS (SELECT 1 FROM finance_line WHERE document_id BETWEEN base_id+41 AND base_id+44)
       OR EXISTS (SELECT 1 FROM finance_entry WHERE document_id BETWEEN base_id+41 AND base_id+44)
       OR EXISTS (SELECT 1 FROM finance_match WHERE source_id BETWEEN base_id+41 AND base_id+44 OR target_id BETWEEN base_id+41 AND base_id+44) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='跨模块样本编号、关联或名称已占用，未写入';
    END IF;

    INSERT INTO dict_data(id,dict_id,data_value,data_label,sort_order,create_by,create_time)
    VALUES (base_id+1,price_dict,'DEMO-CROSS-B','DEMO · 经销价',1,designer,stamp);
    INSERT INTO customer_archive(id,code,name,historical_name,price_type,main_categories,default_currency_id,
        voucher_subject_id,delivery_address,create_by,create_time)
    VALUES (base_id+2,'DEMO-CROSS-CU','DEMO · 秋日商行','DEMO · 秋日商行','DEMO-CROSS-B',JSON_ARRAY('DEMO-1'),
        860723000001001,860724000003406,'示例市枫林路 8 号大货仓',designer,stamp);
    INSERT INTO customer_address(id,customer_id,address,preferred,sort_order,create_by,create_time) VALUES
        (base_id+3,base_id+2,'示例市枫林路 8 号大货仓',1,1,designer,stamp),
        (base_id+4,base_id+2,'示例市枫林路 10 号样衣室',0,2,designer,stamp);
    INSERT INTO basic_bank_account(id,name,bank_name,bank_account,account_owner,voucher_subject_id,voucher_subject_name,create_by,create_time)
    VALUES (base_id+5,'DEMO · 联动结算户','演示银行','DEMO-CROSS-BANK','DEMO · 云梭服饰有限公司',
        860724000003407,'DEMO · 银行存款',buyer,stamp);
    INSERT INTO partner_supplier_address(id,supplier_id,name,link_address,voucher_subject_id,voucher_subject_name,
        covenant_id,covenant_name,create_by,create_time)
    VALUES (base_id+6,supplier_key,'DEMO · 联动收货点','示例市织造路 8 号二楼',860724000003404,
        'DEMO · 应付账款',860724000002001,'面料验收约定',buyer,stamp);

    INSERT INTO material_item(id,code,name,category_id,accessory_flag,specifications,purchase_unit_id,process_unit_id,
        voucher_subject_id,bind_item_id,clothing_category_id,department_id,create_by,create_time)
    SELECT base_id+10,'DEMO-CROSS-FL','DEMO · 夹克备用扣',category_id,1,JSON_ARRAY('15mm'),purchase_unit_id,process_unit_id,
        860724000003404,style_key,860723000000101,860723000000011,designer,stamp
    FROM material_item WHERE id=860723000000222;
    INSERT INTO material_item_spec(id,item_id,sort_order,name,code,create_by,create_time)
    VALUES (base_id+11,base_id+10,0,'15mm','SP1',designer,stamp);
    INSERT INTO material_item_customer(id,material_id,customer_id,sort_order,create_by,create_time)
    VALUES (base_id+12,base_id+10,base_id+2,1,designer,stamp);

    INSERT INTO product_sku(id,item_id,item_color_id,item_size_id,barcode,sub_item_code,sub_item_name,brand_item_code,
        old_barcode,external_barcode,tag_price,out_price,cost_price,disabled_flag,create_by,create_time)
    VALUES (base_id+20,style_key,860723000000329,860723000000350,'DEMO-CROSS-SKU','DEMO-CROSS-M','秋日限定',
        'DEMO-CROSS-04','DEMO-CROSS-OLD','DEMO-CROSS-EXT',359,200,115,0,designer,stamp);
    INSERT INTO product_customer_price(id,sku_id,customer_id,price_type,price,effective_from,effective_to,remark,create_by,create_time)
    VALUES (base_id+21,base_id+20,NULL,'DEMO-CROSS-B',190,DATE(stamp),NULL,'DEMO · 经销等级价',designer,stamp),
           (base_id+22,base_id+20,base_id+2,NULL,185,DATE(stamp),DATE(stamp)+INTERVAL 30 DAY,'DEMO · 秋日商行专享价',designer,stamp);

    INSERT INTO product_item_tech_version(id,item_id,group_code,version,create_by,create_time)
    SELECT base_id+30+n,style_key,g,1,designer,stamp FROM (VALUES ROW(1,'consumption'),ROW(2,'pack'),ROW(3,'wash'),ROW(4,'fee')) AS groups_seed(n,g);
    INSERT INTO product_item_tech_line(id,item_id,group_code,sort_order,scheme_name,material_line_id,style_color,
        style_size,color_number,spec_name,quantity,loss_rate,price,create_by,create_time)
    VALUES (base_id+35,style_key,'consumption',1,'秋日焦糖',860723000000439,'DEMO-BR','M','焦糖 (DEMO-02)','150cm',1.3,3,22,designer,stamp);
    INSERT INTO product_item_tech_line(id,item_id,group_code,sort_order,name,code,price,remark,create_by,create_time) VALUES
        (base_id+36,style_key,'pack',1,'单件装袋',NULL,NULL,'备扣附在内侧洗唛处',designer,stamp),
        (base_id+37,style_key,'wash',1,'棉织品洗护','DEMO-CROSS-W',NULL,'深浅分洗，低温熨烫',designer,stamp),
        (base_id+38,style_key,'fee',1,'单件整烫',NULL,1.5,'每件计价',designer,stamp);

    -- 两组分别使用正调账单承接，待业务页面逐笔审核、过账后再匹配。
    INSERT INTO finance_document(id,number,kind,status,department_id,biz_date,partner_type,partner_id,currency_id,
        currency_code,exchange_rate,account_id,receipt_no,remark,total_amount,base_amount,create_by,create_time)
    SELECT base_id+40+n,CONCAT('DEMO-CROSS-',suffix),k,'DRAFT',860723000000012,DATE(stamp),
        IF(n<=2,'SUPPLIER','CUSTOMER'),IF(n<=2,supplier_key,base_id+2),860723000001001,'DEMO-CNY',1,
        IF(n=4,base_id+5,NULL),IF(n=4,'DEMO-CROSS-R1',NULL),note,amt,amt,buyer,stamp
    FROM (VALUES ROW(1,'PA','payableadjust',120,'DEMO · 补计材料费'),ROW(2,'PE','payableexpense',15,'DEMO · 样布运费'),
        ROW(3,'RA','receivableadjust',300,'DEMO · 补计样衣款'),ROW(4,'ADV','advance',80,'DEMO · 预付样衣款')) AS fin(n,suffix,k,amt,note);
    INSERT INTO finance_line(id,document_id,seq,subject_id,amount,reason,create_by,create_time)
    SELECT id+10,id,1,IF(partner_type='SUPPLIER',860724000003404,860724000003406),total_amount,remark,buyer,stamp
    FROM finance_document WHERE id BETWEEN base_id+41 AND base_id+44;
    IF ROW_COUNT()<>4 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='跨模块财务明细不完整'; END IF;
    COMMIT;
    SELECT '已生成跨模块样本，条码和价格未审，四张财务单为草稿' AS result;
END$$
DELIMITER ;
CALL di_plus_cross_qa.demo_cross_1228(DATABASE());
DROP PROCEDURE di_plus_cross_qa.demo_cross_1228;
