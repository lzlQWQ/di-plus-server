-- 依赖库存月结 V20261228.47。只创建财务期间表，不修改原单价、库存、流水和授权。
-- 执行前备份并确认无同名表。中断需核实实际结构，禁止重复执行。核验唯一键、检查约束及零行。
CREATE TABLE finance_month_cost (
    id bigint(20) unsigned NOT NULL COMMENT '财务期间主键',
    department_id bigint(20) unsigned NOT NULL COMMENT '首次盘点所属部门',
    warehouse_id bigint(20) unsigned NOT NULL COMMENT '实际仓库',
    book varchar(12) NOT NULL COMMENT '库存账簿',
    period_start date NOT NULL COMMENT '自然月第一天',
    status varchar(12) NOT NULL COMMENT '财务期间状态',
    valuation json NOT NULL COMMENT '最新逐批成本及历次已结数量和金额',
    version int unsigned NOT NULL DEFAULT 1 COMMENT '盘点版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_finance_month_cost (warehouse_id, book, period_start),
    CONSTRAINT ck_finance_month_cost_day CHECK (DAYOFMONTH(period_start) = 1),
    CONSTRAINT ck_finance_month_cost_book CHECK (book IN ('finished', 'material')),
    CONSTRAINT ck_finance_month_cost_status CHECK (status IN ('DRAFT', 'APPROVED', 'CLOSED', 'LOCKED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务管理·按仓分账盘点及金额月结';
-- book 为 finished 成品、material 物料。status 为 DRAFT 草稿、APPROVED 已审核、CLOSED 已月结、LOCKED 已锁期。
