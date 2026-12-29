-- 往来单位 · 公司共享供货目录。规范路径固定三段，既有物料树不改码、不重排，不按名称自动建立关系。
CREATE TABLE partner_srm_category (
    id bigint(20) unsigned NOT NULL COMMENT '规范二级主键',
    code varchar(60) NOT NULL COMMENT '规范二级编码',
    auto_code tinyint unsigned NOT NULL DEFAULT 0 COMMENT '系统发号标记',
    main_name varchar(10) NOT NULL COMMENT '主分类',
    first_name varchar(100) NOT NULL COMMENT '一级分类',
    name varchar(100) NOT NULL COMMENT '规范二级分类',
    importance tinyint unsigned NOT NULL COMMENT '重要性',
    material_category_id bigint(20) unsigned DEFAULT NULL COMMENT '首选物料分类节点',
    enabled tinyint unsigned NOT NULL DEFAULT 1 COMMENT '启用标记',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_srm_category_code (code),
    UNIQUE KEY uk_srm_category_path (main_name,first_name,name),
    UNIQUE KEY uk_srm_category_default_node (material_category_id),
    CONSTRAINT ck_srm_category_main CHECK (main_name IN ('面料','辅料','加工厂')),
    CONSTRAINT ck_srm_category_importance CHECK (importance BETWEEN 1 AND 3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位·规范供货分类';
-- main_name 面料、辅料归原料厂，加工厂按工艺能力划分。importance 1、2、3 仅参与筛选。
-- auto_code 1 自动，0 手工。enabled 1 启用，0 停用。

CREATE TABLE partner_srm_category_node (
    id bigint(20) unsigned NOT NULL COMMENT '关系主键',
    category_id bigint(20) unsigned NOT NULL COMMENT '规范二级主键',
    material_category_id bigint(20) unsigned DEFAULT NULL COMMENT '原物料分类节点',
    craft_id bigint(20) unsigned DEFAULT NULL COMMENT '工艺说明主键',
    alias_name varchar(200) DEFAULT NULL COMMENT '旧分类别名或完整路径',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_srm_category_node_material (material_category_id),
    UNIQUE KEY uk_srm_category_node_craft (craft_id),
    UNIQUE KEY uk_srm_category_node_alias (alias_name),
    KEY idx_srm_category_node_owner (category_id,id),
    CONSTRAINT ck_srm_category_node_kind CHECK (
        (material_category_id IS NOT NULL) + (craft_id IS NOT NULL) + (alias_name IS NOT NULL) = 1
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位·规范分类当前物料节点、工艺及别名映射';
