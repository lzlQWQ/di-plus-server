-- 依赖 V20261229.87，确认 order_project_line 已存在且新列未占用，保留可恢复备份。
-- 单次 ALTER 添加两列，不回填历史项目，不分配任何权限。重复执行遇重名即停止。
-- 执行结果不明先检查新列与版本记录。已产生分配记录的环境不得直接删列。
ALTER TABLE order_project_line
    ADD COLUMN series VARCHAR(100) DEFAULT NULL COMMENT '企划系列' AFTER item_name,
    ADD COLUMN designer_id BIGINT UNSIGNED DEFAULT NULL COMMENT '分配设计师' AFTER series;
