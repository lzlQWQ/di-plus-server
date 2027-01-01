-- V20261231.28 生产执行领域。停写并核对空表名、布局业务键及版本后执行一次。
-- 已有制单、人员、裁剪与派工均不回填。DDL 隐式提交，发生异常时保留现场逐项核查。
CREATE TABLE workstation_equipment (
    id bigint unsigned NOT NULL COMMENT '设备组或机台主键',
    department_id bigint unsigned NOT NULL COMMENT '建档部门',
    parent_id bigint unsigned DEFAULT NULL COMMENT '机台所属设备组主键，设备组自身为空',
    code varchar(50) NOT NULL COMMENT '同级设备组或机台编码',
    auto_code tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码来源，0 手填，1 自动',
    name varchar(120) NOT NULL COMMENT '设备组或机台名称',
    specification varchar(160) DEFAULT NULL COMMENT '规格型号',
    station_no varchar(160) DEFAULT NULL COMMENT '工位编号',
    status varchar(16) NOT NULL COMMENT '启用状态，ENABLED 启用，DISABLED 停用',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记，0 保留，1 删除',
    parent_key bigint unsigned GENERATED ALWAYS AS (COALESCE(parent_id,0)) STORED COMMENT '设备组本级编码空间为零',
    active_code varchar(50) GENERATED ALWAYS AS (IF(deleted=0,code,NULL)) STORED COMMENT '仍存在的编码',
    PRIMARY KEY (id),
    UNIQUE KEY uk_station_equipment_code (parent_key,active_code),
    KEY idx_station_equipment_parent (parent_id,deleted,status,id),
    KEY idx_station_equipment_dept (department_id,deleted,parent_id,create_time,id),
    KEY idx_station_equipment_self (create_by,deleted,parent_id,create_time,id),
    CONSTRAINT ck_station_equipment_parent CHECK (parent_id IS NULL OR (parent_id>0 AND parent_id<>id)),
    CONSTRAINT ck_station_equipment_status CHECK (status IN ('ENABLED','DISABLED')),
    CONSTRAINT ck_station_equipment_name CHECK (CHAR_LENGTH(TRIM(code))>0 AND CHAR_LENGTH(TRIM(name))>0),
    CONSTRAINT ck_station_equipment_flags CHECK (deleted IN (0,1) AND auto_code IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产执行 设备组与机台，状态 ENABLED 启用 DISABLED 停用';

CREATE TABLE workstation_plan (
    id bigint unsigned NOT NULL COMMENT '工位方案主键',
    department_id bigint unsigned NOT NULL COMMENT '建档部门',
    number varchar(50) NOT NULL COMMENT '方案单号',
    mps_id bigint unsigned NOT NULL COMMENT '生产制单主键',
    mode varchar(16) NOT NULL COMMENT '方案类型，PERSON 按班组，MACHINE 按设备组',
    team_id bigint unsigned DEFAULT NULL COMMENT '人员方案所属生产班组',
    group_id bigint unsigned DEFAULT NULL COMMENT '机台方案所属设备组',
    status varchar(16) NOT NULL COMMENT '单据状态，DRAFT 草稿，APPROVED 已审核，VOID 已作废',
    approved_time datetime DEFAULT NULL COMMENT '最近生效的审核时间',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_owner bigint unsigned GENERATED ALWAYS AS (IF(status='VOID',NULL,COALESCE(team_id,group_id))) STORED COMMENT '未作废的方案归属主键',
    PRIMARY KEY (id),
    UNIQUE KEY uk_station_plan_number (number),
    UNIQUE KEY uk_station_plan_owner (mps_id,mode,active_owner),
    KEY idx_station_plan_group (group_id,status,id),
    KEY idx_station_plan_dept (department_id,status,create_time,id),
    KEY idx_station_plan_self (create_by,status,create_time,id),
    CONSTRAINT ck_station_plan_owner CHECK (
        (mode='PERSON' AND team_id IS NOT NULL AND team_id>0 AND group_id IS NULL)
        OR (mode='MACHINE' AND group_id IS NOT NULL AND group_id>0 AND team_id IS NULL)),
    CONSTRAINT ck_station_plan_status CHECK (
        (status IN ('DRAFT','VOID') AND approved_time IS NULL)
        OR (status='APPROVED' AND approved_time IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产执行 工位方案，PERSON 人员 MACHINE 机台，DRAFT 草稿 APPROVED 已审核 VOID 已作废';

CREATE TABLE workstation_line (
    id bigint unsigned NOT NULL COMMENT '分配行主键',
    plan_id bigint unsigned NOT NULL COMMENT '工位方案主键',
    seq int unsigned NOT NULL COMMENT '方案内显示顺序',
    step_id bigint unsigned NOT NULL COMMENT '本制单工序行主键',
    employee_id bigint unsigned DEFAULT NULL COMMENT '业务员工主键，仅人员方案',
    equipment_id bigint unsigned DEFAULT NULL COMMENT '机台主键，仅机台方案',
    borrowed tinyint unsigned NOT NULL DEFAULT 0 COMMENT '本制单借调，0 否，1 是',
    home_team_id bigint unsigned DEFAULT NULL COMMENT '分配时员工所属班组',
    station_no varchar(160) DEFAULT NULL COMMENT '方案内工位编号',
    line_remark varchar(255) DEFAULT NULL COMMENT '分配说明',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '分配行并发版本',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记，0 保留，1 已撤行',
    active_step bigint unsigned GENERATED ALWAYS AS (IF(deleted=0,step_id,NULL)) STORED COMMENT '未撤行的工序主键',
    resource_key bigint unsigned GENERATED ALWAYS AS (COALESCE(employee_id,equipment_id)) STORED COMMENT '本方案内同类型资源主键',
    PRIMARY KEY (id),
    UNIQUE KEY uk_station_assignment (plan_id,active_step,resource_key),
    KEY idx_station_line_order (plan_id,deleted,seq,id),
    KEY idx_station_line_machine (equipment_id,deleted,plan_id),
    KEY idx_station_line_employee (employee_id,deleted,plan_id),
    CONSTRAINT ck_station_line_resource CHECK (
        (employee_id IS NOT NULL AND employee_id>0 AND home_team_id IS NOT NULL AND equipment_id IS NULL)
        OR (equipment_id IS NOT NULL AND equipment_id>0 AND employee_id IS NULL AND home_team_id IS NULL AND borrowed=0)),
    CONSTRAINT ck_station_line_flags CHECK (borrowed IN (0,1) AND deleted IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产执行 工位方案分配明细，按真实制单工序和人员或机台防重';

CREATE TABLE workstation_dispatch (
    id bigint unsigned NOT NULL COMMENT '工位派工关联主键',
    dispatch_id bigint unsigned NOT NULL COMMENT '实际派工主键',
    plan_id bigint unsigned NOT NULL COMMENT '人员工位方案',
    line_id bigint unsigned NOT NULL COMMENT '本次取用的人员分配行',
    machine_plan_id bigint unsigned DEFAULT NULL COMMENT '本次配套机台方案',
    machine_line_id bigint unsigned DEFAULT NULL COMMENT '本次配套机台分配行',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_station_dispatch (dispatch_id),
    KEY idx_station_dispatch_plan (plan_id,dispatch_id),
    KEY idx_station_dispatch_machine (machine_plan_id,dispatch_id),
    CONSTRAINT ck_station_dispatch_pair CHECK ((machine_plan_id IS NULL)=(machine_line_id IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产执行 工位与派工真实关联，取消保留历史';

START TRANSACTION;
SET @station_design_id = (SELECT COALESCE(MAX(id),0) FROM support_page_design);
INSERT INTO support_page_design(id,resource_code,layout_text) VALUES
    (@station_design_id+1,'workstationPlan','{"fields":[],"actions":[]}'),
    (@station_design_id+2,'workstationEquipment','{"fields":[],"actions":[]}');
COMMIT;
