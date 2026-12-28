-- 款号包装与其他费用分别审核。适用于已执行 V20261228.22 且未添加下列三列的开发库。
-- 执行前备份，历史分组保持未审核。验收：已审核组拒绝编辑，撤审后恢复，其他组不受影响。
-- 中断时核对三列和约束是否同时就位，禁止重放已完成的 ALTER，必要时按备份恢复。
ALTER TABLE `product_item_tech_version`
    ADD COLUMN `approved_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '审核状态' AFTER `group_code`,
    ADD COLUMN `approver_id` bigint(20) unsigned DEFAULT NULL COMMENT '审核人' AFTER `approved_flag`,
    ADD COLUMN `approve_time` datetime DEFAULT NULL COMMENT '审核时间' AFTER `approver_id`,
    ADD CONSTRAINT chk_tech_review_state CHECK (
        (approved_flag = 0 AND approver_id IS NULL AND approve_time IS NULL)
        OR (approved_flag = 1 AND group_code IN ('pack', 'fee') AND approver_id IS NOT NULL AND approve_time IS NOT NULL)
    );
-- approved_flag：0 未审核，1 已审核。
