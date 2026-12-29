-- 面辅料采购复审、工厂财审与原币调价。前置 V20261224.10 和 trade_order。
-- 仅新增允许为空的列，存量单据不回填，功能开关及角色授权均不修改。
-- MySQL DDL 各自提交，执行前备份两表。中断时核实已完成的列，仅补缺失语句。
-- 同一升级不可重放。若需回退先停写并保留新增调价记录，再按备份恢复两表。
ALTER TABLE trade_order
    ADD COLUMN rechecked_at DATETIME NULL COMMENT '采购复审时间' AFTER approved_at,
    ADD COLUMN factory_financed_at DATETIME NULL COMMENT '工厂财审时间' AFTER rechecked_at;

ALTER TABLE trade_order_adjustment_history
    ADD COLUMN old_price DECIMAL(20,8) UNSIGNED NULL COMMENT '调整前采购单价' AFTER new_quantity,
    ADD COLUMN new_price DECIMAL(20,8) UNSIGNED NULL COMMENT '调整后采购单价' AFTER old_price,
    COMMENT = '订单领域生产订单变更与采购调价轨迹';
-- 采购单状态 SUBMITTED 表示已提交待审核，仍按待审数量占用。
