-- V20261231.11 独立领料通知来源。前置主库 V20261231.10，适用于原 ck_notice_line_source 仍有效的 notice_line。
-- 停写并核实授权、备份可恢复、现有来源二选一且以下七列和新约束均不存在，一次执行本条 ALTER。
-- 仅调整业务表 notice_line，不写入数据、菜单或角色。旧两类行保持原值，新增字段均为 NULL。
-- DDL 隐式提交，修改 CHECK 需要核验存量数据并可能持有元数据锁。失败或结果不明立即停止，禁止直接重发。
-- 升级后核验七列、约束、总行数和原来源分布。若需回退，停止写入并从已核实备份恢复至升级前版本。
ALTER TABLE notice_line
    DROP CHECK ck_notice_line_source,
    ADD COLUMN stock_lot_id bigint(20) unsigned NULL COMMENT '库存领用的指定物料批次',
    ADD COLUMN item_material_id bigint(20) unsigned NULL COMMENT '按款领用的款号用料行',
    ADD COLUMN source_revision int unsigned NULL COMMENT '独立领料的批次或款号用料行版本',
    ADD COLUMN source_batch varchar(200) NULL COMMENT '库存领用时的批号',
    ADD COLUMN source_spec varchar(200) NULL COMMENT '独立领料时的规格',
    ADD COLUMN source_color varchar(200) NULL COMMENT '独立领料时的色号',
    ADD COLUMN source_unit varchar(200) NULL COMMENT '独立领料时的库存单位',
    ADD CONSTRAINT ck_notice_line_origin CHECK (
        (stock_lot_id IS NULL AND item_material_id IS NULL AND source_revision IS NULL
            AND source_batch IS NULL AND source_spec IS NULL AND source_color IS NULL AND source_unit IS NULL
            AND ((source_line_id IS NOT NULL AND bom_id IS NULL AND style_line_id IS NULL)
                OR (source_line_id IS NULL AND bom_id IS NOT NULL AND style_line_id IS NOT NULL)))
        OR (source_line_id IS NULL AND bom_id IS NULL AND style_line_id IS NULL
            AND source_revision IS NOT NULL AND source_unit IS NOT NULL AND CHAR_LENGTH(TRIM(source_unit)) > 0
            AND ((stock_lot_id IS NOT NULL AND item_material_id IS NULL
                    AND source_batch IS NOT NULL AND CHAR_LENGTH(TRIM(source_batch)) > 0)
                OR (stock_lot_id IS NULL AND item_material_id IS NOT NULL AND source_batch IS NULL)))
    );
