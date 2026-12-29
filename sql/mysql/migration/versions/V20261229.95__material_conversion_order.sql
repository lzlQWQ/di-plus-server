-- B11 单位换算。首次升级按原列表顺序填充，不改变业务版本、原有字典、单据和权限。
-- 停止单位换算写入并备份原表，仅在未升级的库单次执行。DDL 自动提交，禁止失败后直接重放。
-- 回填同一连接中执行，最多影响原表未删除行数，只写本次新列。
-- 失败时回滚未提交的 DML，核实结构和备份。若 DDL 已完成，仅重试下方事务；
-- 如需撤销，先回退应用，再核实无新写入，移除 idx_conversion_order 与 sort_order 或从备份恢复原表。
ALTER TABLE material_conversion
    ADD COLUMN sort_order INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '单位换算顺序' AFTER disabled_flag,
    ADD INDEX idx_conversion_order (deleted, sort_order, id);

START TRANSACTION;
UPDATE material_conversion existing
JOIN (SELECT id, ROW_NUMBER() OVER (ORDER BY create_time DESC, id DESC) AS position_no
      FROM material_conversion WHERE deleted = 0) ranked ON ranked.id = existing.id
SET existing.sort_order = ranked.position_no
WHERE existing.deleted = 0 AND existing.sort_order = 0;
COMMIT;
