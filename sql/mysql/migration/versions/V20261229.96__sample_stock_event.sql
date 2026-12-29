-- 样品管理，依赖 V20261228.99、借还和仓库档案。新增一张空表，扩展原报价转入检查，不迁移历史借还或分配权限。
-- 核验同名对象不存在并备份。重复执行应在 CREATE 失败，中断后先核对 SHOW CREATE TABLE。
-- 已开始过账时须停写并连同样品订单、借还流水恢复同一备份，不能单独删除流水。
CREATE TABLE sample_stock_event (
    id bigint(20) unsigned NOT NULL COMMENT '流水主键',
    source_id bigint(20) unsigned NOT NULL COMMENT '样品订单',
    source_version int unsigned NOT NULL COMMENT '过账后的样品订单版本',
    source_line_id bigint(20) unsigned NOT NULL COMMENT '原样品配码行',
    piece_code varchar(64) NOT NULL COMMENT '样衣逐件码',
    color varchar(120) NOT NULL COMMENT '过账时颜色',
    biz_size varchar(120) NOT NULL COMMENT '过账时尺码',
    warehouse_id bigint(20) unsigned NOT NULL COMMENT '样衣仓',
    action_code varchar(24) NOT NULL COMMENT '收发动作',
    delta tinyint NOT NULL COMMENT '收入为正发出为负的件数',
    balance tinyint unsigned NOT NULL COMMENT '本件过账后实存',
    previous_id bigint(20) unsigned DEFAULT NULL COMMENT '同码上一笔流水',
    loan_id bigint(20) unsigned DEFAULT NULL COMMENT '借单',
    loan_line_id bigint(20) unsigned DEFAULT NULL COMMENT '原借出行',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sample_stock_piece (source_id,piece_code,source_version),
    UNIQUE KEY uk_sample_stock_previous (previous_id),
    KEY ix_sample_stock_page (source_id,create_time,id),
    CONSTRAINT ck_sample_stock_balance CHECK ((delta=1 AND balance=1) OR (delta=-1 AND balance=0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='样品管理-逐件专仓收发流水';
-- action_code: RECEIPT 入库，ISSUE 出库，REVERSE_IN 入库冲销，REVERSE_OUT 出库冲销，
-- BORROW 借出，REVOKE 撤销借出，RETURN 归还。
-- 已存在的报价记录仍满足检查。中断时先核实流水表和约束，禁止整份重放。
ALTER TABLE sample_document
    DROP CHECK chk_sample_quote_production,
    MODIFY COLUMN production_order_id bigint unsigned NULL COMMENT '转报价或样品订单的来源生产订单' AFTER style_id,
    ADD CONSTRAINT chk_sample_production_source CHECK
        (production_order_id IS NULL OR (kind IN ('quote','order') AND production_order_id > 0));
