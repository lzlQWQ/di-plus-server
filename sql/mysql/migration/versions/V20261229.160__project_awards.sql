-- 依赖 V20261229.87，执行前核对两表、新列不存在冲突并保留可恢复备份。
-- 仅增加可空列；旧项目结果仍由原单判定，不改授权和历史记录。
-- 每个 ALTER 单独提交。重复执行遇重名列即止，失败后核对已安装列再续跑。
-- 已录入结果不可删列，恢复旧代码前须暂停办理、核实分标情况并恢复匹配备份。
ALTER TABLE order_project
    ADD COLUMN special_reason VARCHAR(500) DEFAULT NULL COMMENT '立项特批原因' AFTER passed,
    ADD COLUMN closing_required TINYINT UNSIGNED DEFAULT NULL COMMENT '要求归档前结算' AFTER special_reason,
    ADD COLUMN deposit_amount DECIMAL(18,2) UNSIGNED DEFAULT NULL COMMENT '投标保证金' AFTER closing_required,
    ADD COLUMN contract_no VARCHAR(100) DEFAULT NULL COMMENT '中标合同编号' AFTER deposit_amount,
    ADD COLUMN delivery_date DATE DEFAULT NULL COMMENT '合同交货日' AFTER contract_no,
    ADD COLUMN deposit_returns JSON DEFAULT NULL COMMENT '保证金退回及撤销记录' AFTER delivery_date;
-- closing_required：1 要求结算，0 不要求，NULL 沿用旧单。填有保证金时仍校验结算。

ALTER TABLE order_project_line
    ADD COLUMN awarded TINYINT UNSIGNED DEFAULT NULL COMMENT '标段中标结果' AFTER target_id,
    ADD COLUMN award_opinion VARCHAR(500) DEFAULT NULL COMMENT '标段结果说明' AFTER awarded,
    ADD COLUMN order_price DECIMAL(15,6) UNSIGNED DEFAULT NULL COMMENT '中标合同单价' AFTER award_opinion;
-- awarded：1 中标，0 未中标，NULL 尚未登记或沿用历史整单结果。
