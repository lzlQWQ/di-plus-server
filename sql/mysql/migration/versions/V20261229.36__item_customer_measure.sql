-- 依赖 V20261229.35。停写并备份，在同一版本链上执行一次，只扩展原有两表，不回填历史或授权。
-- 两条 ALTER 分别提交，重跑因旧约束不存在而失败。中断时核对 SHOW CREATE TABLE，再补未执行部分或恢复同一时点备份。
ALTER TABLE `product_item_tech_line`
    DROP CHECK chk_tech_line_group_v35,
    ADD COLUMN `internal_cut_no` varchar(50) DEFAULT NULL COMMENT '内部裁剪号' AFTER `department_name`,
    ADD COLUMN `match_no` varchar(50) DEFAULT NULL COMMENT '配套号' AFTER `internal_cut_no`,
    ADD COLUMN `dept_no` varchar(50) DEFAULT NULL COMMENT '部门号' AFTER `match_no`,
    ADD COLUMN `cut_no` varchar(50) DEFAULT NULL COMMENT '裁剪号' AFTER `dept_no`,
    ADD COLUMN `sex` varchar(4) DEFAULT NULL COMMENT '性别' AFTER `cut_no`,
    ADD COLUMN `deploy` varchar(50) DEFAULT NULL COMMENT '配置' AFTER `sex`,
    ADD COLUMN `size_text` varchar(50) DEFAULT NULL COMMENT '客户尺寸原文' AFTER `deploy`,
    ADD CONSTRAINT chk_tech_line_group_v36 CHECK (group_code IN (
        'consumption','pack','wash','fee','grade','fitting','fill','box','standard','customs','paper','pattern','customer')),
    ADD CONSTRAINT chk_tech_customer_v36 CHECK (
        (group_code = 'customer' AND internal_cut_no IS NOT NULL AND CHAR_LENGTH(TRIM(internal_cut_no)) > 0
            AND person_name IS NOT NULL AND CHAR_LENGTH(TRIM(person_name)) > 0 AND CHAR_LENGTH(TRIM(name)) > 0
            AND size_text IS NOT NULL AND CHAR_LENGTH(TRIM(size_text)) > 0)
        OR (group_code <> 'customer' AND internal_cut_no IS NULL AND match_no IS NULL AND dept_no IS NULL
            AND cut_no IS NULL AND sex IS NULL AND deploy IS NULL AND size_text IS NULL)
    );
-- group_code 新增 customer 客户尺寸。按内部裁剪号、部位合并校验，主档锁串行保护。

ALTER TABLE `product_item_tech_version`
    DROP CHECK chk_tech_version_group_v35,
    DROP CHECK chk_tech_review_state_v35,
    ADD CONSTRAINT chk_tech_version_group_v36 CHECK (group_code IN (
        'consumption','pack','wash','fee','grade','fitting','fill','box','standard','customs','paper','pattern','customer')),
    ADD CONSTRAINT chk_tech_review_state_v36 CHECK (
        (approved_flag = 0 AND approver_id IS NULL AND approve_time IS NULL)
        OR (approved_flag = 1 AND group_code IN ('pack','fee','grade','fill','box','paper','customer')
            AND approver_id IS NOT NULL AND approve_time IS NOT NULL)
    );
-- group_code 同上，customer 可独立审核。沿用 uk_tech_version_item_group 和明细 idx_tech_item_group。
