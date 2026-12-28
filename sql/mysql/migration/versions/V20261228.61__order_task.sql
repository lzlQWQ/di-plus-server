-- 前置 V20261228.60，停写备份后确认任务表不存在。无需回填订单，不向任何人员发送历史消息。
-- 仅保存指派时的单号和节点名称，审批、动态值和站内信复用原有表。订单锁内检查重复节点。
-- 验收检查单号唯一性、来源、责任人、部门及创建人索引。DDL 中断后停止，核查版本及对象，恢复备份再继续。
CREATE TABLE trade_order_task (
    id bigint(20) unsigned NOT NULL COMMENT '任务主键',
    number varchar(32) NOT NULL COMMENT '任务单号',
    production_id bigint(20) unsigned NOT NULL COMMENT '生产订单主键',
    production_no varchar(64) NOT NULL COMMENT '指派时的生产单号',
    milestone_id bigint(20) unsigned DEFAULT NULL COMMENT '生产订单周期节点主键',
    node_name varchar(100) DEFAULT NULL COMMENT '指派时的节点名称',
    title varchar(100) NOT NULL COMMENT '任务名称',
    assignee_id bigint(20) unsigned NOT NULL COMMENT '当前责任人',
    due_date date NOT NULL COMMENT '截止日期',
    remark varchar(500) DEFAULT NULL COMMENT '任务说明',
    status varchar(16) NOT NULL COMMENT '任务状态',
    received_at datetime DEFAULT NULL COMMENT '本次接收时间',
    completed_at datetime DEFAULT NULL COMMENT '完成时间',
    result varchar(500) DEFAULT NULL COMMENT '完成说明',
    cancel_reason varchar(500) DEFAULT NULL COMMENT '撤销原因',
    cancelled_at datetime DEFAULT NULL COMMENT '撤销时间',
    remind_count int unsigned NOT NULL DEFAULT 0 COMMENT '人工催办次数',
    last_remind_at datetime DEFAULT NULL COMMENT '最后催办时间',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '修改人',
    update_time datetime DEFAULT NULL COMMENT '修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_number (number),
    KEY idx_task_production (production_id,deleted,milestone_id,status),
    KEY idx_task_assignee (assignee_id,deleted,status,due_date),
    KEY idx_task_department (department_id,deleted,create_time),
    KEY idx_task_creator (create_by,deleted,create_time),
    CONSTRAINT chk_task_status CHECK (status IN ('PENDING','ACCEPTED','COMPLETED','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产管理·订单任务';
-- status PENDING 待接收，ACCEPTED 已接收，COMPLETED 已完成，CANCELLED 已撤销。
-- deleted 0 有效，1 已删除。撤销仅改变任务状态，不删除历史。
