-- 依赖 V20261228.25。停写、备份 sample_line，核实工作号列及独立占用表尚未存在。
-- 旧行不猜测工作归属。来源明细和手工工资行填写工作号，保留原来源行唯一约束。
ALTER TABLE sample_line
    ADD COLUMN work_code varchar(120) NULL COMMENT '样板生产或手工计件工作号' AFTER active_work_line_id;

-- 样衣明细原有五个非主键索引。独立保存有效占用，工资单作废或删行时释放。
CREATE TABLE sample_work_claim (
    wage_line_id bigint(20) unsigned NOT NULL COMMENT '工资行主键',
    wage_id bigint(20) unsigned NOT NULL COMMENT '工资单主键',
    work_key varchar(162) NOT NULL COMMENT '样品订单、员工和工作号组成的占用键',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (wage_line_id),
    UNIQUE KEY uk_sample_work_claim (work_key),
    KEY idx_sample_work_wage (wage_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='样衣管理 · 计件工作号有效占用';
-- DDL 隐式提交，重复执行应拒绝。核验原行数、金额、来源占用不变及同号冲突拦截。
-- 中断查表结构后只补缺项。已有新记录先停写保全工作号及占用并核对工资，不可直接删表或删列。
