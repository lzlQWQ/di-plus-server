-- 仅开发与隔离验收，V20261228.48 后执行。只补 4 天跨年样本，保留全部已配置日期。
-- 均为可排日期，不改变任何历史单据或限制真实生产计划。不要用样本代替实际放假通知。
INSERT INTO basic_workday (id, work_date, kind, remark, create_time)
SELECT demo.id, demo.work_date, demo.kind, 'DEMO · 跨年周示例', CURRENT_TIMESTAMP
FROM (
    SELECT 862812480000001 AS id, DATE '2026-12-31' AS work_date, 'WORK' AS kind
    UNION ALL SELECT 862812480000002, DATE '2027-01-01', 'WORK'
    UNION ALL SELECT 862812480000003, DATE '2027-01-02', 'EXTRA'
    UNION ALL SELECT 862812480000004, DATE '2027-01-03', 'EXTRA'
) AS demo
LEFT JOIN basic_workday d ON d.work_date = demo.work_date
WHERE BINARY DATABASE() IN ('di_plus', 'di_plus_p0qa') AND d.id IS NULL;
