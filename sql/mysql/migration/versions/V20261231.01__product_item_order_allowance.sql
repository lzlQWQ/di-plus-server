-- 依赖 V20261229.79。仅在下单许可两列和约束均不存在时执行一次。
-- ALTER TABLE 会隐式提交。先停写、备份并核实恢复方式，历史款号不追认为已允许。
ALTER TABLE product_item
    ADD COLUMN order_allowed_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '允许下单标记' AFTER approved_flag,
    ADD COLUMN order_allowed_time datetime DEFAULT NULL COMMENT '允许下单时间' AFTER order_allowed_flag,
    ADD CONSTRAINT ck_product_item_order_allowance CHECK (
        (order_allowed_flag = 0 AND order_allowed_time IS NULL)
        OR (order_allowed_flag = 1 AND order_allowed_time IS NOT NULL)
    );
-- order_allowed_flag 取 0 表示未允许，取 1 表示已允许。与款号审核和设计阶段分别管理。
