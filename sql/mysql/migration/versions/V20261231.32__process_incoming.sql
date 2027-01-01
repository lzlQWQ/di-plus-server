-- V20261231.32 新建来料专用工序和单据关联。执行前核对同名对象、菜单、主线和备份。
-- DDL 隐式提交，部分成功请停下核实。不得重跑或回填既有来料，不依据名称建立旧工序关联。
CREATE TABLE process_incoming (
    id bigint(20) unsigned NOT NULL COMMENT '工序主键',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    code varchar(50) NOT NULL COMMENT '来料工序编码',
    name varchar(120) NOT NULL COMMENT '来料工序名称',
    enabled tinyint unsigned NOT NULL DEFAULT 1 COMMENT '是否启用',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记',
    active_code varchar(50) GENERATED ALWAYS AS (IF(deleted=0,code,NULL)) STORED COMMENT '有效工序唯一编码',
    PRIMARY KEY (id),
    UNIQUE KEY uk_incoming_process_code (active_code),
    KEY idx_incoming_process_dept (department_id,deleted,create_time,id),
    KEY idx_incoming_process_self (create_by,deleted,create_time,id),
    KEY idx_incoming_process_options (enabled,deleted,code,id),
    CONSTRAINT ck_incoming_process_name CHECK (CHAR_LENGTH(TRIM(code))>0 AND CHAR_LENGTH(TRIM(name))>0),
    CONSTRAINT ck_incoming_process_flags CHECK (enabled IN (0,1) AND deleted IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='工序档案 来料加工专用工序';
-- enabled 0 停用、1 启用。deleted 0 保留、1 删除。

CREATE TABLE stock_incoming_process (
    id bigint(20) unsigned NOT NULL COMMENT '工序关联主键',
    incoming_id bigint(20) unsigned NOT NULL COMMENT '本张来料单据主键',
    process_id bigint(20) unsigned NOT NULL COMMENT '来料加工工序主键',
    process_version int unsigned NOT NULL COMMENT '选用时工序版本',
    process_code varchar(50) NOT NULL COMMENT '选用时工序编码',
    process_name varchar(120) NOT NULL COMMENT '选用时工序名称',
    sequence_no int unsigned NOT NULL COMMENT '工序顺序',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记',
    active_process_id bigint(20) unsigned GENERATED ALWAYS AS (IF(deleted=0,process_id,NULL)) STORED COMMENT '单内有效工序唯一键',
    active_sequence int unsigned GENERATED ALWAYS AS (IF(deleted=0,sequence_no,NULL)) STORED COMMENT '单内有效顺序唯一键',
    PRIMARY KEY (id),
    UNIQUE KEY uk_incoming_link_process (incoming_id,active_process_id),
    UNIQUE KEY uk_incoming_link_seq (incoming_id,active_sequence),
    KEY idx_incoming_link_reverse (process_id,deleted,incoming_id),
    CONSTRAINT ck_incoming_link_keys CHECK (incoming_id>0 AND process_id>0 AND sequence_no BETWEEN 1 AND 50),
    CONSTRAINT ck_incoming_link_deleted CHECK (deleted IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='仓储 客供来料单据的有序工序关联';
-- deleted 0 保留、1 删除。工序顺序由主单维护，工序版本是选用时的档案版本。

-- 仅初始化新档案空布局，原来料页面的必填配置与授权不变。
START TRANSACTION;
SET @support_page_design_id = (SELECT COALESCE(MAX(id), 0) FROM support_page_design);
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'processIncoming','{"fields":[],"actions":[]}');
COMMIT;
