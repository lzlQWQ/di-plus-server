-- 在 .63 后执行一次。收货箱码仅作入库时的实箱标签快照，不改变工票额度或现有出入库关系。
-- 先检查 piece_stock.box_code 不存在。执行中断先核对列定义，不重放，不回填历史单据。
ALTER TABLE piece_stock
    ADD COLUMN box_code varchar(64) NULL COMMENT '收货箱码' AFTER ticket_version;
