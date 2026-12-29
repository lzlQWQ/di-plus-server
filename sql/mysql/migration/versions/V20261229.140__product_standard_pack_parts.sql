-- 依赖 V20261229.35 技术资料表及既有 product_set_part。仅标准包装子行指定当前套装组成。
-- 停写备份后执行一次。历史主包装保持空关联，不修改数据及权限。重复执行会因同名列失败。
-- 中断核对 SHOW CREATE TABLE product_item_tech_line 的列和约束。回退须保留已录子包装并恢复同一时点备份。
ALTER TABLE product_item_tech_line
    ADD COLUMN pack_part_id bigint(20) unsigned DEFAULT NULL COMMENT '标准包装引用的套装组成行' AFTER issue_qty,
    ADD CONSTRAINT chk_tech_pack_part_v140 CHECK (pack_part_id IS NULL OR (group_code = 'standard' AND pack_part_id > 0));
