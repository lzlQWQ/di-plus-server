-- .51 已完成。先停写制单、成本、工资、分摊及菜单授权并核实可恢复备份。
-- 仅建空表，既往核算版本和分摊金额保持原值。DDL 失败或结果不明先查实，不重复执行。
CREATE TABLE mps_cost_closure (
    id bigint(20) unsigned NOT NULL COMMENT '归集事件主键',
    mps_id bigint(20) unsigned NOT NULL COMMENT '生产制单主键',
    revision int unsigned NOT NULL COMMENT '原已确认核算修订号',
    seq int unsigned NOT NULL COMMENT '该版核算的归集事件序号',
    state varchar(12) NOT NULL COMMENT 'COLLECTED 已采集 CLOSED 已结案 REOPENED 已解结',
    reason varchar(300) DEFAULT NULL COMMENT '结案说明',
    result json NOT NULL COMMENT '确认成本和件数及该制单已审分摊依据',
    fingerprint char(64) NOT NULL COMMENT '确认修订及归集依据摘要',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_cost_closure_revision (mps_id,revision,seq),
    CONSTRAINT ck_cost_closure_revision CHECK (revision > 0 AND seq > 0),
    CONSTRAINT ck_cost_closure_state CHECK (state IN ('COLLECTED','CLOSED','REOPENED')),
    CONSTRAINT ck_cost_closure_reason CHECK ((state='CLOSED' AND reason IS NOT NULL AND CHAR_LENGTH(TRIM(reason))>0)
        OR (state<>'CLOSED' AND reason IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产管理 · 制单核算分摊归集和结案记录';
