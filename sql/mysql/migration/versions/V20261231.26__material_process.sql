-- V20261231.26 面料加工工序。先完成 .25，执行 面料加工工序_核对.sql 并停写备份。
-- 4 条 DDL 分别隐式提交。中断时保留现场，禁止重放已经存在的表及对原有记录执行兜底更新。
CREATE TABLE material_process (
    id bigint unsigned NOT NULL COMMENT '工序档案主键',
    department_id bigint unsigned NOT NULL COMMENT '建档部门',
    owner_kind varchar(16) NOT NULL COMMENT '原档类型',
    owner_id bigint unsigned NOT NULL COMMENT '原档',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    number varchar(40) NOT NULL COMMENT '工序档案号',
    status varchar(16) NOT NULL DEFAULT 'DRAFT' COMMENT '工序状态',
    approved_by bigint unsigned DEFAULT NULL COMMENT '审核人',
    approved_time datetime DEFAULT NULL COMMENT '审核时间',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记，0 保留，1 删除',
    active_owner bigint unsigned GENERATED ALWAYS AS (IF(deleted=0,owner_id,NULL)) STORED COMMENT '未删除原档的有效主键',
    PRIMARY KEY (id),
    UNIQUE KEY uk_material_process_number (number),
    UNIQUE KEY uk_material_process_owner (owner_kind,active_owner),
    KEY idx_material_process_owner (owner_kind,owner_id,deleted),
    KEY idx_material_process_dept (department_id,deleted,create_time,id),
    KEY idx_material_process_self (create_by,deleted,create_time,id),
    KEY idx_material_process_status (owner_kind,status,deleted,create_time,id),
    CONSTRAINT ck_material_process_owner CHECK (owner_kind IN ('DEVELOPMENT','FABRIC') AND owner_id>0),
    CONSTRAINT ck_material_process_number CHECK (CHAR_LENGTH(TRIM(number))>0 AND deleted IN (0,1)),
    CONSTRAINT ck_material_process_status CHECK ((status='DRAFT' AND approved_by IS NULL AND approved_time IS NULL)
        OR (status='APPROVED' AND approved_by IS NOT NULL AND approved_by>0 AND approved_time IS NOT NULL AND deleted=0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料管理 面料加工工序';

CREATE TABLE material_process_step (
    id bigint unsigned NOT NULL COMMENT '加工工序行主键',
    process_id bigint unsigned NOT NULL COMMENT '工序档案主键',
    seq int unsigned NOT NULL DEFAULT 0 COMMENT '同组行排序',
    operation_id bigint unsigned NOT NULL COMMENT '外发工序',
    input_type tinyint unsigned NOT NULL COMMENT '录入方式',
    processing_material_id bigint unsigned DEFAULT NULL COMMENT '加工面料',
    recipient_kind varchar(12) DEFAULT NULL COMMENT '加工方类型',
    recipient_id bigint unsigned DEFAULT NULL COMMENT '供应商或加工厂',
    price decimal(20,6) DEFAULT NULL COMMENT '加工单价',
    waste_rate decimal(12,6) DEFAULT NULL COMMENT '损耗率',
    ratio_note varchar(240) DEFAULT NULL COMMENT '原料配比说明',
    requirement varchar(500) DEFAULT NULL COMMENT '工序要求',
    step_remark varchar(500) DEFAULT NULL COMMENT '工序备注',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记，0 保留，1 删除',
    PRIMARY KEY (id),
    KEY idx_material_step_process (process_id,deleted,seq,id),
    CONSTRAINT ck_material_step_flags CHECK (process_id>0 AND deleted IN (0,1)),
    KEY idx_material_step_operation (operation_id,deleted),
    KEY idx_material_step_fabric (processing_material_id,deleted),
    KEY idx_material_step_recipient (recipient_kind,recipient_id,deleted),
    CONSTRAINT ck_material_step_input CHECK (operation_id>0 AND input_type IN (1,2) AND (price IS NULL OR price>=0)
        AND (waste_rate IS NULL OR waste_rate>=0) AND (processing_material_id IS NULL OR processing_material_id>0)),
    CONSTRAINT ck_material_step_recipient CHECK ((recipient_kind IS NULL AND recipient_id IS NULL)
        OR (recipient_kind IS NOT NULL AND recipient_kind IN ('SUPPLIER','FACTORY') AND recipient_id IS NOT NULL AND recipient_id>0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料管理 加工工序';

CREATE TABLE material_process_line (
    id bigint unsigned NOT NULL COMMENT '加工用料行主键',
    process_id bigint unsigned NOT NULL COMMENT '工序档案主键',
    step_id bigint unsigned NOT NULL COMMENT '所属的已保存工序行',
    seq int unsigned NOT NULL DEFAULT 0 COMMENT '同组行排序',
    material_kind varchar(12) NOT NULL COMMENT '原料类别',
    material_id bigint unsigned NOT NULL COMMENT '原料',
    style_id bigint unsigned DEFAULT NULL COMMENT '款号',
    supplier_id bigint unsigned DEFAULT NULL COMMENT '原料供应商',
    color_code varchar(80) DEFAULT NULL COMMENT '原料色号',
    color_name varchar(100) DEFAULT NULL COMMENT '原料颜色',
    ratio decimal(9,6) DEFAULT NULL COMMENT '原料比例',
    quantity decimal(20,6) DEFAULT NULL COMMENT '原料用量',
    unit varchar(40) DEFAULT NULL COMMENT '用料单位',
    fabric_color_match varchar(100) DEFAULT NULL COMMENT '面料配色',
    buckle_spec varchar(100) DEFAULT NULL COMMENT '扣具规格',
    orientation varchar(100) DEFAULT NULL COMMENT '扣向',
    length_note varchar(100) DEFAULT NULL COMMENT '原料长度',
    composite_spec varchar(150) DEFAULT NULL COMMENT '复合规格',
    generate_order tinyint unsigned DEFAULT NULL COMMENT '生成采购单标记',
    model varchar(100) DEFAULT NULL COMMENT '原料型号',
    weight decimal(20,6) DEFAULT NULL COMMENT '原料重量',
    line_remark varchar(500) DEFAULT NULL COMMENT '用料备注',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记，0 保留，1 删除',
    PRIMARY KEY (id),
    KEY idx_material_line_process (process_id,deleted,seq,id),
    CONSTRAINT ck_material_line_flags CHECK (process_id>0 AND deleted IN (0,1)),
    KEY idx_material_line_step (process_id,step_id,deleted,seq,id),
    KEY idx_material_line_material (material_id,deleted),
    KEY idx_material_line_style (style_id,deleted),
    KEY idx_material_line_supplier (supplier_id,deleted),
    CONSTRAINT ck_material_line_refs CHECK (step_id>0 AND material_kind IN ('FABRIC','ACCESSORY') AND material_id>0
        AND (style_id IS NULL OR style_id>0) AND (supplier_id IS NULL OR supplier_id>0)),
    CONSTRAINT ck_material_line_values CHECK ((ratio IS NULL OR ratio BETWEEN 0 AND 100)
        AND (quantity IS NULL OR quantity>=0) AND (weight IS NULL OR weight>=0)
        AND (generate_order IS NULL OR generate_order IN (0,1)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料管理 加工用料';

CREATE TABLE material_process_craft (
    id bigint unsigned NOT NULL COMMENT '工艺明细行主键',
    process_id bigint unsigned NOT NULL COMMENT '工序档案主键',
    step_id bigint unsigned NOT NULL COMMENT '所属的已保存工序行',
    seq int unsigned NOT NULL DEFAULT 0 COMMENT '同组行排序',
    craft varchar(160) NOT NULL COMMENT '工艺内容',
    craft_remark varchar(500) DEFAULT NULL COMMENT '工艺备注',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记，0 保留，1 删除',
    PRIMARY KEY (id),
    KEY idx_material_craft_process (process_id,deleted,seq,id),
    CONSTRAINT ck_material_craft_flags CHECK (process_id>0 AND deleted IN (0,1)),
    KEY idx_material_craft_step (process_id,step_id,deleted,seq,id),
    CONSTRAINT ck_material_craft_content CHECK (step_id>0 AND CHAR_LENGTH(TRIM(craft))>0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料管理 工艺明细';

START TRANSACTION;
SET @support_page_design_id = (SELECT COALESCE(MAX(id), 0) FROM support_page_design);
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'materialProcess','{"fields":[],"actions":[]}');
-- 独立空字典，只存可选工艺文字，不从旧系统导入数据。
SET @dict_id = (SELECT COALESCE(MAX(id), 0) FROM `dict`);
SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '面料加工工序·工艺', 'material_process_craft', '工序工艺可选文字，允许手填', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
COMMIT;
