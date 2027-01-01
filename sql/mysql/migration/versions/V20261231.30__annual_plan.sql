-- .30 新建年度企划与设计师分配及两份初始布局。先执行独立核对，不补写旧记录。
-- MySQL DDL 非事务性步骤。中途失败必须按实际成功的对象核对处理，禁止重跑。

CREATE TABLE annual_plan (
    id bigint unsigned NOT NULL COMMENT '年度企划主键',
    department_id bigint unsigned NOT NULL COMMENT '建档部门',
    number varchar(64) NOT NULL COMMENT '单号',
    status varchar(16) NOT NULL COMMENT '状态，DRAFT 草稿，APPROVED 已审核，VOID 已作废',
    approved_time datetime DEFAULT NULL COMMENT '审核时间',
    name varchar(160) NOT NULL COMMENT '企划名称',
    product_year smallint unsigned NOT NULL COMMENT '年度',
    season_id bigint unsigned NOT NULL COMMENT '季节',
    brand varchar(100) DEFAULT NULL COMMENT '品牌',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    season_label varchar(500) NOT NULL COMMENT '季节名称快照',
    season_value varchar(500) NOT NULL COMMENT '季节值快照',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_annual_plan_number (number),
    KEY idx_annual_plan_dept (department_id,status,id),
    KEY idx_annual_plan_self (create_by,status,id),
    KEY idx_annual_plan_year (product_year,season_id,id),
    CONSTRAINT ck_annual_plan_state CHECK (status IN ('DRAFT','APPROVED','VOID') AND (status='APPROVED')=(approved_time IS NOT NULL)),
    CONSTRAINT ck_annual_plan_year CHECK (product_year BETWEEN 1000 AND 9999)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='研发 年度企划';

CREATE TABLE annual_quota (
    id bigint unsigned NOT NULL COMMENT '企划额度主键',
    plan_id bigint unsigned NOT NULL COMMENT '年度企划主键',
    seq int unsigned NOT NULL COMMENT '行序',
    series_id bigint unsigned NOT NULL COMMENT '系列',
    middle_id bigint unsigned NOT NULL COMMENT '中类',
    category_id bigint unsigned NOT NULL COMMENT '小类',
    quantity int unsigned NOT NULL COMMENT '企划款数',
    gender_id bigint unsigned DEFAULT NULL COMMENT '性别',
    wave_id bigint unsigned DEFAULT NULL COMMENT '波段',
    listing_month tinyint unsigned DEFAULT NULL COMMENT '上市月份',
    theme varchar(120) DEFAULT NULL COMMENT '企划主题',
    tag_price decimal(18,4) DEFAULT NULL COMMENT '吊牌价',
    target_cost decimal(18,4) DEFAULT NULL COMMENT '目标成本',
    line_remark varchar(500) DEFAULT NULL COMMENT '明细备注',
    series_label varchar(500) NOT NULL COMMENT '系列名称快照',
    series_value varchar(500) NOT NULL COMMENT '系列值快照',
    middle_version int unsigned NOT NULL COMMENT '中类版本',
    category_version int unsigned NOT NULL COMMENT '小类版本',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标志，0 保留，1 删除',
    PRIMARY KEY (id),
    KEY idx_annual_quota_parent (plan_id,deleted,seq,id),
    KEY idx_annual_quota_class (category_id,middle_id,series_id),
    CONSTRAINT ck_annual_quota_row CHECK (seq > 0 AND deleted IN (0,1)),
    CONSTRAINT ck_annual_quota_values CHECK (quantity BETWEEN 1 AND 99999 AND middle_id<>category_id AND (listing_month IS NULL OR listing_month BETWEEN 1 AND 12) AND (tag_price IS NULL OR tag_price >= 0) AND (target_cost IS NULL OR target_cost >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='研发 企划额度';

CREATE TABLE annual_allocation (
    id bigint unsigned NOT NULL COMMENT '企划分配主键',
    department_id bigint unsigned NOT NULL COMMENT '建档部门',
    number varchar(64) NOT NULL COMMENT '单号',
    status varchar(16) NOT NULL COMMENT '状态，DRAFT 草稿，APPROVED 已审核，VOID 已作废',
    approved_time datetime DEFAULT NULL COMMENT '审核时间',
    plan_id bigint unsigned NOT NULL COMMENT '年度企划',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    plan_version int unsigned NOT NULL COMMENT '企划审核版本',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_annual_allocation_number (number),
    KEY idx_annual_allocation_dept (department_id,status,id),
    KEY idx_annual_allocation_self (create_by,status,id),
    KEY idx_annual_allocation_plan (plan_id,status,id),
    CONSTRAINT ck_annual_allocation_state CHECK (status IN ('DRAFT','APPROVED','VOID') AND (status='APPROVED')=(approved_time IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='研发 企划分配';

CREATE TABLE annual_assignment (
    id bigint unsigned NOT NULL COMMENT '设计师分配主键',
    allocation_id bigint unsigned NOT NULL COMMENT '企划分配主键',
    seq int unsigned NOT NULL COMMENT '行序',
    quota_id bigint unsigned NOT NULL COMMENT '企划额度行',
    designer_id bigint unsigned NOT NULL COMMENT '设计师',
    item_name varchar(160) NOT NULL COMMENT '企划款名',
    project_name varchar(160) DEFAULT NULL COMMENT '项目名称',
    line_remark varchar(500) DEFAULT NULL COMMENT '明细备注',
    designer_department_id bigint unsigned NOT NULL COMMENT '分配时设计师部门',
    designer_name varchar(160) NOT NULL COMMENT '分配时设计师姓名快照',
    style_id bigint unsigned DEFAULT NULL COMMENT '生成款号',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标志，0 保留，1 删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_annual_assignment_item (style_id),
    KEY idx_annual_assignment_parent (allocation_id,deleted,seq,id),
    KEY idx_annual_assignment_quota (quota_id,deleted,allocation_id),
    KEY idx_annual_assignment_user (designer_id,designer_department_id,deleted),
    CONSTRAINT ck_annual_assignment_row CHECK (seq > 0 AND deleted IN (0,1)),
    CONSTRAINT ck_annual_assignment_item CHECK (style_id IS NULL OR deleted=0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='研发 设计师分配';

START TRANSACTION;
SET @annual_design_id = (SELECT COALESCE(MAX(id),0) FROM support_page_design);
INSERT INTO support_page_design(id,resource_code,layout_text) VALUES
    (@annual_design_id+1,'annualPlan','{"fields":[],"actions":[]}'),
    (@annual_design_id+2,'annualAllocation','{"fields":[],"actions":[]}');
COMMIT;
