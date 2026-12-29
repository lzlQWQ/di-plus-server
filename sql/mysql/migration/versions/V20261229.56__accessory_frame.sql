-- 依赖库存单据 .04。停写备份后一次执行。结构重复或部分完成时先核实，禁止整批重放。
-- 框码只供辅料单据使用，原单没有框码。单头已有五个索引，单独保存可释放的跨仓排他关系。
ALTER TABLE stock_document
    ADD COLUMN frame_code varchar(100) NULL COMMENT '辅料框码' AFTER reason;
-- stock_document.kind 增加 frame 辅料唯一码与装框。
CREATE TABLE stock_frame_binding (
    id bigint(20) unsigned NOT NULL COMMENT '库存单据主键',
    frame_code varchar(100) NOT NULL COMMENT '有效占用的辅料框码',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_stock_frame_code (frame_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='库存管理辅料框当前占用';
