-- B13 人员及班组档案。三张新表，不修改平台用户、系统部门和权限。

CREATE TABLE personnel_employee (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    code varchar(48) NOT NULL COMMENT '工号',
    name varchar(64) NOT NULL COMMENT '姓名',
    team_id bigint(20) unsigned DEFAULT NULL COMMENT '班组',
    position_name varchar(60) DEFAULT NULL COMMENT '岗位',
    hire_date date NOT NULL COMMENT '入职日期',
    leave_date date DEFAULT NULL COMMENT '离职日期',
    grade varchar(32) DEFAULT NULL COMMENT '员工等级',
    skills varchar(256) DEFAULT NULL COMMENT '擅长技能',
    quality_score int unsigned DEFAULT NULL COMMENT '质量评分',
    speed_score int unsigned DEFAULT NULL COMMENT '效率评分',
    skill_score int unsigned DEFAULT NULL COMMENT '技能评分',
    total_score int unsigned DEFAULT NULL COMMENT '综合分',
    remark varchar(256) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 1 COMMENT '版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_code (code),
    KEY idx_department (department_id,create_time),
    KEY idx_creator (create_by,create_time),
    KEY idx_team (team_id,hire_date,leave_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='人事管理 · 业务员工';
-- 布尔字段 0 否，1 是。

CREATE TABLE personnel_team (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    code varchar(48) NOT NULL COMMENT '班组编码',
    name varchar(64) NOT NULL COMMENT '班组名称',
    people int unsigned NOT NULL COMMENT '标准人数',
    hours decimal(4,2) unsigned NOT NULL COMMENT '标准日工时',
    specialty varchar(128) DEFAULT NULL COMMENT '擅长部位',
    production tinyint unsigned NOT NULL DEFAULT 0 COMMENT '生产班组',
    outsourced tinyint unsigned NOT NULL DEFAULT 0 COMMENT '委外班组',
    scheduled tinyint unsigned NOT NULL DEFAULT 0 COMMENT '参与排程',
    disabled tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用',
    remark varchar(256) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 1 COMMENT '版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_code (code),
    KEY idx_department (department_id,create_time),
    KEY idx_creator (create_by,create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='人事管理 · 生产班组';
-- 布尔字段 0 否，1 是。

CREATE TABLE personnel_capacity (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    team_id bigint(20) unsigned NOT NULL COMMENT '班组',
    work_date date NOT NULL COMMENT '工作日期',
    people int unsigned NOT NULL COMMENT '基础人数',
    hours decimal(4,2) unsigned NOT NULL COMMENT '每人工时',
    extra_people int unsigned NOT NULL DEFAULT 0 COMMENT '增员人数',
    extra_hours decimal(4,2) unsigned NOT NULL DEFAULT 0 COMMENT '每人加时',
    target_qty int unsigned DEFAULT NULL COMMENT '目标产量',
    person_hours decimal(12,2) unsigned NOT NULL COMMENT '合计人时',
    remark varchar(256) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 1 COMMENT '版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_team_date (team_id,work_date),
    KEY idx_department (department_id,create_time),
    KEY idx_creator (create_by,create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='人事管理 · 班组日人力';
-- 布尔字段 0 否，1 是。
