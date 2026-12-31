-- 依赖 V20261231.09。按升级清单确认 product_item.formal_time 不存在后执行一次。
-- 只记录升级后实际转正式款的时间。旧款、直接新建的正式款均不猜测日期。
-- ALTER TABLE 隐式提交，执行前停写并验证备份。
ALTER TABLE product_item
    ADD COLUMN formal_time datetime DEFAULT NULL COMMENT '最近一次由设计转正式款的时间' AFTER design_flag;
