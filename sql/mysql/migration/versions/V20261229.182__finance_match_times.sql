-- 前置 V20261228.17。核实 finance_match 已存在、两个时间列均不存在，停写核销并备份后执行一次。
-- 仅在原服务事务确认和撤回时记录。旧行没有完整时间证据，保持空值。
ALTER TABLE finance_match
    ADD COLUMN confirmed_time DATETIME DEFAULT NULL COMMENT '核销确认生效时间，上海时间，旧记录可空' AFTER status,
    ADD COLUMN withdrawn_time DATETIME DEFAULT NULL COMMENT '核销撤回失效时间，上海时间，旧记录可空' AFTER confirmed_time;
-- 核对两列、原行数及状态分布。中断时先复核列及版本，不重复执行 DDL。
-- 回退应用兼容可空列，保留已采集的历史时间。必要时停写并按备份和追加流水恢复。
