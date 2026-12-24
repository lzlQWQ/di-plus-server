-- 20261224.22 和基础仓库、库位已安装。停写、备份，按 sql/mysql/README.md 审阅后执行。
-- 保留仓库和库位原主键，所有库存流水、单据和客户默认仓库继续引用原编号。
-- 作者：lzl
DELIMITER $$
CREATE PROCEDURE unify_warehouse_20261224()
BEGIN
    DECLARE root_id BIGINT UNSIGNED;
    DECLARE last_order INT UNSIGNED;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    START TRANSACTION;
    SELECT id INTO root_id FROM basic_warehouse WHERE parent_id IS NULL AND deleted=0 FOR UPDATE;
    IF root_id IS NULL OR NOT EXISTS (SELECT 1 FROM menu WHERE menu_no='BASIC_WAREHOUSE' AND deleted=0) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请先完成仓库档案与菜单安装';
    END IF;
    IF EXISTS (SELECT 1 FROM supply_record WHERE kind IN ('Warehouse','Bin','Grant') AND deleted=0 AND status='DRAFT') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请先审核或作废仓库、库位和授权草稿';
    END IF;
    IF EXISTS (SELECT 1 FROM supply_record WHERE kind IN ('Warehouse','Bin') AND deleted=0
               AND status IN ('APPROVED','DISABLED')
               AND (NULLIF(TRIM(name),'') IS NULL OR CHAR_LENGTH(name)>IF(kind='Bin',100,160)
                    OR (kind='Warehouse' AND CHAR_LENGTH(remark)>255))) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请核对仓库、库位名称和仓库备注长度';
    END IF;

    SELECT COALESCE(MAX(sort_order),0) INTO last_order FROM basic_warehouse WHERE parent_id=root_id AND deleted=0;
    INSERT INTO basic_warehouse
        (id,parent_id,sort_order,code,name,type,customer_id,company_id,enabled,remark,create_by,create_time,update_by,update_time)
    SELECT id,root_id,last_order+ROW_NUMBER() OVER (ORDER BY id),number,name,
           IF(customer_id IS NULL,9,1),customer_id,company_id,status='APPROVED',remark,
           create_by,create_time,COALESCE(update_by,0),update_time
      FROM supply_record WHERE kind='Warehouse' AND deleted=0 AND status IN ('APPROVED','DISABLED');

    INSERT INTO basic_location
        (id,warehouse_id,code,name,natural_code_key,enabled,create_by,create_time,update_by,update_time)
    WITH RECURSIVE parts AS (
        SELECT id, number, 1 AS pos, CAST('' AS CHAR(1300)) AS sort_key
          FROM supply_record WHERE kind='Bin' AND deleted=0 AND status IN ('APPROVED','DISABLED')
        UNION ALL
        SELECT id, number,
               pos + CHAR_LENGTH(REGEXP_SUBSTR(number,'[0-9]+|[^0-9]+',pos)),
               CONCAT(sort_key, IF(SUBSTRING(number,pos,1) REGEXP '[0-9]',
                   LPAD(REGEXP_SUBSTR(number,'[0-9]+',pos),50,'0'),
                   REGEXP_SUBSTR(number,'[^0-9]+',pos)))
          FROM parts WHERE pos<=CHAR_LENGTH(number)
    )
    SELECT s.id,s.warehouse_id,s.number,s.name,p.sort_key,s.status='APPROVED',
           s.create_by,s.create_time,COALESCE(s.update_by,0),s.update_time
      FROM parts p JOIN supply_record s ON s.id=p.id WHERE p.pos>CHAR_LENGTH(p.number);

    IF EXISTS (SELECT 1 FROM supply_record s
               LEFT JOIN basic_warehouse w ON w.id=s.warehouse_id AND w.deleted=0 AND w.parent_id IS NOT NULL
               LEFT JOIN basic_location l ON l.id=s.bin_id AND l.deleted=0
               WHERE s.deleted=0 AND s.status NOT IN ('VOID','REVERSED')
                 AND ((s.warehouse_id IS NOT NULL AND w.id IS NULL)
                      OR (s.bin_id IS NOT NULL AND (l.id IS NULL OR w.id IS NULL OR l.warehouse_id<>w.id)))) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='仓储记录引用的仓库、库位不存在或归属不一致';
    END IF;
    IF EXISTS (SELECT 1 FROM customer_archive c LEFT JOIN basic_warehouse w
               ON w.id=c.warehouse_id AND w.deleted=0 AND w.parent_id IS NOT NULL
               WHERE c.deleted=0 AND c.warehouse_id IS NOT NULL AND w.id IS NULL) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='客户默认仓库无法对应，请先核对原编号';
    END IF;

    -- 保留原地址、库位备注、授权明细与历史事件供核对，不再作为业务主档使用。
    UPDATE supply_record SET deleted=1 WHERE kind IN ('Warehouse','Bin','Grant') AND deleted=0;
    UPDATE menu SET disabled_flag=1, deleted=1
     WHERE deleted=0 AND (menu_no IN ('SUPPLY_WAREHOUSE','SUPPLY_BIN','SUPPLY_GRANT')
        OR api_perms LIKE 'supply:warehouse:%' OR api_perms LIKE 'supply:bin:%' OR api_perms LIKE 'supply:grant:%');
    COMMIT;
END$$
DELIMITER ;
CALL unify_warehouse_20261224();
DROP PROCEDURE unify_warehouse_20261224;

CREATE INDEX idx_supply_bin_reference ON supply_record(bin_id,deleted,status);
