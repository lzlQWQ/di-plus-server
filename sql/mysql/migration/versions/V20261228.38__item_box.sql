-- 在 V20261228.37 放行 box 分组后、首次开放箱规写入前执行，目标列与约束须不存在。
-- 先停写并备份。旧分组不填新列。变更会校验现有行并可能持有元数据锁，禁止并发发版。
-- 执行后核对新增六列、约束和原表行数。单条 ALTER 遇错停止，先检查实际结构，必要时按备份恢复。
ALTER TABLE `product_item_tech_line`
    ADD COLUMN `pieces` int unsigned DEFAULT NULL COMMENT '每箱件数' AFTER `picture`,
    ADD COLUMN `box_length` decimal(9,3) unsigned DEFAULT NULL COMMENT '箱长（厘米）' AFTER `pieces`,
    ADD COLUMN `box_width` decimal(9,3) unsigned DEFAULT NULL COMMENT '箱宽（厘米）' AFTER `box_length`,
    ADD COLUMN `box_height` decimal(9,3) unsigned DEFAULT NULL COMMENT '箱高（厘米）' AFTER `box_width`,
    ADD COLUMN `box_weight` decimal(12,4) unsigned DEFAULT NULL COMMENT '空箱重量（千克）' AFTER `box_height`,
    ADD COLUMN `net_weight` decimal(12,4) unsigned DEFAULT NULL COMMENT '箱内净重（千克）' AFTER `box_weight`,
    ADD CONSTRAINT chk_tech_line_box CHECK (
        (group_code = 'box' AND scheme_name IS NOT NULL AND CHAR_LENGTH(TRIM(scheme_name)) > 0
            AND pieces IS NOT NULL AND pieces BETWEEN 1 AND 999999
            AND box_length IS NOT NULL AND box_length > 0
            AND box_width IS NOT NULL AND box_width > 0
            AND box_height IS NOT NULL AND box_height > 0)
        OR (group_code <> 'box' AND pieces IS NULL AND box_length IS NULL AND box_width IS NULL
            AND box_height IS NULL AND box_weight IS NULL AND net_weight IS NULL)
    );
