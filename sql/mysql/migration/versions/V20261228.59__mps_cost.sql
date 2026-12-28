-- 生产管理 · 制单成本。依赖生产制单、领退料、排产报工、外协及加工核销迁移。
-- 仅在备份后停写并核对 mps_cost 尚不存在时执行。建表后为空，不回填历史成本，不授予角色。
-- 每个制单的确认和撤销按序追加，唯一键兼顾并发防重、最新版本和历史查询。
-- DDL 不支持事务回滚，异常立即停止，核对迁移记录和实际结构，按备份恢复，不重放。
CREATE TABLE mps_cost (
    id bigint(20) unsigned NOT NULL COMMENT '成本记录主键',
    mps_id bigint(20) unsigned NOT NULL COMMENT '生产制单主键',
    revision int unsigned NOT NULL COMMENT '本制单的核算修订号',
    confirmed tinyint(1) unsigned NOT NULL COMMENT '操作后是否已确认',
    result json NOT NULL COMMENT '核算结果、费用明细及追溯依据',
    fingerprint char(64) NOT NULL COMMENT '核算来源摘要',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_mps_cost_revision (mps_id,revision),
    CONSTRAINT chk_mps_cost_revision CHECK (revision > 0),
    CONSTRAINT chk_mps_cost_confirmed CHECK (confirmed IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产管理·制单成本确认及撤销记录';
-- confirmed 1 表示确认，0 表示撤销。试算不落库，业务层按制单和来源权限管理历史。
