-- V20261231.22 面料工艺目录。先核对主线、备份并停写，表和资源均须尚未创建。
-- DDL 隐式提交。表已建但布局尚未完成时停止核查，禁止重跑或删表。
CREATE TABLE material_technique (
    id bigint unsigned NOT NULL COMMENT '工艺目录主键',
    department_id bigint unsigned NOT NULL COMMENT '建档部门',
    kind varchar(16) NOT NULL COMMENT '工艺类别',
    parent_id bigint unsigned DEFAULT NULL COMMENT '同类主级主键，主级为空',
    code varchar(50) NOT NULL COMMENT '同级编码',
    name varchar(120) NOT NULL COMMENT '名称',
    name_en varchar(160) DEFAULT NULL COMMENT '英文名',
    common_name varchar(160) DEFAULT NULL COMMENT '通用名',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记，0 保留，1 删除',
    parent_key bigint unsigned GENERATED ALWAYS AS (COALESCE(parent_id,0)) STORED COMMENT '同级唯一键中的上级，主级为 0',
    active_code varchar(50) GENERATED ALWAYS AS (IF(deleted=0,code,NULL)) STORED COMMENT '未删除目录的有效编码',
    PRIMARY KEY (id),
    UNIQUE KEY uk_technique_code (kind,parent_key,active_code),
    KEY idx_technique_parent (parent_id,deleted,create_time,id),
    KEY idx_technique_dept (department_id,deleted,parent_id,create_time,id),
    KEY idx_technique_self (create_by,deleted,parent_id,create_time,id),
    CONSTRAINT ck_technique_kind CHECK (kind IN ('TYPE','EFFECT','INGREDIENT','ELASTIC','CUSTOM')),
    CONSTRAINT ck_technique_parent CHECK (parent_id IS NULL OR (parent_id>0 AND parent_id<>id)),
    CONSTRAINT ck_technique_name CHECK (CHAR_LENGTH(TRIM(code))>0 AND CHAR_LENGTH(TRIM(name))>0),
    CONSTRAINT ck_technique_deleted CHECK (deleted IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料管理 面料工艺目录';

-- 单独初始化该资源，既有页面设计和权限保持原样。
START TRANSACTION;
SET @support_page_design_id = (SELECT COALESCE(MAX(id), 0) FROM support_page_design);
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'materialTechnique','{"fields":[],"actions":[]}');
COMMIT;
