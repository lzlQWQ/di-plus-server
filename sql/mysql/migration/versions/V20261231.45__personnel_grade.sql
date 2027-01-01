-- V20261231.45 在 .44 已验收的原开发主线上，先核对职务等级_核对.sql 与备份。DDL 隐式提交，禁止重放。
-- 等级独立建档，员工关联按员工与等级范围交集查询。不读取旧系统，不改员工等级文字、工资、考勤、绩效和计时工单。
CREATE TABLE personnel_grade (
    id bigint(20) unsigned NOT NULL COMMENT '职务等级主键',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    code varchar(50) NOT NULL COMMENT '职务等级编码',
    name varchar(120) NOT NULL COMMENT '职务等级名称',
    salary decimal(16,2) unsigned DEFAULT NULL COMMENT '最低薪资，未设置与零分开保存',
    complement int unsigned DEFAULT NULL COMMENT '编制人数，未设置不按零人解释',
    sort_order int unsigned NOT NULL DEFAULT 0 COMMENT '档案排列序号',
    enabled tinyint unsigned NOT NULL DEFAULT 1 COMMENT '启用标记',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记',
    active_code varchar(50) GENERATED ALWAYS AS (IF(deleted=0,code,NULL)) STORED COMMENT '使用中的唯一编码',
    PRIMARY KEY (id),
    UNIQUE KEY uk_personnel_grade_code (active_code),
    KEY idx_personnel_grade_dept (department_id,deleted,sort_order,id),
    KEY idx_personnel_grade_self (create_by,deleted,sort_order,id),
    KEY idx_personnel_grade_choice (enabled,deleted,sort_order,code,id),
    CONSTRAINT ck_personnel_grade_identity CHECK (CHAR_LENGTH(TRIM(code))>0 AND CHAR_LENGTH(TRIM(name))>0),
    CONSTRAINT ck_personnel_grade_numbers CHECK (sort_order<=2147483647 AND (complement IS NULL OR complement<=2147483647)),
    CONSTRAINT ck_personnel_grade_flags CHECK (enabled IN (0,1) AND deleted IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='人事管理 · 职务等级、最低薪资与编制';
-- enabled 1 启用、0 停用。deleted 0 保留、1 逻辑删除。排序升序，编制人数不自动扣减，最低薪资不自动结算。

CREATE TABLE personnel_employee_grade (
    id bigint(20) unsigned NOT NULL COMMENT '员工职务等级变更主键',
    employee_id bigint(20) unsigned NOT NULL COMMENT '所属业务员工主键',
    employee_version int unsigned NOT NULL COMMENT '本次变更确认后的员工版本',
    grade_id bigint(20) unsigned NOT NULL COMMENT '来源职务等级主键',
    grade_version int unsigned NOT NULL COMMENT '关联时的职务等级版本',
    grade_code varchar(50) NOT NULL COMMENT '关联时的等级编码',
    grade_name varchar(120) NOT NULL COMMENT '关联时的等级名称',
    salary_snapshot decimal(16,2) unsigned DEFAULT NULL COMMENT '关联时的最低薪资，解除记录不存金额',
    effective_date date NOT NULL COMMENT '变更生效日',
    assigned tinyint unsigned NOT NULL COMMENT '关联动作',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记，历史只追加',
    PRIMARY KEY (id),
    UNIQUE KEY uk_employee_grade_version (employee_id,employee_version),
    KEY idx_employee_grade_source (grade_id,deleted,employee_id),
    KEY idx_employee_grade_history (employee_id,deleted,employee_version,id),
    CONSTRAINT ck_employee_grade_source CHECK (employee_id>0 AND grade_id>0 AND employee_version>0),
    CONSTRAINT ck_employee_grade_identity CHECK (CHAR_LENGTH(TRIM(grade_code))>0 AND CHAR_LENGTH(TRIM(grade_name))>0),
    CONSTRAINT ck_employee_grade_event CHECK (assigned IN (0,1) AND deleted=0 AND (assigned=1 OR salary_snapshot IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='人事管理 · 员工职务等级关联及解除记录';
-- assigned 1 关联、0 解除。deleted 仅取 0，按员工版本追加留痕。旧文字不作主键，不迁移既有工资数据。

-- 只初始化新档案空布局，不改业务员工布局。
START TRANSACTION;
SET @support_page_design_id = (SELECT COALESCE(MAX(id), 0) FROM support_page_design);
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'personnelGrade','{"fields":[],"actions":[]}');
COMMIT;
