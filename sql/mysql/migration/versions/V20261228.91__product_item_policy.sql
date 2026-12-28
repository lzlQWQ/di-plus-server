-- 款号策略。前置 V20261228.90 及 product_item、product_item_customer、trade_order_line、mps_line。
-- 停写并备份，确认下列表及索引不存在。DDL 单独提交，失败后停止并核对版本，恢复备份再执行。
-- 验收：空前缀初始记录唯一，两张业务表新增索引存在；未回填或改动既有档案、配置和角色授权。
CREATE TABLE product_item_sequence (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    prefix varchar(160) NOT NULL COMMENT '款名前缀，空前缀行同时用于公司内查重串行锁',
    last_number bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '该前缀已分配的最后一个流水号',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_item_prefix (prefix)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理·自动款名流水';

SET @product_item_sequence_id = (SELECT COALESCE(MAX(id), 0) FROM product_item_sequence);
SET @product_item_sequence_id = @product_item_sequence_id + 1;
INSERT INTO product_item_sequence (id, prefix, last_number, create_time) VALUES (@product_item_sequence_id, '', 0, NOW());

ALTER TABLE product_item_customer ADD INDEX idx_product_customer_policy_code (customer_item_code, deleted, item_id);
ALTER TABLE mps_line ADD INDEX idx_mps_policy_item (item_id, deleted, order_id);
