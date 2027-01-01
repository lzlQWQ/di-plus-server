-- 仅在 .44 完成并核实两列存在后执行。恢复业务写入前 split_rows、invalid_rows 都必须为零。
-- 已运行后 split_rows 表示实际录入分项的单据，invalid_rows 须为零。
SELECT COUNT(*) AS total_rows,
       COUNT(CASE WHEN regular_hours IS NOT NULL OR overtime_hours IS NOT NULL THEN 1 END) AS split_rows,
       COUNT(CASE WHEN (regular_hours IS NULL)<>(overtime_hours IS NULL)
         OR (regular_hours IS NOT NULL AND overtime_hours IS NOT NULL AND regular_hours+overtime_hours<>hours)
         THEN 1 END) AS invalid_rows
FROM workpay_hours;
