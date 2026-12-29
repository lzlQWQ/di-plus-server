-- 财务台账季节快照。前置 finance_line 已按 V20261228.11 建立，两列均不存在。
-- 停止对账过账及财务写入、备份后执行。既有对账明细不回填，历史缺失留空。
ALTER TABLE finance_line
    ADD COLUMN ledger_style_id BIGINT(20) UNSIGNED DEFAULT NULL COMMENT '首次过账来源款号主键，用于复核款号查看权限' AFTER amount,
    ADD COLUMN ledger_season VARCHAR(500) DEFAULT NULL COMMENT '首次过账时来源款号的季节名称' AFTER ledger_style_id;
-- 失败时保持停写，核对 SHOW CREATE TABLE finance_line、版本记录与备份，禁止盲目重跑。
-- 恢复时先退回兼容的应用，已生成的快照需另行保留。必要时在核对增量后按备份恢复。
