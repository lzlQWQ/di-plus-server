-- 合同条款、公司自有银行账号与执行标准。

CREATE TABLE basic_covenant (
    id BIGINT UNSIGNED NOT NULL COMMENT '主键',
    name VARCHAR(160) NOT NULL COMMENT '条款名称',
    covenant_type VARCHAR(40) NOT NULL COMMENT '适用单据',
    pay_type VARCHAR(80) NULL COMMENT '付款方式',
    default_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '默认条款',
    covenant MEDIUMTEXT NOT NULL COMMENT '条款正文',
    covenant_tw MEDIUMTEXT NULL COMMENT '繁体正文',
    covenant_en MEDIUMTEXT NULL COMMENT '英文正文',
    disabled_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '停用状态',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (covenant_type, (IF(deleted=0, name, NULL))),
    UNIQUE KEY uk_default ((IF(deleted=0 AND disabled_flag=0 AND default_flag=1,covenant_type,NULL)), (COALESCE(pay_type,''))),
    KEY idx_list (deleted, create_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='合同条款';

CREATE TABLE basic_bank_account (
    id BIGINT UNSIGNED NOT NULL COMMENT '主键',
    name VARCHAR(100) NOT NULL COMMENT '账户简称',
    bank_name VARCHAR(160) NOT NULL COMMENT '开户银行',
    bank_account VARCHAR(100) NOT NULL COMMENT '银行账号',
    account_owner VARCHAR(160) NULL COMMENT '账户户名',
    credit_limit DECIMAL(24,10) UNSIGNED NULL COMMENT '授信额度',
    voucher_subject_name VARCHAR(160) NULL COMMENT '凭证科目',
    remark VARCHAR(500) NULL COMMENT '备注',
    disabled_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '停用状态',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_name ((IF(deleted=0, name, NULL))),
    UNIQUE KEY uk_account ((IF(deleted=0, bank_account, NULL))),
    KEY idx_list (deleted, create_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='银行账号';

CREATE TABLE product_standard (
    id BIGINT UNSIGNED NOT NULL COMMENT '主键',
    name VARCHAR(160) NOT NULL COMMENT '标准名称',
    standard VARCHAR(300) NOT NULL COMMENT '执行标准',
    safe VARCHAR(160) NOT NULL COMMENT '安全类别',
    disabled_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '停用状态',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_name ((IF(deleted=0, name, NULL))),
    KEY idx_list (deleted, create_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='执行标准';

-- 仅安装菜单与权限定义，不自动给现有角色授权。两个父目录均须存在且唯一。
START TRANSACTION;
SET @basic = (SELECT id FROM menu WHERE menu_no='BASIC_ROOT' AND deleted=0);
SET @product = (SELECT id FROM menu WHERE menu_no='PRODUCT_ROOT' AND deleted=0);
SET @start = (SELECT MAX(id) FROM menu);
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,path,component,api_perms,web_perms,icon,context_menu_id,perms_type,create_by,update_by)
SELECT @start+n,num,title,kind,parent,seq,route,page,perm,perm,glyph,IF(kind=3,parent,NULL),1,1,1
FROM (VALUES
    ROW(10,'BASIC_COVENANT','合同条款档案',2,@basic,10,'/business/basic/covenant/list','/business/basic/covenant/list.vue',NULL,'FileTextOutlined'),
    ROW(11,'','查询',3,@start+10,1,NULL,NULL,'basic:covenant:query',NULL),
    ROW(12,'','新建',3,@start+10,2,NULL,NULL,'basic:covenant:add',NULL),
    ROW(13,'','修改',3,@start+10,3,NULL,NULL,'basic:covenant:update',NULL),
    ROW(14,'','删除',3,@start+10,4,NULL,NULL,'basic:covenant:delete',NULL),
    ROW(15,'','启停',3,@start+10,5,NULL,NULL,'basic:covenant:disabled',NULL),
    ROW(16,'','导入',3,@start+10,6,NULL,NULL,'basic:covenant:import',NULL),
    ROW(17,'','导出',3,@start+10,7,NULL,NULL,'basic:covenant:export',NULL),
    ROW(20,'BASIC_BANK_ACCOUNT','银行账号档案',2,@basic,11,'/business/basic/bank-account/list','/business/basic/bank-account/list.vue',NULL,'BankOutlined'),
    ROW(21,'','查询',3,@start+20,1,NULL,NULL,'basic:bankaccount:query',NULL),
    ROW(22,'','新建',3,@start+20,2,NULL,NULL,'basic:bankaccount:add',NULL),
    ROW(23,'','修改',3,@start+20,3,NULL,NULL,'basic:bankaccount:update',NULL),
    ROW(24,'','删除',3,@start+20,4,NULL,NULL,'basic:bankaccount:delete',NULL),
    ROW(25,'','启停',3,@start+20,5,NULL,NULL,'basic:bankaccount:disabled',NULL),
    ROW(26,'','导入',3,@start+20,6,NULL,NULL,'basic:bankaccount:import',NULL),
    ROW(27,'','导出',3,@start+20,7,NULL,NULL,'basic:bankaccount:export',NULL),
    ROW(30,'PRODUCT_STANDARD','执行标准档案',2,@product,12,'/business/product/standard/list','/business/product/standard/list.vue',NULL,'SafetyCertificateOutlined'),
    ROW(31,'','查询',3,@start+30,1,NULL,NULL,'product:standard:query',NULL),
    ROW(32,'','新建',3,@start+30,2,NULL,NULL,'product:standard:add',NULL),
    ROW(33,'','修改',3,@start+30,3,NULL,NULL,'product:standard:update',NULL),
    ROW(34,'','删除',3,@start+30,4,NULL,NULL,'product:standard:delete',NULL),
    ROW(35,'','启停',3,@start+30,5,NULL,NULL,'product:standard:disabled',NULL),
    ROW(36,'','导入',3,@start+30,6,NULL,NULL,'product:standard:import',NULL),
    ROW(37,'','导出',3,@start+30,7,NULL,NULL,'product:standard:export',NULL)
) AS nodes(n,num,title,kind,parent,seq,route,page,perm,glyph)
WHERE NOT EXISTS (SELECT 1 FROM menu m WHERE m.menu_no IN ('BASIC_COVENANT','BASIC_BANK_ACCOUNT','PRODUCT_STANDARD'));
COMMIT;
