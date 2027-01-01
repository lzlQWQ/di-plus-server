-- 在 .41 后执行，菜单为独立 .43。先停写样单和外协业务，备份并运行 样品订单转外协_核对.sql。
-- 逐条执行，每次 ALTER 均会隐式提交。中断后核对已完成列和唯一键，不回填、不改旧单。
-- 1. 样单来源只写入新建的外协加工单。草稿、已审均占用。作废或逻辑删除时自动释放，保留原来源。
ALTER TABLE cooperation_document
    ADD COLUMN sample_order_id bigint(20) unsigned NULL COMMENT '样品订单转外协的原单主键',
    ADD COLUMN sample_order_version int unsigned NULL COMMENT '转外协时的样品订单版本',
    ADD COLUMN active_sample_order_id bigint(20) unsigned GENERATED ALWAYS AS (
        CASE WHEN kind='process' AND deleted=0 AND status<>'VOID' THEN sample_order_id ELSE NULL END
    ) STORED COMMENT '有效外协加工单占用的样品订单主键',
    ADD UNIQUE KEY uk_coop_active_sample (active_sample_order_id);

-- 2. 产出行带原配码主键及版本，原料行、普通开单及生产单转入均留空。沿用原表字符集和排序规则。
ALTER TABLE cooperation_line
    ADD COLUMN sample_line_id bigint(20) unsigned NULL COMMENT '样品订单原配码行主键',
    ADD COLUMN sample_line_version int unsigned NULL COMMENT '转外协时的原配码版本';
