-- 20261223.18 基础档案月度汇率、地区根、往来单位联动。执行前完整备份，.17 后执行一次。
ALTER TABLE basic_currency
    ADD COLUMN default_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '业务默认币种' AFTER base_flag,
    ADD COLUMN standard_id bigint unsigned NULL COMMENT '汇率所属本位币，空保留历史独立档案' AFTER default_flag,
    DROP INDEX uk_currency_start,
    ADD UNIQUE KEY uk_currency_start (code,(COALESCE(standard_id,0)),(IF(deleted=0, COALESCE(begin_date, CAST('1000-01-01' AS DATE)), NULL))),
    ADD UNIQUE KEY uk_currency_default ((IF(deleted=0 AND default_flag=1,1,NULL))),
    ADD KEY idx_standard (standard_id,deleted);
ALTER TABLE partner_archive MODIFY COLUMN exchange_rate decimal(24,10) unsigned NULL COMMENT '签约汇率快照';
ALTER TABLE basic_country ADD INDEX idx_country_name(name,deleted);

START TRANSACTION;
-- 系统根独立占用技术编号，若冲突整体回滚。原有地区全部保留主键与上下级关系。
INSERT INTO basic_country (id,name,sort_order) VALUES (1,'国家地区',0);
UPDATE basic_country SET parent_id=1, version=version+1 WHERE parent_id IS NULL AND deleted=0 AND id<>1;
SET @first_action=(SELECT MAX(id) FROM menu);
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @first_action+n,'',title,3,m.id,seq,perm,perm,m.id,1,1,1
FROM (VALUES
    ROW(1,'BASIC_CURRENCY','批量复制到当月',6,'basic:currency:copy'),
    ROW(2,'BASIC_CURRENCY','导出',7,'basic:currency:export'),
    ROW(3,'BASIC_COUNTRY','导出',7,'basic:country:export'),
    ROW(4,'BASIC_COMPANY','导入',6,'basic:company:import'),
    ROW(5,'BASIC_COMPANY','导出',7,'basic:company:export')
) AS v(n,owner_no,title,seq,perm)
JOIN menu m ON m.menu_no=v.owner_no;
COMMIT;
