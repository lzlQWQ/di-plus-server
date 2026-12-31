-- 主线 V20261231.16，先完成 V20261231.15。执行前按 sql/mysql/README.md 核对、备份并停写。
-- 原制单包括已有裁剪的历史记录均保持原状态，许可初值统一为未允许。不得按是否曾开裁反推许可。
-- 公司参数 mpsToCut 缺省关闭，不改 business_automation。DDL 隐式提交，已执行或部分成功时不得重放。
ALTER TABLE mps_order
    ADD COLUMN cut_allowed_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '允许开裁标记' AFTER closed_by_production,
    ADD CONSTRAINT chk_mps_cut_allowance CHECK (
        cut_allowed_flag=0 OR (cut_allowed_flag=1 AND status IN ('APPROVED','CLOSED')
            AND total_quantity>0 AND total_quantity=FLOOR(total_quantity))
    );
-- 0 未允许，1 已允许。结案及撤销结案保留许可。撤销制单审核前需独立取消许可。
