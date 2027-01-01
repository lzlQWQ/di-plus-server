-- V20261231.24 材质分类树及材质图册。须先完成 .23，备份、停写并按材质图册_核对.sql 核实无冲突。
-- 两段 DDL 分别隐式提交，部分成功请原地停止，不删表、不重放。分类和图片不从旧库、原有档案或采购物料复制。
CREATE TABLE material_gallery_category (
    id bigint unsigned NOT NULL COMMENT '主键',
    department_id bigint unsigned NOT NULL COMMENT '建档部门',
    parent_id bigint unsigned DEFAULT NULL COMMENT '上级材质分类，根层为空',
    code varchar(50) NOT NULL COMMENT '分类编码',
    name varchar(120) NOT NULL COMMENT '分类名称',
    sort_order int unsigned NOT NULL DEFAULT 0 COMMENT '同级显示排序',
    picture bigint unsigned DEFAULT NULL COMMENT '已绑定私有图片的文件主键',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记，0 保留，1 删除',
    active_code varchar(50) GENERATED ALWAYS AS (IF(deleted=0,code,NULL)) STORED COMMENT '未删除分类的有效编码',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gallery_category_code (active_code),
    KEY idx_gallery_category_parent (parent_id,deleted,sort_order,id),
    KEY idx_gallery_category_dept (department_id,deleted,sort_order,id),
    KEY idx_gallery_category_self (create_by,deleted,sort_order,id),
    CONSTRAINT ck_gallery_category_parent CHECK (parent_id IS NULL OR (parent_id>0 AND parent_id<>id)),
    CONSTRAINT ck_gallery_category_name CHECK (CHAR_LENGTH(TRIM(code))>0 AND CHAR_LENGTH(TRIM(name))>0),
    CONSTRAINT ck_gallery_category_flags CHECK (deleted IN (0,1) AND (picture IS NULL OR picture>0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料管理 材质分类';

CREATE TABLE material_gallery (
    id bigint unsigned NOT NULL COMMENT '主键',
    department_id bigint unsigned NOT NULL COMMENT '建档部门',
    category_id bigint unsigned NOT NULL COMMENT '所属材质分类',
    name varchar(120) NOT NULL COMMENT '材质名称',
    picture bigint unsigned DEFAULT NULL COMMENT '已绑定私有图片的文件主键',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    status varchar(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT 草稿，APPROVED 已审核',
    approved_by bigint unsigned DEFAULT NULL COMMENT '本轮审核人',
    approved_time datetime DEFAULT NULL COMMENT '本轮审核时间',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记，0 保留，1 删除',
    PRIMARY KEY (id),
    KEY idx_gallery_category (category_id,deleted,create_time,id),
    KEY idx_gallery_dept (department_id,deleted,create_time,id),
    KEY idx_gallery_self (create_by,deleted,create_time,id),
    KEY idx_gallery_status (status,deleted,create_time,id),
    CONSTRAINT ck_gallery_name CHECK (category_id>0 AND CHAR_LENGTH(TRIM(name))>0),
    CONSTRAINT ck_gallery_status CHECK ((status='DRAFT' AND approved_by IS NULL AND approved_time IS NULL)
        OR (status='APPROVED' AND approved_by IS NOT NULL AND approved_by>0 AND approved_time IS NOT NULL AND deleted=0)),
    CONSTRAINT ck_gallery_flags CHECK (deleted IN (0,1) AND (picture IS NULL OR picture>0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料管理 材质图册';

-- 仅增加两份空布局，不触碰原布局、账号或应用。
START TRANSACTION;
SET @support_page_design_id = (SELECT COALESCE(MAX(id), 0) FROM support_page_design);
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'materialGalleryCategory','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'materialGallery','{"fields":[],"actions":[]}');
COMMIT;
