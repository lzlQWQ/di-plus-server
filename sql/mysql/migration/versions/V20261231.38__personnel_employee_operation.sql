-- V20261231.38 在已完成 .37 的主线上新增业务员工工序技能。先按业务员工工序技能_核对.sql 核查并备份。
-- DDL 隐式提交，仅执行一次。员工主档、公司布局及既有技能文字与评分不回填。
CREATE TABLE personnel_employee_operation (
    id bigint(20) unsigned NOT NULL COMMENT '员工工序技能主键',
    employee_id bigint(20) unsigned NOT NULL COMMENT '业务员工主键',
    operation_id bigint(20) unsigned NOT NULL COMMENT '工序档案主键',
    operation_level tinyint unsigned NOT NULL COMMENT '工序评定等级',
    version int unsigned NOT NULL DEFAULT 1 COMMENT '并发版本',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    active_operation_id bigint(20) unsigned GENERATED ALWAYS AS (IF(deleted=0,operation_id,NULL)) STORED COMMENT '有效工序唯一键',
    PRIMARY KEY (id),
    UNIQUE KEY uk_employee_operation_active (employee_id,active_operation_id),
    KEY idx_employee_operation_rows (employee_id,deleted,id),
    KEY idx_employee_operation_reference (operation_id,deleted,id),
    CONSTRAINT ck_employee_operation_source CHECK (employee_id>0 AND operation_id>0),
    CONSTRAINT ck_employee_operation_level CHECK (operation_level IN (0,13,38,63,88,100)),
    CONSTRAINT ck_employee_operation_flags CHECK (version>0 AND deleted IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='人事管理 · 业务员工工序技能';
-- operation_level 0 E，13 D，38 C，63 B，88 A，100 A+。未评定不建行，清除时移除关联，0 是有效等级。
-- deleted 0 保留，1 已删除。公司沿当前业务库隔离，建档部门和个人范围依附所属员工，不复制部门或建立独立人员范围。
