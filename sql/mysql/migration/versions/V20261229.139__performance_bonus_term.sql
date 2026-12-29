-- V20261229.139 仅用于已安装 .44 且未登记奖励期次的主库。停写并核对表结构和原唯一键后执行。
-- 先补历史奖励为第一期，再原子替换员工月份唯一键。任务绩效保留空值，按来源任务单独占用。
-- 重复执行在同名列处停止。中断后核实列、回填和索引，仅补未执行步骤，不撤销已使用的新期次。
ALTER TABLE performance_account
    ADD COLUMN bonus_term int unsigned NULL COMMENT '同一核算月份内的额外奖励期次' AFTER period;

UPDATE performance_account SET bonus_term = 1 WHERE kind = 'BONUS' AND bonus_term IS NULL;

ALTER TABLE performance_account
    DROP INDEX uk_performance_bonus,
    ADD UNIQUE KEY uk_performance_bonus (employee_id, occupied_month, bonus_term),
    ADD CONSTRAINT ck_performance_bonus_term CHECK (
        (kind = 'BONUS' AND bonus_term IS NOT NULL AND bonus_term BETWEEN 1 AND 2147483647)
        OR (kind <> 'BONUS' AND bonus_term IS NULL)
    );
